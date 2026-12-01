package net.rathour.handychan

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import net.rathour.handychan.data.Settings
import net.rathour.handychan.ui.HandyChanRoot
import net.rathour.handychan.ui.HandyTheme
import net.rathour.handychan.ui.resolveHC

class MainActivity : ComponentActivity() {

    private var pending by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        pending = routeFor(intent)
        setContent {
            val hc = resolveHC(Settings.theme, isSystemInDarkTheme())
            DisposableEffect(hc.dark) {
                val style = if (hc.dark) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                }
                this@MainActivity.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose { }
            }
            HandyTheme {
                HandyChanRoot(pending = pending, onPendingHandled = { pending = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val r = routeFor(intent)
        if (r != null) pending = r
    }

    /** Turns a 4chan link into an in-app route, or null if it is not a board or thread link. */
    private fun routeFor(i: Intent?): String? {
        val uri = i?.data ?: return null
        val host = uri.host ?: return null
        if (!host.contains("4chan")) return null
        val seg = uri.pathSegments
        if (seg.isEmpty()) return null
        val board = seg[0]
        if (!Regex("[a-z0-9]{1,6}").matches(board)) return null
        if (seg.size >= 3 && seg[1] == "thread") {
            val n = seg[2].toLongOrNull()
            if (n != null) return "thread/$board/$n"
        }
        return "catalog/$board"
    }
}
