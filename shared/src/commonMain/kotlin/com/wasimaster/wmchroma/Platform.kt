package com.wasimaster.wmchroma

import com.wasimaster.wmchroma.data.Sql
import com.wasimaster.wmchroma.prefs.KeyValueStore

/**
 * What the app needs from the machine it runs on. The desktop app and the web page each make
 * one; no screen knows which it is on beyond [kind].
 */
interface Platform {
    val kind: PlatformKind

    /** "0.1.0", shown in About. */
    val version: String

    /** Whether the system's language is American English, for the spellings. */
    val american: Boolean

    /** The settings, as text by key. */
    val settings: KeyValueStore

    /** Opens the database, made if new. The store brings its tables up to date. */
    suspend fun openDatabase(): Sql

    /** A file shipped with the app, such as the colour names; null when it cannot be read. */
    suspend fun asset(name: String): ByteArray?

    /** Lets the person choose files to read. Empty when they cancel. */
    suspend fun openFiles(extensions: List<String>, multiple: Boolean = false): List<PickedFile>

    /** Lets the person save a file (a download in a browser). False when they cancel; throws when it cannot be written. */
    suspend fun saveFile(name: String, mime: String, bytes: ByteArray): Boolean

    /** A file the app keeps beside its database, such as a printer profile; null when there is none. */
    suspend fun readKept(name: String): ByteArray?

    /** Keeps [bytes] as [name] for [readKept]; null removes it. Throws when they cannot be kept. */
    suspend fun keep(name: String, bytes: ByteArray?)

    /** Puts [text] on the clipboard. */
    fun copyText(text: String)

    /**
     * The clipboard's text; null when there is none or it cannot be read. A browser may ask the
     * person first, so call it only when they ask to paste.
     */
    suspend fun pasteText(): String?

    /** Whether [captureScreen] can work here. */
    val capturesScreen: Boolean

    /** A colour the person points at on the screen, or a picture of the screen to pick from. Null when they cancel; throws when the system refuses. */
    suspend fun captureScreen(): Captured?

    /** Opens [url] in the person's browser. */
    fun openUrl(url: String)
}

enum class PlatformKind { DESKTOP, WEB }

/** What [Platform.captureScreen] gives. */
sealed interface Captured {
    /** The colour itself, as hex. */
    class Value(val hex: String) : Captured

    /** The screen as a PNG. */
    class Picture(val png: ByteArray) : Captured
}

class PickedFile(val name: String, val bytes: ByteArray)
