package com.example.audio

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import kotlin.math.log10

private const val REC_TAG = "VoiceRecorder"

data class RecorderSnapshot(
    val isRecording: Boolean = false,
    val isPaused: Boolean = false,
    val elapsedMs: Long = 0L,
    val currentLevel: Float = 0f,
    val currentDb: Float = -60f,
    val waveformPeaks: List<Float> = emptyList(),
    val outputFilePath: String? = null,
    val errorMessage: String? = null,
)

/**
 * Captures real standalone .m4a (MPEG-4 / AAC) voiceover audio files using MediaRecorder,
 * emitting live amplitude levels, dB meter readings, and waveform peaks for ReVoice Studio.
 */
class VoiceRecorderManager(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var meterJob: Job? = null
    private var currentFile: File? = null
    private var startedAtMs: Long = 0L
    private var accumulatedMs: Long = 0L
    private var lastScope: CoroutineScope? = null

    private val _state = MutableStateFlow(RecorderSnapshot())
    val state: StateFlow<RecorderSnapshot> = _state.asStateFlow()

    fun startRecording(scope: CoroutineScope, subDir: String = "dubs"): Boolean {
        releaseInternal()
        lastScope = scope
        return try {
            val dir = File(context.filesDir, subDir).apply { mkdirs() }
            val file = File(dir, "rec_${UUID.randomUUID().toString().take(8)}.m4a")
            currentFile = file

            val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }

            mediaRecorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(96_000)
                setAudioSamplingRate(44_100)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }

            recorder = mediaRecorder
            accumulatedMs = 0L
            startedAtMs = System.currentTimeMillis()
            _state.value = RecorderSnapshot(
                isRecording = true,
                isPaused = false,
                elapsedMs = 0L,
                outputFilePath = file.absolutePath,
            )
            startMeterLoop(scope)
            true
        } catch (e: Exception) {
            Log.e(REC_TAG, "Failed to start MediaRecorder", e)
            currentFile?.delete()
            currentFile = null
            _state.value = RecorderSnapshot(
                errorMessage = "Microphone unavailable: ${e.localizedMessage ?: "check audio permission"}",
            )
            false
        }
    }

    fun pauseRecording() {
        val rec = recorder ?: return
        if (!_state.value.isRecording || _state.value.isPaused) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                rec.pause()
                accumulatedMs += (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L)
                meterJob?.cancel()
                _state.value = _state.value.copy(
                    isPaused = true,
                    elapsedMs = accumulatedMs,
                    currentLevel = 0f,
                )
            }
        } catch (e: Exception) {
            Log.w(REC_TAG, "Pause failed", e)
        }
    }

    fun resumeRecording() {
        val rec = recorder ?: return
        if (!_state.value.isRecording || !_state.value.isPaused) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                rec.resume()
                startedAtMs = System.currentTimeMillis()
                _state.value = _state.value.copy(isPaused = false)
                lastScope?.let { startMeterLoop(it) }
            }
        } catch (e: Exception) {
            Log.w(REC_TAG, "Resume failed", e)
        }
    }

    fun stopRecording(): RecorderSnapshot {
        meterJob?.cancel()
        meterJob = null
        val elapsed = if (_state.value.isRecording && !_state.value.isPaused) {
            accumulatedMs + (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L)
        } else {
            _state.value.elapsedMs
        }
        try {
            recorder?.stop()
        } catch (e: Exception) {
            Log.w(REC_TAG, "Stop warning: ${e.message}")
        }
        try {
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null

        val path = currentFile?.takeIf { it.exists() && it.length() > 0L }?.absolutePath
        val finalState = _state.value.copy(
            isRecording = false,
            isPaused = false,
            elapsedMs = elapsed,
            currentLevel = 0f,
            currentDb = -60f,
            outputFilePath = path,
        )
        _state.value = finalState
        return finalState
    }

    fun discardAndReset() {
        stopRecording()
        currentFile?.delete()
        currentFile = null
        _state.value = RecorderSnapshot()
    }

    fun release() {
        releaseInternal()
    }

    private fun releaseInternal() {
        meterJob?.cancel()
        meterJob = null
        try {
            recorder?.stop()
        } catch (_: Exception) {
        }
        try {
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null
    }

    private fun startMeterLoop(scope: CoroutineScope) {
        meterJob?.cancel()
        meterJob = scope.launch(Dispatchers.Default) {
            while (isActive && recorder != null) {
                val rec = recorder ?: break
                val rawAmp = try {
                    rec.maxAmplitude
                } catch (_: Exception) {
                    0
                }
                val normalized = (rawAmp / 32767f).coerceIn(0f, 1f)
                val db = if (rawAmp > 0) (20f * log10(rawAmp / 32767f)).coerceIn(-60f, 0f) else -60f
                // Keep visually lively waveform floor so quiet mic rooms still show clean ticks
                val peak = if (normalized > 0.01f) normalized.coerceIn(0.08f, 1f) else 0.06f
                val elapsed = accumulatedMs + (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L)
                val updatedPeaks = (_state.value.waveformPeaks + peak).takeLast(64)
                _state.value = _state.value.copy(
                    elapsedMs = elapsed,
                    currentLevel = normalized,
                    currentDb = db,
                    waveformPeaks = updatedPeaks,
                )
                delay(55L)
            }
        }
    }
}
