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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import net.rathour.handychan.data.ChanApi
import net.rathour.handychan.data.HtmlText
import net.rathour.handychan.data.Post
import net.rathour.handychan.data.Settings

fun <T : ViewModel> factoryOf(make: () -> T): ViewModelProvider.Factory {
    return object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <V : ViewModel> create(modelClass: Class<V>): V = make() as V
    }
}

class CatalogVm(val board: String) : ViewModel() {
    var threads by mutableStateOf<List<Post>>(emptyList())
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    init {
        refresh()
    }

    fun refresh() {
        if (loading) return
        viewModelScope.launch {
            loading = true
            error = null
            try {
                threads = ChanApi.catalog(board)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "Could not load the catalogue."
            }
            loading = false
        }
    }
}

private val sortOptions = listOf(
    "bump" to "Bump order",
    "last" to "Last reply",
    "replies" to "Replies",
    "images" to "Images",
    "new" to "Newest"
)

@Composable
fun CatalogScreen(
    board: String,
    onBack: () -> Unit,
    onOpenThread: (Long) -> Unit
) {
    val hc = LocalHC.current
    val vm: CatalogVm = viewModel(key = "catalog/$board", factory = factoryOf { CatalogVm(board) })

    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val sort = Settings.catalogSort

    val texts = remember(vm.threads) {
        vm.threads.associate { it.no to (it.subject + " " + HtmlText.plain(it.comment)) }
    }
    val shown = remember(vm.threads, sort, query) {
        val q = query.trim()
        var list = vm.threads
        if (q.isNotEmpty()) list = list.filter { (texts[it.no] ?: "").contains(q, ignoreCase = true) }
        when (sort) {
            "replies" -> list.sortedByDescending { it.replies }
            "images" -> list.sortedByDescending { it.images }
            "new" -> list.sortedByDescending { it.no }
            "last" -> list.sortedByDescending { it.lastModified }
            else -> list
        }
    }

    val title = ChanApi.boardTitle(board)
    val pinned = Settings.isPinned(board)

    Column(
        Modifier
            .fillMaxSize()
            .background(hc.bg)
            .statusBarsPadding()
    ) {
        InnerHeader(
            title = "/$board/" + if (title != null) " $title" else "",
            subtitle = if (vm.loading && vm.threads.isEmpty()) "Loading" else "${vm.threads.size} threads",
            onBack = onBack,
            actions = {
                IconBtn(icon = Ic.Search, desc = "Search threads", onClick = { searching = !searching }, pressed = searching)
                IconBtn(icon = Icons.Filled.Refresh, desc = "Refresh", onClick = { vm.refresh() })
                IconBtn(
                    icon = if (pinned) Icons.Filled.Star else Icons.Outlined.Star,
                    desc = if (pinned) "Unpin board" else "Pin board",
                    onClick = { Settings.togglePin(board) },
                    tint = if (pinned) hc.primary else hc.text2
                )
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
                placeholder = "Search subjects and comments",
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(sortOptions) { opt ->
                HcChip(
                    label = opt.second,
                    selected = sort == opt.first,
                    onClick = { Settings.catalogSort = opt.first }
                )
            }
        }

        Box(Modifier.weight(1f)) {
            when {
                vm.loading && vm.threads.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = hc.primary)
                    }
                }
                vm.error != null && vm.threads.isEmpty() -> {
                    ErrorBox(vm.error ?: "", onRetry = { vm.refresh() })
                }
                shown.isEmpty() -> {
                    EmptyState(icon = Icons.Outlined.Star, text = "No threads match.")
                }
                else -> {
                    val cols = Settings.catalogColumns.coerceIn(1, 4)
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(cols),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding()
                    ) {
                        items(shown, key = { it.no }) { t ->
                            ThreadCard(board, t, texts[t.no] ?: "", onClick = { onOpenThread(t.no) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThreadCard(board: String, t: Post, preview: String, onClick: () -> Unit) {
    val hc = LocalHC.current
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(hc.surface)
            .border(BorderStroke(1.dp, hc.outline), shape)
            .clickable(onClick = onClick)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .background(hc.surface3)
        ) {
            if (t.hasFile) {
                AsyncImage(
                    model = t.thumbUrl(board),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (t.sticky) {
                Box(
                    Modifier
                        .padding(8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(hc.primaryC)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text("Sticky", color = hc.onPrimaryC, fontSize = 11.sp)
                }
            }
        }
        Column(Modifier.padding(10.dp)) {
            Text(
                text = "${t.replies} replies, ${t.images} images",
                color = hc.text2,
                fontSize = 11.5.sp,
                maxLines = 1
            )
            if (t.subject.isNotBlank()) {
                Text(
                    text = t.subject,
                    color = hc.text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            val body = HtmlText.plain(t.comment)
            if (body.isNotBlank()) {
                Text(
                    text = body,
                    color = hc.text2,
                    fontSize = 13.sp,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
}
