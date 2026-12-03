package com.orchestrsim.titlecapitalizr

import android.app.Application
import android.content.Context
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.orchestrsim.titlecapitalizr.billing.Features
import com.orchestrsim.titlecapitalizr.billing.ProAccess
import com.orchestrsim.titlecapitalizr.ui.ThemeChoice
import com.orchestrsim.titlecase.BatchConverter
import com.orchestrsim.titlecase.BatchMode
import com.orchestrsim.titlecase.BatchOptions
import com.orchestrsim.titlecase.CaseResult
import com.orchestrsim.titlecase.CustomDictionary
import com.orchestrsim.titlecase.DocumentHeadings
import com.orchestrsim.titlecase.Field
import com.orchestrsim.titlecase.StyleGuide
import com.orchestrsim.titlecase.TextTool
import com.orchestrsim.titlecase.TitleCaseEngine
import com.orchestrsim.titlecase.TitleVariant
import com.orchestrsim.titlecase.TitleVariants
import com.orchestrsim.titlecase.WorkType
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TitleCapitalizrApp : Application() {
    val pro by lazy { ProAccess(this) }
    val model by lazy { AppModel(Store(this), pro) }
}

val Context.app: TitleCapitalizrApp get() = applicationContext as TitleCapitalizrApp

enum class Section(val label: String, val shortcut: Int?) {
    TITLE("Title", 1), COMPARE("Compare", 2), BATCH("Batch", 3), TOOLS("Tools", 4), LIBRARY("Library", null), SETTINGS("Settings", null)
}

enum class LibraryTab(val label: String) { HISTORY("History"), FAVOURITES("Favourites"), DICTIONARY("Dictionary") }

data class HistoryItem(val id: Long, val input: String, val output: String, val guide: StyleGuide, val time: Long, val favourite: Boolean)

/** All app state. Compose reads it directly; Store persists it on the device. */
class AppModel(private val store: Store, val pro: ProAccess) {
    var section by mutableStateOf(Section.TITLE)

    // Title workspace
    var input by mutableStateOf("")
    var guideChoice by mutableStateOf(StyleGuide.APA)
        private set
    var workType by mutableStateOf<WorkType?>(null)
        private set
    var field by mutableStateOf(Field.GENERAL)
        private set
    var audience by mutableStateOf("")
    var guideOverridden by mutableStateOf(false)
        private set
    var selectedWord by mutableStateOf<Int?>(null)

    // Library and settings
    var history by mutableStateOf<List<HistoryItem>>(emptyList())
        private set
    var dictionary by mutableStateOf<List<String>>(emptyList())
        private set
    var defaultGuide by mutableStateOf(StyleGuide.APA)
        private set
    var theme by mutableStateOf(ThemeChoice.SYSTEM)
        private set
    var libraryTab by mutableStateOf(LibraryTab.HISTORY)

    // Compare, batch, tools, variants
    var compareGuides by mutableStateOf(listOf(StyleGuide.APA, StyleGuide.MLA, StyleGuide.CHICAGO, StyleGuide.AP, StyleGuide.SENTENCE))
        private set
    var batchText by mutableStateOf("")
    var batchMode by mutableStateOf(BatchMode.LINES)
    var csvColumn by mutableIntStateOf(1)
    var csvHeader by mutableStateOf(true)
    var skipEmpty by mutableStateOf(false)
    var toolsText by mutableStateOf("")
    var toolResult by mutableStateOf<Pair<TextTool, String>?>(null)
    var variants by mutableStateOf<List<TitleVariant>>(emptyList())
        private set
    var variantsFor by mutableStateOf("")
        private set
    private var variantDay by mutableStateOf<String?>(null)
    private var variantUsed by mutableIntStateOf(0)

    // Overlays
    var paywall by mutableStateOf<Features.Feature?>(null)
    var showPaywall by mutableStateOf(false)
    var stylePickerFor by mutableStateOf<PickerTarget?>(null)
    var toast by mutableStateOf<String?>(null)
    /** Debug builds (store screenshots): scroll the phone Title page to this percentage once. */
    var debugScrollPct by mutableIntStateOf(0)

