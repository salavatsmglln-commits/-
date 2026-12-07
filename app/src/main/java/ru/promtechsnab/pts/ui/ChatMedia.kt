package ru.promtechsnab.pts.ui

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import ru.promtechsnab.pts.util.FilesUtil
import java.io.File
import java.nio.ByteOrder
import kotlin.math.abs
import java.util.UUID

internal fun startRecording(ctx: Context, done: (MediaRecorder, File) -> Unit) {
    try {
        val f = File(FilesUtil.uploadsDir(ctx), UUID.randomUUID().toString().replace("-", "") + ".m4a")
        val rec = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(ctx) else @Suppress("DEPRECATION") MediaRecorder()
        rec.setAudioSource(MediaRecorder.AudioSource.MIC)
        rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        rec.setAudioEncodingBitRate(96_000)
        rec.setAudioSamplingRate(44_100)
        rec.setOutputFile(f.absolutePath)
        rec.prepare()
        rec.start()
        done(rec, f)
    } catch (_: Exception) {
    }
}

/** Пики вычисляются из декодированного аудио, а не генерируются случайно. */
internal fun audioPeaks(path: String): List<Float> {
    val extractor = MediaExtractor()
    var codec: MediaCodec? = null
    try {
        extractor.setDataSource(path)
        val track = (0 until extractor.trackCount).firstOrNull {
            extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
        } ?: return emptyList()
        extractor.selectTrack(track)
        val format = extractor.getTrackFormat(track)
        val duration = if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) else 0L
        if (duration <= 0) return emptyList()
        val mime = format.getString(MediaFormat.KEY_MIME) ?: return emptyList()
        val decoder = MediaCodec.createDecoderByType(mime)
        codec = decoder
        decoder.configure(format, null, null, 0)
        decoder.start()
        val peaks = FloatArray(48)
        val info = MediaCodec.BufferInfo()
        var inputDone = false
        var outputDone = false
        var idle = 0
        while (!outputDone && idle < 500) {
            if (!inputDone) {
                val index = decoder.dequeueInputBuffer(10_000)
                if (index >= 0) {
                    val input = decoder.getInputBuffer(index)!!
                    val n = extractor.readSampleData(input, 0)
                    if (n < 0) {
                        decoder.queueInputBuffer(index, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        inputDone = true
                    } else {
                        decoder.queueInputBuffer(index, 0, n, extractor.sampleTime, 0)
                        extractor.advance()
                    }
                }
            }
            val out = decoder.dequeueOutputBuffer(info, 10_000)
            if (out >= 0) {
                idle = 0
                val buffer = decoder.getOutputBuffer(out)
                if (buffer != null && info.size > 1) {
                    buffer.position(info.offset)
                    buffer.limit(info.offset + info.size)
                    buffer.order(ByteOrder.nativeOrder())
                    val shorts = buffer.asShortBuffer()
                    var peak = 0f
                    while (shorts.hasRemaining()) peak = maxOf(peak, abs(shorts.get().toInt()) / 32768f)
                    val bin = ((info.presentationTimeUs.coerceAtLeast(0) * peaks.size) / duration)
                        .toInt().coerceIn(0, peaks.lastIndex)
                    peaks[bin] = maxOf(peaks[bin], peak)
                }
                decoder.releaseOutputBuffer(out, false)
                outputDone = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
            } else {
                idle++
            }
        }
        val peak = peaks.maxOrNull()?.takeIf { it > 0f } ?: 1f
        return peaks.map { (it / peak).coerceIn(.08f, 1f) }
    } catch (_: Exception) {
        return emptyList()
    } finally {
        try { codec?.stop() } catch (_: Exception) {}
        try { codec?.release() } catch (_: Exception) {}
        extractor.release()
    }
}

@Composable
internal fun VoicePlayer(fileName: String, durationMs: Long, textColor: Color, accent: Color) {
    val ctx = LocalContext.current
    val file = remember(fileName) { File(FilesUtil.uploadsDir(ctx), fileName) }
    val peaks by produceState(initialValue = emptyList<Float>(), fileName) {
        value = withContext(Dispatchers.IO) { audioPeaks(file.absolutePath) }
    }
    var playing by remember(fileName) { mutableStateOf(false) }
    var progress by remember(fileName) { mutableStateOf(0f) }
    val player = remember(fileName) { mutableStateOf<MediaPlayer?>(null) }
    DisposableEffect(fileName) {
        onDispose { player.value?.release(); player.value = null }
    }
    LaunchedEffect(playing) {
        while (playing) {
            val p = player.value
            if (p != null) progress = try {
                p.currentPosition.toFloat() / p.duration.coerceAtLeast(1)
            } catch (_: Exception) {
                0f
            }
            delay(100)
        }
    }
    Row(
        Modifier.widthIn(min = 160.dp, max = 230.dp).padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(34.dp).clip(CircleShape).background(accent).clickable {
                if (playing) {
                    player.value?.pause()
                    playing = false
                } else {
                    try {
                        if (player.value == null) player.value = MediaPlayer().apply {
                            setDataSource(file.absolutePath)
                            prepare()
                            setOnCompletionListener { playing = false; progress = 0f; it.seekTo(0) }
                        }
                        player.value?.start()
                        playing = true
                    } catch (_: Exception) {
                        playing = false
                    }
                }
            },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                if (playing) "Пауза" else "Воспроизвести",
                tint = Color.White, modifier = Modifier.size(17.dp),
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            if (peaks.isNotEmpty()) {
                Canvas(
                    Modifier.fillMaxWidth().height(22.dp).pointerInput(fileName) {
                        detectTapGestures { pos ->
                            val fraction = (pos.x / size.width).coerceIn(0f, 1f)
                            player.value?.let { p ->
                                try {
                                    p.seekTo((p.duration * fraction).toInt())
                                    progress = fraction
                                } catch (_: Exception) {
                                }
                            }
                        }
                    },
                ) {
                    val step = size.width / peaks.size
                    peaks.forEachIndexed { i, v ->
                        val h = (v * size.height).coerceAtLeast(2.dp.toPx())
                        drawLine(
                            if (i.toFloat() / peaks.size < progress) accent else textColor.copy(alpha = .6f),
                            androidx.compose.ui.geometry.Offset(step * (i + .5f), (size.height - h) / 2),
                            androidx.compose.ui.geometry.Offset(step * (i + .5f), (size.height + h) / 2),
                            strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round,
                        )
                    }
                }
            } else {
                Text("Аудиозапись", color = textColor, fontSize = 11.sp)
            }
            Text(
                "%d:%02d".format((durationMs / 1000).coerceAtLeast(0) / 60, (durationMs / 1000).coerceAtLeast(0) % 60),
                color = textColor.copy(alpha = .8f), fontSize = 10.5.sp,
            )
        }
    }
}
