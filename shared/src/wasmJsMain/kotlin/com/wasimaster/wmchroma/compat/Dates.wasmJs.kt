@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package com.wasimaster.wmchroma.compat

private fun minutesBehindUtc(millis: Double): Int = js("new Date(millis).getTimezoneOffset()")

internal actual fun utcOffsetMinutes(millis: Long): Int = -minutesBehindUtc(millis.toDouble())
