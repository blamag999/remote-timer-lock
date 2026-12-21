package io.github.blamag999.remotetimerlock

import android.animation.ValueAnimator
import android.content.Context
import android.widget.LinearLayout
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.provider.Settings
import android.view.View
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import android.view.Gravity
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.widget.Button
import android.widget.EditText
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

internal const val AUTO_MODE = 0
internal const val LIGHT_MODE = 1
internal const val DARK_MODE = 2

internal fun Context.applyPalette() {
    val dark = when (preferences().getInt("mode", AUTO_MODE)) {
        DARK_MODE -> true
        LIGHT_MODE -> false
        else -> (resources.configuration.uiMode and
            android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
    }
    palette = palettes[preferences().getInt("theme", 0).coerceIn(0, 2) * 2 + if (dark) 1 else 0]
}

internal const val ANIM_DURATION_MS = 200L

internal fun Context.dp(value: Int): Int = (value * resources.displayMetrics.density + 0.5f).toInt()

internal fun Context.rounded(color: Int, radius: Int = 12) = GradientDrawable().apply {
    setColor(color)
    cornerRadius = dp(radius).toFloat()
}

internal fun Context.themedCheckBox(label: String) = android.widget.CheckBox(this).apply {
    text = label
    setTextColor(ink)
    minHeight = dp(48)
    gravity = Gravity.CENTER_VERTICAL
    buttonTintList = android.content.res.ColorStateList(
        arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
        intArrayOf(accent, muted)
    )
}

internal fun Context.inputSurface(radius: Int = 10) = android.graphics.drawable.StateListDrawable().apply {
    addState(intArrayOf(android.R.attr.state_focused), rounded(tint, radius).apply { setStroke(dp(2), accent) })
    addState(intArrayOf(), rounded(tint, radius).apply { setStroke(dp(1), muted) })
}

internal fun Context.floatingCounterStyle(view: TextView) {
    view.background = rounded(Color.argb(224, 18, 28, 45), 9).apply {
        setStroke(dp(1), Color.argb(72, 255, 255, 255))
    }
    view.setTextColor(Color.WHITE)
    view.setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT)
}

internal const val DEVICE_LAYOUT = "device_layout"

internal val Context.tabletLayout: Boolean
    get() = when (preferences().getInt(DEVICE_LAYOUT, -1)) {
        0 -> false
        1 -> true
        else -> resources.configuration.screenWidthDp >= 600
    }

internal fun Context.contentSp(size: Float): Float = size + if (tabletLayout && size in 14f..18f) 1f else 0f

internal fun Context.textLabel(value: String, size: Float = 16f, bold: Boolean = false) =
    TextView(this).apply {
        text = value
        textSize = contentSp(size)
        setTextColor(ink)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

/** Instruction copy and short prompts are centered independently of headings, data and options. */
internal fun TextView.centerInstruction() = apply { gravity = Gravity.CENTER }


internal enum class GlassRole(private val tintColor: Long, private val lightText: Long, private val darkText: Long) {
    NEUTRAL(0xFF7688A7, 0xFF374866, 0xFFD7E4FB),
    LEARN(0xFF7F3AEC, 0xFF5423A4, 0xFFDCC5FF),
    START(0xFF18A365, 0xFF09680B, 0xFFADFFD0),
    FORWARD(0xFF2083FF, 0xFF103E93, 0xFFBCD7FF),
    ACCENT(0, 0, 0);

    fun color(): Int = if (this == ACCENT) accent else tintColor.toInt()

    fun textColor(): Int =
        if (this == ACCENT) ink else if (Color.luminance(surface) < .35f) darkText.toInt() else lightText.toInt()
}

internal fun Button.raised(primary: Boolean, role: GlassRole = if (primary) GlassRole.ACCENT else GlassRole.NEUTRAL,
                           compact: Boolean = false) {
    val p = intArrayOf(paddingStart, paddingTop, paddingEnd, paddingBottom)
    backgroundTintList = null
    background = context.referenceButtonGlass(role, compact, primary)
    setPaddingRelative(p[0], p[1], p[2], p[3])
    stateListAnimator = null
    elevation = 0f // The source skin already includes a contact shadow.
    setTextColor(android.content.res.ColorStateList(
        arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf()),
        intArrayOf(muted, role.textColor())
    ))
    compoundDrawableTintList = textColors
}

internal fun Button.clockPositionGlass() = raised(isSelected,
    if (isSelected) GlassRole.FORWARD else GlassRole.NEUTRAL, compact = true)

