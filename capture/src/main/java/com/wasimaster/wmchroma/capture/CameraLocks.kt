package com.wasimaster.wmchroma.capture

import android.hardware.camera2.CaptureRequest
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.CameraControl

/**
 * Holds the camera's exposure and white balance where they are, so readings of different
 * surfaces compare under the same settings. Asked of Camera2 directly, because CameraX has no
 * lock of its own. Returns false where the camera refuses.
 */
object CameraLocks {
    @androidx.annotation.OptIn(ExperimentalCamera2Interop::class)
    fun set(control: CameraControl?, locked: Boolean): Boolean {
        control ?: return false
        return runCatching {
            val c2 = Camera2CameraControl.from(control)
            c2.setCaptureRequestOptions(
                CaptureRequestOptions.Builder()
                    .setCaptureRequestOption(CaptureRequest.CONTROL_AE_LOCK, locked)
                    .setCaptureRequestOption(CaptureRequest.CONTROL_AWB_LOCK, locked)
                    .build(),
            )
            true
        }.getOrDefault(false)
    }
}
