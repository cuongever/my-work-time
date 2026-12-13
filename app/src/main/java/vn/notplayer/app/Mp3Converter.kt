package vn.notplayer.app

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import okhttp3.RequestBody.Companion.toRequestBody
import vn.notplayer.lame.Mp3Encoder
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import java.nio.ByteOrder
import kotlin.math.min

/** Downloads the audio from YouTube and turns it into a tagged MP3 file. */
object Mp3Converter {

    /** Fetches a googlevideo.com file in 2 MB pieces, the way YouTube's own players do. */
    fun download(url: String, length: Long, target: File, onProgress: (Float) -> Unit) {
        val client = YtDownloader.instance.client
        FileOutputStream(target).use { out ->
            if (length <= 0) {
                fetch(client, url + "&rn=" + YtDataSource.nextRn(), out)
                onProgress(1f)
                return
            }
            val chunk = 2L * 1024 * 1024
            var pos = 0L
            while (pos < length) {
                val end = min(pos + chunk, length) - 1
                var read = 0L
                var attempt = 0
                while (true) {
                    try {
                        read = fetch(client, url + "&rn=" + YtDataSource.nextRn() + "&range=" + pos + "-" + end, out)
                        break
                    } catch (e: IOException) {
                        attempt++
                        if (attempt >= 3) throw e
                        Thread.sleep(1000L * attempt)
                    }
                }
                if (read <= 0) throw IOException("YouTube trả về dữ liệu rỗng")
                pos += read
                onProgress((pos.toFloat() / length).coerceIn(0f, 1f))
            }
        }
    }

