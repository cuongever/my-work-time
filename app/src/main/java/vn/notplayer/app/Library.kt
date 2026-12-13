package vn.notplayer.app

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray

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

    fun init(context: Context) {
        prefs = context.getSharedPreferences("not_player", Context.MODE_PRIVATE)
        history.value = loadHistory()
        playedCount.value = prefs.getInt("played", 0)
        skippedCount.value = prefs.getInt("skipped", 0)
        savedSeconds.value = prefs.getLong("saved_seconds", 0L)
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
