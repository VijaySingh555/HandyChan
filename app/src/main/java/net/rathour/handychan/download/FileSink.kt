package net.rathour.handychan.download

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.documentfile.provider.DocumentFile
import java.io.IOException
import java.io.OutputStream
import java.util.Collections

/**
 * Writes downloaded files either into a folder the user picked (Storage Access Framework)
 * or, on Android 10 and newer, into Pictures and Movies through MediaStore.
 */
class FileSink(
    private val ctx: Context,
    private val treeUri: String,
    subPath: String
) {
    private val resolver = ctx.contentResolver
    private val useTree = treeUri.isNotEmpty()
    private val parts: List<String> = subPath.split('/').map { sanitize(it) }.filter { it.isNotEmpty() }
    private val relative: String = parts.joinToString("/")
    private var dir: DocumentFile? = null
    private val existing: MutableSet<String> = Collections.synchronizedSet(HashSet<String>())
    private val createLock = Any()

    /** Returns an error message, or null when ready. */
    fun prepare(): String? {
        if (useTree) {
            var d: DocumentFile = DocumentFile.fromTreeUri(ctx, Uri.parse(treeUri))
                ?: return "The download folder is not available. Choose it again in settings."
            if (!d.canWrite()) return "HandyChan cannot write to that folder. Choose it again in settings."
            for (p in parts) {
                val found = d.findFile(p)
                d = if (found != null && found.isDirectory) {
                    found
                } else {
                    d.createDirectory(p) ?: return "Could not create the folder \"$p\"."
                }
            }
            dir = d
            for (f in d.listFiles()) {
                val n = f.name
                if (n != null) existing.add(n)
            }
            return null
        }
        if (Build.VERSION.SDK_INT < 29) return "Choose a download folder in settings first."
        loadExistingMediaStore()
        return null
    }

    fun has(name: String): Boolean = existing.contains(name)

    /** Creates the file and lets [copy] fill it. A half-written file is removed if anything fails. */
    fun write(name: String, mime: String, isVideo: Boolean, copy: (OutputStream) -> Unit) {
        if (useTree) {
            writeTree(name, mime, copy)
        } else if (Build.VERSION.SDK_INT >= 29) {
            writeMediaStore(name, mime, isVideo, copy)
        } else {
            throw IOException("No download folder chosen")
        }
        existing.add(name)
    }

    private fun writeTree(name: String, mime: String, copy: (OutputStream) -> Unit) {
        val d = dir ?: throw IOException("Folder not ready")
        val f = synchronized(createLock) { d.createFile(mime, name) }
            ?: throw IOException("Could not create $name")
        try {
            val out = resolver.openOutputStream(f.uri) ?: throw IOException("Could not open $name")
            out.use { copy(it) }
        } catch (e: Throwable) {
            try {
                f.delete()
            } catch (ignored: Exception) {
            }
            throw e
        }
    }

    @RequiresApi(29)
    private fun collection(isVideo: Boolean): Uri =
        if (isVideo) MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        else MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)

    private fun basePath(isVideo: Boolean): String {
        val top = if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
        return if (relative.isEmpty()) "$top/" else "$top/$relative/"
    }

    @RequiresApi(29)
    private fun loadExistingMediaStore() {
        for (isVideo in listOf(false, true)) {
            try {
                val cursor = resolver.query(
                    collection(isVideo),
                    arrayOf(MediaStore.MediaColumns.DISPLAY_NAME),
                    "${MediaStore.MediaColumns.RELATIVE_PATH}=?",
                    arrayOf(basePath(isVideo)),
                    null
                )
                cursor?.use { c ->
                    while (c.moveToNext()) {
                        val n = c.getString(0)
                        if (n != null) existing.add(n)
                    }
                }
            } catch (ignored: Exception) {
            }
        }
    }

    @RequiresApi(29)
    private fun writeMediaStore(name: String, mime: String, isVideo: Boolean, copy: (OutputStream) -> Unit) {
        val values = ContentValues()
        values.put(MediaStore.MediaColumns.DISPLAY_NAME, name)
        values.put(MediaStore.MediaColumns.MIME_TYPE, mime)
        values.put(MediaStore.MediaColumns.RELATIVE_PATH, basePath(isVideo))
        values.put(MediaStore.MediaColumns.IS_PENDING, 1)
        val uri = resolver.insert(collection(isVideo), values)
            ?: throw IOException("Could not create $name")
        try {
            val out = resolver.openOutputStream(uri) ?: throw IOException("Could not open $name")
            out.use { copy(it) }
            val done = ContentValues()
            done.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, done, null, null)
        } catch (e: Throwable) {
            try {
                resolver.delete(uri, null, null)
            } catch (ignored: Exception) {
            }
            throw e
        }
    }

    companion object {
        fun mimeFor(ext: String): String = when (ext.lowercase()) {
            ".jpg", ".jpeg" -> "image/jpeg"
            ".png" -> "image/png"
            ".gif" -> "image/gif"
            ".webp" -> "image/webp"
            ".webm" -> "video/webm"
            ".mp4" -> "video/mp4"
            ".pdf" -> "application/pdf"
            else -> "application/octet-stream"
        }

        fun isVideoExt(ext: String): Boolean {
            val e = ext.lowercase()
            return e == ".webm" || e == ".mp4"
        }

        private val badChars = Regex("[\\\\/:*?\"<>|\\u0000-\\u001f]")

        fun sanitize(s: String): String {
            var t = badChars.replace(s, "_").trim().trim('.')
            if (t.length > 80) t = t.substring(0, 80)
            return t
        }
    }
}
