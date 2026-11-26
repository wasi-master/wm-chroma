package com.wasimaster.wmchroma.system

import android.content.Context
import com.wasimaster.wmchroma.settings.S
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ChromaBackupAgentTest {
    private val sp get() = RuntimeEnvironment.getApplication().getSharedPreferences("backup-test", Context.MODE_PRIVATE)

    @Test fun androidsBackupIsOffUntilTurnedOn() {
        sp.edit().clear().commit()
        assertFalse(ChromaBackupAgent.optedIn(sp))
        sp.edit().putBoolean(S.androidBackup.key, true).commit()
        assertTrue(ChromaBackupAgent.optedIn(sp))
    }

    @Test fun aRestoreDoesNotCarryRootOrThisPhonesSettings() {
        sp.edit().clear()
            .putBoolean(S.root.key, true)
            .putBoolean(S.keyboardLink.key, false)
            .putBoolean(S.androidBackup.key, true)
            .putBoolean(S.haptics.key, false)
            .commit()
        ChromaBackupAgent.scrub(sp)
        assertFalse(sp.contains(S.root.key))
        assertFalse(sp.contains(S.keyboardLink.key))
        // The person's own settings come across, and the backup they asked for stays on.
        assertTrue(sp.contains(S.haptics.key))
        assertTrue(sp.getBoolean(S.androidBackup.key, false))
    }
}
