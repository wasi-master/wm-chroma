package com.wasimaster.wmchroma

import com.wasimaster.wmchroma.compat.Uri
import com.wasimaster.wmchroma.formats.ShareCode

/** Files and links opened with the app, sent where the phone's InboundActivity sends them. */
object Inbound {
    private val PICTURES = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp")

    /** A picture opens in the photo screen; anything else in import. Nothing is saved until the person says so. */
    fun file(file: PickedFile) {
        if (file.name.substringAfterLast('.', "").lowercase() in PICTURES) {
            Wiring.pendingImage.value = Uri.of(file)
            Wiring.pending.value = Pending.Open("capture/photo")
        } else {
            Wiring.pendingFile.value = file.name to file.bytes
            Wiring.pending.value = Pending.Open("library/import")
        }
    }

    /** A share link or code; false when [text] is neither. */
    fun link(text: String): Boolean {
        if (!ShareCode.mentions(text)) return false
        file(PickedFile("share-code.txt", text.take(100_000).encodeToByteArray()))
        return true
    }
}
