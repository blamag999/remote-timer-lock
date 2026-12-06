package io.github.blamag999.remotetimerlock

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.PixelFormat
import android.net.ConnectivityManager
import android.net.Network
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Locale
import java.util.concurrent.Executors

class LockService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private val timer = TimerState(SystemClock::elapsedRealtime)
    private val windows get() = getSystemService(WindowManager::class.java)
    private val network get() = getSystemService(ConnectivityManager::class.java)
    private var overlay: View? = null
    private var overlayMode = ""
    private var counter: TextView? = null
    private var foreground: String? = null
    private var essential = emptySet<String>()
    private var endpoint: Endpoint? = null
    private var session = nonce()
    private var applied = 0L
    private var inFlight = false
    private var reportAgain = false
    private var registered = false
    internal var pairingError: String? = null
        private set

    private val connectivity = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            handler.post { sync() }
        }
    }

    private val screen = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            refresh()
            if (intent.action != Intent.ACTION_SCREEN_OFF) sync()
        }
    }

    private val tick = object : Runnable {
        override fun run() {
            refresh()
            handler.postDelayed(this, 1000)
        }
    }

    private val pollCycle = object : Runnable {
        override fun run() {
            sync()
            handler.postDelayed(this, 60_000)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        active = this
        essential = essentialPackages()
        reloadConnection()
        if (!registered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_USER_PRESENT)
            }
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(screen, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(screen, filter)
            }
            network.registerDefaultNetworkCallback(connectivity)
            registered = true
        }
        handler.removeCallbacks(tick)
        handler.removeCallbacks(pollCycle)
        handler.post(tick)
        handler.post(pollCycle)
    }

    private fun essentialPackages(): Set<String> = buildSet {
        addAll(listOf("android", "com.android.systemui", "com.android.settings",
            "com.android.permissioncontroller", "com.google.android.permissioncontroller",
            "com.android.packageinstaller", "com.google.android.packageinstaller",
            "com.android.emergency", "com.android.phone"))
        for (intent in listOf(Intent(Settings.ACTION_SETTINGS), Intent(Intent.ACTION_DIAL),
            Intent("android.intent.action.DIAL_EMERGENCY"))) {
            packageManager.resolveActivity(intent, 0)?.activityInfo?.packageName?.let { add(it) }
        }
    }

    internal fun reloadConnection() {
        pairingError = null
        session = nonce()
        val prefs = preferences()
        applied = prefs.getLong("applied", 0L)
        timer.prepare(0, prefs.getLong("source", 0L).coerceAtMost(applied))
        endpoint = runCatching {
            Endpoint.parse(prefs.getString("url", "").orEmpty(), prefs.getString("token", "").orEmpty())
        }.getOrNull()
        refresh()
        sync()
    }

    internal fun prepareLocal(minutes: Int) {
        timer.prepare(minutes)
        preferences().edit().remove("source").apply()
        refresh()
        sync()
    }

    internal fun configurationFinished(connectionChanged: Boolean) {
        pairingError = null
        if (connectionChanged) reloadConnection() else {
            refresh()
            sync()
        }
    }

    private fun startUsage() {
        if (!timer.start()) return
        refresh()
        sync()
    }

    private fun sync() {
        if (active !== this || !isConfigured()) return
        val target = endpoint ?: return
        val client = runCatching { clientId() }.getOrNull() ?: return
        if (inFlight) {
            reportAgain = true
            return
        }
        inFlight = true
        val requestSession = session
        val report = Report(applied, timer.remaining(), timer.offered, timer.source, timer.outcome)
        worker.execute {
            val result = runCatching { poll(target, client, requestSession, report) }
            handler.post {
                inFlight = false
                if (active === this && session == requestSession) {
                    val issue = result.exceptionOrNull()
                    if (issue is PairingError) {
                        pairingError = issue.message
                        if (timer.source != 0L) {
                            timer.lock("locked")
                            refresh()
                        }
                    } else if (result.isSuccess) {
                        pairingError = null
                        result.getOrNull()?.let { apply(it) }
                    }
                }
                if (reportAgain) {
                    reportAgain = false
                    sync()
                }
            }
        }
    }

    private fun apply(command: Command) {
        if (command.id <= applied || SystemClock.elapsedRealtime() >= command.validUntil) return
        val source = if (command.minutes > 0) command.id else timer.source
        if (!preferences().edit().putLong("applied", command.id).putLong("source", source).commit()) return
        applied = command.id
        if (command.minutes > 0) timer.prepare(command.minutes, command.id) else timer.lock("locked")
        refresh()
        reportAgain = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName || pkg == "android" || pkg == "com.android.systemui") return
        val ime = ComponentName.unflattenFromString(
            Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD).orEmpty()
        )
        if (pkg == ime?.packageName) return
        foreground = pkg
        refresh()
    }

    private fun refresh() {
        if (active !== this) return
        if (timer.expire()) sync()
        val remaining = timer.remaining()
        if (!isConfigured() || parentInForeground ||
            getSystemService(KeyguardManager::class.java).isKeyguardLocked || foreground in essential) {
            hideOverlay()
            return
        }
        val mode = when {
            remaining > 0 -> "running"
            timer.offered > 0 -> "waiting:${timer.offered}"
            timer.outcome != "none" -> "ended"
            else -> "locked"
        }
        if (mode != overlayMode) {
            hideOverlay()
            if (remaining > 0) showCounter() else showLock()
            if (overlay != null) overlayMode = mode
        }
        if (remaining > 0) {
            val display = String.format(Locale.US, "%d:%02d", remaining / 60, remaining % 60)
            if (counter?.text != display) counter?.text = display
        }
    }

    private fun showCounter() {
        val label = textLabel("", 15f, true).apply {
            background = rounded(accent, 9)
            setTextColor(Color.WHITE)
            setPadding(dp(11), dp(6), dp(11), dp(6))
        }
        val params = WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.END
            x = dp(12)
            y = dp(12)
        }
        if (attach(label, params)) counter = label
    }

    private fun showLock() {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(tint)
            isClickable = true
            setPadding(dp(24), dp(12), dp(24), dp(24))
        }
        val header = LinearLayout(this).apply { gravity = Gravity.END }
        header.addView(actionButton("Cài đặt") { openParent(ParentActivity.SETTINGS) })
        panel.addView(header)
        val center = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        panel.addView(center, LinearLayout.LayoutParams(-1, 0, 1f))
        val offered = timer.offered
        val headline = when {
            offered > 0 -> "Bạn được dùng trong $offered phút"
            timer.outcome != "none" -> "Hết thời gian"
            else -> "Máy đang khóa"
        }
        center.addView(textLabel(headline, 32f, true).apply {
            gravity = Gravity.CENTER
            minHeight = dp(86)
        }, LinearLayout.LayoutParams(-1, -2))
        center.addView(textLabel(when {
            offered > 0 -> "Bộ đếm bắt đầu khi bạn bấm Bắt đầu."
            timer.outcome != "none" -> "Máy đang khóa"
            else -> ""
        }).apply {
            gravity = Gravity.CENTER
            setTextColor(muted)
            minHeight = dp(46)
        }, LinearLayout.LayoutParams(-1, -2))
        center.addView(actionButton(if (offered > 0) "Bắt đầu" else "Mở khóa", true) {
            if (timer.offered > 0) startUsage() else openParent(ParentActivity.GRANT)
        }, LinearLayout.LayoutParams(dp(180), dp(48)))
        val params = WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.OPAQUE)
        attach(panel, params)
    }

    private fun openParent(mode: String) {
        startActivity(Intent(this, ParentActivity::class.java).putExtra(ParentActivity.DESTINATION, mode)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun attach(view: View, params: WindowManager.LayoutParams): Boolean {
        return try {
            windows.addView(view, params)
            overlay = view
            true
        } catch (_: RuntimeException) {
            false
        }
    }

    private fun hideOverlay() {
        overlay?.let { runCatching { windows.removeViewImmediate(it) } }
        overlay = null
        overlayMode = ""
        counter = null
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        stop()
        return super.onUnbind(intent)
    }

    private fun stop() {
        if (active === this) active = null
        handler.removeCallbacksAndMessages(null)
        timer.lock("closed")
        hideOverlay()
        if (registered) {
            unregisterReceiver(screen)
            network.unregisterNetworkCallback(connectivity)
            registered = false
        }
    }

    override fun onDestroy() {
        stop()
        worker.shutdownNow()
        super.onDestroy()
    }

    companion object {
        internal var active: LockService? = null
            private set
        private var parentInForeground = false

        internal fun setParentInForeground(visible: Boolean) {
            parentInForeground = visible
            active?.refresh()
        }
    }
}
