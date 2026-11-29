package com.wasimaster.wmchroma.web

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.window.ComposeViewport
import androidx.navigation.ExperimentalBrowserHistoryApi
import androidx.navigation.bindToBrowserNavigation
import com.wasimaster.wmchroma.Inbound
import com.wasimaster.wmchroma.PickedFile
import com.wasimaster.wmchroma.Wiring
import com.wasimaster.wmchroma.ui.AppRoot
import com.wasimaster.wmchroma.ui.kit.LocalSystemAnimationsOff
import kotlinx.browser.document
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * The web app's entry point, run once the page has loaded its WebAssembly. index.html shows a
 * loading screen meanwhile. It stays up while this tab waits for another one to hand the palettes
 * over (wmshell.js), and goes once the app draws.
 */
@OptIn(ExperimentalBrowserHistoryApi::class)
fun main() {
    bridgeRegisterServiceWorker()
    CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
        try {
            val platform = WebPlatform()
            Wiring.start(platform)
            val symbols = platform.asset("symbols.ttf")
            bridgeSetHandlers(
                file = { name, _, latin1 -> Inbound.file(PickedFile(name, latin1ToBytes(latin1))) },
                externalChange = { Wiring.store.reread() },
            )
            val container = document.getElementById("app") ?: document.body ?: error("The page has no body")
            val still = prefersReducedMotion()
            ComposeViewport(container) {
                CompositionLocalProvider(LocalSystemAnimationsOff provides still) {
                    WithSymbols(symbols) { AppRoot(onNav = { nav -> nav.bindToBrowserNavigation() }) }
                }
            }
            bridgeBooted()
        } catch (t: Throwable) {
            println("WM Chroma could not start: $t")
            bridgeBootFailed(t.message ?: t.toString())
        }
    }
}

/**
 * Shows [content] once the symbols the built-in font lacks (web/tools/make_symbols.py) can be drawn.
 * Compose would fetch them from Google Fonts, which the content security policy refuses. Without
 * [font] the app still opens, with a box for each symbol.
 */
@Composable
private fun WithSymbols(font: ByteArray?, content: @Composable () -> Unit) {
    val fonts = LocalFontFamilyResolver.current
    var ready by remember { mutableStateOf(font == null) }
    LaunchedEffect(fonts) {
        if (font == null) return@LaunchedEffect
        try {
            fonts.preload(FontFamily(Font("WM Chroma Symbols", font)))
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            println("WM Chroma: the symbol font did not load: $t")
        }
        ready = true
    }
    if (ready) content()
}
