@file:OptIn(ExperimentalFoundationApi::class)

package net.rathour.handychan.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import net.rathour.handychan.data.MediaKind
import net.rathour.handychan.data.Post
import net.rathour.handychan.data.ThreadCache

/** Thumbnail grid of every image, GIF and video in a thread. Long-press to select. */
@Composable
fun GalleryScreen(
    board: String,
    no: Long,
    onBack: () -> Unit,
    onOpen: (Int) -> Unit
) {
    val hc = LocalHC.current
    val data = ThreadCache.get(board, no)
    val media: List<Post> = remember(data) { data?.media ?: emptyList() }
    var selected by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showDownload by remember { mutableStateOf(false) }
    val selecting = selected.isNotEmpty()
    val cols = net.rathour.handychan.data.Settings.galleryColumns.coerceIn(2, 5)

    Column(
        Modifier
            .fillMaxSize()
            .background(hc.bg)
            .statusBarsPadding()
    ) {
        if (selecting) {
            InnerHeader(
                title = "${selected.size} selected",
                subtitle = null,
                onBack = { selected = emptySet() },
                actions = {
                    IconBtn(
                        icon = Icons.Filled.Check,
                        desc = "Select all",
                        onClick = { selected = media.map { it.no }.toSet() }
                    )
                    IconBtn(icon = Ic.Download, desc = "Download selected", onClick = { showDownload = true })
                }
            )
        } else {
            InnerHeader(
                title = "Media",
                subtitle = "/$board/ $no, ${media.size} files",
                onBack = onBack,
                actions = {
                    IconBtn(
                        icon = Ic.Download,
                        desc = "Download all media",
                        onClick = { showDownload = true },
                        enabled = media.isNotEmpty()
                    )
                }
            )
        }

        if (media.isEmpty()) {
            EmptyState(icon = Ic.Grid, text = "No media to show. Open the thread first.")
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(cols),
                contentPadding = PaddingValues(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
            ) {
                itemsIndexed(media, key = { _, p -> p.no }) { index, p ->
                    val isSel = selected.contains(p.no)
                    Box(
                        Modifier
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(hc.surface3)
                            .combinedClickable(
                                onClick = {
                                    if (selecting) {
                                        selected = if (isSel) selected - p.no else selected + p.no
                                    } else {
                                        onOpen(index)
                                    }
                                },
                                onLongClick = {
                                    selected = if (isSel) selected - p.no else selected + p.no
                                }
                            )
                    ) {
                        AsyncImage(
                            model = p.thumbUrl(board),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        val badge = when (p.kind) {
                            MediaKind.GIF -> "GIF"
                            MediaKind.VIDEO -> if (p.ext.lowercase() == ".mp4") "MP4" else "WEBM"
                            else -> ""
                        }
                        if (badge.isNotEmpty()) {
                            Box(
                                Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(4.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xB3000000))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(badge, color = Color.White, fontSize = 10.sp)
                            }
                        }
                        if (isSel) {
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .background(hc.primary.copy(alpha = 0.35f))
                            )
                            Box(
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(hc.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Filled.Check,
                                    contentDescription = "Selected",
                                    tint = hc.onPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDownload) {
        val list = if (selecting) media.filter { selected.contains(it.no) } else media
        DownloadDialog(
            board = board,
            threadNo = no,
            posts = list,
            onDismiss = {
                showDownload = false
                selected = emptySet()
            }
        )
    }
}
