package com.orchestrsim.titlecapitalizr.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Handyman
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orchestrsim.titlecapitalizr.AppModel
import com.orchestrsim.titlecapitalizr.Section
import com.orchestrsim.titlecapitalizr.billing.PlanRow
import kotlinx.coroutines.delay

fun Section.icon(): ImageVector = when (this) {
    Section.TITLE -> Icons.Outlined.TextFields
    Section.COMPARE -> Icons.AutoMirrored.Outlined.CompareArrows
    Section.BATCH -> Icons.Outlined.Description
    Section.TOOLS -> Icons.Outlined.Handyman
    Section.LIBRARY -> Icons.Outlined.History
    Section.SETTINGS -> Icons.Outlined.Settings
}

class ShellActions(val onBuy: (PlanRow) -> Unit, val saveFile: (String, String) -> Unit)

@Composable
fun AppShell(m: AppModel, actions: ShellActions) {
    val c = Folio.colors
    val ctx = LocalContext.current
    val tablet = isTablet()
    val wide = isWide()
    val focus = remember { FocusRequester() }
    val openPicker = { m.stylePickerFor = AppModel.PickerTarget.TITLE }

    BackHandler(enabled = m.showPaywall || m.section != Section.TITLE) {
        if (m.showPaywall) m.showPaywall = false else m.section = Section.TITLE
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    LaunchedEffect(m.toast) { if (m.toast != null) { delay(1600); m.toast = null } }

    Box(
        Modifier.fillMaxSize().background(c.ground)
            .focusRequester(focus).focusable()
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown || !e.isCtrlPressed) return@onPreviewKeyEvent false
                when {
                    e.key == Key.Enter || e.key == Key.NumPadEnter -> { m.section = Section.TITLE; m.capitalizeInPlace(); true }
                    e.isShiftPressed && e.key == Key.C -> {
                        val t = m.result.text
                        if (t.isNotEmpty()) { copyText(ctx, t); m.record(); m.toast = "Copied" }
                        true
                    }
                    e.key == Key.One -> { m.section = Section.TITLE; true }
                    e.key == Key.Two -> { m.section = Section.COMPARE; true }
                    e.key == Key.Three -> { m.section = Section.BATCH; true }
                    e.key == Key.Four -> { m.section = Section.TOOLS; true }
                    e.key == Key.Comma -> { m.section = Section.SETTINGS; true }
                    else -> false
                }
            },
    ) {
        if (tablet) {
            Row(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars).imePadding()) {
                Rail(m)
                Box(Modifier.width(1.dp).fillMaxHeight().background(c.rule))
                Box(Modifier.weight(1f).fillMaxHeight()) { Content(m, true, wide, openPicker, actions) }
            }
        } else {
            Column(Modifier.fillMaxSize().imePadding()) {
                TopBar(m)
                Box(Modifier.weight(1f).fillMaxWidth()) { Content(m, false, false, openPicker, actions) }
                BottomBar(m)
            }
        }
        StylePickerSheet(m)
        AnimatedVisibility(m.showPaywall, enter = fadeIn() + slideInVertically { it / 8 }, exit = fadeOut() + slideOutVertically { it / 8 }) {
            Box(Modifier.fillMaxSize().background(c.ground).windowInsetsPadding(WindowInsets.systemBars)) {
                PaywallScreen(m.pro.ui, m.paywall, ctx.packageName, tablet, PaywallActions(
                    onBuy = actions.onBuy, onRestore = { m.pro.restore() }, onRetry = { m.pro.retry() },
                    onClose = { m.showPaywall = false }, onDismissMessage = { m.pro.dismissMessage() }))
            }
        }
        m.toast?.let { t ->
            Box(Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.navigationBars).padding(bottom = if (tablet) 24.dp else 84.dp)) {
                Text(t, style = Folio.button, color = c.onAccent, modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(c.ink).padding(horizontal = 16.dp, vertical = 10.dp))
            }
        }
    }
}

