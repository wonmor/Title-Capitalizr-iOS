package com.orchestrsim.titlecapitalizr

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Done
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.orchestrsim.titlecapitalizr.billing.Features
import com.orchestrsim.titlecapitalizr.ui.BrandIcon
import com.orchestrsim.titlecapitalizr.ui.ButtonKind
import com.orchestrsim.titlecapitalizr.ui.CardShape
import com.orchestrsim.titlecapitalizr.ui.ChipRow
import com.orchestrsim.titlecapitalizr.ui.Folio
import com.orchestrsim.titlecapitalizr.ui.FolioButton
import com.orchestrsim.titlecapitalizr.ui.FolioChip
import com.orchestrsim.titlecapitalizr.ui.FolioTheme
import com.orchestrsim.titlecapitalizr.ui.SmallCaps
import com.orchestrsim.titlecapitalizr.ui.copyText
import com.orchestrsim.titlecase.BatchConverter
import com.orchestrsim.titlecase.BatchOptions
import com.orchestrsim.titlecase.StyleGuide
import com.orchestrsim.titlecase.TitleCaseEngine

/**
 * "Title Case" in the text selection menu of any app. Editable text: Replace puts the result back in place. Read-only
 * text: copy it or open it in the app. Free: APA 7 and MLA 9; Pro: every guide (the default guide comes first).
 */
class ProcessTextActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val text = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString().orEmpty()
        val readOnly = intent.getBooleanExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, false)
        val m = app.model
        m.pro.start()
        setContent {
            FolioTheme(m.theme) {
                val c = Folio.colors
                val pro = m.pro.ui.isPro
                var guide by remember { mutableStateOf(Features.effectiveGuide(m.defaultGuide, pro)) }
                val dict = m.activeDictionary
                val multiLine = text.trim().contains('\n')
                val out = remember(guide, text, pro) {
                    if (multiLine) BatchConverter.convert(text, BatchOptions()) { TitleCaseEngine.apply(it, guide, dict) }
                    else TitleCaseEngine.apply(text, guide, dict).let { r -> if (r.isEmpty()) r else text.takeWhile { it.isWhitespace() } + r + text.takeLastWhile { it.isWhitespace() } }
                }
                val guides = listOf(guide) + (if (pro) StyleGuide.pickerOrder else StyleGuide.pickerOrder.filter { it.isFree }).filter { it != guide }
                Column(
                    Modifier.widthIn(min = 300.dp, max = 520.dp).fillMaxWidth().clip(CardShape).background(c.card).border(1.dp, c.rule, CardShape)
                        .verticalScroll(rememberScrollState()).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BrandIcon(28.dp)
                        SmallCaps("Title Case | ${guide.displayName}", Modifier.weight(1f))
                    }
                    Text(if (out.isBlank()) "Select some text first." else out.trim(), style = Folio.resultTitle(false).copy(fontSize = Folio.editor.fontSize, lineHeight = Folio.editor.lineHeight),
                        color = c.ink, modifier = Modifier.heightIn(min = 40.dp))
                    ChipRow { for (g in guides) FolioChip(g.shortName, selected = g == guide, onClick = { guide = g }) }
                    if (!pro) Text("Every other guide in this menu comes with Pro.", style = Folio.caption, color = c.inkSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!readOnly) FolioButton("Replace", {
                            setResult(RESULT_OK, Intent().putExtra(Intent.EXTRA_PROCESS_TEXT, out)); finish()
                        }, kind = ButtonKind.Primary, icon = Icons.Outlined.Done, enabled = out.isNotBlank())
                        FolioButton("Copy", { copyText(this@ProcessTextActivity, out.trim()); finish() },
                            kind = if (readOnly) ButtonKind.Primary else ButtonKind.Secondary, icon = Icons.Outlined.ContentCopy, enabled = out.isNotBlank())
                        Spacer(Modifier.weight(1f))
                        FolioButton("Open", {
                            startActivity(Intent(this@ProcessTextActivity, MainActivity::class.java)
                                .putExtra(MainActivity.EXTRA_TEXT, text.trim()).putExtra(MainActivity.EXTRA_OPEN, Section.TITLE.name)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            finish()
                        }, kind = ButtonKind.Quiet, icon = Icons.AutoMirrored.Outlined.OpenInNew)
                    }
                }
            }
        }
    }
}
