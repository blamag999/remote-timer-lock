package io.github.blamag999.remotetimerlock

// RC3 grades one hidden letter. A mismatch elsewhere must never earn credit.
internal fun spellingAnswer(pattern: String, input: String): String? {
    val word = input.trim()
    val gap = pattern.indexOf('_')
    if (gap < 0 || word.length != pattern.length || word.any { it.isWhitespace() }) return null
    if (pattern.indices.any { it != gap && !pattern[it].equals(word[it], ignoreCase = true) }) return word
    return word[gap].toString()
}

// Keep the same clues on resume. Only mask extra letters in the displayed hint.
internal fun spellingHint(pattern: String, seed: Int): String {
    val positions = pattern.indices.filter { pattern[it].isLetter() }
    val missing = pattern.count { it == '_' }
    val total = positions.size + missing
    val extra = ((total + 1) / 2 - missing).coerceIn(0, (positions.size - 1).coerceAtLeast(0))
    val hint = pattern.toCharArray()
    for (index in positions.shuffled(kotlin.random.Random(seed)).take(extra)) hint[index] = '_'
    return String(hint)
}

internal fun feedbackDurationMs(correct: Boolean, unknown: Boolean): Long = when {
    unknown -> 2000L
    correct -> 500L
    else -> 1500L
}