    private fun fetch(client: okhttp3.OkHttpClient, url: String, out: OutputStream): Long {
        val builder = okhttp3.Request.Builder()
            .url(url)
            .post(YtDataSource.postBody.toRequestBody(null))
        YtDataSource.headersFor(url).forEach { (k, v) -> builder.header(k, v) }
        client.newCall(builder.build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Lỗi tải (HTTP " + response.code + ")")
            var total = 0L
            response.body.byteStream().use { input ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    total += n
                }
            }
            return total
        }
    }

    /** Small JPEG of the thumbnail for the MP3 cover, or null. */
    fun coverJpeg(url: String?): ByteArray? {
        if (url == null) return null
        return try {
            val request = okhttp3.Request.Builder().url(url).build()
            val bytes = YtDownloader.instance.client.newCall(request).execute().use { r ->
                if (!r.isSuccessful) return null
                r.body.bytes()
            }
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            val scale = min(1f, 600f / maxOf(bitmap.width, bitmap.height))
            val scaled = if (scale < 1f) {
                Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt(), (bitmap.height * scale).toInt(), true)
            } else {
                bitmap
            }
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
            out.toByteArray()
        } catch (e: Exception) {
            null
        }
    }

    /** Decodes [input] (M4A/WebM) with the phone's decoder and encodes it to MP3 at [bitrate] kbit/s. */
    fun convert(
        input: File,
        output: File,
        title: String,
        artist: String,
        cover: ByteArray?,
        bitrate: Int,
        onProgress: (Float) -> Unit
    ) {
        val extractor = MediaExtractor()
        extractor.setDataSource(input.absolutePath)
        var trackIndex = -1
        var format: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val f = extractor.getTrackFormat(i)
            if (f.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) {
                trackIndex = i
                format = f
                break
            }
        }
        if (trackIndex < 0 || format == null) {
            extractor.release()
            throw IOException("File tải về không có âm thanh")
        }
        extractor.selectTrack(trackIndex)
        val mime = format.getString(MediaFormat.KEY_MIME)!!
        val durationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) else 0L

        val codec = MediaCodec.createDecoderByType(mime)
        codec.configure(format, null, null, 0)
        codec.start()

        var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
        var sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        var pcmFloat = false
        var encoder: Mp3Encoder? = null
        var shorts = ShortArray(0)
        val info = MediaCodec.BufferInfo()
        val out = BufferedOutputStream(FileOutputStream(output), 256 * 1024)

        try {
            writeId3(out, title, artist, cover)
            var inputDone = false
            var outputDone = false
            var idle = 0
            while (!outputDone) {
                if (!inputDone) {
                    val inIndex = codec.dequeueInputBuffer(10_000)
                    if (inIndex >= 0) {
                        val buffer = codec.getInputBuffer(inIndex)!!
                        val size = extractor.readSampleData(buffer, 0)
                        if (size < 0) {
                            codec.queueInputBuffer(inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inIndex, 0, size, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }

                val outIndex = codec.dequeueOutputBuffer(info, 10_000)
                if (outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val f = codec.outputFormat
                    channels = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    sampleRate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    pcmFloat = Build.VERSION.SDK_INT >= 24 &&
                        f.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                        f.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                } else if (outIndex >= 0) {
                    idle = 0
                    if (info.size > 0) {
                        val buffer = codec.getOutputBuffer(outIndex)!!
                        buffer.position(info.offset)
                        buffer.limit(info.offset + info.size)
                        buffer.order(ByteOrder.nativeOrder())
                        val outChannels = min(channels, 2)
                        val enc = encoder ?: Mp3Encoder(sampleRate, outChannels, bitrate, 5).also { encoder = it }

                        val frames: Int
                        if (pcmFloat) {
                            val fb = buffer.asFloatBuffer()
                            frames = fb.remaining() / channels
                            if (shorts.size < frames * outChannels) shorts = ShortArray(frames * outChannels)
                            for (f in 0 until frames) {
                                for (c in 0 until outChannels) {
                                    val v = fb.get(f * channels + c).coerceIn(-1f, 1f)
                                    shorts[f * outChannels + c] = (v * 32767f).toInt().toShort()
                                }
                            }
                        } else {
                            val sb = buffer.asShortBuffer()
                            frames = sb.remaining() / channels
                            if (shorts.size < frames * outChannels) shorts = ShortArray(frames * outChannels)
                            if (channels == outChannels) {
                                sb.get(shorts, 0, frames * outChannels)
                            } else {
                                for (f in 0 until frames) {
                                    for (c in 0 until outChannels) {
                                        shorts[f * outChannels + c] = sb.get(f * channels + c)
                                    }
                                }
                            }
                        }
                        enc.encode(shorts, frames, out)
                        if (durationUs > 0) {
                            onProgress((info.presentationTimeUs.toFloat() / durationUs).coerceIn(0f, 1f))
                        }
                    }
                    codec.releaseOutputBuffer(outIndex, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
                } else if (inputDone) {
                    idle++
                    if (idle > 500) throw IOException("Bộ giải mã không phản hồi")
                }
            }
            encoder?.finish(out)
            onProgress(1f)
        } finally {
            encoder?.close()
            out.close()
            try {
                codec.stop()
            } catch (e: Exception) {
                // ignore
            }
            codec.release()
            extractor.release()
        }
    }

    /** ID3v2.3 tag with title, artist and cover, written before the MP3 frames. */
    private fun writeId3(out: OutputStream, title: String, artist: String, cover: ByteArray?) {
        val frames = ByteArrayOutputStream()
        fun frame(id: String, data: ByteArray) {
            frames.write(id.toByteArray(Charsets.ISO_8859_1))
            val n = data.size
            frames.write(byteArrayOf((n ushr 24).toByte(), (n ushr 16).toByte(), (n ushr 8).toByte(), n.toByte()))
            frames.write(byteArrayOf(0, 0))
            frames.write(data)
        }
        fun text(id: String, value: String) {
            if (value.isBlank()) return
            val data = ByteArrayOutputStream()
            data.write(1) // UTF-16 with byte order mark
            data.write(0xFF)
            data.write(0xFE)
            data.write(value.toByteArray(Charsets.UTF_16LE))
            data.write(0)
            data.write(0)
            frame(id, data.toByteArray())
        }
        text("TIT2", title)
        text("TPE1", artist)
        text("TALB", "Nốt")
        if (cover != null) {
            val data = ByteArrayOutputStream()
            data.write(0) // ISO-8859-1 description
            data.write("image/jpeg".toByteArray(Charsets.ISO_8859_1))
            data.write(0)
            data.write(3) // front cover
            data.write(0) // empty description
            data.write(cover)
            frame("APIC", data.toByteArray())
        }
        val body = frames.toByteArray()
        val size = body.size
        out.write("ID3".toByteArray(Charsets.ISO_8859_1))
        out.write(byteArrayOf(3, 0, 0))
        out.write(
            byteArrayOf(
                ((size shr 21) and 0x7F).toByte(),
                ((size shr 14) and 0x7F).toByte(),
                ((size shr 7) and 0x7F).toByte(),
                (size and 0x7F).toByte()
            )
        )
        out.write(body)
    }

    /** Copies the MP3 into Music/Nốt where music players and file managers can find it. */
    fun saveToMusic(context: Context, file: File, title: String): String {
        val clean = title.replace(Regex("[\\\\/:*?\"<>|\\n\\r\\t]"), " ").trim().take(90).ifEmpty { "Nốt" }
        val name = "$clean.mp3"
        if (Build.VERSION.SDK_INT >= 29) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, "audio/mpeg")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_MUSIC + "/Nốt")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IOException("Không tạo được file trong thư mục Nhạc")
            try {
                val stream = resolver.openOutputStream(uri) ?: throw IOException("Không ghi được file")
                stream.use { o -> file.inputStream().use { it.copyTo(o) } }
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }
            return uri.toString()
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), "Nốt")
            dir.mkdirs()
            var target = File(dir, name)
            var i = 2
            while (target.exists()) {
                target = File(dir, "$clean ($i).mp3")
                i++
            }
            file.copyTo(target)
            MediaScannerConnection.scanFile(context, arrayOf(target.absolutePath), arrayOf("audio/mpeg"), null)
            return Uri.fromFile(target).toString()
        }
    }

    fun deleteFile(context: Context, localUri: String) {
        try {
            val uri = Uri.parse(localUri)
            if (uri.scheme == "file") {
                uri.path?.let { File(it).delete() }
            } else {
                context.contentResolver.delete(uri, null, null)
            }
        } catch (e: Exception) {
            // The file may already be gone or belong to an earlier install.
        }
    }
}
