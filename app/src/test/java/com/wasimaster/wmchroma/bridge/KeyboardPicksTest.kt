package com.wasimaster.wmchroma.bridge

import android.content.Context
import com.wasimaster.wmchroma.engine.Colour
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class KeyboardPicksTest {
    private val app: Context get() = RuntimeEnvironment.getApplication()
    private val red = Colour.oklch(0.6, 0.2, 30.0)

    @Before fun clean() {
        app.getSharedPreferences("keyboard_pick", Context.MODE_PRIVATE).edit().clear().commit()
        KeyboardPicks.cancel(app)
    }

    @Test fun aPickGoesToTheTokenThatAskedOnce() {
        KeyboardPicks.begin(app, "t1")
        assertEquals("t1", KeyboardPicks.waiting.value)
        assertEquals(KeyboardPicks.Taken.Waiting, KeyboardPicks.take(app, "t1"))
        assertTrue(KeyboardPicks.done(app, red))
        assertNull(KeyboardPicks.waiting.value)
        assertEquals(KeyboardPicks.Taken.None, KeyboardPicks.take(app, "other"))
        assertTrue(KeyboardPicks.take(app, "t1") is KeyboardPicks.Taken.Picked)
        assertEquals(KeyboardPicks.Taken.None, KeyboardPicks.take(app, "t1"))
    }

    @Test fun withNobodyWaitingAPickIsThePersonsOwn() {
        assertFalse(KeyboardPicks.done(app, red))
    }

    @Test fun anOrdinaryPickEndsAnOpenWaitButKeepsAColourAlreadyPicked() {
        KeyboardPicks.begin(app, "t1")
        KeyboardPicks.cancel(app)
        assertEquals(KeyboardPicks.Taken.None, KeyboardPicks.take(app, "t1"))

        KeyboardPicks.begin(app, "t2")
        KeyboardPicks.done(app, red)
        KeyboardPicks.cancel(app)
        assertTrue(KeyboardPicks.take(app, "t2") is KeyboardPicks.Taken.Picked)
    }

    @Test fun aWaitEndsAfterItsTime() {
        KeyboardPicks.begin(app, "t1")
        app.getSharedPreferences("keyboard_pick", Context.MODE_PRIVATE).edit()
            .putLong("since", System.currentTimeMillis() - ChromaWire.PICK_WAIT_MS - 1).commit()
        assertFalse(KeyboardPicks.active(app))
        assertEquals(KeyboardPicks.Taken.None, KeyboardPicks.take(app, "t1"))
        assertNull(KeyboardPicks.waiting.value)
    }

    @Test fun aWaitOutlivesTheProcess() {
        KeyboardPicks.begin(app, "t1")
        // What a restart leaves: the file, and nothing in memory.
        KeyboardPicks.cancelInMemoryForTest()
        assertNull(KeyboardPicks.waiting.value)
        KeyboardPicks.restore(app)
        assertEquals("t1", KeyboardPicks.waiting.value)
    }
}
