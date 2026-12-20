package io.github.blamag999.remotetimerlock

import android.app.AlertDialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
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
    background = flatControlSurface(outlined = false)
    setTextColor(settingsInk())
    setPadding(dp(8), dp(6), dp(8), dp(6))
    setOnClickListener { action() }
}

internal fun Context.settingsValueRow(title: String, value: String, action: () -> Unit) =
    LinearLayout(this).apply {
        orientation = if (resources.configuration.fontScale > 1.35f) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
        gravity = if (orientation == LinearLayout.VERTICAL) Gravity.START else Gravity.CENTER_VERTICAL
        minimumHeight = dp(48)
        background = flatControlSurface(outlined = false)
        setPadding(dp(12), dp(8), dp(12), dp(8))
        contentDescription = if (value.isBlank()) title else "$title, $value"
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
        }, if (small || value.isBlank()) LinearLayout.LayoutParams(-1, -2) else LinearLayout.LayoutParams(0, -2, 1f))
        if (value.isNotBlank()) addView(textLabel(value, 15f).apply {
            gravity = if (small) Gravity.START else Gravity.END
            setTextColor(muted)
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

internal fun Context.editSettingsNumber(title: String, value: Int, range: IntRange,
                                        canChange: () -> Boolean, apply: (Int) -> Unit) {
    if (!canChange()) return
    val edit = EditText(settingsDialogContext()).apply {
        inputType = InputType.TYPE_CLASS_NUMBER
        filters = arrayOf(InputFilter.LengthFilter(3))
        setText(value.toString())
        selectAll()
    }
    val content = LinearLayout(edit.context).apply {
        setPadding(dp(24), 0, dp(24), 0)
        addView(edit, LinearLayout.LayoutParams(-1, -2))
    }
    val dialog = AlertDialog.Builder(edit.context)
        .setTitle(title).setView(content).setNegativeButton("Hủy", null)
        .setPositiveButton("Lưu", null).create()
    dialog.setOnShowListener {
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            if (!canChange()) { dialog.dismiss(); return@setOnClickListener }
            val entered = edit.text.toString().toIntOrNull()
            if (entered == null || entered !in range) edit.error = "Nhập từ ${range.first} đến ${range.last}."
            else {
                apply(entered)
                dialog.dismiss()
            }
        }
    }
    dialog.show()
}

internal fun Context.settingsDivider() = View(this).apply {
    setBackgroundColor((muted and 0x00FFFFFF) or 0x29000000)
    layoutParams = LinearLayout.LayoutParams(-1, dp(1))
    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
}

/** One row per setting, with a shared clock preview and values shown at a glance. */
internal fun Context.clockAppearancePanel(canChange: () -> Boolean, appearanceChanged: () -> Unit = {}) =
    LinearLayout(this).apply {
        val ctx = context
        val prefs = preferences()
        orientation = LinearLayout.VERTICAL
        val corners = listOf(Gravity.TOP or Gravity.START, Gravity.TOP or Gravity.END,
            Gravity.BOTTOM or Gravity.START, Gravity.BOTTOM or Gravity.END)
        val labels = listOf("Trên trái", "Trên phải", "Dưới trái", "Dưới phải")
        fun currentCorner() = corners.indexOf(prefs.getInt("corner", corners[1])).coerceAtLeast(0)
        val badge = textLabel("24:59", 18f, true).apply {
            background = rounded(tint, 8)
            setPadding(dp(6), dp(4), dp(6), dp(4))
        }
        val frame = FrameLayout(ctx).apply {
            background = rounded(surface, 12)
            contentDescription = "Xem trước đồng hồ nổi"
            addView(badge, FrameLayout.LayoutParams(-2, -2))
        }
        addView(frame, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(4) })
        val rows = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        addView(rows, LinearLayout.LayoutParams(-1, -2))

        fun refreshPreview() {
            badge.textSize = prefs.getInt("size", 18).toFloat()
            badge.alpha = prefs.getInt("opacity", 80) / 100f
            frame.minimumHeight = maxOf(dp(76), (badge.textSize * 1.4f).toInt() + dp(26))
            badge.layoutParams = (badge.layoutParams as FrameLayout.LayoutParams).apply {
                gravity = corners[currentCorner()]
                setMargins(dp(6), dp(6), dp(6), dp(6))
            }
        }

        fun refreshRows() {
            rows.removeAllViews()
            val selected = currentCorner()
            rows.addView(settingsValueRow("Vị trí", labels[selected]) {
                if (canChange()) pickSettingsValue("Vị trí", labels, selected) { index ->
                    if (canChange()) {
                        prefs.edit().putInt("corner", corners[index]).apply()
                        refreshPreview()
                        refreshRows()
                        appearanceChanged()
                    }
                }
            })
            fun number(key: String, title: String, initial: Int, min: Int, max: Int, unit: String) {
                rows.addView(settingsDivider())
                rows.addView(settingsValueRow(title, "${prefs.getInt(key, initial)}$unit") {
                    editSettingsNumber(title, prefs.getInt(key, initial), min..max, canChange) { entered ->
                        prefs.edit().putInt(key, entered).apply()
                        refreshPreview()
                        refreshRows()
                        appearanceChanged()
                    }
                })
            }
            number("size", "Cỡ chữ", 18, 12, 32, " sp")
            number("opacity", "Độ mờ", 80, 10, 100, "%")
        }
        refreshPreview()
        refreshRows()
    }
