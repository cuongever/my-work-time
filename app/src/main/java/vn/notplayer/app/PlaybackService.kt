package vn.notplayer.app

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Owns the player. Runs as a foreground media service, so music keeps playing with the
 * screen off and shows controls on the lock screen and in the notification shade.
 *
 * Tracks arrive from the UI holding only their YouTube link ("lazy"); the service looks up
 * the audio stream just before each one plays.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var session: MediaSession? = null
    private lateinit var player: ExoPlayer
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())

    private val resolving = HashSet<String>()
    private val retried = HashSet<String>()
    private val failed = HashSet<String>()

    private var lastStartedId: String? = null
    private var segments: List<SponsorBlock.Segment> = emptyList()
    private val skippedSegments = HashSet<Int>()

    /** Suggestions YouTube returned for each resolved track. */
    private val relatedCache = HashMap<String, List<Track>>()

    /** Where to continue a long video once its stream is ready. */
    private val pendingResume = HashMap<String, Long>()
    private var tickCount = 0

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_SCREEN_OFF && !Library.playScreenOff) {
                player.pause()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(YtMediaSourceFactory(this))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
        player.addListener(playerListener)

        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        session = MediaSession.Builder(this, player)
            .setSessionActivity(openApp)
            .setCallback(sessionCallback)
            .build()

        ContextCompat.registerReceiver(
            this,
            screenOffReceiver,
            IntentFilter(Intent.ACTION_SCREEN_OFF),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        handler.post(ticker)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onDestroy() {
        handler.removeCallbacks(ticker)
        try {
            unregisterReceiver(screenOffReceiver)
        } catch (e: Exception) {
            // already unregistered
        }
        scope.cancel()
        session?.let {
            it.player.release()
            it.release()
        }
        session = null
        super.onDestroy()
    }

    // region Session callback: accept tracks from the UI

    private val sessionCallback = object : MediaSession.Callback {
        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>
        ): ListenableFuture<MutableList<MediaItem>> {
            return Futures.immediateFuture(mediaItems.map { lazyItem(it) }.toMutableList())
        }

        override fun onSetMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
            startIndex: Int,
            startPositionMs: Long
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val future = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
            val index = if (startIndex in mediaItems.indices) startIndex else 0
            val position = if (startPositionMs == C.TIME_UNSET) 0L else startPositionMs
            val items = mediaItems.map { lazyItem(it) }.toMutableList()
            failed.clear()
            retried.clear()
            lastStartedId = null
            Library.lastError.value = null
            scope.launch {
                if (items.isNotEmpty() && isLazy(items[index])) {
                    val first = items[index]
                    resolving.add(first.mediaId)
                    try {
                        items[index] = resolveItem(first)
                    } catch (e: Exception) {
                        Library.lastError.value = "Không tải được bài này: " + describe(e)
                    } finally {
                        resolving.remove(first.mediaId)
                    }
                }
                future.set(MediaSession.MediaItemsWithStartPosition(items, index, position))
            }
            return future
        }
    }

    // endregion

    // region Resolving tracks

    private fun lazyItem(item: MediaItem): MediaItem {
        val uri = item.localConfiguration?.uri
        if (uri != null && uri.scheme != "lazy") return item
        // Downloaded MP3s play straight from the phone.
        if (YouTube.isLocal(item.mediaId)) return item.buildUpon().setUri(Uri.parse(item.mediaId)).build()
        return item.buildUpon().setUri(Uri.parse("lazy:" + item.mediaId)).build()
    }

    private fun isLazy(item: MediaItem): Boolean {
        val uri = item.localConfiguration?.uri ?: return true
        return uri.scheme == "lazy"
    }

    private suspend fun resolveItem(item: MediaItem): MediaItem {
        val r = YouTube.resolve(item.mediaId, Library.highQuality)
        val manifest = r.dashManifest
        if (manifest != null) ManifestCache.put(item.mediaId, manifest) else ManifestCache.remove(item.mediaId)
        relatedCache[item.mediaId] = r.related
        val old = item.mediaMetadata
        val meta = old.buildUpon()
            .setTitle(old.title ?: r.title)
            .setArtist(old.artist ?: r.artist)
            .setArtworkUri(old.artworkUri ?: r.thumb?.let { Uri.parse(it) })
            .setDurationMs(if (r.durationSec > 0) r.durationSec * 1000 else old.durationMs)
            .build()
        return item.buildUpon()
            .setUri(Uri.parse(r.streamUrl))
            .setMediaMetadata(meta)
            .build()
    }

    private fun indexOf(id: String): Int {
        for (i in 0 until player.mediaItemCount) {
            if (player.getMediaItemAt(i).mediaId == id) return i
        }
        return -1
    }

    /** Looks up the stream for the track at [index] (if it still needs one) and swaps it in. */
    private fun resolveAt(index: Int, force: Boolean = false) {
        if (index < 0 || index >= player.mediaItemCount) return
        val item = player.getMediaItemAt(index)
        val id = item.mediaId
        if (YouTube.isLocal(id)) return
        if (!force && !isLazy(item)) return
        if (id in failed || !resolving.add(id)) return
        scope.launch {
            try {
                val resolved = resolveItem(item)
                val i = indexOf(id)
                if (i >= 0) {
                    player.replaceMediaItem(i, resolved)
                    if (i == player.currentMediaItemIndex) {
                        if (player.playbackState == Player.STATE_IDLE) player.prepare()
                        pendingResume.remove(id)?.let { player.seekTo(it) }
                        publishRelated(id)
                    }
                }
            } catch (e: Exception) {
                if (indexOf(id) == player.currentMediaItemIndex) {
                    fail(id, "Không tải được bài này: " + describe(e))
                }
            } finally {
                resolving.remove(id)
            }
        }
    }

    private fun fail(id: String, message: String) {
        failed.add(id)
        Library.lastError.value = message
        val i = indexOf(id)
        if (i >= 0 && i == player.currentMediaItemIndex && i + 1 < player.mediaItemCount) {
            player.seekTo(i + 1, 0)
            player.prepare()
        }
    }

    private fun describe(e: Exception): String =
        e.message?.lineSequence()?.firstOrNull()?.take(120) ?: e.javaClass.simpleName

    // endregion

    // region Player events

    private val playerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val index = player.currentMediaItemIndex
            resolveAt(index)
            resolveAt(index + 1)
            if (mediaItem != null && mediaItem.mediaId != lastStartedId) {
                lastStartedId = mediaItem.mediaId
                onTrackStarted(mediaItem)
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val item = player.currentMediaItem ?: return
            val index = player.currentMediaItemIndex
            val id = item.mediaId
            if (id in failed) return
            if (YouTube.isLocal(id)) {
                fail(id, "Không mở được file đã tải (có thể đã bị xoá)")
            } else if (isLazy(item)) {
                resolveAt(index)
            } else if (retried.add(id)) {
                // Stream links expire after a few hours; look it up again once.
                resolveAt(index, force = true)
            } else {
                fail(id, "Không phát được bài này (" + error.errorCodeName + ")")
            }
        }
    }

    private fun onTrackStarted(item: MediaItem) {
        Library.lastError.value = null
        Library.addHistory(Track.fromMediaItem(item))
        segments = emptyList()
        skippedSegments.clear()
        publishRelated(item.mediaId)

        val saved = Library.positionFor(item.mediaId)
        if (saved > 30_000) {
            if (isLazy(item)) pendingResume[item.mediaId] = saved else player.seekTo(saved)
            Library.notify("Nghe tiếp từ " + formatDuration(saved / 1000))
        }

        val videoId = YouTube.videoId(item.mediaId) ?: return
        val categories = SponsorBlock.categories()
        if (categories.isEmpty()) return
        scope.launch {
            val found = SponsorBlock.segments(videoId, categories)
            if (player.currentMediaItem?.mediaId == item.mediaId) segments = found
        }
    }

    private val ticker = object : Runnable {
        override fun run() {
            checkSegments()
            checkSleepTimer()
            tickCount++
            if (tickCount % 10 == 0) rememberPosition()
            handler.postDelayed(this, 500)
        }
    }

    /** Remembers where you are in long videos (mixes, albums) so they continue next time. */
    private fun rememberPosition() {
        val item = player.currentMediaItem ?: return
        if (!player.isPlaying || isLazy(item)) return
        val duration = player.duration
        if (duration == C.TIME_UNSET || duration < YouTube.LONG_VIDEO_SEC * 1000 / 2) return
        val pos = player.currentPosition
        Library.savePosition(item.mediaId, if (pos > duration - 60_000) 0L else pos)
    }

    // region Suggestions

    private fun publishRelated(id: String) {
        val list = relatedCache[id] ?: return
        if (player.currentMediaItem?.mediaId != id) return
        Library.related.value = id to list
        maybeAutoplay(id)
    }

    /** At the end of the queue, adds a few suggested songs so the music keeps going. */
    private fun maybeAutoplay(id: String) {
        if (!Library.autoplay || player.repeatMode != Player.REPEAT_MODE_OFF) return
        val index = player.currentMediaItemIndex
        if (player.currentMediaItem?.mediaId != id || index != player.mediaItemCount - 1) return
        val inQueue = (0 until player.mediaItemCount).map { player.getMediaItemAt(it).mediaId }.toSet()
        val currentLong = player.duration != C.TIME_UNSET && player.duration >= YouTube.LONG_VIDEO_SEC * 1000
        val picks = relatedCache[id].orEmpty()
            .filter { it.url !in inQueue }
            .filter { currentLong || it.durationSec in 1L..(15 * 60L) }
            .take(8)
        if (picks.isEmpty()) return
        player.addMediaItems(picks.map { lazyItem(it.toMediaItem()) })
        resolveAt(index + 1)
    }

    // endregion

    private fun checkSegments() {
        if (segments.isEmpty() || !player.isPlaying) return
        if (!Library.sponsorSkip && !Library.skipOfftopic) return
        val pos = player.currentPosition / 1000.0
        for ((i, s) in segments.withIndex()) {
            if (i !in skippedSegments && pos >= s.start && pos < s.end - 0.5) {
                skippedSegments.add(i)
                player.seekTo((s.end * 1000).toLong())
                Library.addSkip(s.end - s.start)
                return
            }
        }
    }

    private fun checkSleepTimer() {
        val at = Library.sleepAt.value ?: return
        if (System.currentTimeMillis() >= at) {
            player.pause()
            Library.clearSleepTimer()
        }
    }

    // endregion
}
