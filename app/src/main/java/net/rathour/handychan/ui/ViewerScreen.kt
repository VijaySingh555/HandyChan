package net.rathour.handychan.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.view.SurfaceView
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size
import kotlinx.coroutines.delay
import net.rathour.handychan.data.MediaKind
import net.rathour.handychan.data.Post
import net.rathour.handychan.data.Settings
import net.rathour.handychan.data.ThreadCache

private fun findActivity(c: Context): Activity? {
    var x: Context = c
    while (x is ContextWrapper) {
        if (x is Activity) return x
        x = x.baseContext
    }
    return null
}

private fun fmtTime(ms: Long): String {
    val s = (ms / 1000L).toInt()
    val m = s / 60
    val r = s % 60
    return String.format("%d:%02d", m, r)
}

/** Full-screen swipe viewer for the images, GIFs and videos of a thread. */
@Composable
fun ViewerScreen(board: String, no: Long, startIndex: Int, onBack: () -> Unit) {
    val data = ThreadCache.get(board, no)
    val media: List<Post> = remember(data) { data?.media ?: emptyList() }
    if (media.isEmpty()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            Text("Nothing to show. Open the thread first.", color = Color.White, fontSize = 15.sp)
        }
    } else {
        ViewerContent(board, no, media, startIndex, onBack)
    }
}

@Composable
private fun ViewerContent(board: String, no: Long, media: List<Post>, startIndex: Int, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val pager = rememberPagerState(
        initialPage = startIndex.coerceIn(0, media.size - 1),
        pageCount = { media.size }
    )
    var chrome by remember { mutableStateOf(true) }
    val quick = rememberQuickDownload()

    DisposableEffect(Unit) {
        val window = findActivity(view.context)?.window
        if (window != null) {
            val c = WindowCompat.getInsetsController(window, view)
            c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            c.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            if (window != null) {
                WindowCompat.getInsetsController(window, view).show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        HorizontalPager(
            state = pager,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = 1,
            key = { media[it].no }
        ) { page ->
            MediaPage(
                board = board,
                p = media[page],
                isCurrent = pager.currentPage == page,
                chrome = chrome,
                onTap = { chrome = !chrome }
            )
        }

        if (chrome) {
            val cur = media[pager.currentPage.coerceIn(0, media.size - 1)]
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(Color(0x99000000))
                    .displayCutoutPadding()
                    .padding(start = 4.dp, end = 4.dp, top = 12.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconBtn(icon = Icons.Filled.ArrowBack, desc = "Back", onClick = onBack, tint = Color.White)
                Column(
                    Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp)
                ) {
                    Text(
                        text = "${pager.currentPage + 1} of ${media.size}",
                        color = Color.White,
                        fontSize = 15.sp
                    )
                    Text(
                        text = cur.filename + cur.ext + ", " + formatSize(cur.fsize),
                        color = Color(0xCCFFFFFF),
                        fontSize = 12.sp,
                        maxLines = 1
                    )
                }
                IconBtn(
                    icon = Ic.Download,
                    desc = "Download this file",
                    tint = Color.White,
                    onClick = { quick(board, no, listOf(cur), defaultSubfolder(board, no)) }
                )
                IconBtn(
                    icon = Icons.Filled.Share,
                    desc = "Share link",
                    tint = Color.White,
                    onClick = {
                        val i = Intent(Intent.ACTION_SEND)
                        i.type = "text/plain"
                        i.putExtra(Intent.EXTRA_TEXT, cur.fullUrl(board))
                        ctx.startActivity(Intent.createChooser(i, null))
                    }
                )
                IconBtn(
                    icon = Ic.OpenInNew,
                    desc = "Open original in browser",
                    tint = Color.White,
                    onClick = { openInBrowser(ctx, cur.fullUrl(board)) }
                )
            }
        }
    }
}

@Composable
private fun MediaPage(board: String, p: Post, isCurrent: Boolean, chrome: Boolean, onTap: () -> Unit) {
    if (p.kind == MediaKind.VIDEO) {
        if (isCurrent) {
            VideoPage(board, p, chrome, onTap)
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                AsyncImage(
                    model = p.thumbUrl(board),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    } else {
        ZoomableImage(url = p.fullUrl(board), thumb = p.thumbUrl(board), onTap = onTap)
    }
}

@Composable
private fun ZoomableImage(url: String, thumb: String, onTap: () -> Unit) {
    val ctx = LocalContext.current
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var box by remember { mutableStateOf(IntSize.Zero) }
    var loaded by remember { mutableStateOf(false) }

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { box = it }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = {
                        if (scale > 1f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.5f
                        }
                    }
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val consumed = event.changes.any { it.isConsumed }
                        if (!consumed) {
                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
                            if (event.changes.size > 1 || scale > 1f) {
                                val newScale = (scale * zoom).coerceIn(1f, 6f)
                                val maxX = box.width * (newScale - 1f) / 2f
                                val maxY = box.height * (newScale - 1f) / 2f
                                val nx = (offset.x + pan.x).coerceIn(-maxX, maxX)
                                val ny = (offset.y + pan.y).coerceIn(-maxY, maxY)
                                scale = newScale
                                offset = if (newScale <= 1f) Offset.Zero else Offset(nx, ny)
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        }
                    } while (!consumed && event.changes.any { it.pressed })
                }
            }
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = thumb,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
            AsyncImage(
                model = ImageRequest.Builder(ctx).data(url).size(Size(3072, 3072)).build(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
                onSuccess = { loaded = true }
            )
        }
        if (!loaded) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 48.dp)
                    .size(28.dp)
            )
        }
    }
}

