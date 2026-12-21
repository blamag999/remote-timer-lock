package io.github.blamag999.remotetimerlock

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout

/** Used as the only child of a fillViewport ScrollView. Taller questions are
 * measured at their natural height; shorter ones sit in the middle. */
internal class StudyQuestionViewport(context: Context, private val tablet: Boolean) : FrameLayout(context) {
    init {
        val side = context.dp(if (tablet) 24 else 16)
        setPadding(side, context.dp(16), side, context.dp(16))
    }

    fun show(question: View) {
        addView(question, LayoutParams(-1, -2, Gravity.CENTER))
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val width = MeasureSpec.getSize(widthSpec) - paddingLeft - paddingRight
        getChildAt(0).layoutParams.width = width.coerceIn(1, context.dp(if (tablet) 520 else 440))
        super.onMeasure(widthSpec, heightSpec)
    }
}

/** Work from the actual parent (including grid cell), not the display width.
 * The placeholder and bitmap share the slot. Let a full fallback label wrap. */
internal class StudyMediaFrame(context: Context, private val role: StudyImageRole) : FrameLayout(context) {
    var fallback: View? = null

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val width = MeasureSpec.getSize(widthSpec)
        val widthDp = (width / resources.displayMetrics.density).toInt()
        val target = context.dp(studyImageHeightDp(widthDp, context.tabletLayout, role))
        val fallbackHeight = fallback?.let {
            it.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
            it.measuredHeight
        } ?: 0
        val height = resolveSize(maxOf(target, fallbackHeight), heightSpec)
        super.onMeasure(widthSpec, MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY))
    }
}
