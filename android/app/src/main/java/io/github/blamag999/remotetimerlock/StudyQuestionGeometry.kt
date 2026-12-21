package io.github.blamag999.remotetimerlock

internal enum class StudyImageRole { PROMPT, OPTION }

internal fun studyImageHeightDp(widthDp: Int, tablet: Boolean, role: StudyImageRole): Int {
    val width = widthDp.coerceAtLeast(1)
    return when (role) {
        StudyImageRole.PROMPT ->
            (width * 7 / 10).coerceIn(if (tablet) 220 else 160, if (tablet) 260 else 200).coerceAtMost(width)
        StudyImageRole.OPTION ->
            (width - 12).coerceIn(48, if (tablet) 182 else 150).coerceAtMost(width)
    }
}

internal fun studyPictureColumns(availablePx: Int, gapPx: Int, minCellPx: Int): Int =
    if (availablePx >= 2 * minCellPx + gapPx) 2 else 1
