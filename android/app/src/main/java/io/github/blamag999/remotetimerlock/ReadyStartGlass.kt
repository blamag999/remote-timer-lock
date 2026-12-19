package io.github.blamag999.remotetimerlock

import android.graphics.Color
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable
import android.content.res.ColorStateList
import android.view.Gravity
import android.widget.Button

/** Reference-derived material for the light Ready Start button only. */
internal fun Button.approvedReadyStartGlass() {
    val ctx = context
    val glassHeight = ctx.dp(48)
    fun face(pressed: Boolean = false, focused: Boolean = false, enabled: Boolean = true): Drawable {
        val skin = requireNotNull(ctx.getDrawable(R.drawable.rtl_ready_start)).mutate()
        if (pressed) skin.colorFilter = PorterDuffColorFilter(0x1E003C17, PorterDuff.Mode.SRC_ATOP)
        if (!enabled) skin.alpha = 110
        val ring = GradientDrawable().apply {
            setColor(Color.TRANSPARENT)
            setStroke(ctx.dp(2), 0xFF1463BD.toInt())
            cornerRadius = ctx.dp(20).toFloat()
        }
        return LayerDrawable(if (focused) arrayOf<Drawable>(skin, ring) else arrayOf(skin)).apply {
            paddingMode = LayerDrawable.PADDING_MODE_STACK
            setLayerHeight(0, glassHeight - if (pressed) ctx.dp(2) else 0)
            setLayerGravity(0, Gravity.FILL_HORIZONTAL or Gravity.CENTER_VERTICAL)
            if (pressed) setLayerInsetTop(0, ctx.dp(2))
            if (focused) {
                setLayerHeight(1, glassHeight)
                setLayerGravity(1, Gravity.FILL_HORIZONTAL or Gravity.CENTER_VERTICAL)
            }
        }
    }
    val originalPadding = intArrayOf(paddingStart, paddingTop, paddingEnd, paddingBottom)
    backgroundTintList = null
    background = StateListDrawable().apply {
        addState(intArrayOf(-android.R.attr.state_enabled), face(enabled = false))
        addState(intArrayOf(android.R.attr.state_pressed, android.R.attr.state_focused),
            face(pressed = true, focused = true))
        addState(intArrayOf(android.R.attr.state_pressed), face(pressed = true))
        addState(intArrayOf(android.R.attr.state_focused), face(focused = true))
        addState(intArrayOf(), face())
    }
    setPaddingRelative(originalPadding[0], originalPadding[1], originalPadding[2], originalPadding[3])
    stateListAnimator = null
    elevation = 0f // The reference already includes a shadow.
    setTextColor(ColorStateList(arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf()),
        intArrayOf(muted, 0xFF09680B.toInt())))
    compoundDrawableTintList = textColors
}
