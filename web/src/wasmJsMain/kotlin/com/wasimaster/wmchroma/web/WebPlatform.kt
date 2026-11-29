package com.wasimaster.wmchroma.web

import com.wasimaster.wmchroma.Captured
import com.wasimaster.wmchroma.PickedFile
import com.wasimaster.wmchroma.Platform
import com.wasimaster.wmchroma.PlatformKind
import com.wasimaster.wmchroma.data.Sql
import com.wasimaster.wmchroma.prefs.KeyValueStore
import kotlinx.coroutines.await
import kotlin.js.JsAny

/** The app's [Platform] in a browser tab; the browser's side of each call is in wmshell.js. */
internal class WebPlatform : Platform {
    override val kind = PlatformKind.WEB
    override val version: String = APP_VERSION

    // Only en-US, as the phone's American text is.
    override val american: Boolean = browserLanguage().equals("en-US", ignoreCase = true)

    override val settings: KeyValueStore = object : KeyValueStore {
        override fun get(key: String): String? = lsGet(PREFIX + key)
        override fun put(key: String, value: String?) {
            if (value == null) lsRemove(PREFIX + key) else lsSet(PREFIX + key, value)
        }
    }

    override suspend fun openDatabase(): Sql {
        bridgeOpenDb().await<JsAny?>()
        return SqlJsSql()
    }

    override suspend fun asset(name: String): ByteArray? = bytes(bridgeAsset(name).await())

    override suspend fun openFiles(extensions: List<String>, multiple: Boolean): List<PickedFile> {
        val picked = bridgeOpenFiles(extensions.joinToString(",") { ".$it" }, multiple).await<JsAny?>() ?: return emptyList()
        return List(jsLength(picked)) { i ->
            val file = jsAt(picked, i)!!
            PickedFile(jsText(file, "name"), latin1ToBytes(jsText(file, "data")))
        }
    }

    override suspend fun saveFile(name: String, mime: String, bytes: ByteArray): Boolean {
        // wmshell.js says false only when the download could not be made; a browser does not say
        // when it is cancelled.
        check(jsTruthy(bridgeSaveFile(name, mime, bytesToLatin1(bytes)).await())) { "The download could not be made" }
        return true
    }

    override suspend fun readKept(name: String): ByteArray? = bytes(bridgeReadKept(name).await())

    override suspend fun keep(name: String, bytes: ByteArray?) {
        bridgeKeep(name, bytes?.let { bytesToLatin1(it) }).await<JsAny?>()
    }

    override fun copyText(text: String) = bridgeCopyText(text)

    override suspend fun pasteText(): String? = bridgePasteText().await<JsAny?>()?.let { jsToText(it) }

    override val capturesScreen: Boolean = bridgeCanPickColour()

    override suspend fun captureScreen(): Captured? = bridgePickColour().await<JsAny?>()?.let { Captured.Value(jsToText(it)) }

    override fun openUrl(url: String) = bridgeOpenUrl(url)

    private fun bytes(latin1: JsAny?): ByteArray? = latin1?.let { latin1ToBytes(jsToText(it)) }

    private companion object {
        const val PREFIX = "wmchroma."
    }
}
