package com.orchestrsim.titlecapitalizr

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.orchestrsim.titlecapitalizr.ui.AppShell
import com.orchestrsim.titlecapitalizr.ui.Folio
import com.orchestrsim.titlecapitalizr.ui.FolioTheme
import com.orchestrsim.titlecapitalizr.ui.ShellActions
import com.orchestrsim.titlecapitalizr.ui.ThemeChoice
import com.orchestrsim.titlecase.BatchMode
import com.orchestrsim.titlecase.StyleGuide

class MainActivity : ComponentActivity() {
    private val model by lazy { app.model }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handle(intent)
        setContent {
            FolioTheme(model.theme) {
                val dark = Folio.colors.isDark
                LaunchedEffect(dark) {
                    val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                }
                var pending by remember { mutableStateOf<String?>(null) }
                val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
                    val text = pending
                    if (uri != null && text != null) runCatching {
                        contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
                        model.toast = "Saved"
                    }.onFailure { model.toast = "Couldn't save the file" }
                    pending = null
                }
                AppShell(model, ShellActions(
                    onBuy = { row -> model.pro.buy(this@MainActivity, row) },
                    saveFile = { name, text -> pending = text; saver.launch(name) },
                ))
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    override fun onResume() {
        super.onResume()
        model.pro.start()
    }

    override fun onPause() {
        super.onPause()
        model.save()
    }

    private fun handle(intent: Intent?) {
        intent ?: return
        if (intent.action == Intent.ACTION_SEND && intent.type?.startsWith("text/") == true) {
            intent.getStringExtra(Intent.EXTRA_TEXT)?.takeIf { it.isNotBlank() }?.let { model.receive(it) }
        }
        intent.getStringExtra(EXTRA_OPEN)?.let { s -> Section.entries.firstOrNull { it.name == s }?.let { model.section = it } }
        intent.getStringExtra(EXTRA_TEXT)?.let { model.updateInput(it) }
        if (BuildConfig.DEBUG) debugExtras(intent)
    }

    /**
     * Debug builds only: seeded demo content and screen selection for store screenshots, e.g.
     * `am start -n <pkg>/.MainActivity -e demo 1 -e pro 1 -e screen COMPARE -e theme LIGHT`.
     */
    private fun debugExtras(i: Intent) {
        val m = model
        if (i.getStringExtra("clean") == "1") {
            // Store screenshots: no status bar or navigation bar in the capture.
            val c = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
            c.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            c.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        }
        if (i.getStringExtra("pro") != null) m.pro.setDebugOverride(i.getStringExtra("pro") == "1")
        if (i.getStringExtra("demo") == "1") m.seedDemo()
        i.getStringExtra("theme")?.let { t -> ThemeChoice.entries.firstOrNull { it.name == t }?.let { m.chooseTheme(it) } }
        i.getStringExtra("input")?.let { m.updateInput(it) }
        i.getStringExtra("guide")?.let { g -> StyleGuide.of(g)?.let { m.pickGuide(it) } }
        i.getStringExtra("mode")?.let { md -> BatchMode.of(md)?.let { m.batchMode = it } }
        i.getStringExtra("batch")?.let { m.batchText = it.replace("\\n", "\n") }
        i.getStringExtra("tools")?.let { m.toolsText = it }
        i.getStringExtra("tool")?.let { t -> com.orchestrsim.titlecase.TextTool.of(t)?.let { m.runTool(it) } }
        i.getStringExtra("library")?.let { t -> LibraryTab.entries.firstOrNull { it.name == t }?.let { m.libraryTab = it } }
        m.showPaywall = false
        m.stylePickerFor = null
        when (val s = i.getStringExtra("screen")) {
            null -> {}
            "PAYWALL" -> { m.section = Section.TITLE; m.askPro(null) }
            "STYLES" -> { m.section = Section.TITLE; m.stylePickerFor = AppModel.PickerTarget.TITLE }
            "VARIANTS" -> { m.section = Section.TITLE; m.makeVariants() }
            else -> Section.entries.firstOrNull { it.name == s }?.let { m.section = it }
        }
        i.getStringExtra("word")?.toIntOrNull()?.let { m.selectedWord = it }
        m.debugScrollPct = i.getStringExtra("scroll")?.toIntOrNull() ?: 0
    }

    companion object {
        const val EXTRA_OPEN = "com.orchestrsim.titlecapitalizr.OPEN"
        const val EXTRA_TEXT = "com.orchestrsim.titlecapitalizr.TEXT"
    }
}
