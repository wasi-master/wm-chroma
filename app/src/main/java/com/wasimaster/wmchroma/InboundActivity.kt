package com.wasimaster.wmchroma

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.wasimaster.wmchroma.data.Source
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.parse.Parse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Doors from other apps: selected text ("Open in WM Chroma" in the text menu), shared text and
 * shared pictures, palette files and wmchroma: share links. One colour opens in the editor; several
 * become a palette; a picture opens in the photo palette; a file or link opens in import, to be
 * looked at before saving. Text with no colour in it says so and goes no further.
 */
class InboundActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) { finish(); return }
        val i = intent
        // Extras come from another app; ones that cannot be read (a bad Parcelable throws up to
        // Android 12) count as none.
        when {
            i.action == Intent.ACTION_PROCESS_TEXT -> text(runCatching { i.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT) }.getOrNull()?.toString().orEmpty())
            i.action == Intent.ACTION_SEND && i.type?.startsWith("image/") == true -> image(stream(i))
            i.action == Intent.ACTION_SEND && stream(i) != null -> file(stream(i)!!)
            i.action == Intent.ACTION_VIEW && i.data?.scheme == "wmchroma" -> code(i.dataString.orEmpty())
            i.action == Intent.ACTION_VIEW && i.data?.host == "wmchroma.pages.dev" -> code(i.dataString.orEmpty())
            i.action == Intent.ACTION_VIEW && i.data != null -> file(i.data!!)
            i.action == Intent.ACTION_SEND -> text(runCatching { i.getCharSequenceExtra(Intent.EXTRA_TEXT) }.getOrNull()?.toString().orEmpty())
            else -> finish()
        }
    }

    @Suppress("DEPRECATION")
    private fun stream(i: Intent): Uri? = runCatching {
        if (Build.VERSION.SDK_INT >= 33) i.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java) else i.getParcelableExtra(Intent.EXTRA_STREAM)
    }.getOrNull()

    private fun image(uri: Uri?) {
        if (uri == null) { finish(); return }
        Wiring.pendingImage.value = uri
        open(MainActivity.EXTRA_GO, "capture/photo", uri)
    }

    /** A palette file: read here, where the permission to read it was granted, and handed to import. */
    private fun file(uri: Uri) {
        lifecycleScope.launch {
            val r = withContext(Dispatchers.IO) { com.wasimaster.wmchroma.ui.files.readUri(this@InboundActivity, uri) }
            if (r == null) {
                Toast.makeText(this@InboundActivity, R.string.import_too_big, Toast.LENGTH_SHORT).show()
                finish()
            } else {
                Wiring.pendingFile.value = r
                open(MainActivity.EXTRA_GO, "library/import")
            }
        }
    }

    /** A share code link: shown in import first, never saved straight from a link. */
    private fun code(link: String) {
        Wiring.pendingFile.value = "share-code.txt" to link.take(100_000).toByteArray()
        open(MainActivity.EXTRA_GO, "library/import")
    }

    private fun text(t: String) {
        // A shared palette link or code goes to import whole, not read as loose colours.
        if (com.wasimaster.wmchroma.formats.ShareCode.mentions(t)) { code(t); return }
        val found = Parse.all(t).map { it.colour }.distinctBy { Formats.Hex.write(it) }
        when {
            found.isEmpty() -> {
                Toast.makeText(this, R.string.no_colour_in_text, Toast.LENGTH_SHORT).show()
                finish()
            }
            found.size == 1 -> {
                val c = found.first()
                record(c)
                open(MainActivity.EXTRA_EDIT, com.wasimaster.wmchroma.data.ColourText.encode(c))
            }
            else -> lifecycleScope.launch {
                val id = withContext(Dispatchers.IO) { Wiring.store(this@InboundActivity).createPalette(getString(R.string.palette_from_text), found.take(200)) }
                open(MainActivity.EXTRA_GO, "palette/$id")
            }
        }
    }

    private fun record(c: Colour) {
        val store = Wiring.store(this)
        Wiring.io.launch { runCatching { store.addHistory(c, Source.SHARED) } }
    }

    private fun open(extra: String, value: String, grant: Uri? = null) {
        val out = Intent(this, MainActivity::class.java).putExtra(extra, value).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (grant != null) { out.data = grant; out.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        startActivity(out)
        finish()
    }
}
