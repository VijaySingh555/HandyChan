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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import net.rathour.handychan.data.Board
import net.rathour.handychan.data.Categories
import net.rathour.handychan.data.ChanApi
import net.rathour.handychan.data.Settings

@Composable
fun BoardsScreen(onOpenBoard: (String) -> Unit) {
    val hc = LocalHC.current

    var boards by remember { mutableStateOf<List<Board>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(reloadKey) {
        loading = true
        error = null
        try {
            boards = ChanApi.boards(forceRefresh = reloadKey > 0)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Could not load the board list."
        }
        loading = false
    }

    var cat by rememberSaveable { mutableStateOf("pinned") }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }

    val shown = boards.filter { Settings.showNsfw || it.worksafe }
    val pinnedCodes = Settings.pinnedList
    val q = query.trim()

    val rows: List<Board> = when {
        q.isNotEmpty() -> shown.filter {
            it.code.contains(q, ignoreCase = true) || it.title.contains(q, ignoreCase = true)
        }
        cat == "pinned" -> pinnedCodes.map { code ->
            boards.firstOrNull { it.code == code } ?: Board(code, "", true, Categories.OTHER)
        }
        else -> shown.filter { it.category == cat }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(hc.bg)
            .statusBarsPadding()
    ) {
        BrandHeader(
            status = if (loading && boards.isEmpty()) "Loading boards" else "${pinnedCodes.size} pinned, ${shown.size} boards",
            actions = {
                IconBtn(icon = Ic.Search, desc = "Search boards", onClick = { searching = !searching }, pressed = searching)
                IconBtn(icon = Icons.Filled.Refresh, desc = "Refresh board list", onClick = { reloadKey++ })
            }
        )

        if (searching) {
            SearchBox(
                value = query,
                onChange = { query = it },
                onClose = {
                    searching = false
                    query = ""
                },
                placeholder = "Search boards",
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                HcChip(
                    label = "Pinned",
                    selected = cat == "pinned" && q.isEmpty(),
                    onClick = {
                        cat = "pinned"
                        query = ""
                    },
                    count = pinnedCodes.size
                )
            }
            val present = Categories.order.filter { c -> shown.any { it.category == c } }
            items(present) { c ->
                val idx = Categories.order.indexOf(c)
                val pair = hc.cat(idx)
                HcChip(
                    label = c,
                    selected = cat == c && q.isEmpty(),
                    onClick = {
                        cat = c
                        query = ""
                    },
                    dot = pair.second,
                    selectedBg = pair.first,
                    selectedInk = pair.second,
                    count = shown.count { it.category == c }
                )
            }
        }

        Box(Modifier.weight(1f)) {
            when {
                loading && boards.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = hc.primary)
                    }
                }
                error != null && boards.isEmpty() && cat != "pinned" -> {
                    ErrorBox(error ?: "", onRetry = { reloadKey++ })
                }
                rows.isEmpty() -> {
                    EmptyState(
                        icon = Icons.Outlined.Star,
                        text = if (q.isNotEmpty()) "No boards match your search."
                        else if (cat == "pinned") "No pinned boards yet. Open a category and tap the star on a board to pin it."
                        else "No boards here."
                    )
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 120.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(rows, key = { it.code }) { b ->
                            BoardRow(
                                board = b,
                                pinned = pinnedCodes.contains(b.code),
                                showMove = cat == "pinned" && q.isEmpty(),
                                onOpen = { onOpenBoard(b.code) },
                                onPin = { Settings.togglePin(b.code) },
                                onUp = { Settings.movePin(b.code, -1) },
                                onDown = { Settings.movePin(b.code, 1) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BoardRow(
    board: Board,
    pinned: Boolean,
    showMove: Boolean,
    onOpen: () -> Unit,
    onPin: () -> Unit,
    onUp: () -> Unit,
    onDown: () -> Unit
) {
    val hc = LocalHC.current
    val idx = Categories.order.indexOf(board.category)
    val pair = hc.cat(if (idx < 0) 4 else idx)
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(hc.surface)
            .border(BorderStroke(1.dp, hc.outline), shape)
            .clickable(onClick = onOpen)
            .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(pair.first),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "/" + board.code + "/",
                color = pair.second,
                fontSize = if (board.code.length > 3) 10.sp else 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = if (board.title.isEmpty()) "/" + board.code + "/" else board.title,
                color = hc.text,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = board.category + if (board.worksafe) "" else ", adult content",
                color = hc.text2,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (showMove) {
            IconBtn(icon = Icons.Filled.KeyboardArrowUp, desc = "Move up", onClick = onUp, size = 36.dp)
            IconBtn(icon = Icons.Filled.KeyboardArrowDown, desc = "Move down", onClick = onDown, size = 36.dp)
        }
        IconBtn(
            icon = if (pinned) Icons.Filled.Star else Icons.Outlined.Star,
            desc = if (pinned) "Unpin board" else "Pin board",
            onClick = onPin,
            tint = if (pinned) hc.primary else hc.text2
        )
    }
}
