package io.github.blamag999.remotetimerlock

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import kotlin.math.min
import kotlin.math.roundToInt

private fun Int.withAlpha(alpha: Int) = (this and 0x00FFFFFF) or (alpha shl 24)

private fun mix(first: Int, second: Int, amount: Float): Int {
    fun channel(before: Int, after: Int) = (before + (after - before) * amount).roundToInt()
    return Color.rgb(
        channel(Color.red(first), Color.red(second)),
        channel(Color.green(first), Color.green(second)),
        channel(Color.blue(first), Color.blue(second))
    )
}

/** Blue Aero ribbons, drawn from cached geometry. No blur, wallpaper capture or animation. */
internal fun glassBackdrop(): Drawable = AeroBlueBackdrop(surface)

private class AeroBlueBackdrop(private val baseColor: Int) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val upperRibbon = Path()
    private val lowerRibbon = Path()
    private var baseTint: Shader? = null
    private var upperTint: Shader? = null
    private var lowerTint: Shader? = null

    override fun onBoundsChange(bounds: Rect) {
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        if (w <= 0f || h <= 0f) return
        val left = bounds.left.toFloat()
        val top = bounds.top.toFloat()
        fun x(part: Float) = left + w * part
        fun y(part: Float) = top + h * part
        val light = Color.luminance(baseColor) >= .35f
        val blue = if (light) 0xFF4E92D8.toInt() else 0xFF487EB7.toInt()
        baseTint = LinearGradient(x(0f), y(0f), x(1f), y(1f),
            intArrayOf(mix(baseColor, blue, if (light) .27f else .28f),
                mix(baseColor, Color.WHITE, if (light) .56f else .045f),
                mix(baseColor, blue, if (light) .22f else .19f)),
            floatArrayOf(0f, .53f, 1f), Shader.TileMode.CLAMP)
        upperRibbon.rewind()
        upperRibbon.moveTo(x(0f), y(.51f))
        upperRibbon.cubicTo(x(.35f), y(.12f), x(.71f), y(.44f), x(1f), y(.15f))
        upperRibbon.lineTo(x(1f), y(.29f))
        upperRibbon.cubicTo(x(.73f), y(.50f), x(.39f), y(.26f), x(0f), y(.63f))
        upperRibbon.close()
        upperTint = LinearGradient(x(0f), y(.43f), x(1f), y(.30f),
            intArrayOf(Color.WHITE.withAlpha(if (light) 62 else 12),
                blue.withAlpha(if (light) 11 else 14), Color.WHITE.withAlpha(if (light) 57 else 15)),
            null, Shader.TileMode.CLAMP)
        lowerRibbon.rewind()
        lowerRibbon.moveTo(x(0f), y(.89f))
        lowerRibbon.cubicTo(x(.26f), y(.65f), x(.68f), y(.99f), x(1f), y(.62f))
        lowerRibbon.lineTo(x(1f), y(.76f))
        lowerRibbon.cubicTo(x(.70f), y(1.04f), x(.34f), y(.77f), x(0f), y(.99f))
        lowerRibbon.close()
        lowerTint = LinearGradient(x(0f), y(.87f), x(1f), y(.69f),
            intArrayOf(blue.withAlpha(if (light) 29 else 24),
                Color.WHITE.withAlpha(if (light) 53 else 14), blue.withAlpha(if (light) 18 else 22)),
            null, Shader.TileMode.CLAMP)
    }

    override fun draw(canvas: Canvas) {
        if (bounds.isEmpty || baseTint == null) return
        paint.shader = baseTint
        canvas.drawRect(bounds, paint)
        paint.shader = upperTint
        canvas.drawPath(upperRibbon, paint)
        paint.shader = lowerTint
        canvas.drawPath(lowerRibbon, paint)
    }

    override fun setAlpha(alpha: Int) { paint.alpha = alpha; invalidateSelf() }
    override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter; invalidateSelf() }
    @Deprecated("Required by Drawable")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

internal fun Context.glassPanel(radius: Int = 20): GradientDrawable {
    val light = Color.luminance(surface) >= .35f
    return GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM,
        intArrayOf(
            mix(cardSurface, Color.WHITE, if (light) .65f else .095f),
            mix(cardSurface, tint, .10f),
            cardSurface,
            mix(cardSurface, tint, if (light) .56f else .38f)
        )
    ).apply {
        cornerRadius = dp(radius).toFloat()
        setStroke(dp(1), mix(cardSurface, accent, if (light) .42f else .56f))
    }
}

internal fun aeroLinkInk() = mix(accent, ink, .18f)

/** A planar Aero face, separate from the approved 3D button's 9-patches and lettering. */
internal fun Context.aeroFlatFace(fill: Int, border: Int?, radius: Int, filled: Boolean = false,
                                  pressed: Boolean = false, plain: Boolean = false): GradientDrawable {
    val light = Color.luminance(surface) >= .35f
    val top = when {
        plain -> fill
        filled -> mix(fill, Color.WHITE, if (light) .035f else .095f)
        else -> mix(fill, Color.WHITE, if (light) .55f else .078f)
    }
    val lower = when {
        plain -> fill
        filled -> mix(fill, Color.BLACK, if (light) .085f else .035f)
        else -> mix(fill, tint, if (pressed) .75f else if (light) .45f else .32f)
    }
    return GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM,
        intArrayOf(top, top, if (pressed && !filled) lower else fill, lower)
    ).apply {
        cornerRadius = dp(radius).toFloat()
        border?.let { setStroke(dp(1), it) }
    }
}

