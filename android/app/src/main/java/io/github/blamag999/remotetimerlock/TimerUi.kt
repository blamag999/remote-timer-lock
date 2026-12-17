package io.github.blamag999.remotetimerlock

import android.animation.ValueAnimator
import android.content.Context
import android.content.res.ColorStateList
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

internal val ink = Color.parseColor("#f4f8ff")
internal val muted = Color.parseColor("#aabfd1")
internal val surface = Color.parseColor("#0c1825")
internal val tint = Color.parseColor("#203649")
internal val accent = Color.parseColor("#71e3c4")
internal val errorInk = Color.parseColor("#ff9090")

internal const val ANIM_DURATION_MS = 200L

internal fun Context.dp(value: Int): Int = (value * resources.displayMetrics.density + 0.5f).toInt()

internal fun Context.rounded(color: Int, radius: Int = 12) = GradientDrawable().apply {
    setColor(color)
    cornerRadius = dp(radius).toFloat()
}

internal fun Context.uiScale(): Float =
    (0.875f + (resources.configuration.screenWidthDp - 320) / 1600f).coerceIn(0.875f, 1.18f)

internal fun Context.textLabel(value: String, size: Float = 16f, bold: Boolean = false) =
    TextView(this).apply {
        text = value
        textSize = size * uiScale()
        setTextColor(ink)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

internal fun Context.actionButton(value: String, primary: Boolean = false, action: () -> Unit) =
    Button(this).apply {
        text = value
        isAllCaps = false
        textSize = 16f * uiScale()
        minHeight = dp((54 * uiScale()).toInt().coerceAtLeast(48))
        backgroundTintList = ColorStateList.valueOf(if (primary) accent else tint)
        setTextColor(if (primary) surface else ink)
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
