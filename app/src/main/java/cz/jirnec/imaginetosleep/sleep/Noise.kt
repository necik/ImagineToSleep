package cz.jirnec.imaginetosleep.sleep

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import cz.jirnec.imaginetosleep.R
import cz.jirnec.imaginetosleep.data.BackgroundSound
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.concurrent.thread
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.random.Random

const val NOISE_RATE = 44_100

/** RMS level every sound is normalised to, so they are all equally loud. */
private const val TARGET_RMS = 0.12f

/** Sound in memory; channel samples are interleaved. */
class Pcm(val samples: ShortArray, val channels: Int, val rate: Int)

/** Slider → gain. The ear perceives loudness logarithmically; a linear scale would be "loud" almost all the way. */
fun loudness(level: Float): Float = level.coerceIn(0f, 1f).pow(2.5f)

/** The last second is crossfaded into the start and the level is normalised. */
fun loopable(raw: FloatArray, channels: Int, rate: Int): Pcm {
    val overlap = rate
    val frames = raw.size / channels - overlap
    val mixed = FloatArray(frames * channels) { i ->
        val frame = i / channels
        if (frame < overlap) {
            val t = frame.toFloat() / overlap
            raw[i] * sqrt(t) + raw[frames * channels + i] * sqrt(1 - t)
        } else raw[i]
    }
    val rms = sqrt(mixed.sumOf { (it * it).toDouble() } / mixed.size).toFloat()
    val gain = if (rms > 0) TARGET_RMS / rms else 0f
    val samples = ShortArray(mixed.size) { ((mixed[it] * gain).coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort() }
    return Pcm(samples, channels, rate)
}

fun generateNoise(brown: Boolean, seconds: Int = 20, random: Random = Random.Default): Pcm {
    var b = 0f
    val raw = FloatArray((seconds + 1) * NOISE_RATE) {
        val white = random.nextFloat() * 2 - 1
        b = b * 0.995f + white * 0.06f
        if (brown) b else white
    }
    return loopable(raw, 1, NOISE_RATE)
}

/** Decodes the recording from res/raw into memory so it can loop without a gap. */
private fun decode(context: Context, resource: Int): Pcm {
    val extractor = MediaExtractor()
    context.resources.openRawResourceFd(resource).use {
        extractor.setDataSource(it.fileDescriptor, it.startOffset, it.length)
    }
    val format = extractor.getTrackFormat(0)
    extractor.selectTrack(0)
    val codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
    val out = ByteArrayOutputStream()
    try {
        codec.configure(format, null, null, 0)
        codec.start()
        val info = MediaCodec.BufferInfo()
        var inputDone = false
        while (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM == 0) {
            if (!inputDone) {
                val index = codec.dequeueInputBuffer(10_000)
                if (index >= 0) {
                    val size = extractor.readSampleData(codec.getInputBuffer(index)!!, 0)
                    inputDone = size < 0
                    if (inputDone) codec.queueInputBuffer(index, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                    else codec.queueInputBuffer(index, 0, size, extractor.sampleTime, 0)
                    extractor.advance()
                }
            }
            val index = codec.dequeueOutputBuffer(info, 10_000)
            if (index >= 0) {
                val bytes = ByteArray(info.size)
                codec.getOutputBuffer(index)!!.apply { position(info.offset) }.get(bytes)
                out.write(bytes)
                codec.releaseOutputBuffer(index, false)
            }
        }
    } finally {
        codec.release()
        extractor.release()
    }
    val pcm = ByteBuffer.wrap(out.toByteArray()).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
    return loopable(
        FloatArray(pcm.remaining()) { pcm.get(it) / 32768f },
        format.getInteger(MediaFormat.KEY_CHANNEL_COUNT),
        format.getInteger(MediaFormat.KEY_SAMPLE_RATE),
    )
}

class NoisePlayer(context: Context, val kind: BackgroundSound) {
    private val context = context.applicationContext
    @Volatile private var running = true
    @Volatile private var paused = false
    @Volatile private var target = 0f

    private val worker = thread(name = "noise", isDaemon = true) {
        // The background sound is only an extra; if it fails, reading words goes on.
        runCatching { play() }
    }

    private fun play() {
        val loop = if (kind == BackgroundSound.RAIN) decode(context, R.raw.rain)
        else generateNoise(kind == BackgroundSound.BROWN)
        val mask = if (loop.channels == 2) AudioFormat.CHANNEL_OUT_STEREO else AudioFormat.CHANNEL_OUT_MONO
        val minBuffer = AudioTrack.getMinBufferSize(loop.rate, mask, AudioFormat.ENCODING_PCM_16BIT)
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(loop.rate)
                    .setChannelMask(mask)
                    .build()
            )
            .setBufferSizeInBytes(maxOf(minBuffer, loop.rate / 2 * loop.channels))
            .build()
        try {
            track.setVolume(0f)
            track.play()
            var pos = 0
            var volume = 0f
            val chunk = loop.rate / 20 * loop.channels
            // After stopping it fades out smoothly so there is no click.
            while (running || volume > 0f) {
                val goal = if (paused || !running) 0f else target
                val step = maxOf(0.002f, volume * 0.15f)
                volume += (goal - volume).coerceIn(-step, step)
                track.setVolume(volume)
                if (paused && running && volume <= 0f) {
                    Thread.sleep(100)
                    continue
                }
                val written = track.write(loop.samples, pos, minOf(chunk, loop.samples.size - pos))
                if (written < 0) break
                pos = (pos + written) % loop.samples.size
            }
        } finally {
            track.release()
        }
    }

    /** @param level slider position 0–1 */
    fun setVolume(level: Float) { target = loudness(level) }
    fun setPaused(value: Boolean) { paused = value }
    fun stop() { running = false }
}
