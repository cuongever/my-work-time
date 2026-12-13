package vn.notplayer.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.notplayer.app.Library
import vn.notplayer.app.PlayerUi
import vn.notplayer.app.Track
import vn.notplayer.app.YouTube
import java.util.Calendar

/** A genre chip on the home screen and the search it runs. */
private class Chip(
    val label: String,
    val query: String,
    val filter: String = YouTube.FILTER_SONGS,
    val minDurationSec: Long = 0
)

private val CHIPS = listOf(
    Chip("Tất cả", "nhạc Việt hay nhất"),
    Chip("Mix dài", "nhạc chill mix 1 giờ", YouTube.FILTER_VIDEOS, YouTube.LONG_VIDEO_SEC),
    Chip("V-Pop", "vpop mới nhất"),
    Chip("Lo-fi", "lofi chill việt"),
    Chip("Acoustic", "acoustic cover việt"),
    Chip("Rap Việt", "rap việt"),
    Chip("Không lời", "nhạc không lời thư giãn", YouTube.FILTER_VIDEOS, YouTube.LONG_VIDEO_SEC),
    Chip("Bolero", "bolero"),
    Chip("US-UK", "top hits")
)

object HomeState {
    var chip by mutableStateOf(0)
    val results = mutableStateMapOf<Int, List<Track>>()
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
}

@Composable
fun HomeScreen(player: PlayerUi, onSearch: () -> Unit, onSettings: () -> Unit, onPlayed: () -> Unit) {
    val history by Library.history.collectAsState()
    val chip = HomeState.chip

    LaunchedEffect(chip) {
        if (HomeState.results[chip] == null) load(chip)
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 20.dp, bottom = 16.dp)) {
        item {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Palette.Accent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Ic.Note, contentDescription = null, tint = Palette.OnAccent, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(greeting(), color = Palette.Muted, fontSize = 12.sp)
                    Text("Nốt", color = Palette.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }
                Box(
                    Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(Palette.Surface).clickable(onClick = onSettings),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Ic.Settings, contentDescription = "Cài đặt", tint = Palette.Text, modifier = Modifier.size(20.dp))
                }
            }
        }
        item {
            Row(
                Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Pill("Không quảng cáo", Ic.Shield, Palette.Mint, Palette.MintBg)
                Pill(
                    if (Library.playScreenOff) "Phát nền: Bật" else "Phát nền: Tắt",
                    Ic.Moon, Palette.Soft, Palette.Surface
                )
            }
        }
        item {
            Row(
                Modifier
                    .padding(start = 20.dp, end = 20.dp, top = 16.dp)
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Palette.Surface)
                    .clickable(onClick = onSearch)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Ic.Search, contentDescription = null, tint = Palette.Muted, modifier = Modifier.size(20.dp))
                Text("Tìm bài hát, nghệ sĩ, video…", color = Palette.Muted, fontSize = 14.sp)
            }
        }
        item {
            LazyRow(
                Modifier.padding(top = 16.dp),
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(CHIPS) { i, c ->
                    val on = i == chip
                    Text(
                        c.label,
                        color = if (on) Palette.OnAccent else Palette.Soft,
                        fontSize = 13.sp,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (on) Palette.Accent else Palette.Surface)
                            .clickable { HomeState.chip = i }
                            .padding(horizontal = 14.dp, vertical = 9.dp)
                    )
                }
            }
        }

        if (history.isNotEmpty()) {
            item {
                Column {
                    Spacer(Modifier.height(20.dp))
                    SectionTitle("Nghe gần đây")
                    Spacer(Modifier.height(8.dp))
                }
            }
            val recent = history.take(4)
            items(recent.chunked(2).size) { row ->
                Row(
                    Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (j in 0..1) {
                        val index = row * 2 + j
                        if (index < recent.size) {
                            val t = recent[index]
                            Row(
                                Modifier
                                    .weight(1f)
                                    .height(56.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Palette.Surface)
                                    .clickable {
                                        player.playList(history, index)
                                        onPlayed()
                                    },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Artwork(t.thumb, t.url, Modifier.size(56.dp))
                                Text(
                                    t.title,
                                    color = Palette.Text,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    lineHeight = 16.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp)
                                )
                            }
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        item {
            Column {
                Spacer(Modifier.height(20.dp))
                SectionTitle(
                    if (CHIPS[chip].minDurationSec > 0) "Video dài · " + CHIPS[chip].label
                    else "Dành cho bạn · " + CHIPS[chip].label
                )
                Spacer(Modifier.height(4.dp))
            }
        }

        val list = HomeState.results[chip]
        when {
            HomeState.loading && list == null -> item { CenterLoading() }
            HomeState.error != null && list == null -> item {
                ErrorBox(HomeState.error ?: "") { HomeState.results.remove(chip); HomeState.error = null; HomeState.chip = chip }
            }
            list != null -> {
                itemsIndexed(list) { i, t ->
                    TrackRow(t, playing = t.url == player.currentUrl) {
                        player.playList(list, i)
                        onPlayed()
                    }
                }
            }
        }
    }

    // Retry after an error: re-run the search when the results were cleared.
    LaunchedEffect(HomeState.results[chip] == null, HomeState.error == null) {
        if (HomeState.results[chip] == null && HomeState.error == null && !HomeState.loading) load(chip)
    }
}

private suspend fun load(chip: Int) {
    HomeState.loading = true
    HomeState.error = null
    try {
        val c = CHIPS[chip]
        HomeState.results[chip] = YouTube.search(c.query, c.filter, c.minDurationSec)
    } catch (e: Exception) {
        HomeState.error = "Không tải được danh sách. Kiểm tra kết nối mạng."
    } finally {
        HomeState.loading = false
    }
}

private fun greeting(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 5..10 -> "Chào buổi sáng"
    in 11..12 -> "Chào buổi trưa"
    in 13..17 -> "Chào buổi chiều"
    else -> "Chào buổi tối"
}
