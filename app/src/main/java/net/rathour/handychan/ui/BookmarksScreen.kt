package net.rathour.handychan.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import net.rathour.handychan.data.Bookmark
import net.rathour.handychan.data.Bookmarks
import net.rathour.handychan.data.ChanApi
import net.rathour.handychan.data.ChanException

@Composable
fun BookmarksScreen(onOpenThread: (String, Long) -> Unit) {
    val hc = LocalHC.current
    val scope = rememberCoroutineScope()
    var refreshing by remember { mutableStateOf(false) }

    val totalNew = Bookmarks.list.sumOf { it.newReplies }

    Column(
        Modifier
            .fillMaxSize()
            .background(hc.bg)
            .statusBarsPadding()
    ) {
        BrandHeader(
            status = "${Bookmarks.list.size} bookmarked" + if (totalNew > 0) ", $totalNew new replies" else "",
            actions = {
                if (refreshing) {
                    Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = hc.primary, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                    }
                } else {
                    IconBtn(
                        icon = Icons.Filled.Refresh,
                        desc = "Check all for new replies",
                        enabled = Bookmarks.list.isNotEmpty(),
                        onClick = {
                            refreshing = true
                            scope.launch {
                                for (b in Bookmarks.list.toList()) {
                                    try {
                                        val t = ChanApi.thread(b.board, b.no)
                                        Bookmarks.update(b.board, b.no, maxOf(0, t.posts.size - 1), false, false)
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: ChanException) {
                                        if (e.message?.contains("404") == true) {
                                            Bookmarks.update(b.board, b.no, b.replies, false, true)
                                        }
                                    } catch (e: Exception) {
                                        // Leave this one as it is and carry on with the rest.
                                    }
                                }
                                refreshing = false
                            }
                        }
                    )
                }
            }
        )

        if (Bookmarks.list.isEmpty()) {
            EmptyState(
                icon = Icons.Outlined.Star,
                text = "No bookmarks yet. Tap the star in a thread to keep it here."
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(Bookmarks.list.toList(), key = { it.board + "/" + it.no }) { b ->
                    BookmarkRow(b, onOpen = { onOpenThread(b.board, b.no) }, onRemove = { Bookmarks.remove(b.board, b.no) })
                }
            }
        }
    }
}

@Composable
private fun BookmarkRow(b: Bookmark, onOpen: () -> Unit, onRemove: () -> Unit) {
    val hc = LocalHC.current
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(hc.surface)
            .border(BorderStroke(1.dp, hc.outline), shape)
            .clickable(onClick = onOpen)
            .padding(start = 8.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(hc.surface3)
        ) {
            val url = b.thumbUrl()
            if (url != null) {
                AsyncImage(
                    model = url,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Column(
            Modifier
                .weight(1f)
                .padding(horizontal = 12.dp)
        ) {
            Text(
                text = b.subject.ifBlank { "Thread ${b.no}" },
                color = hc.text,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "/${b.board}/, ${b.replies} replies",
                    color = hc.text2,
                    fontSize = 12.5.sp
                )
                if (b.dead) {
                    Box(
                        Modifier
                            .padding(start = 8.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(hc.redC)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("404", color = hc.red, fontSize = 11.sp)
                    }
                } else if (b.newReplies > 0) {
                    Box(
                        Modifier
                            .padding(start = 8.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(hc.greenC)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("${b.newReplies} new", color = hc.green, fontSize = 11.sp)
                    }
                }
            }
        }
        IconBtn(icon = Icons.Filled.Close, desc = "Remove bookmark", onClick = onRemove)
    }
}
