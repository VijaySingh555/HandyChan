package net.rathour.handychan.data

data class Board(
    val code: String,
    val title: String,
    val worksafe: Boolean,
    val category: String
)

enum class MediaKind { IMAGE, GIF, VIDEO, OTHER, NONE }

data class Post(
    val no: Long,
    val resto: Long,
    val time: Long,
    val name: String,
    val trip: String,
    val subject: String,
    val comment: String,
    val filename: String,
    val ext: String,
    val tim: Long,
    val w: Int,
    val h: Int,
    val fsize: Long,
    val spoiler: Boolean,
    val capcode: String,
    val posterId: String,
    val country: String,
    val replies: Int,
    val images: Int,
    val sticky: Boolean,
    val closed: Boolean,
    val lastModified: Long
) {
    val hasFile: Boolean get() = tim > 0L && ext.isNotEmpty()

    val kind: MediaKind
        get() {
            if (!hasFile) return MediaKind.NONE
            return when (ext.lowercase()) {
                ".jpg", ".jpeg", ".png", ".webp" -> MediaKind.IMAGE
                ".gif" -> MediaKind.GIF
                ".webm", ".mp4" -> MediaKind.VIDEO
                else -> MediaKind.OTHER
            }
        }

    /** True for files the gallery and viewer can show. */
    val isMedia: Boolean
        get() = kind == MediaKind.IMAGE || kind == MediaKind.GIF || kind == MediaKind.VIDEO

    val isOp: Boolean get() = resto == 0L

    fun fullUrl(board: String): String = "https://i.4cdn.org/$board/$tim$ext"
    fun thumbUrl(board: String): String = "https://i.4cdn.org/$board/${tim}s.jpg"
}

data class ThreadData(
    val board: String,
    val no: Long,
    val posts: List<Post>,
    val fetchedAt: Long
) {
    val media: List<Post> get() = posts.filter { it.isMedia }
}

data class Bookmark(
    val board: String,
    val no: Long,
    val subject: String,
    val tim: Long,
    val replies: Int,
    val seen: Int,
    val dead: Boolean
) {
    val newReplies: Int get() = if (replies > seen) replies - seen else 0
    fun thumbUrl(): String? = if (tim > 0L) "https://i.4cdn.org/$board/${tim}s.jpg" else null
}
