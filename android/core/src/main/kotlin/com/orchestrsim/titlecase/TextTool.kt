package com.orchestrsim.titlecase

import com.orchestrsim.titlecase.SwiftText.chars
import java.text.Normalizer

/** Plain text transformations. Port of TitleCaseKit `TextTool`; [id] = Swift raw value. */
enum class TextTool(val id: String, val displayName: String) {
    UPPER("upper", "UPPERCASE"),
    LOWER("lower", "lowercase"),
    SENTENCE("sentence", "Sentence case"),
    CAPITALIZE_EACH("capitalizeEach", "Capitalize Each Word"),
    CAMEL("camel", "camelCase"),
    PASCAL("pascal", "PascalCase"),
    SNAKE("snake", "snake_case"),
    KEBAB("kebab", "kebab-case"),
    SLUG("slug", "URL slug"),
    SMART_PUNCTUATION("smartPunctuation", "Smart quotes and dashes"),
    STRAIGHT_PUNCTUATION("straightPunctuation", "Straight quotes"),
    TRIM_SPACES("trimSpaces", "Trim spaces"),
    REMOVE_LINE_BREAKS("removeLineBreaks", "Remove line breaks");

    val isFree: Boolean
        get() = this == UPPER || this == LOWER || this == SENTENCE || this == TRIM_SPACES || this == REMOVE_LINE_BREAKS

    fun apply(text: String): String = when (this) {
        UPPER -> SwiftText.upper(text)
        LOWER -> SwiftText.lower(text)
        SENTENCE -> TextTools.sentenceCase(text)
        CAPITALIZE_EACH -> TextTools.capitalizeEach(text)
        CAMEL -> TextTools.perLine(text) { TextTools.identifier(it, TextTools.IdentStyle.CAMEL) }
        PASCAL -> TextTools.perLine(text) { TextTools.identifier(it, TextTools.IdentStyle.PASCAL) }
        SNAKE -> TextTools.perLine(text) { TextTools.identifier(it, TextTools.IdentStyle.SNAKE) }
        KEBAB -> TextTools.perLine(text) { TextTools.identifier(it, TextTools.IdentStyle.KEBAB) }
        SLUG -> TextTools.perLine(text, TextTools::slug)
        SMART_PUNCTUATION -> TextTools.smart(text)
        STRAIGHT_PUNCTUATION -> TextTools.straight(text)
        TRIM_SPACES -> TextTools.trimSpaces(text)
        REMOVE_LINE_BREAKS -> TextTools.removeLineBreaks(text)
    }

    companion object {
        fun of(id: String): TextTool? = entries.firstOrNull { it.id == id }
    }
}

internal object TextTools {
    fun perLine(text: String, f: (String) -> String): String =
        text.split("\n").joinToString("\n") { line ->
            val cr = SwiftText.hasSuffix(line, "\r")
            f(if (cr) SwiftText.dropLast(line) else line) + (if (cr) "\r" else "")
        }

    /** Foundation `replacingOccurrences(of:with:options: .caseInsensitive)`. */
    private fun replaceIgnoreCase(s: String, target: String, with: String): String {
        if (target.isEmpty()) return s
        val sb = StringBuilder()
        var i = 0
        while (true) {
            val j = s.indexOf(target, i, ignoreCase = true)
            if (j < 0) { sb.append(s, i, s.length); break }
            sb.append(s, i, j).append(with)
            i = j + target.length
        }
        return sb.toString()
    }

