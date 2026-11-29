package com.wasimaster.wmchroma.system

import com.wasimaster.wmchroma.Platform
import com.wasimaster.wmchroma.PickedFile
import com.wasimaster.wmchroma.Wiring
import com.wasimaster.wmchroma.engine.icc.IccException
import com.wasimaster.wmchroma.engine.icc.IccProfile
import com.wasimaster.wmchroma.engine.parse.Cmyk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** The phone's PrinterProfile, with the profile kept by the platform. See it for what it is for. */
object PrinterProfile {
    private const val FILE = "printer.icc"

    /** Larger than any press profile; a file past this is not one. */
    private const val MAX_BYTES = 16 shl 20

    private val current = MutableStateFlow<String?>(null)

    /** The profile's name while one is in use, or null. */
    val name: StateFlow<String?> = current

    /** Puts the kept profile to work, if there is one. */
    suspend fun load(platform: Platform) {
        try {
            use(IccProfile.parse(platform.readKept(FILE) ?: return))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Not readable any more: CMYK is approximate, as with no profile.
        }
    }

    /** Checks [file] is a profile the engine can use, keeps it and puts it to work. Its name, or why it was refused. */
    suspend fun adopt(file: PickedFile): Result<String> = try {
        if (file.bytes.size > MAX_BYTES) throw IccException("The file is too large to be a printer profile")
        val profile = IccProfile.parse(file.bytes)
        Wiring.platform.keep(FILE, file.bytes)
        use(profile)
        Result.success(profile.name)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** Stops using the profile and forgets it: CMYK is approximate again. */
    suspend fun remove() {
        Wiring.platform.keep(FILE, null)
        Cmyk.profile = null
        current.value = null
    }

    private fun use(profile: IccProfile) {
        Cmyk.profile = profile
        current.value = profile.name
    }
}
