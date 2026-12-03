package com.orchestrsim.titlecapitalizr.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ShortText
import androidx.compose.material.icons.automirrored.outlined.Subject
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.orchestrsim.titlecapitalizr.AppModel
import com.orchestrsim.titlecapitalizr.billing.Features
import com.orchestrsim.titlecase.CaseResult
import com.orchestrsim.titlecase.Field
import com.orchestrsim.titlecase.WorkType

/**
 * The result in large serif. Each word carries a thin rule underneath; tapping one washes it with the marker
 * highlight and shows its footnote.
 */
@Composable
fun ResultTitle(result: CaseResult, selected: Int?, onSelect: (Int?) -> Unit, style: TextStyle, modifier: Modifier = Modifier) {
    val c = Folio.colors
    val ranges = remember(result) { wordRanges(result) }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    Text(
        result.text, style = style, color = c.ink, onTextLayout = { layout = it },
        modifier = modifier.fillMaxWidth()
            .semantics { contentDescription = "Result: ${result.text}. Tap a word to see its rule." }
            .pointerInput(ranges, selected) {
                detectTapGestures { pos ->
                    val l = layout ?: return@detectTapGestures
                    val off = l.getOffsetForPosition(pos)
                    val idx = ranges.indexOfFirst { !it.isEmpty() && off >= it.first && off <= it.last + 1 }
                    onSelect(if (idx < 0 || idx == selected) null else idx)
                }
            }
            .drawBehind {
                val l = layout ?: return@drawBehind
                val n = l.layoutInput.text.length
                for ((i, r) in ranges.withIndex()) {
                    if (r.isEmpty() || r.last >= n) continue
                    val firstLine = l.getLineForOffset(r.first)
                    val lastLine = l.getLineForOffset(r.last)
                    for (line in firstLine..lastLine) {
                        val s = maxOf(r.first, l.getLineStart(line))
                        val e = minOf(r.last + 1, l.getLineEnd(line, visibleEnd = true))
                        if (e <= s) continue
                        val x1 = l.getHorizontalPosition(s, true)
                        val x2 = l.getHorizontalPosition(e, true)
                        val left = minOf(x1, x2); val right = maxOf(x1, x2)
                        val base = l.getLineBaseline(line)
                        if (i == selected) {
                            val top = l.getLineTop(line) + 2.dp.toPx()
                            drawRect(c.highlight, Offset(left - 3.dp.toPx(), top), Size(right - left + 6.dp.toPx(), base + 7.dp.toPx() - top))
                        }
                        val y = base + 5.dp.toPx()
                        drawLine(if (i == selected) c.accent else c.rule, Offset(left, y), Offset(right, y), (if (i == selected) 1.5f else 1f).dp.toPx())
                    }
                }
            },
    )
}

/** Footnote-style card: rule label in small caps, the explanation in serif. */
@Composable
fun FootnoteCard(m: AppModel, onClose: (() -> Unit)? = null) {
    val c = Folio.colors
    val r = m.result
    val i = m.selectedWord ?: return
    val w = r.words.getOrNull(i) ?: return
    PaperCard(color = c.groundSoft) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SmallCaps("${w.rule.label} | ${r.guide.displayName}", Modifier.weight(1f), color = c.accent)
            if (onClose != null) GlyphButton(Icons.Outlined.Close, "Close explanation", onClose, Modifier.size(32.dp), tint = c.inkSecondary)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
            Text(w.output, style = Folio.heading, color = c.ink)
            if (w.original != w.output) Text("from “${w.original}”", style = Folio.caption, color = c.inkSecondary, modifier = Modifier.padding(bottom = 4.dp))
        }
        Text(w.explanation, style = Folio.serifBody, color = c.ink)
    }
}

