package com.wasimaster.wmchroma

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ShortBuffer

/**
 * The app as the tests boot it. Under native graphics, the first call that hands a NIO buffer or
 * an encoded image to the native code runs a one-time lookup of the java.nio classes. Made from a
 * worker thread (the pickers' planes render on Dispatchers.Default), HotSpot's FindClass can fail
 * there and the native code aborts the whole test JVM ("JniConstants: Class not found:
 * java/nio/ShortBuffer", exit 134). Doing it once here, on the main thread, keeps it off the workers.
 */
class TestChromaApp : ChromaApp() {
    override fun onCreate() {
        warmNativeGraphics()
        super.onCreate()
    }

    private fun warmNativeGraphics() {
        runCatching {
            Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).apply {
                copyPixelsFromBuffer(ByteBuffer.allocate(4))
                recycle()
            }
            Bitmap.createBitmap(1, 1, Bitmap.Config.RGBA_F16).apply {
                copyPixelsFromBuffer(ShortBuffer.allocate(4))
                recycle()
            }
            val png = ByteArrayOutputStream().also {
                Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it)
            }.toByteArray()
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(png))).recycle()
        }
    }
}
