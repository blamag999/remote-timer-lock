package io.github.blamag999.remotetimerlock

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable
import android.widget.LinearLayout
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.provider.Settings
import android.view.View
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView

private val palettes = listOf(
    "#F5F7FB #FFFFFF #1E293B #475569 #64748B #2563EB #FFFFFF #E8EFFC #166534 #92400E #9B2539",
    "#111827 #1F2937 #F1F5F9 #CBD5E1 #94A3B8 #93C5FD #172554 #243B63 #86EFAC #FCD34D #FFB9C2",
    "#F7F7FC #FFFFFF #242438 #52526B #71718B #5145CD #FFFFFF #EEECFC #166534 #92400E #9B2539",
    "#18182A #25253B #F5F3FF #D1D1E6 #A5A5BD #B9B4FF #25204D #39335F #86EFAC #FCD34D #FFB9C2",
    "#FAF9F6 #FFFFFF #292D32 #525B56 #68766E #34665C #FFFFFF #E8EFEB #166534 #92400E #9B2539",
    "#1B211F #29312E #F4F4F0 #C5D1CA #9CAEA4 #A2D5C5 #183B32 #304B42 #86EFAC #FCD34D #FFB9C2"
).map { row -> row.split(" ").map { Color.parseColor(it) } }
private var palette = palettes[0]
internal val surface get() = palette[0]
internal val cardSurface get() = palette[1]
internal val onAccent get() = palette[6]
internal val ink get() = palette[2]
internal val muted get() = palette[3]
internal val accent get() = palette[5]
internal val tint get() = palette[7]
internal val successInk get() = palette[8]
internal val warningInk get() = palette[9]
internal val errorInk get() = palette[10]

internal fun Context.applyPalette() {
    val systemDark = resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK ==
        android.content.res.Configuration.UI_MODE_NIGHT_YES
    val dark = when (preferences().getInt("mode", 0)) {
        1 -> false
        2 -> true
        else -> systemDark
    }
    palette = palettes[preferences().getInt("theme", 0).coerceIn(0, 2) * 2 + if (dark) 1 else 0]
}

internal const val ANIM_DURATION_MS = 200L

internal fun Context.dp(value: Int): Int = (value * resources.displayMetrics.density + 0.5f).toInt()

internal fun Context.rounded(color: Int, radius: Int = 12) = GradientDrawable().apply {
    setColor(color)
    cornerRadius = dp(radius).toFloat()
}

internal const val DEVICE_LAYOUT = "device_layout"

internal val Context.tabletLayout: Boolean
    get() = preferences().getInt(DEVICE_LAYOUT,
        if (resources.configuration.smallestScreenWidthDp >= 600) 1 else 0) == 1

internal fun Context.uiScale(): Float =
    (0.875f + (resources.configuration.screenWidthDp - 320) / 1600f).coerceIn(0.875f, 1.18f) *
        if (tabletLayout) 1.15f else 1f

internal fun Context.textLabel(value: String, size: Float = 16f, bold: Boolean = false) =
    TextView(this).apply {
        text = value
        textSize = size * uiScale()
        setTextColor(ink)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

private fun Int.shade(factor: Float): Int {
    fun channel(v: Int) = (v * factor).toInt().coerceIn(0, 255)
    return Color.rgb(channel(Color.red(this)), channel(Color.green(this)), channel(Color.blue(this)))
}

internal fun Button.raised(primary: Boolean) {
    val radius = context.dp(16).toFloat()
    fun face(pressed: Boolean, focused: Boolean): LayerDrawable {
        val edge = if (primary) accent.shade(.70f) else tint
        val top = if (primary) accent.shade(1.10f) else cardSurface
        val bottom = if (primary) accent.shade(.91f) else cardSurface
        val front = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(if (pressed) bottom else top, bottom)).apply {
            cornerRadius = radius
            setStroke(context.dp(if (focused) 2 else 1),
                if (focused) ink else if (primary) 0x55FFFFFF else accent)
        }
        return LayerDrawable(arrayOf(context.rounded(edge, 16), front)).apply {
            val depth = context.dp(if (primary) 4 else 2)
            setLayerInset(0, 0, if (pressed) depth else 0, 0, 0)
            setLayerInset(1, 0, if (pressed) depth else 0, 0, if (pressed) 0 else depth)
        }
    }
    backgroundTintList = null
    background = StateListDrawable().apply {
        addState(intArrayOf(android.R.attr.state_pressed), face(true, false))
        addState(intArrayOf(android.R.attr.state_focused), face(false, true))
        addState(intArrayOf(), face(false, false))
    }
    stateListAnimator = null
    elevation = context.dp(if (primary) 4 else 2).toFloat()
    setTextColor(if (primary) onAccent else accent)
}

