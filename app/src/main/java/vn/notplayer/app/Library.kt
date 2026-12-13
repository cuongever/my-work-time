package vn.notplayer.app

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject

/** Settings, listening history and stats, shared by the UI and the playback service. */
object Library {
    private lateinit var prefs: SharedPreferences

    val history = MutableStateFlow<List<Track>>(emptyList())
    val playedCount = MutableStateFlow(0)
    val skippedCount = MutableStateFlow(0)
    val savedSeconds = MutableStateFlow(0L)

    /** Time (epoch ms) at which playback should pause, or null when the sleep timer is off. */
    val sleepAt = MutableStateFlow<Long?>(null)
    val sleepMinutes = MutableStateFlow(0)

    /** Last playback problem to show in the player, cleared when a new track starts. */
    val lastError = MutableStateFlow<String?>(null)

    /** Short message shown at the bottom of the screen for a moment. */
    val notice = MutableStateFlow<String?>(null)

    /** Songs YouTube suggests for the track playing now: (track link, suggestions). */
    val related = MutableStateFlow<Pair<String, List<Track>>?>(null)

    /** MP3 files saved on this phone. */
    val downloads = MutableStateFlow<List<Download>>(emptyList())

    class Download(val track: Track, val source: String, val localUri: String, val bytes: Long) {
        fun toJson(): JSONObject = JSONObject()
            .put("track", track.toJson())
            .put("source", source)
            .put("uri", localUri)
            .put("bytes", bytes)

        /** The same track, pointing at the file on the phone. */
        fun localTrack(): Track = track.copy(url = localUri)

        companion object {
            fun fromJson(o: JSONObject) = Download(
                Track.fromJson(o.getJSONObject("track")),
                o.optString("source"),
                o.optString("uri"),
                o.optLong("bytes")
            )
        }
    }

    fun init(context: Context) {
        prefs = context.getSharedPreferences("not_player", Context.MODE_PRIVATE)
        history.value = loadHistory()
        playedCount.value = prefs.getInt("played", 0)
        skippedCount.value = prefs.getInt("skipped", 0)
        savedSeconds.value = prefs.getLong("saved_seconds", 0L)
        downloads.value = loadDownloads()
        recentSearches.value = try {
            val arr = JSONArray(prefs.getString("recent_searches", "[]"))
            (0 until arr.length()).map { arr.getString(it) }
        } catch (e: Exception) {
            emptyList()
        }
        positions = try {
            JSONObject(prefs.getString("positions", "{}") ?: "{}")
        } catch (e: Exception) {
            JSONObject()
        }
    }

    /** Last searches, newest first. */
    val recentSearches = MutableStateFlow<List<String>>(emptyList())

    fun addRecentSearch(query: String) {
        val list = (listOf(query) + recentSearches.value.filter { !it.equals(query, ignoreCase = true) }).take(12)
        recentSearches.value = list
        prefs.edit { putString("recent_searches", JSONArray(list).toString()) }
    }

    fun clearRecentSearches() {
        recentSearches.value = emptyList()
        prefs.edit { remove("recent_searches") }
    }

    fun notify(message: String) {
        notice.value = message
    }

    var sponsorSkip: Boolean
        get() = prefs.getBoolean("sponsor_skip", true)
        set(v) = prefs.edit { putBoolean("sponsor_skip", v) }

    var skipOfftopic: Boolean
        get() = prefs.getBoolean("skip_offtopic", true)
        set(v) = prefs.edit { putBoolean("skip_offtopic", v) }

    var playScreenOff: Boolean
        get() = prefs.getBoolean("play_screen_off", true)
        set(v) = prefs.edit { putBoolean("play_screen_off", v) }

    var playInBackground: Boolean
        get() = prefs.getBoolean("play_background", true)
        set(v) = prefs.edit { putBoolean("play_background", v) }

    var highQuality: Boolean
        get() = prefs.getBoolean("high_quality", true)
        set(v) = prefs.edit { putBoolean("high_quality", v) }

    var autoplay: Boolean
        get() = prefs.getBoolean("autoplay", true)
        set(v) = prefs.edit { putBoolean("autoplay", v) }

    // region Downloads

    fun downloadFor(sourceUrl: String): Download? = downloads.value.firstOrNull { it.source == sourceUrl }

    fun addDownload(d: Download) {
        downloads.value = listOf(d) + downloads.value.filter { it.source != d.source }
        saveDownloads()
    }

    fun removeDownload(d: Download) {
        downloads.value = downloads.value.filter { it.localUri != d.localUri }
        saveDownloads()
    }

    private fun saveDownloads() {
        val arr = JSONArray()
        downloads.value.forEach { arr.put(it.toJson()) }
        prefs.edit { putString("downloads", arr.toString()) }
    }

    private fun loadDownloads(): List<Download> = try {
        val arr = JSONArray(prefs.getString("downloads", "[]"))
        (0 until arr.length()).map { Download.fromJson(arr.getJSONObject(it)) }
    } catch (e: Exception) {
        emptyList()
    }

    // endregion

    // region Where you stopped in long videos

    private var positions = JSONObject()

    fun positionFor(url: String): Long = positions.optLong(url, 0L)

    fun savePosition(url: String, ms: Long) {
        if (ms <= 0) positions.remove(url) else positions.put(url, ms)
        if (positions.length() > 80) {
            val first = positions.keys().next()
            positions.remove(first)
        }
        prefs.edit { putString("positions", positions.toString()) }
    }

    // endregion

    fun addHistory(track: Track) {
        if (track.url.isBlank()) return
        val list = (listOf(track) + history.value.filter { it.url != track.url }).take(60)
        history.value = list
        playedCount.value = playedCount.value + 1
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        prefs.edit {
            putString("history", arr.toString())
            putInt("played", playedCount.value)
        }
    }

    fun clearHistory() {
        history.value = emptyList()
        prefs.edit { remove("history") }
    }

    fun addSkip(seconds: Double) {
        skippedCount.value = skippedCount.value + 1
        savedSeconds.value = savedSeconds.value + seconds.toLong()
        prefs.edit {
            putInt("skipped", skippedCount.value)
            putLong("saved_seconds", savedSeconds.value)
        }
    }

    /** Cycles the sleep timer: off → 15 → 30 → 60 → off. */
    fun cycleSleepTimer() {
        val next = when (sleepMinutes.value) {
            0 -> 15
            15 -> 30
            30 -> 60
            else -> 0
        }
        sleepMinutes.value = next
        sleepAt.value = if (next == 0) null else System.currentTimeMillis() + next * 60_000L
    }

    fun clearSleepTimer() {
        sleepMinutes.value = 0
        sleepAt.value = null
    }

    private fun loadHistory(): List<Track> = try {
        val arr = JSONArray(prefs.getString("history", "[]"))
        (0 until arr.length()).map { Track.fromJson(arr.getJSONObject(it)) }
    } catch (e: Exception) {
        emptyList()
    }
}
