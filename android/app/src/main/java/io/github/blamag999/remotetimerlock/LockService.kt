package io.github.blamag999.remotetimerlock

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.util.concurrent.Executors

class LockService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private val timer = TimerState(SystemClock::elapsedRealtime)
    private val windowManager get() = getSystemService(WindowManager::class.java)
    private val keyguard get() = getSystemService(KeyguardManager::class.java)
    private var overlay: View? = null
    private var foreground: String? = null
    private var allowed = emptySet<String>()
    private var endpoint: Endpoint? = null
    private var session = nonce()
    private var applied = 0L
    private var inFlight = false
    private var receiverRegistered = false

    private val screen = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            refreshOverlay()
        }
    }

    private val tick = object : Runnable {
        override fun run() {
            refreshOverlay()
            handler.postDelayed(this, 1000)
        }
    }

    private val pollCycle = object : Runnable {
        override fun run() {
            if (refreshOverlay()) startPoll()
            handler.postDelayed(this, 5000)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        active = this
        allowed = essentialPackages()
        reloadConnection()
        if (!receiverRegistered) {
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
            receiverRegistered = true
        }
        handler.removeCallbacks(tick)
        handler.removeCallbacks(pollCycle)
        handler.post(tick)
        handler.post(pollCycle)
    }

    private fun essentialPackages(): Set<String> = buildSet {
        addAll(listOf(packageName, "android", "com.android.systemui", "com.android.settings",
            "com.android.permissioncontroller", "com.google.android.permissioncontroller",
            "com.android.packageinstaller", "com.google.android.packageinstaller",
            "com.android.emergency", "com.android.phone"))
        val intents = listOf(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
            Intent(Settings.ACTION_SETTINGS), Intent(Intent.ACTION_DIAL),
            Intent("android.intent.action.DIAL_EMERGENCY"))
        for (intent in intents) {
            packageManager.resolveActivity(intent, 0)?.activityInfo?.packageName?.let { add(it) }
        }
    }

    internal fun reloadConnection() {
        session = nonce()
        timer.apply(0)
        val prefs = preferences()
        applied = prefs.getLong("applied", 0L)
        endpoint = runCatching {
            Endpoint.parse(prefs.getString("url", "").orEmpty(), prefs.getString("token", "").orEmpty())
        }.getOrNull()
        refreshOverlay()
    }

    internal fun emergencyUnlock() {
        timer.apply(15)
        refreshOverlay()
    }

    private fun startPoll() {
        val target = endpoint ?: return
        if (inFlight) return
        inFlight = true
        val requestSession = session
        val lastApplied = applied
        val remaining = timer.remaining()
        worker.execute {
            val result = runCatching { poll(target, requestSession, lastApplied, remaining) }.getOrNull()
            handler.post {
                inFlight = false
                if (active === this && session == requestSession && result != null) apply(result)
            }
        }
    }

    private fun apply(command: Command) {
        if (command.id <= applied || SystemClock.elapsedRealtime() >= command.validUntil) return
        if (!preferences().edit().putLong("applied", command.id).commit()) return
        applied = command.id
        timer.apply(command.minutes)
        refreshOverlay()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        // Overlay events must not be mistaken for the parental activity.
        if (pkg == packageName && event.className?.toString() != ParentActivity::class.java.name) return
        // System UI surfaces may transiently cover the underlying application.
        if (pkg != "com.android.systemui" && pkg != "android") foreground = pkg
        refreshOverlay()
    }

    private fun refreshOverlay(): Boolean {
        if (active !== this || timer.remaining() > 0 || keyguard.isKeyguardLocked ||
            foreground in allowed || !preferences().contains("pin")) {
            hideOverlay()
            return true
        }
        if (overlay != null) return true
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.rgb(18, 41, 49))
            isClickable = true
        }
        panel.addView(TextView(this).apply {
            text = "Máy tính bảng đang khóa"
            textSize = 25f
            setTextColor(Color.WHITE)
        })
        panel.addView(Button(this).apply {
            text = "Phụ huynh"
            setOnClickListener {
                startActivity(Intent(this@LockService, ParentActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        })
        val params = WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.OPAQUE)
        return try {
            windowManager.addView(panel, params)
            overlay = panel
            true
        } catch (_: RuntimeException) {
            false
        }
    }

    private fun hideOverlay() {
        overlay?.let { runCatching { windowManager.removeViewImmediate(it) } }
        overlay = null
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        stop()
        return super.onUnbind(intent)
    }

    private fun stop() {
        if (active === this) active = null
        handler.removeCallbacksAndMessages(null)
        timer.apply(0)
        hideOverlay()
        if (receiverRegistered) {
            unregisterReceiver(screen)
            receiverRegistered = false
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
    }
}
