package io.github.blamag999.remotetimerlock

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.widget.Button
import android.widget.TextView

internal val ink = Color.rgb(20, 45, 36)
internal val muted = Color.rgb(80, 101, 89)
internal val surface = Color.rgb(250, 252, 251)
internal val tint = Color.rgb(230, 243, 235)
internal val accent = Color.rgb(25, 89, 62)

internal fun Context.dp(value: Int): Int = (value * resources.displayMetrics.density + 0.5f).toInt()

internal fun Context.rounded(color: Int, radius: Int = 12) = GradientDrawable().apply {
    setColor(color)
    cornerRadius = dp(radius).toFloat()
}

internal fun Context.textLabel(value: String, size: Float = 16f, bold: Boolean = false) =
    TextView(this).apply {
        text = value
        textSize = size
        setTextColor(ink)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

internal fun Context.actionButton(value: String, primary: Boolean = false, action: () -> Unit) =
    Button(this).apply {
        text = value
        isAllCaps = false
        minHeight = dp(48)
        backgroundTintList = ColorStateList.valueOf(if (primary) accent else tint)
        setTextColor(if (primary) Color.WHITE else ink)
        setOnClickListener { action() }
    }
