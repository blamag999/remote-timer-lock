package io.github.blamag999.remotetimerlock

fun main() {
    fun prompt(width: Int, tablet: Boolean = false) = studyImageHeightDp(width, tablet, StudyImageRole.PROMPT)
    fun option(width: Int, tablet: Boolean = false) = studyImageHeightDp(width, tablet, StudyImageRole.OPTION)

    // Media sees the body width after margins and card padding, not the display width.
    check(prompt(264) == 184)  // 320 dp phone
    check(prompt(334) == 200)  // 390 dp phone
    check(prompt(496, tablet = true) == 260)
    check(prompt(290, tablet = true) == 220)
    check(prompt(140) == 140)
    check(prompt(140, tablet = true) == 140)
    check(option(128) == 116)
    check(option(163) == 150)
    check(option(244, tablet = true) == 182)
    check(option(44) == 44)

    check(studyPictureColumns(199, 8, 96) == 1)
    check(studyPictureColumns(200, 8, 96) == 2)
    check(studyPictureColumns(264, 8, 96) == 2)
    check(studyPictureColumns(496, 8, 96) == 2)
    check(studyLetterRowSize(264, 56, 48, 12) == StudyLetterRowSize(56, 12))
    check(studyLetterRowSize(192, 56, 48, 12) == StudyLetterRowSize(56, 12))
    check(studyLetterRowSize(181, 56, 48, 12) == StudyLetterRowSize(52, 12))
    check(studyLetterRowSize(150, 56, 48, 12) == StudyLetterRowSize(48, 3))
    check(studyLetterRowSize(144, 56, 48, 12) == StudyLetterRowSize(48, 0))
    check(studyLetterRowSize(130, 56, 48, 12) == StudyLetterRowSize(56, 12, stacked = true))
    println("20 Study question sizing, column and answer-target checks passed.")
}
