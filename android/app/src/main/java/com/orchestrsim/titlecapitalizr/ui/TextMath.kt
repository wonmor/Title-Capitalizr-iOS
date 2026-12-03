package com.orchestrsim.titlecapitalizr.ui

import com.orchestrsim.titlecase.CaseResult

// Pure helpers for the result views (unit-tested without Android).

/** Character ranges of each word decision inside the result text (the words appear in order). */
fun wordRanges(r: CaseResult): List<IntRange> {
    val out = ArrayList<IntRange>()
    var from = 0
    for (w in r.words) {
        val i = if (w.output.isEmpty()) -1 else r.text.indexOf(w.output, from)
        if (i < 0) { out += IntRange(from, from - 1); continue }
        out += i until i + w.output.length
        from = i + w.output.length
    }
    return out
}

/**
 * For each guide, which word positions differ from the most common form across the compared guides. When forms tie
 * (two guides, two spellings) every guide whose word is not shared by all is marked.
 */
fun differences(results: List<CaseResult>): List<Set<Int>> {
    val n = results.maxOfOrNull { it.words.size } ?: 0
    val modes: List<String?> = (0 until n).map { i ->
        val counts = results.mapNotNull { it.words.getOrNull(i)?.output }.groupingBy { it }.eachCount()
        val top = counts.maxOfOrNull { it.value } ?: 0
        val leaders = counts.filter { it.value == top }.keys
        if (leaders.size == 1) leaders.first() else null
    }
    return results.map { r -> r.words.indices.filter { i -> modes[i] == null || r.words[i].output != modes[i] }
        .filter { i -> results.any { o -> o.words.getOrNull(i)?.output != r.words[i].output } }.toSet() }
}
