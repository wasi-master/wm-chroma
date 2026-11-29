package com.wasimaster.wmchroma.web

import kotlin.js.JsAny
import kotlin.js.Promise

// The Kotlin side of the bridge to the page. Each function is one js() call: most reach the
// global `wmshell` that resources/wmshell.js defines, where the browser work is done; the rest are
// small reads of plain JavaScript values. Kotlin/Wasm allows js() only as the whole body of a
// top-level function, with these types in its signature.

// ---- Plain JavaScript values ----

internal fun jsNewArray(): JsAny = js("[]")

internal fun jsPushNull(a: JsAny): Unit = js("{ a.push(null); }")

internal fun jsPushInt(a: JsAny, v: Int): Unit = js("{ a.push(v); }")

internal fun jsPushDouble(a: JsAny, v: Double): Unit = js("{ a.push(v); }")

internal fun jsPushString(a: JsAny, v: String): Unit = js("{ a.push(v); }")

/** A 64-bit integer, from its digits: sql.js binds a BigInt as SQLite's int64. */
internal fun jsPushBigInt(a: JsAny, digits: String): Unit = js("{ a.push(BigInt(digits)); }")

internal fun jsLength(a: JsAny): Int = js("a.length")

internal fun jsAt(a: JsAny, i: Int): JsAny? = js("a[i]")

/** Any JavaScript value as text, String(v). */
internal fun jsToText(v: JsAny): String = js("String(v)")

internal fun jsTruthy(v: JsAny?): Boolean = js("!!v")

/** o[key] as text; '' when missing. */
internal fun jsText(o: JsAny, key: String): String = js("(o[key] == null ? '' : String(o[key]))")

internal fun jsTextOrNull(o: JsAny, key: String): String? = js("(o[key] == null ? null : String(o[key]))")

internal fun jsProp(o: JsAny, key: String): JsAny? = js("(o[key] == null ? null : o[key])")

/** 0 for null, 1 for a number, 2 for anything else (text, or an integer too large for a number, as its digits). */
internal fun jsCellKind(row: JsAny, i: Int): Int = js("(row[i] == null ? 0 : (typeof row[i] === 'number' ? 1 : 2))")

internal fun jsCellNumber(row: JsAny, i: Int): Double = js("row[i]")

internal fun jsCellText(row: JsAny, i: Int): String = js("String(row[i])")

// ---- localStorage (the settings) ----

internal fun lsGet(key: String): String? = js("(function () { try { return localStorage.getItem(key); } catch (e) { return null; } })()")

internal fun lsSet(key: String, value: String): Unit = js(
    "{ try { localStorage.setItem(key, value); } catch (e) { console.warn('WM Chroma: a setting was not kept', e); } }"
)

internal fun lsRemove(key: String): Unit = js("{ try { localStorage.removeItem(key); } catch (e) { } }")

/** Every key that starts with [prefix], as a JS array of strings. */
internal fun lsKeys(prefix: String): JsAny = js(
    "(function () { var out = []; try { for (var i = 0; i < localStorage.length; i++) { var k = localStorage.key(i); if (k != null && k.indexOf(prefix) === 0) out.push(k); } } catch (e) { } return out; })()"
)

// ---- wmshell.js: storage ----

internal fun bridgeOpenDb(): Promise<JsAny?> = js("wmshell.openDb()")

internal fun bridgeSqlExec(sql: String, args: JsAny): String? = js("wmshell.sqlExec(sql, args)")

internal fun bridgeSqlInsert(sql: String, args: JsAny): JsAny = js("wmshell.sqlInsert(sql, args)")

internal fun bridgeSqlQuery(sql: String, args: JsAny): JsAny = js("wmshell.sqlQuery(sql, args)")

internal fun bridgeDbChanged(): Unit = js("{ wmshell.dbChanged(); }")

// ---- wmshell.js: the rest of the platform ----

internal fun bridgeOpenFiles(accept: String, multiple: Boolean): Promise<JsAny?> = js("wmshell.openFiles(accept, multiple)")

internal fun bridgeSaveFile(name: String, mimeType: String, latin1: String): Promise<JsAny?> = js("wmshell.saveFile(name, mimeType, latin1)")

internal fun bridgeOpenUrl(url: String): Unit = js("{ wmshell.openUrl(url); }")

internal fun bridgeCopyText(text: String): Unit = js("{ wmshell.copyText(text); }")

internal fun bridgePasteText(): Promise<JsAny?> = js("wmshell.pasteText()")

internal fun bridgeCanPickColour(): Boolean = js("wmshell.canPickColour()")

internal fun bridgePickColour(): Promise<JsAny?> = js("wmshell.pickColour()")

internal fun bridgeReadKept(name: String): Promise<JsAny?> = js("wmshell.readKept(name)")

internal fun bridgeKeep(name: String, latin1: String?): Promise<JsAny?> = js("wmshell.keep(name, latin1 == null ? null : latin1)")

internal fun bridgeAsset(name: String): Promise<JsAny?> = js("wmshell.asset(name)")

/** "en-US", the browser's first language. */
internal fun browserLanguage(): String = js("(navigator.language || '')")

internal fun prefersReducedMotion(): Boolean = js("matchMedia('(prefers-reduced-motion: reduce)').matches")

internal fun bridgeFocus(): Unit = js("{ try { window.focus(); } catch (e) { } }")

internal fun bridgeRegisterServiceWorker(): Unit = js("{ wmshell.registerServiceWorker(); }")

internal fun bridgeBooted(): Unit = js("{ wmshell.booted(); }")

internal fun bridgeBootFailed(message: String): Unit = js("{ wmshell.bootFailed(message); }")

/** What the page tells the app: a file opened with it (its bytes as latin1 text), and another tab's save loaded. */
internal fun bridgeSetHandlers(
    file: (String, String, String) -> Unit,
    externalChange: () -> Unit,
): Unit = js("{ wmshell.setHandlers({ file: file, external: externalChange }); }")

// ---- Bytes ----
// Across the bridge as text with one character per byte, which crosses in one copy.

internal fun bytesToLatin1(bytes: ByteArray): String =
    CharArray(bytes.size) { (bytes[it].toInt() and 0xFF).toChar() }.concatToString()

internal fun latin1ToBytes(text: String): ByteArray = ByteArray(text.length) { text[it].code.toByte() }
