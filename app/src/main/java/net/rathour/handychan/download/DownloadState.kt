package net.rathour.handychan.download

import kotlinx.coroutines.flow.MutableStateFlow

data class DlStatus(
    val running: Boolean = false,
    val finished: Boolean = false,
    val label: String = "",
    val total: Int = 0,
    val done: Int = 0,
    val skipped: Int = 0,
    val failed: Int = 0,
    val message: String = ""
) {
    val processed: Int get() = done + skipped + failed
}

/** Shared between the service and the screens so the app can show progress. */
object DownloadState {
    val status = MutableStateFlow(DlStatus())
}
