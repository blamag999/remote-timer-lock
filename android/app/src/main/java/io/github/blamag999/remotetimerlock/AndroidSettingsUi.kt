package io.github.blamag999.remotetimerlock

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.StateListDrawable
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.LinearLayout.LayoutParams
import android.widget.TextView

/** Only actionable settings controls receive this flat, visible outline. */
private fun Context.settingsInteractiveSurface(primary: Boolean = false) = StateListDrawable().apply {
    fun blend(channel: (Int) -> Int) = (channel(muted) * 74 + channel(cardSurface) * 26 + 50) / 100
    val border = Color.rgb(blend(Color::red), blend(Color::green), blend(Color::blue))
    addState(intArrayOf(-android.R.attr.state_enabled),
        aeroFlatFace(surface, (muted and 0x00FFFFFF) or 0x35000000, 10, plain = true))
    addState(intArrayOf(android.R.attr.state_focused),
        aeroFlatFace(if (primary) accent else tint, if (primary) onAccent else accent, 10, primary))
    addState(intArrayOf(android.R.attr.state_pressed),
        aeroFlatFace(if (primary) accent else tint, if (primary) onAccent else accent, 10, primary, pressed = true))
    addState(intArrayOf(android.R.attr.state_selected), aeroFlatFace(tint, accent, 10))
    addState(intArrayOf(), aeroFlatFace(if (primary) accent else cardSurface, if (primary) accent else border, 10, primary))
}

internal fun Context.settingsHeading(title: String) = textLabel(title, 14f, true).apply {
    setTextColor(muted)
    isAccessibilityHeading = true
    setPaddingRelative(dp(8), 0, dp(8), dp(4))
}

internal fun Context.settingsActionButton(label: String, primary: Boolean = false, action: () -> Unit) =
    flatAction(label, primary, action = action).apply {
        background = settingsInteractiveSurface(primary)
        gravity = Gravity.CENTER
        setPaddingRelative(dp(12), dp(8), dp(12), dp(8))
    }

/** Settings are navigation and choices, not raised primary actions. */
private fun Context.settingsInk() = ColorStateList(
    arrayOf(intArrayOf(android.R.attr.state_selected), intArrayOf()),
    intArrayOf(aeroLinkInk(), ink)
)

internal fun Context.settingsTab(label: String, action: () -> Unit) = Button(this).apply {
    text = label
    isAllCaps = false
    typeface = Typeface.create(Typeface.DEFAULT, 700, false)
    textSize = contentSp(16f)
    minWidth = 0
    minHeight = dp(48)
    stateListAnimator = null
    backgroundTintList = null
    background = settingsInteractiveSurface()
    setTextColor(settingsInk())
    setPadding(dp(8), dp(6), dp(8), dp(6))
    setOnClickListener { action() }
}

internal fun Context.settingsValueRow(title: String, value: String, navigation: Boolean = true, action: () -> Unit) =
    SettingsValueRow(this, title, value, navigation, action)

