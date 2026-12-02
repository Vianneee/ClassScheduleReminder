package com.example.classschedulereminder.ui

private val smallWords = setOf("and", "of", "to", "in", "for", "the", "with", "on", "a", "an", "or", "at", "by")
private val spaces = Regex("""\s+""")

/**
 * Fixes OCR slips in subject names when they are shown:
 *   "|T Service Management"             -> "IT Service Management"
 *   "Mobile Appl ication Deve lopment"  -> "Mobile Application Development"
 */
fun cleanSubjectName(raw: String): String {
    val toks = raw.replace('|', 'I').split(spaces).filter { it.isNotEmpty() }
    val out = mutableListOf<String>()
    for (t in toks) {
        val prev = out.lastOrNull()
        if (prev != null && prev.last().isLetter() &&
            t[0].isLowerCase() && t.lowercase() !in smallWords
        ) {
            out[out.size - 1] = prev + t
        } else {
            out.add(t)
        }
    }
    return out.joinToString(" ")
}