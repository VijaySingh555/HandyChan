package net.rathour.handychan.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import net.rathour.handychan.data.Bookmark
import net.rathour.handychan.data.Bookmarks
import net.rathour.handychan.data.ChanApi
import net.rathour.handychan.data.ChanException
import net.rathour.handychan.data.HtmlText
import net.rathour.handychan.data.MediaKind
import net.rathour.handychan.data.Post
import net.rathour.handychan.data.ThreadCache
import net.rathour.handychan.data.ThreadData

private val linkRegex = Regex("href=\"#p(\\d+)\"")

private fun computeBacklinks(posts: List<Post>): Map<Long, List<Long>> {
    val m = HashMap<Long, MutableList<Long>>()
    for (p in posts) {
        for (r in linkRegex.findAll(p.comment)) {
            val target = r.groupValues[1].toLongOrNull() ?: continue
            val list = m.getOrPut(target) { ArrayList() }
            if (!list.contains(p.no)) list.add(p.no)
        }
    }
    return m
}

class ThreadVm(val board: String, val no: Long) : ViewModel() {
    var posts by mutableStateOf<List<Post>>(emptyList())
        private set
    var byNo by mutableStateOf<Map<Long, Post>>(emptyMap())
        private set
    var backlinks by mutableStateOf<Map<Long, List<Long>>>(emptyMap())
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var dead by mutableStateOf(false)
        private set

    init {
        val cached = ThreadCache.get(board, no)
        if (cached != null) setData(cached)
        refresh()
    }

    private fun setData(t: ThreadData) {
        posts = t.posts
        byNo = t.posts.associateBy { it.no }
        backlinks = computeBacklinks(t.posts)
    }

    fun refresh() {
        if (loading) return
        viewModelScope.launch {
            loading = true
            error = null
            try {
                val t = ChanApi.thread(board, no)
                setData(t)
                dead = false
                Bookmarks.update(board, no, replies = maxOf(0, t.posts.size - 1), markSeen = true, dead = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: ChanException) {
                error = e.message
                if (e.message?.contains("404") == true) {
                    dead = true
                    val old = Bookmarks.find(board, no)
                    if (old != null) Bookmarks.update(board, no, replies = old.replies, markSeen = false, dead = true)
                }
            } catch (e: Exception) {
                error = e.message ?: "Could not load the thread."
            }
            loading = false
        }
    }
}

private fun threadUrl(board: String, no: Long) = "https://boards.4chan.org/$board/thread/$no"

@Composable
fun ThreadScreen(
    board: String,
    no: Long,
    onBack: () -> Unit,
    onGallery: () -> Unit,
    onViewer: (Int) -> Unit,
    onOpenThread: (String, Long) -> Unit
) {
    val hc = LocalHC.current
    val ctx = LocalContext.current
    val vm: ThreadVm = viewModel(key = "thread/$board/$no", factory = factoryOf { ThreadVm(board, no) })
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val popups = remember { mutableStateListOf<Long>() }
    var showDownload by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }

    val media = remember(vm.posts) { vm.posts.filter { it.isMedia } }
    val mediaIndex = remember(media) { media.mapIndexed { i, p -> p.no to i }.toMap() }
    val bookmarked = Bookmarks.isBookmarked(board, no)
    val op = vm.posts.firstOrNull()
    val title = when {
        op != null && op.subject.isNotBlank() -> op.subject
        op != null && HtmlText.plain(op.comment).isNotBlank() -> HtmlText.plain(op.comment)
        else -> "Thread $no"
    }

