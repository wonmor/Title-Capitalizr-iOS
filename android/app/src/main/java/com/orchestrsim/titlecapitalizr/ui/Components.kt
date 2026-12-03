package com.orchestrsim.titlecapitalizr.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.orchestrsim.titlecapitalizr.R
import java.io.File

val CardShape = RoundedCornerShape(12.dp)
val ButtonShape = RoundedCornerShape(10.dp)
val ChipShape = RoundedCornerShape(8.dp)

/** Width classes: phone single column below 600 dp; a rail from 600; the style list beside the editor from 840;
 *  the explanations beside the result from 1200. */
@Composable fun isTablet(): Boolean = LocalConfiguration.current.screenWidthDp >= 600
@Composable fun isExpanded(): Boolean = LocalConfiguration.current.screenWidthDp >= 840
@Composable fun isWide(): Boolean = LocalConfiguration.current.screenWidthDp >= 1200

/** The paper sheet: card colour, 12 dp corners, 1 px rule border, no shadow. */
@Composable
fun PaperCard(modifier: Modifier = Modifier, padding: Dp = 20.dp, color: Color? = null, content: @Composable ColumnScope.() -> Unit) {
    val c = Folio.colors
    Column(
        modifier.fillMaxWidth().clip(CardShape).background(color ?: c.card).border(1.dp, c.rule, CardShape).padding(padding),
        verticalArrangement = Arrangement.spacedBy(12.dp), content = content,
    )
}

@Composable
fun SmallCaps(text: String, modifier: Modifier = Modifier, color: Color? = null) {
    Text(text.uppercase(), modifier = modifier, style = Folio.smallCaps, color = color ?: Folio.colors.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
fun Hairline(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(Folio.colors.rule))
}

enum class ButtonKind { Primary, Secondary, Quiet, Pro }

@Composable
fun FolioButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, kind: ButtonKind = ButtonKind.Secondary,
                icon: ImageVector? = null, enabled: Boolean = true, compact: Boolean = false) {
    val c = Folio.colors
    val (bg, fg, border) = when (kind) {
        ButtonKind.Primary -> Triple(c.accent, c.onAccent, null)
        ButtonKind.Pro -> Triple(c.oxblood, c.onAccent, null)
        ButtonKind.Secondary -> Triple(Color.Transparent, c.ink, c.rule)
        ButtonKind.Quiet -> Triple(Color.Transparent, c.accent, null)
    }
    Row(
        modifier.heightIn(min = if (compact) 36.dp else 44.dp).clip(ButtonShape).background(bg)
            .then(if (border != null) Modifier.border(1.dp, border, ButtonShape) else Modifier)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = if (kind == ButtonKind.Quiet) 8.dp else 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        val tint = if (enabled) fg else fg.copy(alpha = 0.4f)
        if (icon != null) Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Text(text, style = Folio.button, color = tint, maxLines = 1)
    }
}

/** Rounded-rectangle chip (8 dp), selected = accent fill. Locked chips show a lock glyph. */
@Composable
fun FolioChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, locked: Boolean = false,
              icon: ImageVector? = null) {
    val c = Folio.colors
    Row(
        modifier.heightIn(min = 36.dp).clip(ChipShape).background(if (selected) c.accent else c.card)
            .border(1.dp, if (selected) c.accent else c.rule, ChipShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = text + (if (selected) ", selected" else "") + (if (locked) ", Pro" else "") }
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val fg = if (selected) c.onAccent else c.ink
        if (icon != null) Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
        Text(text, style = Folio.caption.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium), color = fg, maxLines = 1)
        if (locked) Icon(Icons.Outlined.Lock, contentDescription = null, tint = if (selected) c.onAccent else c.oxblood, modifier = Modifier.size(14.dp))
    }
}

@Composable
fun ChipRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically, content = content)
}

@Composable
fun GlyphButton(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color? = null, enabled: Boolean = true) {
    Box(
        modifier.size(44.dp).clip(ButtonShape).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = (tint ?: Folio.colors.ink).copy(alpha = if (enabled) 1f else 0.35f), modifier = Modifier.size(22.dp))
    }
}

