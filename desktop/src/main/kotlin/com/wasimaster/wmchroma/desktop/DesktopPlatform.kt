package com.wasimaster.wmchroma.desktop

import com.wasimaster.wmchroma.Captured
import com.wasimaster.wmchroma.PickedFile
import com.wasimaster.wmchroma.Platform
import com.wasimaster.wmchroma.PlatformKind
import com.wasimaster.wmchroma.data.Sql
import com.wasimaster.wmchroma.prefs.KeyValueStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Robot
import java.awt.Toolkit
import java.awt.Window
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.URI
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale
import javax.imageio.ImageIO

/** The app's [Platform] on macOS, Windows and Linux, with its files in [dataDir]. */
internal class DesktopPlatform(private val dataDir: Path) : Platform {
    /** The app's window, for the system's dialogs to sit over; null until it is up. */
    var window: java.awt.Frame? = null

    private var database: SqliteSql? = null

    override val kind = PlatformKind.DESKTOP

    override val version: String by lazy {
        resource("/version.txt")?.decodeToString()?.trim().orEmpty()
    }

    // Only en-US, as the phone's American text is.
    override val american: Boolean = Locale.getDefault().let { it.language == "en" && it.country == "US" }

    override val settings: KeyValueStore = SettingsFile(dataDir.resolve("settings.json"))

    override suspend fun openDatabase(): Sql = withContext(Dispatchers.IO) {
        SqliteSql(dataDir.resolve("chroma.db").toString()).also { database = it }
    }

    /** Closes the database; the app is ending. */
    fun close() {
        database?.close()
    }

    override suspend fun asset(name: String): ByteArray? = withContext(Dispatchers.IO) { resource("/assets/$name") }

    private fun resource(path: String): ByteArray? = javaClass.getResourceAsStream(path)?.use { it.readBytes() }

    override suspend fun openFiles(extensions: List<String>, multiple: Boolean): List<PickedFile> {
        val files = withContext(Dispatchers.Main) {
            val dialog = FileDialog(window, "Open", FileDialog.LOAD)
            dialog.isMultipleMode = multiple
            if (extensions.isNotEmpty()) {
                // Windows reads only the pattern, and the others only the filter.
                if (Os.current == Os.WINDOWS) dialog.file = extensions.joinToString(";") { "*.$it" }
                else dialog.setFilenameFilter { _, name -> name.substringAfterLast('.', "").lowercase() in extensions }
            }
            dialog.isVisible = true
            dialog.files.toList()
        }
        return withContext(Dispatchers.IO) { files.mapNotNull(::read) }
    }

    /** [file]'s name and bytes; null when it cannot be read or is far too big to be a palette or a photo. */
    fun read(file: File): PickedFile? = try {
        if (file.length() > MAX_FILE) {
            log("${file.name} is too large to open")
            null
        } else {
            PickedFile(file.name, file.readBytes())
        }
    } catch (e: IOException) {
        log("${file.name} could not be read: ${e.javaClass.simpleName}")
        null
    }

    override suspend fun saveFile(name: String, mime: String, bytes: ByteArray): Boolean {
        val target = withContext(Dispatchers.Main) {
            val dialog = FileDialog(window, "Save", FileDialog.SAVE)
            dialog.file = name
            dialog.isVisible = true
            dialog.files.firstOrNull()
        } ?: return false
        withContext(Dispatchers.IO) { target.writeBytes(bytes) }
        return true
    }

    override suspend fun readKept(name: String): ByteArray? = withContext(Dispatchers.IO) {
        dataDir.resolve(name).takeIf { Files.exists(it) }?.let { Files.readAllBytes(it) }
    }

    override suspend fun keep(name: String, bytes: ByteArray?) = withContext(Dispatchers.IO) {
        val path = dataDir.resolve(name)
        if (bytes != null) FileIo.writeAtomic(path, bytes) else Files.deleteIfExists(path)
        Unit
    }

