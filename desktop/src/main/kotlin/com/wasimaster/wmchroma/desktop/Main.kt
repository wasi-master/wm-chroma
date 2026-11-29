package com.wasimaster.wmchroma.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyShortcut
import androidx.compose.ui.window.ApplicationScope
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.MenuBar
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.wasimaster.wmchroma.Inbound
import com.wasimaster.wmchroma.Pending
import com.wasimaster.wmchroma.Wiring
import com.wasimaster.wmchroma.settings.Tab
import com.wasimaster.wmchroma.ui.AppRoot
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.runBlocking
import java.awt.Desktop
import java.awt.Dimension
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import javax.imageio.ImageIO
import javax.swing.JOptionPane
import kotlin.system.exitProcess

/** Asks the window to come to the front. */
private val front = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

/**
 * The desktop app's entry point. In order: the data folder; the single-instance check (a second
 * launch hands its arguments to the first and exits); the system's open-file and open-URL
 * events; the database and settings; then the window. Closing the window quits.
 */
fun main(args: Array<String>) {
    if (Os.current == Os.MAC) {
        System.setProperty("apple.awt.application.name", "WM Chroma")
        System.setProperty("apple.laf.useScreenMenuBar", "true")
    }
    val dataDir = try {
        DataDir.resolve()
    } catch (e: Exception) {
        fatal("WM Chroma could not make its data folder.\n\n${e.message ?: e.javaClass.simpleName}")
    }
    val instance = SingleInstance.acquire(dataDir, args.toList()) ?: exitProcess(0)
    val platform = DesktopPlatform(dataDir)
    val memory = WindowMemory(dataDir.resolve("desktop.json"))

    // Before anything slow: macOS delivers the file or link that launched the app as an event.
    installOpenHandlers(platform)
    receive(platform, args.toList())
    instance.listen { forwarded ->
        receive(platform, forwarded)
        front.tryEmit(Unit)
    }

    try {
        runBlocking { Wiring.start(platform) }
    } catch (e: Throwable) {
        instance.release()
        fatal("WM Chroma could not open its library in\n$dataDir\n\n${e.message ?: e.javaClass.simpleName}")
    }

    val ended = AtomicBoolean(false)
    val shutdown = {
        if (ended.compareAndSet(false, true)) {
            platform.close()
            instance.release()
        }
    }
    Runtime.getRuntime().addShutdownHook(Thread { shutdown() })

    application(exitProcessOnExit = false) { DesktopApp(platform, memory) }

    shutdown()
    exitProcess(0)
}

/** Takes what the app was opened with: palette files, pictures, and share links or codes. */
private fun receive(platform: DesktopPlatform, args: List<String>) {
    for (arg in args) {
        if (arg.startsWith("-") || Inbound.link(arg)) continue
        File(arg).takeIf { it.isFile }?.let { platform.read(it) }?.let { Inbound.file(it) }
    }
}

private fun installOpenHandlers(platform: DesktopPlatform) {
    if (!Desktop.isDesktopSupported()) return
    val desktop = Desktop.getDesktop()
    if (desktop.isSupported(Desktop.Action.APP_OPEN_FILE)) desktop.setOpenFileHandler { e ->
        receive(platform, e.files.map { it.path })
        front.tryEmit(Unit)
    }
    if (desktop.isSupported(Desktop.Action.APP_OPEN_URI)) desktop.setOpenURIHandler { e ->
        Inbound.link(e.uri.toString())
        front.tryEmit(Unit)
    }
    if (desktop.isSupported(Desktop.Action.APP_PREFERENCES)) desktop.setPreferencesHandler {
        Wiring.pending.value = Pending.Open("settings")
        front.tryEmit(Unit)
    }
    if (desktop.isSupported(Desktop.Action.APP_ABOUT)) desktop.setAboutHandler {
        Wiring.pending.value = Pending.Open("settings/about")
        front.tryEmit(Unit)
    }
}

@Composable
private fun ApplicationScope.DesktopApp(platform: DesktopPlatform, memory: WindowMemory) {
    val state = rememberWindowState(placement = memory.placement, position = memory.position, size = memory.size)
    val icon = remember { loadPainter("/icon/wm-chroma-256.png") }
    val close = {
        memory.remember(state)
        exitApplication()
    }
    Window(onCloseRequest = close, state = state, title = "WM Chroma", icon = icon) {
        LaunchedEffect(Unit) {
            window.minimumSize = Dimension(WindowMemory.MIN_WIDTH.toInt(), WindowMemory.MIN_HEIGHT.toInt())
            platform.window = window
            front.collect {
                state.isMinimized = false
                raise(window)
            }
        }
        LaunchedEffect(state) {
            snapshotFlow { Triple(state.placement, state.position, state.size) }
                .drop(1)
                .collectLatest {
                    delay(600)
                    memory.remember(state)
                }
        }
        AppMenuBar(close)
        AppRoot()
    }
}

/**
 * The menu bar. Shortcuts go only on items whose keys do nothing in a text field, so the fields
 * keep their own Undo, Cut and Select All.
 */
@Composable
private fun FrameWindowScope.AppMenuBar(onQuit: () -> Unit) {
    val mac = Os.current == Os.MAC
    fun keys(key: Key) = KeyShortcut(key, ctrl = !mac, meta = mac)
    fun open(route: String) { Wiring.pending.value = Pending.Open(route) }
    MenuBar {
        Menu("File", mnemonic = 'F') {
            Item("Import…", mnemonic = 'I', shortcut = keys(Key.O), onClick = { open("library/import") })
            Item("Export the tray…", mnemonic = 'E', shortcut = keys(Key.E), onClick = { open("export") })
            // macOS has Settings and Quit in the application menu.
            if (!mac) {
                Separator()
                Item("Settings", mnemonic = 'S', shortcut = keys(Key.Comma), onClick = { open("settings") })
                Item("Quit", mnemonic = 'Q', shortcut = keys(Key.Q), onClick = onQuit)
            }
        }
        Menu("Go", mnemonic = 'G') {
            val tabs = listOf(Tab.PICK to Key.One, Tab.CAPTURE to Key.Two, Tab.LIBRARY to Key.Three, Tab.LAB to Key.Four)
            for ((tab, key) in tabs) Item(
                com.wasimaster.wmchroma.res.stringResource(tab.label),
                shortcut = keys(key),
                onClick = { Wiring.pending.value = Pending.Go(tab.route) },
            )
        }
        Menu("Help", mnemonic = 'H') {
            Item("WM Chroma on the web", onClick = { Wiring.platform.openUrl("https://wmchroma.pages.dev/app/") })
            if (!mac) Item("About WM Chroma", onClick = { open("settings/about") })
        }
    }
}

private fun loadPainter(path: String): Painter? = DesktopPlatform::class.java.getResourceAsStream(path)?.use { stream ->
    ImageIO.read(stream)?.let { BitmapPainter(it.toComposeImageBitmap()) }
}

/** Says what went wrong in a dialog and ends the app. */
private fun fatal(message: String): Nothing {
    log(message)
    try {
        JOptionPane.showMessageDialog(null, message, "WM Chroma", JOptionPane.ERROR_MESSAGE)
    } catch (e: Exception) {
        // No display to show it on; it is in the log.
    }
    exitProcess(1)
}
