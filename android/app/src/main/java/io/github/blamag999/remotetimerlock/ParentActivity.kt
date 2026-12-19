package io.github.blamag999.remotetimerlock

import android.app.Activity
import android.app.Dialog
import android.app.admin.DevicePolicyManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.Window
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.text.InputFilter
import android.text.TextWatcher
import android.text.Editable
import android.text.method.PasswordTransformationMethod
import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.text.InputType
import android.util.Base64
import android.view.WindowManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.Executors
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

internal fun Context.preferences() = getSharedPreferences("timer", Context.MODE_PRIVATE)

internal fun Context.isConfigured(): Boolean = preferences().let {
    it.getBoolean("configured", it.contains("pin") && it.contains("url"))
}

class ParentActivity : Activity() {
    private lateinit var layout: LinearLayout
    private var authDialog: Dialog? = null
    private var authorized = false
    private var leavingForSettings = false
    private var destination = SETTINGS
    private var expanded = ""
    private var settingsBack: (() -> Boolean)? = null
    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (settingsBack?.invoke() != true) super.onBackPressed()
    }

    private lateinit var settingsMenu: LinearLayout
    private lateinit var settingsPane: LinearLayout
    private val settingsPages = linkedMapOf<LinearLayout, android.widget.Button>()
    private var settingsFooter: LinearLayout? = null
    private var selectedSettings: LinearLayout? = null
    private val splitSettings get() = tabletLayout && resources.configuration.screenWidthDp >= 760

    private fun column() = ActionColumn(this)

    private fun selectSettings(body: LinearLayout?) {
        var current: View? = body
        while (current != null && settingsPages.keys.none { it === current }) current = current.parent as? View
        val selected = (current as? LinearLayout) ?: settingsPages.keys.firstOrNull()
        selectedSettings = selected
        for ((page, item) in settingsPages) {
            page.visibility = if (page == selected) View.VISIBLE else View.GONE
            item.isSelected = page == selected
            item.raised(item.isSelected)
        }
        settingsFooter?.visibility = if (selected?.tag == "Hệ thống") View.VISIBLE else View.GONE
        var parent = settingsPane.parent
        while (parent is View && parent !is ScrollView) parent = (parent as View).parent
        (parent as? ScrollView)?.scrollTo(0, 0)
    }

    private lateinit var sessionInfo: TextView
    private lateinit var ring: android.widget.ProgressBar
    private lateinit var daily: LinearLayout
    private var shownDay = -1L
    private var settingsDraft: SettingsDraft? = null
    private var captureSettingsDraft: (() -> SettingsDraft)? = null
    private var availableApk: ApkRelease? = null
    private var updating = false
    private val worker = Executors.newSingleThreadExecutor()
    private val prefs get() = preferences()

    private var clockLabel: TextView? = null
    private val clockTick = Runnable { updateClock() }

    private fun showClock() {
        authorized = false
        settingsDraft = null
        captureSettingsDraft = null
        authDialog?.dismiss()
        authDialog = null
        leavingForSettings = false
        destination = SETTINGS
        render("Timer Lock", 960)
        val page = layout
        val wide = tabletLayout && resources.configuration.screenWidthDp >= 820
        val columns = LinearLayout(this).apply {
            background = glassPanel()
            divided()
            orientation = if (wide) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        }
        page.addView(columns)
        fun card() = column().apply {
            setPadding(dp(16), dp(16), dp(16), dp(16))
            columns.addView(this, LinearLayout.LayoutParams(if (wide) 0 else -1, -2, if (wide) 1f else 0f)
                .apply { setMargins(dp(4), dp(6), dp(4), dp(6)) })
        }
        layout = card()
        label("Còn lại", 21f, true).gravity = Gravity.CENTER
        val dial = FrameLayout(this)
        val side = dp((resources.configuration.screenWidthDp * .63f).toInt().coerceAtMost(280))
        layout.addView(dial, LinearLayout.LayoutParams(side, side).apply { gravity = Gravity.CENTER_HORIZONTAL })
        ring = android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 1000
            progressDrawable = object : ColorDrawable() {
                private val pen = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    style = android.graphics.Paint.Style.STROKE
                    strokeWidth = dp(9).toFloat()
                    strokeCap = android.graphics.Paint.Cap.ROUND
                }
                override fun draw(canvas: android.graphics.Canvas) {
                    val box = android.graphics.RectF(bounds)
                    box.inset(pen.strokeWidth, pen.strokeWidth)
                    pen.color = tint
                    canvas.drawOval(box, pen)
                    pen.color = clockLabel?.currentTextColor ?: accent
                    canvas.drawArc(box, -90f, level * .036f, false, pen)
                }
                override fun onLevelChange(level: Int): Boolean { invalidateSelf(); return true }
            }
        }
        dial.addView(ring, FrameLayout.LayoutParams(-1, -1))
        clockLabel = textLabel("", 60f, true).apply {
            gravity = Gravity.CENTER
            setTextColor(accent)
            setSingleLine()
            setAutoSizeTextTypeUniformWithConfiguration(16, 68, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
            dial.addView(this, FrameLayout.LayoutParams((side * .78).toInt(), -1, Gravity.CENTER))
        }
        sessionInfo = label("", 17f).apply { gravity = Gravity.CENTER }
        button("Tiếp tục", true) { finish() }
        button("Cài đặt") { authenticate() }
        daily = card()
        shownDay = -1
        layout = page
    }

    private fun showToday(day: Long) {
        shownDay = day
        val apps = LockService.active?.dailyApps().orEmpty()
        val total = apps.values.sum()
        val page = layout
        layout = daily
        daily.removeAllViews()
        label("Hôm nay", 21f, true)
        label(duration(total), 28f, true).setTextColor(accent)
        if (apps.isEmpty()) label("Chưa có dữ liệu").setTextColor(muted)
        for ((name, ms) in apps.entries.sortedByDescending { it.value }) {
            label("$name  ·  ${duration(ms)}", 17f)
            layout.addView(android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                progressTintList = android.content.res.ColorStateList.valueOf(accent)
                progress = (100L * ms / total).toInt().coerceAtLeast(1)
            })
        }
        layout = page
    }

    private fun duration(ms: Long): String {
        val seconds = ms / 1000
        return if (seconds < 60) "$seconds giây" else "${seconds / 60} phút ${seconds % 60} giây"
    }

    private fun updateClock() {
        val label = clockLabel ?: return
        label.removeCallbacks(clockTick)
        val left = LockService.active?.countdownMillis() ?: 0L
        if (left <= 0L) {
            finish()
            return
        }
        val seconds = (left + 999L) / 1000L
        label.text = "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
        val clockColor = when {
            seconds >= 60 -> accent
            seconds % 2 == 1L && animationsEnabled() -> warningInk
            else -> errorInk
        }
        if (label.currentTextColor != clockColor) {
            label.setTextColor(clockColor)
            ring.invalidate()
        }
        val granted = LockService.active?.initialMinutes ?: 0
        ring.progress = (left / (60L * granted.coerceAtLeast(1))).toInt()
        val now = System.currentTimeMillis()
        val day = (now + 25200000L) / 86400000L
        if (day != shownDay) showToday(day)
        val end = android.text.format.DateFormat.getTimeFormat(this).format(java.util.Date(now + left))
        val state = when {
            !prefs.contains("url") -> "Chế độ cục bộ"
            LockService.active?.pairingError != null -> "Kiểm tra kết nối"
            LockService.active?.connected == true -> "Đã kết nối"
            else -> "Đang kết nối"
        }
        sessionInfo.text = "Kết thúc lúc $end\nĐã dùng ${duration(TimerRules.usageTime(granted, left))} / $granted phút\n$state"
        label.postDelayed(clockTick, (left - 1L) % 1000L + 1L)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyPalette()
        val metrics = resources.displayMetrics
        val dimensionsReliable = metrics.xdpi >= 72 && metrics.ydpi >= 72
        val inches = kotlin.math.hypot(
            metrics.widthPixels / metrics.xdpi.toDouble(), metrics.heightPixels / metrics.ydpi.toDouble())
        if (if (dimensionsReliable) inches < 10.0 else resources.configuration.smallestScreenWidthDp < 720) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        window.statusBarColor = surface
        window.navigationBarColor = surface
        destination = intent.getStringExtra(DESTINATION).takeIf { it == GRANT || it == STUDY } ?: SETTINGS
        if (destination == STUDY) {
            showStudy()
            return
        }
        if (!intent.hasExtra(DESTINATION) && (LockService.active?.countdownMillis() ?: 0L) > 0L)
            showClock()
        else authenticate()
    }

    private var studyAnswers = org.json.JSONArray()
    private var studyLesson: org.json.JSONObject? = null
    private val studyHandler = android.os.Handler(android.os.Looper.getMainLooper())

    private var studyRetry: (() -> Unit)? = null
    private var studyMarks = org.json.JSONArray()

    private fun clearStudyRetry() {
        LockService.active?.let { if (it.onStudyConnected === studyRetry) it.onStudyConnected = null }
        studyRetry = null
    }

    private fun studyCall(action: String, payload: org.json.JSONObject, done: (org.json.JSONObject) -> Unit) {
        clearStudyRetry()
        render("Thử thách từ vựng", 680, learning = true)
        label("Đang tải…")
        button("Quay lại") { finish() }
        worker.execute {
            val result = runCatching { studyRequest(action, payload) }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                result.onSuccess(done).onFailure {
                    render("Thử thách từ vựng", 680, learning = true)
                    label("Chưa liên lạc được với TX3. Kiểm tra Wi-Fi và thử lại.")
                    if (action == "consume") LockService.active?.requestPoll(immediate = true)
                    if (action == "answer" || action == "submit") {
                        val failedPage = layout
                        studyRetry = {
                            if (!isFinishing && !isDestroyed && layout === failedPage)
                                studyCall(action, payload, done)
                        }
                        if (hasWindowFocus()) LockService.active?.onStudyConnected = studyRetry
                    }
                    button("Thử lại", true) { studyCall(action, payload, done) }
                    button("Quay lại") { finish() }
                }
            }
        }
    }

    private var imagePool: java.util.concurrent.ExecutorService? = null
    private var speech: android.speech.tts.TextToSpeech? = null

    private fun studyHome() {
        studyCall("wallet", org.json.JSONObject()) { data ->
            render("Thử thách từ vựng", 680, learning = true)
            if (data.has("learner_id")) {
                walletControls(data)
                button("Thử thách từ vựng", true, GlassRole.LEARN) { showStudy() }
            } else label(data.optString("message"))
            button("Quay lại") { finish() }
        }
    }

    private fun walletControls(data: org.json.JSONObject) {
        val maximum = data.optInt("balance")
        label("Hôm nay · ${data.optInt("used")}/30 phút")
        label("Khả dụng · $maximum phút")
        if (maximum < 5) return
        rewardStepper(layout, maximum) { minutes ->
            val payload = org.json.JSONObject().put("minutes", minutes)
                .put("learner_id", data.getString("learner_id"))
                .put("request_id", java.util.UUID.randomUUID().toString().replace("-", ""))
            studyCall("consume", payload) { result ->
                if (result.has("command_id")) {
                    LockService.active?.let { if (!it.applyRewardConsume(result)) it.requestPoll(immediate = true) }
                    finish()
                } else {
                    render("Thử thách từ vựng", 680, learning = true)
                    label(result.optString("message"))
                    button("Thử lại") { studyHome() }
                }
            }
        }
    }

    private fun showStudy() {
        studyCall("start", org.json.JSONObject().put("feedback", true)) { result ->
            if (result.has("questions")) {
                studyAnswers = result.optJSONArray("draft") ?: org.json.JSONArray()
                studyMarks = result.optJSONArray("marks") ?: org.json.JSONArray()
                studyLesson = result
                if (speech == null) speech = runCatching {
                    android.speech.tts.TextToSpeech(applicationContext) { status ->
                        if (status == android.speech.tts.TextToSpeech.SUCCESS)
                            speech?.language = java.util.Locale.US
                    }
                }.getOrNull()
                val draft = runCatching { org.json.JSONObject(prefs.getString("pending_answer", "").orEmpty()) }.getOrNull()
                val pendingIndex = draft?.optInt("index", -1) ?: -1
                if (draft != null && draft.optString("id") == result.getString("id") &&
                    pendingIndex >= 0 && pendingIndex in (studyAnswers.length() - 1)..studyAnswers.length()) {
                    sendAnswer(draft)
                } else {
                    prefs.edit().remove("pending_answer").apply()
                    showStudyQuestion()
                }
            } else {
                render("Thử thách từ vựng", 680, learning = true)
                label(result.optString("message"))
                button("Quay lại") { finish() }
            }
        }
    }

    private fun finishStudy() {
        val payload = org.json.JSONObject().put("id", requireNotNull(studyLesson).getString("id"))
            .put("answers", studyAnswers)
        studyCall("submit", payload) { result ->
            render("Kết quả", 820, learning = true)
            val root = layout
            val screen = resources.configuration.screenWidthDp
            val compact = !tabletLayout || screen <= 540
            val inset = if (compact) 12 else 20
            val card = column().apply {
                background = glassPanel(18)
                setPadding(dp(inset), dp(12), dp(inset), dp(12))
            }
            root.addView(card, LinearLayout.LayoutParams(-1, -2))
            layout = card
            val items = result.optJSONArray("review_items")
            if (result.has("score")) {
                val score = result.getInt("score")
                val reward = result.getInt("reward")
                val unknown = if (items != null) (0 until items.length()).count {
                    items.getJSONObject(it).optBoolean("unknown")
                } else 0
                val summary = LinearLayout(this).apply {
                    orientation = if (compact) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                }
                card.addView(summary, LinearLayout.LayoutParams(-1, -2))
                val scoreGroup = LinearLayout(this).apply { gravity = Gravity.CENTER }
                val scoreWidth = if (compact) -1 else 0
                summary.addView(scoreGroup, LinearLayout.LayoutParams(scoreWidth, -2, if (compact) 0f else 1f))
                scoreGroup.addView(textLabel("$score/10", 32f, true))
                val rewardText = if (reward > 0) "+$reward phút" else
                    if (result.getInt("used") >= 30) "Đạt giới hạn ngày" else "Cần 8/10"
                scoreGroup.addView(textLabel(rewardText, 16f, true).apply {
                    gravity = Gravity.CENTER
                    setTextColor(accent)
                    setPadding(dp(12), dp(4), 0, dp(4))
                })
                if (items != null) {
                    val stats = LinearLayout(this)
                    val counts = listOf(score to "Đúng", 10 - score - unknown to "Sai", unknown to "Chưa biết")
                    for ((count, name) in counts) {
                        stats.addView(column().apply {
                            gravity = Gravity.CENTER_HORIZONTAL
                            setPadding(dp(3), dp(8), dp(3), dp(8))
                            addView(textLabel(count.toString(), 20f, true).apply { gravity = Gravity.CENTER })
                            addView(textLabel(name, 13f).apply { gravity = Gravity.CENTER; setTextColor(muted) })
                        }, LinearLayout.LayoutParams(0, -2, 1f))
                    }
                    summary.addView(stats, LinearLayout.LayoutParams(if (compact) -1 else dp(300), -2))
                }
                card.addView(View(this).apply { setBackgroundColor(tint) }, LinearLayout.LayoutParams(-1, dp(1)))
            }
            if (result.has("message")) label(result.getString("message"))
            fun addReview(host: LinearLayout, i: Int, word: String, meaning: String, correct: Boolean?, unknown: Boolean) {
                val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
                row.addView(column().apply {
                    setPadding(0, dp(10), dp(8), dp(10))
                    addView(textLabel("${i+1}. $word", 15f, true))
                    if (meaning.isNotBlank()) addView(textLabel(meaning, 13f).apply { setTextColor(muted) })
                }, LinearLayout.LayoutParams(0, -2, 1f))
                if (correct != null) row.addView(textLabel(if (unknown) "–" else if (correct) "✓" else "×", 20f, true).apply {
                    contentDescription = if (unknown) "Chưa biết" else if (correct) "Đúng" else "Sai"
                    setTextColor(if (unknown) muted else if (correct) successInk else errorInk)
                })
                row.addView(pronounceButton(word), LinearLayout.LayoutParams(dp(48), dp(48)).apply {
                    leftMargin = dp(8)
                })
                host.addView(row, LinearLayout.LayoutParams(-1, -2))
                host.addView(View(this).apply { setBackgroundColor(tint) }, LinearLayout.LayoutParams(-1, dp(1)))
            }
            val list = LinearLayout(this).apply { divided(); orientation = if (splitSettings) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL }
            card.addView(list, LinearLayout.LayoutParams(-1, -2))
            val columns = List(if (splitSettings) 2 else 1) {
                column().also { list.addView(it, if (splitSettings) LinearLayout.LayoutParams(0,-2,1f).apply {
                    setMargins(dp(5),0,dp(5),0)
                } else LinearLayout.LayoutParams(-1,-2)) }
            }
            if (items != null) {
                for (i in 0 until items.length()) {
                    val item = items.getJSONObject(i)
                    addReview(columns[i % columns.size], i, item.getString("word"),
                        item.optString("meaning"), item.optBoolean("correct"), item.optBoolean("unknown"))
                }
            } else result.optJSONObject("review")?.let { review ->
                review.keys().asSequence().sorted().forEachIndexed { i, word ->
                    addReview(columns[i % columns.size], i, word, review.getString(word), null, false)
                }
            }
            val actionCount = if (result.has("score") && screen - 32 - 2 * inset >= 350) 2 else 1
            val actions = StudyGrid(this, gap = 10, fixedColumns = actionCount)
            card.addView(actions, LinearLayout.LayoutParams(dp(if (actionCount == 1) 170 else 350), -2).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = dp(16)
            })
            if (result.has("score")) actions.addView(studyButton("Thử thách tiếp", true, role = GlassRole.LEARN) { showStudy() })
            actions.addView(studyButton("Đóng") { finish() })
            layout = root
        }
    }

    private fun studyImage(value: String, description: String, caption: String, host: android.view.ViewGroup = layout, choose: (() -> Unit)? = null) {
        if (!StudyIllustrations.supports(value)) {
            if (choose == null) label(value, 38f).gravity = Gravity.CENTER
            else button(value) { choose() }
            return
        }
        val picture = android.widget.ImageView(this).apply {
            contentDescription = description
            scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
        }
        val slot = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            addView(picture, LinearLayout.LayoutParams(-1, dp(104)))
        }
        host.addView(slot, android.view.ViewGroup.LayoutParams(-1, -2))
        val control = actionButton("Đang tải…") { choose?.invoke() }
        control.isEnabled = false
        slot.addView(control, LinearLayout.LayoutParams(-1, -2))
        val page = layout
        val pool = imagePool ?: java.util.concurrent.Executors.newFixedThreadPool(2).also { imagePool = it }
        pool.execute {
            if (Thread.currentThread().isInterrupted) return@execute
            val result = runCatching { StudyIllustrations.get(applicationContext, value) }
            runOnUiThread {
                if (isFinishing || isDestroyed || layout !== page) return@runOnUiThread
                result.onSuccess {
                    picture.setImageBitmap(it)
                    if (choose == null) control.visibility = View.GONE
                    else {
                        control.visibility = View.GONE
                        picture.background = rounded(Color.WHITE, 14)
                        slot.setPadding(dp(3), dp(3), dp(3), dp(3))
                        picture.setPadding(dp(6), dp(6), dp(6), dp(6))
                        picture.isFocusable = true
                        picture.setOnClickListener { choose() }
                    }
                }.onFailure {
                    picture.visibility = View.GONE
                    control.text = caption.ifBlank { "Không tải được ảnh" }
                    control.isEnabled = caption.isNotBlank() && choose != null
                }
            }
        }
    }

    private fun pronounceButton(word: String, hint: Boolean = false) =
        android.widget.ImageButton(this).apply {
            setImageResource(R.drawable.ic_glass_speaker)
            setColorFilter(GlassRole.LEARN.textColor())
            scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
            val inset = dp(if (hint) 12 else 9)
            background = referenceButtonGlass(GlassRole.LEARN, compact = true, emphasized = true)
            setPadding(inset, inset, inset, inset)
            stateListAnimator = null
            elevation = 0f
            contentDescription = "Phát âm $word"
            setOnClickListener {
                speech?.speak(word, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, word)
            }
            if (hint && animationsEnabled()) {
                val pulse = android.view.animation.ScaleAnimation(
                    .86f, 1f, .86f, 1f,
                    android.view.animation.Animation.RELATIVE_TO_SELF, .5f,
                    android.view.animation.Animation.RELATIVE_TO_SELF, .5f
                ).apply {
                    duration = 320
                    repeatMode = android.view.animation.Animation.REVERSE
                    repeatCount = 2
                }
                startAnimation(pulse)
            }
        }

    private val pronunciations by lazy {
        resources.openRawResource(R.raw.study_pronunciation).bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.associate { it.substringBefore('\t') to it.substringAfter('\t') }
        }
    }

    private fun sendAnswer(payload: org.json.JSONObject) {
        studyCall("answer", payload) { result ->
            if (!result.has("correct")) {
                prefs.edit().remove("pending_answer").apply()
                studyHome()
                return@studyCall
            }
            val index = payload.getInt("index")
            studyAnswers.put(index, result.getString("value"))
            studyMarks.put(index, result.getBoolean("correct"))
            val word = result.getString("word")
            val unknown = result.getString("value").isBlank()
            val correct = result.getBoolean("correct")
            val title = if (unknown) "Chưa biết" else if (correct) "Đúng" else "Sai"
            val color = if (unknown) accent else if (correct) successInk else errorInk
            val icon = if (unknown) R.drawable.ic_glass_help else if (correct) {
                R.drawable.ic_glass_check
            } else R.drawable.ic_glass_wrong
            render(title, 420, learning = true, feedback = true)
            val banner = LinearLayout(this).apply {
                gravity = Gravity.CENTER
                addView(android.widget.ImageView(context).apply {
                    setImageResource(icon)
                    setColorFilter(if (Color.luminance(color) < .35f) Color.WHITE else Color.BLACK)
                    background = rounded(color, 24)
                    setPadding(dp(8), dp(8), dp(8), dp(8))
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                }, LinearLayout.LayoutParams(dp(44), dp(44)))
                addView(textLabel(title, 34f, true).apply {
                    setTextColor(color)
                    setPadding(dp(12), 0, 0, 0)
                })
                accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_ASSERTIVE
            }
            layout.addView(banner, LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(20)
                bottomMargin = dp(16)
            })
            if (animationsEnabled()) {
                banner.scaleX = .92f
                banner.scaleY = .92f
                banner.animate().scaleX(1f).scaleY(1f).setDuration(140)
                    .setInterpolator(android.view.animation.OvershootInterpolator(1.6f)).start()
            }
            label(word, 32f, true)
            pronunciations[word]?.let { label(it, 21f) }
            val detail = listOf(result.optString("pos"), result.optString("meaning"))
                .filter { it.isNotBlank() }.joinToString(" · ")
            if (detail.isNotEmpty()) label(detail, 21f, true)
            val speakerSize = dp(if (tabletLayout) 72 else 60)
            layout.addView(pronounceButton(word), LinearLayout.LayoutParams(speakerSize, speakerSize).apply {
                gravity = Gravity.CENTER_HORIZONTAL
            })
            button("Kế tiếp", true, GlassRole.FORWARD) {
                if ((LockService.active?.countdownMillis() ?: 0L) > 0L) {
                    showClock()
                    return@button
                }
                speech?.stop()
                prefs.edit().remove("pending_answer").apply()
                showStudyQuestion()
            }
            button("Đóng") { finish() }
        }
    }

    private fun showStudyQuestion() {
        val lesson = requireNotNull(studyLesson)
        val index = studyAnswers.length()
        if (index >= 10) {
            finishStudy()
            return
        }
        val question = lesson.getJSONArray("questions").getJSONObject(index)
        val rawKind = question.getString("kind")
        // Old interactive lessons store three image IDs but grade only the current word.
        val singlePair = rawKind == "pairs" && !question.has("words")
        val kind = if (singlePair) "meaning" else rawKind
        render("Thử thách từ vựng", if (kind == "meaning") 440 else 680, learning = true, close = { confirmClose(lesson) })
        val heading = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val kindTitle = textLabel(when (kind) {
            "word_image" -> "Chọn hình"
            "image_word" -> "Chọn từ"
            "missing" -> "Điền chữ"
            "recall" -> "Ghi nhớ"
            "letters" -> "Xếp chữ"
            "pairs" -> "Ghép cặp"
            else -> "Chọn nghĩa"
        }, 18f, true)
        heading.addView(kindTitle, LinearLayout.LayoutParams(0, -2, 1f))
        heading.addView(textLabel("${index + 1}/10", 19f, true).apply {
            setTextColor(accent)
            contentDescription = (0 until studyMarks.length()).joinToString(", ") {
                "${it + 1}/10 " + if (studyMarks.optBoolean(it)) "Đúng" else "Sai"
            }.let { if (it.isEmpty()) text else "$it, $text" }
        })
        layout.addView(heading, LinearLayout.LayoutParams(-1, -2))
        layout.addView(FrameLayout(this).apply {
            background = rounded(tint, 8)
            addView(View(context).apply { background = rounded(accent, 8) },
                FrameLayout.LayoutParams(-1, -1))
            getChildAt(0).apply {
                pivotX = 0f
                scaleX = (index + 1) / 10f
            }
        }, LinearLayout.LayoutParams(-1, dp(10)).apply {
            topMargin = dp(12)
            bottomMargin = dp(16)
        })
        val image = question.optString("image")
        fun caption(path: String) = question.optJSONObject("captions")?.optString(path).orEmpty()
        fun showHint() {
            if (image.isNotEmpty()) studyImage(image, "Hình gợi ý", caption(image))
            else question.optString("hint").takeIf { it.isNotBlank() }?.let {
                label(it, 20f, true).gravity = Gravity.CENTER
            }
        }
        var answered = false
        fun submit(value: String) {
            if (answered) return
            answered = true
            val payload = org.json.JSONObject().put("id", lesson.getString("id"))
                .put("index", index).put("value", value)
            prefs.edit().putString("pending_answer", payload.toString()).apply()
            sendAnswer(payload)
        }
        fun grid(tiles: Boolean = false, gap: Int = if (tiles) 6 else 12, minimum: Int = 48) =
            StudyGrid(this, tiles, gap, minimum).also {
                layout.addView(it, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
            }
        fun options(values: org.json.JSONArray) {
            val group = grid(minimum = 72)
            for (i in 0 until values.length()) {
                val value = values.getString(i)
                if (StudyIllustrations.supports(value))
                    studyImage(value, "Chọn hình ${i + 1}", caption(value), group) { submit(value) }
                else group.addView(studyButton(value) { submit(value) })
            }
        }
        fun actions(reset: () -> Unit, confirm: () -> Unit): (Boolean, Boolean) -> Unit {
            val group = grid(gap = 10)
            val clear = studyButton("Xóa", action = reset)
            val send = studyButton("Xác nhận", true, action = confirm)
            group.addView(clear)
            group.addView(send)
            return { started, complete ->
                clear.isEnabled = started
                send.isEnabled = complete
                for (control in listOf(clear, send)) control.alpha = if (control.isEnabled) 1f else .45f
            }
        }
        fun input(pattern: String? = null) {
            val field = textInput(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS).apply {
                gravity = Gravity.CENTER
                textSize = if (tabletLayout) 24f else 20f
                minHeight = dp(if (tabletLayout) 64 else 52)
                imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_DONE
                background = android.graphics.drawable.StateListDrawable().apply {
                    addState(intArrayOf(android.R.attr.state_focused),
                        rounded(cardSurface, 8).apply { setStroke(dp(3), accent) })
                    addState(intArrayOf(),
                        rounded(cardSurface, 8).apply { setStroke(dp(2), muted) })
                }
                setPadding(dp(12), dp(10), dp(12), dp(10))
                if (pattern == null) filters = arrayOf(InputFilter.LengthFilter(24))
            }
            layout.addView(field, LinearLayout.LayoutParams(dp(minOf(if (tabletLayout) 380 else 260,
                (resources.configuration.screenWidthDp - 48).coerceAtLeast(1))), -2).apply { gravity = Gravity.CENTER_HORIZONTAL })
            fun answer(): String? {
                val value = field.text.toString()
                return if (pattern == null) value.takeIf { it.isNotBlank() } else spellingAnswer(pattern, value)
            }
            val confirm = button("Xác nhận", true) {
                answer()?.let { hideKeyboard(field); submit(it) }
            }
            field.setOnEditorActionListener { _, action, event ->
                val enter = event?.keyCode == android.view.KeyEvent.KEYCODE_ENTER ||
                    event?.keyCode == android.view.KeyEvent.KEYCODE_NUMPAD_ENTER
                if (enter && event?.action == android.view.KeyEvent.ACTION_DOWN) return@setOnEditorActionListener true
                if (action == android.view.inputmethod.EditorInfo.IME_ACTION_DONE || enter) {
                    if (confirm.isEnabled) confirm.performClick()
                    true
                } else false
            }
            fun refresh() {
                confirm.isEnabled = answer() != null
                confirm.alpha = if (confirm.isEnabled) 1f else .45f
            }
            field.addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: android.text.Editable?) = refresh()
            })
            refresh()
        }
        when (kind) {
            "word_image", "image_word" -> {
                if (kind == "word_image") label(question.getString("word"), 34f, true).gravity = Gravity.CENTER
                else studyImage(image, "Hình cần chọn từ", caption(image))
                options(question.getJSONArray("options"))
            }
            "missing" -> {
                showHint()
                val pattern = grid(tiles = true)
                val original = question.getString("word")
                spellingHint(original, lesson.getString("id").hashCode() xor index).forEach { ch ->
                    pattern.addView(studyButton(ch.toString(), tile = true) {}.apply {
                        isEnabled = false
                        if (ch == '_') background = rounded(tint, 14)
                    })
                }
                input(original)
            }
            "recall" -> {
                showHint()
                val word = label(question.getString("word"), 26f, true)
                val page = layout
                val entry = column().apply { gravity = Gravity.CENTER_HORIZONTAL }
                layout.addView(entry)
                lateinit var ready: View
                fun reveal() {
                    if (isFinishing || isDestroyed || layout !== page || answered || ready.visibility != View.VISIBLE) return
                    ready.visibility = View.GONE
                    word.visibility = View.GONE
                    kindTitle.text = "Nhập từ"
                    layout = entry
                    input()
                    layout = page
                }
                ready = studyButton("Đã ghi nhớ") { reveal() }
                layout.addView(ready)
                studyHandler.postDelayed({ reveal() }, 3000L)
            }
            "letters" -> {
                showHint()
                val letters = question.getString("word")
                val slots = grid(tiles = true)
                val source = grid(tiles = true, gap = 8)
                val chosen = mutableListOf<Int>()
                lateinit var update: (Boolean, Boolean) -> Unit
                fun repaint() {
                    for (i in letters.indices) {
                        val slot = slots.getChildAt(i) as TextView
                        slot.text = chosen.getOrNull(i)?.let { letters[it].toString() } ?: "—"
                        slot.isEnabled = i < chosen.size
                        source.getChildAt(i).apply {
                            isEnabled = i !in chosen
                            alpha = if (isEnabled) 1f else .45f
                        }
                    }
                    update(chosen.isNotEmpty(), chosen.size == letters.length)
                }
                update = actions({ chosen.clear(); repaint() }) {
                    if (chosen.size == letters.length) submit(chosen.joinToString("") { letters[it].toString() })
                }
                for (i in letters.indices) {
                    slots.addView(studyButton("", tile = true) { chosen.removeAt(i); repaint() })
                    source.addView(studyButton(letters[i].toString(), tile = true) { chosen.add(i); repaint() })
                }
                repaint()
            }
            "meaning" -> {
                val word = question.getString("word")
                val prompt = LinearLayout(this).apply {
                    gravity = Gravity.CENTER
                    addView(textLabel(word, 40f, true).apply {
                        gravity = Gravity.CENTER
                    }, LinearLayout.LayoutParams(-2, -2, 1f))
                    addView(pronounceButton(word, hint = true), LinearLayout.LayoutParams(dp(64), dp(64)).apply {
                        leftMargin = dp(12)
                    })
                }
                layout.addView(prompt, LinearLayout.LayoutParams(-2, -2).apply {
                    topMargin = dp(32)
                    bottomMargin = dp(40)
                })
                val values = question.getJSONArray("options")
                if (values.length() == 3) {
                    val answers = StudyGrid(this, gap = 14, minimum = 72, fixedColumns = 1)
                    layout.addView(answers, LinearLayout.LayoutParams(-1, -2))
                    // Rotate repeated legacy choices without changing their submitted IDs.
                    for (position in 0 until values.length()) {
                        val i = if (singlePair) (position + index) % values.length() else position
                        val value = values.getString(i)
                        val meaning = caption(value).ifBlank { value }
                        if (StudyIllustrations.supports(value) && caption(value).isBlank()) {
                            studyImage(value, "Chọn hình ${position + 1}", "", answers) { submit(value) }
                        } else {
                            val key = ('A' + position).toString()
                            answers.addView(FrameLayout(this).apply {
                                clipChildren = false
                                addView(studyButton(meaning) { submit(value) }.apply {
                                    textSize = 23f
                                    setPadding(dp(56), dp(12), dp(56), dp(16))
                                    contentDescription = "$key. $meaning"
                                }, FrameLayout.LayoutParams(-1, -1))
                                addView(textLabel(key, 18f, true).apply {
                                    gravity = Gravity.CENTER
                                    translationZ = dp(5).toFloat()
                                    background = rounded(tint, 10)
                                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                                }, FrameLayout.LayoutParams(dp(36), dp(36), Gravity.CENTER_VERTICAL).apply {
                                    leftMargin = dp(14)
                                })
                            })
                        }
                    }
                    answers.addView(studyButton("Chưa biết") { submit("") })
                    return
                } else options(values)
            }
            "pairs" -> {
                // Preserve older grouped drafts whose answers are graded together.
                val words = question.getJSONArray("words")
                val values = question.getJSONArray("options")
                val pairs = grid(gap = 10, minimum = 58)
                val matches = IntArray(words.length()) { -1 }
                var active = 0
                lateinit var update: (Boolean, Boolean) -> Unit
                fun repaint() {
                    for (i in 0 until values.length()) {
                        val left = pairs.getChildAt(2 * i) as TextView
                        val right = pairs.getChildAt(2 * i + 1)
                        val owner = matches.indexOf(i)
                        left.text = words.optString(i) + if (i in matches.indices && matches[i] >= 0) "  ${matches[i]+1}" else ""

                        for (view in listOf(left, right)) {
                            val marked = if (view === left) i == active || matches.getOrNull(i)?.let { it >= 0 } == true else owner >= 0
                            val selectionChanged = view.isSelected != marked
                            view.isSelected = marked
                            if (view is android.widget.Button) {
                                if (selectionChanged) view.raised(marked, if (marked) GlassRole.FORWARD else GlassRole.NEUTRAL)
                            } else {
                                view.background = rounded(if (marked) tint else cardSurface, 14).apply {
                                    setStroke(dp(1), if (marked) accent else muted)
                                }
                            }
                        }
                    }
                    update(matches.any { it >= 0 }, matches.all { it >= 0 })
                }
                for (i in 0 until values.length()) {
                    pairs.addView(studyButton("") { active = i; repaint() }.apply {
                        if (i >= words.length()) visibility = View.INVISIBLE
                    })
                    val value = values.getString(i)
                    val choose = {
                        val previous = matches.indexOf(i)
                        if (previous >= 0) matches[previous] = -1
                        matches[active] = i
                        active = matches.indexOf(-1).takeIf { it >= 0 } ?: active
                        repaint()
                    }
                    if (StudyIllustrations.supports(value) && caption(value).isBlank()) {
                        studyImage(value, "Chọn hình ${i + 1}", "", pairs, choose)
                    } else {
                        pairs.addView(studyButton("${i + 1}. " + caption(value).ifBlank { value }, action = choose))
                    }
                }
                update = actions({ matches.fill(-1); active = 0; repaint() }) {
                    if (matches.all { it >= 0 }) submit(matches.joinToString("|") { values.getString(it) })
                }
                repaint()
            }
        }
        button("Chưa biết") { submit("") }
    }

    private fun confirmClose(lesson: org.json.JSONObject) {
        showGlassDialog("Đóng") {
            studyCall("cancel", org.json.JSONObject().put("id", lesson.getString("id"))) { finish() }
        }
    }

    private fun showGlassDialog(title: String, message: String? = null,
                                choices: List<String> = emptyList(), confirm: String = "Xác nhận",
                                onConfirm: (BooleanArray) -> Unit) {
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val checked = BooleanArray(choices.size)
        val card = column().apply {
            background = glassPanel(24)
            setPadding(dp(20), dp(20), dp(20), dp(20))
            accessibilityPaneTitle = title
            addView(textLabel(title, 22f, true).apply { gravity = Gravity.CENTER })
            message?.let {
                addView(textLabel(it).apply { setPadding(0, dp(12), 0, 0) })
            }
            if (choices.isNotEmpty()) {
                val list = column().apply {
                    choices.forEachIndexed { index, choice ->
                        addView(android.widget.CheckBox(this@ParentActivity).apply {
                            text = choice
                            setTextColor(ink)
                            buttonTintList = android.content.res.ColorStateList(
                                arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                                intArrayOf(accent, muted)
                            )
                            minHeight = dp(48)
                            setOnCheckedChangeListener { _, selected -> checked[index] = selected }
                        })
                    }
                }
                val listHeight = (resources.configuration.screenHeightDp * .40f).toInt().coerceAtLeast(48)
                if (choices.size * 48 > listHeight) {
                    addView(ScrollView(this@ParentActivity).apply { addView(list) },
                        LinearLayout.LayoutParams(-1, dp(listHeight)))
                } else addView(list)
            }
            addView(actionButton(confirm, true, GlassRole.FORWARD) {
                dialog.dismiss()
                onConfirm(checked)
            }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(16) })
            addView(actionButton("Hủy") { dialog.dismiss() },
                LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        }
        dialog.setContentView(ScrollView(this).apply { addView(card) })
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            addFlags(WindowManager.LayoutParams.FLAG_SECURE or WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setDimAmount(.30f)
        }
        dialog.show()
        val width = (resources.configuration.screenWidthDp - 32).coerceIn(1, 420)
        dialog.window?.setLayout(dp(width), WindowManager.LayoutParams.WRAP_CONTENT)
        card.animateModalEnter()
    }

    override fun onResume() {
        super.onResume()
        studyRetry?.let { LockService.active?.onStudyConnected = it }
        if (Build.VERSION.SDK_INT < 29) LockService.setParentInForeground(true)
        shownDay = -1
        updateClock()
        if (leavingForSettings) {
            leavingForSettings = false
            authenticate()
        }
    }

    override fun onTopResumedActivityChanged(isTopResumedActivity: Boolean) {
        super.onTopResumedActivityChanged(isTopResumedActivity)
        LockService.setParentInForeground(isTopResumedActivity)
    }

    override fun onPause() {
        LockService.active?.let { if (it.onStudyConnected === studyRetry) it.onStudyConnected = null }
        clockLabel?.removeCallbacks(clockTick)
        LockService.setParentInForeground(false)
        super.onPause()
    }

    override fun onStop() {
        super.onStop()
        if (!isFinishing && (LockService.active?.countdownMillis() ?: 0L) > 0L) {
            if (clockLabel == null || authDialog != null) showClock()
        } else if (authorized && !isFinishing) {
            authorized = false
            settingsDraft = null
            captureSettingsDraft = null
            authenticate(promptOnly = true)
        }
    }

    override fun onDestroy() {
        clearStudyRetry()
        studyHandler.removeCallbacksAndMessages(null)
        imagePool?.shutdownNow()
        speech?.shutdown()
        speech = null
        authDialog?.dismiss()
        authDialog = null
        worker.shutdownNow()
        super.onDestroy()
    }

    private var studyPage = false

    private fun render(title: String, maxWidth: Int = 480, learning: Boolean = false, close: (() -> Unit)? = null, feedback: Boolean = false) {
        settingsBack = null
        studyPage = learning
        layout = column().apply {
            if (studyPage) gravity = Gravity.CENTER_HORIZONTAL
            if (feedback || learning && close != null) {
                background = glassPanel(24)
                elevation = dp(4).toFloat()
                setPadding(dp(12), dp(12), dp(12), dp(24))
            }
        }
        val gutter = if (tabletLayout) 48 else 32
        val contentLimit = if (tabletLayout) (maxWidth * 1.35f).toInt() else maxWidth
        val width = (resources.configuration.screenWidthDp - gutter).coerceIn(1, contentLimit)
        setContentView(ScrollView(this).apply {
            background = glassBackdrop()
            isFillViewport = true
            addView(FrameLayout(this@ParentActivity).apply {
                setPadding(0, dp(26), 0, dp(26))
                addView(layout, FrameLayout.LayoutParams(dp(width), -2, Gravity.CENTER_HORIZONTAL))
            })
        })
        if (feedback) return
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, dp(10))
            if (close == null) addView(appLogoView(if (studyPage) 32 else 48))
            else addView(android.widget.ImageButton(context).apply {
                setImageResource(R.drawable.ic_glass_back)
                setColorFilter(GlassRole.NEUTRAL.textColor())
                background = referenceButtonGlass(GlassRole.NEUTRAL, compact = true, emphasized = false)
                setPadding(dp(10), dp(10), dp(10), dp(10))
                stateListAnimator = null
                contentDescription = "Đóng"
                setOnClickListener { close() }
            }, LinearLayout.LayoutParams(dp(48), dp(48)))
            addView(textLabel(title, if (studyPage) 20f else 24f, true).apply {
                gravity = Gravity.CENTER
                if (close == null) setPadding(dp(12), 0, 0, 0)
                else layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            })
            if (close != null) addView(View(context), LinearLayout.LayoutParams(dp(48), 1))
        }
        layout.addView(header)
        layout.fadeIn()
    }

    private fun renderMainBackdrop() {
        val subtitle = if (destination == GRANT) "Cài đặt thời gian sử dụng" else "Thiết lập nguyên tắc"
        render("Remote Timer Lock")
        label(subtitle, 18f, true).gravity = Gravity.CENTER
        label("Đang chờ xác nhận…", 14f).apply {
            gravity = Gravity.CENTER
            setTextColor(muted)
        }
    }

    private fun label(value: String, size: Float = 16f, bold: Boolean = false): TextView =
        textLabel(value, size, bold).also {
            it.setPadding(0, dp(7), 0, dp(7))
            if (studyPage) it.gravity = Gravity.CENTER
            layout.addView(it)
        }

    private fun button(value: String, primary: Boolean = false,
                       role: GlassRole = if (primary) GlassRole.ACCENT else GlassRole.NEUTRAL,
                       action: () -> Unit): android.widget.Button {
        val control = if (studyPage) studyButton(value, primary, role = role, action = action)
            else actionButton(value, primary, role, action)
        layout.addView(control, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(12)
        })
        return control
    }

    private fun compactStatus(lines: Int = 2): TextView = fixedStatusLabel(lines).also {
        it.setPadding(0, dp(7), 0, dp(7))
        if (studyPage) it.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        layout.addView(it)
    }

    private fun textInput(type: Int, value: String = "") = EditText(this).apply {
        isSingleLine = true
        inputType = type
        if ((type and InputType.TYPE_TEXT_VARIATION_PASSWORD) != 0) {
            transformationMethod = PasswordTransformationMethod.getInstance()
        }
        setText(value)
        setTextColor(ink)
        setHintTextColor(muted)
        setPadding(dp(12), dp(10), dp(12), dp(10))
        background = rounded(tint, 8)
        minHeight = dp(48)
    }

    private fun field(title: String, type: Int, value: String = "", maxWidth: Int? = null) = textInput(type, value).also {
        label(title).apply {
            val id = View.generateViewId()
            it.id = id
            labelFor = id
        }
        val width = maxWidth?.let { limit ->
            dp(((resources.configuration.screenWidthDp - 56)).toInt().coerceAtMost(limit))
        } ?: -1
        layout.addView(it, LinearLayout.LayoutParams(width, -2).apply { gravity = Gravity.CENTER_HORIZONTAL })
    }

    private fun authenticate(promptOnly: Boolean = false) {
        val saved = prefs.getString("pin", null)
        if (saved == null && !promptOnly) {
            enter()
            return
        }
        if (saved == null) {
            render("Remote Timer Lock")
            button("Tiếp tục", true) { enter() }
            return
        }
        if (!::layout.isInitialized) renderMainBackdrop()
        showAuthDialog(saved)
    }

    private fun showAuthDialog(saved: String) {
        if (authDialog?.isShowing == true || isFinishing || isDestroyed) return
        val dialog = Dialog(this)
        authDialog = dialog
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setCancelable(false)
        dialog.setCanceledOnTouchOutside(false)
        dialog.setOnKeyListener { _, keyCode, event ->
            if (keyCode == KeyEvent.KEYCODE_BACK) {
                if (event.action == KeyEvent.ACTION_UP) {
                    authDialog = null
                    dialog.dismiss()
                    if (clockLabel == null) finish()
                }
                true
            } else false
        }
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            setDimAmount(0.20f)
            setGravity(Gravity.CENTER)
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT)
            setSoftInputMode(
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                    WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
            )
        }

        val screenW = resources.configuration.screenWidthDp
        val dialogW = dp((screenW - 32).coerceIn(1, 400))
        val inset = dp(if (screenW <= 400) 20 else 24)
        val card = column().apply {
            background = glassPanel(24)
            elevation = dp(12).toFloat()
            setPadding(inset, inset, inset, inset)
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            addView(appLogoView(52))
            addView(textLabel("Mã quản lý", 24f, true).apply {
                gravity = Gravity.CENTER
                setPadding(dp(12), 0, 0, 0)
            })
        }
        card.addView(header)

        val fieldId = View.generateViewId()
        val credential = EditText(this).apply {
            id = fieldId
            isSingleLine = true
            inputType = PASSWORD
            transformationMethod = PasswordTransformationMethod.getInstance()
            imeOptions = EditorInfo.IME_ACTION_DONE
            textSize = 19f
            setTextColor(ink)
            setHintTextColor(muted)
            hint = "Nhập mã"
            contentDescription = "Mật khẩu hoặc PIN"
            minHeight = dp(60)
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = rounded(tint, 12)
        }
        credential.contentDescription = "Mã quản lý"
        card.addView(credential, LinearLayout.LayoutParams(-1, -2))

        val status = fixedStatusLabel(size = 16f).apply {
            setTextColor(errorInk)
            setPadding(0, dp(10), 0, dp(6))
        }
        card.addView(status)

        var verifying = false
        lateinit var confirmButton: android.widget.Button
        fun submitCredential() {
            if (verifying || isFinishing || isDestroyed || authDialog !== dialog) return
            if (SystemClock.elapsedRealtime() < retryAt) {
                status.text = "Chờ 30 giây sau lần nhập sai."
                return
            }
            val candidate = credential.text.toString()
            if (candidate.isEmpty()) {
                status.text = "Vui lòng nhập mã xác nhận."
                return
            }
            verifying = true
            confirmButton.isEnabled = false
            credential.text.clear()
            worker.execute {
                val matched = runCatching {
                    val bytes = Base64.decode(saved, Base64.NO_WRAP)
                    candidate.length in 1..128 && bytes.size > 16 && MessageDigest.isEqual(
                        bytes.copyOfRange(16, bytes.size),
                        derive(candidate, bytes.copyOf(16))
                    )
                }.getOrDefault(false)
                runOnUiThread {
                    verifying = false
                    confirmButton.isEnabled = true
                    if (isFinishing || isDestroyed || authDialog !== dialog) return@runOnUiThread
                    if (matched) {
                        retryAt = 0L
                        hideKeyboard(credential)
                        card.animateModalExit {
                            if (!isFinishing && !isDestroyed && authDialog === dialog) {
                                authDialog = null
                                dialog.dismiss()
                                enter()
                            }
                        }
                    } else {
                        retryAt = SystemClock.elapsedRealtime() + 30_000L
                        status.text = "Mã quản lý sai. Chờ 30 giây để thử lại."
                        credential.requestFocus()
                    }
                }
            }
        }

        confirmButton = actionButton("Xác nhận", true) { submitCredential() }.apply {
            minHeight = dp(54)
            textSize = 18f
        }
        card.addView(confirmButton, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })

        val cancelButton = actionButton("Quay lại") {
            hideKeyboard(credential)
            authDialog = null
            dialog.dismiss()
            if (clockLabel == null) finish()
        }.apply {
            minHeight = dp(54)
            textSize = 18f
        }
        card.addView(cancelButton, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })

        credential.setOnEditorActionListener { _, actionId, event ->
            val enterAction = actionId == EditorInfo.IME_ACTION_DONE ||
                (actionId == EditorInfo.IME_NULL && event?.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN)
            if (enterAction) {
                submitCredential()
                true
            } else false
        }
        credential.setOnKeyListener { _, keyCode, event ->
            if ((keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER) &&
                event.action == KeyEvent.ACTION_DOWN) {
                submitCredential()
                true
            } else false
        }

        val container = FrameLayout(this).apply {
            setPadding(dp(12), dp(12), dp(12), dp(12))
            addView(card, FrameLayout.LayoutParams(dialogW, -2, Gravity.CENTER))
        }
        val scroller = ScrollView(this).apply {
            isFillViewport = false
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            addView(container)
        }
        dialog.setContentView(scroller)
        dialog.show()
        card.animateModalEnter()
        credential.requestFocus()
    }

    private fun hideKeyboard(view: View) {
        getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(view.windowToken, 0)
    }

    private fun enter() {
        clockLabel?.removeCallbacks(clockTick)
        clockLabel = null
        authorized = true
        if (destination == GRANT) showGrant() else showSettings()
    }

    private fun derive(secret: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(secret.toCharArray(), salt, 150_000, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun showGrant(fromSettings: Boolean = false) {
        render("Cho phép sử dụng", 420)
        val row = LinearLayout(this).apply { gravity = Gravity.CENTER }
        layout.addView(row)
        val number = textInput(InputType.TYPE_CLASS_NUMBER).apply {
            contentDescription = "Thời gian sử dụng"
            gravity = Gravity.CENTER
            setText(prefs.getInt("grant_default_minutes", 30).coerceIn(1, 60).toString())
        }
        fun step(delta: Int) = stepButton(delta, if (delta < 0) "−15 phút" else "+15 phút") {
            val value = number.text.toString().toIntOrNull()?.coerceIn(1, 60) ?: 30
            number.setText((value + delta).coerceIn(1, 60).toString())
        }
        row.addView(step(-15), dp(60), dp(54))
        row.addView(number, LinearLayout.LayoutParams(0, dp(54), 1f))
        row.addView(step(15), dp(60), dp(54))
        if (fromSettings) label("Xác nhận sẽ thay lượt hiện tại. Thời gian đếm từ khi bấm Bắt đầu.", 14f)
        val status = compactStatus()
        button("Xác nhận", true) {
            if (!authorized) return@button
            val minutes = number.text.toString().toIntOrNull()
            val service = LockService.active
            if (minutes == null || minutes !in 1..60) {
                status.text = "1–60 phút"
            } else if (service == null) {
                status.text = serviceState()
            } else {
                service.prepareLocal(minutes)
                finish()
            }
        }
        button("Quay lại") {
            if (fromSettings && authorized) {
                hideKeyboard(number)
                showSettings()
            } else finish()
        }
        layout.isFocusableInTouchMode = true
        layout.requestFocus()
    }

    private fun serviceState(): String {
        if (LockService.active != null) return "Đã kết nối"
        val enabled = try {
            Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
        } catch (_: SecurityException) {
            return "Chưa kết nối. Hãy kiểm tra cài đặt trợ năng."
        }
        val component = ComponentName(this, LockService::class.java)
        return if (enabled.orEmpty().split(':').any { ComponentName.unflattenFromString(it) == component }) {
            if (preferences().getLong("service_gap", 0L) == 0L)
                preferences().edit().putLong("service_gap", System.currentTimeMillis()).apply()
            "Đã bật nhưng chưa kết nối. Nếu vẫn vậy sau vài giây, hãy tắt rồi bật lại dịch vụ trợ năng."
        } else "Chưa bật dịch vụ trợ năng trong Cài đặt."
    }

    private fun showServiceStatus() {
        val state = label("", bold = true)
        val update = { state.text = "Dịch vụ trợ năng · ${serviceState()}" }
        state.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) {
                LockService.connectionListeners.add(update)
                update()
            }
            override fun onViewDetachedFromWindow(view: View) {
                LockService.connectionListeners.remove(update)
            }
        })
        if (state.isAttachedToWindow) {
            LockService.connectionListeners.add(update)
            update()
        }
        if (Build.VERSION.SDK_INT < 30) return
        val history = label("", 14f).apply { visibility = View.GONE }
        button("Lần dừng gần nhất") {
            worker.execute {
                val exit = runCatching {
                    getSystemService(ActivityManager::class.java)
                        .getHistoricalProcessExitReasons(packageName, 0, 1).firstOrNull()
                }.getOrNull()
                val message = if (exit == null) "Không có dữ liệu từ Android." else {
                    val reason = when (exit.reason) {
                        ApplicationExitInfo.REASON_CRASH, ApplicationExitInfo.REASON_CRASH_NATIVE -> "ứng dụng gặp lỗi"
                        ApplicationExitInfo.REASON_ANR -> "ứng dụng không phản hồi"
                        ApplicationExitInfo.REASON_LOW_MEMORY -> "thiếu bộ nhớ"
                        ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "dùng quá nhiều tài nguyên"
                        ApplicationExitInfo.REASON_USER_REQUESTED -> "dừng theo yêu cầu người dùng hoặc hệ thống"
                        ApplicationExitInfo.REASON_PACKAGE_UPDATED -> "cập nhật ứng dụng"
                        else -> "mã Android ${exit.reason}"
                    }
                    val time = java.text.DateFormat.getDateTimeInstance().format(java.util.Date(exit.timestamp))
                    "Ứng dụng dừng lúc $time do $reason. Thời điểm này có thể khác lúc mất trợ năng."
                }
                runOnUiThread {
                    if (authorized && history.isAttachedToWindow) {
                        history.text = message
                        history.visibility = View.VISIBLE
                        update()
                    }
                }
            }
        }
    }

    private fun section(title: String, open: Boolean = false): LinearLayout {
        val group = if (title in listOf("Giao diện", "Đồng hồ nổi")) "Giao diện" else "Hệ thống"
        val existing = settingsPages.keys.firstOrNull { it.tag == group }
        val page = existing ?: LinearLayout(this).apply {
            orientation = if (splitSettings) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
            tag = group
            background = glassPanel()
            divided()
            repeat(if (splitSettings) 2 else 1) {
                addView(column().apply { divided() }, if (splitSettings) LinearLayout.LayoutParams(0, -2, 1f).apply {
                    setMargins(dp(5), 0, dp(5), 0)
                } else LinearLayout.LayoutParams(-1, -2))
            }
            val item = actionButton(group) { selectSettings(this) }
            settingsPages[this] = item
            settingsMenu.addView(item, LinearLayout.LayoutParams(0, -2, 1f).apply {
                setMargins(dp(4), dp(8), dp(4), dp(12))
            })
            settingsPane.addView(this)
            if (expanded == group || (open && selectedSettings == null)) selectedSettings = this
        }
        val secondColumn = title in listOf("Đồng hồ nổi", "Điều khiển", "Quyền")
        val container = page.getChildAt(if (splitSettings && secondColumn) 1 else 0) as LinearLayout
        return column().apply {
            setPadding(dp(12), dp(10), dp(12), dp(10))
            addView(textLabel(title, 18f, true))
            container.addView(this, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
        }
    }

    private fun reveal(body: LinearLayout) = selectSettings(body)

    private fun floatingSettings() {
        val positions = listOf(Gravity.TOP or Gravity.START, Gravity.TOP or Gravity.END,
            Gravity.BOTTOM or Gravity.START, Gravity.BOTTOM or Gravity.END)
        val names = listOf("Trên trái", "Trên phải", "Dưới trái", "Dưới phải")
        val icons = listOf(R.drawable.ic_clock_top_left, R.drawable.ic_clock_top_right,
            R.drawable.ic_clock_bottom_left, R.drawable.ic_clock_bottom_right)
        val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        layout.addView(row)
        val preview = textLabel("24:59", 18f, true).apply {
            background = rounded(tint)
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }
        val previewFrame = FrameLayout(this).apply {
            background = rounded(cardSurface, 14)
            contentDescription = "Xem trước đồng hồ nổi"
            addView(preview, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END))
        }
        row.addView(previewFrame, LinearLayout.LayoutParams(0, dp(106), 1f))
        val grid = column()
        row.addView(grid, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(6) })
        val buttons = mutableListOf<android.widget.Button>()
        fun refreshPreview() {
            preview.textSize = prefs.getInt("size", 18).toFloat()
            preview.alpha = prefs.getInt("opacity", 80) / 100f
            val corner = prefs.getInt("corner", Gravity.TOP or Gravity.END)
            preview.layoutParams = (preview.layoutParams as FrameLayout.LayoutParams).apply {
                gravity = corner
                setMargins(dp(5), dp(5), dp(5), dp(5))
            }
            buttons.forEachIndexed { index, b ->
                b.isSelected = positions[index] == corner
                b.clockPositionGlass()
                b.foreground.setTint(
                    (if (b.isSelected) GlassRole.FORWARD else GlassRole.NEUTRAL).textColor())
            }
            LockService.active?.refreshAppearance()
        }
        for (i in 0..1) {
            val line = LinearLayout(this)
            grid.addView(line, LinearLayout.LayoutParams(-2, -2).apply {
                if (i == 1) topMargin = dp(6)
            })
            for (j in 0..1) {
                val n = i * 2 + j
                val b = actionButton("") {
                    if (authorized) {
                        prefs.edit().putInt("corner", positions[n]).apply()
                        refreshPreview()
                    }
                }.apply {
                    contentDescription = names[n]
                    minWidth = 0
                    minHeight = 0
                    setPadding(0, 0, 0, 0)
                    foregroundGravity = Gravity.CENTER
                    foreground = getDrawable(icons[n])?.mutate()
                }
                line.addView(b, LinearLayout.LayoutParams(dp(48), dp(48)).apply {
                    if (j == 1) marginStart = dp(6)
                })
                buttons.add(b)
            }
        }
        fun step(key: String, title: String, min: Int, max: Int, default: Int, delta: Int, unit: String) {
            label("$title ($unit)")
            val controls = LinearLayout(this).apply { gravity = Gravity.CENTER }
            layout.addView(controls)
            val input = textInput(InputType.TYPE_CLASS_NUMBER, prefs.getInt(key, default).toString()).apply {
                gravity = Gravity.CENTER
                contentDescription = title
                filters = arrayOf(InputFilter.LengthFilter(3))
                imeOptions = EditorInfo.IME_ACTION_DONE
            }
            fun save(value: Int) {
                if (!authorized) return
                val bounded = value.coerceIn(min, max)
                prefs.edit().putInt(key, bounded).apply()
                input.setText(bounded.toString())
                refreshPreview()
            }
            controls.addView(stepButton(-delta, "− $title") { save((input.text.toString().toIntOrNull() ?: default)-delta) }, LinearLayout.LayoutParams(dp(48), -2))
            controls.addView(input, LinearLayout.LayoutParams(dp(76), -2))
            controls.addView(stepButton(delta, "+ $title") { save((input.text.toString().toIntOrNull() ?: default)+delta) }, LinearLayout.LayoutParams(dp(48), -2))
            input.setOnFocusChangeListener { _, focused -> if (!focused) save(input.text.toString().toIntOrNull() ?: default) }
            input.setOnEditorActionListener { _, action, _ ->
                if (action == EditorInfo.IME_ACTION_DONE) {
                    save(input.text.toString().toIntOrNull() ?: default); hideKeyboard(input); true
                } else false
            }
        }
        step("size", "Cỡ chữ", 12, 32, 18, 1, "sp")
        step("opacity", "Độ mờ", 10, 100, 80, 5, "%")
        refreshPreview()
    }

    private fun showSettings() {
        render("Cài đặt", if (splitSettings) 780 else 440)
        val root = layout
        settingsPages.clear()
        selectedSettings = null
        settingsFooter = null
        settingsMenu = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        settingsPane = column()
        layout = root
        if (!isConfigured()) label("Thiết lập lần đầu · Bật trợ năng, nhập token rồi hoàn tất.", 15f)
        if (isConfigured()) button("Cho phép sử dụng", true) {
            if (!authorized || updating) return@button
            settingsDraft = captureSettingsDraft?.invoke()
            captureSettingsDraft = null
            showGrant(fromSettings = true)
        }
        val menuWidth = actionGroupWidth(dp((resources.configuration.screenWidthDp - 32).coerceIn(1, 420)))
        root.addView(settingsMenu, LinearLayout.LayoutParams(menuWidth, -2).apply {
            gravity = Gravity.CENTER_HORIZONTAL
        })
        root.addView(settingsPane, LinearLayout.LayoutParams(-1, -2))
        val page = root
        layout = section("Giao diện")
        fun choices(key: String, names: List<String>, firstValue: Int = 0, default: Int = firstValue) {
            val group = StudyGrid(this, gap = 5, fixedColumns = names.size, minimum = 54)
            layout.addView(group)
            val current = (prefs.getInt(key, default) - firstValue).takeIf { it in names.indices }
                ?: (default - firstValue)
            names.forEachIndexed { i, name ->
                val control = actionButton(name, i == current) {
                    if (!authorized) return@actionButton
                    prefs.edit().putInt(key, firstValue + i).apply()
                    settingsDraft = captureSettingsDraft?.invoke()
                    expanded = "Giao diện"
                    applyPalette()
                    LockService.active?.refreshAppearance()
                    showSettings()
                }.apply {
                    contentDescription = name
                    isSelected = i == current
                    textSize = if (tabletLayout) 15f else 14f
                    minWidth = 0
                    setPadding(dp(4),0,dp(4),0)
                }
                group.addView(control)
            }
        }
        label("Bố cục")
        choices(DEVICE_LAYOUT, listOf("Tự động", "Điện thoại", "Máy tính bảng"), firstValue = -1)
        label("Chủ đề")
        choices("theme", listOf("Soft Blue", "Indigo", "Warm Neutral"))
        label("Chế độ")
        choices("mode", listOf("Theo hệ thống", "Sáng", "Tối"), firstValue = AUTO_MODE)
        layout = section("Đồng hồ nổi")
        floatingSettings()
        layout = page
        val remote = section("Kết nối", !isConfigured())
        layout = remote
        val previousUrl = prefs.getString("url", "").orEmpty()
        val previousToken = prefs.getString("token", "").orEmpty()
        val draft = settingsDraft
        settingsDraft = null
        prefs.getString("device_name", null)?.takeIf { it.isNotBlank() }?.let { label("Thiết bị · $it", bold = true) }
        val advanced = column().apply { visibility = View.GONE }
        fun openAdvanced() {
            advanced.visibility = View.VISIBLE
            reveal(remote)
        }
        if (isConfigured()) layout = advanced
        val token = field("Token", PASSWORD, draft?.token.orEmpty(), 300)
        token.filters = arrayOf(InputFilter.LengthFilter(128))
        label("Nhập token để tìm TX3 khi lưu. Để trống token để giữ cấu hình đã lưu.", 14f)
        layout = advanced
        val url = field("URL thủ công", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI,
            draft?.url ?: previousUrl.takeUnless { it == "auto" }.orEmpty(), 360)
        url.hint = "Tự động tìm trong LAN"
        label("Nhập URL để dùng HTTPS, Tailscale hoặc server cũ. Giữ URL và để trống token để dùng token đã lưu.", 14f)
        val localOnly = android.widget.CheckBox(this).apply { setTextColor(ink); text = "Chế độ cục bộ" }
        if (previousToken.isNotEmpty()) layout.addView(localOnly)
        val wifi = android.widget.CheckBox(this).apply { setTextColor(ink);
            text = "Kết nối LAN trực tiếp"
            isChecked = draft?.wifi ?: (previousUrl.isNotEmpty() &&
                prefs.getString("direct_wifi_url", null) == previousUrl)
        }
        layout.addView(wifi)
        label("Chỉ bật trên Wi-Fi tin cậy. Nếu WARP chặn LAN, hãy kiểm tra quyền mạng cục bộ. URL HTTP thủ công gửi token dạng rõ.", 14f)
        layout = remote
        val checkStatus = compactStatus()
        val check = actionButton("Kiểm tra kết nối", role = GlassRole.FORWARD) {
            if (!authorized || localOnly.isChecked) return@actionButton
            val address = url.text.toString().trim().ifEmpty { "auto" }
            if (address.startsWith("https://")) {
                checkStatus.text = "Địa chỉ HTTPS được kiểm tra khi lưu."
                return@actionButton
            }
            val secret = token.text.toString().trim().ifEmpty { previousToken }
            val direct = wifi.isChecked
            if (secret.isBlank() || (address != "auto" && address != previousUrl && token.text.isBlank())) {
                if (isConfigured()) openAdvanced()
                checkStatus.text = "Nhập token thiết bị."
                return@actionButton
            }
            if (!checkStatus.isEnabled) return@actionButton
            checkStatus.isEnabled = false
            checkStatus.text = "Đang tìm TX3…"
            worker.execute {
                val error = runCatching { findServer(Endpoint.parse(address, secret), direct) }.exceptionOrNull()
                runOnUiThread {
                    if (authorized && checkStatus.isAttachedToWindow) {
                        checkStatus.isEnabled = true
                        checkStatus.text = when (error) {
                            null -> "Đã xác minh TX3. Chọn Hoàn tất cài đặt để lưu."
                            is DiscoveryError -> error.message
                            is PairingError -> "TX3 từ chối xác minh. Kiểm tra token."
                            else -> "Kiểm tra IP, Wi-Fi, quyền LAN của VPN và server 2.3.0 trở lên."
                        }
                    }
                }
            }
        }
        layout.addView(check)
        val advancedToggle = button("Nâng cao") {
            advanced.visibility = if (advanced.visibility == View.GONE) View.VISIBLE else View.GONE
        }
        advancedToggle.accessibilityDelegate = object : View.AccessibilityDelegate() {
            override fun onInitializeAccessibilityNodeInfo(
                host: View, info: android.view.accessibility.AccessibilityNodeInfo
            ) {
                super.onInitializeAccessibilityNodeInfo(host, info)
                info.isSelected = advanced.visibility == View.VISIBLE
            }
        }
        layout.addView(advanced)
        layout = advanced
        val pollLabel = label("Chu kỳ liên lạc với máy chủ (giây): ${pollSeconds()}")
        label("Chu kỳ mới")
        val intervalRow = LinearLayout(this)
        layout.addView(intervalRow)
        val interval = textInput(InputType.TYPE_CLASS_NUMBER, draft?.interval.orEmpty()).apply {
            contentDescription = "Chu kỳ mới, giây"
            filters = arrayOf(InputFilter.LengthFilter(3))
        }
        intervalRow.addView(interval, LinearLayout.LayoutParams(dp(76), -2))
        label("10–120 giây", 14f)
        val pollStatus = compactStatus(1)
        fun saveInterval(): Boolean {
            val seconds = interval.text.toString().toIntOrNull()
            if (seconds == null || seconds !in 10..120) {
                pollStatus.text = "Nhập từ 10 đến 120 giây."
                return false
            }
            if (!prefs.edit().putInt("poll_seconds", seconds).commit()) {
                pollStatus.text = "Chưa lưu được chu kỳ."
                return false
            }
            interval.text.clear()
            pollLabel.text = "Chu kỳ liên lạc với máy chủ (giây): $seconds"
            pollStatus.text = "Đã lưu chu kỳ $seconds giây."
            LockService.active?.refreshSettings()
            return true
        }
        intervalRow.addView(actionButton("Lưu", role = GlassRole.START) { saveInterval() })

        layout = section("Điều khiển")
        label("Thời lượng mặc định khi cấp giờ", 16f, true)
        val defaultGrant = textInput(InputType.TYPE_CLASS_NUMBER,
            prefs.getInt("grant_default_minutes", 30).coerceIn(1, 60).toString()).apply {
            contentDescription = "Thời lượng mặc định, phút"
            filters = arrayOf(InputFilter.LengthFilter(2))
        }
        layout.addView(defaultGrant)
        val grantStatus = compactStatus(1)
        button("Lưu thời lượng", role = GlassRole.FORWARD) {
            if (authorized) {
                val minutes = defaultGrant.text.toString().toIntOrNull()
                if (minutes == null || minutes !in 1..60) grantStatus.text = "Nhập từ 1 đến 60 phút."
                else {
                    prefs.edit().putInt("grant_default_minutes", minutes).apply()
                    grantStatus.text = "Mặc định: $minutes phút."
                }
            }
        }
        layout = page
        showLockAndUpdate(advanced)
        val protection = section("Mã quản lý")
        layout = protection
        val hasCredential = prefs.contains("pin")
        val code = field("Mã mới", PASSWORD, draft?.code.orEmpty(), 260)
        code.filters = arrayOf(InputFilter.LengthFilter(32))
        val repeatCode = field("Nhập lại mã", PASSWORD, "", 260)
        repeatCode.filters = arrayOf(InputFilter.LengthFilter(32))
        captureSettingsDraft = {
            SettingsDraft(url.text.toString(), token.text.toString(), interval.text.toString(), code.text.toString(), wifi.isChecked)
        }
        label(if (hasCredential) "8–32 ký tự. Bỏ trống để giữ mã hiện tại."
            else "8–32 ký tự. Có thể bỏ trống.", 14f)
        val codeStatus = compactStatus(1)
        if (isConfigured()) button(if (hasCredential) "Đổi mã" else "Đặt mã", true) {
            if (!authorized) return@button
            val value = code.text.toString()
            if (value.length !in 8..32 || value.isBlank()) {
                codeStatus.text = "Nhập mã từ 8 đến 32 ký tự."
                return@button
            }
            if (value != repeatCode.text.toString()) { codeStatus.text = "Sai mã"; return@button }
            val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
            val saved = prefs.edit().putString("pin", Base64.encodeToString(
                salt + derive(value, salt), Base64.NO_WRAP)).commit()
            if (saved) { code.text.clear(); repeatCode.text.clear() }
            codeStatus.text = if (saved) "Đã lưu mã xác nhận." else "Không lưu được mã."
        }
        settingsFooter = column().also { settingsPane.addView(it) }
        layout = requireNotNull(settingsFooter)
        val status = fixedStatusLabel(lines = 3).apply { setPadding(0, dp(7), 0, dp(7)) }
        code.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                codeStatus.text = if (s.isNullOrEmpty() || (s.length in 8..32 && s.isNotBlank())) ""
                    else "Nhập mã từ 8 đến 32 ký tự."
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })
        status.text = LockService.active?.pairingError.orEmpty()
        var saving = false
        val grantAfterSave = android.widget.CheckBox(this).apply { setTextColor(ink);
            visibility = if (isConfigured()) View.GONE else View.VISIBLE
            text = "Cho phép sử dụng sau khi lưu"
            setTextColor(ink)
        }
        layout.addView(grantAfterSave)
        button(if (isConfigured()) "Lưu thay đổi" else "Hoàn tất cài đặt", true) {
            if (!authorized || saving) return@button
            val service = LockService.active
            if (service == null) {
                status.text = serviceState()
                return@button
            }
            val enteredUrl = url.text.toString().trim()
            val enteredToken = token.text.toString().trim()
            if (enteredUrl.isNotEmpty() && enteredUrl != previousUrl && enteredToken.isEmpty()) {
                openAdvanced()
                status.text = "Nhập lại token khi đổi địa chỉ thủ công."
                return@button
            }
            val endpoint = try {
                if (localOnly.isChecked || (enteredUrl.isEmpty() && enteredToken.isEmpty() && previousToken.isEmpty())) null else Endpoint.parse(
                    enteredUrl.ifEmpty { "auto" }, enteredToken.ifEmpty { previousToken })
            } catch (_: Exception) {
                openAdvanced()
                status.text = "Dùng URL HTTP với IP LAN riêng hoặc URL HTTPS, cùng token thiết bị."
                return@button
            }
            val value = if (isConfigured()) "" else code.text.toString()
            if (value.isNotEmpty() && (value.length !in 8..32 || value.isBlank())) {
                reveal(protection)
                codeStatus.text = "Nhập mã từ 8 đến 32 ký tự."
                return@button
            }
            if (value.isNotEmpty() && value != repeatCode.text.toString()) {
                reveal(protection); codeStatus.text = "Sai mã"; return@button
            }
            if (interval.text.isNotEmpty() && !saveInterval()) { openAdvanced(); return@button }
            val directWifi = wifi.isChecked && endpoint?.cleartext == true
            val changed = endpoint?.url.orEmpty() != previousUrl || endpoint?.token.orEmpty() != previousToken
            val edit = prefs.edit().putBoolean("configured", true)
            if (directWifi) edit.putString("direct_wifi_url", endpoint?.url)
            else edit.remove("direct_wifi_url")
            if (changed) edit.remove("paused_ms").remove("timer_at").remove("diagnostics").putLong("last_exit", System.currentTimeMillis())
            if (endpoint == null) edit.remove("device_name").remove("url").remove("token")
            else edit.putString("url", endpoint.url).putString("token", endpoint.token)
            if (endpoint?.token.orEmpty() != previousToken) edit.remove("applied").remove("source")
            if (value.isNotEmpty()) {
                val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
                edit.putString("pin", Base64.encodeToString(salt + derive(value, salt), Base64.NO_WRAP))
            }
            fun finishSettings() {
                if (!edit.commit()) {
                    status.text = "Không lưu được cài đặt."
                    return
                }
                service.configurationFinished(changed)
                if (grantAfterSave.isChecked) {
                    showGrant(fromSettings = true)
                } else {
                    showSettings()
                    selectSettings(settingsPages.keys.firstOrNull { it.tag == "Hệ thống" })
                    android.widget.Toast.makeText(this, "Đã lưu cài đặt", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
            if (endpoint == null) {
                finishSettings()
                return@button
            }
            val client = runCatching { clientId() }.getOrNull()
            if (client == null) {
                status.text = "Không lưu được mã nhận diện máy."
                return@button
            }
            saving = true
            status.text = "Đang kiểm tra token…"
            worker.execute {
                val result = runCatching { register(endpoint, client, directWifi) }
                runOnUiThread {
                    saving = false
                    if (isFinishing || isDestroyed || !authorized || !status.isAttachedToWindow) return@runOnUiThread
                    val issue = result.exceptionOrNull()
                    if (issue == null) {
                        val name = result.getOrNull().orEmpty()
                        edit.putString("device_name", name)
                        if (name.isNotBlank()) android.widget.Toast.makeText(this, "Đã kết nối · $name", android.widget.Toast.LENGTH_LONG).show()
                        finishSettings()
                    }
                    else status.text = (issue as? PairingError)?.message
                        ?: (issue as? DiscoveryError)?.message
                        ?: if (endpoint.cleartext && vpnActive()) "Kiểm tra Wi-Fi và quyền truy cập LAN của VPN."
                        else "Không kết nối được máy chủ. Kiểm tra URL và mạng."
                }
            }
        }
        layout.addView(status)
        layout = root
        button("Quay lại") { finish() }
        selectSettings(selectedSettings ?: settingsPages.keys.firstOrNull())
        expanded = ""
        layout = root
    }

    private fun showLockAndUpdate(advanced: LinearLayout) {
        val page = layout
        layout = advanced
        val exceptions = prefs.getStringSet("lock_exceptions", emptySet()).orEmpty()
        label("Chọn ứng dụng ngoại lệ")
        button("Mở danh sách") {
            if (!authorized) return@button
            val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val home = packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
                .map { it.activityInfo.packageName }.toSet()
            val installed = packageManager.queryIntentActivities(launcher, 0)
                .filter { it.activityInfo.packageName != packageName && it.activityInfo.packageName !in home }
                .associate { it.activityInfo.packageName to it.loadLabel(packageManager).toString() }
            val candidates = installed.filterKeys { it !in exceptions }.entries.sortedBy { it.value }
            showGlassDialog("Ứng dụng trên thiết bị", choices = candidates.map { it.value },
                confirm = "Thêm") { checked ->
                if (authorized) {
                    val additions = candidates.filterIndexed { index, _ -> checked[index] }.map { it.key }
                    saveExceptions(exceptions + additions)
                }
            }
        }
        if (exceptions.isEmpty()) label("Chưa có ứng dụng ngoại lệ.", 14f)
        val installed = exceptions.associateWith { pkg ->
            runCatching { packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString() }
                .getOrDefault(pkg)
        }
        for (id in exceptions.sortedBy { installed[it] ?: it }) {
            val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            row.addView(textLabel(installed[id] ?: id), LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(compactAction(R.drawable.ic_glass_trash, "Xóa ${installed[id] ?: id}") {
                if (authorized) saveExceptions(exceptions - id)
            }, dp(48), dp(48))
            layout.addView(row)
        }
        layout.addView(android.widget.CheckBox(this).apply { setTextColor(ink);
            text = "Tạm dừng media"
            isChecked = prefs.getBoolean("pause_media", false)
            setOnCheckedChangeListener { _, enabled ->
                if (authorized) prefs.edit().putBoolean("pause_media", enabled).apply()
            }
        })
        layout = section("Quyền", LockService.active == null)
        val permissionRow = LinearLayout(this).apply { gravity = Gravity.CENTER }
        layout.addView(permissionRow)
        val media = getSystemService(android.app.NotificationManager::class.java)
            .isNotificationListenerAccessGranted(ComponentName(this, MediaPauseAccess::class.java))
        fun permission(icon: Int, title: String, granted: Boolean, action: () -> Unit) {
            permissionRow.addView(permissionControl(icon, title, granted, action),
                LinearLayout.LayoutParams(0, -2, 1f))
        }
        permission(R.drawable.ic_glass_media, "Quyền điều khiển media", media) {
            openSystem(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        permission(R.drawable.ic_glass_access, "Trợ năng", LockService.active != null) {
            openSystem(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        showDeviceAdmin(permissionRow)
        layout = advanced
        label("Chẩn đoán", 16f, true)
        showServiceStatus()
        layout = page
        layout = section("Cập nhật")
        label("Phiên bản hiện tại: ${apkVersion()}")
        val status = compactStatus()
        val update = actionButton("Tải và cài đặt", true, GlassRole.START) {
            if (!authorized || updating) return@actionButton
            val release = availableApk ?: return@actionButton
            if (!packageManager.canRequestPackageInstalls()) {
                openSystem(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
                return@actionButton
            }
            updating = true
            status.text = "Đang tải và xác minh APK…"
            worker.execute {
                val result = runCatching { downloadApk(release) }
                val session = if (result.isSuccess) runCatching { stageUpdate() }.getOrNull() else null
                runOnUiThread {
                    updating = false
                    if (isFinishing || isDestroyed || !authorized || !status.isAttachedToWindow) {
                        session?.use { runCatching { it.abandon() } }
                        return@runOnUiThread
                    }
                    if (result.isFailure) recordError("ota_download")
                    status.text = if (result.isSuccess) "Xác nhận trên Android."
                        else (result.exceptionOrNull() as? ApkUpdateException)?.message ?: "Không tải hoặc xác minh được APK."
                    session?.use {
                        if (runCatching { confirmUpdate(it) }.isSuccess) return@runOnUiThread
                        runCatching { it.abandon() }
                    }
                    if (result.isSuccess) {
                        runCatching { startActivity(apkInstallIntent()) }.onFailure {
                            recordError("ota_install")
                            status.text = "Không mở được trình cài APK."
                        }
                    }
                }
            }
        }
        update.visibility = if (availableApk == null) android.view.View.INVISIBLE else android.view.View.VISIBLE
        button("Kiểm tra cập nhật", role = GlassRole.FORWARD) {
            if (!authorized || updating) return@button
            updating = true
            status.text = "Đang kiểm tra…"
            worker.execute {
                val result = runCatching { findApkRelease(apkVersion()) }
                runOnUiThread {
                    updating = false
                    if (isFinishing || isDestroyed || !authorized || !status.isAttachedToWindow) return@runOnUiThread
                    if (result.isFailure) recordError("ota_check")
                    availableApk = result.getOrNull()
                    update.visibility = if (availableApk == null) android.view.View.INVISIBLE else android.view.View.VISIBLE
                    status.text = when {
                        result.isFailure -> "Không kiểm tra được bản cập nhật."
                        availableApk == null -> "Chưa có APK mới."
                        else -> "Có bản cập nhật ${availableApk?.tag}."
                    }
                }
            }
        }
        layout.addView(update)
        layout = page
    }

    private fun saveExceptions(exceptions: Set<String>) {
        settingsDraft = captureSettingsDraft?.invoke()
        expanded = "Hệ thống"
        prefs.edit().putStringSet("lock_exceptions", exceptions.toSet()).apply()
        LockService.active?.refreshSettings()
        showSettings()
    }

    private data class SettingsDraft(val url: String, val token: String, val interval: String, val code: String, val wifi: Boolean)

    private fun openSystem(intent: Intent) {
        leavingForSettings = true
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            leavingForSettings = false
            label("Hệ thống không có màn hình cấp quyền này.")
        } catch (_: SecurityException) {
            leavingForSettings = false
            label("Hệ thống không cho mở màn hình cấp quyền này.")
        }
    }

    private fun permissionControl(icon: Int, title: String, granted: Boolean, action: () -> Unit) =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            val badge = if (granted) "Bật" else "Tắt"
            addView(compactAction(icon, "$title: $badge",
                if (granted) GlassRole.FORWARD else GlassRole.NEUTRAL, action).apply {
                isSelected = granted
            }, LinearLayout.LayoutParams(dp(48), dp(48)))
            addView(textLabel(badge, 13f).apply {
                gravity = Gravity.CENTER
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                setTextColor(if (granted) successInk else errorInk)
            })
        }

    private fun showDeviceAdmin(host: LinearLayout) {
        val manager = getSystemService(DevicePolicyManager::class.java)
        if (manager == null || !packageManager.hasSystemFeature(PackageManager.FEATURE_DEVICE_ADMIN)) {
            label("Bảo vệ · Thiết bị không hỗ trợ Device Admin")
            return
        }
        if (manager.isDeviceOwnerApp(packageName) || manager.isProfileOwnerApp(packageName)) {
            label("Bảo vệ · Do chế độ thiết bị được quản lý kiểm soát")
            return
        }
        val receiver = ComponentName(this, TimerAdminReceiver::class.java)
        if (manager.isAdminActive(receiver)) {
            host.addView(permissionControl(R.drawable.ic_glass_shield, "Chống gỡ cài đặt", true) {
                showGlassDialog("Tắt bảo vệ chống gỡ?",
                    message = "Sau đó bạn có thể gỡ ứng dụng trong Cài đặt hệ thống.",
                    confirm = "Tắt bảo vệ") {
                    if (authorized) {
                        manager.removeActiveAdmin(receiver)
                        authorized = false
                        authenticate()
                    }
                }
            },
                LinearLayout.LayoutParams(0, -2, 1f))
        } else {
            host.addView(permissionControl(R.drawable.ic_glass_shield, "Chống gỡ cài đặt", false) {
                openSystem(Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                    .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, receiver)
                    .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, getString(R.string.admin_description)))
            },
                LinearLayout.LayoutParams(0, -2, 1f))
        }
    }

    companion object {
        internal const val DESTINATION = "destination"
        internal const val SETTINGS = "settings"
        internal const val GRANT = "grant"
        internal const val STUDY = "study"
        private const val PASSWORD = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        private var retryAt = 0L
    }
}
