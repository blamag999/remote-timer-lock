package io.github.blamag999.remotetimerlock

fun main() {
    check(spellingAnswer("a_ple", "a ple") == null)
    check(spellingAnswer("a_ple", "p") == null)
    check(spellingAnswer("a_ple", "applepie") == null)
    check(spellingAnswer("a_ple", " APPLE ") == "P")
    check(spellingAnswer("a_ple", "appla") == "appla")
    check(spellingAnswer("a_ple", "axple") == "x")
    check(spellingAnswer("_o", "go") == "g")
    check(spellingAnswer("elephan_", "elephant") == "t")
    check(spellingHint("_o", 42) == "_o")
    check(spellingHint("c_t", 42).count { it == '_' } == 2)
    val hints = (0 until 100).map { seed ->
        val hint = spellingHint("elephan_", seed)
        check(hint == spellingHint("elephan_", seed))
        check(hint.last() == '_' && hint.count { it == '_' } == 4)
        check(hint.indices.all { hint[it] == '_' || hint[it] == "elephant"[it] })
        hint
    }
    check(hints.distinct().size > 10)
    for (word in listOf("go", "cat", "apple", "elephant", "international")) {
        for (gap in word.indices) {
            val pattern = word.replaceRange(gap, gap + 1, "_")
            val hint = spellingHint(pattern, gap)
            check(hint.any { it.isLetter() })
            check(spellingAnswer(pattern, word) == word[gap].toString())
            for (i in word.indices) {
                val wrong = word.replaceRange(i, i + 1, "z")
                check(spellingAnswer(pattern, wrong) != word[gap].toString())
            }
        }
    }
    check(feedbackDurationMs(true, false) == 500L)
    check(feedbackDurationMs(false, false) == 1500L)
    check(feedbackDurationMs(false, true) == 2000L)
    println("Spelling and feedback checks passed")
}