internal fun Button.glassLettering() {
    val density = resources.displayMetrics.density
    typeface = Typeface.create(Typeface.DEFAULT, 850, false)
    val reflectedLight = if (Color.luminance(surface) < .35f) 0x33354565 else 0xCCFFFFFF.toInt()
    // A narrow lower-edge reflection reads as etched lettering, not a drop shadow.
    setShadowLayer(.7f * density, 0f, .75f * density, reflectedLight)
}

internal fun LinearLayout.divided() {
    dividerDrawable = object : android.graphics.drawable.ColorDrawable((ink and 0x00FFFFFF) or 0x28000000) {
        override fun getIntrinsicHeight() = context.dp(1)
        override fun getIntrinsicWidth() = context.dp(1)
    }
    showDividers = LinearLayout.SHOW_DIVIDER_MIDDLE
}

internal fun Context.actionGroupWidth(available: Int): Int =
    minOf((available * .80f).toInt(), dp(if (tabletLayout) 440 else 336)).coerceAtLeast(0)

// Reserve side margins and match direct actions after text wrapping.
internal class ActionColumn(context: Context) : LinearLayout(context) {
    init { orientation = VERTICAL }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val buttons = (0 until childCount).map { getChildAt(it) }.filterIsInstance<Button>()
            .filter { it.visibility != GONE && it.layoutParams.width == LayoutParams.MATCH_PARENT }
        val params = buttons.map { it.layoutParams as LayoutParams }
        val originalHeights = params.map { it.height }
        if (MeasureSpec.getMode(widthMeasureSpec) != MeasureSpec.UNSPECIFIED && params.isNotEmpty()) {
            val margins = params.maxOf { it.leftMargin + it.rightMargin }
            val width = context.actionGroupWidth(MeasureSpec.getSize(widthMeasureSpec) -
                paddingLeft - paddingRight - margins)
            params.forEach {
                it.width = width
                it.gravity = android.view.Gravity.CENTER_HORIZONTAL
            }
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        if (buttons.size > 1) {
            val tallest = buttons.maxOf { it.measuredHeight }
            if (buttons.any { it.measuredHeight != tallest }) {
                params.forEach { it.height = tallest }
                super.onMeasure(widthMeasureSpec, heightMeasureSpec)
            }
        }
        params.forEachIndexed { index, param ->
            param.width = LayoutParams.MATCH_PARENT
            param.height = originalHeights[index]
        }
    }
}

internal fun TextView.approvedIcon(id: Int) {
    if (id == 0) return
    setCompoundDrawablesRelativeWithIntrinsicBounds(id, 0, 0, 0)
    compoundDrawableTintList = textColors
    compoundDrawablePadding = context.dp(6)
}

internal fun Context.actionButton(value: String, primary: Boolean = false,
                                  role: GlassRole = if (primary) GlassRole.ACCENT else GlassRole.NEUTRAL,
                                  action: () -> Unit) =
    Button(this).apply {
        text = value
        isAllCaps = false
        textSize = if (tabletLayout) 22f else 18f
        glassLettering()
        minHeight = dp(if (tabletLayout) 64 else 54)
        raised(primary, role)
        setSingleLine(false)
        setPadding(dp(12), dp(8), dp(12), dp(15))
        setOnClickListener { action() }
    }

internal fun Context.compactAction(
    icon: Int, label: String, role: GlassRole = GlassRole.NEUTRAL, action: () -> Unit
) = actionButton("", role = role, action = action).apply {
    require(label.isNotBlank())
    raised(primary = false, role = role, compact = true)
    contentDescription = label
    minWidth = dp(48)
    minHeight = dp(48)
    setPadding(0, 0, 0, 0)
    foregroundGravity = Gravity.CENTER
    foreground = getDrawable(icon)?.mutate()?.apply { setTintList(textColors) }
}

internal fun Context.stepButton(delta: Int, label: String, action: () -> Unit) =
    compactAction(
        if (delta < 0) R.drawable.ic_glass_minus else R.drawable.ic_glass_plus,
        label, if (delta < 0) GlassRole.NEUTRAL else GlassRole.FORWARD, action
    )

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