/** Every word with its rule: the accessible way to browse explanations, and the tablet's right-hand pane. */
@Composable
fun WordsPanel(m: AppModel) {
    val c = Folio.colors
    val r = m.result
    if (r.words.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SmallCaps("Word by word")
        Spacer(Modifier.height(6.dp))
        for ((i, w) in r.words.withIndex()) {
            val sel = i == m.selectedWord
            Row(
                Modifier.fillMaxWidth().clip(ChipShape).background(if (sel) c.highlight else c.card)
                    .clickable(role = Role.Button) { m.selectedWord = if (sel) null else i }
                    .semantics(mergeDescendants = true) { contentDescription = "${w.output}, ${w.rule.label}. ${w.explanation}" }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(w.output, style = Folio.serifBody.copy(fontWeight = FontWeight.Medium), color = c.ink, modifier = Modifier.weight(1f))
                SmallCaps(w.rule.label, color = if (sel) c.ink else c.inkSecondary)
            }
        }
    }
}

@Composable
fun NotesBlock(m: AppModel, showAmbiguities: Boolean) {
    val c = Folio.colors
    val notes = m.result.notes
    val amb = if (showAmbiguities) m.guide.ambiguities else emptyList()
    if (notes.isEmpty() && amb.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (notes.isNotEmpty()) SmallCaps("Notes")
        for (n in notes) NoteLine(n)
        if (amb.isNotEmpty()) { SmallCaps("Where ${m.guide.displayName} is ambiguous", color = c.inkSecondary) }
        for (n in amb) NoteLine(n)
    }
}

@Composable
private fun NoteLine(text: String) {
    val c = Folio.colors
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
        Icon(Icons.Outlined.Lightbulb, contentDescription = null, tint = c.inkSecondary, modifier = Modifier.size(18.dp).padding(top = 2.dp))
        Text(text, style = Folio.caption.copy(lineHeight = Folio.caption.lineHeight), color = c.ink, modifier = Modifier.weight(1f))
    }
}

/** Work type chips, field chips and the optional audience line. Picking a work type picks its usual guide. */
@Composable
fun WorkTypeBlock(m: AppModel) {
    val c = Folio.colors
    var details by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SmallCaps("Work type")
        ChipRow {
            for (w in WorkType.entries) FolioChip(w.shortName, selected = m.workType == w, onClick = { m.chooseWorkType(if (m.workType == w) null else w) })
        }
        val w = m.workType
        if (w != null) {
            Text(w.shape, style = Folio.caption, color = c.inkSecondary)
            Row(Modifier.clickable { details = !details }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Outlined.Tune, contentDescription = null, tint = c.accent, modifier = Modifier.size(18.dp))
                Text(if (details) "Hide field and audience" else "Field and audience (optional)", style = Folio.caption.copy(fontWeight = FontWeight.Medium), color = c.accent)
                Icon(if (details) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = null, tint = c.accent, modifier = Modifier.size(18.dp))
            }
            if (details) {
                SmallCaps("Field")
                ChipRow {
                    for (f in Field.entries) FolioChip(f.displayName, selected = m.field == f, onClick = { m.chooseField(f) })
                }
                FolioField(m.audience, { m.audience = it }, "Who will read it? (for your notes)", label = "Audience", singleLine = true, imeAction = ImeAction.Done)
            }
        }
    }
}

/** "Style" row: the guide in use; opens the picker. */
@Composable
fun StyleButton(m: AppModel, onOpen: () -> Unit) {
    val c = Folio.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth().clip(ButtonShape).background(c.card).clickable(role = Role.Button, onClick = onOpen)
                .semantics(mergeDescendants = true) { contentDescription = "Style guide: ${m.guide.displayName}. Change" }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                SmallCaps("Style | ${m.guide.family.displayName}")
                Text(m.guide.displayName, style = Folio.serifRow, color = c.ink)
            }
            if (m.guideOverridden) SmallCaps("Your choice", color = c.accent)
            Icon(Icons.Outlined.UnfoldMore, contentDescription = null, tint = c.inkSecondary)
        }
        val locked = m.lockedSuggestion
        if (locked != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Lock, contentDescription = null, tint = c.oxblood, modifier = Modifier.size(16.dp))
                Text("${locked.displayName} is the usual guide here and is part of Pro; ${m.guide.displayName} is used meanwhile.",
                    style = Folio.caption, color = c.inkSecondary, modifier = Modifier.weight(1f))
                FolioButton("Unlock", { m.askPro(Features.Feature.ALL_GUIDES) }, kind = ButtonKind.Quiet, compact = true)
            }
        }
    }
}

