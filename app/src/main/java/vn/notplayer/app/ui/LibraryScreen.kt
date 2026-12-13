package vn.notplayer.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.notplayer.app.Library
import vn.notplayer.app.PlayerUi

@Composable
fun LibraryScreen(player: PlayerUi, onPlayed: () -> Unit) {
    val history by Library.history.collectAsState()
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 20.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Thư viện", color = Palette.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("Đã nghe gần đây · ${history.size} bài", color = Palette.Muted, fontSize = 12.sp)
            }
            if (history.isNotEmpty()) {
                IconButton(onClick = { Library.clearHistory() }) {
                    Icon(Ic.Trash, contentDescription = "Xoá lịch sử", tint = Palette.Muted)
                }
            }
        }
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
