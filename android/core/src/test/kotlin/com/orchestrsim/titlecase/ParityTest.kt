package com.orchestrsim.titlecase

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.BeforeClass
import org.junit.Test

/**
 * Every entry of the shared fixture repo/fixtures/parity.json (written by the Swift FixtureTests from TitleCaseKit) must
 * come out of the Kotlin port exactly: outputs, per-word rules and explanations, notes, guide metadata, picker order,
 * default guides, variants, document headings, text tools and batch modes. The file is read from the repo through the
 * Gradle test resources (core/build.gradle.kts), never copied into this module.
 */
class ParityTest {

    companion object {
        lateinit var fx: JSONObject
        val dict = CustomDictionary(listOf("Winn-Dixie", "Hollywood", "Topeka"))

        @BeforeClass @JvmStatic fun load() {
            val stream = ParityTest::class.java.classLoader.getResourceAsStream("parity.json")
                ?: error("parity.json not on the test classpath (expected from ../fixtures)")
            fx = JSONObject(stream.bufferedReader(Charsets.UTF_8).readText())
        }

        fun JSONArray.strings(): List<String> = (0 until length()).map { getString(it) }
        fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }
        fun guide(id: String) = StyleGuide.of(id) ?: error("unknown guide $id")
    }

    /** Collects every mismatch so one run shows them all. */
    private class Report(val what: String) {
        val errors = ArrayList<String>()
        var checked = 0
        fun eq(label: String, expected: Any?, actual: Any?) {
            checked++
            if (expected != actual) errors += "$label\n    expected: $expected\n    actual:   $actual"
        }
        fun done() {
            if (errors.isNotEmpty()) fail("$what: ${errors.size} of $checked checks differ\n" + errors.take(40).joinToString("\n"))
            assertTrue("$what: nothing checked", checked > 0)
        }
    }

    @Test fun fixtureVersion() = assertEquals(1, fx.getInt("version"))

    @Test fun cases() {
        val r = Report("cases")
        val cases = fx.getJSONArray("cases").objects()
        assertEquals(1168, cases.size)
        for (c in cases) {
            val input = c.getString("input")
            val g = guide(c.getString("guide"))
            val res = TitleCaseEngine.convert(input, g, if (c.getBoolean("dict")) dict else CustomDictionary())
            val tag = "[${g.id}${if (c.getBoolean("dict")) "+dict" else ""}] \"$input\""
            r.eq("$tag output", c.getString("output"), res.text)
            r.eq("$tag rules", c.getJSONArray("rules").strings(), res.words.map { it.rule.id })
            r.eq("$tag explanations", c.getJSONArray("explanations").strings(), res.words.map { it.explanation })
            r.eq("$tag notes", c.getJSONArray("notes").strings(), res.notes)
            r.eq("$tag apply", res.text, TitleCaseEngine.apply(input, g, if (c.getBoolean("dict")) dict else CustomDictionary()))
        }
        r.done()
    }

    @Test fun guides() {
        val r = Report("guides")
        val gs = fx.getJSONArray("guides").objects()
        r.eq("allCases order", gs.map { it.getString("id") }, StyleGuide.entries.map { it.id })
        for (o in gs) {
            val g = guide(o.getString("id"))
            r.eq("${g.id} displayName", o.getString("displayName"), g.displayName)
            r.eq("${g.id} shortName", o.getString("shortName"), g.shortName)
            r.eq("${g.id} family", o.getString("family"), g.family.id)
            r.eq("${g.id} summary", o.getString("summary"), g.summary)
            r.eq("${g.id} free", o.getBoolean("free"), g.isFree)
            r.eq("${g.id} ambiguities", o.getJSONArray("ambiguities").strings(), g.ambiguities)
        }
        r.done()
    }

    @Test fun pickerOrder() {
        assertEquals(fx.getJSONArray("pickerOrder").strings(), StyleGuide.pickerOrder.map { it.id })
    }

    @Test fun defaults() {
        val r = Report("defaults")
        val ds = fx.getJSONArray("defaults").objects()
        assertEquals(WorkType.entries.size * Field.entries.size, ds.size)
        r.eq("work order", ds.map { it.getString("work") }.distinct(), WorkType.entries.map { it.id })
        r.eq("field order", ds.map { it.getString("field") }.distinct(), Field.entries.map { it.id })
        for (o in ds) {
            val w = WorkType.of(o.getString("work"))!!
            val f = Field.of(o.getString("field"))!!
            r.eq("${w.id} x ${f.id}", o.getString("guide"), w.defaultGuide(f).id)
        }
        r.done()
    }

    @Test fun variants() {
        val r = Report("variants")
        for (o in fx.getJSONArray("variants").objects()) {
            val w = WorkType.of(o.getString("work"))!!
            val g = guide(o.getString("guide"))
            val v = TitleVariants.make(o.getString("draft"), w, g)
            val tag = "[${w.id}/${g.id}] \"${o.getString("draft")}\""
            r.eq("$tag kinds", o.getJSONArray("kinds").strings(), v.map { it.kind })
            r.eq("$tag texts", o.getJSONArray("texts").strings(), v.map { it.text })
        }
        r.done()
    }

    @Test fun documents() {
        val r = Report("documents")
        for (o in fx.getJSONArray("documents").objects()) {
            val input = o.getString("input")
            val g = guide(o.getString("guide"))
            val headings = o.getJSONArray("headings").let { a -> (0 until a.length()).map { a.getInt(it) } }
            r.eq("headings ${input.take(30)}", headings, DocumentHeadings.find(input).map { it.line })
            r.eq("output ${input.take(30)}", o.getString("output"),
                BatchConverter.convert(input, BatchOptions(mode = BatchMode.HEADINGS)) { TitleCaseEngine.apply(it, g) })
        }
        r.done()
    }

    @Test fun tools() {
        val r = Report("tools")
        val ts = fx.getJSONArray("tools").objects()
        r.eq("allCases order", ts.map { it.getString("tool") }.distinct(), TextTool.entries.map { it.id })
        for (o in ts) {
            val t = TextTool.of(o.getString("tool"))!!
            r.eq("${t.id} \"${o.getString("input")}\"", o.getString("output"), t.apply(o.getString("input")))
        }
        r.done()
    }

    @Test fun batch() {
        val r = Report("batch")
        for (o in fx.getJSONArray("batch").objects()) {
            val mode = BatchMode.of(o.getString("mode"))!!
            val opts = BatchOptions(mode = mode, csvColumn = o.getInt("column"), csvHasHeader = o.getBoolean("header"))
            r.eq(mode.id, o.getString("output"), BatchConverter.convert(o.getString("input"), opts) { TitleCaseEngine.apply(it, StyleGuide.CHICAGO) })
        }
        r.done()
    }
}
