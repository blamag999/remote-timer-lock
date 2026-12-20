package io.github.blamag999.remotetimerlock

import android.app.Activity
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView

/**
 * Permissionless walkthrough. Presses mutate only synthetic state in this
 * package. It never connects to TX3, requests permissions or locks a device.
 */
class GlassPreviewActivity : Activity() {
    private enum class Page { MENU, LOCKED, PARENT_READY, WALLET_READY, RUNNING, GRANT, PIN, LESSON, FEEDBACK, RESULT, REVIEW, SETTINGS }
    private enum class Kind { WORD_IMAGE, IMAGE_WORD, MEANING, TYPE, ORDER, RECALL }
    private data class Question(val kind: Kind, val word: String, val hint: String, val answer: String,
                                val choices: List<String> = emptyList())
    private data class Result(val q: Question, val given: String, val right: Boolean)
    private val art = mapOf("clock" to 105, "star" to 112, "sun" to 123, "phone" to 110)
    private val meanings = mapOf("clock" to "đồng hồ", "sun" to "mặt trời", "river" to "con sông",
        "book" to "quyển sách", "blue" to "xanh dương", "tree" to "cây", "bird" to "con chim",
        "bread" to "bánh mì", "phone" to "điện thoại", "fish" to "cá")
    private val pronunciations by lazy { studyPronunciations() }
    private var previewSpeech: android.speech.tts.TextToSpeech? = null
    private var speechReady = false
    private var pendingSpeech: String? = null
    private fun english(question: Question) = if (question.kind == Kind.MEANING) question.word else question.answer

    private fun speakOffline(word: String) {
        fun unavailable() {
            android.widget.Toast.makeText(this, "Chưa có giọng tiếng Anh ngoại tuyến.", android.widget.Toast.LENGTH_SHORT).show()
        }
        fun play(engine: android.speech.tts.TextToSpeech, value: String) {
            if (engine.speak(value, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, value) !=
                android.speech.tts.TextToSpeech.SUCCESS) unavailable()
        }
        previewSpeech?.let { engine ->
            if (speechReady) play(engine, word) else pendingSpeech = word
            return
        }
        pendingSpeech = word
        previewSpeech = android.speech.tts.TextToSpeech(applicationContext) { result ->
            mainHandler.post {
                val engine = previewSpeech ?: return@post
                if (isFinishing || isDestroyed) return@post
                val voice = if (result == android.speech.tts.TextToSpeech.SUCCESS)
                    runCatching { engine.voices.orEmpty().filter {
                        it.locale.language == "en" && !it.isNetworkConnectionRequired
                    }.maxWithOrNull(compareBy({ it.locale == java.util.Locale.US }, { it.quality }, { it.name })) }.getOrNull()
                    else null
                if (voice != null && engine.setVoice(voice) == android.speech.tts.TextToSpeech.SUCCESS) {
                    speechReady = true
                    pendingSpeech?.let { if (page == Page.REVIEW) play(engine, it) }
                } else {
                    previewSpeech = null
                    engine.shutdown()
                    if (page == Page.REVIEW) unavailable()
                }
                pendingSpeech = null
            }
        }
    }
    private val questions = listOf(
        Question(Kind.WORD_IMAGE, "clock", "Chọn hình phù hợp", "clock", listOf("star", "clock", "sun", "phone")),
        Question(Kind.IMAGE_WORD, "sun", "Nhìn hình và chọn từ", "sun", listOf("phone", "sun", "clock")),
        Question(Kind.MEANING, "river", "", "Dòng nước tự nhiên chảy qua đất liền và có thể đổ ra biển.",
            listOf("Ngọn núi", "Dòng nước tự nhiên chảy qua đất liền và có thể đổ ra biển.", "Bầu trời")),
        Question(Kind.TYPE, "b _ _ k", "quyển sách", "book"),
        Question(Kind.ORDER, "xanh dương", "", "blue", listOf("u","b","e","l")),
        Question(Kind.RECALL, "tree", "cây", "tree"),
        Question(Kind.TYPE, "b _ r d", "con chim", "bird"),
        Question(Kind.MEANING, "bread", "", "bánh mì", listOf("sữa", "nước", "bánh mì")),
        Question(Kind.IMAGE_WORD, "phone", "Nhìn hình và chọn từ", "phone", listOf("sun", "clock", "phone")),
        Question(Kind.ORDER, "cá", "", "fish", listOf("h","f","s","i"))
    )
    private lateinit var root: LinearLayout
    private lateinit var card: LinearLayout
    private lateinit var status: TextView
    private var contentWidth = 0
    private var width = 0
    private var page = Page.MENU
    private var section = 0
    private var settingsDropdowns: SettingsDropdowns? = null
    private var parentMinutes = DEFAULT_GRANT_MINUTES
    private var balance = 15
    private var earned = 15
    private var runningSeconds = 0
    private var index = 0
    private val results = mutableListOf<Result>()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var clock: TextView? = null
    private val ticker = object : Runnable {
        override fun run() {
            if (page != Page.RUNNING) return
            runningSeconds = (runningSeconds - 1).coerceAtLeast(0)
            if (runningSeconds == 0) show(Page.LOCKED)
            else {
                clock?.text = timeText(runningSeconds)
                mainHandler.postDelayed(this, 1_000)
            }
        }
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        show(Page.MENU)
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(ticker)
        val engine = previewSpeech
        previewSpeech = null
        engine?.shutdown()
        super.onDestroy()
    }

