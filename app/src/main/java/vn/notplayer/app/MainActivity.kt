package vn.notplayer.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import vn.notplayer.app.ui.BottomBar
import vn.notplayer.app.ui.HomeScreen
import vn.notplayer.app.ui.LocalDownload
import vn.notplayer.app.ui.NoticeBar
import vn.notplayer.app.ui.LibraryScreen
import vn.notplayer.app.ui.MiniPlayer
import vn.notplayer.app.ui.NotTheme
import vn.notplayer.app.ui.Palette
import vn.notplayer.app.ui.PlayerScreen
import vn.notplayer.app.ui.SearchScreen
import vn.notplayer.app.ui.SearchState
import vn.notplayer.app.ui.SettingsScreen
import vn.notplayer.app.ui.Tab

class MainActivity : ComponentActivity() {
    private lateinit var player: PlayerUi
    private var showPlayer by mutableStateOf(false)
    private var pendingShare: String? = null

    private val askNotifications =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    /** Track waiting for the storage permission (Android 9 and older only). */
    private var pendingDownload: Track? = null

    private val askStorage =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            val track = pendingDownload
            pendingDownload = null
            if (track != null) {
                if (granted) Downloads.enqueue(this, track)
                else Library.notify("Cần quyền bộ nhớ để lưu file MP3")
            }
        }

    private fun requestDownload(track: Track) {
        if (Build.VERSION.SDK_INT < 29 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            pendingDownload = track
            askStorage.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            return
        }
        Downloads.enqueue(this, track)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        player = PlayerUi(this)

        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        pendingShare = sharedLink(intent)

        setContent {
            NotTheme {
                CompositionLocalProvider(LocalDownload provides { t: Track -> requestDownload(t) }) {
                    NotApp()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        sharedLink(intent)?.let { pendingShare = it; playShared() }
    }

    override fun onStop() {
        super.onStop()
        val screenOn = getSystemService(PowerManager::class.java)?.isInteractive ?: true
        // Screen still on but the app left the foreground: the user switched apps.
        if (screenOn && !isChangingConfigurations && !Library.playInBackground) {
            player.pause()
        }
    }

    override fun onDestroy() {
        player.release()
        super.onDestroy()
    }

    /** Pulls a YouTube link out of text shared from another app (for example the YouTube app). */
    private fun sharedLink(intent: Intent?): String? {
        if (intent?.action != Intent.ACTION_SEND) return null
        val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return null
        val id = YouTube.videoId(text) ?: return null
        return "https://www.youtube.com/watch?v=$id"
    }

    private fun playShared() {
        val url = pendingShare ?: return
        if (player.controller == null) return
        pendingShare = null
        player.playList(listOf(Track(url, "Đang tải…", "", null, 0)), 0)
        showPlayer = true
    }

    @Composable
    private fun NotApp() {
        var tab by rememberSaveable { mutableStateOf(Tab.Home) }

        LaunchedEffect(player.controller) { playShared() }
        LaunchedEffect(Unit) {
            while (true) {
                player.tick()
                delay(500)
            }
        }

        Box(Modifier.fillMaxSize().background(Palette.Bg)) {
            Column(Modifier.fillMaxSize().systemBarsPadding()) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when (tab) {
                        Tab.Home -> HomeScreen(
                            player,
                            onSearch = { tab = Tab.Search },
                            onSettings = { tab = Tab.Settings },
                            onPlayed = { showPlayer = true }
                        )
                        Tab.Search -> SearchScreen(
                            player,
                            onBack = { tab = Tab.Home },
                            onPlayed = { showPlayer = true }
                        )
                        Tab.Library -> LibraryScreen(player, onPlayed = { showPlayer = true })
                        Tab.Settings -> SettingsScreen()
                    }
                }
                if (player.hasItem) {
                    MiniPlayer(player, onOpen = { showPlayer = true })
                }
                BottomBar(tab) {
                    if (it == Tab.Search && tab == Tab.Search) SearchState.query = ""
                    tab = it
                }
            }

            AnimatedVisibility(
                visible = showPlayer,
                enter = slideInVertically { it },
                exit = slideOutVertically { it }
            ) {
                PlayerScreen(player, onClose = { showPlayer = false })
            }

            NoticeBar(
                Modifier
                    .align(Alignment.BottomCenter)
                    .systemBarsPadding()
                    .padding(bottom = if (showPlayer) 8.dp else 140.dp)
            )
        }

        BackHandler(enabled = showPlayer) { showPlayer = false }
        BackHandler(enabled = !showPlayer && tab != Tab.Home) { tab = Tab.Home }
    }
}