    val onPost: (String) -> Unit = { item ->
        val parts = item.split(":")
        var target = -1L
        if (parts.size >= 2 && parts[0] == "this") {
            target = parts[1].toLongOrNull() ?: -1L
        } else if (parts.size >= 4 && parts[0] == "x") {
            val t = parts[2].toLongOrNull()
            if (t != null) {
                if (parts[1] == board && t == no) {
                    target = parts[3].toLongOrNull() ?: -1L
                } else {
                    onOpenThread(parts[1], t)
                }
            }
        }
        if (target > 0L) {
            if (vm.byNo.containsKey(target)) {
                popups.add(target)
            } else {
                Toast.makeText(ctx, "That post is not in this thread.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(hc.bg)
            .statusBarsPadding()
    ) {
        InnerHeader(
            title = title,
            subtitle = "/$board/ " + no + ", " + vm.posts.size + " posts, " + media.size + " media",
            onBack = onBack,
            actions = {
                IconBtn(
                    icon = Ic.Grid, desc = "Media gallery", onClick = onGallery,
                    enabled = media.isNotEmpty(), size = 40.dp
                )
                IconBtn(
                    icon = Ic.Download, desc = "Download all media", onClick = { showDownload = true },
                    enabled = media.isNotEmpty(), size = 40.dp
                )
                IconBtn(
                    icon = if (bookmarked) Icons.Filled.Star else Icons.Outlined.Star,
                    desc = if (bookmarked) "Remove bookmark" else "Bookmark thread",
                    size = 40.dp,
                    tint = if (bookmarked) hc.primary else hc.text2,
                    onClick = {
                        if (bookmarked) {
                            Bookmarks.remove(board, no)
                        } else {
                            val count = maxOf(0, vm.posts.size - 1)
                            Bookmarks.add(
                                Bookmark(
                                    board = board,
                                    no = no,
                                    subject = title.take(120),
                                    tim = op?.tim ?: 0L,
                                    replies = count,
                                    seen = count,
                                    dead = false
                                )
                            )
                        }
                    }
                )
                Box {
                    IconBtn(icon = Icons.Filled.MoreVert, desc = "More", onClick = { menu = true }, size = 40.dp)
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text("Refresh") },
                            onClick = {
                                menu = false
                                vm.refresh()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Jump to top") },
                            onClick = {
                                menu = false
                                scope.launch { listState.animateScrollToItem(0) }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Jump to bottom") },
                            onClick = {
                                menu = false
                                scope.launch {
                                    if (vm.posts.isNotEmpty()) listState.animateScrollToItem(vm.posts.lastIndex)
                                }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Open in browser") },
                            onClick = {
                                menu = false
                                openInBrowser(ctx, threadUrl(board, no))
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Share link") },
                            onClick = {
                                menu = false
                                val i = Intent(Intent.ACTION_SEND)
                                i.type = "text/plain"
                                i.putExtra(Intent.EXTRA_TEXT, threadUrl(board, no))
                                ctx.startActivity(Intent.createChooser(i, null))
                            }
                        )
                    }
                }
            }
        )

        if (vm.dead) {
            Text(
                text = "This thread is gone (404). Showing the last copy.",
                color = hc.red,
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        } else if (vm.error != null && vm.posts.isNotEmpty()) {
            Text(
                text = vm.error ?: "",
                color = hc.red,
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        Box(Modifier.weight(1f)) {
            when {
                vm.loading && vm.posts.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = hc.primary)
                    }
                }
                vm.error != null && vm.posts.isEmpty() -> {
                    ErrorBox(vm.error ?: "", onRetry = { vm.refresh() })
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding()
                    ) {
                        items(vm.posts, key = { it.no }) { p ->
                            PostCard(
                                board = board,
                                p = p,
                                backlinks = vm.backlinks[p.no] ?: emptyList(),
                                onPost = onPost,
                                onMedia = { onViewer(mediaIndex[p.no] ?: 0) },
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (popups.isNotEmpty()) {
        val top = popups[popups.lastIndex]
        val post = vm.byNo[top]
        Dialog(
            onDismissRequest = { popups.removeAt(popups.lastIndex) },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                if (post != null) {
                    PostCard(
                        board = board,
                        p = post,
                        backlinks = vm.backlinks[post.no] ?: emptyList(),
                        onPost = onPost,
                        onMedia = {
                            val idx = mediaIndex[post.no]
                            popups.clear()
                            if (idx != null) onViewer(idx)
                        }
                    )
                }
            }
        }
    }

    if (showDownload) {
        DownloadDialog(board = board, threadNo = no, posts = media, onDismiss = { showDownload = false })
    }
}

fun openInBrowser(ctx: android.content.Context, url: String) {
    try {
        val i = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER)
        i.data = Uri.parse(url)
        ctx.startActivity(i)
    } catch (e: Exception) {
        try {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e2: Exception) {
            Toast.makeText(ctx, "No browser found.", Toast.LENGTH_SHORT).show()
        }
    }
}

@Composable
fun PostCard(
    board: String,
    p: Post,
    backlinks: List<Long>,
    onPost: (String) -> Unit,
    onMedia: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hc = LocalHC.current
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (p.isOp) hc.surface2 else hc.surface)
            .border(BorderStroke(1.dp, if (p.isOp) hc.outline2 else hc.outline), shape)
            .padding(12.dp)
    ) {
        val head = buildAnnotatedString {
            pushStyle(SpanStyle(color = hc.greentext, fontWeight = FontWeight.SemiBold))
            append(p.name)
            pop()
            if (p.trip.isNotEmpty()) {
                pushStyle(SpanStyle(color = hc.text2))
                append(" " + p.trip)
                pop()
            }
            if (p.capcode.isNotEmpty()) {
                pushStyle(SpanStyle(color = hc.red))
                append(" ## " + p.capcode.replaceFirstChar { it.uppercase() })
                pop()
            }
            if (p.posterId.isNotEmpty()) {
                pushStyle(SpanStyle(color = hc.text2))
                append("  ID: " + p.posterId)
                pop()
            }
        }
        Row(verticalAlignment = Alignment.Top) {
            Text(
                text = head,
                fontSize = 14.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Column(horizontalAlignment = Alignment.End) {
                Text(text = "No." + p.no, color = hc.text2, fontSize = 12.sp)
                Text(text = relTime(p.time), color = hc.text2, fontSize = 12.sp)
            }
        }

        if (p.subject.isNotBlank()) {
            Text(
                text = p.subject,
                color = hc.text,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (p.hasFile) {
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.Top) {
                Box(
                    Modifier
                        .size(96.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(hc.surface3)
                        .clickable(enabled = p.isMedia, onClick = onMedia)
                ) {
                    AsyncImage(
                        model = p.thumbUrl(board),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (p.kind == MediaKind.VIDEO) {
                        Box(
                            Modifier
                                .align(Alignment.Center)
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(0x99000000)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.PlayArrow,
                                contentDescription = "Video",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
                Column(Modifier.padding(start = 10.dp)) {
                    Text(
                        text = p.filename + p.ext,
                        color = hc.text,
                        fontSize = 13.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val kindLabel = when (p.kind) {
                        MediaKind.GIF -> "GIF, "
                        MediaKind.VIDEO -> "Video, "
                        else -> ""
                    }
                    Text(
                        text = kindLabel + p.w + "x" + p.h + ", " + formatSize(p.fsize),
                        color = hc.text2,
                        fontSize = 12.sp
                    )
                }
            }
        }

        if (p.comment.isNotBlank()) {
            CommentText(html = p.comment, onPost = onPost, modifier = Modifier.padding(top = 8.dp))
        }

        if (backlinks.isNotEmpty()) {
            val bl = remember(backlinks, hc) {
                buildAnnotatedString {
                    for (b in backlinks) {
                        pushStringAnnotation("post", "this:$b")
                        pushStyle(SpanStyle(color = hc.blue))
                        append(">>$b  ")
                        pop()
                        pop()
                    }
                }
            }
            ClickableText(
                text = bl,
                style = TextStyle(fontSize = 12.5.sp, color = hc.blue),
                modifier = Modifier.padding(top = 8.dp),
                onClick = { off ->
                    val hit = bl.getStringAnnotations("post", off, off)
                    if (hit.isNotEmpty()) onPost(hit[0].item)
                }
            )
        }
    }
}