    @Deprecated("Preview navigation")
    override fun onBackPressed() {
        if (page == Page.SETTINGS && settingsDropdowns?.close() == true) return
        if (page != Page.MENU) show(Page.MENU) else super.onBackPressed()
    }

    private fun timeText(seconds: Int) =
        String.format(java.util.Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60)

    private fun build() {
        applyPalette()
        val cap = if (page == Page.SETTINGS || page == Page.REVIEW) 770 else 640
        val panel = (resources.configuration.screenWidthDp - 24).coerceIn(1, cap)
        contentWidth = dp((panel - 36).coerceIn(1, if (cap == 770) 720 else 560))
        width = actionGroupWidth(contentWidth)
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = if (page in setOf(Page.LOCKED, Page.PARENT_READY, Page.WALLET_READY, Page.RUNNING, Page.FEEDBACK))
                Gravity.CENTER else Gravity.CENTER_HORIZONTAL
            setPadding(dp(12), dp(14), dp(12), dp(22))
            background = glassBackdrop()
        }
        card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(18), dp(20), dp(18), dp(20))
            background = glassPanel(26)
        }
        root.addView(card, LinearLayout.LayoutParams(dp(panel), -2))
        status = fixedStatusLabel().apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL }
        setContentView(ScrollView(this).apply { isFillViewport = true; addView(root) })
    }

    private fun line(view: View, w: Int = width, gap: Int = 8) {
        card.addView(view, LinearLayout.LayoutParams(w, -2).apply { topMargin = dp(gap) })
    }
    private fun text(value: String, size: Float = 16f, bold: Boolean = false) =
        line(textLabel(value, size, bold).apply { gravity = Gravity.CENTER }, contentWidth)
    private fun heading(value: String) = text(value, if (tabletLayout) 32f else 28f, true)
    private fun action(label: String, role: GlassRole = GlassRole.NEUTRAL, invoke: () -> Unit) =
        line(if (page in setOf(Page.LESSON, Page.FEEDBACK, Page.RESULT, Page.REVIEW))
            studyButton(label, role = role, action = invoke)
        else actionButton(label, primary = role != GlassRole.NEUTRAL, role = role, action = invoke))
    private fun note(value: String) { status.text = value }
    private fun stamp() = root.addView(textLabel("Bản xem thử · Dữ liệu giả lập", 13f).apply {
        gravity = Gravity.CENTER
        setTextColor(muted)
    }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })

    private fun footer() {
        if (page in setOf(Page.PIN, Page.LESSON, Page.SETTINGS)) line(status, gap = 4)
        if (page != Page.MENU) root.addView(settingsTab("Danh sách màn") { show(Page.MENU) },
            LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(8) })
        stamp()
    }

    private fun show(next: Page) {
        mainHandler.removeCallbacks(ticker)
        clock = null
        page = next
        settingsDropdowns = null
        build()
        when (next) {
            Page.MENU -> {
                line(lockHeader { section = 0; show(Page.SETTINGS) }, contentWidth, 0)
                heading("Xem giao diện Android")
                fun pageLink(name: String, description: String, run: () -> Unit) =
                    line(settingsValueRow(name, description, action = run), contentWidth, 6)
                pageLink("Màn khóa", "Khi hết giờ") { show(Page.LOCKED) }
                pageLink("Sẵn sàng", "Phụ huynh cấp giờ") { show(Page.PARENT_READY) }
                pageLink("Sẵn sàng", "Ví thưởng") { if (balance == 0) balance = 15; show(Page.WALLET_READY) }
                pageLink("Đang sử dụng", "Đếm ngược") { startRun(20) }
                pageLink("Học từ vựng", "Sáu dạng bài") { startLesson() }
                pageLink("Kết quả và xem lại", "10 câu mẫu") {
                    if (results.isEmpty()) results.addAll(questions.mapIndexed { i, q ->
                        Result(q, when { i < 8 -> q.answer; i == 8 -> "clock"; else -> "" }, i < 8)
                    })
                    show(Page.RESULT)
                }
                pageLink("Nhập mã và cấp giờ", "Phụ huynh") { show(Page.PIN) }
                pageLink("Cài đặt", "Giao diện và hệ thống") { section = 0; show(Page.SETTINGS) }
            }
            Page.LOCKED, Page.PARENT_READY, Page.WALLET_READY, Page.RUNNING -> home(next)
            Page.PIN -> pin()
            Page.GRANT -> grant()
            Page.LESSON -> lesson()
            Page.FEEDBACK -> feedback()
            Page.RESULT -> summary()
            Page.REVIEW -> review()
            Page.SETTINGS -> settings()
        }
        footer()
    }

    private fun home(state: Page) {
        line(lockHeader { section = 0; show(Page.SETTINGS) }, contentWidth, 0)
        when (state) {
            Page.LOCKED -> {
                heading("Đã khóa")
                action("Thử thách từ vựng", GlassRole.LEARN) { startLesson() }
                action("Mở khóa") { show(Page.PIN) }
                text("Hôm nay · $earned/30 phút", bold = true)
            }
            Page.PARENT_READY -> {
                heading("Sẵn sàng")
                line(readyDurationLabel(parentMinutes), contentWidth, 4)
                action("Bắt đầu", GlassRole.START) { startRun(parentMinutes) }
            }
            Page.WALLET_READY -> {
                heading("Sẵn sàng")
                text("Hôm nay · $earned/30 phút", bold = true)
                action("Thử thách tiếp", GlassRole.LEARN) { startLesson() }
                val row = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                line(row)
                if (balance > 0) rewardStepper(row, balance, matchHostWidth = true) { selected ->
                    balance = (balance - selected).coerceAtLeast(0)
                    startRun(selected)
                }
                action("Mở khóa", GlassRole.FORWARD) { show(Page.PIN) }
            }
            else -> {
                heading("Đang sử dụng")
                clock = textLabel(timeText(runningSeconds), if (tabletLayout) 46f else 38f, true).apply {
                    gravity = Gravity.CENTER
                    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                }.also { line(it, contentWidth) }
                action("Khóa lại") { show(Page.LOCKED) }
                mainHandler.postDelayed(ticker, 1_000)
            }
        }
    }

    private fun startRun(minutes: Int) {
        runningSeconds = minutes * 60
        show(Page.RUNNING)
    }
    private fun pin() {
        heading("Mã quản lý")
        text("Bản xem thử dùng mã 1234.")
        val input = EditText(this).apply {
            hint = "Nhập mã mẫu"
            isSingleLine = true
            centerInstruction()
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            setTextColor(ink)
            setHintTextColor(muted)
        }
        line(input)
        val verifyCode = {
            if (input.text.toString() == "1234") {
                getSystemService(android.view.inputmethod.InputMethodManager::class.java)
                    ?.hideSoftInputFromWindow(input.windowToken, 0)
                parentMinutes = DEFAULT_GRANT_MINUTES
                show(Page.GRANT)
            } else note("Mã mẫu là 1234.")
        }
        action("Xác nhận", GlassRole.FORWARD, verifyCode)
        input.confirmOnEnter(verifyCode)
    }
    private fun grant() {
        heading("Cho phép sử dụng")
        val row = LinearLayout(this).apply { gravity = Gravity.CENTER }
        val amount = textLabel("$parentMinutes phút", 20f, true).apply { gravity = Gravity.CENTER }
        fun step(delta: Int) = stepButton(delta, if (delta < 0) "−15 phút" else "+15 phút") {
            parentMinutes = (parentMinutes + delta).coerceIn(1, 60)
            amount.text = "$parentMinutes phút"
        }
        row.addView(step(-15), dp(48), dp(48))
        row.addView(amount, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(step(15), dp(48), dp(48))
        line(row)
        action("Xác nhận", GlassRole.FORWARD) { show(Page.PARENT_READY) }
    }

    private fun startLesson() {
        results.clear()
        index = 0
        show(Page.LESSON)
    }
    private fun submit(q: Question, answer: String) {
        if (page != Page.LESSON || results.size != index) return
        results.add(Result(q, answer, answer.equals(q.answer, ignoreCase = true)))
        show(Page.FEEDBACK)
    }
    private fun illustration(word: String) = android.widget.ImageView(this).apply {
        val id = art.getValue(word)
        assets.open("preview-art/$id.png").use { setImageBitmap(android.graphics.BitmapFactory.decodeStream(it)) }
        scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
        adjustViewBounds = true
        setPadding(dp(8), dp(8), dp(8), dp(8))
    }

    private fun lesson() {
        val q = questions[index]
        val title = when (q.kind) {
            Kind.WORD_IMAGE -> "Chọn hình"
            Kind.IMAGE_WORD -> "Chọn từ"
            Kind.MEANING -> "Chọn nghĩa"
            Kind.TYPE -> "Điền chữ"
            Kind.ORDER -> "Xếp chữ"
            Kind.RECALL -> "Ghi nhớ rồi nhập"
        }
        val heading = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        heading.addView(textLabel(title, if (tabletLayout) 21f else 19f, true), LinearLayout.LayoutParams(0, -2, 1f))
        heading.addView(textLabel("${index + 1}/${questions.size}", 17f, true).apply {
            contentDescription = "Câu ${index + 1} trên ${questions.size}"
        })
        line(heading, contentWidth, 0)
        line(ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = questions.size
            progress = index + 1
            progressTintList = android.content.res.ColorStateList.valueOf(accent)
            progressBackgroundTintList = android.content.res.ColorStateList.valueOf(tint)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, contentWidth, 4)
        if (q.hint.isNotEmpty() && q.kind !in setOf(Kind.WORD_IMAGE, Kind.IMAGE_WORD)) text(q.hint, 16f)
        if (q.kind == Kind.IMAGE_WORD) {
            card.addView(illustration(q.word).apply { contentDescription = "Hình gợi ý" }, dp(92), dp(92))
        } else if (q.kind != Kind.RECALL) text(q.word, 30f, true)
        when (q.kind) {
            Kind.WORD_IMAGE -> {
                val tiles = StudyGrid(this, fixedColumns = 2, widthAlreadyLimited = true, minimum = 92)
                q.choices.forEachIndexed { i, value ->
                    val tile = FrameLayout(this).apply {
                        background = flatControlSurface()
                        addView(illustration(value).apply { adjustViewBounds = false },
                            FrameLayout.LayoutParams(-1, dp(if (tabletLayout) 100 else 88)))
                        isFocusable = true
                        contentDescription = "Chọn hình ${i + 1}"
                        setOnClickListener { submit(q, value) }
                    }
                    tiles.addView(tile)
                }
                line(tiles, contentWidth)
            }
            Kind.TYPE, Kind.RECALL -> {
                val edit = EditText(this).apply {
                    hint = if (q.kind == Kind.TYPE) "Nhập từ" else "Nhập lại từ"
                    centerInstruction()
                    isSingleLine = true
                    inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                    setTextColor(ink)
                    setHintTextColor(muted)
                }
                if (q.kind == Kind.RECALL) {
                    val stage = textLabel(q.word, 30f, true).apply {
                        gravity = Gravity.CENTER
                        setLines(1)
                    }
                    line(stage, contentWidth)
                    edit.isEnabled = false
                    val remember = studyButton("Đã ghi nhớ", role = GlassRole.FORWARD) {
                        stage.text = ""
                        edit.isEnabled = true
                        edit.requestFocus()
                    }
                    line(remember)
                    val currentIndex = index
                    mainHandler.postDelayed({
                        if (page == Page.LESSON && index == currentIndex && edit.isAttachedToWindow) {
                            stage.text = ""
                            edit.isEnabled = true
                            remember.isEnabled = false
                        }
                    }, 3_000)
                }
                line(edit)
                val submitEntry = {
                    if (edit.isEnabled && edit.text.isNotBlank()) {
                        getSystemService(android.view.inputmethod.InputMethodManager::class.java)
                            ?.hideSoftInputFromWindow(edit.windowToken, 0)
                        submit(q, edit.text.toString().trim())
                    } else note(if (edit.isEnabled) "Nhập từ trước khi nộp." else "Chờ từ ẩn hoặc chọn Đã ghi nhớ.")
                }
                action("Nộp", GlassRole.FORWARD, submitEntry)
                edit.confirmOnEnter(submitEntry)
            }
            Kind.ORDER -> {
                val selected = mutableListOf<Int>()
                val used = textLabel(" ", 22f, true).apply { gravity = Gravity.CENTER }
                line(used)
                val grid = StudyGrid(this, tiles = true, gap = 6, widthAlreadyLimited = true)
                val tiles = q.choices.mapIndexed { i, c ->
                    studyButton(c, tile = true) {
                        if (!selected.contains(i)) {
                            selected.add(i)
                            grid.getChildAt(i).isEnabled = false
                            used.text = selected.joinToString("") { q.choices[it] }
                        }
                    }
                }
                tiles.forEach { grid.addView(it) }
                line(grid)
                action("Xóa") {
                    selected.clear()
                    tiles.forEach { it.isEnabled = true }
                    used.text = " "
                }
                action("Xác nhận", GlassRole.FORWARD) {
                    if (selected.size == q.choices.size) submit(q, selected.joinToString("") { q.choices[it] })
                    else note("Chọn đủ các chữ.")
                }
            }
            Kind.MEANING -> line(studyMeaningChoices(q.choices) { submit(q, q.choices[it]) },
                contentWidth.coerceAtMost(dp(440)))
            Kind.IMAGE_WORD -> q.choices.forEach { value -> action(value) { submit(q, value) } }
        }
        action(STUDY_SKIP) { submit(q, "") }
    }
    private fun feedback() {
        val r = results.last()
        line(textLabel(if (r.given.isEmpty()) STUDY_SKIP else if (r.right) "Đúng" else "Sai", 32f, true)
            .apply { gravity = Gravity.CENTER; setTextColor(if (r.right) successInk else if (r.given.isEmpty()) ink else errorInk) },
            contentWidth)
        val word = english(r.q)
        text(word, 26f, true)
        pronunciations[word]?.let { text(it, 15f) }
        meanings[word]?.let { text(it, 18f) }
        action("Kế tiếp", GlassRole.FORWARD) {
            index++
            if (index == questions.size) {
                if (results.count { it.right } >= 8) {
                    val bonus = (30 - earned).coerceIn(0, 5)
                    earned += bonus
                    balance += bonus
                }
                show(Page.RESULT)
            } else show(Page.LESSON)
        }
    }
    private fun summary() {
        heading("Tổng quan")
        val correct = results.count { it.right }
        text("$correct/${results.size}", 40f, true)
        val skipped = results.count { it.given.isEmpty() }
        line(studyMarkCounts(correct, results.size - correct - skipped, skipped))
        text("Hôm nay · $earned/30 phút")
        action("Thử thách tiếp", GlassRole.LEARN) { startLesson() }
        action("Xem 10 câu") { show(Page.REVIEW) }
        if (balance > 0) action("Dùng phút thưởng") { show(Page.WALLET_READY) }
    }
    private fun review() {
        heading("Xem kết quả")
        val group = StudyGrid(this, fixedColumns = if (tabletLayout && resources.configuration.screenWidthDp >= 760) 2 else 1,
            minimum = 54, widthAlreadyLimited = true)
        results.forEachIndexed { i, r ->
            val word = english(r.q)
            val audio = flatIcon(R.drawable.ic_glass_speaker, "Phát âm $word") { speakOffline(word) }
            group.addView(studyReviewRow(i + 1, word, pronunciations[word], meanings[word].orEmpty(),
                r.right, r.given.isEmpty(), audio).apply {
                background = rounded(surface, 10)
                setPaddingRelative(dp(10), 0, dp(4), 0)
            })
        }
        line(group, contentWidth)
        action("Quay lại") { show(Page.RESULT) }
    }

    private fun settings() {
        heading("Cài đặt")
        val tabs = LinearLayout(this).apply { gravity = Gravity.CENTER }
        listOf("Giao diện", "Hệ thống").forEachIndexed { i, name ->
            val tab = settingsTab(name) { section = i; show(Page.SETTINGS) }.apply { isSelected = i == section }
            tabs.addView(tab, LinearLayout.LayoutParams(0, -2, 1f).apply {
                if (i == 1) marginStart = dp(6)
            })
        }
        line(tabs, contentWidth)
        fun settingRow(title: String, value: String = "", navigation: Boolean = true, invoke: () -> Unit) {
            line(settingsValueRow(title, value, navigation, invoke), contentWidth, 6)
        }
        fun category(title: String) = line(settingsHeading(title), contentWidth, 14)
        if (section == 0) {
            val prefs = preferences()
            val dropdowns = SettingsDropdowns(this).also { settingsDropdowns = it }
            fun pick(title: String, key: String, labels: List<String>, first: Int = 0) {
                val current = (prefs.getInt(key, first) - first).coerceIn(labels.indices)
                line(settingsGap(), contentWidth, 0)
                line(dropdowns.row(title, labels, current, { true }) {
                    prefs.edit().putInt(key, it + first).apply()
                    show(Page.SETTINGS)
                }, contentWidth, 0)
            }
            pick("Bố cục", DEVICE_LAYOUT, listOf("Tự động", "Điện thoại", "Máy tính bảng"), -1)
            pick("Chủ đề", "theme", listOf("Soft Blue", "Indigo", "Warm Neutral"))
            pick("Chế độ", "mode", listOf("Theo hệ thống", "Sáng", "Tối"), AUTO_MODE)
            category("Đồng hồ nổi")
            line(clockAppearancePanel(canChange = { true }), contentWidth)
        } else {
            category("Điều khiển")
            settingRow("Cho phép sử dụng") { parentMinutes = DEFAULT_GRANT_MINUTES; show(Page.GRANT) }
            category("Kết nối")
            settingRow("Kiểm tra kết nối", "Thiết bị mẫu · TX3", navigation = false) { note("Mô phỏng: đã kết nối.") }
            val details = SettingsDisclosure(this, "Nâng cao")
            val url = EditText(this).apply { hint = "URL thủ công · dữ liệu mẫu"; centerInstruction(); setHintTextColor(muted); setTextColor(ink) }
            details.body.addView(url)
            listOf("Chu kỳ liên lạc" to "30 giây", "Ngoại lệ ứng dụng" to "", "Chẩn đoán" to "").forEach { (name, value) ->
                details.body.addView(settingsGap())
                details.body.addView(settingsValueRow(name, value) { note("Mô phỏng: $name.") })
            }
            line(details, contentWidth, 6)
            category("Quản lý")
            settingRow("Mã quản lý") { show(Page.PIN) }
            val rights = SettingsDisclosure(this, "Quyền và cập nhật")
            listOf("Quyền điều khiển media" to "Tắt", "Trợ năng" to "Bật",
                "Chống gỡ cài đặt" to "Bật", "Kiểm tra cập nhật" to "").forEach { (name, value) ->
                if (rights.body.childCount > 0) rights.body.addView(settingsGap())
                rights.body.addView(settingsValueRow(name, value) { note("Mô phỏng: $name.") })
            }
            line(rights, contentWidth, 6)

        }
    }
}