/** The manuscript title page: the draft and its result on one paper sheet. */
@Composable
fun PaperSheet(m: AppModel, tablet: Boolean, showFootnote: Boolean) {
    val c = Folio.colors
    val ctx = LocalContext.current
    val r = m.result
    PaperCard(padding = if (tablet) 28.dp else 20.dp) {
        SmallCaps("Your title")
        FolioField(m.input, { m.updateInput(it) }, "Type or paste a title", style = Folio.editor, imeAction = ImeAction.Done,
            onDone = { m.record() }, underline = false)
        Hairline()
        Row(verticalAlignment = Alignment.CenterVertically) {
            SmallCaps("${r.guide.displayName} | ${r.words.size} ${if (r.words.size == 1) "word" else "words"}", Modifier.weight(1f))
        }
        if (r.text.isEmpty()) {
            Text("Your title appears here, cased by the book.", style = Folio.resultTitle(tablet).copy(fontWeight = FontWeight.Normal), color = c.inkSecondary.copy(alpha = 0.55f))
        } else {
            ResultTitle(r, m.selectedWord, { m.selectedWord = it }, Folio.resultTitle(tablet))
            Text("Tap a word to see why it is cased that way.", style = Folio.caption, color = c.inkSecondary)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FolioButton("Copy", { if (r.text.isNotEmpty()) { copyText(ctx, r.text); m.record(); m.toast = "Copied" } }, kind = ButtonKind.Primary,
                icon = Icons.Outlined.ContentCopy, enabled = r.text.isNotEmpty())
            FolioButton("Share", { m.record(); shareText(ctx, r.text) }, icon = Icons.Outlined.IosShare, enabled = r.text.isNotEmpty())
            Spacer(Modifier.weight(1f))
            val fav = m.isFavourite()
            GlyphButton(if (fav) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder, if (fav) "Remove from favourites" else "Add to favourites",
                { m.favouriteCurrent() }, tint = if (fav) c.accent else c.ink, enabled = r.text.isNotEmpty())
            GlyphButton(Icons.AutoMirrored.Outlined.ShortText, "Capitalize in place", { m.capitalizeInPlace() }, enabled = r.text.isNotEmpty() && r.text != m.input)
        }
    }
    if (showFootnote) FootnoteCard(m) { m.selectedWord = null }
}

/** Rule-based title variants: honestly labelled, three sets a day in the free tier. */
@Composable
fun VariantsCard(m: AppModel) {
    val c = Folio.colors
    val ctx = LocalContext.current
    PaperCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Outlined.AutoFixHigh, contentDescription = null, tint = c.accent, modifier = Modifier.size(22.dp))
            Column(Modifier.weight(1f)) {
                Text("Title variants", style = Folio.bodyBold, color = c.ink)
                Text("Rule-based variants, no AI", style = Folio.caption, color = c.inkSecondary)
            }
        }
        Text("A shorter version and templates for ${(m.workType ?: WorkType.RESEARCH_PAPER).displayName.lowercase()} titles, cased in ${m.guide.displayName}. Words in [brackets] are yours to fill in.",
            style = Folio.caption, color = c.inkSecondary)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FolioButton(if (m.variants.isEmpty()) "Suggest variants" else "Suggest again", { m.makeVariants() }, icon = Icons.AutoMirrored.Outlined.Subject,
                enabled = m.input.isNotBlank())
            val left = m.variantSetsLeft
            if (left != null) Text("$left of ${Features.FREE_VARIANT_SETS_PER_DAY} left today", style = Folio.caption, color = c.inkSecondary)
        }
        if (m.variants.isNotEmpty()) {
            if (m.variantsFor != m.input) Text("From an earlier draft.", style = Folio.caption, color = c.inkSecondary)
            for (v in m.variants) {
                Hairline()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).clickable { m.updateInput(v.text) }.padding(vertical = 4.dp)) {
                        SmallCaps(v.kind)
                        Text(v.text, style = Folio.serifBody.copy(fontWeight = FontWeight.Medium), color = c.ink)
                    }
                    GlyphButton(Icons.Outlined.ContentCopy, "Copy ${v.kind} variant", { copyText(ctx, v.text); m.toast = "Copied" })
                }
            }
        }
    }
}

