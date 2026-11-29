package com.wasimaster.wmchroma.formats

internal actual fun urlEncode(text: String): String = urlEncodePortable(text)

internal actual fun urlDecode(text: String): String = urlDecodePortable(text)

internal actual fun zipFind(bytes: ByteArray, suffix: String, limit: Int): ByteArray? = zipFindPortable(bytes, suffix, limit)

internal actual fun zipOf(name: String, data: ByteArray): ByteArray = zipOfPortable(name, data)
