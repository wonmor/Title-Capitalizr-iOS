package com.orchestrsim.titlecase

import java.util.Locale

/**
 * Swift and Foundation string semantics, so the port behaves like TitleCaseKit on every input:
 *
 * - A Swift `Character` is an extended grapheme cluster ("\r\n", "e" + combining accent, emoji ZWJ sequences, flags),
 *   so counts, `dropFirst`, `last`, `Array(s)` and per-character loops work on clusters here too ([chars]).
 * - `Character.isLetter` = first scalar Alphabetic, `isNumber` = first scalar has a numeric type, `isWhitespace` =
 *   first scalar White_Space, `isUppercase`/`isLowercase` = the stdlib's single-scalar fast path or "unchanged by the
 *   mapping and cased".
 * - `String.uppercased()`/`lowercased()` map scalar by scalar with the full (context-free) Unicode mappings, so
 *   "ß" -> "SS" and a final capital sigma lowercases to σ, never ς.
 * - Foundation `trimmingCharacters(in:)` with `.whitespaces` (Zs + tab), `.whitespacesAndNewlines` (Z* + U+0009...U+000D
 *   + U+0085) and `.punctuationCharacters` (P*) trims Unicode scalars from both ends.
 */
object SwiftText {

    // ------------------------------------------------------------------ grapheme clusters

    private enum class GB { CR, LF, CONTROL, EXTEND, ZWJ, RI, PREPEND, SPACING, L, V, T, LV, LVT, OTHER }

    private fun gb(cp: Int): GB {
        if (cp == 0x0D) return GB.CR
        if (cp == 0x0A) return GB.LF
        if (cp == 0x200D) return GB.ZWJ
        if (cp in 0x1F1E6..0x1F1FF) return GB.RI
        if (cp in 0x1100..0x115F || cp in 0xA960..0xA97C) return GB.L
        if (cp in 0x1160..0x11A7 || cp in 0xD7B0..0xD7C6) return GB.V
        if (cp in 0x11A8..0x11FF || cp in 0xD7CB..0xD7FB) return GB.T
        if (cp in 0xAC00..0xD7A3) return if ((cp - 0xAC00) % 28 == 0) GB.LV else GB.LVT
        if (cp == 0x200C || cp in 0x1F3FB..0x1F3FF || cp in 0xE0020..0xE007F || cp == 0xFF9E || cp == 0xFF9F) return GB.EXTEND
        if (cp in 0x0600..0x0605 || cp == 0x06DD || cp == 0x070F || cp == 0x08E2 || cp == 0x110BD || cp == 0x110CD) return GB.PREPEND
        return when (Character.getType(cp).toByte()) {
            Character.NON_SPACING_MARK, Character.ENCLOSING_MARK -> GB.EXTEND
            Character.COMBINING_SPACING_MARK -> GB.SPACING
            Character.CONTROL, Character.LINE_SEPARATOR, Character.PARAGRAPH_SEPARATOR, Character.FORMAT, Character.SURROGATE -> GB.CONTROL
            else -> GB.OTHER
        }
    }

    private fun isPictographic(cp: Int): Boolean =
        cp == 0x00A9 || cp == 0x00AE || cp == 0x203C || cp == 0x2049 || cp == 0x2122 || cp == 0x2139 ||
            cp in 0x2194..0x21AA || cp in 0x231A..0x23FF || cp in 0x24C2..0x24C2 || cp in 0x25AA..0x27BF ||
            cp in 0x2934..0x2935 || cp in 0x2B05..0x2B55 || cp == 0x3030 || cp == 0x303D || cp == 0x3297 || cp == 0x3299 ||
            cp in 0x1F000..0x1F0FF || cp in 0x1F10D..0x1F1AD && cp !in 0x1F1E6..0x1F1FF || cp in 0x1F201..0x1FAFF || cp in 0x1FC00..0x1FFFD

