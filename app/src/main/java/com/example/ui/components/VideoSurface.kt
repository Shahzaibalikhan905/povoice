package com.example.ui.components

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.util.Log
import android.view.Surface
import android.view.TextureView
import android.view.ViewGroup
import androidx.annotation.RawRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.data.VideoClip
import com.example.data.resolveSampleDrawable
import com.example.data.resolveSampleVideoRes
import com.example.data.resolveVideoThumbnail
import com.example.ui.theme.MonoFont
import com.example.ui.theme.PulseCoral
import com.example.ui.theme.ScrimBottom
import com.example.ui.theme.ScrimTop
import com.example.ui.theme.VoidBlack
import java.io.File
import kotlinx.coroutines.delay

private const val TAG = "VideoSurface"

/**
 * Unified full-bleed vertical video canvas powered by TextureView + MediaPlayer:
 * - Renders smoothly inside Compose VerticalPager, rounded clip boxes, and software/streaming emulators
 *   (avoids SurfaceView z-order punch-through where posters hide the video or frames appear black).
 * - Uses direct AssetFileDescriptor for bundled res/raw mp4 clips and direct file paths/URIs for uploads.
 * - Keeps the crisp thumbnail visible only until the first live video frame starts rendering.
 */
@Composable
fun VideoSurface(
    video: VideoClip,
    isPlaying: Boolean,
    originalVolume: Float,
    rewindTrigger: Int = 0,
    elapsedMs: Long = 0L,
    modifier: Modifier = Modifier,
) {
    val isPreview = LocalInspectionMode.current
    val sampleRawRes = remember(video.mediaSourceType, video.mediaKey) {
        if (video.mediaSourceType == "sample") resolveSampleVideoRes(video.mediaKey) else null
    }
    val hasLocalUri = video.mediaSourceType == "local_uri" && video.mediaKey.isNotBlank()
    val canPlayRealVideo = (sampleRawRes != null || hasLocalUri) && !isPreview

    val posterResId = remember(video.mediaKey) { resolveSampleDrawable(video.mediaKey) }
    val thumbModel = remember(video.id, video.mediaKey, video.thumbnailUri) { resolveVideoThumbnail(video) }
    val previewPainter = if (isPreview) painterResource(posterResId) else null

    var retryNonce by remember(video.id, video.mediaKey, sampleRawRes) { mutableIntStateOf(0) }
    var hasFirstFrame by remember(video.id, video.mediaKey, sampleRawRes, retryNonce) { mutableStateOf(false) }
    var playbackFailed by remember(video.id, video.mediaKey, sampleRawRes, retryNonce) { mutableStateOf(false) }
    var failureCode by remember(video.id, video.mediaKey, sampleRawRes, retryNonce) { mutableStateOf<String?>(null) }
    val posterAlpha by animateFloatAsState(
        targetValue = if (canPlayRealVideo && hasFirstFrame && !playbackFailed) 0f else 1f,
        animationSpec = tween(durationMillis = 180),
        label = "poster_fade",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(VoidBlack)
    ) {
        if (canPlayRealVideo && !playbackFailed) {
            TextureVideoPlayer(
                rawResId = sampleRawRes,
                uriString = if (hasLocalUri) video.mediaKey else null,
                retryNonce = retryNonce,
                isPlaying = isPlaying,
                volume = originalVolume,
                rewindTrigger = rewindTrigger,
                onFirstFrame = { hasFirstFrame = true },
                onError = { code ->
                    failureCode = code
                    playbackFailed = true
                },
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Thumbnail sits on top only until the first live video frame renders, then fades away completely.
        if (posterAlpha > 0.01f && (video.mediaSourceType == "sample" || !video.thumbnailUri.isNullOrBlank() || playbackFailed || isPreview)) {
            AsyncImage(
                model = thumbModel,
                contentDescription = video.title,
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = posterAlpha },
            )
        }

        // Top & bottom cinema scrims so white HUD text stays crisp over any frame
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to ScrimTop,
                            0.24f to Color.Transparent,
                            0.58f to Color.Transparent,
                            1.0f to ScrimBottom,
                        )
                    )
                )
        )

        // Never silently hide a playback error behind a still image — show a clear retry pill.
        if (playbackFailed) {
            Surface(
                color = PulseCoral.copy(alpha = 0.9f),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .clickable { retryNonce += 1 },
            ) {
                Text(
                    text = "Video playback error (${failureCode ?: "unknown"}) • Tap to retry",
                    fontFamily = MonoFont,
                    fontSize = 11.sp,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}

private class TexturePlayerHolder {
    var mediaPlayer: MediaPlayer? = null
    var surface: Surface? = null
    var videoWidth: Int = 0
    var videoHeight: Int = 0
    var isPrepared: Boolean = false
    var isDisposed: Boolean = false

    fun release() {
        isPrepared = false
        try {
            mediaPlayer?.setOnPreparedListener(null)
            mediaPlayer?.setOnInfoListener(null)
            mediaPlayer?.setOnErrorListener(null)
            mediaPlayer?.setOnVideoSizeChangedListener(null)
            if (mediaPlayer?.isPlaying == true) {
                mediaPlayer?.stop()
            }
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
        try {
            surface?.release()
        } catch (_: Exception) {
        }
        surface = null
    }
}

@Composable
private fun TextureVideoPlayer(
    @RawRes rawResId: Int?,
    uriString: String?,
    retryNonce: Int,
    isPlaying: Boolean,
    volume: Float,
    rewindTrigger: Int,
    onFirstFrame: () -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val playerKey = Triple(rawResId, uriString, retryNonce)
    val holder = remember(playerKey) { TexturePlayerHolder() }
    var preparedVersion by remember(playerKey) { mutableIntStateOf(0) }
    var textureViewRef by remember(playerKey) { mutableStateOf<TextureView?>(null) }

    val latestVolume by rememberUpdatedState(volume)
    val latestPlaying by rememberUpdatedState(isPlaying)
    val latestOnFirstFrame by rememberUpdatedState(onFirstFrame)
    val latestOnError by rememberUpdatedState(onError)

    // Sync volume changes (mute toggle, switching to Dub, Keep Original Audio slider)
    LaunchedEffect(volume, preparedVersion) {
        val mp = holder.mediaPlayer ?: return@LaunchedEffect
        if (!holder.isPrepared || holder.isDisposed) return@LaunchedEffect
        val safeVol = volume.coerceIn(0f, 1f)
        try {
            mp.setVolume(safeVol, safeVol)
        } catch (_: Exception) {
        }
    }

    // Sync play / pause and ensure poster fades once video is playing even if emulator skips MEDIA_INFO
    LaunchedEffect(isPlaying, preparedVersion) {
        val mp = holder.mediaPlayer ?: return@LaunchedEffect
        textureViewRef?.keepScreenOn = isPlaying
        if (!holder.isPrepared || holder.isDisposed) return@LaunchedEffect
        try {
            if (isPlaying) {
                if (!mp.isPlaying) {
                    mp.start()
                }
                delay(180L)
                if (!holder.isDisposed && latestPlaying) {
                    latestOnFirstFrame()
                }
            } else {
                if (mp.isPlaying) {
                    mp.pause()
                }
            }
        } catch (_: Exception) {
        }
    }

    // Sync rewind requests (e.g. Dub Studio arm/countdown/restart)
    LaunchedEffect(rewindTrigger, preparedVersion) {
        val mp = holder.mediaPlayer ?: return@LaunchedEffect
        if (holder.isPrepared && !holder.isDisposed && rewindTrigger > 0) {
            try {
                mp.seekTo(0)
            } catch (_: Exception) {
            }
        }
    }

    DisposableEffect(playerKey) {
        onDispose {
            holder.isDisposed = true
            holder.release()
            textureViewRef = null
        }
    }

    fun startPlaybackOnSurface(tv: TextureView, surfaceTexture: SurfaceTexture) {
        if (holder.isDisposed) return
        holder.release()

        val surface = Surface(surfaceTexture)
        holder.surface = surface

        val mp = MediaPlayer()
        holder.mediaPlayer = mp

        try {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            mp.setSurface(surface)
            mp.isLooping = true

            when {
                rawResId != null -> {
                    var loadedWithFd = false
                    try {
                        val afd = context.resources.openRawResourceFd(rawResId)
                        afd.use {
                            mp.setDataSource(it.fileDescriptor, it.startOffset, it.length)
                        }
                        loadedWithFd = true
                    } catch (_: Exception) {
                        loadedWithFd = false
                    }
                    if (!loadedWithFd) {
                        val fallbackUri = Uri.parse("android.resource://${context.packageName}/$rawResId")
                        mp.setDataSource(context, fallbackUri)
                    }
                }
                !uriString.isNullOrBlank() -> {
                    val parsed = Uri.parse(uriString)
                    val filePath = if (parsed.scheme == "file") parsed.path else null
                    if (filePath != null && File(filePath).exists()) {
                        mp.setDataSource(filePath)
                    } else {
                        mp.setDataSource(context, parsed)
                    }
                }
                else -> {
                    latestOnError("no_source")
                    return
                }
            }

            mp.setOnVideoSizeChangedListener { _, vw, vh ->
                holder.videoWidth = vw
                holder.videoHeight = vh
                applyCenterCropTransform(tv, vw, vh)
            }

            mp.setOnInfoListener { _, what, _ ->
                if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                    latestOnFirstFrame()
                }
                false
            }

            mp.setOnErrorListener { _, what, extra ->
                Log.e(TAG, "MediaPlayer error what=$what extra=$extra raw=$rawResId uri=$uriString")
                latestOnError("$what/$extra")
                true
            }

            mp.setOnPreparedListener { preparedMp ->
                if (holder.isDisposed || holder.mediaPlayer !== preparedMp) return@setOnPreparedListener
                try {
                    holder.isPrepared = true
                    holder.videoWidth = preparedMp.videoWidth
                    holder.videoHeight = preparedMp.videoHeight
                    applyCenterCropTransform(tv, preparedMp.videoWidth, preparedMp.videoHeight)
                    val safeVol = latestVolume.coerceIn(0f, 1f)
                    preparedMp.setVolume(safeVol, safeVol)
                    if (latestPlaying) {
                        preparedMp.start()
                    } else {
                        preparedMp.seekTo(1)
                    }
                    preparedVersion += 1
                } catch (e: Exception) {
                    Log.e(TAG, "Error starting prepared MediaPlayer raw=$rawResId uri=$uriString", e)
                }
            }

            mp.prepareAsync()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to prepare video player raw=$rawResId uri=$uriString", e)
            holder.release()
            latestOnError(e.javaClass.simpleName)
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            val tv = TextureView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                isOpaque = true
                keepScreenOn = latestPlaying
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                        startPlaybackOnSurface(this@apply, surface)
                    }

                    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
                        applyCenterCropTransform(this@apply, holder.videoWidth, holder.videoHeight)
                    }

                    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                        holder.release()
                        return true
                    }

                    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {
                        if (latestPlaying && holder.isPrepared) {
                            latestOnFirstFrame()
                        }
                    }
                }
            }
            textureViewRef = tv
            tv
        },
        update = { tv ->
            textureViewRef = tv
            tv.keepScreenOn = latestPlaying
            if (holder.videoWidth > 0 && holder.videoHeight > 0) {
                applyCenterCropTransform(tv, holder.videoWidth, holder.videoHeight)
            }
        },
    )
}

private fun applyCenterCropTransform(textureView: TextureView, videoWidth: Int, videoHeight: Int) {
    val viewWidth = textureView.width.toFloat()
    val viewHeight = textureView.height.toFloat()
    if (viewWidth <= 0f || viewHeight <= 0f || videoWidth <= 0 || videoHeight <= 0) return
    val scaleX = viewWidth / videoWidth.toFloat()
    val scaleY = viewHeight / videoHeight.toFloat()
    val maxScale = maxOf(scaleX, scaleY)
    val scaledWidth = videoWidth * maxScale
    val scaledHeight = videoHeight * maxScale
    val matrix = Matrix().apply {
        setScale(
            scaledWidth / viewWidth,
            scaledHeight / viewHeight,
            viewWidth / 2f,
            viewHeight / 2f,
        )
    }
    textureView.setTransform(matrix)
}
