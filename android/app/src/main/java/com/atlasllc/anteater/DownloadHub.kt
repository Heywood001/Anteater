package com.atlasllc.anteater

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** One link waiting to be eaten, with the choices made when it was fed. */
data class Job(val url: String, val audioOnly: Boolean, val height: Int)

/** What the downloader is doing right now. The screen and the notification both read this. */
data class DlState(
    val ready: Boolean = false,
    val busy: Boolean = false,
    val percent: Float = -1f,
    val etaSeconds: Long = 0,
    val message: String = "",
    val isError: Boolean = false,
    val waiting: Int = 0,
    /** Bumps by one each time a download finishes, so the screen can react once. */
    val finishedCount: Int = 0,
    val lastSaved: List<String> = emptyList(),
)

/** Shared between DownloadService and the screen, so a download keeps going when the app is closed. */
object DownloadHub {
    val state = MutableStateFlow(DlState())
    val read: StateFlow<DlState> get() = state

    fun update(f: (DlState) -> DlState) { state.value = f(state.value) }
}