/** Flat controls for study and settings; the glass assets remain on the timer surfaces. */
internal fun Context.flatControlSurface(filled: Boolean = false, outlined: Boolean = true,
                                        radius: Int = 10): android.graphics.drawable.Drawable {
    val hairline = (muted and 0x00FFFFFF) or 0x78000000
    return android.graphics.drawable.StateListDrawable().apply {
        addState(intArrayOf(-android.R.attr.state_enabled),
            aeroFlatFace(surface, if (outlined) hairline else null, radius, plain = true))
        addState(intArrayOf(android.R.attr.state_focused),
            aeroFlatFace(if (filled) accent else tint, if (filled) onAccent else accent, radius, filled))
        addState(intArrayOf(android.R.attr.state_pressed),
            aeroFlatFace(if (filled) accent else tint, if (filled) onAccent else accent, radius, filled, pressed = true))
        addState(intArrayOf(android.R.attr.state_selected), aeroFlatFace(tint, accent, radius))
        val idle = if (filled) accent else if (outlined) cardSurface else Color.TRANSPARENT
        addState(intArrayOf(),
            aeroFlatFace(idle, if (outlined && !filled) hairline else null, radius, filled, plain = !filled && !outlined))
    }
}

internal fun Context.flatAction(value: String, primary: Boolean = false, outlined: Boolean = true,
                                action: () -> Unit) = Button(this).apply {
    text = value
    isAllCaps = false
    typeface = Typeface.create(Typeface.DEFAULT, 700, false)
    textSize = contentSp(16f)
    minWidth = 0
    minHeight = dp(48)
    setSingleLine(false)
    gravity = Gravity.CENTER
    stateListAnimator = null
    elevation = 0f
    backgroundTintList = null
    background = flatControlSurface(primary, outlined)
    setTextColor(android.content.res.ColorStateList(
        arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf()),
        intArrayOf(muted, if (primary) onAccent else if (outlined) ink else aeroLinkInk())
    ))
    setPaddingRelative(dp(12), dp(8), dp(12), dp(8))
    setOnClickListener { action() }
}

internal fun Context.flatIcon(icon: Int, label: String, action: () -> Unit) =
    flatAction("", outlined = false, action = action).apply {
        contentDescription = label
        minWidth = dp(48)
        setPadding(0, 0, 0, 0)
        foregroundGravity = Gravity.CENTER
        foreground = getDrawable(icon)?.mutate()?.apply { setTint(ink) }
    }

internal const val DEFAULT_GRANT_MINUTES = 30

/** Keep IME Done and the physical Enter keys on the same validated submit path. */
internal enum class EnterHandling { IGNORE, CONSUME, CONFIRM }

internal fun enterHandling(imeAction: Int, keyCode: Int?, keyAction: Int?, canceled: Boolean): EnterHandling {
    if (keyCode == null) {
        return if (imeAction == EditorInfo.IME_ACTION_DONE) EnterHandling.CONFIRM else EnterHandling.IGNORE
    }
    if (keyCode != KeyEvent.KEYCODE_ENTER && keyCode != KeyEvent.KEYCODE_NUMPAD_ENTER) return EnterHandling.IGNORE
    return if (keyAction == KeyEvent.ACTION_UP && !canceled) EnterHandling.CONFIRM else EnterHandling.CONSUME
}

internal fun EditText.confirmOnEnter(confirm: () -> Unit) {
    imeOptions = EditorInfo.IME_ACTION_DONE
    fun handle(action: Int, event: KeyEvent?): Boolean {
        val result = enterHandling(action, event?.keyCode, event?.action, event?.isCanceled == true)
        if (result == EnterHandling.CONFIRM && isEnabled) confirm()
        return result != EnterHandling.IGNORE
    }
    // Dispatch hardware on key-up only. A consumed key is not passed to the editor.
    setOnKeyListener { _, _, event -> handle(EditorInfo.IME_NULL, event) }
    setOnEditorActionListener { _, action, event -> handle(action, event) }
}

internal fun Context.studyAnswerRow(label: String, action: () -> Unit): View =
    studyButton(label, action = action).apply {
        gravity = Gravity.START or Gravity.CENTER_VERTICAL
        textSize = if (tabletLayout) 19f else 17f
    }

/** A/B/C stay centered and equal; only a very narrow measured row reduces their width. */
private class StudyLetterRow(context: Context) : LinearLayout(context) {
    private val edge = context.dp(56)

    init { gravity = Gravity.CENTER }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        if (MeasureSpec.getMode(widthSpec) != MeasureSpec.UNSPECIFIED) {
            val size = studyLetterRowSize(
                MeasureSpec.getSize(widthSpec) - paddingLeft - paddingRight,
                edge, context.dp(48), context.dp(12)
            )
            orientation = if (size.stacked) VERTICAL else HORIZONTAL
            repeat(childCount) { index ->
                val params = getChildAt(index).layoutParams as LayoutParams
                params.width = size.target
                params.marginStart = if (index == 0 || size.stacked) 0 else size.gap
                params.topMargin = if (index > 0 && size.stacked) size.gap else 0
            }
        }
        super.onMeasure(widthSpec, heightSpec)
    }
}

