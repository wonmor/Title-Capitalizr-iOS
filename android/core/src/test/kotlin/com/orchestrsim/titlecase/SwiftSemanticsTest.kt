package com.orchestrsim.titlecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Swift Character / String behaviour the port relies on, beyond what the shared fixture covers. */
class SwiftSemanticsTest {

    @Test fun crlfIsOneCharacter() {
        assertEquals(listOf("a", "\r\n", "b"), SwiftText.chars("a\r\nb"))
        assertTrue(SwiftText.isWhitespace("\r\n"))
        assertFalse(SwiftText.hasSuffix("a\r\n", "\n"))
        assertTrue(SwiftText.hasSuffix("a\r", "\r"))
    }

    @Test fun combiningMarksAndEmojiStayTogether() {
        assertEquals(2, SwiftText.count("éa"))
        assertEquals(1, SwiftText.count("🇨🇦")) // flag
        assertEquals(1, SwiftText.count("👩‍💻")) // woman technologist
        assertEquals(1, SwiftText.count("👍🏽")) // thumbs up, skin tone
        assertEquals(2, SwiftText.count("🇨🇦🇺")) // flag + lone indicator
    }

    @Test fun characterProperties() {
        assertTrue(SwiftText.isUppercase("É"))
        assertTrue(SwiftText.isLowercase("ß"))
        assertFalse(SwiftText.isUppercase("1"))
        assertFalse(SwiftText.isUppercase("ǅ"))
        assertTrue(SwiftText.isNumber("½"))
        assertTrue(SwiftText.isNumber("Ⅳ"))
        assertFalse(SwiftText.isNumber("a"))
        assertTrue(SwiftText.isLetter("é"))
        assertTrue(SwiftText.isWhitespace(" "))
        assertFalse(SwiftText.isWhitespace("​"))
    }

    @Test fun caseMappingIsContextFree() {
        assertEquals("SS", SwiftText.upper("ß"))
        assertEquals("σσ", SwiftText.lower("ΣΣ")) // Swift never produces a final sigma
        assertEquals("i̇", SwiftText.lower("İ"))
        assertEquals("Straße", TitleCaseEngine.capitalize("straße"))
        assertEquals("SSo", TitleCaseEngine.capitalize("ßo"))
    }

    @Test fun foundationTrimming() {
        assertEquals("x", SwiftText.trimWhitespacesAndNewlines("  \t\nx　\u0085"))
        assertEquals("x\n", SwiftText.trimWhitespaces(" x\n"))
        assertEquals("abc", SwiftText.trimPunctuation("«abc».."))
    }

    @Test fun engineOnUnicodeTitles() {
        assertEquals("Éclair and the Café: A Story", TitleCaseEngine.apply("éclair and the café: a story", StyleGuide.APA))
        assertEquals("Über Alles in Der Straße", TitleCaseEngine.apply("über alles in der straße", StyleGuide.APA))
        assertEquals("STRASSE", TitleCaseEngine.apply("straße", StyleGuide.UPPER))
    }

    @Test fun csvWithCrlfKeepsLineEndings() {
        val out = BatchConverter.convert("id,title\r\n1,of mice and men\r\n", BatchOptions(BatchMode.CSV_COLUMN, csvColumn = 1)) {
            TitleCaseEngine.apply(it, StyleGuide.CHICAGO)
        }
        assertEquals("id,title\r\n1,Of Mice and Men\r\n", out)
    }

    @Test fun csvColumnsAndQuoting() {
        assertEquals(listOf("id", "Column 2", "notes"), BatchConverter.csvColumns("id,,notes\n1,a,b"))
        assertEquals("\"a, b\"", BatchConverter.writeField("a, b", ","))
        assertEquals("\"say \"\"hi\"\"\"", BatchConverter.writeField("say \"hi\"", ","))
        assertEquals("\t", BatchConverter.detectDelimiter("a\tb\tc\n1,2"))
    }

    @Test fun guideSearch() {
        assertTrue(StyleGuide.IEEE.matches("science"))
        assertTrue(StyleGuide.BLUEBOOK.matches(" LEGAL "))
        assertFalse(StyleGuide.APA.matches("bluebook"))
        assertTrue(StyleGuide.APA.matches(""))
    }

    @Test fun noMiddleDotsInUserFacingStrings() {
        val all = StyleGuide.entries.flatMap { listOf(it.displayName, it.shortName, it.summary) + it.ambiguities } +
            WorkType.entries.flatMap { listOf(it.displayName, it.shortName, it.shape) } +
            Field.entries.map { it.displayName } + CaseRule.entries.map { it.label } + TextTool.entries.map { it.displayName }
        for (s in all) assertFalse(s, s.contains("·") || s.contains("•"))
    }
}
