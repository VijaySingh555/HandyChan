package net.rathour.handychan.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.reflect.KProperty

/** A preference that is also Compose state, so the UI updates when it changes. */
class Pref<T : Any>(private val key: String, private val default: T) {
    private val state = mutableStateOf(default)
    private var sp: SharedPreferences? = null

    fun attach(prefs: SharedPreferences) {
        sp = prefs
        state.value = read(prefs)
    }

    @Suppress("UNCHECKED_CAST")
    private fun read(prefs: SharedPreferences): T {
        val d: Any = default
        val v: Any = when (d) {
            is Boolean -> prefs.getBoolean(key, d)
            is Int -> prefs.getInt(key, d)
            is String -> prefs.getString(key, d) ?: d
            else -> d
        }
        return v as T
    }

    operator fun getValue(thisRef: Any?, property: KProperty<*>): T = state.value

    operator fun setValue(thisRef: Any?, property: KProperty<*>, value: T) {
        state.value = value
        val e = sp?.edit() ?: return
        when (value) {
            is Boolean -> e.putBoolean(key, value)
            is Int -> e.putInt(key, value)
            is String -> e.putString(key, value)
            else -> {}
        }
        e.apply()
    }
}

object Settings {
    private val all = ArrayList<Pref<*>>()

    private fun <T : Any> pref(key: String, default: T): Pref<T> {
        val p = Pref(key, default)
        all.add(p)
        return p
    }

    // Appearance
    var theme: String by pref("theme", "system")            // system, light, dark, mellow, oled
    var postTextSize: Int by pref("post_text_size", 15)

    // Boards
    var pinned: String by pref("pinned", "g,a,v,sci")
    var showNsfw: Boolean by pref("show_nsfw", false)
    var catalogColumns: Int by pref("catalog_columns", 2)
    var catalogSort: String by pref("catalog_sort", "bump")

    // Media
    var videoAutoplay: Boolean by pref("video_autoplay", true)
    var videoLoop: Boolean by pref("video_loop", true)
    var videoMuted: Boolean by pref("video_muted", true)
    var galleryColumns: Int by pref("gallery_columns", 3)

    // Downloads
    var dlTreeUri: String by pref("dl_tree_uri", "")
    var dlSubfolder: String by pref("dl_subfolder", "HandyChan")
    var dlOriginalNames: Boolean by pref("dl_original_names", true)
    var dlThreadFolders: Boolean by pref("dl_thread_folders", true)

    // Cache of boards.json so the board list works offline
    var boardsCache: String by pref("boards_cache", "")

    private var started = false

    fun init(context: Context) {
        if (started) return
        started = true
        val sp = context.getSharedPreferences("handychan", Context.MODE_PRIVATE)
        for (p in all) p.attach(sp)
    }

    // ----- pinned boards helpers -----

    val pinnedList: List<String>
        get() = pinned.split(',').map { it.trim() }.filter { it.isNotEmpty() }

    fun isPinned(code: String): Boolean = pinnedList.contains(code)

    fun togglePin(code: String) {
        val list = pinnedList.toMutableList()
        if (list.contains(code)) list.remove(code) else list.add(code)
        pinned = list.joinToString(",")
    }

    fun movePin(code: String, delta: Int) {
        val list = pinnedList.toMutableList()
        val i = list.indexOf(code)
        if (i < 0) return
        val j = i + delta
        if (j < 0 || j >= list.size) return
        val tmp = list[i]
        list[i] = list[j]
        list[j] = tmp
        pinned = list.joinToString(",")
    }
}
