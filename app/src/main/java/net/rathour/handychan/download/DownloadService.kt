package net.rathour.handychan.download

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import net.rathour.handychan.MainActivity
import net.rathour.handychan.data.Http
import net.rathour.handychan.data.Post
import okhttp3.Request
import java.io.IOException
import java.io.OutputStream
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.CoroutineContext

class DownloadService : Service() {

    private class Item(val tim: Long, val ext: String, val name: String)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null

    private val done = AtomicInteger()
    private val skipped = AtomicInteger()
    private val failed = AtomicInteger()
    @Volatile private var total = 0
    @Volatile private var label = ""
    @Volatile private var lastNotify = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent.action == ACTION_CANCEL) {
            job?.cancel()
            return START_NOT_STICKY
        }

        ensureChannel()
        val board = intent.getStringExtra(EXTRA_BOARD) ?: ""
        val thread = intent.getLongExtra(EXTRA_THREAD, 0L)
        val sub = intent.getStringExtra(EXTRA_SUB) ?: ""
        val tree = intent.getStringExtra(EXTRA_TREE) ?: ""
        val original = intent.getBooleanExtra(EXTRA_ORIGINAL, true)
        val tims = intent.getLongArrayExtra(EXTRA_TIMS) ?: LongArray(0)
        val exts = intent.getStringArrayExtra(EXTRA_EXTS) ?: emptyArray()
        val names = intent.getStringArrayExtra(EXTRA_NAMES) ?: emptyArray()

        startForegroundCompat(buildNotification("Starting", 0, 0, true))

        if (job?.isActive == true) return START_NOT_STICKY

        val items = ArrayList<Item>()
        for (i in tims.indices) {
            if (i < exts.size && i < names.size) items.add(Item(tims[i], exts[i], names[i]))
        }
        total = items.size
        label = if (thread > 0L) "/$board/ $thread" else "/$board/"
        done.set(0)
        skipped.set(0)
        failed.set(0)
        lastNotify = 0L
        DownloadState.status.value = DlStatus(running = true, label = label, total = total)

        job = scope.launch { runDownload(board, sub, tree, original, items) }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private suspend fun runDownload(
        board: String,
        sub: String,
        tree: String,
        original: Boolean,
        items: List<Item>
    ) {
        val sink = FileSink(applicationContext, tree, sub)
        val problem = sink.prepare()
        if (problem != null) {
            finish(problem, false)
            return
        }

        var cancelled = false
        try {
            val gate = Semaphore(3)
            coroutineScope {
                items.map { item ->
                    async {
                        gate.withPermit {
                            val name = fileName(item, original)
                            if (sink.has(name)) {
                                skipped.incrementAndGet()
                            } else if (downloadOne(item, board, name, sink)) {
                                done.incrementAndGet()
                            } else {
                                failed.incrementAndGet()
                            }
                            report(false)
                        }
                    }
                }.awaitAll()
            }
        } catch (e: CancellationException) {
            cancelled = true
        }

        val d = done.get()
        val s = skipped.get()
        val f = failed.get()
        val sb = StringBuilder()
        sb.append(if (cancelled) "Stopped. " else "")
        sb.append("Saved ").append(d).append(if (d == 1) " file" else " files")
        if (s > 0) sb.append(", skipped ").append(s).append(" already there")
        if (f > 0) sb.append(", ").append(f).append(" failed")
        finish(sb.toString(), true)
    }

    private fun fileName(item: Item, original: Boolean): String {
        val ext = item.ext.lowercase()
        if (!original || item.name.isBlank()) return "${item.tim}$ext"
        val clean = FileSink.sanitize(item.name)
        if (clean.isEmpty()) return "${item.tim}$ext"
        return "${item.tim}_$clean$ext"
    }

    private suspend fun downloadOne(item: Item, board: String, name: String, sink: FileSink): Boolean {
        val ctx = currentCoroutineContext()
        val url = "https://i.4cdn.org/$board/${item.tim}${item.ext}"
        var attempt = 0
        while (attempt < 3) {
            try {
                sink.write(name, FileSink.mimeFor(item.ext), FileSink.isVideoExt(item.ext)) { out ->
                    fetch(url, out, ctx)
                }
                return true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                attempt++
                if (attempt >= 3) return false
                delay(800L * attempt)
            }
        }
        return false
    }

    private fun fetch(url: String, out: OutputStream, ctx: CoroutineContext) {
        val req = Request.Builder().url(url).build()
        Http.client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
            val body = resp.body ?: throw IOException("Empty reply")
            body.byteStream().use { input ->
                val buf = ByteArray(32 * 1024)
                while (true) {
                    ctx.ensureActive()
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                }
            }
        }
    }

    private fun report(force: Boolean) {
        val now = System.currentTimeMillis()
        val processed = done.get() + skipped.get() + failed.get()
        DownloadState.status.value = DlStatus(
            running = true,
            label = label,
            total = total,
            done = done.get(),
            skipped = skipped.get(),
            failed = failed.get()
        )
        if (!force && now - lastNotify < 500L && processed < total) return
        lastNotify = now
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID, buildNotification("$label: $processed of $total", processed, total, true))
    }

    private fun finish(message: String, showCounts: Boolean) {
        DownloadState.status.value = DlStatus(
            running = false,
            finished = true,
            label = label,
            total = total,
            done = if (showCounts) done.get() else 0,
            skipped = if (showCounts) skipped.get() else 0,
            failed = if (showCounts) failed.get() else 0,
            message = message
        )
        Handler(Looper.getMainLooper()).post {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(NOTIF_ID, buildFinalNotification(message))
            stopSelf()
        }
    }

    private fun startForegroundCompat(n: Notification) {
        val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0
        ServiceCompat.startForeground(this, NOTIF_ID, n, type)
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL, "Downloads", NotificationManager.IMPORTANCE_LOW)
                )
            }
        }
    }

    private fun openAppIntent(): PendingIntent {
        val i = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(this, 0, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    private fun buildNotification(text: String, progress: Int, max: Int, ongoing: Boolean): Notification {
        val cancel = PendingIntent.getService(
            this, 1,
            Intent(this, DownloadService::class.java).setAction(ACTION_CANCEL),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val b = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("HandyChan download")
            .setContentText(text)
            .setOngoing(ongoing)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent())
            .addAction(0, "Cancel", cancel)
        if (max > 0) b.setProgress(max, progress, false) else b.setProgress(0, 0, true)
        return b.build()
    }

    private fun buildFinalNotification(text: String): Notification {
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("HandyChan download")
            .setContentText(text)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent())
            .build()
    }

    companion object {
        const val ACTION_CANCEL = "net.rathour.handychan.CANCEL_DOWNLOAD"
        private const val EXTRA_BOARD = "board"
        private const val EXTRA_THREAD = "thread"
        private const val EXTRA_SUB = "sub"
        private const val EXTRA_TREE = "tree"
        private const val EXTRA_ORIGINAL = "original"
        private const val EXTRA_TIMS = "tims"
        private const val EXTRA_EXTS = "exts"
        private const val EXTRA_NAMES = "names"
        private const val CHANNEL = "downloads"
        private const val NOTIF_ID = 41

        /** Starts a download. Returns an error message, or null when it started. */
        fun start(
            context: Context,
            board: String,
            threadNo: Long,
            posts: List<Post>,
            subPath: String,
            treeUri: String,
            originalNames: Boolean
        ): String? {
            val files = posts.filter { it.hasFile }
            if (files.isEmpty()) return "Nothing to download."
            if (DownloadState.status.value.running) return "A download is already running."
            if (Build.VERSION.SDK_INT < 29 && treeUri.isEmpty()) {
                return "Choose a download folder in settings first."
            }
            val i = Intent(context, DownloadService::class.java)
            i.putExtra(EXTRA_BOARD, board)
            i.putExtra(EXTRA_THREAD, threadNo)
            i.putExtra(EXTRA_SUB, subPath)
            i.putExtra(EXTRA_TREE, treeUri)
            i.putExtra(EXTRA_ORIGINAL, originalNames)
            i.putExtra(EXTRA_TIMS, LongArray(files.size) { files[it].tim })
            i.putExtra(EXTRA_EXTS, Array(files.size) { files[it].ext })
            i.putExtra(EXTRA_NAMES, Array(files.size) { files[it].filename })
            DownloadState.status.value = DlStatus(running = true, label = "/$board/", total = files.size)
            ContextCompat.startForegroundService(context, i)
            return null
        }
    }
}
