package vn.notplayer.app

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow

/** Queue and progress of MP3 downloads. The work itself happens in [DownloadService]. */
object Downloads {
    enum class Phase { Queued, Downloading, Converting, Saving, Done, Failed }

    class State(val phase: Phase, val progress: Float = 0f, val message: String? = null) {
        val active: Boolean get() = phase != Phase.Done && phase != Phase.Failed
    }

    /** Download state per YouTube link. */
    val states = MutableStateFlow<Map<String, State>>(emptyMap())

    /** Tracks being processed or waiting, for the Library list. */
    val pending = MutableStateFlow<List<Track>>(emptyList())

    private val queue = ArrayDeque<Track>()

    fun enqueue(context: Context, track: Track) {
        if (YouTube.isLocal(track.url)) return
        if (Library.downloadFor(track.url) != null) {
            Library.notify("Bài này đã có trong mục Đã tải")
            return
        }
        if (states.value[track.url]?.active == true) return
        synchronized(queue) { queue.addLast(track) }
        pending.value = pending.value.filter { it.url != track.url } + track
        set(track.url, State(Phase.Queued))
        Library.notify("Đang tải MP3: " + track.title)
        ContextCompat.startForegroundService(context, Intent(context, DownloadService::class.java))
    }

    fun next(): Track? = synchronized(queue) { queue.removeFirstOrNull() }

    fun hasQueued(): Boolean = synchronized(queue) { queue.isNotEmpty() }

    fun set(url: String, state: State) {
        states.value = states.value + (url to state)
        if (!state.active && state.phase == Phase.Done) {
            pending.value = pending.value.filter { it.url != url }
        }
    }

    fun dismiss(url: String) {
        states.value = states.value - url
        pending.value = pending.value.filter { it.url != url }
    }
}
