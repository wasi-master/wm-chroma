package com.wasimaster.wmchroma.desktop

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.FileSystems
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.PosixFilePermissions

/** The three systems the app is packaged for; anything that is not macOS or Windows is treated as Linux. */
internal enum class Os {
    MAC, WINDOWS, LINUX;

    companion object {
        val current: Os = System.getProperty("os.name").orEmpty().lowercase().let {
            when {
                it.contains("mac") || it.contains("darwin") -> MAC
                it.contains("win") -> WINDOWS
                else -> LINUX
            }
        }
    }
}

/** One line on standard error. */
internal fun log(message: String) {
    System.err.println("[wm-chroma] $message")
}

/**
 * The app's data folder. `-Dwmchroma.dataDir=...` points a development run somewhere else, so it
 * never touches the real palettes.
 */
internal object DataDir {
    fun resolve(): Path {
        val override = System.getProperty("wmchroma.dataDir")?.takeIf { it.isNotBlank() }
        val home = System.getProperty("user.home")
        val dir = when {
            override != null -> Paths.get(override)
            Os.current == Os.MAC -> Paths.get(home, "Library", "Application Support", "WM Chroma")
            Os.current == Os.WINDOWS -> {
                val appData = System.getenv("APPDATA")?.takeIf { it.isNotBlank() } ?: Paths.get(home, "AppData", "Roaming").toString()
                Paths.get(appData, "WM Chroma")
            }
            else -> {
                // The XDG spec says to ignore a relative XDG_DATA_HOME.
                val xdg = System.getenv("XDG_DATA_HOME")?.takeIf { it.isNotBlank() && Paths.get(it).isAbsolute }
                Paths.get(xdg ?: Paths.get(home, ".local", "share").toString(), "wm-chroma")
            }
        }
        Files.createDirectories(dir)
        if (FileIo.posix) {
            try {
                Files.setPosixFilePermissions(dir, PosixFilePermissions.fromString("rwx------"))
            } catch (e: Exception) {
                log("Could not make the data folder private: ${e.javaClass.simpleName}")
            }
        }
        return dir.toAbsolutePath()
    }
}

internal object FileIo {
    val posix: Boolean = FileSystems.getDefault().supportedFileAttributeViews().contains("posix")

    /**
     * Replaces [target] with [bytes] in one step: a temporary file beside it, flushed to disk, then
     * renamed over it, so a crash leaves the old file or the new one and never half of either. The
     * temporary file is made by [Files.createTempFile], which gives it owner-only permissions on
     * POSIX systems; the rename keeps them.
     */
    fun writeAtomic(target: Path, bytes: ByteArray) {
        val dir = target.toAbsolutePath().parent
        Files.createDirectories(dir)
        val tmp = Files.createTempFile(dir, ".${target.fileName}", ".tmp")
        try {
            FileChannel.open(tmp, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING).use { ch ->
                val buffer = ByteBuffer.wrap(bytes)
                while (buffer.hasRemaining()) ch.write(buffer)
                ch.force(true)
            }
            try {
                Files.move(tmp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (e: AtomicMoveNotSupportedException) {
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            Files.deleteIfExists(tmp)
        }
    }
}

/** A flat JSON object of strings, as the window file is. */
internal object JsonMap {
    private val pretty = Json { prettyPrint = true }

    /** Null when [text] is not a JSON object. Values that are not strings are kept as their text. */
    fun parse(text: String): Map<String, String>? {
        val element = try {
            Json.parseToJsonElement(text)
        } catch (e: Exception) {
            return null
        }
        val obj = element as? JsonObject ?: return null
        val out = LinkedHashMap<String, String>()
        for ((key, value) in obj) {
            if (value is JsonPrimitive && value != JsonNull) out[key] = value.content
        }
        return out
    }

    fun encode(map: Map<String, String>): String {
        val obj = JsonObject(map.toSortedMap().mapValues { JsonPrimitive(it.value) })
        return pretty.encodeToString(JsonElement.serializer(), obj) + "\n"
    }
}