@Composable
private fun VideoPage(board: String, p: Post, chrome: Boolean, onTap: () -> Unit) {
    val ctx = LocalContext.current
    val url = p.fullUrl(board)
    var muted by remember { mutableStateOf(Settings.videoMuted) }
    var loop by remember { mutableStateOf(Settings.videoLoop) }
    var pos by remember { mutableLongStateOf(0L) }
    var dur by remember { mutableLongStateOf(0L) }
    var playing by remember { mutableStateOf(false) }
    var ready by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    val player = remember(url) {
        val pl = ExoPlayer.Builder(ctx).build()
        pl.setMediaItem(MediaItem.fromUri(url))
        pl.repeatMode = if (Settings.videoLoop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        pl.volume = if (Settings.videoMuted) 0f else 1f
        pl.playWhenReady = Settings.videoAutoplay
        pl.prepare()
        pl
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                failed = true
            }

            override fun onRenderedFirstFrame() {
                ready = true
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(muted) { player.volume = if (muted) 0f else 1f }
    LaunchedEffect(loop) { player.repeatMode = if (loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF }
    LaunchedEffect(player) {
        while (true) {
            pos = player.currentPosition
            val d = player.duration
            dur = if (d > 0L) d else 0L
            playing = player.isPlaying
            delay(250)
        }
    }

    val ratio = if (p.w > 0 && p.h > 0) p.w.toFloat() / p.h.toFloat() else 16f / 9f

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures(onTap = { onTap() }) }
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            AndroidView(
                factory = { c ->
                    val sv = SurfaceView(c)
                    player.setVideoSurfaceView(sv)
                    sv
                },
                modifier = Modifier.aspectRatio(ratio)
            )
        }
        if (!ready && !failed) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                AsyncImage(
                    model = p.thumbUrl(board),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(32.dp))
            }
        }
        if (failed) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("This video could not be played.", color = Color.White, fontSize = 15.sp)
            }
        }
        if (chrome) {
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color(0x99000000))
                    .navigationBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Slider(
                    value = if (dur > 0L) (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f) else 0f,
                    onValueChange = { v ->
                        if (dur > 0L) {
                            val target = (v * dur).toLong()
                            player.seekTo(target)
                            pos = target
                        }
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White,
                        inactiveTrackColor = Color(0x55FFFFFF)
                    )
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBtn(
                        icon = if (playing) Ic.Pause else Icons.Filled.PlayArrow,
                        desc = if (playing) "Pause" else "Play",
                        tint = Color.White,
                        onClick = {
                            if (player.isPlaying) {
                                player.pause()
                            } else {
                                if (player.playbackState == Player.STATE_ENDED) player.seekTo(0L)
                                player.play()
                            }
                        }
                    )
                    Text(
                        text = fmtTime(pos) + " / " + fmtTime(dur),
                        color = Color.White,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 8.dp)
                    )
                    IconBtn(
                        icon = Ic.Repeat,
                        desc = if (loop) "Loop on" else "Loop off",
                        tint = Color.White,
                        pressed = loop,
                        onClick = { loop = !loop }
                    )
                    IconBtn(
                        icon = if (muted) Ic.VolumeOff else Ic.VolumeOn,
                        desc = if (muted) "Unmute" else "Mute",
                        tint = Color.White,
                        onClick = { muted = !muted }
                    )
                }
            }
        }
    }
}