    /** Splits [s] into extended grapheme clusters (Swift `Array(s)`), following UAX #29 rules GB3 to GB13. */
    fun chars(s: String): List<String> {
        if (s.isEmpty()) return emptyList()
        // Fast path: ASCII without CR LF pairs is one cluster per char.
        if (s.all { it.code < 0x80 } && !s.contains("\r\n")) return s.map { it.toString() }
        val out = ArrayList<String>()
        val cps = s.codePoints().toArray()
        var start = 0
        var riRun = 0
        var pictSeq = false // inside ExtPict Extend* (for GB11)
        var prevZwjAfterPict = false
        for (i in cps.indices) {
            val cp = cps[i]
            val cur = gb(cp)
            if (i > 0) {
                val prev = gb(cps[i - 1])
                val brk = when {
                    prev == GB.CR && cur == GB.LF -> false
                    prev == GB.CR || prev == GB.LF || prev == GB.CONTROL -> true
                    cur == GB.CR || cur == GB.LF || cur == GB.CONTROL -> true
                    prev == GB.L && (cur == GB.L || cur == GB.V || cur == GB.LV || cur == GB.LVT) -> false
                    (prev == GB.LV || prev == GB.V) && (cur == GB.V || cur == GB.T) -> false
                    (prev == GB.LVT || prev == GB.T) && cur == GB.T -> false
                    cur == GB.EXTEND || cur == GB.ZWJ || cur == GB.SPACING -> false
                    prev == GB.PREPEND -> false
                    prev == GB.ZWJ && prevZwjAfterPict && isPictographic(cp) -> false
                    prev == GB.RI && cur == GB.RI -> riRun % 2 == 0
                    else -> true
                }
                if (brk) {
                    out += String(cps, start, i - start)
                    start = i
                }
            }
            // State for GB11 and GB12/13.
            prevZwjAfterPict = cur == GB.ZWJ && pictSeq
            pictSeq = when {
                isPictographic(cp) -> true
                cur == GB.EXTEND -> pictSeq
                else -> false
            }
            riRun = if (cur == GB.RI) riRun + 1 else 0
        }
        out += String(cps, start, cps.size - start)
        return out
    }

    fun count(s: String): Int = chars(s).size
    fun dropFirst(s: String, n: Int = 1): String = chars(s).drop(n).joinToString("")
    fun dropLast(s: String, n: Int = 1): String = chars(s).dropLast(n).joinToString("")
    fun suffix(s: String, n: Int): String = chars(s).takeLast(n).joinToString("")
    fun last(s: String): String? = chars(s).lastOrNull()
    fun first(s: String): String? = chars(s).firstOrNull()

    /** Swift `String.hasPrefix`/`hasSuffix`: Character by Character, so "a\r\n" does not end with "\n". */
    fun hasPrefix(s: String, p: String): Boolean {
        val a = chars(s); val b = chars(p)
        return b.size <= a.size && a.subList(0, b.size) == b
    }

    fun hasSuffix(s: String, p: String): Boolean {
        val a = chars(s); val b = chars(p)
        return b.size <= a.size && a.subList(a.size - b.size, a.size) == b
    }

    /** `Sequence.contains(Character)`. */
    fun containsChar(s: String, c: String): Boolean = chars(s).contains(c)

    // ------------------------------------------------------------------ Character properties (first scalar)

    private fun firstCp(c: String): Int = if (c.isEmpty()) 0 else c.codePointAt(0)
    private fun isSingleScalar(c: String): Boolean = c.isNotEmpty() && Character.charCount(c.codePointAt(0)) == c.length

    fun isLetter(c: String): Boolean = c.isNotEmpty() && Character.isAlphabetic(firstCp(c))

    private val hanNumerals = "〇一二三四五六七八九十百千万萬億兆零壱弐参拾佰仟".codePoints().toArray().toSet()

    fun isNumber(c: String): Boolean {
        if (c.isEmpty()) return false
        val cp = firstCp(c)
        return when (Character.getType(cp).toByte()) {
            Character.DECIMAL_DIGIT_NUMBER, Character.LETTER_NUMBER, Character.OTHER_NUMBER -> true
            else -> cp in hanNumerals
        }
    }

