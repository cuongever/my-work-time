package vn.notplayer.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Downloads queued tracks one by one and saves them as MP3, with a progress notification. */
class DownloadService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private var lastNotify = 0L
    private val notifications by lazy { getSystemService(NotificationManager::class.java) }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL, "Tải nhạc", NotificationManager.IMPORTANCE_LOW)
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val type = when {
            Build.VERSION.SDK_INT >= 35 -> ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING
            Build.VERSION.SDK_INT >= 29 -> ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            else -> 0
        }
        ServiceCompat.startForeground(this, PROGRESS_ID, progressNotification("Chuẩn bị tải…", "", -1), type)
        if (job?.isActive != true) {
            job = scope.launch { runQueue() }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private suspend fun runQueue() {
        while (true) {
            val track = Downloads.next()
            if (track == null) {
                delay(1500)
                if (!Downloads.hasQueued()) break else continue
            }
            try {
                process(track)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val reason = e.message?.lineSequence()?.firstOrNull()?.take(100) ?: e.javaClass.simpleName
                Downloads.set(track.url, Downloads.State(Downloads.Phase.Failed, message = reason))
                doneNotification(track.title, "Tải không thành công: $reason", track.url)
            }
        }
        withContext(Dispatchers.Main) {
            ServiceCompat.stopForeground(this@DownloadService, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private suspend fun process(track: Track) {
        val url = track.url
        update(url, track.title, Downloads.Phase.Downloading, 0f)

        val source = YouTube.downloadSource(url)
        val title = track.title.ifBlank { source.title }
        val artist = track.artist.ifBlank { source.artist }

        val dir = File(cacheDir, "downloads").apply { mkdirs() }
        val key = YouTube.videoId(url) ?: url.hashCode().toString()
        val audio = File(dir, "$key.audio")
        val mp3 = File(dir, "$key.mp3")
        try {
            Mp3Converter.download(source.url, source.contentLength, audio) { p ->
                update(url, title, Downloads.Phase.Downloading, p)
            }
            update(url, title, Downloads.Phase.Converting, 0f)
            val cover = Mp3Converter.coverJpeg(track.thumb ?: source.thumb)
            val bitrate = if (Library.highQuality) 192 else 128
            Mp3Converter.convert(audio, mp3, title, artist, cover, bitrate) { p ->
                update(url, title, Downloads.Phase.Converting, p)
            }
            update(url, title, Downloads.Phase.Saving, 1f)
            val localUri = Mp3Converter.saveToMusic(this, mp3, title)
            val saved = Track(
                url = url,
                title = title,
                artist = artist,
                thumb = track.thumb ?: source.thumb,
                durationSec = if (track.durationSec > 0) track.durationSec else source.durationSec
            )
            Library.addDownload(Library.Download(saved, url, localUri, mp3.length()))
            Downloads.set(url, Downloads.State(Downloads.Phase.Done, 1f))
            doneNotification(title, "Đã lưu MP3 vào thư mục Nhạc/Nốt", url)
        } finally {
            audio.delete()
            mp3.delete()
        }
    }

    private fun update(url: String, title: String, phase: Downloads.Phase, progress: Float) {
        Downloads.set(url, Downloads.State(phase, progress))
        val now = System.currentTimeMillis()
        if (now - lastNotify < 700 && progress < 1f && progress > 0f) return
        lastNotify = now
        val label = when (phase) {
            Downloads.Phase.Downloading -> "Đang tải"
            Downloads.Phase.Converting -> "Đang chuyển sang MP3"
            Downloads.Phase.Saving -> "Đang lưu"
            else -> ""
        }
        // Downloading is the first half of the bar, converting the second half.
        val overall = when (phase) {
            Downloads.Phase.Downloading -> progress * 50f
            Downloads.Phase.Converting -> 50f + progress * 50f
            else -> 100f
        }
        notifications.notify(PROGRESS_ID, progressNotification(title, label, overall.toInt()))
    }

    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        this,
        1,
        Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun progressNotification(title: String, text: String, percent: Int): Notification =
        NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(text)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setContentIntent(openAppIntent())
            .setProgress(100, percent.coerceAtLeast(0), percent < 0)
            .build()

    private fun doneNotification(title: String, text: String, url: String) {
        val n = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent())
            .build()
        notifications.notify(url.hashCode(), n)
    }

    companion object {
        private const val CHANNEL = "downloads"
        private const val PROGRESS_ID = 4201
    }
}