internal fun Context.glassControl(role: GlassRole, raised: Boolean, radius: Int = 16,
                                  readyPreview: Boolean = false): StateListDrawable {
    val tone = role.color()
    val bright = Color.luminance(surface) >= .35f
    val density = resources.displayMetrics.density
    fun face(pressed: Boolean = false, focused: Boolean = false, enabled: Boolean = true) =
        MirrorGlass(tone, ink, bright, density, radius * density,
            (if (readyPreview) 7 else if (raised) 6 else 4) * density,
            pressed, focused, enabled, readyPreview)

    return StateListDrawable().apply {
        addState(intArrayOf(-android.R.attr.state_enabled), face(enabled = false))
        addState(intArrayOf(android.R.attr.state_pressed), face(pressed = true))
        addState(intArrayOf(android.R.attr.state_focused), face(focused = true))
        addState(intArrayOf(), face())
    }
}

/** A thin, tinted face over a refracting rim. Paths and shaders are rebuilt only when sized. */
private class MirrorGlass(
    private val tone: Int,
    private val focusInk: Int,
    private val bright: Boolean,
    private val density: Float,
    private val cornerPx: Float,
    private val depthPx: Float,
    private val pressed: Boolean,
    private val focused: Boolean,
    private val enabled: Boolean,
    private val readyPreview: Boolean
) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val body = RectF()
    private val face = RectF()
    private val outer = RectF()
    private val innerEdge = RectF()
    private val facePath = Path()
    private val reflection = Path()
    private val highlight = Path()
    private val lowerHighlight = Path()
    private var radius = 0f
    private var opacity = 255
    private var rimShader: Shader? = null
    private var faceShader: Shader? = null
    private var reflectedLight: Shader? = null
    private var edgeLight: Shader? = null
    private var lowerLight: Shader? = null
    private var sideLight: Shader? = null
    private var bevelLight: Shader? = null

    override fun onBoundsChange(bounds: Rect) {
        if (bounds.width() < 8 * density || bounds.height() < 8 * density) {
            body.setEmpty()
            return
        }
        val inset = density * if (focused) 3f else 1.5f
        outer.set(bounds.left + density, bounds.top + density,
            bounds.right - density, bounds.bottom - density)
        body.set(bounds.left + inset, bounds.top + inset,
            bounds.right - inset, bounds.bottom - inset - density)
        val depth = min(body.height() * .21f, depthPx)
        face.set(body.left + .9f * density, body.top + if (pressed) depth * .72f else 0f,
            body.right - .9f * density, body.bottom - if (pressed) depth * .25f else depth)
        radius = min(cornerPx, face.height() / 2)
        val w = face.width()
        val h = face.height()
        val x = face.left
        val y = face.top
        val tint = mix(tone, Color.WHITE, .35f)
        val deepTint = mix(tone, Color.BLACK, if (readyPreview) .39f else .27f)
        rimShader = LinearGradient(body.left, body.top, body.left, body.bottom, intArrayOf(
            tint.withAlpha(if (bright) 127 else 150), tone.withAlpha(94),
            tone.withAlpha(if (readyPreview) 196 else 144),
            deepTint.withAlpha(if (readyPreview) 246 else 225),
            tint.withAlpha(if (readyPreview) 212 else 178)
        ), floatArrayOf(0f, .42f, .73f, .94f, 1f), Shader.TileMode.CLAMP)
        faceShader = LinearGradient(x, y, x, face.bottom, intArrayOf(
            Color.WHITE.withAlpha(if (bright) 218 else 98),
            tint.withAlpha(if (pressed) 110 else 70),
            tone.withAlpha(if (bright) 31 else 62),
            tint.withAlpha(if (readyPreview) if (bright) 123 else 94 else if (bright) 93 else 76),
            Color.WHITE.withAlpha(if (readyPreview) if (bright) 206 else 102 else if (bright) 172 else 82)
        ), floatArrayOf(0f, .19f, .51f, .85f, 1f), Shader.TileMode.CLAMP)
        sideLight = LinearGradient(x, y, face.right, y, intArrayOf(
            tone.withAlpha(160), Color.WHITE.withAlpha(113), Color.TRANSPARENT,
            Color.TRANSPARENT, Color.WHITE.withAlpha(81), tone.withAlpha(153)
        ), floatArrayOf(0f, .04f, .14f, .81f, .96f, 1f), Shader.TileMode.CLAMP)
        reflectedLight = LinearGradient(x, y, x, y + h * .41f, intArrayOf(
            Color.WHITE.withAlpha(if (pressed) 154 else 242),
            Color.WHITE.withAlpha(if (pressed) 65 else 143), Color.TRANSPARENT
        ), floatArrayOf(0f, .36f, 1f), Shader.TileMode.CLAMP)
        edgeLight = LinearGradient(x, y, face.right, y, intArrayOf(
            Color.WHITE.withAlpha(30), Color.WHITE.withAlpha(250),
            Color.WHITE.withAlpha(180), Color.WHITE.withAlpha(22)
        ), floatArrayOf(0f, .20f, .66f, 1f), Shader.TileMode.CLAMP)
        lowerLight = LinearGradient(x, face.bottom, face.right, body.bottom, intArrayOf(
            Color.WHITE.withAlpha(15), Color.WHITE.withAlpha(220), tint.withAlpha(64),
            Color.WHITE.withAlpha(204), Color.WHITE.withAlpha(35)
        ), floatArrayOf(0f, .24f, .55f, .83f, 1f), Shader.TileMode.CLAMP)

        if (readyPreview) {
            // Trace a second, narrow, light-catching rim independently of the focus outline.
            innerEdge.set(face)
            innerEdge.inset(density * .85f, density * .85f)
            bevelLight = LinearGradient(x, y, x, face.bottom, intArrayOf(
                Color.WHITE.withAlpha(if (pressed) 146 else 226), tint.withAlpha(88),
                Color.TRANSPARENT, tone.withAlpha(160), Color.WHITE.withAlpha(if (pressed) 110 else 219)
            ), floatArrayOf(0f, .19f, .55f, .88f, 1f), Shader.TileMode.CLAMP)
        }

        facePath.rewind()
        facePath.addRoundRect(face, radius, radius, Path.Direction.CW)
        reflection.rewind()
        reflection.moveTo(x + w * .02f, y + h * .20f)
        reflection.cubicTo(x + w * .11f, y - h * .05f, x + w * .70f, y - h * .03f, x + w * .94f, y + h * .08f)
        reflection.cubicTo(x + w * .91f, y + h * .36f, x + w * .34f, y + h * .29f, x + w * .11f, y + h * .41f)
        reflection.quadTo(x + w * .025f, y + h * .44f, x + w * .02f, y + h * .20f)
        reflection.close()
        highlight.rewind()
        highlight.moveTo(x + w * .047f, y + h * .24f)
        highlight.quadTo(x + w * .07f, y + h * .052f, x + w * .19f, y + h * .052f)
        highlight.lineTo(x + w * .86f, y + h * .052f)
        highlight.quadTo(x + w * .94f, y + h * .052f, x + w * .966f, y + h * .22f)
        lowerHighlight.rewind()
        lowerHighlight.moveTo(x + w * .055f, face.bottom - h * .12f)
        lowerHighlight.quadTo(x + w * .095f, body.bottom - 1.8f * density, x + w * .20f, body.bottom - 1.7f * density)
        lowerHighlight.lineTo(x + w * .86f, body.bottom - 1.7f * density)
        lowerHighlight.quadTo(x + w * .94f, body.bottom - 1.6f * density, x + w * .967f, face.bottom - h * .10f)
    }

    override fun draw(canvas: Canvas) {
        if (body.isEmpty) return
        val alpha = if (enabled) opacity else (opacity * .44f).roundToInt()
        fun shade(shader: Shader?, width: Float = 0f) {
            paint.shader = shader
            paint.color = Color.WHITE
            paint.alpha = alpha
            paint.style = if (width > 0f) Paint.Style.STROKE else Paint.Style.FILL
            paint.strokeWidth = width
            paint.strokeCap = Paint.Cap.ROUND
        }
        shade(rimShader)
        canvas.drawRoundRect(body, radius, radius, paint)
        shade(faceShader)
        canvas.drawPath(facePath, paint)
        val clip = canvas.save()
        canvas.clipPath(facePath)
        shade(sideLight)
        canvas.drawRect(face, paint)
        shade(reflectedLight)
        canvas.drawPath(reflection, paint)
        canvas.restoreToCount(clip)

        if (readyPreview) {
            shade(bevelLight, density * .95f)
            val edgeRadius = (radius - .85f * density).coerceAtLeast(0f)
            canvas.drawRoundRect(innerEdge, edgeRadius, edgeRadius, paint)
        }
        shade(edgeLight, (if (pressed) 1.15f else if (readyPreview) 2.15f else 1.65f) * density)
        canvas.drawPath(highlight, paint)
        shade(lowerLight, (if (readyPreview && !pressed) 1.65f else 1.2f) * density)
        canvas.drawPath(lowerHighlight, paint)
        shade(null, (if (focused) 2f else 1f) * density)
        paint.color = if (focused) focusInk.withAlpha(alpha) else tone.withAlpha((alpha * .77f).roundToInt())
        canvas.drawRoundRect(if (focused) outer else body, radius + density, radius + density, paint)
    }

    override fun getOutline(outline: Outline) {
        if (!body.isEmpty) {
            outline.setRoundRect(body.left.roundToInt(), body.top.roundToInt(), body.right.roundToInt(),
                body.bottom.roundToInt(), radius)
            outline.alpha = if (enabled) .32f else .12f
        }
    }

    override fun setAlpha(alpha: Int) {
        opacity = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Required by Drawable")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
