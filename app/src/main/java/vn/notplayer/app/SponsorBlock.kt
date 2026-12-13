package vn.notplayer.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.URLEncoder

/** Community-submitted segments to skip (sponsors, intros, non-music parts) from sponsor.ajay.app. */
object SponsorBlock {
    class Segment(val start: Double, val end: Double)

    private val BASE = listOf("sponsor", "selfpromo", "interaction", "intro", "outro", "preview")

    fun categories(): List<String> {
        val list = mutableListOf<String>()
        if (Library.sponsorSkip) list += BASE
        if (Library.skipOfftopic) list += "music_offtopic"
        return list
    }

    suspend fun segments(videoId: String, categories: List<String>): List<Segment> =
        withContext(Dispatchers.IO) {
            if (categories.isEmpty()) return@withContext emptyList()
            try {
                val cats = URLEncoder.encode(JSONArray(categories).toString(), "UTF-8")
                val url = "https://sponsor.ajay.app/api/skipSegments?videoID=$videoId&categories=$cats"
                val request = okhttp3.Request.Builder().url(url).build()
                YtDownloader.instance.client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext emptyList()
                    val arr = JSONArray(response.body.string())
                    val out = mutableListOf<Segment>()
                    for (i in 0 until arr.length()) {
                        val seg = arr.getJSONObject(i).optJSONArray("segment") ?: continue
                        val start = seg.optDouble(0, -1.0)
                        val end = seg.optDouble(1, -1.0)
                        if (start >= 0 && end > start + 1) out += Segment(start, end)
                    }
                    out.sortedBy { it.start }
                }
            } catch (e: Exception) {
                emptyList()
            }
        }
}
