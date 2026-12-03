package com.orchestrsim.titlecapitalizr.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.orchestrsim.titlecapitalizr.AppModel
import com.orchestrsim.titlecapitalizr.BuildConfig
import com.orchestrsim.titlecapitalizr.HistoryItem
import com.orchestrsim.titlecapitalizr.LibraryTab
import com.orchestrsim.titlecapitalizr.billing.Features
import com.orchestrsim.titlecapitalizr.billing.PlanRow
import com.orchestrsim.titlecapitalizr.billing.ProGate
import com.orchestrsim.titlecapitalizr.billing.ProLoad
import com.orchestrsim.titlecapitalizr.billing.ProUi
import java.text.DateFormat
import java.util.Date

// ------------------------------------------------------------------ Library

@Composable
fun LibraryScreen(m: AppModel, tablet: Boolean) {
    val c = Folio.colors
    val ctx = LocalContext.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(pagePadding(tablet)), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        PageHeader("Library", when (m.libraryTab) { LibraryTab.HISTORY -> "Recent titles"; LibraryTab.FAVOURITES -> "Favourites"; LibraryTab.DICTIONARY -> "Your dictionary" })
        ChipRow { for (t in LibraryTab.entries) FolioChip(t.label, selected = m.libraryTab == t, onClick = { m.libraryTab = t }, locked = t == LibraryTab.DICTIONARY && !m.isPro) }
        when (m.libraryTab) {
            LibraryTab.HISTORY, LibraryTab.FAVOURITES -> {
                val items = if (m.libraryTab == LibraryTab.FAVOURITES) m.history.filter { it.favourite } else m.history
                if (items.isEmpty()) {
                    PaperCard(color = c.groundSoft) {
                        Icon(if (m.libraryTab == LibraryTab.FAVOURITES) Icons.Outlined.BookmarkBorder else Icons.Outlined.History, contentDescription = null, tint = c.inkSecondary)
                        Text(if (m.libraryTab == LibraryTab.FAVOURITES) "Titles you bookmark appear here." else "Titles you copy, share or save appear here. History stays on this device.",
                            style = Folio.serifBody, color = c.ink)
                    }
                } else {
                    val cols = if (tablet) 2 else 1
                    for (row in items.chunked(cols)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            for (it in row) HistoryCard(m, it, Modifier.weight(1f), onCopy = { copyText(ctx, it.output); m.toast = "Copied" })
                            if (row.size < cols) Spacer(Modifier.weight(1f))
                        }
                    }
                    if (m.libraryTab == LibraryTab.HISTORY) FolioButton("Clear history (keeps favourites)", { m.clearHistory() }, kind = ButtonKind.Quiet, icon = Icons.Outlined.DeleteOutline)
                }
            }
            LibraryTab.DICTIONARY -> DictionaryPanel(m)
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun HistoryCard(m: AppModel, item: HistoryItem, modifier: Modifier, onCopy: () -> Unit) {
    val c = Folio.colors
    PaperCard(modifier.clickable { m.open(item) }, padding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SmallCaps("${item.guide.displayName} | ${DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(item.time))}", Modifier.weight(1f))
            GlyphButton(if (item.favourite) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder, if (item.favourite) "Remove from favourites" else "Add to favourites",
                { m.toggleFavourite(item) }, Modifier.size(36.dp), tint = if (item.favourite) c.accent else c.inkSecondary)
            GlyphButton(Icons.Outlined.ContentCopy, "Copy", onCopy, Modifier.size(36.dp), tint = c.inkSecondary)
            GlyphButton(Icons.Outlined.DeleteOutline, "Delete", { m.deleteHistory(item) }, Modifier.size(36.dp), tint = c.inkSecondary)
        }
        Text(item.output, style = Folio.serifRow, color = c.ink)
        if (item.input != item.output) Text(item.input, style = Folio.caption, color = c.inkSecondary, maxLines = 2)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DictionaryPanel(m: AppModel) {
    val c = Folio.colors
    var draft by rememberSaveable { mutableStateOf("") }
    PaperCard {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
            Icon(Icons.Outlined.Spellcheck, contentDescription = null, tint = c.accent)
            Text("Words whose exact spelling every guide keeps: names, brands and acronyms such as fMRI, McKinsey or LaTeX. Sentence-case guides need names here to keep them capitalized.",
                style = Folio.caption, color = c.inkSecondary, modifier = Modifier.weight(1f))
        }
        if (!m.isPro) {
            LockedNote("The custom dictionary is part of Pro.", "Unlock the dictionary") { m.askPro(Features.Feature.DICTIONARY) }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FolioField(draft, { draft = it }, "Add words, separated by commas", singleLine = true, imeAction = ImeAction.Done,
                    onDone = { if (draft.isNotBlank()) { val n = m.addWords(draft); draft = ""; m.toast = "$n added" } }, modifier = Modifier.weight(1f))
                FolioButton("Add", { if (draft.isNotBlank()) { val n = m.addWords(draft); draft = ""; m.toast = "$n added" } }, kind = ButtonKind.Primary, compact = true)
            }
        }
    }
    if (m.dictionary.isNotEmpty()) {
        SmallCaps("${m.dictionary.size} ${if (m.dictionary.size == 1) "word" else "words"}")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (w in m.dictionary) {
                Row(Modifier.clip(ChipShape).background(c.card).border(1.dp, c.rule, ChipShape).padding(start = 12.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(w, style = Folio.serifBody, color = c.ink)
                    GlyphButton(Icons.Outlined.Close, "Remove $w", { m.removeWord(w) }, Modifier.size(34.dp), tint = c.inkSecondary)
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Settings

@Composable
fun SettingsScreen(m: AppModel, tablet: Boolean) {
    val c = Folio.colors
    val ctx = LocalContext.current
    val pro = m.pro.ui
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(pagePadding(tablet)), horizontalAlignment = Alignment.CenterHorizontally) {
        ReadingColumn {
            PageHeader("Settings", "Title Capitalizr")
            PaperCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Outlined.WorkspacePremium, contentDescription = null, tint = if (pro.isPro) c.accent else c.oxblood)
                    Column(Modifier.weight(1f)) {
                        SmallCaps("Plan")
                        Text(pro.status, style = Folio.bodyBold, color = c.ink)
                    }
                    if (!pro.isPro) FolioButton("See Pro", { m.askPro(null) }, kind = ButtonKind.Pro, compact = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FolioButton("Restore purchases", { m.pro.restore() }, icon = Icons.Outlined.Restore, compact = true, enabled = !pro.busy)
                    FolioButton("Manage", { openUrl(ctx, "https://play.google.com/store/account/subscriptions?package=${ctx.packageName}") }, kind = ButtonKind.Quiet, compact = true)
                }
                pro.message?.let { Text(it, style = Folio.caption, color = c.inkSecondary) }
            }
            PaperCard {
                SmallCaps("Default style guide")
                Row(Modifier.fillMaxWidth().clip(ButtonShape).clickable { m.stylePickerFor = AppModel.PickerTarget.DEFAULT }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(m.defaultGuide.displayName, style = Folio.serifRow, color = c.ink)
                        Text("Used for new titles and the Title Case menu in other apps.", style = Folio.caption, color = c.inkSecondary)
                    }
                    if (!Features.guideAllowed(m.defaultGuide, m.isPro)) Icon(Icons.Outlined.Lock, contentDescription = "Pro", tint = c.oxblood, modifier = Modifier.size(18.dp))
                }
            }
            PaperCard {
                SmallCaps("Appearance")
                ChipRow { for (t in ThemeChoice.entries) FolioChip(t.label, selected = m.theme == t, onClick = { m.chooseTheme(t) }) }
            }
            PaperCard {
                SmallCaps("Custom dictionary")
                Row(Modifier.fillMaxWidth().clickable { m.libraryTab = LibraryTab.DICTIONARY; m.section = com.orchestrsim.titlecapitalizr.Section.LIBRARY },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Outlined.Spellcheck, contentDescription = null, tint = c.accent)
                    Text("${m.dictionary.size} ${if (m.dictionary.size == 1) "word" else "words"} kept as written", style = Folio.body, color = c.ink, modifier = Modifier.weight(1f))
                    if (!m.isPro) Icon(Icons.Outlined.Lock, contentDescription = "Pro", tint = c.oxblood, modifier = Modifier.size(18.dp))
                }
            }
            PaperCard {
                SmallCaps("About")
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    BrandIcon(44.dp)
                    Column {
                        Text("Title Capitalizr", style = Folio.heading, color = c.ink)
                        Text("Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) | Orchestr", style = Folio.caption, color = c.inkSecondary)
                    }
                }
                Text("Titles are cased on your phone by a rule engine that explains every word: 19 style guides, from APA 7 and MLA 9 to Bluebook and NLM. Variants are rule-based templates, no AI. Nothing you type leaves the device; Google Play handles purchases.",
                    style = Folio.serifBody, color = c.ink)
                SettingsLink(Icons.Outlined.Policy, "Privacy policy") { openUrl(ctx, PRIVACY_URL) }
                SettingsLink(Icons.Outlined.SupportAgent, "Support") { openUrl(ctx, SUPPORT_URL) }
                SettingsLink(Icons.Outlined.MailOutline, CONTACT_EMAIL) { emailSupport(ctx) }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SettingsLink(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    val c = Folio.colors
    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(ButtonShape).clickable(role = Role.Button, onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, contentDescription = null, tint = c.accent, modifier = Modifier.size(20.dp))
        Text(label, style = Folio.body, color = c.ink, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, tint = c.inkSecondary, modifier = Modifier.size(18.dp))
    }
}

// ------------------------------------------------------------------ Paywall

class PaywallActions(val onBuy: (PlanRow) -> Unit, val onRestore: () -> Unit, val onRetry: () -> Unit, val onClose: () -> Unit, val onDismissMessage: () -> Unit)

/** Plans first, then the trial line, Restore, Manage, the auto-renew terms and links. Prices only from Google Play. */
@Composable
fun PaywallScreen(ui: ProUi, reason: Features.Feature?, packageName: String, tablet: Boolean, actions: PaywallActions) {
    val c = Folio.colors
    val ctx = LocalContext.current
    Box(Modifier.fillMaxSize().background(c.ground)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(pagePadding(tablet)), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = 560.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BrandIcon(40.dp)
                    Spacer(Modifier.weight(1f))
                    GlyphButton(Icons.Outlined.Close, "Close", actions.onClose)
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SmallCaps(if (ui.isPro) ui.status else (reason?.label ?: "Title Capitalizr Pro"), color = c.oxblood)
                    Text(if (ui.isPro) "Thank you" else "Every guide, every tool", style = Folio.display, color = c.ink)
                }
                // Plans first.
                when (ui.load) {
                    ProLoad.Idle, ProLoad.Loading -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Loading plans from Google Play", style = Folio.caption, color = c.inkSecondary)
                        LinearProgressIndicator(Modifier.fillMaxWidth().height(1.dp), color = c.accent, trackColor = c.rule)
                    }
                    ProLoad.Unavailable -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Plans can't be loaded right now. Check your connection and that Google Play is signed in.", style = Folio.body, color = c.inkSecondary)
                        FolioButton("Try again", actions.onRetry, icon = Icons.Outlined.Refresh)
                    }
                    ProLoad.Ready -> ui.rows.forEach { PlanCard(it, isPro = ui.isPro, enabled = !ui.busy) { actions.onBuy(it) } }
                }
                ui.message?.let { msg ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                        Icon(Icons.Outlined.Info, contentDescription = null, tint = c.accent, modifier = Modifier.padding(top = 2.dp).size(20.dp))
                        Text(msg, style = Folio.body, color = c.ink, modifier = Modifier.weight(1f))
                        GlyphButton(Icons.Outlined.Close, "Dismiss", actions.onDismissMessage, Modifier.size(32.dp))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FolioButton("Restore purchases", actions.onRestore, icon = Icons.Outlined.Restore, enabled = !ui.busy)
                    FolioButton("Manage subscription", { openUrl(ctx, "https://play.google.com/store/account/subscriptions?package=$packageName") }, kind = ButtonKind.Quiet)
                }
                PaperCard {
                    SmallCaps("Pro adds")
                    for (line in listOf(
                        "All 19 style guides: Chicago 18, AP, Harvard, IEEE, AMA 11, Bluebook, ACS, NLM, Vancouver, New York Times and more",
                        "Compare one title across guides, side by side",
                        "Batch: lines, file names and CSV columns",
                        "Document mode: fix every heading of a pasted document",
                        "Custom dictionary for names, brands and acronyms",
                        "Unlimited rule-based variants and every text tool",
                        "Export results as .txt or .md, and the Title Case menu in every guide",
                    )) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                            Icon(androidx.compose.material.icons.Icons.Outlined.WorkspacePremium, contentDescription = null, tint = c.accent, modifier = Modifier.size(18.dp).padding(top = 2.dp))
                            Text(line, style = Folio.body, color = c.ink, modifier = Modifier.weight(1f))
                        }
                    }
                    Hairline()
                    Text("Free forever: APA 7 and MLA 9, history and favourites, copy and share, three variant sets a day and the basic text tools.",
                        style = Folio.caption, color = c.inkSecondary)
                }
                Text("Subscriptions renew automatically at the price shown for each period until you cancel. The yearly plan starts with a 1-week free trial for new subscribers; it turns into a paid subscription when it ends unless you cancel at least a day before. Payment is charged to your Google Play account. Manage or cancel any time in Google Play, Payments and subscriptions. Lifetime is a one-time purchase.",
                    style = Folio.caption, color = c.inkSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    FolioButton("Terms and support", { openUrl(ctx, SUPPORT_URL) }, kind = ButtonKind.Quiet, compact = true)
                    FolioButton("Privacy", { openUrl(ctx, PRIVACY_URL) }, kind = ButtonKind.Quiet, compact = true)
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun PlanCard(row: PlanRow, isPro: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val c = Folio.colors
    val best = row.basePlanId == ProGate.BASE_ANNUAL
    Row(
        Modifier.fillMaxWidth().clip(CardShape).background(c.card).border(if (best) 2.dp else 1.dp, if (best) c.accent else c.rule, CardShape)
            .clickable(enabled = enabled && !isPro, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = "${row.title}, ${row.trial?.let { "$it " } ?: ""}${row.price} ${row.period}. ${row.subtitle}" }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(row.title, style = Folio.bodyBold, color = c.ink)
                if (row.trial != null) SmallCaps("1 week free", color = c.accent)
            }
            Text(row.subtitle, style = Folio.caption, color = c.inkSecondary)
        }
        Column(horizontalAlignment = Alignment.End) {
            if (row.trial != null) Text(row.trial, style = Folio.caption, color = c.inkSecondary, textAlign = TextAlign.End)
            Text(row.price, style = Folio.serifRow.copy(fontWeight = FontWeight.SemiBold), color = c.ink)
            Text(row.period, style = Folio.caption, color = c.inkSecondary)
        }
    }
}
