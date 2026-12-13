package vn.notplayer.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.notplayer.app.Library

@Composable
fun SettingsScreen() {
    val played by Library.playedCount.collectAsState()
    val skipped by Library.skippedCount.collectAsState()
    val saved by Library.savedSeconds.collectAsState()
    val sleepMinutes by Library.sleepMinutes.collectAsState()

    var sponsor by remember { mutableStateOf(Library.sponsorSkip) }
    var offtopic by remember { mutableStateOf(Library.skipOfftopic) }
    var screenOff by remember { mutableStateOf(Library.playScreenOff) }
    var bgPlay by remember { mutableStateOf(Library.playInBackground) }
    var high by remember { mutableStateOf(Library.highQuality) }
    var autoplay by remember { mutableStateOf(Library.autoplay) }
    val downloads by Library.downloads.collectAsState()

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text("Cài đặt", color = Palette.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold)

        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Palette.MintBg).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Ic.Shield, contentDescription = null, tint = Palette.Mint, modifier = Modifier.size(14.dp))
                Text("Từ khi cài app", color = Palette.Mint, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            Row {
                Stat(played.toString(), "bài đã nghe, 0 quảng cáo", Modifier.weight(1f))
                Stat(skipped.toString(), "đoạn tài trợ đã bỏ qua", Modifier.weight(1f))
            }
            Text(
                "Tiết kiệm được " + formatSaved(saved) + " nhờ bỏ qua đoạn tài trợ",
                color = Palette.MintSoft,
                fontSize = 12.sp
            )
        }

        Group("CHẶN QUẢNG CÁO") {
            ToggleRow(null, "Không tải quảng cáo YouTube", "Luôn bật: app chỉ lấy luồng âm thanh", checked = true, enabled = false) {}
            Divider()
            ToggleRow(null, "Tự bỏ qua đoạn tài trợ", "Quảng cáo lồng trong video, intro, outro", sponsor) {
                sponsor = it
                Library.sponsorSkip = it
            }
            Divider()
            ToggleRow(null, "Bỏ qua đoạn không phải nhạc", "Lời nói đầu/cuối trong MV", offtopic) {
                offtopic = it
                Library.skipOfftopic = it
            }
        }

        Group("PHÁT NỀN") {
            ToggleRow(null, "Phát khi tắt màn hình", null, screenOff) {
                screenOff = it
                Library.playScreenOff = it
            }
            Divider()
            ToggleRow(null, "Phát khi dùng ứng dụng khác", null, bgPlay) {
                bgPlay = it
                Library.playInBackground = it
            }
            Divider()
            ValueRow("Hẹn giờ tắt", if (sleepMinutes == 0) "Tắt" else "$sleepMinutes phút") {
                Library.cycleSleepTimer()
            }
        }

        Group("GỢI Ý") {
            ToggleRow(null, "Tự phát bài gợi ý", "Hết danh sách thì phát tiếp bài tương tự", autoplay) {
                autoplay = it
                Library.autoplay = it
            }
        }

        Group("ÂM THANH VÀ TẢI VỀ") {
            ValueRow("Chất lượng", if (high) "Cao · MP3 192 kbps" else "Tiết kiệm · MP3 128 kbps") {
                high = !high
                Library.highQuality = high
            }
            Divider()
            ValueRow("Bài đã tải", downloads.size.toString() + " bài · Nhạc/Nốt") {}
        }

        Group("DỮ LIỆU") {
            ValueRow("Xoá lịch sử nghe", "") { Library.clearHistory() }
        }

        Text(
            "Nốt dùng NewPipe Extractor để lấy nhạc từ YouTube và SponsorBlock để bỏ qua đoạn tài trợ. Dùng cho mục đích cá nhân.",
            color = Palette.Muted,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier) {
    Column(modifier) {
        Text(value, color = Palette.Text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(label, color = Palette.MintSoft, fontSize = 12.sp)
    }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title,
            color = Palette.Muted,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.sp,
            modifier = Modifier.padding(start = 4.dp)
        )
        Card { content() }
    }
}

@Composable
private fun ValueRow(title: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, color = Palette.Text, fontSize = 15.sp, modifier = Modifier.weight(1f))
        if (value.isNotEmpty()) Text(value, color = Palette.Muted, fontSize = 14.sp)
        Icon(Ic.Chevron, contentDescription = null, tint = Palette.Muted, modifier = Modifier.padding(start = 6.dp).size(18.dp))
    }
}

private fun formatSaved(seconds: Long): String {
    val m = seconds / 60
    val h = m / 60
    return when {
        h > 0 -> "$h giờ ${m % 60} phút"
        m > 0 -> "$m phút"
        else -> "$seconds giây"
    }
}