internal fun Button.clockPositionGlass() {
    val color = if (isSelected) accent else muted
    fun translucent(alpha: Int) = (color and 0x00FFFFFF) or (alpha shl 24)
    fun face(pressed: Boolean, focused: Boolean): LayerDrawable {
        val front = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(translucent(if (pressed) 64 else 14), translucent(if (pressed) 48 else 32))).apply {
            cornerRadius = context.dp(12).toFloat()
            setStroke(context.dp(if (focused || isSelected) 2 else 1),
                if (focused) ink else translucent(if (isSelected) 190 else 92))
        }
        val depth = context.dp(2)
        return LayerDrawable(arrayOf(context.rounded(translucent(48), 12), front)).apply {
            setLayerInset(0, 0, if (pressed) depth else 0, 0, 0)
            setLayerInset(1, 0, if (pressed) depth else 0, 0, if (pressed) 0 else depth)
        }
    }
    background = StateListDrawable().apply {
        addState(intArrayOf(android.R.attr.state_pressed), face(true, false))
        addState(intArrayOf(android.R.attr.state_focused), face(false, true))
        addState(intArrayOf(), face(false, false))
    }
}

internal fun LinearLayout.divided() {
    dividerDrawable = object : android.graphics.drawable.ColorDrawable((ink and 0x00FFFFFF) or 0x28000000) {
        override fun getIntrinsicHeight() = context.dp(1)
        override fun getIntrinsicWidth() = context.dp(1)
    }
    showDividers = LinearLayout.SHOW_DIVIDER_MIDDLE
}

// Match direct actions after text wrapping, including accessibility font sizes.
internal class ActionColumn(context: Context) : LinearLayout(context) {
    init { orientation = VERTICAL }
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val buttons = (0 until childCount).map { getChildAt(it) }.filterIsInstance<Button>()
            .filter { it.visibility != GONE && it.layoutParams.width == LayoutParams.MATCH_PARENT }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        if (buttons.size < 2) return
        val tallest = buttons.maxOf { it.measuredHeight }
        if (buttons.all { it.measuredHeight == tallest }) return
        val heights = buttons.map { it.layoutParams.height }
        buttons.forEach { it.layoutParams.height = tallest }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        buttons.forEachIndexed { i, button -> button.layoutParams.height = heights[i] }
    }
}

internal fun Context.actionButton(value: String, primary: Boolean = false, action: () -> Unit) =
    Button(this).apply {
        text = value
        isAllCaps = false
        textSize = 16f * uiScale()
        setTypeface(typeface, Typeface.BOLD)
        minHeight = dp(if (tabletLayout) 64 else 54)
        raised(primary)
        setPadding(dp(12), dp(10), dp(12), dp(12))
        setOnClickListener { action() }
    }

internal fun Context.appLogoView(sizeDp: Int = 40): ImageView =
    ImageView(this).apply {
        setImageResource(R.drawable.ic_app_logo)
        contentDescription = "Remote Timer Lock"
        scaleType = ImageView.ScaleType.FIT_CENTER
        val px = dp(sizeDp)
        layoutParams = android.view.ViewGroup.LayoutParams(px, px)
    }

internal fun Context.animationsEnabled(): Boolean {
    if (!ValueAnimator.areAnimatorsEnabled()) return false
    val scale = runCatching {
        Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }.getOrDefault(1f)
    return scale > 0f
}

internal fun View.fadeIn(targetAlpha: Float = 1f, durationMs: Long = ANIM_DURATION_MS) {
    animate().cancel()
    if (!context.animationsEnabled()) {
        alpha = targetAlpha
        return
    }
    alpha = 0f
    animate()
        .alpha(targetAlpha)
        .setDuration(durationMs)
        .setInterpolator(DecelerateInterpolator())
        .start()
}

internal fun View.animateModalEnter(durationMs: Long = ANIM_DURATION_MS) {
    animate().cancel()
    if (!context.animationsEnabled()) {
        alpha = 1f
        scaleX = 1f
        scaleY = 1f
        return
    }
    alpha = 0f
    scaleX = 0.95f
    scaleY = 0.95f
    animate()
        .alpha(1f)
        .scaleX(1f)
        .scaleY(1f)
        .setDuration(durationMs)
        .setInterpolator(DecelerateInterpolator())
        .start()
}

