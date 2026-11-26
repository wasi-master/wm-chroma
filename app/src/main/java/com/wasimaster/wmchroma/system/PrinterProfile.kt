package com.wasimaster.wmchroma.system

import android.content.Context
import android.net.Uri
import com.wasimaster.wmchroma.engine.icc.IccException
import com.wasimaster.wmchroma.engine.icc.IccProfile
import com.wasimaster.wmchroma.engine.parse.Cmyk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * The printer's ICC profile the person chose, kept as a file of the app's own. While it is there,
 * every CMYK value the app writes or reads goes through it ([Cmyk.profile]); without it CMYK is
 * the plain formula, labelled approximate. It belongs to this phone: settings files and backups
 * leave it out, as the printer it describes is the person's, not the library's.
 */
object PrinterProfile {
    private const val FILE = "printer.icc"

    /** Larger than any press profile; a file past this is not one. */
    private const val MAX_BYTES = 16 shl 20

    private val current = MutableStateFlow<String?>(null)

    /** The profile's name while one is in use, or null. */
    val name: StateFlow<String?> = current

    /** Puts the kept profile to work, if there is one. Run once at start, off the main thread. */
    fun load(context: Context) {
        val f = File(context.filesDir, FILE)
        if (!f.exists()) return
        val profile = runCatching { IccProfile.parse(f.readBytes()) }.getOrNull() ?: return
        Cmyk.profile = profile
        current.value = profile.name
    }

    /**
     * Reads [uri], checks it is a CMYK output profile the engine can use, keeps a copy and puts it
     * to work. The result is the profile's name, or why it was refused. Off the main thread.
     */
    fun adopt(context: Context, uri: Uri): Result<String> = runCatching {
        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                out.write(buf, 0, n)
                if (out.size() > MAX_BYTES) throw IccException("The file is too large to be a printer profile")
            }
            out.toByteArray()
        } ?: throw IccException("The file could not be opened")
        val profile = IccProfile.parse(bytes)
        // Written aside and then moved, so a profile is never left half-written.
        val tmp = File(context.filesDir, "$FILE.tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(File(context.filesDir, FILE))) { tmp.delete(); throw IccException("The profile could not be kept") }
        Cmyk.profile = profile
        current.value = profile.name
        profile.name
    }

    /** Stops using the profile and forgets it: CMYK is approximate again. */
    fun remove(context: Context) {
        File(context.filesDir, FILE).delete()
        Cmyk.profile = null
        current.value = null
    }
}
