package com.orchestrsim.titlecase

import com.orchestrsim.titlecase.SwiftText.chars

enum class BatchMode(val id: String) {
    LINES("lines"), FILE_NAMES("fileNames"), CSV_COLUMN("csvColumn"), HEADINGS("headings");

    companion object {
        fun of(id: String): BatchMode? = entries.firstOrNull { it.id == id }
    }
}

data class BatchOptions(
    val mode: BatchMode = BatchMode.LINES,
    val csvColumn: Int = 0,
    val csvHasHeader: Boolean = true,
    val skipEmpty: Boolean = false,
)

/** Port of TitleCaseKit `BatchConverter`: lines, file names, one CSV column, or a document's headings. */
object BatchConverter {

    fun convert(text: String, options: BatchOptions, transform: (String) -> String): String = when (options.mode) {
        BatchMode.LINES -> mapLines(text, options.skipEmpty) { transform(it) }
        BatchMode.FILE_NAMES -> mapLines(text, options.skipEmpty) { fileName(it, transform) }
        BatchMode.CSV_COLUMN -> csv(text, options.csvColumn, options.csvHasHeader, transform)
        BatchMode.HEADINGS -> DocumentHeadings.convert(text, transform)
    }

    internal fun mapLines(text: String, skipEmpty: Boolean, f: (String) -> String): String {
        val out = ArrayList<String>()
        for (raw in text.split("\n")) {
            val cr = SwiftText.hasSuffix(raw, "\r")
            val line = if (cr) SwiftText.dropLast(raw) else raw
            if (SwiftText.trimWhitespaces(line).isEmpty()) {
                if (!skipEmpty) out += raw
                continue
            }
            val lead = chars(line).takeWhile { it == " " || it == "\t" }.joinToString("")
            out += lead + f(line) + (if (cr) "\r" else "")
        }
        return out.joinToString("\n")
    }

    /** Converts the stem of a file name and keeps its extension and its separators (_ - . space). */
    internal fun fileName(line: String, transform: (String) -> String): String {
        val name = SwiftText.trimWhitespaces(line)
        val nc = chars(name)
        var stem = name
        var ext = ""
        val dot = nc.lastIndexOf(".")
        if (dot > 0) {
            val e = nc.subList(dot + 1, nc.size)
            if (e.size in 1..5 && e.all { SwiftText.isLetter(it) || SwiftText.isNumber(it) }) {
                stem = nc.subList(0, dot).joinToString(""); ext = "." + e.joinToString("")
            }
        }
        // Words and separators.
        val words = ArrayList<String>()
        val seps = ArrayList<String>()
        var cur = StringBuilder()
        var sep = StringBuilder()
        for (c in chars(stem)) {
            if (c == "_" || c == "-" || c == " " || c == ".") {
                if (cur.isNotEmpty()) { words += cur.toString(); seps += sep.toString(); cur = StringBuilder(); sep = StringBuilder() }
                sep.append(c)
            } else cur.append(c)
        }
        if (cur.isNotEmpty()) { words += cur.toString(); seps += sep.toString(); sep = StringBuilder() }
        val trailing = sep.toString()
        if (words.isEmpty()) return name
        val converted = transform(words.joinToString(" "))
        val newWords = splitOmittingEmpty(converted, " ")
        if (newWords.size != words.size) return transform(stem) + ext
        val out = StringBuilder()
        for ((i, w) in newWords.withIndex()) out.append(seps[i]).append(w)
        return out.toString() + trailing + ext
    }

    /** Swift `split(separator: Character)` with empty pieces omitted (Character based). */
    internal fun splitOmittingEmpty(s: String, sep: String): List<String> {
        val out = ArrayList<String>()
        val cur = StringBuilder()
        for (c in chars(s)) {
            if (c == sep) { if (cur.isNotEmpty()) out += cur.toString(); cur.setLength(0) } else cur.append(c)
        }
        if (cur.isNotEmpty()) out += cur.toString()
        return out
    }

    // ------------------------------------------------------------------ CSV

    internal fun detectDelimiter(text: String): String {
        val cs = chars(text)
        val nl = cs.indexOf("\n")
        val firstLine = if (nl < 0) cs else cs.subList(0, nl)
        val counts = listOf("," to firstLine.count { it == "," }, "\t" to firstLine.count { it == "\t" }, ";" to firstLine.count { it == ";" })
        var best = counts[0]
        for (c in counts) if (best.second < c.second) best = c
        return if (best.second == 0) "," else best.first
    }

    internal data class Parsed(val rows: List<MutableList<String>>, val newline: String, val trailingNewline: Boolean)

    /** RFC 4180 records. Returns the rows and the line ending used. */
    internal fun parseCSV(text: String, d: String): Parsed {
        val newline = if (text.contains("\r\n")) "\r\n" else "\n"
        val rows = ArrayList<MutableList<String>>()
        var row = ArrayList<String>()
        val field = StringBuilder()
        var inQuotes = false
        var fieldStarted = false
        val chars = chars(text).toMutableList()
        val trailing = SwiftText.hasSuffix(text, "\n")
        if (trailing) while (chars.lastOrNull() == "\n" || chars.lastOrNull() == "\r") chars.removeAt(chars.size - 1)
        var i = 0
        while (i < chars.size) {
            val c = chars[i]
            if (inQuotes) {
                if (c == "\"") {
                    if (i + 1 < chars.size && chars[i + 1] == "\"") { field.append("\""); i += 1 } else inQuotes = false
                } else field.append(c)
            } else if (c == "\"" && !fieldStarted) {
                inQuotes = true; fieldStarted = true
            } else if (c == d) {
                row += field.toString(); field.setLength(0); fieldStarted = false
            } else if (c == "\r\n" || c == "\n" || c == "\r") {
                row += field.toString(); rows += row; row = ArrayList(); field.setLength(0); fieldStarted = false
            } else {
                field.append(c); fieldStarted = true
            }
            i += 1
        }
        if (chars.isNotEmpty()) { row += field.toString(); rows += row }
        return Parsed(rows, newline, trailing)
    }

