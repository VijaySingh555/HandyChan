package net.rathour.handychan.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONArray
import org.json.JSONObject

object Bookmarks {
    val list = mutableStateListOf<Bookmark>()
    private var sp: SharedPreferences? = null

    fun init(context: Context) {
        if (sp != null) return
        val prefs = context.getSharedPreferences("handychan_bookmarks", Context.MODE_PRIVATE)
        sp = prefs
        val text = prefs.getString("items", "") ?: ""
        if (text.isEmpty()) return
        try {
            val arr = JSONArray(text)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    Bookmark(
                        board = o.getString("board"),
                        no = o.getLong("no"),
                        subject = o.optString("subject", ""),
                        tim = o.optLong("tim", 0L),
                        replies = o.optInt("replies", 0),
                        seen = o.optInt("seen", 0),
                        dead = o.optBoolean("dead", false)
                    )
                )
            }
        } catch (ignored: Exception) {
        }
    }

    private fun save() {
        val arr = JSONArray()
        for (b in list) {
            val o = JSONObject()
            o.put("board", b.board)
            o.put("no", b.no)
            o.put("subject", b.subject)
            o.put("tim", b.tim)
            o.put("replies", b.replies)
            o.put("seen", b.seen)
            o.put("dead", b.dead)
            arr.put(o)
        }
        sp?.edit()?.putString("items", arr.toString())?.apply()
    }

    fun find(board: String, no: Long): Bookmark? = list.firstOrNull { it.board == board && it.no == no }

    fun isBookmarked(board: String, no: Long): Boolean = find(board, no) != null

    fun add(b: Bookmark) {
        if (find(b.board, b.no) != null) return
        list.add(0, b)
        save()
    }

    fun remove(board: String, no: Long) {
        val i = list.indexOfFirst { it.board == board && it.no == no }
        if (i >= 0) {
            list.removeAt(i)
            save()
        }
    }

    fun update(board: String, no: Long, replies: Int, markSeen: Boolean, dead: Boolean) {
        val i = list.indexOfFirst { it.board == board && it.no == no }
        if (i < 0) return
        val old = list[i]
        list[i] = old.copy(
            replies = replies,
            seen = if (markSeen) replies else old.seen,
            dead = dead
        )
        save()
    }
}