internal class SettingsValueRow(context: Context, private val title: String, value: String,
                                private val navigation: Boolean, action: () -> Unit) : LinearLayout(context) {
    private val detail: TextView = context.textLabel(value, 15f)
    private val cue: TextView = context.textLabel("", 19f, true).apply {
        gravity = Gravity.CENTER
        setTextColor(aeroLinkInk())
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    init {
        val textOnlyAction = !navigation && value.isBlank()
        val compact = resources.configuration.fontScale > 1.35f
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = context.dp(48)
        background = context.settingsInteractiveSurface()
        setPaddingRelative(context.dp(12), context.dp(8), context.dp(if (textOnlyAction) 12 else 8), context.dp(8))
        isFocusable = true
        setOnClickListener { action() }
        accessibilityDelegate = object : View.AccessibilityDelegate() {
            override fun onInitializeAccessibilityNodeInfo(
                host: View, info: android.view.accessibility.AccessibilityNodeInfo
            ) {
                super.onInitializeAccessibilityNodeInfo(host, info)
                info.className = Button::class.java.name
            }
        }
        addView(LinearLayout(context).apply {
            orientation = if (compact) VERTICAL else HORIZONTAL
            gravity = if (compact) Gravity.START else Gravity.CENTER_VERTICAL
            addView(context.textLabel(title, 16f).apply {
                if (textOnlyAction) gravity = Gravity.CENTER
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }, if (compact || value.isBlank()) LayoutParams(-1, -2) else LayoutParams(0, -2, 1.1f))
            if (value.isNotBlank()) addView(detail.apply {
                gravity = if (compact) Gravity.START else Gravity.END
                setTextColor(muted)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }, if (compact) LayoutParams(-1, -2) else LayoutParams(0, -2, 1f).apply {
                marginStart = context.dp(8)
            })
        }, LayoutParams(0, -2, 1f))
        addView(cue, LayoutParams(context.dp(24), -2).apply { marginStart = context.dp(4) })
        updateValue(value)
    }

    fun updateValue(value: String, expanded: Boolean? = null) {
        detail.text = value
        cue.text = when (expanded) { true -> "▴"; false -> "▾"; null -> if (navigation) "›" else "" }
        cue.visibility = if (cue.text.isBlank()) View.GONE else View.VISIBLE
        contentDescription = if (value.isBlank()) title else "$title, $value"
        val state = when (expanded) { true -> "Đã mở"; false -> "Đã thu gọn"; null -> null }
        if (android.os.Build.VERSION.SDK_INT >= 30) stateDescription = state
        else if (state != null) contentDescription = "$contentDescription, $state"
    }
}

/** Collapsible flat row, shared with the review APK. The content can be built before attachment. */
internal class SettingsDisclosure(context: Context, title: String, value: String = "", opened: Boolean = false) :
    LinearLayout(context) {
    val body = LinearLayout(context).apply {
        orientation = VERTICAL
        setPaddingRelative(context.dp(8), context.dp(4), context.dp(8), context.dp(4))
    }
    var isExpanded = opened
        private set
    private val header = context.settingsValueRow(title, value) { show(!isExpanded) }
    private val summary = value

    init {
        orientation = VERTICAL
        addView(header, LayoutParams(-1, -2))
        addView(body, LayoutParams(-1, -2))
        show(opened)
    }

    fun show(open: Boolean) {
        val returnFocus = !open && body.hasFocus()
        isExpanded = open
        header.updateValue(summary, expanded = open)
        body.visibility = if (open) View.VISIBLE else View.GONE
        if (returnFocus) header.requestFocus()
    }
}

/** Non-modal dropdowns open in place, with at most one open on this page. */
internal class SettingsDropdowns(private val context: Context) {
    private var closeOpen: (() -> Unit)? = null

    fun close(): Boolean {
        val close = closeOpen ?: return false
        closeOpen = null
        close()
        return true
    }

    fun row(title: String, labels: List<String>, current: Int, canChange: () -> Boolean,
            apply: (Int) -> Unit): View = with(context) {
        var selected = current
        val choices = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPaddingRelative(dp(12), 0, 0, dp(4))
            visibility = View.GONE
        }
        lateinit var header: SettingsValueRow
        val options = labels.mapIndexed { index, _ ->
            settingsActionButton("") {
                if (canChange()) {
                    val changed = index != selected
                    selected = index
                    val restoreFocus = choices.hasFocus()
                    close()
                    if (restoreFocus) header.requestFocus()
                    if (changed) apply(index)
                }
            }.apply {
                gravity = Gravity.START or Gravity.CENTER_VERTICAL
                choices.addView(this, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })
            }
        }
        fun paint(expanded: Boolean) {
            header.updateValue(labels[selected], expanded)
            options.forEachIndexed { i, option ->
                option.isSelected = i == selected
                option.text = if (i == selected) "✓  ${labels[i]}" else labels[i]
                option.contentDescription = if (i == selected) "${labels[i]}, đã chọn" else labels[i]
            }
        }
        header = settingsValueRow(title, labels[selected]) {
            if (canChange()) {
                if (choices.visibility == View.VISIBLE) close()
                else {
                    close()
                    choices.visibility = View.VISIBLE
                    paint(true)
                    closeOpen = { choices.visibility = View.GONE; paint(false) }
                }
            }
        }
        paint(false)
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(header, LinearLayout.LayoutParams(-1, -2))
            addView(choices, LinearLayout.LayoutParams(-1, -2))
        }
    }
}

private fun Context.settingsControlIcon(icon: Int, label: String, action: () -> Unit) =
    flatIcon(icon, label, action).apply {
        background = settingsInteractiveSurface()
        tooltipText = label
        foreground?.setTintList(ColorStateList(
            arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf(android.R.attr.state_selected), intArrayOf()),
            intArrayOf(muted, accent, ink)
        ))
    }

internal fun nextSettingsValue(current: Int, delta: Int, range: IntRange) =
    (current + delta).coerceIn(range)

