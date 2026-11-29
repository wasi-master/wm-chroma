@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package com.wasimaster.wmchroma.compat

private fun normalizeNfd(text: String): String = js("text.normalize('NFD')")

internal actual fun decomposed(text: String): String = normalizeNfd(text)
