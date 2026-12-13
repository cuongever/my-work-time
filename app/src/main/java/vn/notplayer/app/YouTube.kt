package vn.notplayer.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.Image
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.services.youtube.dashmanifestcreators.YoutubeProgressiveDashManifestCreator
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.AudioTrackType
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.io.IOException

/** Search and stream lookup on YouTube through NewPipe Extractor. */
object YouTube {
    const val FILTER_SONGS = "music_songs"
    const val FILTER_VIDEOS = "videos"
    const val FILTER_ALL = "all"

    class Resolved(
        val streamUrl: String,
        val dashManifest: String?,
        val title: String,
        val artist: String,
        val thumb: String?,
        val durationSec: Long
    )

    suspend fun search(query: String, filter: String): List<Track> = withContext(Dispatchers.IO) {
        val service = ServiceList.YouTube
        val handler = service.searchQHFactory.fromQuery(query, listOf(filter), "")
        val info = SearchInfo.getInfo(service, handler)
        info.relatedItems
            .filterIsInstance<StreamInfoItem>()
            .filter { item ->
                val type = item.streamType?.name ?: ""
                type != "LIVE_STREAM" && type != "AUDIO_LIVE_STREAM"
            }
            .map { item ->
                Track(
                    url = item.url,
                    title = item.name,
                    artist = item.uploaderName ?: "",
                    thumb = bestThumb(item.thumbnails),
                    durationSec = item.duration,
                    views = item.viewCount
                )
            }
    }

    suspend fun resolve(url: String, highQuality: Boolean): Resolved = withContext(Dispatchers.IO) {
        val service = ServiceList.YouTube
        val info = StreamInfo.getInfo(service, url)

        val progressive = info.audioStreams.filter {
            it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && it.isUrl
        }
        val original = progressive.filter {
            it.audioTrackType == null || it.audioTrackType == AudioTrackType.ORIGINAL
        }
        val candidates: List<AudioStream> = original.ifEmpty { progressive }
        if (candidates.isEmpty()) {
            throw IOException("Không tìm thấy luồng âm thanh cho bài này")
        }

        val stream = if (highQuality) {
            candidates.maxByOrNull { it.averageBitrate }!!
        } else {
            candidates.minByOrNull { if (it.averageBitrate > 0) it.averageBitrate else Int.MAX_VALUE }!!
        }

        val manifest: String? = try {
            val itag = stream.itagItem
            if (itag != null) {
                YoutubeProgressiveDashManifestCreator.fromProgressiveStreamingUrl(
                    stream.content, itag, info.duration
                )
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }

        Resolved(
            streamUrl = stream.content,
            dashManifest = manifest,
            title = info.name,
            artist = info.uploaderName ?: "",
            thumb = bestThumb(info.thumbnails),
            durationSec = info.duration
        )
    }

    private fun bestThumb(images: List<Image>?): String? {
        if (images.isNullOrEmpty()) return null
        val sized = images.filter { it.height in 1..720 }
        return (sized.maxByOrNull { it.height } ?: images.last()).url
    }

    /** Finds the 11-character YouTube video id in a link. */
    fun videoId(url: String): String? =
        Regex("(?:v=|youtu\\.be/|/shorts/|/live/|/embed/)([A-Za-z0-9_-]{11})")
            .find(url)?.groupValues?.get(1)
}
