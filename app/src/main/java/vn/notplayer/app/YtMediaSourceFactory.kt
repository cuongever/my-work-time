package vn.notplayer.app

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.dash.manifest.DashManifestParser
import androidx.media3.exoplayer.drm.DrmSessionManagerProvider
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper
import java.io.ByteArrayInputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/** DASH manifests built for resolved tracks, keyed by the track's YouTube link. */
object ManifestCache {
    private val map = ConcurrentHashMap<String, String>()
    fun put(id: String, manifest: String) { map[id] = manifest }
    fun remove(id: String) { map.remove(id) }
    fun get(id: String): String? = map[id]
}

/**
 * Requests to googlevideo.com need the same shape YouTube's own players use:
 * POST with a tiny body, a request counter (rn) and matching headers.
 */
@OptIn(UnstableApi::class)
object YtDataSource {
    private val requestNumber = AtomicLong(0)
    private val POST_BODY = byteArrayOf(0x78, 0)
    private const val YOUTUBE = "https://www.youtube.com"

    fun factory(): DataSource.Factory {
        val http = DefaultHttpDataSource.Factory()
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(30_000)
            .setAllowCrossProtocolRedirects(true)
        return ResolvingDataSource.Factory(http) { spec -> rewrite(spec) }
    }

    fun nextRn(): Long = requestNumber.incrementAndGet()

    /** Headers YouTube expects on a videoplayback request for [url]. */
    fun headersFor(url: String): Map<String, String> {
        val headers = HashMap<String, String>()
        headers["User-Agent"] = if (YoutubeParsingHelper.isVisionOsStreamingUrl(url)) {
            YoutubeParsingHelper.getVisionOsUserAgent(null)
        } else {
            YtDownloader.USER_AGENT
        }
        if (YoutubeParsingHelper.isWebStreamingUrl(url)) {
            headers["Origin"] = YOUTUBE
            headers["Referer"] = YOUTUBE
            headers["Sec-Fetch-Dest"] = "empty"
            headers["Sec-Fetch-Mode"] = "cors"
            headers["Sec-Fetch-Site"] = "cross-site"
        }
        headers["TE"] = "trailers"
        return headers
    }

    val postBody: ByteArray get() = POST_BODY.copyOf()

    private fun rewrite(spec: DataSpec): DataSpec {
        val uri = spec.uri
        if (uri.scheme != "https" && uri.scheme != "http") return spec
        if (uri.path?.startsWith("/videoplayback") != true) return spec

        var url = uri.toString()
        if (!url.contains("&rn=")) url += "&rn=" + nextRn()

        val headers = HashMap(spec.httpRequestHeaders)
        headers.putAll(headersFor(url))

        return spec.buildUpon()
            .setUri(Uri.parse(url))
            .setHttpMethod(DataSpec.HTTP_METHOD_POST)
            .setHttpBody(POST_BODY)
            .setHttpRequestHeaders(headers)
            .build()
    }
}

/** Plays a resolved track from its DASH manifest when there is one, else as a plain file. */
@OptIn(UnstableApi::class)
class YtMediaSourceFactory(context: Context) : MediaSource.Factory {
    // DefaultDataSource reads downloaded files (content://, file://) and sends web links to YouTube.
    private val dataSourceFactory = DefaultDataSource.Factory(context, YtDataSource.factory())
    private val progressive = ProgressiveMediaSource.Factory(dataSourceFactory)
    private val dash = DashMediaSource.Factory(dataSourceFactory)

    override fun setDrmSessionManagerProvider(provider: DrmSessionManagerProvider): MediaSource.Factory {
        progressive.setDrmSessionManagerProvider(provider)
        dash.setDrmSessionManagerProvider(provider)
        return this
    }

    override fun setLoadErrorHandlingPolicy(policy: LoadErrorHandlingPolicy): MediaSource.Factory {
        progressive.setLoadErrorHandlingPolicy(policy)
        dash.setLoadErrorHandlingPolicy(policy)
        return this
    }

    override fun getSupportedTypes(): IntArray = intArrayOf(C.CONTENT_TYPE_DASH, C.CONTENT_TYPE_OTHER)

    override fun createMediaSource(mediaItem: MediaItem): MediaSource {
        val manifest = ManifestCache.get(mediaItem.mediaId)
        val uri = mediaItem.localConfiguration?.uri
        if (manifest != null && uri != null && uri.scheme != "lazy") {
            try {
                val parsed = DashManifestParser().parse(
                    uri, ByteArrayInputStream(manifest.toByteArray(Charsets.UTF_8))
                )
                return dash.createMediaSource(parsed, mediaItem)
            } catch (e: Exception) {
                // fall back to progressive playback below
            }
        }
        return progressive.createMediaSource(mediaItem)
    }
}
