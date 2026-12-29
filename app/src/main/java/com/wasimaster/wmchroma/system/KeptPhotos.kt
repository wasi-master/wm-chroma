package com.wasimaster.wmchroma.system

import android.content.Context
import android.graphics.Bitmap
import com.wasimaster.wmchroma.data.ChromaStore
import com.wasimaster.wmchroma.data.Kind
import com.wasimaster.wmchroma.data.Source
import java.io.File

/**
 * Small copies of photos, each kept with the palette made from it and named after its id, in the
 * app's own files. Only a photo the person chose is kept: a picture of the screen can show
 * anything another app had open, and the app says it saves none, so it never comes here.
 */
object KeptPhotos {
    private const val LONG_SIDE = 1024f

    private fun dir(context: Context) = File(context.filesDir, "photos")

    /** Keeps [bitmap] with palette [paletteId], or does nothing when it is not from a photo. */
    fun keep(context: Context, store: ChromaStore, bitmap: Bitmap, source: Source, paletteId: Long) {
        if (source != Source.PHOTO) return
        val name = runCatching {
            val f = File(dir(context).apply { mkdirs() }, "$paletteId.jpg")
            val k = LONG_SIDE / maxOf(bitmap.width, bitmap.height)
            val small = if (k < 1f) Bitmap.createScaledBitmap(bitmap, (bitmap.width * k).toInt().coerceAtLeast(1), (bitmap.height * k).toInt().coerceAtLeast(1), true) else bitmap
            f.outputStream().use { small.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            f.name
        }.getOrNull() ?: return
        store.setExtra(paletteId, "{\"photo\":\"$name\"}")
    }

    /**
     * Removes every picture whose palette is gone. Run as the app starts, when the store has just
     * let go of the palettes deleted last time, so Undo never finds a photo missing. It also
     * removes the screen and camera pictures 0.1.0 kept: their palettes are not photo palettes.
     */
    fun sweep(context: Context, store: ChromaStore) {
        // The files are listed first: a palette is always saved before its photo.
        for (f in dir(context).listFiles().orEmpty()) {
            val palette = f.nameWithoutExtension.toLongOrNull()?.let { store.palette(it) }
            if (palette?.kind == Kind.IMAGE) continue
            if (f.delete() && palette != null) store.setExtra(palette.id, "{}")
        }
    }
}
