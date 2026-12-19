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
    private val questions = listOf(
        Question(Kind.WORD_IMAGE, "clock", "Chọn hình phù hợp", "clock", listOf("star", "clock", "sun", "phone")),
        Question(Kind.IMAGE_WORD, "sun", "Nhìn hình và chọn từ", "sun", listOf("phone", "sun", "clock")),
        Question(Kind.MEANING, "river", "", "con sông", listOf("ngọn núi", "con sông", "bầu trời")),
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
    private var advanced = false
    private var parentMinutes = 30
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
        parentMinutes = preferences().getInt("grant_default_minutes", 30).coerceIn(1, 60)
        show(Page.MENU)
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(ticker)
        super.onDestroy()
    }

    @Deprecated("Preview navigation")
    override fun onBackPressed() = if (page != Page.MENU) show(Page.MENU) else super.onBackPressed()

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
            gravity = Gravity.CENTER_HORIZONTAL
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
        line(studyButton(label, role = role, action = invoke))
    private fun note(value: String) { status.text = value }
    private fun stamp() = root.addView(textLabel("Bản xem thử · Dữ liệu giả lập", 13f).apply {
        gravity = Gravity.CENTER
        setTextColor(muted)
    }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })

    private fun footer() {
        line(status)
        if (page != Page.MENU) action("Về danh sách màn") { show(Page.MENU) }
        stamp()
    }

    private fun choices(labels: List<String>, active: Int = -1, select: (Int) -> Unit) {
        val grid = StudyGrid(this, gap = 6, minimum = 54, fixedColumns = labels.size, widthAlreadyLimited = true)
        labels.forEachIndexed { i, label ->
            grid.addView(studyButton(label, role = if (i == active) GlassRole.FORWARD else GlassRole.NEUTRAL) {
                select(i)
            }.apply {
                isSelected = i == active
                textSize = if (tabletLayout) 16f else 14f
                setPadding(dp(4), dp(4), dp(4), dp(4))
            })
        }
        line(grid, contentWidth, 6)
    }

    private fun show(next: Page) {
        mainHandler.removeCallbacks(ticker)
        clock = null
        page = next
        build()
        when (next) {
            Page.MENU -> {
                line(lockHeader { section = 0; show(Page.SETTINGS) }, contentWidth, 0)
                heading("Xem giao diện Android")
                action("Màn khóa") { show(Page.LOCKED) }
                action("Sẵn sàng · Cấp giờ", GlassRole.START) { show(Page.PARENT_READY) }
                action("Sẵn sàng · Ví thưởng", GlassRole.LEARN) { if (balance == 0) balance = 15; show(Page.WALLET_READY) }
                action("Đang sử dụng", GlassRole.FORWARD) { startRun(20) }
                action("Học từ vựng", GlassRole.LEARN) { startLesson() }
                action("Kết quả và xem lại") {
                    if (results.isEmpty()) results.addAll(questions.mapIndexed { i, q ->
                        Result(q, if (i < 8) q.answer else "Chưa biết", i < 8)
                    })
                    show(Page.RESULT)
                }
                action("Nhập mã và cấp giờ") { show(Page.PIN) }
                action("Cài đặt") { section = 0; show(Page.SETTINGS) }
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
                if (balance > 0) action("Xem phút thưởng", GlassRole.START) { show(Page.WALLET_READY) }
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
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            setTextColor(ink)
            setHintTextColor(muted)
        }
        line(input)
        action("Xác nhận", GlassRole.FORWARD) {
            if (input.text.toString() == "1234") show(Page.GRANT) else note("Mã mẫu là 1234.")
        }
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
        heading(title)
        text("${index + 1}/${questions.size}")
        line(ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = questions.size
            progress = index + 1
        }, contentWidth)
        if (q.hint.isNotEmpty()) text(q.hint, 16f)
        if (q.kind == Kind.IMAGE_WORD) {
            card.addView(illustration(q.word).apply { contentDescription = "Hình gợi ý" }, dp(92), dp(92))
        } else if (q.kind != Kind.RECALL) text(q.word, 30f, true)
        when (q.kind) {
            Kind.WORD_IMAGE -> {
                val tiles = StudyGrid(this, fixedColumns = 2, widthAlreadyLimited = true, minimum = 92)
                q.choices.forEachIndexed { i, value ->
                    tiles.addView(illustration(value).apply {
                        background = glassPanel(12)
                        minimumHeight = dp(92)
                        contentDescription = "Chọn hình ${i + 1}"
                        setOnClickListener { submit(q, value) }
                    })
                }
                line(tiles, contentWidth)
            }
            Kind.TYPE, Kind.RECALL -> {
                val edit = EditText(this).apply {
                    hint = if (q.kind == Kind.TYPE) "Nhập từ" else "Nhập lại từ"
                    inputType = InputType.TYPE_CLASS_TEXT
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
                action("Nộp", GlassRole.FORWARD) {
                    if (edit.isEnabled && edit.text.isNotBlank()) submit(q, edit.text.toString().trim())
                    else note(if (edit.isEnabled) "Nhập từ trước khi nộp." else "Chờ từ ẩn hoặc chọn Đã ghi nhớ.")
                }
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
            else -> {
                q.choices.forEachIndexed { i, value ->
                    if (q.kind != Kind.MEANING) action(value) { submit(q, value) }
                    else {
                        val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
                        val key = ('A' + i).toString()
                        row.addView(textLabel(key, 14f, true).apply {
                            gravity = Gravity.CENTER
                            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                        }, dp(32), dp(48))
                        row.addView(studyButton(value) { submit(q, value) }.apply {
                            gravity = Gravity.START or Gravity.CENTER_VERTICAL
                            contentDescription = "$key. $value"
                            setPadding(dp(12), dp(8), dp(12), dp(8))
                        }, LinearLayout.LayoutParams(0, -2, 1f))
                        line(row, contentWidth.coerceAtMost(dp(440)), gap = 8)
                    }
                }
            }
        }
        action("Chưa biết") { submit(q, "") }
    }
    private fun feedback() {
        val r = results.last()
        line(textLabel(if (r.given.isEmpty()) "Chưa biết" else if (r.right) "Đúng" else "Sai", 32f, true)
            .apply { gravity = Gravity.CENTER; setTextColor(if (r.right) successInk else if (r.given.isEmpty()) ink else errorInk) },
            contentWidth)
        text(r.q.answer, 23f, true)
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
        text("Hôm nay · $earned/30 phút")
        action("Xem 10 câu", GlassRole.FORWARD) { show(Page.REVIEW) }
        action("Thử thách tiếp", GlassRole.LEARN) { startLesson() }
        if (balance > 0) action("Dùng phút thưởng", GlassRole.START) { show(Page.WALLET_READY) }
    }
    private fun review() {
        heading("Xem kết quả")
        val group = StudyGrid(this, fixedColumns = if (tabletLayout && resources.configuration.screenWidthDp >= 760) 2 else 1,
            minimum = 54, widthAlreadyLimited = true)
        results.forEachIndexed { i, r ->
            group.addView(textLabel("${i + 1}. ${r.q.answer}\n${if (r.given.isEmpty()) "Chưa biết" else if (r.right) "Đúng" else "Sai"}",
                16f, true).apply {
                background = glassPanel(12)
                setPadding(dp(12), dp(8), dp(12), dp(8))
                setTextColor(if (r.right) successInk else if (r.given.isEmpty()) ink else errorInk)
            })
        }
        line(group, contentWidth)
        action("Quay lại") { show(Page.RESULT) }
    }

    private fun settings() {
        heading("Cài đặt")
        choices(listOf("Giao diện", "Hệ thống"), section) { section = it; show(Page.SETTINGS) }
        if (section == 0) {
            val prefs = preferences()
            text("Bố cục", bold = true)
            choices(listOf("Tự động", "Điện thoại", "Máy tính bảng"), prefs.getInt(DEVICE_LAYOUT, -1) + 1) {
                prefs.edit().putInt(DEVICE_LAYOUT, it - 1).apply(); show(Page.SETTINGS)
            }
            text("Chủ đề", bold = true)
            choices(listOf("Soft Blue", "Indigo", "Warm Neutral"), prefs.getInt("theme", 0)) {
                prefs.edit().putInt("theme", it).apply(); show(Page.SETTINGS)
            }
            text("Chế độ", bold = true)
            choices(listOf("Theo hệ thống", "Sáng", "Tối"), prefs.getInt("mode", AUTO_MODE)) {
                prefs.edit().putInt("mode", it).apply(); show(Page.SETTINGS)
            }
            clockPreview()
        } else {
            action("Cho phép sử dụng", GlassRole.START) { show(Page.GRANT) }
            text("Kết nối", 20f, true)
            text("Thiết bị mẫu · TX3")
            action("Kiểm tra kết nối", GlassRole.FORWARD) { note("Mô phỏng: đã kết nối.") }
            text("Thời lượng mặc định", bold = true)
            var defaultTime = preferences().getInt("grant_default_minutes", 30)
            val controls = LinearLayout(this).apply { gravity = Gravity.CENTER }
            val value = textLabel("$defaultTime phút", 17f, true).apply { gravity = Gravity.CENTER }
            fun step(delta: Int) = stepButton(delta, if (delta < 0) "Giảm thời lượng" else "Tăng thời lượng") {
                defaultTime = (defaultTime + delta).coerceIn(1, 60)
                parentMinutes = defaultTime
                preferences().edit().putInt("grant_default_minutes", defaultTime).apply()
                value.text = "$defaultTime phút"
            }
            controls.addView(step(-5), dp(48), dp(48))
            controls.addView(value, LinearLayout.LayoutParams(0, -2, 1f))
            controls.addView(step(5), dp(48), dp(48))
            line(controls)
            action("Mã quản lý") { show(Page.PIN) }
            action("Quyền và cập nhật") { note("Mô phỏng: Trợ năng đã bật. Không có bản cập nhật.") }
            action(if (advanced) "Thu gọn" else "Nâng cao") { advanced = !advanced; show(Page.SETTINGS) }
            if (advanced) {
                val url = EditText(this).apply { hint = "URL thủ công · dữ liệu mẫu"; setHintTextColor(muted); setTextColor(ink) }
                line(url, contentWidth)
                text("Chu kỳ liên lạc · 30 giây")
                action("Ngoại lệ ứng dụng") { note("Mô phỏng: chưa có ứng dụng ngoại lệ.") }
                action("Chẩn đoán") { note("Mô phỏng: kết nối và bộ đếm bình thường.") }
            }
        }
    }
    private fun clockPreview() {
        text("Đồng hồ nổi", 20f, true)
        val prefs = preferences()
        val frame = FrameLayout(this).apply {
            background = rounded(cardSurface, 14)
            minimumHeight = dp(116)
            contentDescription = "Xem trước đồng hồ nổi"
        }
        val badge = textLabel("24:59", 18f, true).apply {
            background = rounded(tint)
            setPadding(dp(10), dp(8), dp(10), dp(8))
        }
        frame.addView(badge, FrameLayout.LayoutParams(-2, -2))
        fun refresh() {
            badge.textSize = prefs.getInt("size", 18).toFloat()
            badge.alpha = prefs.getInt("opacity", 80) / 100f
            badge.layoutParams = (badge.layoutParams as FrameLayout.LayoutParams).apply {
                gravity = prefs.getInt("corner", Gravity.TOP or Gravity.END)
                setMargins(dp(5), dp(5), dp(5), dp(5))
            }
        }
        line(frame, contentWidth)
        val locations = listOf(Gravity.TOP or Gravity.START, Gravity.TOP or Gravity.END,
            Gravity.BOTTOM or Gravity.START, Gravity.BOTTOM or Gravity.END)
        val icons = listOf(R.drawable.ic_clock_top_left, R.drawable.ic_clock_top_right,
            R.drawable.ic_clock_bottom_left, R.drawable.ic_clock_bottom_right)
        val grid = StudyGrid(this, tiles = true, widthAlreadyLimited = true)
        val placed = mutableListOf<android.widget.Button>()
        val names = listOf("Trên trái", "Trên phải", "Dưới trái", "Dưới phải")
        for (i in locations.indices) {
            val b = compactAction(icons[i], names[i]) {
                prefs.edit().putInt("corner", locations[i]).apply()
                for (j in placed.indices) placed[j].isSelected = j == i
                refresh()
            }
            b.isSelected = prefs.getInt("corner", Gravity.TOP or Gravity.END) == locations[i]
            placed.add(b)
            grid.addView(b)
        }
        line(grid, contentWidth)
        fun controls(key: String, title: String, initial: Int, lo: Int, hi: Int, delta: Int, unit: String) {
            val row = LinearLayout(this).apply { gravity = Gravity.CENTER }
            var value = prefs.getInt(key, initial)
            val v = textLabel("$title · $value$unit", 15f).apply { gravity = Gravity.CENTER }
            fun push(amount: Int) = stepButton(amount, if (amount < 0) "Giảm $title" else "Tăng $title") {
                value = (value + amount).coerceIn(lo, hi)
                prefs.edit().putInt(key, value).apply()
                v.text = "$title · $value$unit"
                refresh()
            }
            row.addView(push(-delta), dp(48), dp(48))
            row.addView(v, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(push(delta), dp(48), dp(48))
            line(row)
        }
        controls("size", "Cỡ chữ", 18, 12, 32, 1, " sp")
        controls("opacity", "Độ mờ", 80, 10, 100, 5, "%")
        refresh()
    }
}
