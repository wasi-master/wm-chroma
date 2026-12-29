package com.wasimaster.wmchroma.system

import android.app.Application
import android.graphics.Bitmap
import com.wasimaster.wmchroma.Wiring
import com.wasimaster.wmchroma.data.Kind
import com.wasimaster.wmchroma.data.Source
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

/** Which pictures stay in the app's files, and for how long. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class KeptPhotosTest {
    private val app: Application get() = RuntimeEnvironment.getApplication()
    private val store get() = Wiring.store(app)
    private val picture = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
    private fun file(id: Long) = File(app.filesDir, "photos/$id.jpg")

    @Test fun onlyAChosenPhotoIsKept() {
        for (source in Source.entries) {
            val id = store.createPalette("P", kind = Kind.IMAGE)
            KeptPhotos.keep(app, store, picture, source, id)
            assertEquals("$source", source == Source.PHOTO, file(id).exists())
        }
    }

    @Test fun aPhotoGoesWithItsPalette() {
        val stays = store.createPalette("Stays", kind = Kind.IMAGE)
        val goes = store.createPalette("Goes", kind = Kind.IMAGE)
        for (id in listOf(stays, goes)) KeptPhotos.keep(app, store, picture, Source.PHOTO, id)
        store.deletePalette(goes)
        KeptPhotos.sweep(app, store)
        assertTrue(file(stays).exists())
        assertFalse(file(goes).exists())
    }

    /** 0.1.0 kept pictures of the screen, under an ordinary palette. */
    @Test fun aScreenPictureKeptBeforeIsRemoved() {
        val id = store.createPalette("From the screen", extra = "{\"photo\":\"old.jpg\"}")
        file(id).apply { parentFile!!.mkdirs() }.writeBytes(byteArrayOf(1))
        KeptPhotos.sweep(app, store)
        assertFalse(file(id).exists())
        assertEquals("{}", store.palette(id)!!.extra)
    }
}
