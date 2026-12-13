package vn.notplayer.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import vn.notplayer.app.Downloads
import vn.notplayer.app.Library
import vn.notplayer.app.PlayerUi
import vn.notplayer.app.YouTube
import vn.notplayer.app.Track
import vn.notplayer.app.formatDuration
import vn.notplayer.app.formatViews
import kotlin.math.abs

/** Starts an MP3 download (asks for storage permission first on old Android versions). */
val LocalDownload = staticCompositionLocalOf<(Track) -> Unit> { {} }

fun tintFor(key: String): Color = Palette.Tints[abs(key.hashCode()) % Palette.Tints.size]

@Composable
fun Artwork(url: String?, key: String, modifier: Modifier, iconSize: Dp = 28.dp) {
    Box(modifier.background(tintFor(key)), contentAlignment = Alignment.Center) {
        Icon(Ic.Vinyl, contentDescription = null, tint = Color.White.copy(alpha = 0.35f), modifier = Modifier.size(iconSize))
        if (url != null) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun Pill(text: String, icon: ImageVector?, fg: Color, bg: Color, modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(15.dp))
        Text(text, color = fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text, color = Palette.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        if (action != null) {
            Text(
                action,
                color = Palette.Muted,
                fontSize = 13.sp,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onAction).padding(8.dp)
            )
        }
    }
}

@Composable
fun TrackRow(track: Track, playing: Boolean, showDownload: Boolean = true, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box {
            Artwork(track.thumb, track.url, Modifier.width(88.dp).height(50.dp).clip(RoundedCornerShape(8.dp)))
            val d = formatDuration(track.durationSec)
            if (d.isNotEmpty()) {
                Text(
                    d,
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(alpha = 0.75f))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                track.title,
                color = if (playing) Palette.Accent else Palette.Text,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 18.sp
            )
            val sub = listOf(track.artist, formatViews(track.views)).filter { it.isNotBlank() }.joinToString(" · ")
            Text(sub, color = Palette.Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (showDownload && !YouTube.isLocal(track.url)) {
            DownloadButton(track)
        }
    }
}

/** Download icon that shows progress, a tick when saved, or a retry arrow after a failure. */
@Composable
fun DownloadButton(track: Track, tint: Color = Palette.Muted) {
    val states by Downloads.states.collectAsState()
    val saved by Library.downloads.collectAsState()
    val download = LocalDownload.current
    val state = states[track.url]
    val done = saved.any { it.source == track.url }
    Box(
        Modifier.size(44.dp).clip(CircleShape).clickable(enabled = !done && state?.active != true) { download(track) },
        contentAlignment = Alignment.Center
    ) {
        when {
            done -> Icon(Ic.Check, contentDescription = "Đã tải", tint = Palette.Mint, modifier = Modifier.size(20.dp))
            state?.active == true -> {
                val progress = state?.progress ?: 0f
                val overall = when (state?.phase) {
                    Downloads.Phase.Downloading -> progress * 0.5f
                    Downloads.Phase.Converting -> 0.5f + progress * 0.5f
                    Downloads.Phase.Saving -> 1f
                    else -> 0f
                }
                if (state?.phase == Downloads.Phase.Queued) {
                    CircularProgressIndicator(color = Palette.Accent, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                } else {
                    CircularProgressIndicator(
                        progress = { overall },
                        color = Palette.Accent,
                        trackColor = Palette.Track,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            state?.phase == Downloads.Phase.Failed ->
                Icon(Ic.Retry, contentDescription = "Tải lại", tint = Palette.Accent, modifier = Modifier.size(20.dp))
            else -> Icon(Ic.Download, contentDescription = "Tải MP3", tint = tint, modifier = Modifier.size(20.dp))
        }
    }
}

/** Brief message at the bottom of the screen ("Đang tải MP3…", "Đã thêm vào hàng chờ"). */
@Composable
fun NoticeBar(modifier: Modifier = Modifier) {
    val notice by Library.notice.collectAsState()
    LaunchedEffect(notice) {
        if (notice != null) {
            delay(2600)
            Library.notice.value = null
        }
    }
    val text = notice ?: return
    Text(
        text,
        color = Palette.Bg,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Palette.Text)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    )
}

@Composable
fun CenterLoading() {
    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = Palette.Accent, strokeWidth = 3.dp, modifier = Modifier.size(32.dp))
    }
}

@Composable
fun ErrorBox(message: String, onRetry: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(message, color = Palette.Muted, fontSize = 14.sp)
        Text(
            "Thử lại",
            color = Palette.OnAccent,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(Palette.Accent)
                .clickable(onClick = onRetry)
                .padding(horizontal = 20.dp, vertical = 10.dp)
        )
    }
}

@Composable
fun MiniPlayer(player: PlayerUi, onOpen: () -> Unit) {
    Box(
        Modifier
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Palette.Surface2)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 8.dp, top = 8.dp, bottom = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable(onClick = onOpen),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Artwork(player.artwork, player.currentUrl ?: "", Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)), 22.dp)
                Column(Modifier.weight(1f)) {
                    Text(player.title, color = Palette.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (player.artist.isNotBlank()) player.artist + " · không quảng cáo" else "Không quảng cáo",
                        color = Palette.Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (player.isBuffering) {
                Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Palette.Text, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                }
            } else {
                IconButton(onClick = { player.togglePlay() }) {
                    Icon(if (player.isPlaying) Ic.Pause else Ic.Play, contentDescription = if (player.isPlaying) "Tạm dừng" else "Phát", tint = Palette.Text)
                }
            }
            IconButton(onClick = { player.next() }) {
                Icon(Ic.Next, contentDescription = "Bài tiếp theo", tint = Palette.Text, modifier = Modifier.size(22.dp))
            }
        }
        val progress = if (player.duration > 0) (player.position.toFloat() / player.duration).coerceIn(0f, 1f) else 0f
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .padding(start = 14.dp, end = 14.dp, bottom = 4.dp)
                .fillMaxWidth()
                .height(2.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Palette.Track)
        ) {
            Box(Modifier.fillMaxWidth(progress).fillMaxHeight().background(Palette.Accent))
        }
    }
}

