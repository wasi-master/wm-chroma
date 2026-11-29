package com.wasimaster.wmchroma.web

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.window.ComposeViewport
import androidx.navigation.ExperimentalBrowserHistoryApi
import androidx.navigation.bindToBrowserNavigation
import com.wasimaster.wmchroma.Inbound
import com.wasimaster.wmchroma.PickedFile
import com.wasimaster.wmchroma.Wiring
import com.wasimaster.wmchroma.ui.AppRoot
import com.wasimaster.wmchroma.ui.kit.LocalSystemAnimationsOff
import kotlinx.browser.document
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
            Wiring.start(WebPlatform())
            bridgeSetHandlers(
                file = { name, _, latin1 -> Inbound.file(PickedFile(name, latin1ToBytes(latin1))) },
                externalChange = { Wiring.store.reread() },
            )
            val container = document.getElementById("app") ?: document.body ?: error("The page has no body")
            val still = prefersReducedMotion()
            ComposeViewport(container) {
                CompositionLocalProvider(LocalSystemAnimationsOff provides still) {
                    AppRoot(onNav = { nav -> nav.bindToBrowserNavigation() })
                }
            }
            bridgeBooted()
        } catch (t: Throwable) {
            println("WM Chroma could not start: $t")
            bridgeBootFailed(t.message ?: t.toString())
        }
    }
}
