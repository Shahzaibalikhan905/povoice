package com.example.data

import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.annotation.RawRes
import com.example.R
import java.io.File
import java.util.Locale

@DrawableRes
fun resolveSampleDrawable(mediaKey: String): Int = when (mediaKey) {
    "drama_chai", "clip_rain" -> R.drawable.thumb_street_live
    "drama_haveli", "clip_cat" -> R.drawable.thumb_parota_live
    "drama_mehndi", "clip_prank" -> R.drawable.thumb_catbag_live
    "drama_rain", "clip_chef" -> R.drawable.thumb_chai_live
    else -> R.drawable.thumb_street_live
}

fun resolveVideoThumbnail(clip: VideoClip): Any {
    val thumb = clip.thumbnailUri
    if (!thumb.isNullOrBlank()) {
        val parsed = Uri.parse(thumb)
        val path = if (parsed.scheme == "file") parsed.path else null
        if (path != null && File(path).exists()) {
            return File(path)
        }
        return parsed
    }
    return resolveSampleDrawable(clip.mediaKey)
}

@RawRes
fun resolveSampleVideoRes(mediaKey: String): Int? = when (mediaKey) {
    "drama_chai", "clip_rain" -> R.raw.drama_chai_confrontation
    "drama_haveli", "clip_cat" -> R.raw.drama_haveli_monologue
    "drama_mehndi", "clip_prank" -> R.raw.drama_mehndi_comedy
    "drama_rain", "clip_chef" -> R.raw.drama_lahore_rain
    else -> null
}

fun formatTimecode(ms: Long): String {
    val safeMs = ms.coerceAtLeast(0L)
    val totalSeconds = safeMs / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    val tenths = (safeMs % 1000L) / 100L
    return String.format(Locale.US, "%02d:%02d.%d", minutes, seconds, tenths)
}

fun formatCount(count: Long): String = when {
    count >= 1_000_000L -> String.format(Locale.US, "%.1fM", count / 1_000_000.0)
    count >= 1_000L -> String.format(Locale.US, "%.1fK", count / 1_000.0)
    else -> count.toString()
}

fun formatOffsetMs(offsetMs: Long): String = when {
    offsetMs > 0L -> "+${offsetMs}ms"
    offsetMs < 0L -> "${offsetMs}ms"
    else -> "0ms"
}

/**
 * Generates the exact server-side FFmpeg muxing command for flattening a base video
 * with a separate client-synced voiceover dub file when a user exports externally.
 */
fun buildFfmpegMuxCommand(video: VideoClip, dub: DubEntry?): String {
    val videoFile = video.storagePath ?: "videos/${video.userId}/${video.id}.mp4"
    if (dub == null) {
        return "ffmpeg -i $videoFile -c copy export_${video.id}.mp4"
    }
    val audioFile = dub.storagePath ?: "dubs/${video.id}/${dub.id}.m4a"
    val trimStartSec = String.format(Locale.US, "%.2f", dub.trimStartMs / 1000.0)
    val trimEndSec = String.format(Locale.US, "%.2f", (dub.trimEndMs.coerceAtLeast(dub.trimStartMs + 500L)) / 1000.0)
    val delayMs = dub.audioOffsetMs.coerceAtLeast(0L)

    return if (dub.originalAudioRemoved || dub.originalMixVolume <= 0.01) {
        // Core ReVoice mode: strip original audio completely (-an on input 0), map new dub track
        "ffmpeg -i $videoFile -i $audioFile " +
            "-filter_complex \"[1:a]atrim=$trimStartSec:$trimEndSec,asetpts=PTS-STARTPTS,adelay=${delayMs}|${delayMs}[dub]\" " +
            "-map 0:v:0 -map \"[dub]\" -c:v copy -c:a aac -shortest export_${video.id}_${dub.id}.mp4"
    } else {
        val vol = String.format(Locale.US, "%.2f", dub.originalMixVolume.coerceIn(0.0, 1.0))
        "ffmpeg -i $videoFile -i $audioFile " +
            "-filter_complex \"[0:a]volume=$vol[orig];[1:a]atrim=$trimStartSec:$trimEndSec,asetpts=PTS-STARTPTS,adelay=${delayMs}|${delayMs}[dub];[orig][dub]amix=inputs=2:duration=first[out]\" " +
            "-map 0:v:0 -map \"[out]\" -c:v copy -c:a aac -shortest export_${video.id}_${dub.id}.mp4"
    }
}

fun defaultSeedWaveform(seed: Int, count: Int = 36): List<Double> {
    return List(count) { idx ->
        val wave = kotlin.math.abs(kotlin.math.sin((idx + seed * 3) * 0.42))
        val burst = kotlin.math.abs(kotlin.math.cos((idx + seed) * 0.19))
        (0.18 + (wave * 0.52 + burst * 0.30)).coerceIn(0.12, 0.98)
    }
}
