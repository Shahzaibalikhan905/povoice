package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

private const val AUDIO_TAG = "AudioEngine"

/**
 * Dual-mode playback engine supporting:
 * 1. Real recorded .m4a voiceover/comment audio files via MediaPlayer (with volume & offset seek).
 * 2. Procedural synthesized audio loops via AudioTrack so bundled seed videos and sample dubs
 *    always produce real, distinct audible sound with instant zero-bleed mute/strip control.
 */
class AudioPlaybackEngine {

    private var dubPlayer: MediaPlayer? = null
    private var synthJob: Job? = null
    private var synthTrack: AudioTrack? = null
    private var mixSynthJob: Job? = null
    private var mixSynthTrack: AudioTrack? = null
    private var beepJob: Job? = null

    fun playSynthLoop(
        scope: CoroutineScope,
        preset: String,
        volume: Float = 0.45f,
        isDubVoice: Boolean = false,
    ) {
        stopSynth()
        if (volume <= 0.005f || preset == "none") return

        synthJob = scope.launch(Dispatchers.Default) {
            val sampleRate = 22_050
            val chunkSamples = sampleRate / 10
            val buffer = ShortArray(chunkSamples)
            // Keep AudioTrack hardware gain at 1.0f so volume isn't squared (double-attenuated).
            val track = createAudioTrack(sampleRate, 1.0f) ?: return@launch
            synthTrack = track
            try {
                track.play()
                var sampleIndex = 0L
                val freqs = presetFrequencies(preset, isDubVoice)
                val stepMs = if (isDubVoice) 210 else 250
                val loopSec = 15.0
                var noiseState = 1337
                while (isActive) {
                    for (i in buffer.indices) {
                        val t = (sampleIndex + i).toDouble() / sampleRate
                        val loopT = t % loopSec
                        val bar = (loopT / 3.75).toInt().coerceIn(0, 3) // 4 musical phrases across 15s
                        val transpose = when (bar) {
                            1 -> 1.12246 // +2 semitones
                            2 -> 1.25992 // +4 semitones
                            3 -> 0.89090 // -2 semitones turnaround
                            else -> 1.0
                        }
                        val stepIdx = ((loopT * 1000.0) / stepMs).toInt() % freqs.size
                        val noteFreq = freqs[stepIdx] * transpose
                        val localPhase = ((loopT * 1000.0) % stepMs) / stepMs
                        val env = if (localPhase < 0.07) {
                            localPhase / 0.07
                        } else {
                            (1.0 - localPhase * 0.65).coerceAtLeast(0.08)
                        }

                        // Soft rhythmic pulse for lively TikTok-style original sound
                        val beatPhase = (loopT * 2.0) % 1.0
                        val kick = if (!isDubVoice && beatPhase < 0.14) {
                            val kickEnv = 1.0 - (beatPhase / 0.14)
                            sin(2.0 * PI * (58.0 + 75.0 * kickEnv) * beatPhase) * kickEnv * 0.42
                        } else 0.0

                        // Subtle rain hiss texture for rain_lofi original ambience
                        val ambience = if (!isDubVoice && preset == "rain_lofi") {
                            noiseState = noiseState * 1664525 + 1013904223
                            val white = ((noiseState ushr 16) and 0x7FFF) / 32767.0 - 0.5
                            white * 0.12
                        } else 0.0

                        val wave = if (isDubVoice) {
                            // Vocal-formant-like warm tone cadence for sample dub tracks
                            (sin(2.0 * PI * noteFreq * t) * 0.56 +
                                sin(2.0 * PI * (noteFreq * 1.99) * t) * 0.24 +
                                sin(2.0 * PI * (noteFreq * 3.01) * t) * 0.10) * env
                        } else {
                            val sub = sin(2.0 * PI * (noteFreq * 0.5) * t) * 0.28
                            val shimmer = sin(2.0 * PI * (noteFreq * 2.0) * t) * 0.12
                            (sin(2.0 * PI * noteFreq * t) * 0.52 + sub + shimmer) * env + kick + ambience
                        }
                        val beatAccent = if (preset == "kitchen_beat" && ((loopT * 4.0) % 1.0) < 0.15) 1.18 else 1.0
                        val scaled = (wave * beatAccent * volume * Short.MAX_VALUE).toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        buffer[i] = scaled.toShort()
                    }
                    sampleIndex += chunkSamples
                    track.write(buffer, 0, buffer.size)
                }
            } catch (e: Exception) {
                Log.w(AUDIO_TAG, "Synth loop stopped: ${e.message}")
            } finally {
                try {
                    track.stop()
                } catch (_: Exception) {
                }
                try {
                    track.release()
                } catch (_: Exception) {
                }
                if (synthTrack === track) synthTrack = null
            }
        }
    }