    enum class PickerTarget { TITLE, DEFAULT, BATCH }

    val isPro: Boolean get() = pro.ui.isPro

    /** The guide in use: the user's choice, or a free fallback while it is locked. */
    val guide: StyleGuide get() = Features.effectiveGuide(guideChoice, isPro)
    val activeDictionary: CustomDictionary get() = if (isPro) CustomDictionary(dictionary) else CustomDictionary()

    val result: CaseResult by derivedStateOf { TitleCaseEngine.convert(input, guide, activeDictionary) }

    init {
        store.load(this)
        guideChoice = defaultGuide
    }

    internal fun restore(history: List<HistoryItem>, dictionary: List<String>, defaultGuide: StyleGuide, theme: ThemeChoice,
                         compare: List<StyleGuide>, variantDay: String?, variantUsed: Int, input: String) {
        this.history = history; this.dictionary = dictionary; this.defaultGuide = defaultGuide; this.theme = theme
        if (compare.isNotEmpty()) compareGuides = compare
        this.variantDay = variantDay; this.variantUsed = variantUsed; this.input = input
    }

    internal fun snapshotVariants() = variantDay to variantUsed

    fun save() = store.save(this)

    // ------------------------------------------------------------------ title

    fun updateInput(s: String) {
        input = s
        selectedWord = null
    }

    /** Picking a work type selects its usual guide for the field (the user can still override it). */
    fun chooseWorkType(w: WorkType?) {
        workType = w
        guideOverridden = false
        if (w != null) guideChoice = w.defaultGuide(field)
        selectedWord = null
    }

    fun chooseField(f: Field) {
        field = f
        val w = workType
        if (w != null && !guideOverridden) guideChoice = w.defaultGuide(f)
    }

    /** User picked a guide. Locked guides open the paywall instead. */
    fun pickGuide(g: StyleGuide, target: PickerTarget = PickerTarget.TITLE): Boolean {
        if (!Features.guideAllowed(g, isPro)) { askPro(Features.Feature.ALL_GUIDES); return false }
        when (target) {
            PickerTarget.TITLE, PickerTarget.BATCH -> { guideChoice = g; guideOverridden = workType != null && g != workType?.defaultGuide(field) }
            PickerTarget.DEFAULT -> { defaultGuide = g; save() }
        }
        selectedWord = null
        return true
    }

    /** The work type wants a guide that is locked in the free tier. */
    val lockedSuggestion: StyleGuide? get() = if (!Features.guideAllowed(guideChoice, isPro)) guideChoice else null

    fun askPro(f: Features.Feature?) { paywall = f; showPaywall = true }

    fun record(fav: Boolean = false): HistoryItem? {
        val r = result
        if (r.text.isBlank()) return null
        val existing = history.firstOrNull { it.input == input.trim() && it.guide == guide }
        val item = (existing ?: HistoryItem(System.currentTimeMillis(), input.trim(), r.text, guide, System.currentTimeMillis(), false))
            .let { it.copy(output = r.text, time = System.currentTimeMillis(), favourite = it.favourite || fav) }
        history = (listOf(item) + history.filter { it.id != item.id }).take(500)
        save()
        return item
    }

    fun toggleFavourite(item: HistoryItem) {
        history = history.map { if (it.id == item.id) it.copy(favourite = !it.favourite) else it }
        save()
    }

    fun isFavourite(): Boolean = history.any { it.input == input.trim() && it.guide == guide && it.favourite }

    fun favouriteCurrent() {
        val cur = history.firstOrNull { it.input == input.trim() && it.guide == guide }
        if (cur != null && cur.favourite) toggleFavourite(cur) else record(fav = true)
    }

    fun deleteHistory(item: HistoryItem) { history = history.filter { it.id != item.id }; save() }
    fun clearHistory(keepFavourites: Boolean = true) { history = if (keepFavourites) history.filter { it.favourite } else emptyList(); save() }

