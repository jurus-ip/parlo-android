package com.parlo.core

import java.text.Normalizer
import java.util.Locale

/** Accent-sensitive comparison for a constrained translation exercise, not free-text grading. */
fun normalizeWritten(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFC)
    .lowercase(Locale.ROOT).replace('’', '\'').replace('‘', '\'')
    .trim().replace(Regex("[.!?]+$"), "").trim()
    .replace(Regex("\\s+"), " ").replace(Regex("\\s*'\\s*"), "'")

data class WritingExercise(val prompt: String, val accepted: List<String>, val explanation: String) {
    init { require(prompt.isNotBlank() && accepted.isNotEmpty() && accepted.all { normalizeWritten(it).isNotBlank() }) }
    fun check(answer: String): Boolean = normalizeWritten(answer).let { candidate -> accepted.any { normalizeWritten(it) == candidate } }
}
