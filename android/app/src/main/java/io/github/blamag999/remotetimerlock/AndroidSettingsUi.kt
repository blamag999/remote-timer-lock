package io.github.blamag999.remotetimerlock

import android.app.AlertDialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.text.InputFilter
import android.text.InputType
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout

/** Settings are navigation and choices, not raised primary actions. */
private fun Context.settingsSurface() = StateListDrawable().apply {
    fun face(fill: Int, line: Int? = null) = GradientDrawable().apply {
        setColor(fill)
        cornerRadius = dp(12).toFloat()
        if (line != null) setStroke(dp(1), line)
    }
    val hairline = (muted and 0x00FFFFFF) or 0x37000000
    addState(intArrayOf(android.R.attr.state_focused), face(tint, accent))
    addState(intArrayOf(android.R.attr.state_pressed), face(tint))
    addState(intArrayOf(android.R.attr.state_selected), face(tint, hairline))
    addState(intArrayOf(), face(Color.TRANSPARENT, hairline))
}

private fun Context.settingsInk() = ColorStateList(
    arrayOf(intArrayOf(android.R.attr.state_selected), intArrayOf()),
    intArrayOf(accent, ink)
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
    background = settingsSurface()
    setTextColor(settingsInk())
    setPadding(dp(8), dp(6), dp(8), dp(6))
    setOnClickListener { action() }
}

