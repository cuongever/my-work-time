package vn.notplayer.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.Image
import org.schabi.newpipe.extractor.InfoItem
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.Page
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

    /** Videos at least this long count as "long" (mixes, full albums, live sets). */
    const val LONG_VIDEO_SEC = 20 * 60L

    class Resolved(
        val streamUrl: String,
        val dashManifest: String?,
        val title: String,
        val artist: String,
        val thumb: String?,
        val durationSec: Long,
        val related: List<Track>
    )

    class DownloadSource(
        val url: String,
        val contentLength: Long,
        val title: String,
        val artist: String,
        val thumb: String?,
        val durationSec: Long
    )

    /**
     * Searches YouTube. With [minDurationSec] > 0 only longer videos are kept, and a few more
     * result pages are fetched so the list is not too short.
     */
    suspend fun search(query: String, filter: String, minDurationSec: Long = 0): List<Track> =
        withContext(Dispatchers.IO) {
            val service = ServiceList.YouTube
            val handler = service.searchQHFactory.fromQuery(query, listOf(filter), "")
            val info = SearchInfo.getInfo(service, handler)
            val out = toTracks(info.relatedItems)
                .filter { it.durationSec >= minDurationSec }
                .toMutableList()
            var page: Page? = info.nextPage
            var pages = 0
            while (minDurationSec > 0 && out.size < 12 && Page.isValid(page) && pages < 3) {
                val more = SearchInfo.getMoreItems(service, handler, page)
                for (t in toTracks(more.items)) {
                    if (t.durationSec >= minDurationSec && out.none { it.url == t.url }) out += t
                }
                page = more.nextPage
                pages++
            }
            out
        }

    suspend fun resolve(url: String, highQuality: Boolean): Resolved = withContext(Dispatchers.IO) {
        val info = StreamInfo.getInfo(ServiceList.YouTube, url)
        val candidates = audioCandidates(info)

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

        val related = try {
            toTracks(info.relatedItems).filter { it.url != url }
        } catch (e: Exception) {
            emptyList()
        }

        Resolved(
            streamUrl = stream.content,
            dashManifest = manifest,
            title = info.name,
            artist = info.uploaderName ?: "",
            thumb = bestThumb(info.thumbnails),
            durationSec = info.duration,
            related = related
        )
    }

    /** Picks the best audio file to download (M4A preferred, as it decodes everywhere). */
    suspend fun downloadSource(url: String): DownloadSource = withContext(Dispatchers.IO) {
        val info = StreamInfo.getInfo(ServiceList.YouTube, url)
        val candidates = audioCandidates(info)
        val m4a = candidates.filter { it.format == MediaFormat.M4A }
        val stream = m4a.ifEmpty { candidates }.maxByOrNull { it.averageBitrate }!!
        val fromItag = stream.itagItem?.contentLength ?: -1L
        val length = if (fromItag > 0) {
            fromItag
        } else {
            Regex("[?&]clen=(\\d+)").find(stream.content)?.groupValues?.get(1)?.toLongOrNull() ?: -1L
        }
        DownloadSource(
            url = stream.content,
            contentLength = length,
            title = info.name,
            artist = info.uploaderName ?: "",
            thumb = bestThumb(info.thumbnails),
            durationSec = info.duration
        )
    }

    private fun audioCandidates(info: StreamInfo): List<AudioStream> {
        val progressive = info.audioStreams.filter {
            it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && it.isUrl
        }
        val original = progressive.filter {
            it.audioTrackType == null || it.audioTrackType == AudioTrackType.ORIGINAL
        }
        val candidates = original.ifEmpty { progressive }
        if (candidates.isEmpty()) {
            throw IOException("Không tìm thấy luồng âm thanh cho bài này")
        }
        return candidates
    }

    private fun toTracks(items: List<InfoItem>): List<Track> =
        items.filterIsInstance<StreamInfoItem>()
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

    private fun bestThumb(images: List<Image>?): String? {
        if (images.isNullOrEmpty()) return null
        val sized = images.filter { it.height in 1..720 }
        return (sized.maxByOrNull { it.height } ?: images.last()).url
    }

    /** What YouTube suggests while you type a song or singer's name. */
    suspend fun suggestions(query: String): List<String> = withContext(Dispatchers.IO) {
        ServiceList.YouTube.suggestionExtractor.suggestionList(query).filter { it.isNotBlank() }.take(10)
    }

    /** Finds the 11-character YouTube video id in a link. */
    fun videoId(url: String): String? =
        Regex("(?:v=|youtu\\.be/|/shorts/|/live/|/embed/)([A-Za-z0-9_-]{11})")
            .find(url)?.groupValues?.get(1)

    fun isLocal(url: String): Boolean = url.startsWith("content:") || url.startsWith("file:")
}
