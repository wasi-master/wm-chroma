package com.wasimaster.wmchroma.system

import android.app.backup.BackupAgent
import android.app.backup.BackupDataInput
import android.app.backup.BackupDataOutput
import android.app.backup.FullBackupDataOutput
import android.content.Context
import android.content.SharedPreferences
import android.os.ParcelFileDescriptor
import com.wasimaster.wmchroma.prefs.Portability
import com.wasimaster.wmchroma.settings.S

/**
 * Android's own backup (a Google account's, or a cable to a new phone), which is off until the
 * person turns it on under Settings, Library. While it is off this hands Android nothing, so
 * nothing leaves the phone. What goes when it is on is in res/xml/backup_rules.xml: the library
 * and the settings, never the files that describe this phone.
 *
 * Android runs this in a bare process, without ChromaApp, so it reads the settings file itself.
 */
class ChromaBackupAgent : BackupAgent() {
    // Key-value backup is never used: the manifest says fullBackupOnly.
    override fun onBackup(oldState: ParcelFileDescriptor?, data: BackupDataOutput?, newState: ParcelFileDescriptor?) = Unit
    override fun onRestore(data: BackupDataInput?, appVersionCode: Int, newState: ParcelFileDescriptor?) = Unit

    override fun onFullBackup(data: FullBackupDataOutput) {
        if (optedIn(prefs(this))) super.onFullBackup(data)
    }

    override fun onRestoreFinished() {
        scrub(prefs(this))
    }

    companion object {
        /** PrefStore's file. */
        private fun prefs(context: Context): SharedPreferences = context.getSharedPreferences("prefs", Context.MODE_PRIVATE)

        fun optedIn(sp: SharedPreferences): Boolean = sp.getBoolean(S.androidBackup.key, S.androidBackup.default)

        /**
         * A restored settings file came from another phone: what describes that phone, and what
         * only this phone's owner may decide (root), goes back to its default, as with a settings
         * file. The backup switch stays on, or the first restore would quietly end the backups.
         */
        fun scrub(sp: SharedPreferences) {
            val edit = sp.edit()
            for (s in S.all) if (s.portability != Portability.PORTABLE && s !== S.androidBackup) edit.remove(s.key)
            edit.commit()
        }
    }
}
