package net.rathour.handychan.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController

@Composable
fun HandyChanRoot(pending: String?, onPendingHandled: () -> Unit) {
    val hc = LocalHC.current
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val topLevel = route == "boards" || route == "bookmarks" || route == "settings"
    val inViewer = route != null && route.startsWith("viewer")

    LaunchedEffect(pending) {
        if (pending != null) {
            nav.navigate(pending)
            onPendingHandled()
        }
    }

    fun goTop(r: String) {
        nav.navigate(r) {
            popUpTo("boards") { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(hc.bg)
    ) {
        NavHost(
            navController = nav,
            startDestination = "boards",
            modifier = Modifier.fillMaxSize(),
            enterTransition = { fadeIn(tween(150)) },
            exitTransition = { fadeOut(tween(100)) },
            popEnterTransition = { fadeIn(tween(150)) },
            popExitTransition = { fadeOut(tween(100)) }
        ) {
            composable("boards") {
                BoardsScreen(onOpenBoard = { nav.navigate("catalog/$it") })
            }
            composable("bookmarks") {
                BookmarksScreen(onOpenThread = { b, n -> nav.navigate("thread/$b/$n") })
            }
            composable("settings") {
                SettingsScreen()
            }
            composable("catalog/{board}") { e ->
                val board = e.arguments?.getString("board") ?: "g"
                CatalogScreen(
                    board = board,
                    onBack = { nav.popBackStack() },
                    onOpenThread = { n -> nav.navigate("thread/$board/$n") }
                )
            }
            composable("thread/{board}/{no}") { e ->
                val board = e.arguments?.getString("board") ?: "g"
                val no = e.arguments?.getString("no")?.toLongOrNull() ?: 0L
                ThreadScreen(
                    board = board,
                    no = no,
                    onBack = { nav.popBackStack() },
                    onGallery = { nav.navigate("gallery/$board/$no") },
                    onViewer = { idx -> nav.navigate("viewer/$board/$no/$idx") },
                    onOpenThread = { b, n -> nav.navigate("thread/$b/$n") }
                )
            }
            composable("gallery/{board}/{no}") { e ->
                val board = e.arguments?.getString("board") ?: "g"
                val no = e.arguments?.getString("no")?.toLongOrNull() ?: 0L
                GalleryScreen(
                    board = board,
                    no = no,
                    onBack = { nav.popBackStack() },
                    onOpen = { idx -> nav.navigate("viewer/$board/$no/$idx") }
                )
            }
            composable("viewer/{board}/{no}/{index}") { e ->
                val board = e.arguments?.getString("board") ?: "g"
                val no = e.arguments?.getString("no")?.toLongOrNull() ?: 0L
                val idx = e.arguments?.getString("index")?.toIntOrNull() ?: 0
                ViewerScreen(board = board, no = no, startIndex = idx, onBack = { nav.popBackStack() })
            }
        }

        Column(Modifier.align(Alignment.BottomCenter)) {
            if (!inViewer) {
                DownloadBanner(
                    modifier = if (topLevel) Modifier else Modifier.navigationBarsPadding()
                )
            }
            if (topLevel) {
                BottomBar(route = route ?: "boards", onGo = { goTop(it) })
            }
        }
    }
}

@Composable
private fun BottomBar(route: String, onGo: (String) -> Unit) {
    val hc = LocalHC.current
    val shape = RoundedCornerShape(32.dp)
    Row(
        modifier = Modifier
            .navigationBarsPadding()
            .padding(start = 12.dp, end = 12.dp, bottom = 8.dp, top = 4.dp)
            .shadow(6.dp, shape)
            .clip(shape)
            .background(hc.surface2)
            .border(BorderStroke(1.dp, hc.outline), shape)
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BarTab(Icons.Filled.Home, "Boards", route == "boards") { onGo("boards") }
        Spacer(Modifier.width(4.dp))
        BarTab(Icons.Filled.Star, "Bookmarks", route == "bookmarks") { onGo("bookmarks") }
        Spacer(Modifier.width(24.dp))
        BarTab(Icons.Filled.Settings, "Settings", route == "settings") { onGo("settings") }
    }
}

@Composable
private fun BarTab(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    val hc = LocalHC.current
    Row(
        modifier = Modifier
            .height(44.dp)
            .clip(RoundedCornerShape(50))
            .background(if (selected) hc.primaryC else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) hc.onPrimaryC else hc.text2,
            modifier = Modifier.size(22.dp)
        )
        if (selected) {
            Spacer(Modifier.width(8.dp))
            Text(text = label, color = hc.onPrimaryC, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        }
    }
}