    /** Secondary optional bed track used ONLY when user enables "Keep/Mix Original Audio" override. */
    fun playBackgroundMixLoop(
        scope: CoroutineScope,
        preset: String,
        volume: Float,
    ) {
        stopBackgroundMix()
        if (volume <= 0.005f || preset == "none") return

        mixSynthJob = scope.launch(Dispatchers.Default) {
            val sampleRate = 22_050
            val chunkSamples = sampleRate / 10
            val buffer = ShortArray(chunkSamples)
            val track = createAudioTrack(sampleRate, 1.0f) ?: return@launch
            mixSynthTrack = track
            try {
                track.play()
                var sampleIndex = 0L
                val freqs = presetFrequencies(preset, false)
                while (isActive) {
                    for (i in buffer.indices) {
                        val t = (sampleIndex + i).toDouble() / sampleRate
                        val stepIdx = ((t * 1000.0) / 300.0).toInt() % freqs.size
                        val f = freqs[stepIdx]
                        val sample = sin(2.0 * PI * f * t) * volume * 0.65 * Short.MAX_VALUE
                        buffer[i] = sample.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    }
                    sampleIndex += chunkSamples
                    track.write(buffer, 0, buffer.size)
                }
            } catch (_: Exception) {
            } finally {
                try {
                    track.stop()
                } catch (_: Exception) {
                }
                try {
                    track.release()
                } catch (_: Exception) {
                }
                if (mixSynthTrack === track) mixSynthTrack = null
            }
        }
    }

    fun playAudioFile(
        path: String,
        startFromMs: Long = 0L,
        volume: Float = 1.0f,
        looping: Boolean = false,
        onCompletion: (() -> Unit)? = null,
    ) {
        stopFilePlayer()
        if (path.isBlank()) return
        try {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(path)
                setVolume(volume.coerceIn(0f, 1f), volume.coerceIn(0f, 1f))
                isLooping = looping
                prepare()
                if (startFromMs > 0L && startFromMs < duration) {
                    seekTo(startFromMs.toInt())
                }
                setOnCompletionListener {
                    onCompletion?.invoke()
                }
                start()
            }
            dubPlayer = player
        } catch (e: Exception) {
            Log.e(AUDIO_TAG, "Failed to play audio file: $path", e)
            onCompletion?.invoke()
        }
    }

    fun playCountdownBeep(scope: CoroutineScope, isGo: Boolean) {
        beepJob?.cancel()
        beepJob = scope.launch(Dispatchers.Default) {
            val sampleRate = 22_050
            val durationMs = if (isGo) 210 else 110
            val numSamples = (sampleRate * durationMs) / 1000
            val buffer = ShortArray(numSamples)
            val freq = if (isGo) 880.0 else 520.0
            for (i in buffer.indices) {
                val t = i.toDouble() / sampleRate
                val env = (1.0 - (i.toDouble() / numSamples)).coerceAtLeast(0.0)
                buffer[i] = (sin(2.0 * PI * freq * t) * env * 0.25 * Short.MAX_VALUE).toInt().toShort()
            }
            val track = createAudioTrack(sampleRate, 0.35f) ?: return@launch
            try {
                track.write(buffer, 0, buffer.size)
                track.play()
                Thread.sleep(durationMs.toLong() + 30L)
            } catch (_: Exception) {
            } finally {
                try {
                    track.stop()
                } catch (_: Exception) {
                }
                try {
                    track.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    /** Immediately strips/silences every audio channel (zero bleed-through during dubbing). */
    fun stopAll() {
        stopFilePlayer()
        stopSynth()
        stopBackgroundMix()
    }

    fun stopFilePlayer() {
        try {
            dubPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            dubPlayer?.release()
        } catch (_: Exception) {
        }
        dubPlayer = null
    }

    fun stopSynth() {
        synthJob?.cancel()
        synthJob = null
        try {
            synthTrack?.pause()
            synthTrack?.flush()
        } catch (_: Exception) {
        }
    }

    fun stopBackgroundMix() {
        mixSynthJob?.cancel()
        mixSynthJob = null
        try {
            mixSynthTrack?.pause()
            mixSynthTrack?.flush()
        } catch (_: Exception) {
        }
    }

    private fun createAudioTrack(sampleRate: Int, volume: Float): AudioTrack? {
        return try {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(sampleRate)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf.coerceAtLeast(4096))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
                .apply { setVolume(volume.coerceIn(0f, 1f)) }
        } catch (e: Exception) {
            Log.w(AUDIO_TAG, "Unable to build AudioTrack: ${e.message}")
            null
        }
    }

    private fun presetFrequencies(preset: String, isDubVoice: Boolean): DoubleArray = when (preset) {
        "comedy_bounce" -> if (isDubVoice) doubleArrayOf(310.0, 390.0, 330.0, 440.0, 290.0, 370.0)
        else doubleArrayOf(261.6, 329.6, 392.0, 523.2, 392.0, 329.6)
        "kitchen_beat" -> if (isDubVoice) doubleArrayOf(220.0, 260.0, 293.0, 246.0, 329.0, 220.0)
        else doubleArrayOf(146.8, 196.0, 220.0, 146.8, 261.6, 220.0)
        "rain_lofi" -> if (isDubVoice) doubleArrayOf(246.9, 293.6, 329.6, 277.2, 246.9, 220.0)
        else doubleArrayOf(196.0, 246.9, 293.6, 329.6, 246.9, 220.0)
        "prank_sting" -> if (isDubVoice) doubleArrayOf(349.2, 415.3, 466.2, 392.0, 523.2, 349.2)
        else doubleArrayOf(293.6, 349.2, 440.0, 392.0, 523.2, 440.0)
        else -> doubleArrayOf(261.6, 293.6, 329.6, 392.0)
    }
}