internal fun Context.settingsValueRow(title: String, value: String, action: () -> Unit) =
    LinearLayout(this).apply {
        orientation = if (resources.configuration.fontScale > 1.35f) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
        gravity = if (orientation == LinearLayout.VERTICAL) Gravity.START else Gravity.CENTER_VERTICAL
        minimumHeight = dp(48)
        background = settingsSurface()
        setPadding(dp(12), dp(8), dp(12), dp(8))
        contentDescription = "$title, $value"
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
        val small = orientation == LinearLayout.VERTICAL
        addView(textLabel(title, 16f, true).apply {
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, if (small) LinearLayout.LayoutParams(-1, -2) else LinearLayout.LayoutParams(0, -2, 1f))
        addView(textLabel(value, 15f).apply {
            gravity = if (small) Gravity.START else Gravity.END
            setTextColor(accent)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, if (small) LinearLayout.LayoutParams(-1, -2) else LinearLayout.LayoutParams(0, -2, 1f).apply {
            marginStart = dp(12)
        })
    }

private fun Context.settingsDialogContext() = ContextThemeWrapper(this,
    if (Color.luminance(surface) < .35f) android.R.style.Theme_Material_Dialog_Alert
    else android.R.style.Theme_Material_Light_Dialog_Alert)

internal fun Context.pickSettingsValue(title: String, labels: List<String>, current: Int, apply: (Int) -> Unit) {
    AlertDialog.Builder(settingsDialogContext()).setTitle(title)
        .setSingleChoiceItems(labels.toTypedArray(), current) { dialog, i ->
            dialog.dismiss()
            if (i != current) apply(i)
        }
        .setNegativeButton("Đóng", null).show()
}

private fun Context.settingsIcon(icon: Int, label: String, action: () -> Unit) = settingsTab("", action).apply {
    contentDescription = label
    minWidth = dp(48)
    setPadding(0, 0, 0, 0)
    foregroundGravity = Gravity.CENTER
    foreground = getDrawable(icon)?.mutate()?.apply { setTintList(settingsInk()) }
}

/** Same controls in app and preview; package preferences and permission guard stay with their owner. */
internal fun Context.clockAppearancePanel(canChange: () -> Boolean, appearanceChanged: () -> Unit = {}) =
    LinearLayout(this).apply {
        val ctx = context
        val prefs = preferences()
        orientation = LinearLayout.VERTICAL
        val cornerValues = listOf(Gravity.TOP or Gravity.START, Gravity.TOP or Gravity.END,
            Gravity.BOTTOM or Gravity.START, Gravity.BOTTOM or Gravity.END)
        val cornerLabels = listOf("Trên trái", "Trên phải", "Dưới trái", "Dưới phải")
        val icons = listOf(R.drawable.ic_clock_top_left, R.drawable.ic_clock_top_right,
            R.drawable.ic_clock_bottom_left, R.drawable.ic_clock_bottom_right)
        val badge = textLabel("24:59", 18f, true).apply {
            background = rounded(tint, 8)
            setPadding(dp(6), dp(4), dp(6), dp(4))
        }
        val frame = FrameLayout(ctx).apply {
            background = GradientDrawable().apply {
                setColor(cardSurface)
                setStroke(dp(1), (muted and 0x00FFFFFF) or 0x37000000)
                cornerRadius = dp(12).toFloat()
            }
            contentDescription = "Xem trước đồng hồ nổi"
            addView(badge, FrameLayout.LayoutParams(-2, -2))
        }
        val positions = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        val buttons = mutableListOf<Button>()
        fun refresh() {
            val corner = prefs.getInt("corner", Gravity.TOP or Gravity.END)
            badge.textSize = prefs.getInt("size", 18).toFloat()
            badge.alpha = prefs.getInt("opacity", 80) / 100f
            badge.layoutParams = (badge.layoutParams as FrameLayout.LayoutParams).apply {
                gravity = corner
                setMargins(dp(6), dp(6), dp(6), dp(6))
            }
            buttons.forEachIndexed { i, button -> button.isSelected = corner == cornerValues[i] }
        }
        for (r in 0..1) {
            val line = LinearLayout(ctx).apply { gravity = Gravity.CENTER }
            positions.addView(line, LinearLayout.LayoutParams(-2, -2).apply { if (r == 1) topMargin = dp(4) })
            for (c in 0..1) {
                val i = r * 2 + c
                val b = settingsIcon(icons[i], cornerLabels[i]) {
                    if (canChange()) {
                        prefs.edit().putInt("corner", cornerValues[i]).apply()
                        refresh()
                        appearanceChanged()
                    }
                }
                buttons.add(b)
                line.addView(b, LinearLayout.LayoutParams(dp(48), dp(48)).apply { if (c == 1) marginStart = dp(4) })
            }
        }
        val stack = resources.configuration.screenWidthDp < 310 || resources.configuration.fontScale > 1.6f
        val top = LinearLayout(ctx).apply {
            orientation = if (stack) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        top.addView(frame, if (stack) LinearLayout.LayoutParams(-1, dp(88))
            else LinearLayout.LayoutParams(0, dp(100), 1f))
        top.addView(positions, LinearLayout.LayoutParams(-2, -2).apply {
            if (stack) topMargin = dp(8) else marginStart = dp(8)
        })
        addView(top, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })

        fun setting(key: String, title: String, initial: Int, min: Int, max: Int, step: Int, unit: String) {
            val row = LinearLayout(ctx).apply { gravity = Gravity.CENTER_VERTICAL }
            val value = Button(ctx).apply {
                isAllCaps = false
                typeface = Typeface.create(Typeface.DEFAULT, 700, false)
                textSize = contentSp(15f)
                backgroundTintList = null
                background = settingsSurface()
                setTextColor(ink)
                stateListAnimator = null
                minWidth = 0
                setPadding(dp(6), dp(4), dp(6), dp(4))
            }
            fun updateLabel() {
                value.text = "$title · ${prefs.getInt(key, initial)}$unit"
            }
            fun change(next: Int) {
                if (!canChange()) return
                prefs.edit().putInt(key, next.coerceIn(min, max)).apply()
                updateLabel()
                refresh()
                appearanceChanged()
            }
            value.setOnClickListener {
                if (!canChange()) return@setOnClickListener
                val edit = EditText(ctx.settingsDialogContext()).apply {
                    inputType = InputType.TYPE_CLASS_NUMBER
                    filters = arrayOf(InputFilter.LengthFilter(3))
                    setText(prefs.getInt(key, initial).toString())
                    selectAll()
                }
                val dialog = AlertDialog.Builder(ctx.settingsDialogContext())
                    .setTitle(title).setView(edit).setNegativeButton("Hủy", null)
                    .setPositiveButton("Lưu", null).create()
                dialog.setOnShowListener {
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                        val entered = edit.text.toString().toIntOrNull()
                        if (entered == null || entered !in min..max) {
                            edit.error = "Nhập từ $min đến $max."
                        } else {
                            change(entered)
                            dialog.dismiss()
                        }
                    }
                }
                dialog.show()
            }
            fun adjust(delta: Int) = settingsIcon(
                if (delta < 0) R.drawable.ic_glass_minus else R.drawable.ic_glass_plus,
                if (delta < 0) "Giảm $title" else "Tăng $title"
            ) { change(prefs.getInt(key, initial) + delta) }
            row.addView(adjust(-step), dp(48), dp(48))
            row.addView(value, LinearLayout.LayoutParams(0, -2, 1f).apply {
                marginStart = dp(6)
                marginEnd = dp(6)
            })
            row.addView(adjust(step), dp(48), dp(48))
            addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
            updateLabel()
        }
        setting("size", "Cỡ chữ", 18, 12, 32, 1, " sp")
        setting("opacity", "Độ mờ", 80, 10, 100, 5, "%")
        refresh()
    }