    fun open(item: HistoryItem) {
        input = item.input
        if (Features.guideAllowed(item.guide, isPro)) guideChoice = item.guide
        selectedWord = null
        section = Section.TITLE
    }

    /** Ctrl+Enter: replace the draft with its capitalized form. */
    fun capitalizeInPlace() {
        val t = result.text
        if (t.isNotEmpty()) { record(); input = t; selectedWord = null }
    }

    // ------------------------------------------------------------------ dictionary

    fun addWords(raw: String): Int {
        if (!isPro) { askPro(Features.Feature.DICTIONARY); return 0 }
        val add = raw.split(',', '\n', ';').map { it.trim() }.filter { it.isNotEmpty() && !it.contains(' ') }
        val merged = (dictionary + add).distinctBy { it.lowercase() }.sortedBy { it.lowercase() }
        val n = merged.size - dictionary.size
        dictionary = merged
        save()
        return n
    }

    fun removeWord(w: String) { dictionary = dictionary.filter { it != w }; save() }

    // ------------------------------------------------------------------ settings

    fun chooseTheme(t: ThemeChoice) { theme = t; save() }

    fun toggleCompare(g: StyleGuide) {
        compareGuides = if (g in compareGuides) { if (compareGuides.size > 1) compareGuides - g else compareGuides } else (compareGuides + g)
        compareGuides = StyleGuide.pickerOrder.filter { it in compareGuides }
        save()
    }

    // ------------------------------------------------------------------ variants

    fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    val variantSetsLeft: Int? get() = Features.variantSetsLeft(isPro, today(), variantDay, variantUsed)

    /** Rule-based variants (no AI). Free users get three sets a day. */
    fun makeVariants(): Boolean {
        val left = variantSetsLeft
        if (left != null && left <= 0) { askPro(Features.Feature.UNLIMITED_VARIANTS); return false }
        val v = TitleVariants.make(input, workType ?: WorkType.RESEARCH_PAPER, guide, activeDictionary)
        variants = v
        variantsFor = input
        if (left != null) {
            val day = today()
            variantUsed = if (variantDay == day) variantUsed + 1 else 1
            variantDay = day
            save()
        }
        return true
    }

    fun clearVariants() { variants = emptyList(); variantsFor = "" }

    // ------------------------------------------------------------------ batch, document, tools

    val batchOptions: BatchOptions get() = BatchOptions(batchMode, csvColumn, csvHeader, skipEmpty)
    val batchResult: String by derivedStateOf {
        if (batchText.isEmpty()) "" else BatchConverter.convert(batchText, batchOptions) { TitleCaseEngine.apply(it, guide, activeDictionary) }
    }
    val documentHeadingCount: Int by derivedStateOf { if (batchMode == BatchMode.HEADINGS) DocumentHeadings.find(batchText).size else 0 }
    val csvColumns: List<String> by derivedStateOf { if (batchMode == BatchMode.CSV_COLUMN && batchText.isNotEmpty()) BatchConverter.csvColumns(batchText, csvHeader) else emptyList() }

    fun runTool(t: TextTool) {
        if (!Features.toolAllowed(t, isPro)) { askPro(Features.Feature.ALL_TOOLS); return }
        toolResult = t to t.apply(toolsText)
    }

    /** Text arriving from the share sheet: several lines go to Batch (or Document), one line to the title. */
    fun receive(text: String) {
        val lines = text.split('\n').filter { it.isNotBlank() }
        when {
            lines.size <= 1 -> { updateInput(text.trim()); section = Section.TITLE }
            DocumentHeadings.find(text).isNotEmpty() && lines.any { it.length > 90 } -> { batchText = text; batchMode = BatchMode.HEADINGS; section = Section.BATCH }
            else -> { batchText = text; batchMode = BatchMode.LINES; section = Section.BATCH }
        }
    }

    // ------------------------------------------------------------------ demo content (store screenshots, debug builds)

