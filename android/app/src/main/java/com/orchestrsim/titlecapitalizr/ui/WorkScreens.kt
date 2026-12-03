package com.orchestrsim.titlecapitalizr.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ShortText
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.orchestrsim.titlecapitalizr.AppModel
import com.orchestrsim.titlecapitalizr.Section
import com.orchestrsim.titlecapitalizr.billing.Features
import com.orchestrsim.titlecase.BatchMode
import com.orchestrsim.titlecase.CaseResult
import com.orchestrsim.titlecase.StyleGuide
import com.orchestrsim.titlecase.TextTool
import com.orchestrsim.titlecase.TitleCaseEngine

// ------------------------------------------------------------------ Compare

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CompareScreen(m: AppModel, tablet: Boolean) {
    val c = Folio.colors
    val ctx = LocalContext.current
    val guides = if (m.isPro) m.compareGuides else StyleGuide.freeGuides
    val results = remember(m.input, guides, m.isPro, m.dictionary) { guides.map { TitleCaseEngine.convert(m.input, it, m.activeDictionary) } }
    val diffs = remember(results) { differences(results) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(pagePadding(tablet)), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            PageHeader("Compare", "One title, side by side", "Words that differ from the other guides are marked in blue.")
            PaperCard {
                FolioField(m.input, { m.updateInput(it) }, "Type or paste a title", style = Folio.editor, label = "Your title", underline = false)
            }
            if (!m.isPro) {
                LockedNote("Compare puts one title through any of the 19 guides at once. The free version compares APA 7 and MLA 9.", "Unlock every guide") {
                    m.askPro(Features.Feature.COMPARE)
                }
            } else {
                SmallCaps("Guides to compare")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (g in StyleGuide.pickerOrder) FolioChip(g.shortName, selected = g in m.compareGuides, onClick = { m.toggleCompare(g) })
                }
            }
            val cols = if (tablet) 2 else 1
            for (rowItems in results.zip(diffs).chunked(cols)) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    for ((r, d) in rowItems) {
                        PaperCard(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    SmallCaps(r.guide.family.displayName)
                                    Text(r.guide.displayName, style = Folio.bodyBold, color = c.ink)
                                }
                                GlyphButton(Icons.Outlined.ContentCopy, "Copy ${r.guide.displayName}", { copyText(ctx, r.text); m.toast = "Copied" }, enabled = r.text.isNotEmpty())
                            }
                            val text = buildAnnotatedString {
                                val ranges = wordRanges(r)
                                var at = 0
                                for ((i, range) in ranges.withIndex()) {
                                    if (range.isEmpty()) continue
                                    append(r.text.substring(at, range.first))
                                    if (i in d) withStyle(SpanStyle(color = c.accent, fontWeight = FontWeight.Bold, textDecoration = TextDecoration.Underline)) { append(r.text.substring(range.first, range.last + 1)) }
                                    else append(r.text.substring(range.first, range.last + 1))
                                    at = range.last + 1
                                }
                                append(r.text.substring(at))
                            }
                            Text(if (r.text.isEmpty()) buildAnnotatedString { append("Type a title above.") } else text,
                                style = Folio.serifRow.copy(fontSize = Folio.serifRow.fontSize), color = if (r.text.isEmpty()) c.inkSecondary else c.ink)
                            if (d.isNotEmpty()) Text("${d.size} ${if (d.size == 1) "word differs" else "words differ"}", style = Folio.caption, color = c.inkSecondary)
                        }
                    }
                    if (rowItems.size < cols) Spacer(Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

// ------------------------------------------------------------------ Batch and Document

const val SAMPLE_LINES = "the great gatsby\nof mice and men\na tale of two cities\nwhere the wild things are\nwhat to expect when you're expecting"
const val SAMPLE_FILES = "my_holiday-photos.final.jpeg\nreport for the board.pdf\nnotes_on_the_history_of_rome.md"
const val SAMPLE_CSV = "id,title,year\n1,the great gatsby,1925\n2,\"of mice and men\",1937\n3,the sound and the fury,1929\n"
const val SAMPLE_DOC = "# introduction to the study\n\nSleep supports memory. this paragraph is body text and stays as written.\n\n## methods and materials\n\nWe searched four databases.\n\n2.1 results for the main group\n\nIV. discussion and future work\n"

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun BatchScreen(m: AppModel, tablet: Boolean, openPicker: () -> Unit, saveFile: (String, String) -> Unit) {
    val c = Folio.colors
    val ctx = LocalContext.current
    val doc = m.batchMode == BatchMode.HEADINGS
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(pagePadding(tablet)), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        PageHeader(if (doc) "Document mode" else "Batch", if (doc) "Fix every heading" else "Many titles at once",
            if (doc) "Paste a whole document: Markdown headings, numbered headings and short stand-alone lines are cased; body text is left alone."
            else "One title per line, a list of file names, or one column of a CSV file.")
        ChipRow {
            for ((mode, label) in listOf(BatchMode.LINES to "Lines", BatchMode.FILE_NAMES to "File names", BatchMode.CSV_COLUMN to "CSV column", BatchMode.HEADINGS to "Document"))
                FolioChip(label, selected = m.batchMode == mode, onClick = { m.batchMode = mode })
        }
        StyleButton(m, openPicker)
        if (!m.isPro) {
            LockedNote("Batch and Document mode are part of Pro: convert lists, file names, CSV columns and every heading of a document in one go, then export them as .txt or .md.",
                "Unlock Batch") { m.askPro(if (doc) Features.Feature.DOCUMENT else Features.Feature.BATCH) }
        }
        val rowContent: @Composable (Modifier, Modifier) -> Unit = { left, right ->
            PaperCard(left) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SmallCaps(if (doc) "Document" else "Input", Modifier.weight(1f))
                    FolioButton("Sample", {
                        m.batchText = when (m.batchMode) { BatchMode.LINES -> SAMPLE_LINES; BatchMode.FILE_NAMES -> SAMPLE_FILES; BatchMode.CSV_COLUMN -> SAMPLE_CSV; BatchMode.HEADINGS -> SAMPLE_DOC }
                    }, kind = ButtonKind.Quiet, compact = true)
                    if (m.batchText.isNotEmpty()) FolioButton("Clear", { m.batchText = "" }, kind = ButtonKind.Quiet, compact = true)
                }
                FolioField(m.batchText, { m.batchText = it }, when (m.batchMode) {
                    BatchMode.LINES -> "One title per line"
                    BatchMode.FILE_NAMES -> "One file name per line, like my_report-final.pdf"
                    BatchMode.CSV_COLUMN -> "Paste CSV with a header row"
                    BatchMode.HEADINGS -> "Paste your document"
                }, style = Folio.mono, minLines = 8, underline = false)
                when (m.batchMode) {
                    BatchMode.CSV_COLUMN -> {
                        Hairline()
                        SmallCaps("Column to convert")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            m.csvColumns.forEachIndexed { i, name -> FolioChip(name, selected = m.csvColumn == i, onClick = { m.csvColumn = i }) }
                            FolioChip("Header row", selected = m.csvHeader, onClick = { m.csvHeader = !m.csvHeader })
                        }
                    }
                    BatchMode.LINES, BatchMode.FILE_NAMES -> ChipRow { FolioChip("Skip empty lines", selected = m.skipEmpty, onClick = { m.skipEmpty = !m.skipEmpty }) }
                    BatchMode.HEADINGS -> {}
                }
            }
            if (m.isPro && m.batchText.isNotEmpty()) {
                val out = m.batchResult
                PaperCard(right) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SmallCaps(if (doc) "${m.documentHeadingCount} ${if (m.documentHeadingCount == 1) "heading" else "headings"} fixed | ${m.guide.displayName}"
                        else "Result | ${m.guide.displayName}", Modifier.weight(1f), color = c.accent)
                    }
                    SelectionContainer { Text(out, style = Folio.mono, color = c.ink) }
                    Hairline()
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FolioButton("Copy", { copyText(ctx, out, "Batch"); m.toast = "Copied" }, kind = ButtonKind.Primary, icon = Icons.Outlined.ContentCopy)
                        FolioButton("Use in place", { m.batchText = out }, icon = Icons.AutoMirrored.Outlined.ShortText)
                        val base = if (doc) "document" else if (m.batchMode == BatchMode.CSV_COLUMN) "titles" else "titles"
                        val ext = if (m.batchMode == BatchMode.CSV_COLUMN) ".csv" else ".txt"
                        FolioButton("Share $ext", { shareFile(ctx, base + ext, out) }, icon = Icons.Outlined.IosShare)
                        FolioButton("Share .md", { shareFile(ctx, "$base.md", out) }, icon = Icons.Outlined.Description)
                        FolioButton("Save", { saveFile(base + if (doc) ".md" else ext, out) }, icon = Icons.Outlined.SaveAlt)
                    }
                }
            }
        }
        if (tablet && m.isPro && m.batchText.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) { rowContent(Modifier.weight(1f), Modifier.weight(1f)) }
        } else rowContent(Modifier, Modifier)
        Spacer(Modifier.height(24.dp))
    }
}