internal fun Context.settingsStepper(title: String, initial: Int, range: IntRange, step: Int, unit: String,
                                     canChange: () -> Boolean, apply: (Int) -> Unit) =
    LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPaddingRelative(dp(8), dp(4), dp(8), dp(4))
        var current = initial.coerceIn(range)
        val label = textLabel(title, 16f, true).apply { gravity = Gravity.START }
        val amount = textLabel("", 16f, true).apply {
            gravity = Gravity.CENTER
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        val controls = LinearLayout(context).apply { gravity = Gravity.CENTER }
        lateinit var minus: Button
        lateinit var plus: Button
        fun refresh() {
            amount.text = "$current$unit"
            amount.contentDescription = "$title: $current$unit"
            minus.isEnabled = current > range.first
            plus.isEnabled = current < range.last
        }
        fun adjust(delta: Int) {
            if (!canChange()) return
            val next = nextSettingsValue(current, delta, range)
            if (next == current) return
            current = next
            refresh()
            apply(next)
        }
        minus = settingsControlIcon(R.drawable.ic_glass_minus, "Giảm $title") { adjust(-step) }
        plus = settingsControlIcon(R.drawable.ic_glass_plus, "Tăng $title") { adjust(step) }
        controls.addView(minus, LayoutParams(dp(48), dp(48)))
        controls.addView(amount, LayoutParams(0, -2, 1f))
        controls.addView(plus, LayoutParams(dp(48), dp(48)))
        if (resources.configuration.fontScale > 1.35f) {
            addView(label, LayoutParams(-1, -2))
            addView(controls, LayoutParams(-1, -2))
        } else {
            addView(LinearLayout(context).apply {
                gravity = Gravity.CENTER_VERTICAL
                addView(label, LayoutParams(0, -2, 1f))
                addView(controls, LayoutParams(dp(158), -2))
            }, LayoutParams(-1, -2))
        }
        refresh()
    }

internal fun Context.settingsGap() = View(this).apply {
    minimumHeight = dp(6)
    layoutParams = LinearLayout.LayoutParams(-1, dp(6))
    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
}

/** The approved compact clock preview and four icon targets are shared by app and preview. */
internal fun Context.clockAppearancePanel(canChange: () -> Boolean, appearanceChanged: () -> Unit = {}) =
    LinearLayout(this).apply {
        val ctx = context
        val prefs = preferences()
        orientation = LinearLayout.VERTICAL
        val corners = listOf(Gravity.TOP or Gravity.START, Gravity.TOP or Gravity.END,
            Gravity.BOTTOM or Gravity.START, Gravity.BOTTOM or Gravity.END)
        val labels = listOf("Trên trái", "Trên phải", "Dưới trái", "Dưới phải")
        val icons = listOf(R.drawable.ic_clock_top_left, R.drawable.ic_clock_top_right,
            R.drawable.ic_clock_bottom_left, R.drawable.ic_clock_bottom_right)
        val badge = textLabel("24:59", 18f, true).apply {
            background = rounded(tint, 8)
            setPadding(dp(6), dp(4), dp(6), dp(4))
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val frame = FrameLayout(ctx).apply {
            background = glassPanel(12)
            contentDescription = "Xem trước đồng hồ nổi"
            addView(badge, FrameLayout.LayoutParams(-2, -2))
        }
        val buttons = mutableListOf<Button>()
        fun refresh() {
            val selected = corners.indexOf(prefs.getInt("corner", corners[1])).let { if (it < 0) 1 else it }
            badge.textSize = prefs.getInt("size", 18).coerceIn(12, 32).toFloat()
            badge.alpha = prefs.getInt("opacity", 80).coerceIn(10, 100) / 100f
            frame.minimumHeight = maxOf(dp(100), (badge.textSize * 1.4f).toInt() + dp(24))
            badge.layoutParams = (badge.layoutParams as FrameLayout.LayoutParams).apply {
                gravity = corners[selected]
                setMargins(dp(6), dp(6), dp(6), dp(6))
            }
            buttons.forEachIndexed { i, button -> button.isSelected = i == selected }
        }
        val grid = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        for (r in 0..1) {
            val row = LinearLayout(ctx)
            for (c in 0..1) {
                val i = r * 2 + c
                val button = settingsControlIcon(icons[i], labels[i]) {
                    if (canChange()) {
                        prefs.edit().putInt("corner", corners[i]).apply()
                        refresh()
                        appearanceChanged()
                    }
                }
                buttons.add(button)
                row.addView(button, LayoutParams(dp(48), dp(48)).apply { if (c == 1) marginStart = dp(4) })
            }
            grid.addView(row, LayoutParams(-2, -2).apply { if (r == 1) topMargin = dp(4) })
        }
        val stack = resources.configuration.screenWidthDp < 295 || resources.configuration.fontScale > 1.5f
        val top = LinearLayout(ctx).apply {
            orientation = if (stack) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            addView(frame, LayoutParams(dp(if (stack) 174 else 130), -2))
            addView(grid, LayoutParams(-2, -2).apply {
                if (stack) topMargin = dp(8) else marginStart = dp(10)
            })
        }
        addView(top, LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
        fun addStepper(key: String, title: String, init: Int, range: IntRange, step: Int, unit: String) {
            addView(settingsGap())
            addView(settingsStepper(title, prefs.getInt(key, init), range, step, unit, canChange) {
                prefs.edit().putInt(key, it).apply()
                refresh()
                appearanceChanged()
            })
        }
        addStepper("size", "Cỡ chữ", 18, 12..32, 1, " sp")
        addStepper("opacity", "Độ mờ", 80, 10..100, 5, "%")
        refresh()
    }
