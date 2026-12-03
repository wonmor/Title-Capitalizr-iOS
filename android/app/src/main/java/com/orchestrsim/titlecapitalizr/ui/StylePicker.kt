package com.orchestrsim.titlecapitalizr.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.orchestrsim.titlecapitalizr.AppModel
import com.orchestrsim.titlecapitalizr.billing.Features
import com.orchestrsim.titlecase.GuideFamily
import com.orchestrsim.titlecase.StyleGuide

/** Searchable style list grouped Academic / Journalism / Legal / Science and Medicine / Generic; lock glyph on Pro guides. */
@Composable
fun StyleList(m: AppModel, target: AppModel.PickerTarget, onPicked: () -> Unit, modifier: Modifier = Modifier, header: (@Composable () -> Unit)? = null) {
    val c = Folio.colors
    var query by rememberSaveable { mutableStateOf("") }
    val current = if (target == AppModel.PickerTarget.DEFAULT) m.defaultGuide else m.guide
    val groups = GuideFamily.entries.map { f -> f to StyleGuide.pickerOrder.filter { it.family == f && it.matches(query) } }.filter { it.second.isNotEmpty() }
    Column(modifier) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            header?.invoke()
            Row(Modifier.fillMaxWidth().clip(ButtonShape).background(c.card).padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Search, contentDescription = null, tint = c.inkSecondary, modifier = Modifier.size(20.dp))
                FolioField(query, { query = it }, "Search guides", singleLine = true, imeAction = ImeAction.Search, underline = false, modifier = Modifier.weight(1f))
                if (query.isNotEmpty()) GlyphButton(Icons.Outlined.Close, "Clear search", { query = "" }, Modifier.size(28.dp), tint = c.inkSecondary)
            }
        }
        LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false)) {
            for ((family, guides) in groups) {
                item(key = family.id) {
                    SmallCaps(family.displayName, Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 6.dp))
                }
                items(guides, key = { it.id }) { g ->
                    val locked = !Features.guideAllowed(g, m.isPro)
                    val sel = g == current
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp).clip(RoundedCornerShape(10.dp))
                            .background(if (sel) c.highlight.copy(alpha = if (c.isDark) 0.9f else 0.7f) else androidx.compose.ui.graphics.Color.Transparent)
                            .clickable(role = Role.Button) { if (m.pickGuide(g, target)) onPicked() }
                            .semantics(mergeDescendants = true) { contentDescription = "${g.displayName}${if (sel) ", selected" else ""}${if (locked) ", Pro" else ""}. ${g.summary}" }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(g.displayName, style = Folio.serifRow.copy(fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium), color = c.ink)
                            Text(g.summary, style = Folio.caption, color = c.inkSecondary, maxLines = 2)
                        }
                        when {
                            sel -> Icon(Icons.Outlined.Check, contentDescription = null, tint = c.accent, modifier = Modifier.size(20.dp))
                            locked -> Icon(Icons.Outlined.Lock, contentDescription = null, tint = c.oxblood, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StylePickerSheet(m: AppModel) {
    val target = m.stylePickerFor ?: return
    val c = Folio.colors
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = { m.stylePickerFor = null }, sheetState = state, dragHandle = null,
        containerColor = c.ground, shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
    ) {
        StyleList(m, target, onPicked = { m.stylePickerFor = null }, modifier = Modifier.fillMaxWidth().fillMaxHeight(0.92f), header = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    SmallCaps(if (target == AppModel.PickerTarget.DEFAULT) "Default style guide" else "Style guide")
                    Text("19 guides", style = Folio.heading, color = c.ink)
                }
                GlyphButton(Icons.Outlined.Close, "Close", { m.stylePickerFor = null })
            }
        })
    }
}