    fun sentenceCase(text: String): String = perLine(text) { line ->
        val lc = chars(line)
        val allCaps = lc.any { SwiftText.isLetter(it) } && lc.none { SwiftText.isLowercase(it) }
        val src = if (allCaps) SwiftText.lower(line) else line
        val out = StringBuilder()
        var startSentence = true
        val word = StringBuilder()
        fun flush() {
            if (word.isEmpty()) return
            var w = word.toString()
            val core = chars(w).filter { SwiftText.isLetter(it) || it == "'" || it == "’" }.joinToString("")
            val known = if (TitleCaseEngine.hasDeliberateCaps(w) || chars(w).any { SwiftText.isNumber(it) }) null
            else Lexicon.lookup(core, Lexicon.builtIn, Lexicon.ambiguousBuiltIn)
            if (TitleCaseEngine.hasDeliberateCaps(w) || chars(w).any { SwiftText.isNumber(it) }) {
                // keep
            } else if (known != null && core.isNotEmpty()) {
                w = replaceIgnoreCase(w, core, known)
            } else {
                w = SwiftText.lower(w)
                if (SwiftText.lower(core) in Words.pronounI || startSentence) w = TitleCaseEngine.capitalize(w)
            }
            if (chars(w).any { SwiftText.isLetter(it) }) startSentence = false
            val trimmed = SwiftText.trimCharacters(w, "\"'”’)]")
            val last = SwiftText.last(trimmed)
            if (last != null && last.length == 1 && ".!?".contains(last)) {
                val stem = SwiftText.trimPunctuation(SwiftText.lower(SwiftText.dropLast(trimmed)))
                if (stem !in Words.abbreviations && SwiftText.count(stem) != 1) startSentence = true
            }
            out.append(w)
            word.setLength(0)
        }
        for (ch in chars(src)) {
            if (SwiftText.isWhitespace(ch)) { flush(); out.append(ch) } else word.append(ch)
        }
        flush()
        out.toString()
    }

    fun capitalizeEach(text: String): String {
        val out = StringBuilder()
        val word = StringBuilder()
        fun flush() {
            if (word.isEmpty()) return
            val w = word.toString()
            out.append(if (TitleCaseEngine.hasDeliberateCaps(w)) w else TitleCaseEngine.capitalize(SwiftText.lower(w)))
            word.setLength(0)
        }
        for (ch in chars(text)) { if (SwiftText.isWhitespace(ch)) { flush(); out.append(ch) } else word.append(ch) }
        flush()
        return out.toString()
    }

    enum class IdentStyle { CAMEL, PASCAL, SNAKE, KEBAB }

    /** Splits on any non-alphanumeric and on camel-case boundaries ("HTMLParser" -> html, parser). */
    fun identifierWords(s: String): List<String> {
        val words = ArrayList<String>()
        val cur = ArrayList<String>()
        val cs = chars(s)
        fun flush() { if (cur.isNotEmpty()) { words += SwiftText.lower(cur.joinToString("")); cur.clear() } }
        for ((i, c) in cs.withIndex()) {
            if (!(SwiftText.isLetter(c) || SwiftText.isNumber(c))) { flush(); continue }
            val prev = cur.lastOrNull()
            if (prev != null) {
                val next = if (i + 1 < cs.size) cs[i + 1] else null
                if (SwiftText.isLowercase(prev) && SwiftText.isUppercase(c)) flush()
                else if (SwiftText.isUppercase(prev) && SwiftText.isUppercase(c) && next != null && SwiftText.isLowercase(next)) flush()
            }
            cur += c
        }
        flush()
        return words.map { it.replace("'", "").replace("’", "") }
    }

    fun identifier(line: String, style: IdentStyle): String {
        val lead = chars(line).takeWhile { it == " " || it == "\t" }.joinToString("")
        val w = identifierWords(line)
        if (w.isEmpty()) return line
        return when (style) {
            IdentStyle.CAMEL -> lead + w[0] + w.drop(1).joinToString("") { TitleCaseEngine.capitalize(it) }
            IdentStyle.PASCAL -> lead + w.joinToString("") { TitleCaseEngine.capitalize(it) }
            IdentStyle.SNAKE -> lead + w.joinToString("_")
            IdentStyle.KEBAB -> lead + w.joinToString("-")
        }
    }

