package io.github.blamag999.remotetimerlock

import android.app.Activity
import android.app.AlertDialog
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
    private val splitSettings get() = resources.configuration.screenWidthDp >= 760

    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

    private fun selectSettings(body: LinearLayout?) {
        selectedSettings = body
        settingsMenu.visibility = if (splitSettings || body == null) View.VISIBLE else View.GONE
        settingsPane.visibility = if (body == null) View.GONE else View.VISIBLE
        for ((page, item) in settingsPages) {
            page.visibility = if (page == body) View.VISIBLE else View.GONE
            item.isSelected = page == body
        }
        settingsFooter?.visibility = if (body?.tag == "Hệ thống" || body?.tag == "Điều khiển") View.VISIBLE else View.GONE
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
        val wide = resources.configuration.screenWidthDp >= 820
        val columns = LinearLayout(this).apply {
            orientation = if (wide) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        }
        page.addView(columns)
        fun card() = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(tint, 16)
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
                    pen.color = accent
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
        render("Học từ vựng", 400)
        label("Đang tải…")
        button("Quay lại") { finish() }
        worker.execute {
            val result = runCatching { studyRequest(action, payload) }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                result.onSuccess(done).onFailure {
                    render("Học từ vựng", 400)
                    label("Chưa liên lạc được với TX3. Kiểm tra Wi-Fi và thử lại.")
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
            render("Học từ vựng", 420)
            if (data.has("learner_id")) {
                walletControls(data)
                button("Học từ vựng", true) { showStudy() }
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
                    LockService.active?.requestPoll()
                    finish()
                } else {
                    render("Học từ vựng", 420)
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
                if (draft != null && draft.optString("id") == result.getString("id") &&
                    draft.optInt("index") == studyAnswers.length()) sendAnswer(draft)
                else {
                    prefs.edit().remove("pending_answer").apply()
                    showStudyQuestion()
                }
            } else {
                render("Học từ vựng", 400)
                label(result.optString("message"))
                button("Quay lại") { finish() }
            }
        }
    }

    private fun finishStudy() {
        val payload = org.json.JSONObject().put("id", requireNotNull(studyLesson).getString("id"))
            .put("answers", studyAnswers)
        studyCall("submit", payload) { result ->
            render("Kết quả", 400)
            if (result.has("score")) {
                label("${result.getInt("score")}/10", 26f, true)
                val reward = result.getInt("reward")
                if (reward > 0) label("+$reward phút", 22f, true)
                else label(if (result.getInt("used") >= 30) "Đạt giới hạn ngày" else "Cần 8/10")
                walletControls(result)
                button("Học tiếp") { showStudy() }
            }
            if (result.has("message")) label(result.getString("message"))
            result.optJSONObject("review")?.let { review ->
                if (review.length() > 0) label("Nghĩa", 18f, true)
                review.keys().asSequence().sorted().forEach { word ->
                    val pos = result.optJSONObject("pos")?.optString(word).orEmpty()
                    button(listOf(word, pos, review.getString(word)).filter { it.isNotBlank() }.joinToString(" · ")) {
                        speech?.speak(word, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, word)
                    }
                }
            }
            button("Đóng", true) { finish() }
        }
    }

    private fun studyImage(value: String, description: String, caption: String, host: LinearLayout = layout, choose: (() -> Unit)? = null) {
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
        host.addView(slot, if (host === layout) LinearLayout.LayoutParams(-1, -2)
            else LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(4), dp(4), dp(4), dp(4)) })
        val control = actionButton("Đang tải…") { choose?.invoke() }
        control.isEnabled = false
        slot.addView(control, LinearLayout.LayoutParams(-2, -2))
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
                        picture.background = rounded(tint, 14)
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

    private fun sendAnswer(payload: org.json.JSONObject) {
        studyCall("answer", payload) { result ->
            prefs.edit().remove("pending_answer").apply()
            if (!result.has("correct")) {
                studyHome()
                return@studyCall
            }
            studyAnswers.put(result.getString("value"))
            studyMarks.put(result.getBoolean("correct"))
            val word = result.getString("word")
            render(if (result.getBoolean("correct")) "Chính xác!" else "Chưa đúng", 420)
            label(listOf(word, result.optString("pos"), result.optString("meaning"))
                .filter { it.isNotBlank() }.joinToString(" · "), 22f, true)
            val speaker = actionButton("▶") {
                speech?.speak(word, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, word)
            }
            speaker.contentDescription = "Phát âm $word"
            layout.addView(speaker)
            button(if (studyAnswers.length() == 10) "Xem kết quả" else "Tiếp tục", true) { showStudyQuestion() }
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
        val kind = question.getString("kind")
        render("Học từ vựng", 400)
        label("${index + 1}/10", 16f, true)
        val track = LinearLayout(this)
        repeat(10) { n ->
            val done = n < studyMarks.length()
            val correct = studyMarks.optBoolean(n)
            val symbol = if (done) (if (correct) "✓" else "×") else if (n == index) "●" else "–"
            track.addView(textLabel(symbol, 15f, true).apply {
                gravity = Gravity.CENTER
                contentDescription = "${n+1}/10 " + if (done) (if (correct) "Chính xác!" else "Chưa đúng") else symbol
                setTextColor(if (done) (if (correct) successInk else errorInk) else ink)
                background = rounded(if (n == index) tint else surface, 4)
            }, LinearLayout.LayoutParams(0, -2, 1f))
        }
        layout.addView(track, LinearLayout.LayoutParams(-1, -2))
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
        fun options(values: org.json.JSONArray, choose: (Int, String) -> Unit) {
            var row = layout
            val images = (0 until values.length()).all { StudyIllustrations.supports(values.getString(it)) }
            for (i in 0 until values.length()) {
                if (images && i % 2 == 0) {
                    row = LinearLayout(this)
                    layout.addView(row, LinearLayout.LayoutParams(-1, -2))
                }
                val value = values.getString(i)
                studyImage(value, "Chọn hình ${i + 1}", caption(value), row) { choose(i, value) }
            }
        }
        fun input(letterCount: Int) {
            val field = textInput(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS).apply {
                filters = arrayOf(InputFilter.LengthFilter(letterCount))
            }
            layout.addView(field)
            button("Xác nhận", true) {
                if (field.text.isNotBlank()) {
                    hideKeyboard(field)
                    submit(field.text.toString())
                }
            }
        }
        when (kind) {
            "word_image", "image_word" -> {
                label(if (kind == "word_image") "Chọn hình" else "Chọn từ")
                if (kind == "word_image") label(question.getString("word"), 34f, true).gravity = Gravity.CENTER
                else studyImage(image, "Hình cần chọn từ", caption(image))
                options(question.getJSONArray("options")) { _, value -> submit(value) }
            }
            "missing" -> {
                label("Điền chữ")
                showHint()
                label(question.getString("word"), 32f, true).gravity = Gravity.CENTER
                input(1)
            }
            "recall" -> {
                label("Ghi nhớ")
                showHint()
                val word = label(question.getString("word"), 26f, true)
                val page = layout
                val field = column()
                layout.addView(field)
                studyHandler.postDelayed({
                    if (!isFinishing && !isDestroyed && layout === page && !answered) {
                        word.text = "Nhập từ"
                        layout = field
                        input(24)
                        layout = page
                    }
                }, 3500L)
            }
            "letters" -> {
                label("Xếp chữ")
                showHint()
                val output = label("", 22f, true)
                val letters = question.getString("word")
                val controls = mutableListOf<android.widget.Button>()
                val value = StringBuilder()
                for (batch in letters.chunked(6)) {
                    val row = LinearLayout(this).apply { gravity = Gravity.CENTER }
                    layout.addView(row)
                    for (letter in batch) {
                        lateinit var tile: android.widget.Button
                        tile = actionButton(letter.toString()) {
                            tile.isEnabled = false
                            output.text = value.append(letter).toString()
                        }
                        tile.minWidth = dp(40)
                        row.addView(tile, LinearLayout.LayoutParams(0, -2, 1f))
                        controls.add(tile)
                    }
                }
                button("Xóa") {
                    value.clear()
                    output.text = ""
                    controls.forEach { it.isEnabled = true }
                }
                button("Xác nhận", true) { if (value.length == letters.length) submit(value.toString()) }
            }
            "pairs", "meaning" -> {
                label(if (kind == "pairs") "Ghép cặp" else "Chọn nghĩa")
                label(question.getString("word"), 26f, true)
                options(question.getJSONArray("options")) { _, value -> submit(value) }
            }
        }
        button("Chưa biết") { submit("") }
        button("Đóng") {
            AlertDialog.Builder(this).setTitle("Đóng")
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Xác nhận") { _, _ ->
                    studyCall("cancel", org.json.JSONObject().put("id", lesson.getString("id"))) { finish() }
                }.show()
        }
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

    private fun render(title: String, maxWidth: Int = 480) {
        settingsBack = null
        layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        val width = (resources.configuration.screenWidthDp - 32).coerceIn(1, maxWidth)
        setContentView(ScrollView(this).apply {
            setBackgroundColor(surface)
            isFillViewport = true
            addView(FrameLayout(this@ParentActivity).apply {
                setPadding(0, dp(26), 0, dp(26))
                addView(layout, FrameLayout.LayoutParams(dp(width), -2, Gravity.CENTER_HORIZONTAL))
            })
        })
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, dp(10))
            addView(appLogoView(48))
            addView(textLabel(title, 24f, true).apply {
                setPadding(dp(12), 0, 0, 0)
            })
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
            layout.addView(it)
        }

    private fun button(value: String, primary: Boolean = false, action: () -> Unit) {
        layout.addView(actionButton(value, primary, action), LinearLayout.LayoutParams(-2, -2).apply {
            gravity = Gravity.CENTER_HORIZONTAL
        })
    }

    private fun compactStatus(lines: Int = 2): TextView = label("", 14f).apply {
        setLines(lines)
        setTextColor(muted)
        accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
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
        val dialogW = dp((screenW * 0.90f).toInt().coerceIn(280, 400))
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(surface, 24)
            elevation = dp(12).toFloat()
            setPadding(dp(26), dp(24), dp(26), dp(24))
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(appLogoView(52))
            addView(textLabel("Mã quản lý", 28f, true).apply {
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
            hint = "Nhập mã xác nhận"
            contentDescription = "Mật khẩu hoặc PIN"
            minHeight = dp(60)
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = rounded(tint, 12)
        }
        card.addView(textLabel("Mật khẩu hoặc PIN", 19f).apply {
            labelFor = fieldId
            setPadding(0, dp(18), 0, dp(8))
        })
        card.addView(credential, LinearLayout.LayoutParams(-1, -2))

        val status = textLabel("", 16f).apply {
            setTextColor(errorInk)
            minLines = 2
            setPadding(0, dp(10), 0, dp(6))
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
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
            minHeight = dp(60)
            textSize = 18f
        }
        card.addView(confirmButton, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })

        val cancelButton = actionButton("Quay lại") {
            hideKeyboard(credential)
            authDialog = null
            dialog.dismiss()
            if (clockLabel == null) finish()
        }.apply {
            minHeight = dp(56)
            textSize = 17f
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
            setText("30")
        }
        fun step(delta: Int) = actionButton(if (delta < 0) "−" else "+") {
            val value = number.text.toString().toIntOrNull()?.coerceIn(1, 60) ?: 30
            number.setText((value + delta).coerceIn(1, 60).toString())
        }.apply { contentDescription = if (delta < 0) "−15 phút" else "+15 phút" }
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
        button("Xem lần dừng ứng dụng gần nhất") {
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
        val group = when (title) {
            "Đồng hồ nổi", "Điều khiển", "Bảo mật" -> "Điều khiển"
            "Giao diện", "Học tập" -> title
            else -> "Hệ thống"
        }
        val existing = settingsPages.keys.firstOrNull { it.tag == group }
        val body = existing ?: column().apply {
            tag = group
            setPadding(dp(8), dp(8), dp(8), dp(16))
        }
        body.addView(textLabel(title, 20f, true))
        if (existing != null) {
            if (open && selectedSettings == null) selectedSettings = body
            return body
        }
        val item = actionButton(group) { selectSettings(body) }
        item.gravity = Gravity.START or Gravity.CENTER_VERTICAL
        settingsPages[body] = item
        settingsMenu.addView(item, LinearLayout.LayoutParams(-1, -2))
        settingsPane.addView(body)
        if (expanded == group || (open && selectedSettings == null)) selectedSettings = body
        return body
    }

    private fun reveal(body: LinearLayout) = selectSettings(body)

    private fun floatingSettings() {
        val preview = label("24:59", bold = true).apply {
            setTextColor(ink)
            background = rounded(tint)
        }
        fun refreshPreview() {
            preview.textSize = prefs.getInt("size", 18).toFloat()
            preview.alpha = prefs.getInt("opacity", 80) / 100f
            preview.gravity = prefs.getInt("corner", Gravity.TOP or Gravity.END)
            preview.height = dp(86)
        }
        fun choice(key: String, title: String, names: List<String>, values: List<Int>) {
            fun caption() = "$title · " + names[values.indexOf(prefs.getInt(key, values.first())).coerceAtLeast(0)]
            lateinit var control: android.widget.Button
            control = actionButton(caption()) {
                AlertDialog.Builder(this).setTitle(title).setItems(names.toTypedArray()) { _, i ->
                    if (authorized) {
                        prefs.edit().putInt(key, values[i]).apply()
                        control.text = caption()
                        refreshPreview()
                    }
                }.show()
            }
            layout.addView(control)
        }
        fun slider(key: String, title: String, min: Int, max: Int, default: Int, unit: String) {
            val caption = label("")
            val bar = android.widget.SeekBar(this)
            bar.max = max - min
            bar.progress = prefs.getInt(key, default).coerceIn(min, max) - min
            bar.contentDescription = title
            caption.text = "$title · ${bar.progress + min}$unit"
            layout.addView(bar)
            bar.setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(view: android.widget.SeekBar, progress: Int, fromUser: Boolean) {
                    val value = progress + min
                    caption.text = "$title · $value$unit"
                    if (key == "size") preview.textSize = value.toFloat() else preview.alpha = value / 100f
                    if (fromUser && authorized) prefs.edit().putInt(key, value).apply()
                }
                override fun onStartTrackingTouch(view: android.widget.SeekBar) = Unit
                override fun onStopTrackingTouch(view: android.widget.SeekBar) = Unit
            })
        }
        slider("size", "Cỡ chữ", 12, 32, 18, " sp")
        slider("opacity", "Độ hiển thị", 10, 100, 80, "%")
        choice("corner", "Vị trí", listOf("Trên phải", "Trên trái", "Dưới phải", "Dưới trái"),
            listOf(Gravity.TOP or Gravity.END, Gravity.TOP or Gravity.START,
                Gravity.BOTTOM or Gravity.END, Gravity.BOTTOM or Gravity.START))
        refreshPreview()
    }

    private fun showSettings() {
        render("Cài đặt", if (splitSettings) 940 else 380)
        val root = layout
        settingsPages.clear()
        selectedSettings = null
        settingsFooter = null
        settingsMenu = column()
        settingsPane = column()
        val columns = LinearLayout(this).apply {
            orientation = if (splitSettings) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        }
        root.addView(columns)
        columns.addView(settingsMenu, LinearLayout.LayoutParams(if (splitSettings) dp(265) else -1, -2))
        columns.addView(settingsPane,
            LinearLayout.LayoutParams(if (splitSettings) 0 else -1, -2, if (splitSettings) 1f else 0f))
        settingsPane.addView(actionButton("‹ Cài đặt") { selectSettings(null) }.apply {
            visibility = if (splitSettings) View.GONE else View.VISIBLE
        }, LinearLayout.LayoutParams(-2, -2))
        settingsBack = {
            if (!splitSettings && selectedSettings != null) {
                selectSettings(null)
                true
            } else false
        }
        layout = settingsMenu
        val page = settingsMenu
        prefs.getString("device_name", null)?.takeIf { it.isNotBlank() }?.let { label(it, 20f, true) }
        if (!isConfigured()) label("Thiết lập lần đầu · Bật trợ năng, nhập token rồi hoàn tất.", 15f)
        if (isConfigured()) {
            button("Cho phép sử dụng", true) {
                if (!authorized || updating) return@button
                settingsDraft = captureSettingsDraft?.invoke()
                captureSettingsDraft = null
                showGrant(fromSettings = true)
            }
        }
        section("Điều khiển")
        layout = section("Học tập")
        button("Học từ vựng") { if (authorized) studyHome() }
        layout = section("Giao diện")
        fun choice(key: String, title: String, names: List<String>) {
            val current = prefs.getInt(key, 0)
            button("$title · ${names[current]}") {
                if (!authorized) return@button
                prefs.edit().putInt(key, (current + 1) % names.size).apply()
                settingsDraft = captureSettingsDraft?.invoke()
                expanded = "Giao diện"
                applyPalette()
                LockService.active?.refreshAppearance()
                showSettings()
            }
        }
        choice("theme", "Chủ đề", listOf("Soft Blue", "Indigo", "Warm Neutral"))
        choice("mode", "Chế độ", listOf("Theo hệ thống", "Sáng", "Tối"))
        label("Xem trước", bold = true).setTextColor(accent)
        layout = section("Quyền và chẩn đoán", LockService.active == null)
        showServiceStatus()
        button("Mở cài đặt trợ năng") { openSystem(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        layout = page
        layout = section("Đồng hồ nổi")
        floatingSettings()
        layout = page
        showLockAndUpdate()
        val remote = section("Điều khiển từ xa", !isConfigured())
        layout = remote
        val previousUrl = prefs.getString("url", "").orEmpty()
        val previousToken = prefs.getString("token", "").orEmpty()
        val draft = settingsDraft
        settingsDraft = null
        prefs.getString("device_name", null)?.takeIf { it.isNotBlank() }?.let { label("Thiết bị · $it", bold = true) }
        val token = field("Token thiết bị", PASSWORD, draft?.token.orEmpty(), 300)
        token.filters = arrayOf(InputFilter.LengthFilter(128))
        label("Nhập token để tìm TX3 khi lưu. Để trống token để giữ cấu hình đã lưu.", 14f)
        val url = field("Nâng cao · URL thủ công", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI,
            draft?.url ?: previousUrl.takeUnless { it == "auto" }.orEmpty(), 360)
        url.hint = "Tự động tìm trong LAN"
        label("Nhập URL để dùng HTTPS, Tailscale hoặc server cũ. Giữ URL và để trống token để dùng token đã lưu.", 14f)
        val localOnly = android.widget.CheckBox(this).apply { setTextColor(ink); text = "Ngắt kết nối, chỉ dùng cục bộ" }
        if (previousToken.isNotEmpty()) layout.addView(localOnly)
        val wifi = android.widget.CheckBox(this).apply { setTextColor(ink);
            text = "Dùng Wi-Fi trực tiếp cho TX3 trong LAN (kể cả khi bật VPN)"
            isChecked = draft?.wifi ?: (previousUrl.isNotEmpty() &&
                prefs.getString("direct_wifi_url", null) == previousUrl)
        }
        layout.addView(wifi)
        label("Chỉ bật trên Wi-Fi tin cậy. Nếu WARP chặn LAN, hãy kiểm tra quyền mạng cục bộ. URL HTTP thủ công gửi token dạng rõ.", 14f)
        val checkStatus = compactStatus()
        val check = actionButton("Kiểm tra kết nối LAN") {
            if (!authorized || localOnly.isChecked) return@actionButton
            val address = url.text.toString().trim().ifEmpty { "auto" }
            if (address.startsWith("https://")) {
                checkStatus.text = "Địa chỉ HTTPS được kiểm tra khi lưu."
                return@actionButton
            }
            val secret = token.text.toString().trim().ifEmpty { previousToken }
            val direct = wifi.isChecked
            if (secret.isBlank() || (address != "auto" && address != previousUrl && token.text.isBlank())) {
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
        intervalRow.addView(actionButton("Lưu") { saveInterval() })

        layout = page
        val protection = section("Bảo mật", !isConfigured())
        layout = protection
        showDeviceAdmin()
        val hasCredential = prefs.contains("pin")
        val code = field(if (hasCredential) "Đổi mã xác nhận" else "Đặt mã xác nhận", PASSWORD, draft?.code.orEmpty(), 260)
        code.filters = arrayOf(InputFilter.LengthFilter(32))
        captureSettingsDraft = {
            SettingsDraft(url.text.toString(), token.text.toString(), interval.text.toString(), code.text.toString(), wifi.isChecked)
        }
        label(if (hasCredential) "8–32 ký tự. Bỏ trống để giữ mã hiện tại."
            else "8–32 ký tự. Có thể bỏ trống.", 14f)
        val codeStatus = compactStatus(1)
        if (isConfigured()) button("Lưu mã xác nhận", true) {
            if (!authorized) return@button
            val value = code.text.toString()
            if (value.length !in 8..32 || value.isBlank()) {
                codeStatus.text = "Nhập mã từ 8 đến 32 ký tự."
                return@button
            }
            val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
            val saved = prefs.edit().putString("pin", Base64.encodeToString(
                salt + derive(value, salt), Base64.NO_WRAP)).commit()
            if (saved) code.text.clear()
            codeStatus.text = if (saved) "Đã lưu mã xác nhận." else "Không lưu được mã."
        }
        settingsFooter = column().also { settingsPane.addView(it) }
        layout = requireNotNull(settingsFooter)
        val status = compactStatus()
        status.visibility = View.GONE
        status.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                status.visibility = if (s.isNullOrEmpty()) View.GONE else View.VISIBLE
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })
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
                reveal(remote)
                status.text = "Nhập lại token khi đổi địa chỉ thủ công."
                return@button
            }
            val endpoint = try {
                if (localOnly.isChecked || (enteredUrl.isEmpty() && enteredToken.isEmpty() && previousToken.isEmpty())) null else Endpoint.parse(
                    enteredUrl.ifEmpty { "auto" }, enteredToken.ifEmpty { previousToken })
            } catch (_: Exception) {
                reveal(remote)
                status.text = "Dùng URL HTTP với IP LAN riêng hoặc URL HTTPS, cùng token thiết bị."
                return@button
            }
            val value = if (isConfigured()) "" else code.text.toString()
            if (value.isNotEmpty() && (value.length !in 8..32 || value.isBlank())) {
                reveal(protection)
                codeStatus.text = "Nhập mã từ 8 đến 32 ký tự."
                return@button
            }
            if (interval.text.isNotEmpty() && !saveInterval()) { reveal(remote); return@button }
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
                    if (!splitSettings) selectSettings(null)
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
        layout = settingsMenu
        button("Đóng cài đặt") { finish() }
        selectSettings(selectedSettings ?: if (splitSettings || !isConfigured()) settingsPages.keys.firstOrNull() else null)
        expanded = ""
        layout = root
    }

    private fun showLockAndUpdate() {
        val page = layout
        layout = section("Điều khiển")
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
            val checked = BooleanArray(candidates.size)
            AlertDialog.Builder(this).setTitle("Ứng dụng trên thiết bị")
                .setMultiChoiceItems(candidates.map { it.value }.toTypedArray(), checked) { _, index, selected ->
                    checked[index] = selected
                }
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Thêm") { _, _ ->
                    if (!authorized) return@setPositiveButton
                    val additions = candidates.filterIndexed { index, _ -> checked[index] }.map { it.key }
                    saveExceptions(exceptions + additions)
                }.show()
        }
        if (exceptions.isEmpty()) label("Chưa có ứng dụng ngoại lệ.", 14f)
        val installed = exceptions.associateWith { pkg ->
            runCatching { packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString() }
                .getOrDefault(pkg)
        }
        for (id in exceptions.sortedBy { installed[it] ?: it }) {
            val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            row.addView(textLabel(installed[id] ?: id), LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(actionButton("Xóa") { if (authorized) saveExceptions(exceptions - id) }.apply {
                contentDescription = "Xóa ${installed[id] ?: id}"
            })
            layout.addView(row)
        }
        layout.addView(android.widget.CheckBox(this).apply { setTextColor(ink);
            text = "Tạm dừng media"
            isChecked = prefs.getBoolean("pause_media", false)
            setOnCheckedChangeListener { _, enabled ->
                if (authorized) prefs.edit().putBoolean("pause_media", enabled).apply()
            }
        })
        button("Cấp quyền điều khiển media") {
            openSystem(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        layout = page
        layout = section("Cập nhật ứng dụng")
        label("Phiên bản hiện tại: ${apkVersion()}")
        val status = compactStatus()
        val update = actionButton("Tải và cài đặt", true) {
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
        button("Kiểm tra bản cập nhật") {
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
        expanded = "Điều khiển"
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

    private fun showDeviceAdmin() {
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
            label("Bảo vệ chống gỡ trực tiếp · Đang bật", bold = true)
            button("Chuẩn bị gỡ") {
                AlertDialog.Builder(this).setTitle("Tắt bảo vệ chống gỡ?")
                    .setMessage("Sau đó bạn có thể gỡ ứng dụng trong Cài đặt hệ thống.")
                    .setNegativeButton("Hủy", null)
                    .setPositiveButton("Tắt bảo vệ") { _, _ ->
                        if (authorized) {
                            manager.removeActiveAdmin(receiver)
                            authorized = false
                            authenticate()
                        }
                    }.show()
            }
        } else {
            label("Bảo vệ chống gỡ trực tiếp · Đang tắt", bold = true)
            button("Bật bảo vệ") {
                openSystem(Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                    .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, receiver)
                    .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, getString(R.string.admin_description)))
            }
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
