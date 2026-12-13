package vn.notplayer.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import vn.notplayer.app.Library
import vn.notplayer.app.PlayerUi
import vn.notplayer.app.Track
import vn.notplayer.app.YouTube
import vn.notplayer.app.formatDuration

@Composable
fun PlayerScreen(player: PlayerUi, onClose: () -> Unit) {
    val serviceError by Library.lastError.collectAsState()
    val sleepMinutes by Library.sleepMinutes.collectAsState()
    var screenOff by remember { mutableStateOf(Library.playScreenOff) }
    var sponsor by remember { mutableStateOf(Library.sponsorSkip) }
    var autoplay by remember { mutableStateOf(Library.autoplay) }
    val related by Library.related.collectAsState()
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Palette.Bg)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) {
                Icon(Ic.Down, contentDescription = "Thu nhỏ trình phát", tint = Palette.Text)
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("ĐANG PHÁT TỪ YOUTUBE", color = Palette.Muted, fontSize = 11.sp, letterSpacing = 1.sp)
                Text("Không quảng cáo", color = Palette.Mint, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            IconButton(onClick = { Library.cycleSleepTimer() }) {
                Icon(Ic.Timer, contentDescription = "Hẹn giờ tắt", tint = if (sleepMinutes > 0) Palette.Accent else Palette.Text)
            }
        }

        Artwork(
            player.artwork,
            player.currentUrl ?: "",
            Modifier.fillMaxWidth().aspectRatio(16f / 10f).clip(RoundedCornerShape(20.dp)),
            iconSize = 140.dp
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                player.title.ifBlank { "Chưa phát bài nào" },
                color = Palette.Text,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 28.sp
            )
            Text(player.artist, color = Palette.Muted, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
            val current = player.currentTrack()
            if (current != null && !YouTube.isLocal(current.url)) {
                DownloadButton(current, tint = Palette.Text)
            }
        }

        val duration = player.duration.coerceAtLeast(1L)
        val shown = if (dragging) dragValue else (player.position.toFloat() / duration).coerceIn(0f, 1f)
        Column {
            Slider(
                value = shown,
                onValueChange = { dragging = true; dragValue = it },
                onValueChangeFinished = {
                    player.seekTo((dragValue * duration).toLong())
                    dragging = false
                },
                colors = SliderDefaults.colors(
                    thumbColor = Palette.Text,
                    activeTrackColor = Palette.Accent,
                    inactiveTrackColor = Palette.Line
                )
            )
            Row {
                Text(formatDuration((shown * duration / 1000).toLong()).ifEmpty { "0:00" }, color = Palette.Muted, fontSize = 12.sp)
                Spacer(Modifier.weight(1f))
                Text(formatDuration(player.duration / 1000).ifEmpty { "--:--" }, color = Palette.Muted, fontSize = 12.sp)
            }
        }

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { player.toggleShuffle() }) {
                Icon(Ic.Shuffle, contentDescription = "Phát ngẫu nhiên", tint = if (player.shuffle) Palette.Accent else Palette.Muted)
            }
            IconButton(onClick = { player.previous() }, modifier = Modifier.size(52.dp)) {
                Icon(Ic.Prev, contentDescription = "Bài trước", tint = Palette.Text, modifier = Modifier.size(28.dp))
            }
            Box(
                Modifier.size(72.dp).clip(CircleShape).background(Palette.Accent).clickable { player.togglePlay() },
                contentAlignment = Alignment.Center
            ) {
                if (player.isBuffering) {
                    CircularProgressIndicator(color = Palette.OnAccent, strokeWidth = 3.dp, modifier = Modifier.size(30.dp))
                } else {
                    Icon(
                        if (player.isPlaying) Ic.Pause else Ic.Play,
                        contentDescription = if (player.isPlaying) "Tạm dừng" else "Phát",
                        tint = Palette.OnAccent,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
            IconButton(onClick = { player.next() }, modifier = Modifier.size(52.dp)) {
                Icon(Ic.Next, contentDescription = "Bài tiếp theo", tint = Palette.Text, modifier = Modifier.size(28.dp))
            }
            IconButton(onClick = { player.cycleRepeat() }) {
                Icon(
                    if (player.repeatMode == Player.REPEAT_MODE_ONE) Ic.RepeatOne else Ic.Repeat,
                    contentDescription = "Lặp lại",
                    tint = if (player.repeatMode == Player.REPEAT_MODE_OFF) Palette.Muted else Palette.Accent
                )
            }
        }

        val error = serviceError ?: player.playerError
        if (error != null) {
            Text(
                error,
                color = Palette.Accent,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Card {
            ToggleRow(Ic.Moon, "Phát khi tắt màn hình", "Nhạc tiếp tục khi khoá máy", screenOff) {
                screenOff = it
                Library.playScreenOff = it
            }
            Divider(start = 64.dp)
            ToggleRow(Ic.Infinity, "Tự phát bài gợi ý", "Hết danh sách thì phát tiếp bài tương tự", autoplay) {
                autoplay = it
                Library.autoplay = it
            }
            Divider(start = 64.dp)
            ToggleRow(Ic.Shield, "Tự bỏ qua đoạn tài trợ", "Dùng dữ liệu SponsorBlock", sponsor) {
                sponsor = it
                Library.sponsorSkip = it
            }
            Divider(start = 64.dp)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { Library.cycleSleepTimer() }
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(Modifier.size(36.dp).clip(CircleShape).background(Palette.Surface2), contentAlignment = Alignment.Center) {
                    Icon(Ic.Timer, contentDescription = null, tint = Palette.Text, modifier = Modifier.size(18.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text("Hẹn giờ tắt", color = Palette.Text, fontSize = 15.sp)
                    Text("Chạm để đổi: tắt · 15 · 30 · 60 phút", color = Palette.Muted, fontSize = 12.sp)
                }
                Text(
                    if (sleepMinutes == 0) "Tắt" else "$sleepMinutes phút",
                    color = if (sleepMinutes == 0) Palette.Muted else Palette.Accent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        val suggestions = related?.takeIf { it.first == player.currentUrl }?.second.orEmpty()
        if (suggestions.isNotEmpty()) {
            Text(
                "Gợi ý cho bạn",
                color = Palette.Text,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp)
            )
            Column {
                for (t in suggestions.take(15)) {
                    SuggestionRow(t, onPlay = { player.playNow(t) }, onQueue = {
                        player.playNext(t)
                        Library.notify("Sẽ phát tiếp: " + t.title)
                    })
                }
            }
        } else if (player.currentUrl != null && !YouTube.isLocal(player.currentUrl ?: "")) {
            Text("Đang tìm bài gợi ý…", color = Palette.Muted, fontSize = 13.sp)
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun SuggestionRow(track: Track, onPlay: () -> Unit, onQueue: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onPlay)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box {
            Artwork(track.thumb, track.url, Modifier.size(width = 80.dp, height = 46.dp).clip(RoundedCornerShape(8.dp)), 20.dp)
            val d = formatDuration(track.durationSec)
            if (d.isNotEmpty()) {
                Text(
                    d,
                    color = androidx.compose.ui.graphics.Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(3.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.75f))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        }
        Column(Modifier.weight(1f)) {
            Text(track.title, color = Palette.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 18.sp)
            Text(track.artist, color = Palette.Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = onQueue) {
            Icon(Ic.Plus, contentDescription = "Phát tiếp theo", tint = Palette.Muted, modifier = Modifier.size(20.dp))
        }
        DownloadButton(track)
    }
}