    fun seedDemo() {
        input = "the effect of sleep on memory in older adults: a meta-analysis"
        guideChoice = StyleGuide.APA
        workType = WorkType.RESEARCH_PAPER
        field = Field.PSYCHOLOGY
        audience = "Journal reviewers"
        dictionary = listOf("COVID-19", "fMRI", "Hollywood", "iPhone", "LaTeX", "McKinsey", "Winn-Dixie")
        val now = System.currentTimeMillis()
        val h = listOf(
            Triple("a walk through the woods", StyleGuide.CHICAGO, true),
            Triple("machine learning for covid-19 diagnosis: a systematic review", StyleGuide.AMA, true),
            Triple("how to log in to your account", StyleGuide.AP, false),
            Triple("brown v. board of education of topeka", StyleGuide.BLUEBOOK, true),
            Triple("deep learning-based detection of lung nodules in ct scans", StyleGuide.IEEE, false),
            Triple("what we talk about when we talk about love", StyleGuide.MLA, false),
            Triple("the role of anxiety in up-to-date models", StyleGuide.APA, false),
            Triple("climate change and the law: liability without fault", StyleGuide.HARVARD, false),
        )
        history = h.mapIndexed { i, (t, g, f) -> HistoryItem(now - i * 3_600_000L * 7, t, TitleCaseEngine.apply(t, g, CustomDictionary(dictionary)), g, now - i * 3_600_000L * 7, f) }
        batchText = "# introduction to the study\n\nSleep supports the consolidation of new memories. this section reviews the evidence.\n\n## methods and materials\n\nWe searched four databases for trials published between 2000 and 2025.\n\n## results for the main group\n\nTwenty-three trials met the criteria.\n\n## discussion and future work\n"
        batchMode = BatchMode.HEADINGS
        toolsText = "the quick brown fox -- a \"classic\" pangram"
        toolResult = null
        compareGuides = listOf(StyleGuide.APA, StyleGuide.MLA, StyleGuide.CHICAGO, StyleGuide.AP, StyleGuide.APA_REFERENCE, StyleGuide.NYT)
        variants = emptyList()
    }
}

/** Local persistence in SharedPreferences (plain JSON). Nothing leaves the device. */
class Store(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("titlecapitalizr", Context.MODE_PRIVATE)

    fun save(m: AppModel) {
        val h = JSONArray(m.history.map {
            JSONObject().put("id", it.id).put("input", it.input).put("output", it.output).put("guide", it.guide.id)
                .put("time", it.time).put("fav", it.favourite)
        })
        val (vd, vu) = m.snapshotVariants()
        prefs.edit()
            .putString("history", h.toString())
            .putString("dictionary", JSONArray(m.dictionary).toString())
            .putString("defaultGuide", m.defaultGuide.id)
            .putString("theme", m.theme.name)
            .putString("compare", m.compareGuides.joinToString(",") { it.id })
            .putString("variantDay", vd)
            .putInt("variantUsed", vu)
            .putString("draft", m.input)
            .apply()
    }

    fun load(m: AppModel) {
        val history = runCatching {
            val a = JSONArray(prefs.getString("history", "[]"))
            (0 until a.length()).mapNotNull { i ->
                val o = a.getJSONObject(i)
                val g = StyleGuide.of(o.optString("guide")) ?: return@mapNotNull null
                HistoryItem(o.getLong("id"), o.getString("input"), o.getString("output"), g, o.optLong("time"), o.optBoolean("fav"))
            }
        }.getOrDefault(emptyList())
        val dict = runCatching { JSONArray(prefs.getString("dictionary", "[]")).let { a -> (0 until a.length()).map { a.getString(it) } } }.getOrDefault(emptyList())
        val def = StyleGuide.of(prefs.getString("defaultGuide", "apa") ?: "apa") ?: StyleGuide.APA
        val theme = runCatching { ThemeChoice.valueOf(prefs.getString("theme", "SYSTEM")!!) }.getOrDefault(ThemeChoice.SYSTEM)
        val compare = (prefs.getString("compare", "") ?: "").split(",").mapNotNull { StyleGuide.of(it) }
        m.restore(history, dict, def, theme, compare, prefs.getString("variantDay", null), prefs.getInt("variantUsed", 0), prefs.getString("draft", "") ?: "")
    }
}