/** Descriptions take their natural height; the three letter targets are separate and equal. */
internal fun Context.studyMeaningChoices(labels: List<String>, choose: (Int) -> Unit): View {
    require(labels.size == 3)
    return LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        val panel = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(tint, 12)
            setPaddingRelative(dp(12), dp(9), dp(12), dp(9))
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        }
        labels.forEachIndexed { index, meaning ->
            val marker = 'A' + index
            val option = android.text.SpannableString("$marker. $meaning").apply {
                setSpan(android.text.style.StyleSpan(Typeface.BOLD), 0, 2, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                setSpan(android.text.style.LeadingMarginSpan.Standard(0, dp(22)), 0, length,
                    android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            panel.addView(textLabel("", if (tabletLayout) 18f else 17f).apply {
                text = option
                gravity = Gravity.START
                setPaddingRelative(0, dp(5), 0, dp(5))
                setLineSpacing(dp(2).toFloat(), 1f)
            }, LinearLayout.LayoutParams(-1, -2))
        }
        addView(panel, LinearLayout.LayoutParams(-1, -2))
        val buttons = StudyLetterRow(context)
        labels.forEachIndexed { index, meaning ->
            val marker = ('A' + index).toString()
            buttons.addView(flatAction(marker) { choose(index) }.apply {
                textSize = if (tabletLayout) 20f else 17f
                setPadding(0, 0, 0, 0)
                contentDescription = "$marker. $meaning"
                setAutoSizeTextTypeUniformWithConfiguration(12, 20, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
            }, LinearLayout.LayoutParams(dp(56), dp(56)).apply { if (index > 0) marginStart = dp(12) })
        }
        addView(buttons, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
    }
}

internal fun Context.studyPronunciations(): Map<String, String> =
    resources.openRawResource(R.raw.study_pronunciation).bufferedReader(Charsets.UTF_8).useLines { lines ->
        lines.filter { '\t' in it }.associate { it.substringBefore('\t') to it.substringAfter('\t') }
    }

internal const val STUDY_SKIP = "Bỏ qua"

internal enum class StudyMark(val symbol: String, val label: String) {
    CORRECT("✓", "Đúng"), INCORRECT("×", "Sai"), SKIPPED("↷", STUDY_SKIP);

    fun color() = when (this) {
        CORRECT -> successInk
        INCORRECT -> errorInk
        SKIPPED -> muted
    }
}

internal fun Context.studyMarkCounts(correct: Int, incorrect: Int, skipped: Int) =
    LinearLayout(this).apply {
        for ((mark, count) in StudyMark.values().zip(listOf(correct, incorrect, skipped))) {
            addView(textLabel("${mark.symbol} $count", 20f, true).apply {
                gravity = Gravity.CENTER
                setTextColor(mark.color())
                setPadding(0, dp(8), 0, dp(8))
                contentDescription = "${mark.label}: $count"
                tooltipText = mark.label
            }, LinearLayout.LayoutParams(0, -2, 1f))
        }
    }

internal fun Context.studyReviewRow(index: Int, word: String, ipa: String?, meaning: String,
                                    correct: Boolean?, unknown: Boolean, audio: View) =
    LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        val details = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPaddingRelative(0, dp(8), dp(6), dp(8))
            addView(textLabel("$index. $word", 16f, true))
            ipa?.takeIf { it.isNotBlank() }?.let { addView(textLabel(it, 15f).apply { setTextColor(muted) }) }
            if (meaning.isNotBlank()) addView(textLabel(meaning, 14f).apply { setTextColor(muted) })
        }
        addView(details, LinearLayout.LayoutParams(0, -2, 1f))
        if (correct != null) {
            val mark = if (unknown) StudyMark.SKIPPED else if (correct) StudyMark.CORRECT else StudyMark.INCORRECT
            addView(textLabel(mark.symbol, 20f, true).apply {
                gravity = Gravity.CENTER
                contentDescription = mark.label
                tooltipText = mark.label
                setTextColor(mark.color())
            }, LinearLayout.LayoutParams(dp(28), -2))
        }
        addView(audio, LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginStart = dp(4) })
    }

