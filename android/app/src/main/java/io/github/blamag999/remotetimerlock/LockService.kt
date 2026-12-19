package io.github.blamag999.remotetimerlock

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.display.DisplayManager
import android.view.Display
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.util.LruCache
import org.json.JSONArray
import android.net.ConnectivityManager
import android.net.Network
import android.net.LinkProperties
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.ScrollView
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
    private var learner = ""
    internal var onStudyConnected: (() -> Unit)? = null
    private var spending = false
    private var studyBalance = -1
    private var studyEarned = 0
    private var applied = 0L
    private var inFlight = false
    private var reportAgain = false
    private var receiverRegistered = false
    private var networkRegistered = false
    private var screenOn = false
    private var pollAt = Long.MAX_VALUE
    private val pacing = PollPacing()
    private var overlayRetryAt = 0L
    private var wasOpen = false
    private val version by lazy { apkVersion() }
    private val outbox by lazy { UsageOutbox(applicationContext) }
    private val appLabels = LruCache<String, String>(24)
    private var usageRun: String? = null
    internal var away = false
        private set
    private var awayElapsed = 0L
    private var awayStarted = -1L
    private var redeeming = false
    private var backupFailures = 0
    private var backupRetryAt = 0L
    private var usageUpload = false
    private val lockPollSeconds = 120
    private val usageCheckpoint = Runnable {
        sampleUsage(force = true)
        persistUsage()
        scheduleUsageCheckpoint()
    }
    private var usageSource = 0L
    private val usagePoints = ArrayList<UsagePoint>()
    private var lastUsageApp: String? = null
    internal var initialMinutes = 0
        private set
    private val today by lazy { Today(this) }
    internal fun dailyApps(): Map<String, Long> {
        sampleUsage(force = true)
        return today.snapshot()
    }
    private var warningLevel = 0
    private var warningUntil = 0L
    private var counterStyle = -1
    internal var connected = false
        private set
    internal var pairingError: String? = null
        private set

    private inner class RouteCallback : ConnectivityManager.NetworkCallback() {
        private var current: Network? = null
        private var links: LinkProperties? = null

        override fun onLinkPropertiesChanged(network: Network, properties: LinkProperties) {
            if (active !== this@LockService) return
            if (current == network && links?.routes == properties.routes &&
                links?.linkAddresses == properties.linkAddresses && links?.dnsServers == properties.dnsServers) return
            current = network
            links = properties
            pacing.networkChanged()
            requestPoll()
        }

        override fun onLost(network: Network) {
            if (network == current) {
                current = null
                links = null
                if (active === this@LockService && screenOn) {
                    pacing.networkChanged()
                    requestPoll()
                }
            }
        }
    }

    private val connectivity = RouteCallback()
    private var wifiCallback: RouteCallback? = null

    private fun watchWifi() {
        val target = endpoint
        val enabled = target != null && target.cleartext &&
            preferences().getString("direct_wifi_url", null) == target.url
        if (enabled && wifiCallback == null) {
            val callback = RouteCallback()
            val request = NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN).build()
            runCatching { network.registerNetworkCallback(request, callback, handler) }
                .onSuccess { wifiCallback = callback }
        } else if (!enabled) stopWatchingWifi()
    }

    private fun stopWatchingWifi() {
        wifiCallback?.let { runCatching { network.unregisterNetworkCallback(it) } }
        wifiCallback = null
    }

    private val recovery = WakeRecovery()
    private var listeningDisplay = false
    private var unlockPending = false
    private val checkUnlock = Runnable {
        unlockPending = false
        if (screenOn && overlay == null) {
            val on = getSystemService(PowerManager::class.java).isInteractive
            if (on) refresh() else updateScreen(false)
        }
    }

    private fun saveTimer() {
        val prefs = preferences()
        val at = SystemClock.elapsedRealtime()
        val left = timer.millisLeft()
        if (left > 0 && usageRun != null) {
            prefs.edit().putLong("paused_ms", left)
                .putLong("timer_at", if (timer.paused) -1L else at)
                .putInt("paused_boot", Settings.Global.getInt(contentResolver, Settings.Global.BOOT_COUNT, -1))
                .putInt("paused_minutes", initialMinutes).putString("paused_run", usageRun).apply()
        } else if (prefs.contains("paused_ms")) {
            prefs.edit().remove("paused_ms").remove("paused_boot").remove("paused_minutes").remove("timer_at").remove("paused_run").apply()
        }
    }

    private fun updateScreen(on: Boolean, unlocked: Boolean = false) {
        if (active !== this) return
        val changed = screenOn != on
        if (!changed && !unlocked) return
        screenOn = on
        if (changed) {
            if (away) {
                awayElapsed = elapsedAway()
                awayStarted = if (on) SystemClock.elapsedRealtime() else -1L
                persistAwayElapsed()
            }
            timer.setScreenOn(on)
            saveTimer()
        }
        handler.removeCallbacks(checkUnlock)
        unlockPending = false
        if (on) {
            overlayRetryAt = 0L
            pacing.networkChanged()
            // A vendor keyguard can discard the window without detaching its View.
            if (unlocked && counter != null) hideOverlay()
        }
        refresh()
        scheduleUsageCheckpoint()
        if (!on) persistUsage()
    }

    private val screen = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> updateScreen(false)
                Intent.ACTION_SCREEN_ON -> updateScreen(true)
                Intent.ACTION_USER_PRESENT -> updateScreen(
                    getSystemService(PowerManager::class.java).isInteractive, unlocked = true)
            }
        }
    }

    private val displays = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(id: Int) = Unit
        override fun onDisplayRemoved(id: Int) = Unit
        override fun onDisplayChanged(id: Int) {
            if (id == Display.DEFAULT_DISPLAY)
                updateScreen(getSystemService(PowerManager::class.java).isInteractive)
        }
    }

    private val displayTick = Runnable { refresh() }
    private val pollCycle = Runnable {
        pollAt = Long.MAX_VALUE
        sync()
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        applyPalette()
        active = this
        screenOn = getSystemService(PowerManager::class.java).isInteractive
        timer.setScreenOn(screenOn)
        essential = essentialPackages()
        home = packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
            .map { it.activityInfo.packageName }.toSet()
        if (!listeningDisplay) {
            getSystemService(DisplayManager::class.java).registerDisplayListener(displays, handler)
            listeningDisplay = true
        }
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
        if (!networkRegistered) {
            networkRegistered = runCatching {
                network.registerDefaultNetworkCallback(connectivity, handler)
            }.isSuccess
        }
        reloadConnection(restore = true)
        val gap = preferences().getLong("service_gap", 0L)
        if (gap > 0) {
            val interrupted = preferences().getBoolean("gap_running", false)
            preferences().edit().remove("service_gap").remove("gap_running").apply()
            if (System.currentTimeMillis() - gap >= 60_000 || (interrupted && timer.millisLeft() == 0L))
                recordError("accessibility_disconnect", at = gap)
        }
        val binding = session
        worker.execute {
            val exit = lastProcessExit() ?: return@execute
            handler.post {
                if (active === this && binding == session && exit.second > preferences().getLong("last_exit", 0)) {
                    preferences().edit().putLong("last_exit", exit.second).apply()
                    if (exit.first in 4..6) recordError("process_exit", exit.first, exit.second)
                }
            }
        }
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

    private fun reloadConnection(restore: Boolean = false) {
        pairingError = null
        connected = false
        session = nonce()
        val prefs = preferences()
        applied = prefs.getLong("applied", 0L)
        usagePoints.clear()
        usageRun = null
        lastUsageApp = null
        timer.prepare(0, prefs.getLong("source", 0L).coerceAtMost(applied))
        val boot = Settings.Global.getInt(contentResolver, Settings.Global.BOOT_COUNT, -1)
        val left = TimerRules.recovered(prefs.getLong("paused_ms", 0), prefs.getLong("timer_at", -1L),
            SystemClock.elapsedRealtime(), boot >= 0 && prefs.getInt("paused_boot", -1) == boot)
        if (restore && left > 0 && left <= prefs.getInt("paused_minutes", 0) * 60000L) {
            timer.restorePaused(left)
            if (timer.millisLeft() <= 0) recordError("timer_restore")
            initialMinutes = prefs.getInt("paused_minutes", 0)
            usageRun = prefs.getString("paused_run", null) ?: nonce()
            usageSource = timer.source
        }
        usageUpload = prefs.getBoolean("usage_upload_pending", false)
        away = restore && prefs.getBoolean("access_away", false)
        awayElapsed = if (away) prefs.getLong("access_away_elapsed", 0) else 0L
        awayStarted = if (away && screenOn) SystemClock.elapsedRealtime() else -1L
        if (away) {
            usageRun = prefs.getString("access_away_run", null) ?: nonce()
            usageSource = prefs.getLong("source", 0).coerceAtMost(applied)
        }
        scheduleUsageCheckpoint()
        saveTimer()
        pacing.reset()
        cancelScheduledPoll()
        endpoint = runCatching {
            Endpoint.parse(prefs.getString("url", "").orEmpty(), prefs.getString("token", "").orEmpty())
        }.getOrNull()
        watchWifi()
        refresh()
        requestPoll()
    }

    internal fun countdownMillis(): Long = timer.millisLeft()

    private fun elapsedAway(): Long =
        awayElapsed + if (awayStarted < 0L) 0L else SystemClock.elapsedRealtime() - awayStarted

    private fun persistAwayElapsed() {
        if (away) preferences().edit().putLong("access_away_elapsed", elapsedAway()).apply()
    }

    private fun scheduleUsageCheckpoint() {
        handler.removeCallbacks(usageCheckpoint)
        if (screenOn && usageRun != null) handler.postDelayed(usageCheckpoint, 60_000L)
    }

    private fun queueUsageUpload() {
        usageUpload = true
        preferences().edit().putBoolean("usage_upload_pending", true).apply()
    }

    private fun persistUsage() {
        val target = endpoint ?: return
        if (usagePoints.isEmpty()) return
        val points = usagePoints.toList()
        usagePoints.clear()
        worker.execute {
            if (runCatching { outbox.pending(target, points) }.isFailure) {
                handler.post {
                    if (active === this && endpoint == target) usagePoints.addAll(0, points)
                }
            }
        }
    }

    private fun beginAccess(kind: String, minutes: Int, id: Long, backup: Boolean): Boolean {
        if (away || timer.millisLeft() > 0L || (!backup && id <= applied)) return false
        val openEnded = kind == "away"
        if (!openEnded && (kind != "timed" || minutes !in 1..60)) return false
        val run = nonce()
        val prefs = preferences()
        val edit = prefs.edit().putLong("source", id).remove("access_attempt").remove("access_request")
        if (!backup) edit.putLong("applied", id)
        if (backup) edit.remove("backup_salt").remove("backup_verifier")
        if (openEnded) {
            edit.putBoolean("access_away", true).putString("access_away_run", run)
                .putLong("access_away_elapsed", 0L).remove("paused_ms")
        } else {
            edit.putLong("paused_ms", minutes * 60_000L)
                .putLong("timer_at", if (screenOn) SystemClock.elapsedRealtime() else -1L)
                .putInt("paused_boot", Settings.Global.getInt(contentResolver, Settings.Global.BOOT_COUNT, -1))
                .putInt("paused_minutes", minutes).putString("paused_run", run)
        }
        if (!edit.commit()) return false
        if (!backup) applied = id
        timer.prepare(minutes, id)
        if (!openEnded) timer.start()
        away = openEnded
        awayElapsed = 0L
        awayStarted = if (away && screenOn) SystemClock.elapsedRealtime() else -1L
        initialMinutes = minutes
        warningLevel = 0
        warningUntil = 0L
        usageRun = run
        usageSource = id
        scheduleUsageCheckpoint()
        refresh()
        return true
    }

    internal fun redeemPin(pin: String, backup: Boolean, complete: (String?) -> Unit) {
        if (redeeming || away || timer.millisLeft() > 0L) {
            complete("Máy đang có lượt sử dụng.")
            return
        }
        val prefs = preferences()
        if (backup) {
            val now = SystemClock.elapsedRealtime()
            if (now < backupRetryAt) {
                complete("Thử lại sau ít phút.")
                return
            }
            val salt = prefs.getString("backup_salt", null)
            val verifier = prefs.getString("backup_verifier", null)
            if (salt != null && verifier != null && sign(salt, pin) == verifier) {
                backupFailures = 0
                complete(if (beginAccess("timed", 30, 0L, true)) null else "Chưa mở được máy.")
            } else {
                if (++backupFailures >= 5) {
                    backupRetryAt = now + 60_000L
                    backupFailures = 0
                }
                complete("PIN dự phòng không hợp lệ.")
            }
            return
        }
        val target = endpoint
        if (target == null) {
            complete("Chưa kết nối máy chủ.")
            return
        }
        val attempt = sign(target.token, "access-attempt:$pin")
        val request = prefs.getString("access_request", null)
            ?.takeIf { prefs.getString("access_attempt", null) == attempt } ?: nonce()
        if (!prefs.edit().putString("access_attempt", attempt).putString("access_request", request).commit()) {
            complete("Chưa lưu được yêu cầu.")
            return
        }
        redeeming = true
        val binding = session
        worker.execute {
            val result = runCatching { redeemAccessPin(target, pin, request) }
            handler.post {
                redeeming = false
                if (active !== this || session != binding) {
                    complete("Kết nối thiết bị đã thay đổi.")
                    return@post
                }
                val reply = result.getOrNull()
                if (reply == null) {
                    complete("Chưa kết nối máy chủ. Thử lại cùng PIN hoặc dùng PIN dự phòng.")
                    return@post
                }
                val error = reply.optString("error")
                if (error.isNotEmpty()) {
                    prefs.edit().remove("access_attempt").remove("access_request").apply()
                    complete(when (error) {
                        "try_later" -> "Thử lại sau ít phút."
                        "lock_pending" -> "Máy đang chờ lệnh khóa."
                        else -> "PIN sai hoặc đã dùng."
                    })
                    return@post
                }
                complete(if (beginAccess(reply.optString("kind"), reply.optInt("minutes"),
                        reply.optLong("id"), false)) null else "Chưa mở được máy.")
            }
        }
    }

    internal fun endAway() {
        if (!away || !preferences().edit().remove("access_away").remove("access_away_run")
                .remove("access_away_elapsed").commit()) return
        sampleUsage(end = true)
        away = false
        awayStarted = -1L
        timer.lock("locked")
        queueUsageUpload()
        scheduleUsageCheckpoint()
        refresh()
        requestPoll(immediate = true)
    }

    internal fun prepareLocal(minutes: Int) {
        if (away) endAway()
        if (usageRun != null) {
            sampleUsage(end = true)
            queueUsageUpload()
        }
        timer.prepare(minutes)
        preferences().edit().remove("source").remove("paused_ms").apply()
        refresh()
        requestPoll()
    }

    internal fun configurationFinished(connectionChanged: Boolean) {
        pairingError = null
        if (connectionChanged) reloadConnection() else {
            watchWifi()
            pacing.networkChanged()
            refresh()
            requestPoll()
        }
    }

    internal fun refreshAppearance() {
        hideOverlay()
        refresh()
    }

    internal fun refreshSettings() {
        pacing.reset()
        cancelScheduledPoll()
        requestPoll()
        refresh()
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        applyPalette()
        hideOverlay()
        refresh()
    }

    private fun startUsage() {
        initialMinutes = timer.offered
        if (!timer.start()) return
        warningLevel = 0
        warningUntil = 0L
        usageRun = nonce()
        usageSource = timer.source
        saveTimer()
        scheduleUsageCheckpoint()
        refresh()
        requestPoll()
    }

    private fun cancelScheduledPoll() {
        handler.removeCallbacks(pollCycle)
        pollAt = Long.MAX_VALUE
    }

    private fun schedulePoll(delay: Long) {
        if (active !== this || endpoint == null || !isConfigured()) return
        val whenUptime = SystemClock.uptimeMillis() + delay
        if (whenUptime >= pollAt) return
        handler.removeCallbacks(pollCycle)
        pollAt = whenUptime
        handler.postAtTime(pollCycle, whenUptime)
    }

    internal fun requestPoll(immediate: Boolean = false) {
        if (active !== this || endpoint == null || !isConfigured()) return
        if (immediate) {
            pacing.succeeded()
            cancelScheduledPoll()
        }
        if (inFlight) {
            reportAgain = true
        } else {
            schedulePoll(if (immediate) 0L else pacing.eventDelay(SystemClock.elapsedRealtime(), lockPollSeconds))
        }
    }

    internal fun applyRewardConsume(receipt: org.json.JSONObject): Boolean {
        if (active !== this || !receipt.has("command_id")) return false
        val id = receipt.optLong("command_id", 0L)
        val minutes = receipt.optInt("minutes", 0)
        if (id <= applied || minutes !in 1..60) return false
        studyBalance = (studyBalance - minutes).coerceAtLeast(0)
        apply(Command(id, minutes, Long.MAX_VALUE, reward = true))
        requestPoll(immediate = true)
        return true
    }

    private fun sync() {
        if (active !== this || !isConfigured() || inFlight) return
        val target = endpoint ?: return
        pacing.attempted(SystemClock.elapsedRealtime())
        val client = runCatching { clientId() }.getOrNull()
        if (client == null) {
            pacing.failed(SystemClock.elapsedRealtime())
            schedulePoll(pacing.delay(lockPollSeconds))
            return
        }
        inFlight = true
        val requestSession = session
        val diagnostic = nextError()
        val report = Report(applied, timer.remaining(), timer.offered, timer.source, timer.outcome, version,
            lockPollSeconds, timer.paused, screenOn, away)
        sampleUsage(force = true)
        persistUsage()
        val includeUsage = usageUpload || usageRun == null
        worker.execute {
            val samples = if (includeUsage) runCatching { outbox.pending(target, emptyList()) }
                .getOrElse { JSONArray() } else JSONArray()
            val result = runCatching { poll(target, client, requestSession, report, samples, diagnostic) }
            result.getOrNull()?.let { response ->
                if (response.usageAck > 0) runCatching { outbox.acknowledge(response.usageAck) }
            }
            handler.post {
                inFlight = false
                if (active !== this) return@post
                if (session != requestSession) {
                    reportAgain = false
                    requestPoll()
                    return@post
                }
                result.getOrNull()?.errorAck?.takeIf { it.isNotEmpty() }?.let { nextError(it) }
                result.getOrNull()?.name?.takeIf { it.isNotBlank() && it != preferences().getString("device_name", null) }
                    ?.let { preferences().edit().putString("device_name", it).apply() }
                connected = result.isSuccess
                val issue = result.exceptionOrNull()
                if (issue is PairingError && screenOn && report.interactive && pairingError.isNullOrEmpty()) recordError("pairing")
                if (issue != null) pacing.failed(SystemClock.elapsedRealtime()) else pacing.succeeded()
                if (issue is PairingError) {
                    pairingError = issue.message
                    if (away) endAway()
                    if (timer.source != 0L) {
                        sampleUsage(end = true)
                        timer.lock("locked")
                        saveTimer()
                        refresh()
                    }
                } else if (issue != null) {
                    pairingError = when {
                        issue is DiscoveryError -> issue.message
                        target.cleartext && vpnActive() -> "VPN đang bật. Kiểm tra Wi-Fi trực tiếp và quyền LAN trong WARP."
                        else -> "Không liên lạc được với máy chủ."
                    }
                } else {
                    pairingError = null
                    result.getOrNull()?.let { response ->
                        if (response.command != null) apply(response.command)
                        else if (onStudyConnected != null) {
                            val retry = onStudyConnected
                            onStudyConnected = null
                            retry?.invoke()
                        }
                        if (response.command == null && (response.balance != studyBalance ||
                                response.earned != studyEarned || response.learner != learner)) {
                            if (learner != response.learner) overlayMode = ""
                            learner = response.learner
                            studyBalance = response.balance
                            studyEarned = response.earned
                            refresh()
                        }
                    }
                }
                val moreUsage = includeUsage && result.isSuccess && samples.length() == 16
                if (usageUpload && includeUsage && result.isSuccess && !moreUsage && !reportAgain) {
                    usageUpload = false
                    preferences().edit().remove("usage_upload_pending").apply()
                }
                val sendAgain = reportAgain || moreUsage
                reportAgain = false
                if (moreUsage) schedulePoll(500)
                else if (sendAgain) requestPoll()
                else schedulePoll(pacing.delay(lockPollSeconds))
            }
        }
    }

    private fun applicationLabel(pkg: String): String = appLabels.get(pkg) ?: run {
        val label = runCatching {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
        }.getOrDefault(pkg).filterNot { it.isISOControl() }.trim().take(58).ifBlank { pkg.take(58) }
        appLabels.put(pkg, label)
        label
    }

    private fun apply(command: Command) {
        if (command.id <= applied || SystemClock.elapsedRealtime() >= command.validUntil) return
        if (command.minutes > 0 && !command.reward) return
        val source = if (command.minutes > 0) command.id else timer.source
        if (!preferences().edit().putLong("applied", command.id).putLong("source", source).remove("paused_ms")
                .remove("access_away").remove("access_away_run").remove("access_away_elapsed").commit()) return
        if (usageRun != null) {
            sampleUsage(end = true)
            queueUsageUpload()
        }
        away = false
        awayStarted = -1L
        scheduleUsageCheckpoint()
        applied = command.id
        timer.command(command.minutes, command.id)
        if (command.reward) startUsage() else refresh()
        reportAgain = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (!screenOn && getSystemService(PowerManager::class.java).isInteractive) updateScreen(true)
        if (screenOn && pkg == foreground && overlay == null && !parentInForeground &&
            !getSystemService(KeyguardManager::class.java).isKeyguardLocked) refresh()
        if (!screenOn || pkg == foreground || pkg == packageName || pkg == "android" ||
            pkg == "com.android.systemui") return
        val ime = ComponentName.unflattenFromString(
            Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD).orEmpty()
        )
        if (pkg == ime?.packageName) return
        foreground = pkg
        refresh()
    }

    // Use the countdown's consumed time so sleep and delayed callbacks add no time.
    private fun sampleUsage(force: Boolean = false, end: Boolean = false) {
        val run = usageRun ?: return
        val left = timer.millisLeft()
        val finished = end || (!away && left == 0L)
        val app = foreground?.takeIf { !finished && screenOn && !parentInForeground &&
            it !in essential && it !in home &&
            !getSystemService(KeyguardManager::class.java).isKeyguardLocked }
        if (!TimerRules.sample(finished, app != lastUsageApp, force, app != null)) return
        lastUsageApp = app
        if (usagePoints.size >= 96) {
            // Break the interval across any dropped transitions.
            usagePoints.removeAt(0)
            usagePoints[0] = usagePoints[0].copy(app = null)
        }
        val used = if (away) elapsedAway() else TimerRules.usageTime(initialMinutes, left)
        if (away && !finished) persistAwayElapsed()
        val name = app?.let(::applicationLabel)
        today.record(run, used, name)
        usagePoints.add(UsagePoint(run, used, name, usageSource))
        if (finished) {
            usageRun = null
            persistUsage()
        } else if (usagePoints.size >= 12) persistUsage()
    }

    private fun refresh() {
        handler.removeCallbacks(displayTick)
        if (active !== this) return
        sampleUsage()
        if (timer.expire()) {
            saveTimer()
            queueUsageUpload()
            scheduleUsageCheckpoint()
            requestPoll(immediate = true)
        }
        val remaining = timer.remaining()
        val open = away || remaining > 0
        if (wasOpen && !open && preferences().getBoolean("pause_media", false)) {
            pauseActiveMedia()
        }
        wasOpen = open
        val exceptions = preferences().getStringSet("lock_exceptions", emptySet()).orEmpty()
        val locked = getSystemService(KeyguardManager::class.java).isKeyguardLocked
        if (!screenOn || !locked) {
            if (unlockPending) handler.removeCallbacks(checkUnlock)
            unlockPending = false
            recovery.unlockDelay(screenOn, locked)
        } else if (!unlockPending && isConfigured()) {
            unlockPending = true
            handler.postDelayed(checkUnlock, requireNotNull(recovery.unlockDelay(true, true)))
        }
        if (away || !screenOn || !isConfigured() || parentInForeground || (!open && foreground in exceptions && foreground !in home) ||
            locked || foreground in essential) {
            hideOverlay()
            if (!away && open && screenOn) handler.postDelayed(displayTick, timer.millisLeft().coerceAtLeast(1L))
            return
        }
        val mode = when {
            open -> "running"
            timer.offered > 0 -> "waiting:${timer.offered}"
            timer.outcome != "none" -> "ended:$studyBalance:$studyEarned"
            else -> "locked:$studyBalance:$studyEarned"
        }
        val now = SystemClock.uptimeMillis()
        val view = counter
        if (view != null && recovery.needsReattach(now,
                view.isAttachedToWindow && view.isShown && view.windowVisibility == View.VISIBLE && view.alpha > 0f)) {
            hideOverlay()
        }
        if (mode != overlayMode && now >= overlayRetryAt) {
            hideOverlay()
            if (open) showCounter() else showLock()
            if (overlay != null) overlayMode = mode
            else overlayRetryAt = now + if (open) 3000L else 30_000L
        }
        val label = counter
        if (open && label != null) {
            val seconds = remaining % 60
            val level = TimerRules.warning(remaining, initialMinutes)
            if (level > warningLevel) {
                warningLevel = level
                warningUntil = now + 6500L
            }
            val warning = if (now >= warningUntil) "" else when (warningLevel) {
                2 -> "\nSắp hết thời gian dùng máy"
                1 -> "\nSắp hết giờ, lưu công việc lại"
                else -> ""
            }
            val display = "${remaining / 60}:${seconds.toString().padStart(2, '0')}$warning"
            if (label.text != display) label.text = display
            val urgent = remaining in 1..59
            val pulse = urgent && remaining % 2 == 1 && animationsEnabled()
            label.alpha = if (urgent) 1f else preferences().getInt("opacity", 80) / 100f
            val style = level * 2 + if (pulse) 1 else 0
            if (style != counterStyle) {
                counterStyle = style
                label.setTextColor(if (level == 0) ink else Color.WHITE)
                val background = label.background as GradientDrawable
                background.setColor(when (level) {
                    2 -> if (pulse) Color.rgb(168, 62, 0) else Color.rgb(127, 28, 39)
                    1 -> Color.rgb(122, 70, 0)
                    else -> tint
                })
                background.setStroke(if (pulse) dp(2) else 0, Color.rgb(255, 202, 117))
            }
            handler.postDelayed(displayTick, (timer.millisLeft() - 1L).coerceAtLeast(0L) % 1000L + 1L)
        } else if (overlay == null && overlayRetryAt > now) {
            val retry = overlayRetryAt - now
            handler.postDelayed(displayTick, if (open) minOf(retry, timer.millisLeft().coerceAtLeast(1L)) else retry)
        }
    }

    private var home = emptySet<String>()

    private fun showCounter() {
        val opacity = preferences().getInt("opacity", 80) / 100f
        val label = textLabel("", preferences().getInt("size", 18).toFloat(), true).apply {
            background = rounded(tint, 9)
            setTextColor(Color.WHITE)
            setShadowLayer(dp(2).toFloat(), 0f, dp(1).toFloat(), Color.argb(210, 0, 0, 0))
            setPadding(dp(10), dp(4), dp(10), dp(4))
            alpha = opacity
        }
        val params = WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT).apply {
            gravity = preferences().getInt("corner", Gravity.TOP or Gravity.END)
            x = dp(12)
            y = dp(12)
            fitSystemBars()
        }
        if (attach(label, params)) {
            counter = label
            label.fadeIn(targetAlpha = opacity)
        }
    }

    private fun showLock() {
        val layoutWidth = resources.configuration.screenWidthDp
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(16), dp(18), dp(16))
        }
        panel.addView(appLogoView(72), LinearLayout.LayoutParams(dp(72), dp(72)).apply {
            bottomMargin = dp(14)
        })
        val contentWidth = dp((layoutWidth * .86f).toInt().coerceAtMost(560))
        val buttonWidth = dp((layoutWidth * .55f).toInt().coerceIn(140, 280))

        val offered = timer.offered
        val study = offered == 0 && endpoint != null && studyBalance >= 0
        val headline = when {
            offered > 0 -> "Sẵn sàng · $offered phút"
            study && studyBalance > 0 -> "Sẵn sàng"
            timer.outcome == "ended" -> "Hết giờ"
            else -> "Đã khóa"
        }
        panel.addView(textLabel(headline, (layoutWidth * .065f).coerceIn(26f, 42f), true).apply {
            gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(contentWidth, -2))
        val actions = StudyGrid(this, gap = 8, fixedColumns = 1)
        if (study) {
            if (studyBalance > 0) {
                val controls = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                panel.addView(controls, LinearLayout.LayoutParams(contentWidth.coerceAtMost(dp(340)), -2))
                val feedback = textLabel("")
                val owner = learner
                rewardStepper(controls, studyBalance) { minutes ->
                    if (spending || timer.offered > 0 || owner != learner) return@rewardStepper
                    spending = true
                    feedback.text = "Đang xử lý…"
                    val payload = org.json.JSONObject().put("learner_id", owner)
                        .put("request_id", nonce()).put("minutes", minutes)
                    val target = endpoint
                    worker.execute {
                        val receipt = runCatching { studyRequest("consume", payload, target) }.getOrNull()
                        handler.post {
                            spending = false
                            if (active !== this) return@post
                            if (receipt != null && receipt.has("command_id")) {
                                if (!applyRewardConsume(receipt)) {
                                    requestPoll(immediate = true)
                                    refresh()
                                }
                            } else {
                                feedback.text = receipt?.optString("message") ?: "Mất kết nối"
                                requestPoll(immediate = true)
                            }
                        }
                    }
                }
                panel.addView(feedback)
            }
            actions.addView(studyButton(if (studyBalance > 0) "Thử thách tiếp" else "Thử thách từ vựng", studyBalance == 0) {
                openParent(ParentActivity.STUDY)
            })
            val today = textLabel("", 16f).apply {
                text = android.text.SpannableStringBuilder("Hôm nay · ").apply {
                    val numberStart = length
                    append("$studyEarned/30")
                    setSpan(android.text.style.StyleSpan(android.graphics.Typeface.BOLD),
                        numberStart, length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    setSpan(android.text.style.RelativeSizeSpan(1.35f),
                        numberStart, length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    append(" phút")
                }
                gravity = Gravity.CENTER
                maxWidth = contentWidth
                background = rounded(Color.TRANSPARENT, 8).apply {
                    setStroke(dp(1), (muted and 0x00FFFFFF) or 0x55000000)
                }
                setPadding(dp(16), dp(8), dp(16), dp(8))
            }
            panel.addView(today, LinearLayout.LayoutParams(-2, -2).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = dp(8)
            })
        }
        actions.addView(studyButton(if (offered > 0) "Bắt đầu" else "Nhập PIN", !study) {
            if (timer.offered > 0) startUsage() else openParent(ParentActivity.ACCESS)
        })
        actions.addView(studyButton("Cài đặt") { openParent(ParentActivity.SETTINGS) })
        panel.addView(actions, LinearLayout.LayoutParams(buttonWidth, -2).apply { topMargin = dp(16) })
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            isClickable = true
            setBackgroundColor(surface)
            addView(panel)
        }
        val params = WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.OPAQUE).apply { fitSystemBars() }
        // Some ROMs lay accessibility windows over the navigation buttons despite fitInsets.
        params.gravity = Gravity.TOP or Gravity.START
        scroll.addOnLayoutChangeListener { view, _, _, _, _, _, _, _, _ ->
            if (overlay !== view || params.height != WindowManager.LayoutParams.MATCH_PARENT) return@addOnLayoutChangeListener
            @Suppress("DEPRECATION")
            val display = windows.defaultDisplay
            val size = android.graphics.Point()
            @Suppress("DEPRECATION")
            display.getRealSize(size)
            val position = IntArray(2)
            view.getLocationOnScreen(position)
            val bottom = if (Build.VERSION.SDK_INT >= 30) {
                val types = WindowInsets.Type.navigationBars() or WindowInsets.Type.systemGestures()
                runCatching { windows.currentWindowMetrics.windowInsets.getInsetsIgnoringVisibility(types).bottom }
                    .getOrElse { view.rootWindowInsets?.getInsetsIgnoringVisibility(types)?.bottom ?: 0 }
            } else {
                @Suppress("DEPRECATION")
                (view.rootWindowInsets?.stableInsetBottom ?: 0)
            }
            val usable = android.graphics.Point()
            @Suppress("DEPRECATION")
            display.getSize(usable)
            val reserved = maxOf(bottom, size.y - usable.y - position[1])
            val available = size.y - position[1] - reserved
            if (reserved > 0 && available in 1 until view.height) {
                params.height = available
                try {
                    windows.updateViewLayout(view, params)
                } catch (error: RuntimeException) {
                    recordError("overlay_resize")
                    android.util.Log.w("LockService", "Cannot resize overlay", error)
                }
            }
        }
        if (attach(scroll, params)) panel.fadeIn()
    }

    private fun WindowManager.LayoutParams.fitSystemBars() {
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_NEVER
        if (Build.VERSION.SDK_INT >= 30) {
            setFitInsetsTypes(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            setFitInsetsSides(WindowInsets.Side.all())
            setFitInsetsIgnoringVisibility(true)
        }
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
        } catch (error: RuntimeException) {
            recordError("overlay_attach")
            android.util.Log.w("LockService", "Cannot attach overlay", error)
            false
        }
    }

    private fun hideOverlay() {
        overlay?.let {
            it.animate().cancel()
            runCatching { windows.removeViewImmediate(it) }
        }
        recovery.clearVisibility()
        overlay = null
        overlayMode = ""
        counter = null
        counterStyle = -1
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        if (screenOn && timer.millisLeft() > 0)
            preferences().edit().putLong("service_gap", System.currentTimeMillis()).putBoolean("gap_running", true).apply()
        stop()
        return super.onUnbind(intent)
    }

    private fun stop() {
        if (active === this) {
            sampleUsage(force = true)
            persistUsage()
            active = null
        }
        handler.removeCallbacksAndMessages(null)
        pollAt = Long.MAX_VALUE
        reportAgain = false
        foreground = null
        usageRun = null
        usagePoints.clear()
        lastUsageApp = null
        appLabels.evictAll()
        wasOpen = false
        overlayRetryAt = 0L
        timer.lock("closed")
        hideOverlay()
        unlockPending = false
        if (listeningDisplay) {
            getSystemService(DisplayManager::class.java).unregisterDisplayListener(displays)
            listeningDisplay = false
        }
        if (receiverRegistered) {
            runCatching { unregisterReceiver(screen) }
            receiverRegistered = false
        }
        stopWatchingWifi()
        if (networkRegistered) {
            runCatching { network.unregisterNetworkCallback(connectivity) }
            networkRegistered = false
        }
    }

    override fun onDestroy() {
        stop()
        onStudyConnected = null
        worker.shutdown()
        super.onDestroy()
    }

    companion object {
        internal var active: LockService? = null
            private set(value) {
                field = value
                connectionListeners.toList().forEach { it() }
            }
        internal val connectionListeners = mutableSetOf<() -> Unit>()
        private var parentInForeground = false

        internal fun setParentInForeground(visible: Boolean) {
            parentInForeground = visible
            active?.refresh()
        }
    }
}
