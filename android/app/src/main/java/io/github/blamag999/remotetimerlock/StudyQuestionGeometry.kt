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

internal data class StudyLetterRowSize(val target: Int, val gap: Int, val stacked: Boolean = false)

/** Three targets share their measured width. Reduce gutters before the 48dp target floor. */
internal fun studyLetterRowSize(available: Int, preferred: Int, minimum: Int, maxGap: Int): StudyLetterRowSize {
    val width = available.coerceAtLeast(0)
    if (width < 3 * minimum) return StudyLetterRowSize(width.coerceAtMost(preferred), maxGap, stacked = true)
    val gap = ((width - 3 * minimum) / 2).coerceIn(0, maxGap)
    val target = ((width - 2 * gap) / 3).coerceIn(0, preferred)
    return StudyLetterRowSize(target, gap)
}
