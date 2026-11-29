package com.wasimaster.wmchroma.prefs

/** Where an app keeps its settings as text: a file on the desktop, the browser's own storage. */
interface KeyValueStore {
    fun get(key: String): String?

    /** Keeps [value] under [key]; null removes it. */
    fun put(key: String, value: String?)
}

/**
 * Android's SharedPreferences over a [KeyValueStore], as far as [PrefStore] uses it. A value
 * that cannot be read as the kind asked for gives the default.
 */
class SharedPreferences(private val store: KeyValueStore) {
    fun getBoolean(key: String, default: Boolean): Boolean = store.get(key)?.toBooleanStrictOrNull() ?: default
    fun getInt(key: String, default: Int): Int = store.get(key)?.toIntOrNull() ?: default
    fun getFloat(key: String, default: Float): Float = store.get(key)?.toFloatOrNull()?.takeIf { it.isFinite() } ?: default
    fun getString(key: String, default: String?): String? = store.get(key) ?: default
    fun edit(): Editor = Editor(store)

    class Editor(private val store: KeyValueStore) {
        private val changes = LinkedHashMap<String, String>()

        fun putBoolean(key: String, value: Boolean) { changes[key] = value.toString() }
        fun putInt(key: String, value: Int) { changes[key] = value.toString() }
        fun putFloat(key: String, value: Float) { changes[key] = value.toString() }
        fun putString(key: String, value: String) { changes[key] = value }
        fun apply() = changes.forEach { (key, value) -> store.put(key, value) }
    }
}