// ------------------------------------------------------------------ Text tools

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ToolsScreen(m: AppModel, tablet: Boolean) {
    val c = Folio.colors
    val ctx = LocalContext.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(pagePadding(tablet)), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        PageHeader("Text tools", "Change the case of anything", "Code identifiers, slugs, quotes and dashes, spaces and line breaks.")
        PaperCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SmallCaps("Text", Modifier.weight(1f))
                if (m.toolsText.isNotEmpty()) FolioButton("Clear", { m.toolsText = ""; m.toolResult = null }, kind = ButtonKind.Quiet, compact = true)
            }
            FolioField(m.toolsText, { m.toolsText = it; m.toolResult = null }, "Type or paste any text", style = Folio.body.copy(fontSize = Folio.body.fontSize), minLines = 4, underline = false)
        }
        SmallCaps("Tools")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (t in TextTool.entries) FolioChip(t.displayName, selected = m.toolResult?.first == t, locked = !Features.toolAllowed(t, m.isPro),
                onClick = { if (m.toolsText.isNotEmpty() || !Features.toolAllowed(t, m.isPro)) m.runTool(t) })
        }
        if (!m.isPro) Text("UPPERCASE, lowercase, Sentence case, Trim spaces and Remove line breaks are free. The others are part of Pro.",
            style = Folio.caption, color = c.inkSecondary)
        val res = m.toolResult
        if (res != null) {
            PaperCard {
                SmallCaps(res.first.displayName, color = c.accent)
                SelectionContainer { Text(res.second, style = Folio.serifBody, color = c.ink) }
                Hairline()
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FolioButton("Copy", { copyText(ctx, res.second, "Text"); m.toast = "Copied" }, kind = ButtonKind.Primary, icon = Icons.Outlined.ContentCopy)
                    FolioButton("Share", { shareText(ctx, res.second) }, icon = Icons.Outlined.IosShare)
                    FolioButton("Use as title", { m.updateInput(res.second); m.section = Section.TITLE }, kind = ButtonKind.Quiet)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
            Icon(Icons.Outlined.Description, contentDescription = null, tint = c.inkSecondary, modifier = Modifier.size(18.dp))
            Text("Tip: select text in any app and choose Title Case in the menu to case it in place.", style = Folio.caption, color = c.inkSecondary)
        }
        Spacer(Modifier.height(24.dp))
    }
}
