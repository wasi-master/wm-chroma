package com.wasimaster.wmchroma.compat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import com.wasimaster.wmchroma.PickedFile
import com.wasimaster.wmchroma.Wiring
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

// Android's way of asking for a photo or a file, over the platform's file chooser.

/**
 * A file the person chose. A screen keeps it as text, so the last few are kept here to be found
 * again by it.
 */
class Uri private constructor(private val id: Int, val file: PickedFile) {
    override fun toString(): String = "picked:$id"

    companion object {
        private const val KEPT = 6
        private val picked = ArrayDeque<Uri>()
        private var next = 0

        fun of(file: PickedFile): Uri = Uri(next++, file).also {
            picked += it
            if (picked.size > KEPT) picked.removeFirst()
        }

        /** The file [text] stands for; null once enough others have been chosen since. */
        fun parse(text: String): Uri? = picked.firstOrNull { it.toString() == text }
    }
}

object ActivityResultContracts {
    class PickVisualMedia { object ImageOnly }
}

class PickVisualMediaRequest(@Suppress("UNUSED_PARAMETER") kind: ActivityResultContracts.PickVisualMedia.ImageOnly)

/** What Skia can read. */
private val PICTURES = listOf("jpg", "jpeg", "png", "webp", "gif", "bmp")

class PhotoLauncher internal constructor(private val scope: CoroutineScope, private val done: (Uri?) -> Unit) {
    private var open = false

    @Suppress("UNUSED_PARAMETER")
    fun launch(request: PickVisualMediaRequest) {
        if (open) return
        open = true
        scope.launch {
            try {
                done(Wiring.platform.openFiles(PICTURES).firstOrNull()?.let { Uri.of(it) })
            } finally {
                open = false
            }
        }
    }
}

@Suppress("UNUSED_PARAMETER")
@Composable
fun rememberLauncherForActivityResult(contract: ActivityResultContracts.PickVisualMedia, onResult: (Uri?) -> Unit): PhotoLauncher {
    val scope = rememberCoroutineScope()
    val latest by rememberUpdatedState(onResult)
    return remember { PhotoLauncher(scope) { latest(it) } }
}