    override fun copyText(text: String) {
        try {
            Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
        } catch (e: IllegalStateException) {
            log("The clipboard is in use by another app")
        }
    }

    override suspend fun pasteText(): String? = withContext(Dispatchers.IO) {
        try {
            Toolkit.getDefaultToolkit().systemClipboard.getData(DataFlavor.stringFlavor) as? String
        } catch (e: Exception) {
            // Nothing on it, or not text.
            null
        }
    }

    // Wayland gives a program no picture of the screen this way.
    override val capturesScreen: Boolean = System.getenv("XDG_SESSION_TYPE") != "wayland" && System.getenv("WAYLAND_DISPLAY").isNullOrEmpty()

    /** A picture of the screen the window is on, taken with the window out of the way. */
    override suspend fun captureScreen(): Captured? {
        val frame = window ?: return null
        val screen = frame.graphicsConfiguration
        withContext(Dispatchers.Main) { frame.isVisible = false }
        val image = try {
            // Long enough for the system's own fade.
            delay(400)
            withContext(Dispatchers.IO) {
                // The last variant is the one at the screen's own pixels.
                Robot(screen.device).createMultiResolutionScreenCapture(screen.bounds).resolutionVariants.last()
            }
        } finally {
            withContext(kotlinx.coroutines.NonCancellable + Dispatchers.Main) {
                frame.isVisible = true
                raise(frame)
            }
        }
        return withContext(Dispatchers.IO) {
            val picture = image as? BufferedImage ?: BufferedImage(image.getWidth(null), image.getHeight(null), BufferedImage.TYPE_INT_RGB).also {
                val g = it.createGraphics()
                g.drawImage(image, 0, 0, null)
                g.dispose()
            }
            val out = ByteArrayOutputStream()
            check(ImageIO.write(picture, "png", out)) { "No PNG writer" }
            Captured.Picture(out.toByteArray())
        }
    }

    override fun openUrl(url: String) {
        try {
            Desktop.getDesktop().browse(URI(url))
        } catch (e: Exception) {
            log("The browser could not be opened: ${e.javaClass.simpleName}")
        }
    }

    private companion object {
        const val MAX_FILE = 256L shl 20
    }
}

/** Brings [frame] to the front. */
internal fun raise(frame: Window) {
    frame.toFront()
    frame.requestFocus()
    if (Os.current == Os.WINDOWS) {
        // Windows raises a window over another app's only when it is briefly on top.
        frame.isAlwaysOnTop = true
        frame.isAlwaysOnTop = false
    }
}

/** settings.json: the settings as a flat map from the phone's keys to text. Written whole on each change. */
private class SettingsFile(private val path: Path) : KeyValueStore {
    private val values: MutableMap<String, String> = LinkedHashMap()

    init {
        if (Files.exists(path)) {
            val read = try {
                JsonMap.parse(Files.readString(path))
            } catch (e: IOException) {
                null
            }
            if (read != null) values.putAll(read) else setAside()
        }
    }

    /** Keeps a file that cannot be read, rather than writing over it. */
    private fun setAside() {
        val aside = path.resolveSibling("settings-unreadable-${System.currentTimeMillis()}.json")
        try {
            Files.move(path, aside)
            log("settings.json could not be read, so it is now ${aside.fileName} and the settings start over")
        } catch (e: IOException) {
            log("settings.json could not be read or moved: ${e.javaClass.simpleName}")
        }
    }

    @Synchronized
    override fun get(key: String): String? = values[key]

    @Synchronized
    override fun put(key: String, value: String?) {
        if (values[key] == value) return
        if (value == null) values.remove(key) else values[key] = value
        try {
            FileIo.writeAtomic(path, JsonMap.encode(values).toByteArray(Charsets.UTF_8))
        } catch (e: IOException) {
            log("A setting was not kept: ${e.javaClass.simpleName}")
        }
    }
}