@Composable
private fun Content(m: AppModel, tablet: Boolean, wide: Boolean, openPicker: () -> Unit, actions: ShellActions) {
    when (m.section) {
        Section.TITLE -> TitleScreen(m, tablet, wide, openPicker)
        Section.COMPARE -> CompareScreen(m, tablet)
        Section.BATCH -> BatchScreen(m, tablet, openPicker = { m.stylePickerFor = AppModel.PickerTarget.BATCH }, saveFile = actions.saveFile)
        Section.TOOLS -> ToolsScreen(m, tablet)
        Section.LIBRARY -> LibraryScreen(m, tablet)
        Section.SETTINGS -> SettingsScreen(m, tablet)
    }
}

@Composable
private fun TopBar(m: AppModel) {
    val c = Folio.colors
    Column(Modifier.fillMaxWidth().background(c.ground).windowInsetsPadding(WindowInsets.statusBars)) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BrandIcon(28.dp)
            Text("Title Capitalizr", style = Folio.heading.copy(fontSize = 21.sp), color = c.ink, modifier = Modifier.weight(1f))
            if (!m.isPro) GlyphButton(Icons.Outlined.WorkspacePremium, "Title Capitalizr Pro", { m.askPro(null) }, tint = c.oxblood)
            GlyphButton(Icons.Outlined.Settings, "Settings", { m.section = Section.SETTINGS }, tint = if (m.section == Section.SETTINGS) c.accent else c.ink)
        }
        Hairline()
    }
}

@Composable
private fun BottomBar(m: AppModel) {
    val c = Folio.colors
    Column(Modifier.fillMaxWidth().background(c.ground).windowInsetsPadding(WindowInsets.navigationBars)) {
        Hairline()
        Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
            for (s in listOf(Section.TITLE, Section.COMPARE, Section.BATCH, Section.TOOLS, Section.LIBRARY)) {
                NavItem(s, m.section == s, Modifier.weight(1f)) { m.section = s }
            }
        }
    }
}

@Composable
private fun NavItem(s: Section, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = Folio.colors
    Column(
        modifier.fillMaxHeight().clickable(role = Role.Tab, onClick = onClick).semantics { this.selected = selected; contentDescription = s.label },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(s.icon(), contentDescription = null, tint = if (selected) c.accent else c.inkSecondary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(3.dp))
        Text(s.label, style = Folio.caption.copy(fontSize = 12.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
            color = if (selected) c.accent else c.inkSecondary)
        Spacer(Modifier.height(3.dp))
        Box(Modifier.width(20.dp).height(2.dp).background(if (selected) c.accent else androidx.compose.ui.graphics.Color.Transparent))
    }
}

@Composable
private fun Rail(m: AppModel) {
    val c = Folio.colors
    // Phones in landscape are wide but short: smaller items, no brand mark.
    val short = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 620
    val itemH = if (short) 50.dp else 68.dp
    Column(Modifier.width(96.dp).fillMaxHeight().background(c.groundSoft).padding(vertical = if (short) 4.dp else 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (short) 0.dp else 6.dp)) {
        if (!short) { BrandIcon(40.dp); Spacer(Modifier.height(18.dp)) }
        for (s in listOf(Section.TITLE, Section.COMPARE, Section.BATCH, Section.TOOLS, Section.LIBRARY)) {
            NavItem(s, m.section == s, Modifier.fillMaxWidth().height(itemH)) { m.section = s }
        }
        Spacer(Modifier.weight(1f))
        if (!m.isPro) NavProItem(itemH) { m.askPro(null) }
        NavItem(Section.SETTINGS, m.section == Section.SETTINGS, Modifier.fillMaxWidth().height(itemH)) { m.section = Section.SETTINGS }
    }
}

@Composable
private fun NavProItem(height: androidx.compose.ui.unit.Dp, onClick: () -> Unit) {
    val c = Folio.colors
    Column(Modifier.fillMaxWidth().height(height).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = "Title Capitalizr Pro" },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Outlined.WorkspacePremium, contentDescription = null, tint = c.oxblood, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(3.dp))
        Text("Pro", style = Folio.caption.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold), color = c.oxblood)
        Spacer(Modifier.height(5.dp))
    }
}