@Composable
fun TitleScreen(m: AppModel, tablet: Boolean, wide: Boolean, openPicker: () -> Unit) {
    if (!tablet) {
        val scroll = rememberScrollState()
        androidx.compose.runtime.LaunchedEffect(m.debugScrollPct, scroll.maxValue) {
            if (m.debugScrollPct > 0 && scroll.maxValue > 0) scroll.scrollTo(scroll.maxValue * m.debugScrollPct / 100)
        }
        Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(pagePadding(false)), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            WorkTypeBlock(m)
            StyleButton(m, openPicker)
            PaperSheet(m, tablet = false, showFootnote = true)
            NotesBlock(m, showAmbiguities = false)
            VariantsCard(m)
            WordsPanel(m)
            GuideAbout(m)
            Spacer(Modifier.height(24.dp))
        }
        return
    }
    // Tablet: style list beside the editor (from 840 dp); on wide screens the explanations sit beside the result.
    val expanded = isExpanded()
    Row(Modifier.fillMaxSize()) {
        if (expanded) {
            Column(Modifier.width(if (wide) 340.dp else 300.dp).fillMaxHeight().background(Folio.colors.groundSoft)) {
                StyleList(m, PickerTargetTitle, onPicked = {}, modifier = Modifier.fillMaxSize(), header = {
                    Column {
                        SmallCaps("Style guide")
                        Text(m.guide.displayName, style = Folio.heading, color = Folio.colors.ink)
                    }
                })
            }
            Box(Modifier.width(1.dp).fillMaxHeight().background(Folio.colors.rule))
        }
        Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(pagePadding(true)),
            verticalArrangement = Arrangement.spacedBy(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            ReadingColumn {
                WorkTypeBlock(m)
                if (!expanded) StyleButton(m, openPicker) else if (m.lockedSuggestion != null) StyleButton(m, openPicker)
                PaperSheet(m, tablet = true, showFootnote = !wide)
                if (!wide) { NotesBlock(m, showAmbiguities = false); WordsPanel(m); GuideAbout(m) }
                VariantsCard(m)
                Spacer(Modifier.height(24.dp))
            }
        }
        if (wide) {
            Box(Modifier.width(1.dp).fillMaxHeight().background(Folio.colors.rule))
            Column(Modifier.width(360.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                if (m.selectedWord != null) FootnoteCard(m) { m.selectedWord = null }
                else PaperCard(color = Folio.colors.groundSoft) {
                    SmallCaps("Explanations")
                    Text("Tap any word of the result to see the rule that cased it.", style = Folio.serifBody, color = Folio.colors.ink)
                }
                WordsPanel(m)
                NotesBlock(m, showAmbiguities = true)
            }
        }
    }
}

val PickerTargetTitle = AppModel.PickerTarget.TITLE

/** Collapsible "About this guide": the summary and where the guide is ambiguous. */
@Composable
fun GuideAbout(m: AppModel) {
    val c = Folio.colors
    var open by rememberSaveable { mutableStateOf(false) }
    PaperCard(color = c.groundSoft) {
        Row(Modifier.fillMaxWidth().clickable { open = !open }, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                SmallCaps("About this guide")
                Text(m.guide.displayName, style = Folio.serifRow, color = c.ink)
            }
            Icon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = if (open) "Collapse" else "Expand", tint = c.inkSecondary)
        }
        if (open) {
            Text(m.guide.summary, style = Folio.serifBody, color = c.ink)
            for (n in m.guide.ambiguities) NoteLine(n)
        }
    }
}
