package io.github.blamag999.remotetimerlock

import android.content.Context
import android.graphics.Canvas
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Color
import android.graphics.LightingColorFilter
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.drawable.Drawable
import android.graphics.drawable.DrawableWrapper
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable
import android.view.Gravity

/** Reference-derived button glass; chrome and type remain independent native layers. */
internal fun Context.referenceButtonGlass(
    role: GlassRole, compact: Boolean, emphasized: Boolean
): StateListDrawable {
    val start = role == GlassRole.START && !compact
    val asset = when (role) {
        GlassRole.START -> if (compact) R.drawable.rtl_glass_start_compact else R.drawable.rtl_ready_start
        GlassRole.LEARN -> if (compact) R.drawable.rtl_glass_learn_compact else R.drawable.rtl_glass_learn
        GlassRole.FORWARD -> if (compact) R.drawable.rtl_glass_forward_compact else R.drawable.rtl_glass_forward
        GlassRole.ACCENT -> if (!emphasized) {
            if (compact) R.drawable.rtl_glass_neutral_compact else R.drawable.rtl_glass_neutral
        } else if (compact) R.drawable.rtl_glass_forward_compact else R.drawable.rtl_glass_forward
        GlassRole.NEUTRAL -> if (compact) R.drawable.rtl_glass_neutral_compact else R.drawable.rtl_glass_neutral
    }
    val dark = Color.luminance(surface) < .35f
    val adaptiveHeight = !compact && resources.configuration.fontScale > 1.2f
    val glassHeight = dp(48)
    val chromeGravity = Gravity.FILL_HORIZONTAL or
        (if (adaptiveHeight) Gravity.FILL_VERTICAL else Gravity.CENTER_VERTICAL)
    fun face(pressed: Boolean = false, indicator: Int? = null, enabled: Boolean = true): Drawable {
        val skin = requireNotNull(getDrawable(asset)).mutate()
        if (dark) {
            val level = if (pressed) 0x686868 else 0x838383
            skin.colorFilter = LightingColorFilter(0xFF000000.toInt() or level, 0)
        } else if (pressed) {
            val shade = if (start) 0x1E003C17 else 0x1C1C2845
            skin.colorFilter = PorterDuffColorFilter(shade, PorterDuff.Mode.SRC_ATOP)
        }
        if (!enabled) skin.alpha = 110
        val material: Drawable = if (dark) object : DrawableWrapper(skin) {
            private val shape = Path()
            override fun onBoundsChange(box: Rect) {
                super.onBoundsChange(box)
                val left = box.left + dp(if (compact) 4 else 5)
                val right = box.right - dp(if (compact) 4 else 5)
                val top = box.top + dp(1)
                val bottom = box.bottom - dp(7)
                val radius = dp(if (compact) 14 else 18).toFloat()
                shape.reset()
                if (left < right && top < bottom) {
                    shape.addRoundRect(RectF(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat()),
                        radius, radius, Path.Direction.CW)
                }
            }
            override fun draw(canvas: Canvas) {
                val saved = canvas.save()
                // Keep the rim, but clip the pale paper matte off its shadow in the dark theme.
                canvas.clipPath(shape)
                super.draw(canvas)
                canvas.restoreToCount(saved)
            }
        } else skin
        val ring = indicator?.let { color ->
            GradientDrawable().apply {
                setColor(Color.TRANSPARENT)
                setStroke(dp(2), color)
                cornerRadius = dp(if (compact) 15 else 20).toFloat()
            }
        }
        return LayerDrawable(if (ring == null) arrayOf(material) else arrayOf(material, ring)).apply {
            paddingMode = LayerDrawable.PADDING_MODE_STACK
            setLayerHeight(0, if (adaptiveHeight) -1 else glassHeight - if (pressed) dp(2) else 0)
            setLayerGravity(0, chromeGravity)
            if (pressed) setLayerInsetTop(0, dp(2))
            if (ring != null) {
                setLayerHeight(1, if (adaptiveHeight) -1 else glassHeight)
                setLayerGravity(1, chromeGravity)
            }
        }
    }
    val focus = if (dark) 0xFFB5DDFF.toInt() else 0xFF1463BD.toInt()
    val selection = if (dark) 0xFF94B6DB.toInt() else 0xFF466CA2.toInt()
    return object : StateListDrawable() {
        // A wide source PNG must not force a wide touch target or a reflow.
        override fun getMinimumWidth() = 0
        override fun getMinimumHeight() = 0
    }.apply {
        addState(intArrayOf(-android.R.attr.state_enabled), face(enabled = false))
        addState(intArrayOf(android.R.attr.state_pressed, android.R.attr.state_focused),
            face(pressed = true, indicator = focus))
        addState(intArrayOf(android.R.attr.state_pressed, android.R.attr.state_selected),
            face(pressed = true, indicator = selection))
        addState(intArrayOf(android.R.attr.state_pressed), face(pressed = true))
        addState(intArrayOf(android.R.attr.state_focused), face(indicator = focus))
        addState(intArrayOf(android.R.attr.state_selected), face(indicator = selection))
        addState(intArrayOf(), face())
    }
}
