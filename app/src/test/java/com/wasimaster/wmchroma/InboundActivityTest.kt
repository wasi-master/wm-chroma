package com.wasimaster.wmchroma

import android.content.Intent
import android.net.Uri
import com.wasimaster.wmchroma.data.ColourText
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The doors from other apps: what each kind of intent turns into. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class InboundActivityTest {
    @Before fun clean() {
        Wiring.pendingFile.value = null
        Wiring.pendingImage.value = null
    }

    private fun send(intent: Intent): Intent? {
        val a = Robolectric.buildActivity(InboundActivity::class.java, intent).setup().get()
        assertTrue(a.isFinishing)
        return shadowOf(a).nextStartedActivity
    }

    private fun selected(text: String) = Intent(Intent.ACTION_PROCESS_TEXT).setType("text/plain").putExtra(Intent.EXTRA_PROCESS_TEXT, text)

    @Test fun oneColourInSelectedTextOpensInTheEditor() {
        val out = send(selected("the brand is #ff5500 here"))!!
        assertEquals(MainActivity::class.java.name, out.component?.className)
        assertEquals(Colour.srgb(1.0, 0x55 / 255.0, 0.0), ColourText.decode(out.getStringExtra(MainActivity.EXTRA_EDIT)!!))
    }

    @Test fun aPrimaryStaysInsideSrgbOnTheWay() {
        for (hex in listOf("#ff0000", "#00ff00", "#0000ff")) {
            val c = ColourText.decode(send(selected(hex))!!.getStringExtra(MainActivity.EXTRA_EDIT)!!)!!
            assertEquals(hex, Gamut.SRGB, com.wasimaster.wmchroma.ui.common.fits(c))
        }
    }

    @Test fun textWithNoColourGoesNowhere() {
        assertNull(send(selected("nothing to see")))
    }

    @Test fun sharedTextIsReadLikeSelectedText() {
        val out = send(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "rgb(10, 20, 30)"))!!
        assertTrue(out.hasExtra(MainActivity.EXTRA_EDIT))
    }

    @Test fun aShareLinkGoesToImportWhole() {
        val link = "wmchroma:p?n=Field&c=ff5500,00aa88"
        val out = send(Intent(Intent.ACTION_VIEW, Uri.parse(link)))!!
        assertEquals("library/import", out.getStringExtra(MainActivity.EXTRA_GO))
        assertEquals(link, String(Wiring.pendingFile.value!!.second))
    }

    @Test fun aWebShareLinkGoesToImportToo() {
        val out = send(Intent(Intent.ACTION_VIEW, Uri.parse("https://wmchroma.pages.dev/p#n=Field&c=ff5500")))!!
        assertEquals("library/import", out.getStringExtra(MainActivity.EXTRA_GO))
    }

    @Test fun aSharedPictureOpensThePhotoScreenWithLeaveToReadIt() {
        val uri = Uri.parse("content://media/external/images/1")
        val out = send(Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri))!!
        assertEquals("capture/photo", out.getStringExtra(MainActivity.EXTRA_GO))
        assertEquals(uri, Wiring.pendingImage.value)
        assertTrue(out.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
    }

    @Test fun anIntentItDoesNotKnowJustCloses() {
        assertNull(send(Intent("com.example.SOMETHING_ELSE")))
    }
}
