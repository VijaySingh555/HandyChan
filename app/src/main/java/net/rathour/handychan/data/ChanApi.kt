package net.rathour.handychan.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

class ChanException(message: String) : Exception(message)

object ThreadCache {
    private val map = HashMap<String, ThreadData>()

    @Synchronized
    fun put(t: ThreadData) {
        map["${t.board}/${t.no}"] = t
    }

    @Synchronized
    fun get(board: String, no: Long): ThreadData? = map["$board/$no"]
}

/**
 * Read-only client for the public 4chan JSON API (a.4cdn.org).
 * Requests are spaced at least a little over a second apart, as the API rules ask.
 */
object ChanApi {
    private const val API = "https://a.4cdn.org"
    private const val MIN_GAP_MS = 1100L

    private val gate = Mutex()
    private var lastRequest = 0L

    private var boardsMemory: List<Board>? = null

    private suspend fun getText(url: String): String {
        gate.withLock {
            val wait = MIN_GAP_MS - (System.currentTimeMillis() - lastRequest)
            if (wait > 0) delay(wait)
            lastRequest = System.currentTimeMillis()
        }
        return withContext(Dispatchers.IO) {
            val req = Request.Builder().url(url).build()
            Http.client.newCall(req).execute().use { resp ->
                if (resp.code == 404) {
                    throw ChanException("Not found (404). It may have been deleted or archived.")
                }
                if (!resp.isSuccessful) {
                    throw ChanException("The server answered ${resp.code}.")
                }
                val body = resp.body ?: throw ChanException("The server sent an empty reply.")
                body.string()
            }
        }
    }

    // ----- boards -----

    suspend fun boards(forceRefresh: Boolean = false): List<Board> {
        val cached = boardsMemory
        if (cached != null && !forceRefresh) return cached
        try {
            val text = getText("$API/boards.json")
            val list = withContext(Dispatchers.Default) { parseBoards(text) }
            boardsMemory = list
            Settings.boardsCache = text
            return list
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            val saved = Settings.boardsCache
            if (saved.isNotEmpty()) {
                try {
                    val list = parseBoards(saved)
                    boardsMemory = list
                    return list
                } catch (ignored: Exception) {
                }
            }
            throw e
        }
    }

    private fun parseBoards(text: String): List<Board> {
        val arr = JSONObject(text).getJSONArray("boards")
        val out = ArrayList<Board>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val code = o.optString("board")
            if (code.isEmpty()) continue
            out.add(
                Board(
                    code = code,
                    title = HtmlText.decodeEntities(o.optString("title", code)),
                    worksafe = o.optInt("ws_board", 0) == 1,
                    category = Categories.of(code)
                )
            )
        }
        return out
    }

    fun boardTitle(code: String): String? = boardsMemory?.firstOrNull { it.code == code }?.title

    // ----- catalogue -----

    suspend fun catalog(board: String): List<Post> {
        val text = getText("$API/$board/catalog.json")
        return withContext(Dispatchers.Default) {
            val pages = JSONArray(text)
            val out = ArrayList<Post>()
            for (p in 0 until pages.length()) {
                val threads = pages.getJSONObject(p).optJSONArray("threads") ?: continue
                for (t in 0 until threads.length()) {
                    out.add(parsePost(threads.getJSONObject(t)))
                }
            }
            out
        }
    }

    // ----- thread -----

    suspend fun thread(board: String, no: Long): ThreadData {
        val text = getText("$API/$board/thread/$no.json")
        val data = withContext(Dispatchers.Default) {
            val arr = JSONObject(text).getJSONArray("posts")
            val posts = ArrayList<Post>(arr.length())
            for (i in 0 until arr.length()) posts.add(parsePost(arr.getJSONObject(i)))
            ThreadData(board, no, posts, System.currentTimeMillis())
        }
        ThreadCache.put(data)
        return data
    }

    // ----- parsing -----

    private fun parsePost(o: JSONObject): Post {
        return Post(
            no = o.optLong("no"),
            resto = o.optLong("resto"),
            time = o.optLong("time"),
            name = HtmlText.decodeEntities(o.optString("name", "Anonymous")),
            trip = o.optString("trip", ""),
            subject = HtmlText.decodeEntities(o.optString("sub", "")),
            comment = o.optString("com", ""),
            filename = HtmlText.decodeEntities(o.optString("filename", "")),
            ext = o.optString("ext", ""),
            tim = o.optLong("tim", 0L),
            w = o.optInt("w", 0),
            h = o.optInt("h", 0),
            fsize = o.optLong("fsize", 0L),
            spoiler = o.optInt("spoiler", 0) == 1,
            capcode = o.optString("capcode", ""),
            posterId = o.optString("id", ""),
            country = o.optString("country_name", ""),
            replies = o.optInt("replies", 0),
            images = o.optInt("images", 0),
            sticky = o.optInt("sticky", 0) == 1,
            closed = o.optInt("closed", 0) == 1,
            lastModified = o.optLong("last_modified", 0L)
        )
    }
}
