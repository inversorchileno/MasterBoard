package org.masterboard.nativeapp.data

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaPlayer
import android.media.MediaRecorder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.io.RandomAccessFile
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Native Kotlin Android microphone recorder writing standard 16-bit mono WAV files
 * on a dedicated background thread with real-time amplitude metering and playback.
 */
class AudioRecorderEngine(private val context: Context) {

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying

    private val _level = MutableStateFlow(0f)
    val level: StateFlow<Float> = _level

    private val _elapsedSec = MutableStateFlow(0)
    val elapsedSec: StateFlow<Int> = _elapsedSec

    private var audioRecord: AudioRecord? = null
    private var recordThread: Thread? = null
    private var mediaPlayer: MediaPlayer? = null
    var lastRecordedPath: String? = null
        private set

    @SuppressLint("MissingPermission")
    fun startRecording(): Boolean {
        stopPlayback()
        stopRecording()

        val rate = 16000
        val minBuf = AudioRecord.getMinBufferSize(
            rate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuf <= 0) return false
        val bufferBytes = maxOf(minBuf * 2, 4096)

        val recorder = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                rate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferBytes
            )
        } catch (_: Exception) {
            return false
        }

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return false
        }

        val dir = File(context.filesDir, "audios").apply { if (!exists()) mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val outFile = File(dir, "Audio_$stamp.wav")
        lastRecordedPath = outFile.absolutePath

        audioRecord = recorder
        _elapsedSec.value = 0
        _level.value = 0f
        _isRecording.value = true

        try {
            recorder.startRecording()
        } catch (_: Exception) {
            _isRecording.value = false
            recorder.release()
            audioRecord = null
            return false
        }

        recordThread = Thread({
            var dataBytes = 0L
            var wav: RandomAccessFile? = null
            try {
                wav = RandomAccessFile(outFile, "rw")
                wav.setLength(0)
                writeWavHeader(wav, rate, 1, 16, 0)
                val buf = ByteArray(bufferBytes)
                val wave=FloatArray(768)
                var cursor=0
                var peak=0
                var count=0
                while (_isRecording.value) {
                    val read = recorder.read(buf, 0, buf.size)
                    if (read > 0) {
                        wav.write(buf, 0, read)
                        dataBytes += read
                        var maxAbs = 0
                        var i = 0
                        while (i + 1 < read) {
                            val sample = (buf[i].toInt() and 0xFF) or (buf[i + 1].toInt() shl 8)
                            val a = abs(sample)
                            if(a>abs(peak)) peak=sample
                            if(++count>=rate/400) {
                                wave[cursor]=Math.copySign(sqrt(abs(peak)/32768f),peak.toFloat())
                                cursor=(cursor+1)%wave.size
                                count=0
                                peak=0
                            }
                            if (a > maxAbs) maxAbs = a
                            i += 2
                        }
                        samples.value=FloatArray(wave.size){wave[(cursor+it)%wave.size]}
                        _level.value = min(1f, sqrt(maxAbs / 32768.0).toFloat() * 1.4f)
                        _elapsedSec.value = (dataBytes / (rate * 2L)).toInt()
                    } else if (read < 0) {
                        break
                    }
                }
                writeWavHeader(wav, rate, 1, 16, dataBytes)
            } catch (_: Exception) {
            } finally {
                _level.value = 0f
                runCatching { wav?.close() }
            }
        }, "MBNativeAudioRec").apply { start() }

        return true
    }

    fun stopRecording(): String? {
        _isRecording.value = false
        runCatching {
            if (audioRecord?.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                audioRecord?.stop()
            }
        }
        runCatching { recordThread?.join(1000) }
        recordThread = null
        runCatching { audioRecord?.release() }
        audioRecord = null
        _level.value = 0f
        return lastRecordedPath?.takeIf { File(it).exists() && File(it).length() > 44 }
    }

    val samples=kotlinx.coroutines.flow.MutableStateFlow(FloatArray(768))
    private var paused=false
    fun pausePlayback() {
        mediaPlayer?.takeIf { it.isPlaying }?.pause() ?: return
        paused=true
        _isPlaying.value=false
    }
    fun resumeOrPlay(path:String) {
        if(!paused) playFile(path)
        else { mediaPlayer?.start();paused=false;_isPlaying.value=true }
    }
    fun playFile(path: String) {
        stopRecording()
        stopPlayback()
        runCatching {
            val mp = MediaPlayer().apply {
                setDataSource(path)
                setOnCompletionListener {
                    _isPlaying.value = false
                }
                prepare()
                start()
            }
            mediaPlayer = mp
            _isPlaying.value = true
        }
    }

    fun stopPlayback() {
        paused=false
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        _isPlaying.value = false
    }

    fun release() {
        stopRecording()
        stopPlayback()
    }

    private fun writeWavHeader(out: RandomAccessFile, sampleRate: Int, channels: Int, bits: Int, dataSize: Long) {
        val total = dataSize + 36
        val byteRate = sampleRate.toLong() * channels * bits / 8
        val h = ByteArray(44)
        h[0] = 'R'.code.toByte(); h[1] = 'I'.code.toByte(); h[2] = 'F'.code.toByte(); h[3] = 'F'.code.toByte()
        h[4] = (total and 0xff).toByte(); h[5] = ((total shr 8) and 0xff).toByte()
        h[6] = ((total shr 16) and 0xff).toByte(); h[7] = ((total shr 24) and 0xff).toByte()
        h[8] = 'W'.code.toByte(); h[9] = 'A'.code.toByte(); h[10] = 'V'.code.toByte(); h[11] = 'E'.code.toByte()
        h[12] = 'f'.code.toByte(); h[13] = 'm'.code.toByte(); h[14] = 't'.code.toByte(); h[15] = ' '.code.toByte()
        h[16] = 16; h[20] = 1; h[22] = channels.toByte()
        h[24] = (sampleRate and 0xff).toByte(); h[25] = ((sampleRate shr 8) and 0xff).toByte()
        h[26] = ((sampleRate shr 16) and 0xff).toByte(); h[27] = ((sampleRate shr 24) and 0xff).toByte()
        h[28] = (byteRate and 0xff).toByte(); h[29] = ((byteRate shr 8) and 0xff).toByte()
        h[30] = ((byteRate shr 16) and 0xff).toByte(); h[31] = ((byteRate shr 24) and 0xff).toByte()
        h[32] = (channels * bits / 8).toByte(); h[34] = bits.toByte()
        h[36] = 'd'.code.toByte(); h[37] = 'a'.code.toByte(); h[38] = 't'.code.toByte(); h[39] = 'a'.code.toByte()
        h[40] = (dataSize and 0xff).toByte(); h[41] = ((dataSize shr 8) and 0xff).toByte()
        h[42] = ((dataSize shr 16) and 0xff).toByte(); h[43] = ((dataSize shr 24) and 0xff).toByte()
        out.seek(0)
        out.write(h, 0, 44)
    }
}
