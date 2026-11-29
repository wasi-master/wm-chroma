// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/common/Query.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import com.wasimaster.wmchroma.data.ChromaStore
import com.wasimaster.wmchroma.ui.LocalHost
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A store read that is read again whenever the store changes or a key does, off the main
 * thread. Starts at [initial] so the first frame never waits on the disk.
 */
@Composable
fun <T> rememberQuery(initial: T, vararg keys: Any?, query: (ChromaStore) -> T): State<T> {
    val store = LocalHost.current.store
    val version by store.changes.collectAsState()
    return produceState(initial, version, *keys) {
        value = withContext(Dispatchers.Default) { runCatching { query(store) }.getOrDefault(value) }
    }
}
