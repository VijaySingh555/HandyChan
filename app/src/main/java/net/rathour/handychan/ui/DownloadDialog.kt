package net.rathour.handychan.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import net.rathour.handychan.data.MediaKind
import net.rathour.handychan.data.Post
import net.rathour.handychan.data.Settings
import net.rathour.handychan.download.DlStatus
import net.rathour.handychan.download.DownloadService
import net.rathour.handychan.download.DownloadState

/** Default subfolder path for a thread, built from the settings. */
fun defaultSubfolder(board: String, threadNo: Long): String {
    val base = Settings.dlSubfolder.trim().trim('/')
    val parts = ArrayList<String>()
    if (base.isNotEmpty()) parts.add(base)
    if (Settings.dlThreadFolders) {
        parts.add(board)
        if (threadNo > 0L) parts.add(threadNo.toString())
    }
    return parts.joinToString("/")
}

/** A readable name for the chosen download folder. */
fun folderLabel(): String {
    val s = Settings.dlTreeUri
    if (s.isEmpty()) {
        return if (Build.VERSION.SDK_INT >= 29) "Pictures and Movies (default)" else "No folder chosen"
    }
    val seg = Uri.parse(s).lastPathSegment ?: return "Chosen folder"
    val after = seg.substringAfter(':', "")
    return if (after.isEmpty()) "Internal storage" else after
}

/** Returns a function that opens the system folder picker and stores the choice. */
@Composable
fun rememberFolderPicker(onDone: () -> Unit = {}): () -> Unit {
    val ctx = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri != null) {
            try {
                ctx.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (ignored: Exception) {
            }
            Settings.dlTreeUri = uri.toString()
            onDone()
        }
    }
    return { launcher.launch(null) }
}

/** Returns a function that starts a download, asking for the notification permission first if needed. */
@Composable
fun rememberQuickDownload(): (String, Long, List<Post>, String) -> Unit {
    val ctx = LocalContext.current
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
        val p = pending
        pending = null
        if (p != null) p()
    }
    return { board, threadNo, posts, sub ->
        val go = {
            val err = DownloadService.start(
                ctx, board, threadNo, posts, sub, Settings.dlTreeUri, Settings.dlOriginalNames
            )
            Toast.makeText(ctx, err ?: "Download started", Toast.LENGTH_SHORT).show()
        }
        val needsAsk = Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        if (needsAsk) {
            pending = go
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            go()
        }
    }
}

@Composable
fun DownloadDialog(board: String, threadNo: Long, posts: List<Post>, onDismiss: () -> Unit) {
    val hc = LocalHC.current
    val quick = rememberQuickDownload()
    val pickFolder = rememberFolderPicker()

    var imgs by remember { mutableStateOf(true) }
    var gifs by remember { mutableStateOf(true) }
    var vids by remember { mutableStateOf(true) }
    var sub by remember { mutableStateOf(defaultSubfolder(board, threadNo)) }

    val nImg = posts.count { it.kind == MediaKind.IMAGE }
    val nGif = posts.count { it.kind == MediaKind.GIF }
    val nVid = posts.count { it.kind == MediaKind.VIDEO }
    val picked = posts.filter {
        when (it.kind) {
            MediaKind.IMAGE -> imgs
            MediaKind.GIF -> gifs
            MediaKind.VIDEO -> vids
            else -> false
        }
    }
    val bytes = picked.sumOf { it.fsize }
    val needFolder = Build.VERSION.SDK_INT < 29 && Settings.dlTreeUri.isEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = hc.surface,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text("Download media", color = hc.text, fontSize = 20.sp, fontWeight = FontWeight.Medium)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "${picked.size} files, ${formatSize(bytes)}",
                    color = hc.text,
                    fontSize = 15.sp
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HcChip("Images", imgs, { imgs = !imgs }, count = nImg)
                    HcChip("GIFs", gifs, { gifs = !gifs }, count = nGif)
                    HcChip("Videos", vids, { vids = !vids }, count = nVid)
                }
                OutlinedTextField(
                    value = sub,
                    onValueChange = { sub = it },
                    label = { Text("Subfolder") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Saved inside: " + folderLabel(),
                    color = hc.text2,
                    fontSize = 13.sp
                )
                if (needFolder) {
                    Text(
                        text = "Choose a folder first. This Android version needs one.",
                        color = hc.red,
                        fontSize = 13.sp
                    )
                }
                PillButton(text = "Change folder", onClick = pickFolder)
            }
        },
        confirmButton = {
            PillButton(
                text = "Download",
                filled = true,
                enabled = picked.isNotEmpty() && !needFolder,
                onClick = {
                    quick(board, threadNo, picked, sub)
                    onDismiss()
                }
            )
        },
        dismissButton = {
            PillButton(text = "Cancel", onClick = onDismiss)
        }
    )
}

/** Shows progress of the running download, and the result until it is dismissed. */
@Composable
fun DownloadBanner(modifier: Modifier = Modifier) {
    val hc = LocalHC.current
    val ctx = LocalContext.current
    val st by DownloadState.status.collectAsState()
    if (!st.running && !st.finished) return

    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(shape)
            .background(hc.surface2)
            .border(BorderStroke(1.dp, hc.outline), shape)
            .padding(12.dp)
    ) {
        if (st.running) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Downloading " + st.label + ": " + st.processed + " of " + st.total,
                    color = hc.text,
                    fontSize = 14.sp,
                    modifier = Modifier.weight(1f)
                )
                PillButton(text = "Cancel", onClick = { cancelDownload(ctx) })
            }
            Spacer(Modifier.height(8.dp))
            val frac = if (st.total > 0) st.processed.toFloat() / st.total.toFloat() else 0f
            LinearProgressIndicator(
                progress = { frac },
                modifier = Modifier.fillMaxWidth(),
                color = hc.primary,
                trackColor = hc.surface3
            )
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = st.message,
                    color = if (st.failed > 0) hc.red else hc.text,
                    fontSize = 14.sp,
                    modifier = Modifier.weight(1f)
                )
                PillButton(text = "Dismiss", onClick = { DownloadState.status.value = DlStatus() })
            }
        }
    }
}

private fun cancelDownload(ctx: Context) {
    try {
        ctx.startService(Intent(ctx, DownloadService::class.java).setAction(DownloadService.ACTION_CANCEL))
    } catch (ignored: Exception) {
    }
}
