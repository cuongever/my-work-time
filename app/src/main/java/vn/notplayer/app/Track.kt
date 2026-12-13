package vn.notplayer.app

import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import org.json.JSONObject
import java.util.Locale

data class Track(
    val url: String,
    val title: String,
    val artist: String,
    val thumb: String?,
    val durationSec: Long,
    val views: Long = -1
) {
    fun toMediaItem(): MediaItem {
        val meta = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setArtworkUri(thumb?.let { Uri.parse(it) })
            .setDurationMs(if (durationSec > 0) durationSec * 1000 else null)
            .build()
        return MediaItem.Builder()
            .setMediaId(url)
            .setMediaMetadata(meta)
            .build()
    }

    fun toJson(): JSONObject = JSONObject()
        .put("url", url)
        .put("title", title)
        .put("artist", artist)
        .put("thumb", thumb ?: "")
        .put("duration", durationSec)

    companion object {
        fun fromJson(o: JSONObject) = Track(
            url = o.optString("url"),
            title = o.optString("title"),
            artist = o.optString("artist"),
            thumb = o.optString("thumb").ifEmpty { null },
            durationSec = o.optLong("duration", 0)
        )

        fun fromMediaItem(item: MediaItem): Track {
            val m = item.mediaMetadata
            return Track(
                url = item.mediaId,
                title = m.title?.toString() ?: "",
                artist = m.artist?.toString() ?: "",
                thumb = m.artworkUri?.toString(),
                durationSec = (m.durationMs ?: 0L) / 1000
            )
        }
    }
}

fun formatDuration(sec: Long): String {
    if (sec <= 0) return ""
    val h = sec / 3600
    val m = (sec % 3600) / 60
    val s = sec % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%d:%02d", m, s)
}

fun formatViews(n: Long): String {
    if (n < 0) return ""
    val vi = Locale.forLanguageTag("vi-VN")
    return when {
        n >= 1_000_000_000 -> String.format(vi, "%.1f T lượt xem", n / 1e9)
        n >= 1_000_000 -> String.format(vi, "%.1f Tr lượt xem", n / 1e6)
        n >= 1_000 -> String.format(vi, "%d N lượt xem", n / 1000)
        else -> "$n lượt xem"
    }
}
