package vn.notplayer.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.notplayer.app.Downloads
import vn.notplayer.app.Library
import vn.notplayer.app.Mp3Converter
import vn.notplayer.app.PlayerUi
import vn.notplayer.app.formatDuration
import java.util.Locale

@Composable
fun LibraryScreen(player: PlayerUi, onPlayed: () -> Unit) {
    val history by Library.history.collectAsState()
    val downloads by Library.downloads.collectAsState()
    val pending by Downloads.pending.collectAsState()
    val states by Downloads.states.collectAsState()
    val download = LocalDownload.current
    val context = LocalContext.current
    var tab by rememberSaveable { mutableStateOf(0) }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 20.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Thư viện", color = Palette.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            if (tab == 1 && history.isNotEmpty()) {
                IconButton(onClick = { Library.clearHistory() }) {
                    Icon(Ic.Trash, contentDescription = "Xoá lịch sử", tint = Palette.Muted)
                }
            }
        }
        Row(Modifier.padding(horizontal = 20.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Đã tải · ${downloads.size}", "Lịch sử · ${history.size}").forEachIndexed { i, label ->
                val on = i == tab
                Text(
                    label,
                    color = if (on) Palette.OnAccent else Palette.Soft,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (on) Palette.Accent else Palette.Surface)
                        .clickable { tab = i }
                        .padding(horizontal = 14.dp, vertical = 9.dp)
                )
            }
        }

        if (tab == 0) {
            if (downloads.isEmpty() && pending.isEmpty()) {
                Text(
                    "Chưa có bài nào được tải. Bấm biểu tượng tải ở cạnh mỗi bài để lưu MP3 vào máy, nghe được cả khi không có mạng.",
                    color = Palette.Muted,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    modifier = Modifier.padding(20.dp)
                )
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
                    items(pending.filter { states[it.url] != null }, key = { "p" + it.url }) { t ->
                        val st = states[t.url]
                        val phase = st?.phase
                        val prog = st?.progress ?: 0f
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Artwork(t.thumb, t.url, Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)), 22.dp)
                            Column(Modifier.weight(1f)) {
                                Text(t.title, color = Palette.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val label = when (phase) {
                                    Downloads.Phase.Queued -> "Đang chờ…"
                                    Downloads.Phase.Downloading -> "Đang tải " + (prog * 100).toInt() + "%"
                                    Downloads.Phase.Converting -> "Đang chuyển sang MP3 " + (prog * 100).toInt() + "%"
                                    Downloads.Phase.Saving -> "Đang lưu…"
                                    Downloads.Phase.Failed -> "Lỗi: " + (st?.message ?: "không rõ")
                                    else -> ""
                                }
                                Text(
                                    label,
                                    color = if (phase == Downloads.Phase.Failed) Palette.Accent else Palette.Muted,
                                    fontSize = 12.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (st?.active == true) {
                                    val overall = when (phase) {
                                        Downloads.Phase.Downloading -> prog * 0.5f
                                        Downloads.Phase.Converting -> 0.5f + prog * 0.5f
                                        Downloads.Phase.Saving -> 1f
                                        else -> 0f
                                    }
                                    LinearProgressIndicator(
                                        progress = { overall },
                                        color = Palette.Accent,
                                        trackColor = Palette.Track,
                                        modifier = Modifier.padding(top = 6.dp).fillMaxWidth().height(3.dp)
                                    )
                                }
                            }
                            if (phase == Downloads.Phase.Failed) {
                                IconButton(onClick = { Downloads.dismiss(t.url); download(t) }) {
                                    Icon(Ic.Retry, contentDescription = "Tải lại", tint = Palette.Accent)
                                }
                                IconButton(onClick = { Downloads.dismiss(t.url) }) {
                                    Icon(Ic.Close, contentDescription = "Bỏ qua", tint = Palette.Muted, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                    itemsIndexed(downloads, key = { _, d -> d.localUri }) { i, d ->
                        val playing = player.currentUrl == d.localUri
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    player.playList(downloads.map { it.localTrack() }, i)
                                    onPlayed()
                                }
                                .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box {
                                Artwork(d.track.thumb, d.source, Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)), 22.dp)
                            }
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text(
                                    d.track.title,
                                    color = if (playing) Palette.Accent else Palette.Text,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val info = listOf(
                                    d.track.artist,
                                    "MP3",
                                    String.format(Locale.US, "%.1f MB", d.bytes / 1_048_576.0),
                                    formatDuration(d.track.durationSec)
                                ).filter { it.isNotBlank() }.joinToString(" · ")
                                Text(info, color = Palette.Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = {
                                Mp3Converter.deleteFile(context, d.localUri)
                                Library.removeDownload(d)
                                Downloads.dismiss(d.source)
                                Library.notify("Đã xoá: " + d.track.title)
                            }) {
                                Icon(Ic.Trash, contentDescription = "Xoá file", tint = Palette.Muted, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                    item {
                        Text(
                            "File MP3 nằm trong thư mục Nhạc/Nốt của máy, mở được bằng mọi trình nghe nhạc.",
                            color = Palette.Muted,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                        )
                    }
                }
            }
        } else {
            if (history.isEmpty()) {
                Text(
                    "Chưa có bài nào. Những bài bạn nghe sẽ hiện ở đây.",
                    color = Palette.Muted,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(20.dp)
                )
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
                    itemsIndexed(history) { i, t ->
                        TrackRow(t, playing = t.url == player.currentUrl) {
                            player.playList(history, i)
                            onPlayed()
                        }
                    }
                }
            }
        }
    }
}