/** A quiet text field on a paper sheet: no box, a hairline under it. */
@Composable
fun FolioField(value: String, onValueChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier,
               style: TextStyle = Folio.body, singleLine: Boolean = false, minLines: Int = 1,
               imeAction: ImeAction = ImeAction.Default, onDone: (() -> Unit)? = null, underline: Boolean = true,
               capitalization: KeyboardCapitalization = KeyboardCapitalization.None, label: String? = null) {
    val c = Folio.colors
    Column(modifier) {
        if (label != null) { SmallCaps(label); Spacer(Modifier.height(4.dp)) }
        BasicTextField(
            value = value, onValueChange = onValueChange, singleLine = singleLine, minLines = minLines,
            textStyle = style.copy(color = c.ink), cursorBrush = SolidColor(c.accent),
            keyboardOptions = KeyboardOptions(imeAction = imeAction, capitalization = capitalization),
            keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }, onSearch = { onDone?.invoke() }),
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label ?: placeholder }
                .then(if (underline) Modifier.drawBehind {
                    drawLine(c.rule, Offset(0f, size.height + 6.dp.toPx()), Offset(size.width, size.height + 6.dp.toPx()), 1.dp.toPx())
                } else Modifier),
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) Text(placeholder, style = style, color = c.inkSecondary.copy(alpha = 0.7f))
                    inner()
                }
            },
        )
        if (underline) Spacer(Modifier.height(8.dp))
    }
}

@Composable
fun BrandIcon(size: Dp = 28.dp) {
    Image(painterResource(R.drawable.brand_icon), contentDescription = null, modifier = Modifier.size(size).clip(RoundedCornerShape(size * 0.22f)))
}

@Composable
fun LockedNote(text: String, action: String, onClick: () -> Unit) {
    val c = Folio.colors
    PaperCard(color = c.groundSoft) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Outlined.Lock, contentDescription = null, tint = c.oxblood, modifier = Modifier.size(20.dp).padding(top = 2.dp))
            Text(text, style = Folio.body, color = c.ink, modifier = Modifier.weight(1f))
        }
        FolioButton(action, onClick, kind = ButtonKind.Pro)
    }
}

/** Page header: small-caps kicker over a serif display title. */
@Composable
fun PageHeader(kicker: String, title: String, subtitle: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SmallCaps(kicker)
        Text(title, style = Folio.display, color = Folio.colors.ink)
        if (subtitle != null) Text(subtitle, style = Folio.body, color = Folio.colors.inkSecondary)
    }
}

@Composable
fun ReadingColumn(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.widthIn(max = 760.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp), content = content)
}

fun pagePadding(tablet: Boolean) = PaddingValues(horizontal = if (tablet) 32.dp else 20.dp, vertical = 20.dp)

// ------------------------------------------------------------------ platform helpers

fun copyText(context: Context, text: String, label: String = "Title") {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

fun shareText(context: Context, text: String) {
    val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(i, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

/** Writes [text] to the cache and shares it as a .txt or .md file through the FileProvider. */
fun shareFile(context: Context, name: String, text: String) {
    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
    dir.listFiles()?.forEach { it.delete() }
    val f = File(dir, name)
    f.writeText(text)
    val uri = FileProvider.getUriForFile(context, context.packageName + ".files", f)
    val mime = if (name.endsWith(".md")) "text/markdown" else "text/plain"
    val i = Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri).putExtra(Intent.EXTRA_SUBJECT, name)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(i, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

fun openUrl(context: Context, url: String) {
    try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: ActivityNotFoundException) {}
}

fun emailSupport(context: Context) {
    val i = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:john@orchestrsim.com")).putExtra(Intent.EXTRA_SUBJECT, "Title Capitalizr for Android")
    try { context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: ActivityNotFoundException) {}
}

const val PRIVACY_URL = "https://www.orchaerospace.com/titlecapitalizr/privacy"
const val SUPPORT_URL = "https://www.orchaerospace.com/titlecapitalizr/support"
const val CONTACT_EMAIL = "john@orchestrsim.com"

