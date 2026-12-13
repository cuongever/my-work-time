package vn.notplayer.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import vn.notplayer.app.Library
import vn.notplayer.app.PlayerUi
import vn.notplayer.app.Track
import vn.notplayer.app.YouTube

private class Filter(val label: String, val filter: String, val minDurationSec: Long = 0)

private val FILTERS = listOf(
    Filter("Bài hát", YouTube.FILTER_SONGS),
    Filter("Video", YouTube.FILTER_VIDEOS),
    Filter("Video dài", YouTube.FILTER_VIDEOS, YouTube.LONG_VIDEO_SEC),
    Filter("Tất cả", YouTube.FILTER_ALL)
)

object SearchState {
    var query by mutableStateOf("")
    var filter by mutableStateOf(0)
    var results by mutableStateOf<List<Track>>(emptyList())
    var searched by mutableStateOf("")
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)

    /** True while the person is typing: show suggestions instead of results. */
    var typing by mutableStateOf(true)
    var suggestions by mutableStateOf<List<String>>(emptyList())
}

private suspend fun runSearch() {
    val q = SearchState.query.trim()
    if (q.isEmpty()) return
    SearchState.typing = false
    Library.addRecentSearch(q)
    SearchState.loading = true
    SearchState.error = null
    try {
        val link = YouTube.videoId(q)
        SearchState.results = if (link != null && q.contains("you")) {
            listOf(Track(url = "https://www.youtube.com/watch?v=$link", title = q, artist = "Liên kết YouTube", thumb = null, durationSec = 0))
        } else {
            val f = FILTERS[SearchState.filter]
            YouTube.search(q, f.filter, f.minDurationSec)
        }
        SearchState.searched = q
    } catch (e: Exception) {
        SearchState.error = "Không tìm được. Kiểm tra kết nối mạng rồi thử lại."
    } finally {
        SearchState.loading = false
    }
}

@Composable
fun SearchScreen(player: PlayerUi, onBack: () -> Unit, onPlayed: () -> Unit) {
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    val recent by Library.recentSearches.collectAsState()

    LaunchedEffect(Unit) {
        if (SearchState.query.isEmpty()) {
            SearchState.typing = true
            focus.requestFocus()
        }
    }

    // Suggestions as you type, like the YouTube search box.
    LaunchedEffect(SearchState.query, SearchState.typing) {
        val q = SearchState.query.trim()
        if (!SearchState.typing || q.isEmpty()) {
            SearchState.suggestions = emptyList()
            return@LaunchedEffect
        }
        delay(250)
        SearchState.suggestions = try {
            YouTube.suggestions(q)
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun searchFor(text: String) {
        SearchState.query = text
        keyboard?.hide()
        scope.launch { runSearch() }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.padding(start = 8.dp, end = 20.dp, top = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Ic.Back, contentDescription = "Quay lại", tint = Palette.Text)
            }
            Row(
                Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Palette.Surface)
                    .border(BorderStroke(1.5.dp, Palette.Accent), RoundedCornerShape(14.dp))
                    .padding(start = 14.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Ic.Search, contentDescription = null, tint = Palette.Muted, modifier = Modifier.size(20.dp))
                Box(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                    if (SearchState.query.isEmpty()) {
                        Text("Tìm bài hát, nghệ sĩ, video…", color = Palette.Muted, fontSize = 15.sp)
                    }
                    BasicTextField(
                        value = SearchState.query,
                        onValueChange = {
                            SearchState.query = it
                            SearchState.typing = true
                        },
                        singleLine = true,
                        textStyle = TextStyle(color = Palette.Text, fontSize = 15.sp),
                        cursorBrush = SolidColor(Palette.Accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = {
                            keyboard?.hide()
                            scope.launch { runSearch() }
                        }),
                        modifier = Modifier.fillMaxWidth().focusRequester(focus)
                    )
                }
                if (SearchState.query.isNotEmpty()) {
                    IconButton(onClick = {
                        SearchState.query = ""
                        SearchState.typing = true
                        focus.requestFocus()
                    }) {
                        Icon(Ic.Close, contentDescription = "Xoá", tint = Palette.Muted, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        Row(
            Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FILTERS.forEachIndexed { i, f ->
                val on = i == SearchState.filter
                Text(
                    f.label,
                    color = if (on) Palette.OnAccent else Palette.Soft,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (on) Palette.Accent else Palette.Surface)
                        .clickable {
                            if (SearchState.filter != i) {
                                SearchState.filter = i
                                scope.launch { runSearch() }
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                )
            }
        }

        Row(
            Modifier.padding(horizontal = 20.dp).padding(bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Ic.Shield, contentDescription = null, tint = Palette.Mint, modifier = Modifier.size(15.dp))
            Text("Kết quả từ YouTube · phát không quảng cáo", color = Palette.Mint, fontSize = 12.sp)
        }

        when {
            SearchState.typing && SearchState.query.isBlank() && recent.isNotEmpty() ->
                SuggestionList(
                    title = "Tìm gần đây",
                    items = recent,
                    icon = Ic.Timer,
                    onPick = { searchFor(it) },
                    onFill = { SearchState.query = it },
                    onClear = { Library.clearRecentSearches() }
                )
            SearchState.typing && SearchState.suggestions.isNotEmpty() ->
                SuggestionList(
                    title = null,
                    items = SearchState.suggestions,
                    icon = Ic.Search,
                    onPick = { searchFor(it) },
                    onFill = { SearchState.query = it }
                )
            SearchState.loading -> CenterLoading()
            SearchState.error != null -> ErrorBox(SearchState.error ?: "") { scope.launch { runSearch() } }
            SearchState.searched.isNotEmpty() && SearchState.results.isEmpty() ->
                Text("Không có kết quả cho “${SearchState.searched}”", color = Palette.Muted, modifier = Modifier.padding(20.dp))
            SearchState.results.isEmpty() ->
                Text(
                    "Gõ tên bài hát hoặc dán link YouTube rồi bấm tìm.",
                    color = Palette.Muted,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(20.dp)
                )
            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
                val list = SearchState.results
                itemsIndexed(list) { i, t ->
                    TrackRow(t, playing = t.url == player.currentUrl) {
                        player.playList(list, i)
                        onPlayed()
                    }
                }
            }
        }
    }
}

@Composable
private fun SuggestionList(
    title: String?,
    items: List<String>,
    icon: ImageVector,
    onPick: (String) -> Unit,
    onFill: (String) -> Unit,
    onClear: (() -> Unit)? = null
) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        if (title != null) {
            item {
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(title, color = Palette.Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    if (onClear != null) {
                        Text(
                            "Xoá",
                            color = Palette.Muted,
                            fontSize = 13.sp,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClear).padding(10.dp)
                        )
                    }
                }
            }
        }
        items(items) { text ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { onPick(text) }
                    .padding(start = 20.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(icon, contentDescription = null, tint = Palette.Muted, modifier = Modifier.size(18.dp))
                Text(
                    text,
                    color = Palette.Text,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = 14.dp, vertical = 14.dp)
                )
                IconButton(onClick = { onFill(text) }) {
                    Icon(Ic.Fill, contentDescription = "Điền vào ô tìm kiếm", tint = Palette.Muted, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