/** Reserve the same line height before, during, and after a transient status. */
internal fun Context.fixedStatusLabel(lines: Int = 2, size: Float = 14f) =
    textLabel("", size).apply {
        setLines(lines)
        gravity = Gravity.TOP or Gravity.START
        ellipsize = android.text.TextUtils.TruncateAt.END
        setTextColor(muted)
        accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
    }

internal fun Context.lockHeader(openSettings: () -> Unit) = LinearLayout(this).apply {
    gravity = Gravity.CENTER_VERTICAL
    addView(appLogoView(36).apply { importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO },
        LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(8) })
    addView(textLabel("Remote Timer Lock", 17f, true).apply {
        maxLines = 2
        ellipsize = android.text.TextUtils.TruncateAt.END
    }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(8) })
    addView(compactAction(R.drawable.ic_glass_gear, "Cài đặt", action = openSettings), dp(48), dp(48))
}

internal fun Context.readyDurationLabel(minutes: Int) =
    textLabel(String.format(java.util.Locale.ROOT, "%02d:00", minutes), if (tabletLayout) 46f else 38f, true).apply {
        gravity = Gravity.CENTER
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        contentDescription = "Thời lượng: $minutes phút"
    }

internal fun Context.rewardStepper(host: android.widget.LinearLayout, maximum: Int,
                                   matchHostWidth: Boolean = false, flat: Boolean = false, start: (Int) -> Unit) {
    var minutes = maximum
    val row = android.widget.LinearLayout(this).apply { gravity = android.view.Gravity.CENTER }
    host.addView(row, android.widget.LinearLayout.LayoutParams(-1, -2))
    val amount = textLabel("$minutes phút", 20f, true).apply { gravity = android.view.Gravity.CENTER }
    fun step(delta: Int): Button {
        val label = if (delta < 0) "−5 phút" else "+5 phút"
        val update = { minutes = (minutes + delta).coerceIn(5, maximum); amount.text = "$minutes phút" }
        return if (flat) flatIcon(if (delta < 0) R.drawable.ic_glass_minus else R.drawable.ic_glass_plus, label, update)
        else stepButton(delta, label, update)
    }
    row.addView(step(-5), dp(60), dp(54))
    row.addView(amount, android.widget.LinearLayout.LayoutParams(0, -2, 1f))
    row.addView(step(5), dp(60), dp(54))
    val startButton = if (flat) flatAction("Bắt đầu", true) { start(minutes) }
    else actionButton("Bắt đầu", true, GlassRole.START) { start(minutes) }
    if (matchHostWidth) {
        host.addView(startButton, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
    } else {
        val actions = ActionColumn(this)
        actions.addView(startButton)
        host.addView(actions, LinearLayout.LayoutParams(-1, -2))
    }
}

// Measure against the actual parent width, including split screen and window insets.
internal class StudyGrid(
    context: Context,
    private val tiles: Boolean = false,
    gap: Int = if (tiles) 6 else 12,
    private val minimum: Int = 48,
    private val fixedColumns: Int = 2,
    private val widthAlreadyLimited: Boolean = false,
    private val adaptivePictureColumns: Boolean = false
) : android.view.ViewGroup(context) {
    private var columns = 2
    private var cellWidth = 0
    private var cellHeight = 0
    private val spacing = context.dp(gap)
    private val tablet = context.tabletLayout

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val tile = minOf(width, context.dp(if (tablet) 60 else 48))
        val contentWidth = if (widthAlreadyLimited) width else context.actionGroupWidth(width)
        columns = when {
            tiles -> ((width + spacing) / (tile + spacing)).coerceAtLeast(1)
            adaptivePictureColumns -> studyPictureColumns(contentWidth, spacing, context.dp(96))
            else -> fixedColumns
        }
        cellWidth = if (tiles) tile else ((contentWidth - (columns - 1) * spacing) / columns).coerceAtLeast(0)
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

internal fun Context.studyButton(value: String, primary: Boolean = false, tile: Boolean = false,
                                 role: GlassRole = if (primary) GlassRole.ACCENT else GlassRole.NEUTRAL,
                                 action: () -> Unit) =
    flatAction(value, primary || role == GlassRole.FORWARD || role == GlassRole.START || role == GlassRole.LEARN,
        outlined = value !in setOf(STUDY_SKIP, "Quay lại", "Đóng"), action = action).apply {
        val maxTileSp = if (tabletLayout) 24 else 20
        textSize = if (tile) maxTileSp.toFloat() else if (tabletLayout) 19f else 17f
        if (tile) {
            setPadding(0, 0, 0, 0)
            setAutoSizeTextTypeUniformWithConfiguration(12, maxTileSp, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
        }
    }