    fun isWhitespace(c: String): Boolean {
        if (c.isEmpty()) return false
        val cp = firstCp(c)
        return cp in 0x09..0x0D || cp == 0x20 || cp == 0x85 || cp == 0xA0 || cp == 0x1680 || cp in 0x2000..0x200A ||
            cp == 0x2028 || cp == 0x2029 || cp == 0x202F || cp == 0x205F || cp == 0x3000
    }

    private fun scalarCased(cp: Int) = Character.isUpperCase(cp) || Character.isLowerCase(cp) || Character.isTitleCase(cp)

    private fun isCased(c: String): Boolean {
        if (isSingleScalar(c) && scalarCased(firstCp(c))) return true
        return c != upper(c) || c != lower(c)
    }

    fun isUppercase(c: String): Boolean {
        if (c.isEmpty()) return false
        if (isSingleScalar(c) && Character.isUpperCase(firstCp(c))) return true
        return c == upper(c) && isCased(c)
    }

    fun isLowercase(c: String): Boolean {
        if (c.isEmpty()) return false
        if (isSingleScalar(c) && Character.isLowerCase(firstCp(c))) return true
        return c == lower(c) && isCased(c)
    }

    fun isAlnum(c: String) = isLetter(c) || isNumber(c)

    // ------------------------------------------------------------------ case mapping (scalar by scalar)

    private fun isAscii(s: String) = s.all { it.code < 0x80 }

    fun upper(s: String): String {
        if (isAscii(s)) return s.uppercase(Locale.ROOT)
        val sb = StringBuilder(s.length)
        s.codePoints().forEach { cp -> sb.append(String(Character.toChars(cp)).uppercase(Locale.ROOT)) }
        return sb.toString()
    }

    fun lower(s: String): String {
        if (isAscii(s)) return s.lowercase(Locale.ROOT)
        val sb = StringBuilder(s.length)
        s.codePoints().forEach { cp -> sb.append(if (cp == 0x03A3) "σ" else String(Character.toChars(cp)).lowercase(Locale.ROOT)) }
        return sb.toString()
    }

    // ------------------------------------------------------------------ Foundation trimming

    /** CharacterSet.whitespaces: Unicode general category Zs and CHARACTER TABULATION. */
    fun isSpaceScalar(cp: Int) = cp == 0x09 || Character.getType(cp).toByte() == Character.SPACE_SEPARATOR

    /** CharacterSet.whitespacesAndNewlines. */
    fun isSpaceOrNewlineScalar(cp: Int): Boolean {
        if (cp in 0x09..0x0D || cp == 0x85) return true
        return when (Character.getType(cp).toByte()) {
            Character.SPACE_SEPARATOR, Character.LINE_SEPARATOR, Character.PARAGRAPH_SEPARATOR -> true
            else -> false
        }
    }

    /** CharacterSet.punctuationCharacters: general category P*. */
    fun isPunctuationScalar(cp: Int) = when (Character.getType(cp).toByte()) {
        Character.CONNECTOR_PUNCTUATION, Character.DASH_PUNCTUATION, Character.START_PUNCTUATION, Character.END_PUNCTUATION,
        Character.INITIAL_QUOTE_PUNCTUATION, Character.FINAL_QUOTE_PUNCTUATION, Character.OTHER_PUNCTUATION -> true
        else -> false
    }

    fun trim(s: String, pred: (Int) -> Boolean): String {
        val cps = s.codePoints().toArray()
        var a = 0
        var b = cps.size
        while (a < b && pred(cps[a])) a++
        while (b > a && pred(cps[b - 1])) b--
        return String(cps, a, b - a)
    }

    fun trimWhitespacesAndNewlines(s: String) = trim(s, ::isSpaceOrNewlineScalar)
    fun trimWhitespaces(s: String) = trim(s, ::isSpaceScalar)
    fun trimPunctuation(s: String) = trim(s, ::isPunctuationScalar)
    fun trimCharacters(s: String, set: String): String {
        val cs = set.codePoints().toArray().toSet()
        return trim(s) { it in cs }
    }
}