internal fun View.animateModalExit(durationMs: Long = ANIM_DURATION_MS, onEnd: () -> Unit) {
    animate().cancel()
    if (!context.animationsEnabled()) {
        onEnd()
        return
    }
    animate()
        .alpha(0f)
        .scaleX(0.95f)
        .scaleY(0.95f)
        .setDuration(durationMs)
        .setInterpolator(AccelerateInterpolator())
        .withEndAction { onEnd() }
        .start()
}

internal fun Context.rewardStepper(host: android.widget.LinearLayout, maximum: Int, start: (Int) -> Unit) {
    var minutes = maximum
    val row = android.widget.LinearLayout(this).apply { gravity = android.view.Gravity.CENTER }
    host.addView(row, android.widget.LinearLayout.LayoutParams(-1, -2))
    val amount = textLabel("$minutes phút", 20f, true).apply { gravity = android.view.Gravity.CENTER }
    fun step(delta: Int) = actionButton(if (delta < 0) "−" else "+") {
        minutes = (minutes + delta).coerceIn(5, maximum)
        amount.text = "$minutes phút"
    }.apply { contentDescription = if (delta < 0) "−5 phút" else "+5 phút" }
    row.addView(step(-5), dp(60), dp(54))
    row.addView(amount, android.widget.LinearLayout.LayoutParams(0, -2, 1f))
    row.addView(step(5), dp(60), dp(54))
    host.addView(actionButton("Bắt đầu", true) { start(minutes) },
        android.widget.LinearLayout.LayoutParams(-1, -2))
}

// Measure against the actual parent width, including split screen and window insets.
internal class StudyGrid(
    context: Context,
    private val tiles: Boolean = false,
    gap: Int = if (tiles) 6 else 12,
    private val minimum: Int = 48,
    private val fixedColumns: Int = 2
) : android.view.ViewGroup(context) {
    private var columns = 2
    private var cellWidth = 0
    private var cellHeight = 0
    private val spacing = context.dp(gap)
    private val tablet = context.tabletLayout

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val tile = minOf(width, context.dp(if (tablet) 60 else 48))
        columns = if (tiles) ((width + spacing) / (tile + spacing)).coerceAtLeast(1) else fixedColumns
        cellWidth = if (tiles) tile else ((width - (columns - 1) * spacing) / columns).coerceAtLeast(0)
        val exact = MeasureSpec.makeMeasureSpec(cellWidth, MeasureSpec.EXACTLY)
        cellHeight = context.dp(if (tablet) maxOf(minimum, 60) else minimum)
        if (!tiles) for (i in 0 until childCount) {
            val child = getChildAt(i)
            child.measure(exact, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
            cellHeight = maxOf(cellHeight, child.measuredHeight)
        }
        for (i in 0 until childCount) {
            getChildAt(i).measure(exact, MeasureSpec.makeMeasureSpec(cellHeight, MeasureSpec.EXACTLY))
        }
        val rows = (childCount + columns - 1) / columns
        setMeasuredDimension(width, resolveSize((rows * (cellHeight + spacing) - spacing).coerceAtLeast(0), heightMeasureSpec))
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        for (i in 0 until childCount) {
            val column = i % columns
            val count = minOf(columns, childCount - i + column)
            val start = (width - count * cellWidth - (count - 1) * spacing) / 2
            val x = start + column * (cellWidth + spacing)
            val y = (i / columns) * (cellHeight + spacing)
            getChildAt(i).layout(x, y, x + cellWidth, y + cellHeight)
        }
    }
}

internal fun Context.studyButton(value: String, primary: Boolean = false, tile: Boolean = false, action: () -> Unit) =
    actionButton(value, primary, action).apply {
        minWidth = 0
        val tablet = tabletLayout
        minHeight = dp(if (tablet) 60 else 48)
        val maxTileSp = if (tablet) 26 else 21
        textSize = if (tile) maxTileSp.toFloat() else if (tablet) 20f else 16f
        gravity = android.view.Gravity.CENTER
        setSingleLine(false)
        setTypeface(typeface, Typeface.BOLD)
        if (tile) setPadding(0, 0, 0, 0) else setPadding(dp(10), dp(10), dp(10), dp(10))
        if (tile) setAutoSizeTextTypeUniformWithConfiguration(12, maxTileSp, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
    }
