package vn.notplayer.app

import android.content.ComponentName
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture

/** The UI's view of the player running in [PlaybackService], as Compose state. */
class PlayerUi(context: Context) {
    private val future: ListenableFuture<MediaController>
    var controller: MediaController? by mutableStateOf(null)
        private set

    var title by mutableStateOf("")
        private set
    var artist by mutableStateOf("")
        private set
    var artwork by mutableStateOf<String?>(null)
        private set
    var currentUrl by mutableStateOf<String?>(null)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var isBuffering by mutableStateOf(false)
        private set
    var hasItem by mutableStateOf(false)
        private set
    var position by mutableLongStateOf(0L)
        private set
    var duration by mutableLongStateOf(0L)
        private set
    var repeatMode by mutableIntStateOf(Player.REPEAT_MODE_OFF)
        private set
    var shuffle by mutableStateOf(false)
        private set
    var playerError by mutableStateOf<String?>(null)
        private set

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = sync()
    }

    init {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        future = MediaController.Builder(context, token).buildAsync()
        future.addListener({
            try {
                val c = future.get()
                controller = c
                c.addListener(listener)
                sync()
            } catch (e: Exception) {
                playerError = "Không kết nối được trình phát"
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun sync() {
        val c = controller ?: return
        val meta = c.mediaMetadata
        title = meta.title?.toString() ?: ""
        artist = meta.artist?.toString() ?: ""
        artwork = meta.artworkUri?.toString()
        currentUrl = c.currentMediaItem?.mediaId
        isPlaying = c.isPlaying
        isBuffering = c.playbackState == Player.STATE_BUFFERING
        hasItem = c.mediaItemCount > 0
        val d = c.duration
        duration = if (d != C.TIME_UNSET && d > 0) d else (meta.durationMs ?: 0L)
        position = c.currentPosition.coerceAtLeast(0L)
        repeatMode = c.repeatMode
        shuffle = c.shuffleModeEnabled
        playerError = c.playerError?.let { "Lỗi phát nhạc (" + it.errorCodeName + ")" }
    }

    fun tick() {
        val c = controller ?: return
        position = c.currentPosition.coerceAtLeast(0L)
        val d = c.duration
        if (d != C.TIME_UNSET && d > 0) duration = d
    }

    fun playList(tracks: List<Track>, index: Int) {
        val c = controller ?: return
        if (tracks.isEmpty()) return
        c.setMediaItems(tracks.map { it.toMediaItem() }, index.coerceIn(0, tracks.lastIndex), 0L)
        c.prepare()
        c.play()
    }

    /** Plays [track] right away, keeping the rest of the queue after it. */
    fun playNow(track: Track) {
        val c = controller ?: return
        if (c.mediaItemCount == 0) {
            playList(listOf(track), 0)
            return
        }
        val index = c.currentMediaItemIndex + 1
        c.addMediaItem(index, track.toMediaItem())
        c.seekTo(index, 0L)
        c.prepare()
        c.play()
    }

    /** Puts [track] right after the one playing now. */
    fun playNext(track: Track) {
        val c = controller ?: return
        if (c.mediaItemCount == 0) {
            playList(listOf(track), 0)
            return
        }
        c.addMediaItem(c.currentMediaItemIndex + 1, track.toMediaItem())
    }

    /** The track playing now, as far as the UI knows it. */
    fun currentTrack(): Track? {
        val url = currentUrl ?: return null
        return Track(url, title, artist, artwork, duration / 1000)
    }

    fun togglePlay() {
        val c = controller ?: return
        if (c.isPlaying) {
            c.pause()
        } else {
            if (c.playbackState == Player.STATE_IDLE) c.prepare()
            if (c.playbackState == Player.STATE_ENDED) c.seekToDefaultPosition()
            c.play()
        }
    }

    fun pause() = controller?.pause()
    fun next() = controller?.seekToNext()
    fun previous() = controller?.seekToPrevious()
    fun seekTo(ms: Long) {
        controller?.seekTo(ms)
        position = ms
    }

    fun cycleRepeat() {
        val c = controller ?: return
        c.repeatMode = when (c.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun toggleShuffle() {
        val c = controller ?: return
        c.shuffleModeEnabled = !c.shuffleModeEnabled
    }

    fun release() {
        controller?.removeListener(listener)
        MediaController.releaseFuture(future)
        controller = null
    }
}