    /** Foundation folding with .diacriticInsensitive, .caseInsensitive and .widthInsensitive. */
    private fun fold(s: String): String {
        val sb = StringBuilder()
        // Width: fullwidth ASCII variants and the ideographic space map to ASCII.
        s.codePoints().forEach { cp ->
            val m = when (cp) {
                in 0xFF01..0xFF5E -> cp - 0xFEE0
                0x3000 -> 0x20
                else -> cp
            }
            sb.appendCodePoint(m)
        }
        val nfd = Normalizer.normalize(sb.toString(), Normalizer.Form.NFD)
        val stripped = StringBuilder()
        nfd.codePoints().forEach { cp -> if (Character.getType(cp).toByte() != Character.NON_SPACING_MARK) stripped.appendCodePoint(cp) }
        return SwiftText.lower(Normalizer.normalize(stripped.toString(), Normalizer.Form.NFC))
    }

    fun slug(line: String): String {
        var s = line.replace("ß", "ss").replace("æ", "ae")
            .replace("Æ", "ae").replace("œ", "oe").replace("Œ", "oe")
            .replace("ø", "o").replace("Ø", "o").replace("&", " and ")
            .replace("'", "").replace("’", "")
        s = SwiftText.lower(fold(s))
        val out = StringBuilder()
        var dash = false
        s.codePoints().forEach { u ->
            if (u in 97..122 || u in 48..57) { out.appendCodePoint(u); dash = false }
            else if (!dash && out.isNotEmpty()) { out.append("-"); dash = true }
        }
        while (out.endsWith("-")) out.setLength(out.length - 1)
        return out.toString()
    }

    private val numberRange = Regex("(?<=\\p{Nd})-(?=\\p{Nd})")

    fun smart(text: String): String {
        var s = text.replace("---", "—").replace("--", "—").replace("...", "…")
        // Number ranges 10-20 -> en dash.
        s = numberRange.replace(s, "–")
        val out = StringBuilder()
        val cs = chars(s)
        for ((i, c) in cs.withIndex()) {
            val prev = if (i > 0) cs[i - 1] else null
            val next = if (i + 1 < cs.size) cs[i + 1] else null
            val opensAfter = prev == null || SwiftText.isWhitespace(prev) || (prev.length == 1 && "([{“‘—–-/".contains(prev))
            if (c == "\"") {
                out.append(if (opensAfter) "“" else "”")
            } else if (c == "'") {
                if (prev != null && (SwiftText.isLetter(prev) || SwiftText.isNumber(prev) || (prev.length == 1 && ".,!?;:)".contains(prev)))) out.append("’")
                else if (next != null && SwiftText.isNumber(next)) out.append("’") // '90s
                else if (opensAfter) out.append("‘")
                else out.append("’")
            } else out.append(c)
        }
        return out.toString()
    }

    fun straight(text: String): String {
        var s = text
        for ((a, b) in listOf("“" to "\"", "”" to "\"", "„" to "\"", "‘" to "'", "’" to "'", "‚" to "'", "—" to "--", "–" to "-", "…" to "...")) {
            s = s.replace(a, b)
        }
        return s
    }

    fun trimSpaces(text: String): String = perLine(text) { line ->
        val out = StringBuilder()
        var lastSpace = false
        for (c in chars(line.replace(" ", " "))) {
            if (c == " " || c == "\t") { if (!lastSpace) out.append(" "); lastSpace = true } else { out.append(c); lastSpace = false }
        }
        SwiftText.trimWhitespaces(out.toString())
    }

    fun removeLineBreaks(text: String): String {
        val joined = text.replace("\r\n", " ").replace("\r", " ").replace("\n", " ").replace(" ", " ").replace(" ", " ")
        val out = StringBuilder()
        var lastSpace = false
        for (c in chars(joined)) {
            if (c == " " || c == "\t") { if (!lastSpace) out.append(" "); lastSpace = true } else { out.append(c); lastSpace = false }
        }
        return SwiftText.trimWhitespaces(out.toString())
    }
}