    internal fun writeField(f: String, d: String): String {
        val cs = chars(f)
        if (d in cs || "\"" in cs || "\n" in cs || "\r" in cs) {
            return "\"" + f.replace("\"", "\"\"") + "\""
        }
        return f
    }

    internal fun csv(text: String, column: Int, hasHeader: Boolean, transform: (String) -> String): String {
        val d = detectDelimiter(text)
        val parsed = parseCSV(text, d)
        val rows = parsed.rows
        for (r in rows.indices) {
            if (hasHeader && r == 0) continue
            if (column < 0 || column >= rows[r].size) continue
            val v = rows[r][column]
            if (SwiftText.trimWhitespaces(v).isNotEmpty()) rows[r][column] = transform(v)
        }
        val body = rows.joinToString(parsed.newline) { row -> row.joinToString(d) { writeField(it, d) } }
        return body + (if (parsed.trailingNewline) parsed.newline else "")
    }

    /** Column names from the first row; empty names become "Column N". */
    fun csvColumns(text: String, hasHeader: Boolean = true): List<String> {
        val first = parseCSV(text, detectDelimiter(text)).rows.firstOrNull() ?: emptyList()
        return first.mapIndexed { i, n ->
            val t = SwiftText.trimWhitespaces(n)
            if (!hasHeader || t.isEmpty()) "Column ${i + 1}" else t
        }
    }
}

/**
 * Document mode: finds the headings in a pasted document (Markdown # headings, numbered headings, and short stand-alone
 * lines between blank lines) and converts only those, leaving body text untouched. Port of `DocumentHeadings`.
 */
object DocumentHeadings {

    data class Heading(val line: Int, val marker: String, val text: String)

    internal const val MAX_WORDS = 14

    /**
     * Splits "## 2.1 Methods" into ("## 2.1 ", "Methods"). Markers: Markdown hashes, then a section number
     * (1, 1.2, 1.2.3, IV, A) followed by "." or ")" or a space.
     */
    internal fun splitMarker(line: String): Pair<String, String> {
        val chars = chars(line)
        fun join(a: Int, b: Int = chars.size) = chars.subList(a, b).joinToString("")
        var i = 0
        while (i < chars.size && (chars[i] == " " || chars[i] == "\t")) i += 1
        var j = i
        while (j < chars.size && chars[j] == "#") j += 1
        if (j > i) while (j < chars.size && chars[j] == " ") j += 1
        // Section number.
        var k = j
        val isRoman: (String) -> Boolean = { it.length == 1 && "IVXLC".contains(it) }
        if (k < chars.size && SwiftText.isNumber(chars[k])) {
            while (k < chars.size && (SwiftText.isNumber(chars[k]) || (chars[k] == "." && k + 1 < chars.size && SwiftText.isNumber(chars[k + 1])))) k += 1
        } else {
            var r = k
            while (r < chars.size && isRoman(chars[r])) r += 1
            if (r > k && r < chars.size && (chars[r] == "." || chars[r] == ")")) k = r
            else if (k + 1 < chars.size && SwiftText.isUppercase(chars[k]) && (chars[k + 1] == "." || chars[k + 1] == ")") &&
                k + 2 < chars.size && chars[k + 2] == " ") k += 1
        }
        if (k > j) {
            if (k < chars.size && (chars[k] == "." || chars[k] == ")")) k += 1
            if (!(k < chars.size && chars[k] == " ")) return join(0, j) to join(j)
            while (k < chars.size && chars[k] == " ") k += 1
            return join(0, k) to join(k)
        }
        return join(0, j) to join(j)
    }

    internal fun isBlank(s: String) = SwiftText.trimWhitespaces(s).isEmpty()

    fun find(text: String): List<Heading> {
        val lines = text.split("\n").map { if (SwiftText.hasSuffix(it, "\r")) SwiftText.dropLast(it) else it }
        val out = ArrayList<Heading>()
        for ((n, line) in lines.withIndex()) {
            if (isBlank(line)) continue
            val trimmed = SwiftText.trimWhitespaces(line)
            val (marker, rest) = splitMarker(line)
            val body = SwiftText.trimWhitespaces(rest)
            if (body.isEmpty()) continue
            if (SwiftText.hasPrefix(trimmed, "#")) { out += Heading(n, marker, body); continue }
            val words = BatchConverter.splitOmittingEmpty(body, " ").size
            val last = SwiftText.last(body)
            if (!(words <= MAX_WORDS && last != null && !(last.length == 1 && ".,;".contains(last)) && !body.contains(". "))) continue
            val prevBlank = n == 0 || isBlank(lines[n - 1])
            val nextBlank = n == lines.size - 1 || isBlank(lines[n + 1])
            if (prevBlank && nextBlank) out += Heading(n, marker, body)
        }
        return out
    }

    fun convert(text: String, transform: (String) -> String): String {
        val headings = find(text)
        if (headings.isEmpty()) return text
        val raw = text.split("\n").toMutableList()
        for (h in headings) {
            val cr = SwiftText.hasSuffix(raw[h.line], "\r")
            raw[h.line] = h.marker + transform(h.text) + (if (cr) "\r" else "")
        }
        return raw.joinToString("\n")
    }
}