enum class Tab(val label: String) { Home("Trang chủ"), Search("Tìm kiếm"), Library("Thư viện"), Settings("Cài đặt") }

@Composable
fun BottomBar(current: Tab, onSelect: (Tab) -> Unit) {
    Column {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF1F2129)))
        Row(Modifier.fillMaxWidth().height(64.dp)) {
            for (tab in Tab.entries) {
                val selected = tab == current
                val color = if (selected) Palette.Accent else Palette.Muted
                Column(
                    Modifier.weight(1f).fillMaxHeight().clickable { onSelect(tab) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    val icon = when (tab) {
                        Tab.Home -> Ic.Home
                        Tab.Search -> Ic.Search
                        Tab.Library -> Ic.Library
                        Tab.Settings -> Ic.Settings
                    }
                    Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.height(4.dp))
                    Text(tab.label, color = color, fontSize = 11.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
        }
    }
}

@Composable
fun ToggleRow(icon: ImageVector?, title: String, subtitle: String?, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onChange(!checked) }
            .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (icon != null) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(Palette.Surface2), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = Palette.Text, modifier = Modifier.size(18.dp))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = Palette.Text, fontSize = 15.sp)
            if (subtitle != null) Text(subtitle, color = Palette.Muted, fontSize = 12.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Palette.Accent,
                checkedBorderColor = Palette.Accent,
                uncheckedThumbColor = Palette.Muted,
                uncheckedTrackColor = Palette.Track,
                uncheckedBorderColor = Palette.Track,
                disabledCheckedThumbColor = Color.White,
                disabledCheckedTrackColor = Palette.Accent.copy(alpha = 0.6f)
            )
        )
    }
}

@Composable
fun Divider(start: Dp = 16.dp) {
    Box(Modifier.padding(start = start).fillMaxWidth().height(1.dp).background(Palette.Line))
}

@Composable
fun Card(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Palette.Surface)) { content() }
}

val ScreenPadding = PaddingValues(bottom = 16.dp)
