package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Face3
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.audio.AudioPlaybackEngine
import com.example.audio.VoiceRecorderManager
import com.example.data.VideoClip
import com.example.data.formatOffsetMs
import com.example.data.formatTimecode
import com.example.ui.components.LevelMeterBar
import com.example.ui.components.StrippedTrackLine
import com.example.ui.components.VideoSurface
import com.example.ui.components.WaveformBars
import com.example.ui.theme.DisplayFont
import com.example.ui.theme.MonoFont
import com.example.ui.theme.OriginalAmber
import com.example.ui.theme.PulseCoral
import com.example.ui.theme.PulseCoralSoft
import com.example.ui.theme.StudioCardElevated
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceVariant
import com.example.ui.theme.StudioTextPrimary
import com.example.ui.theme.StudioTextSecondary
import com.example.ui.theme.SyncCyan
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DubStudioScreen(
    video: VideoClip,
    audioEngine: AudioPlaybackEngine,
    initialRole: String = "single",
    onClose: () -> Unit,
    onPublishDub: (
        caption: String,
        hashtags: List<String>,
        audioSourceType: String,
        audioUri: String,
        audioOffsetMs: Long,
        trimStartMs: Long,
        trimEndMs: Long,
        durationMs: Long,
        originalAudioRemoved: Boolean,
        originalMixVolume: Double,
        waveformPeaks: List<Float>,
        characterRole: String,
    ) -> Unit,
) {
    BackHandler { onClose() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val recorder = remember(context) { VoiceRecorderManager(context) }
    val recState by recorder.state.collectAsStateWithLifecycle()

    val isDualCharacter = video.characterCount >= 2L
    var selectedRole by remember(video.id, initialRole) {
        mutableStateOf(
            if (isDualCharacter && initialRole !in listOf("boy", "girl", "both")) "boy"
            else if (!isDualCharacter) "single"
            else initialRole
        )
    }

    // Core ReVoice behavior: Original audio is DELETED/STRIPPED by default (zero bleed-through)
    var keepOriginalOverride by remember { mutableStateOf(false) }
    var originalMixVolume by remember { mutableFloatStateOf(0.20f) }

    var countdownValue by remember { mutableIntStateOf(0) } // 3, 2, 1, 0
    var isPreviewPlaying by remember { mutableStateOf(false) }
    var rewindTrigger by remember { mutableIntStateOf(1) }
    var studioTimeMs by remember { mutableLongStateOf(0L) }

    var audioOffsetMs by remember { mutableLongStateOf(0L) }
    var trimStartMs by remember { mutableLongStateOf(0L) }
    var trimEndMs by remember { mutableLongStateOf(video.durationMs) }

    var recordedFilePath by remember { mutableStateOf<String?>(null) }
    var recordedDurationMs by remember { mutableLongStateOf(0L) }
    var recordedPeaks by remember { mutableStateOf<List<Float>>(emptyList()) }
    var showPublishSheet by remember { mutableStateOf(false) }
    var permissionNotice by remember { mutableStateOf<String?>(null) }

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    fun launchCountdownAndRecord() {
        permissionNotice = null
        audioEngine.stopAll()
        isPreviewPlaying = false
        recordedFilePath = null
        recordedPeaks = emptyList()
        studioTimeMs = 0L
        rewindTrigger++

        scope.launch {
            for (count in 3 downTo 1) {
                countdownValue = count
                audioEngine.playCountdownBeep(scope, isGo = false)
                delay(700L)
            }
            countdownValue = 0
            audioEngine.playCountdownBeep(scope, isGo = true)
            delay(100L)
            // Start mic capture against silent video (or mixed only if override ON)
            val started = recorder.startRecording(scope, subDir = "dubs")
            if (!started) {
                permissionNotice = "Microphone unavailable on this device. You can still test trim & offset or grant audio access."
            } else if (keepOriginalOverride && video.mediaSourceType == "sample") {
                audioEngine.playBackgroundMixLoop(scope, video.sampleAudioPreset, originalMixVolume * 0.25f)
            }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            launchCountdownAndRecord()
        } else {
            permissionNotice = "Microphone permission is needed to record your voiceover."
        }
    }

    // Immediately strip all audio and rewind to 00:00.0 when entering Dub Studio!
    LaunchedEffect(video.id) {
        audioEngine.stopAll()
        rewindTrigger = 1
        studioTimeMs = 0L
    }

    // Advance silent/preview video clock while recording or previewing
    LaunchedEffect(recState.isRecording, recState.isPaused, isPreviewPlaying) {
        if ((recState.isRecording && !recState.isPaused) || isPreviewPlaying) {
            while (isActive) {
                delay(100L)
                studioTimeMs = (studioTimeMs + 100L).coerceAtMost(video.durationMs)
                if (studioTimeMs >= video.durationMs) {
                    if (recState.isRecording) {
                        val finalTake = recorder.stopRecording()
                        audioEngine.stopAll()
                        recordedFilePath = finalTake.outputFilePath
                        recordedDurationMs = finalTake.elapsedMs.coerceAtLeast(1000L)
                        recordedPeaks = finalTake.waveformPeaks
                        trimStartMs = 0L
                        trimEndMs = recordedDurationMs
                    } else if (isPreviewPlaying) {
                        isPreviewPlaying = false
                        audioEngine.stopAll()
                        studioTimeMs = 0L
                    }
                    break
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            audioEngine.stopAll()
            recorder.release()
        }
    }

    val previewOriginalVolume = when {
        !keepOriginalOverride -> 0f // STRICT ZERO BLEED-THROUGH
        recState.isRecording && !recState.isPaused -> originalMixVolume * 0.35f
        isPreviewPlaying -> originalMixVolume
        else -> 0f
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // Top Studio Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(
                onClick = {
                    audioEngine.stopAll()
                    recorder.discardAndReset()
                    onClose()
                },
                modifier = Modifier.testTag("studio_close_button"),
            ) {
                Icon(Icons.Filled.Close, contentDescription = "Close studio", tint = StudioTextPrimary)
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "DUB STUDIO",
                    fontFamily = DisplayFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = StudioTextPrimary,
                )
                Text(
                    text = "@${video.creatorHandle} • ${video.title}",
                    fontSize = 11.sp,
                    color = StudioTextSecondary,
                    maxLines = 1,
                )
            }

            // Secondary Override Toggle: Keep Original (OFF by default!)
            Surface(
                color = if (keepOriginalOverride) OriginalAmber.copy(alpha = 0.2f) else StudioSurfaceVariant,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .border(
                        1.dp,
                        if (keepOriginalOverride) OriginalAmber else StudioOutline,
                        RoundedCornerShape(999.dp),
                    )
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (keepOriginalOverride) "MIX" else "STRIP",
                        fontFamily = MonoFont,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (keepOriginalOverride) OriginalAmber else PulseCoral,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                    Switch(
                        checked = keepOriginalOverride,
                        onCheckedChange = { enabled ->
                            keepOriginalOverride = enabled
                            if (!enabled) audioEngine.stopBackgroundMix()
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = VoidBlack,
                            checkedTrackColor = OriginalAmber,
                            uncheckedThumbColor = StudioTextSecondary,
                            uncheckedTrackColor = StudioCardElevated,
                        ),
                        modifier = Modifier
                            .height(32.dp)
                            .testTag("keep_original_toggle"),
                    )
                }
            }
        }

        // Scrollable studio body
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            // Monitor Frame
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(290.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .border(
                        width = if (recState.isRecording) 2.5.dp else 1.dp,
                        color = if (recState.isRecording) PulseCoral else StudioOutline,
                        shape = RoundedCornerShape(22.dp),
                    )
            ) {
                VideoSurface(
                    video = video,
                    isPlaying = (recState.isRecording && !recState.isPaused) || isPreviewPlaying,
                    originalVolume = previewOriginalVolume,
                    rewindTrigger = rewindTrigger,
                )

                // Vivid Original Audio Deleted Badge
                Surface(
                    color = if (keepOriginalOverride) OriginalAmber.copy(alpha = 0.88f) else PulseCoral.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (keepOriginalOverride) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff,
                            contentDescription = null,
                            tint = if (keepOriginalOverride) VoidBlack else Color.White,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (keepOriginalOverride) {
                                "MIXING ORIGINAL ${(originalMixVolume * 100).toInt()}%"
                            } else {
                                stringResource(R.string.original_audio_stripped)
                            },
                            fontFamily = MonoFont,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (keepOriginalOverride) VoidBlack else Color.White,
                        )
                    }
                }

                // Role badge for dual-character videos
                if (isDualCharacter) {
                    val roleColor = when (selectedRole) {
                        "boy" -> SyncCyan
                        "girl" -> PulseCoral
                        else -> OriginalAmber
                    }
                    val roleLabel = when (selectedRole) {
                        "boy" -> "BOY VOICE"
                        "girl" -> "GIRL VOICE"
                        else -> "BOTH ROLES"
                    }
                    Surface(
                        color = Color.Black.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                            .border(1.dp, roleColor, RoundedCornerShape(999.dp)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = when (selectedRole) {
                                    "boy" -> Icons.Filled.Face
                                    "girl" -> Icons.Filled.Face3
                                    else -> Icons.Filled.People
                                },
                                contentDescription = null,
                                tint = roleColor,
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = roleLabel,
                                fontFamily = MonoFont,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = roleColor,
                            )
                        }
                    }
                }

                // Timecode badge
                Surface(
                    color = Color.Black.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(12.dp),
                ) {
                    Text(
                        text = "${formatTimecode(studioTimeMs)} / ${formatTimecode(video.durationMs)}",
                        fontFamily = MonoFont,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = SyncCyan,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }

                // 3-2-1 Countdown Overlay
                androidx.compose.animation.AnimatedVisibility(
                    visible = countdownValue > 0,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.Center),
                ) {
                    Box(
                        modifier = Modifier
                            .size(104.dp)
                            .clip(CircleShape)
                            .background(PulseCoral.copy(alpha = 0.92f))
                            .border(3.dp, Color.White, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "$countdownValue",
                            fontFamily = DisplayFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 52.sp,
                            color = Color.White,
                        )
                    }
                }
            }

            if (keepOriginalOverride) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(StudioSurface)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "ORIG MIX",
                        fontFamily = MonoFont,
                        fontSize = 11.sp,
                        color = OriginalAmber,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.width(12.dp))
                    Slider(
                        value = originalMixVolume,
                        onValueChange = { originalMixVolume = it },
                        valueRange = 0f..0.45f,
                        colors = SliderDefaults.colors(
                            thumbColor = OriginalAmber,
                            activeTrackColor = OriginalAmber,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${(originalMixVolume * 100).toInt()}%",
                        fontFamily = MonoFont,
                        fontSize = 11.sp,
                        color = StudioTextPrimary,
                    )
                }
            }

            if (isDualCharacter) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        Triple("boy", "Boy", SyncCyan),
                        Triple("girl", "Girl", PulseCoral),
                        Triple("both", "Both", OriginalAmber),
                    ).forEach { (roleKey, label, accent) ->
                        val active = selectedRole == roleKey
                        Surface(
                            color = if (active) accent.copy(alpha = 0.22f) else StudioSurface,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .border(
                                    width = if (active) 1.5.dp else 1.dp,
                                    color = if (active) accent else StudioOutline,
                                    shape = RoundedCornerShape(12.dp),
                                )
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !recState.isRecording) {
                                    selectedRole = roleKey
                                }
                                .testTag("studio_role_${roleKey}_chip"),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = when (roleKey) {
                                        "boy" -> Icons.Filled.Face
                                        "girl" -> Icons.Filled.Face3
                                        else -> Icons.Filled.People
                                    },
                                    contentDescription = "$label voice",
                                    tint = if (active) accent else StudioTextSecondary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = label,
                                    fontFamily = MonoFont,
                                    fontSize = 11.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    color = if (active) accent else StudioTextSecondary,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Multi-Track Sync Deck
            Surface(
                color = StudioSurface,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, StudioOutline, RoundedCornerShape(18.dp)),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    // Track 1: Original Audio (Stripped!)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "ORIG",
                            fontFamily = MonoFont,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (keepOriginalOverride) OriginalAmber else PulseCoral,
                            modifier = Modifier.width(42.dp),
                        )
                        if (keepOriginalOverride) {
                            WaveformBars(
                                peaks = List(28) { 0.35f },
                                activeColor = OriginalAmber.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(24.dp),
                            )
                        } else {
                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                StrippedTrackLine()
                                Text(
                                    text = "DELETED FOR SESSION",
                                    fontFamily = MonoFont,
                                    fontSize = 9.sp,
                                    color = PulseCoral,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .background(StudioSurface)
                                        .padding(horizontal = 6.dp),
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // Track 2: Live / Recorded Dub Waveform
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "MIC",
                            fontFamily = MonoFont,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = SyncCyan,
                            modifier = Modifier.width(42.dp),
                        )
                        val activePeaks = if (recState.isRecording) recState.waveformPeaks else recordedPeaks
                        WaveformBars(
                            peaks = activePeaks,
                            activeColor = SyncCyan,
                            inactiveColor = StudioOutline,
                            progress = if (isPreviewPlaying && video.durationMs > 0) {
                                (studioTimeMs.toFloat() / video.durationMs.toFloat()).coerceIn(0f, 1f)
                            } else 1f,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    // Live Mic dB Level Meter
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LevelMeterBar(
                            level = if (recState.isRecording && !recState.isPaused) recState.currentLevel else 0f,
                            modifier = Modifier
                                .weight(1f)
                                .height(8.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (recState.isRecording) {
                                String.format(Locale.US, "%+.0f dB", recState.currentDb)
                            } else {
                                "READY"
                            },
                            fontFamily = MonoFont,
                            fontSize = 10.sp,
                            color = if (recState.isRecording) PulseCoral else StudioTextSecondary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            if (permissionNotice != null) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    color = PulseCoralSoft,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = permissionNotice ?: "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = StudioTextPrimary,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            // Sync Offset & Trim Controls (shown once a take is recorded)
            if (recordedFilePath != null || recState.elapsedMs > 0L) {
                Spacer(Modifier.height(14.dp))
                Surface(
                    color = StudioSurface,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, StudioOutline, RoundedCornerShape(18.dp)),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "SYNC OFFSET",
                                fontFamily = MonoFont,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = StudioTextSecondary,
                            )
                            Text(
                                text = formatOffsetMs(audioOffsetMs),
                                fontFamily = MonoFont,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = SyncCyan,
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(
                                onClick = { audioOffsetMs = (audioOffsetMs - 50L).coerceAtLeast(-500L) },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(48.dp),
                            ) {
                                Text("-50ms", fontFamily = MonoFont, fontSize = 10.sp)
                            }
                            Slider(
                                value = audioOffsetMs.toFloat(),
                                onValueChange = { audioOffsetMs = it.toLong() },
                                valueRange = -500f..500f,
                                colors = SliderDefaults.colors(thumbColor = SyncCyan, activeTrackColor = SyncCyan),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 8.dp),
                            )
                            OutlinedButton(
                                onClick = { audioOffsetMs = (audioOffsetMs + 50L).coerceAtMost(500L) },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(48.dp),
                            ) {
                                Text("+50ms", fontFamily = MonoFont, fontSize = 10.sp)
                            }
                        }

                        if (recordedDurationMs > 1000L) {
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "TRIM START",
                                    fontFamily = MonoFont,
                                    fontSize = 10.sp,
                                    color = StudioTextSecondary,
                                )
                                Text(
                                    text = "${formatTimecode(trimStartMs)} → ${formatTimecode(trimEndMs)}",
                                    fontFamily = MonoFont,
                                    fontSize = 10.sp,
                                    color = StudioTextPrimary,
                                )
                            }
                            Slider(
                                value = trimStartMs.toFloat(),
                                onValueChange = { trimStartMs = it.toLong().coerceAtMost((trimEndMs - 500L).coerceAtLeast(0L)) },
                                valueRange = 0f..recordedDurationMs.toFloat(),
                                colors = SliderDefaults.colors(thumbColor = PulseCoral, activeTrackColor = PulseCoral),
                            )
                            Text(
                                text = "TRIM END",
                                fontFamily = MonoFont,
                                fontSize = 10.sp,
                                color = StudioTextSecondary,
                            )
                            Slider(
                                value = trimEndMs.toFloat(),
                                onValueChange = { trimEndMs = it.toLong().coerceAtLeast(trimStartMs + 500L) },
                                valueRange = 0f..recordedDurationMs.toFloat(),
                                colors = SliderDefaults.colors(thumbColor = PulseCoral, activeTrackColor = PulseCoral),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
        }

        // Bottom Studio Transport Bar
        Surface(
            color = StudioSurface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, StudioOutline),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                // Re-record / Reset
                IconButton(
                    onClick = {
                        audioEngine.stopAll()
                        isPreviewPlaying = false
                        recorder.discardAndReset()
                        recordedFilePath = null
                        recordedPeaks = emptyList()
                        recordedDurationMs = 0L
                        studioTimeMs = 0L
                        rewindTrigger++
                    },
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(StudioCardElevated)
                        .testTag("studio_rerecord_button"),
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Re-record", tint = StudioTextPrimary)
                }

                // Pause / Resume when actively recording
                if (recState.isRecording) {
                    IconButton(
                        onClick = {
                            if (recState.isPaused) recorder.resumeRecording()
                            else recorder.pauseRecording()
                        },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(StudioCardElevated)
                            .testTag("studio_pause_record_button"),
                    ) {
                        Icon(
                            imageVector = if (recState.isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                            contentDescription = if (recState.isPaused) "Resume recording" else "Pause recording",
                            tint = SyncCyan,
                        )
                    }
                } else {
                    // Preview Sync Play/Stop
                    IconButton(
                        onClick = {
                            val path = recordedFilePath
                            if (isPreviewPlaying) {
                                isPreviewPlaying = false
                                audioEngine.stopAll()
                            } else if (path != null && File(path).exists()) {
                                isPreviewPlaying = true
                                studioTimeMs = 0L
                                rewindTrigger++
                                scope.launch {
                                    if (audioOffsetMs > 0L) delay(audioOffsetMs)
                                    audioEngine.playAudioFile(
                                        path = path,
                                        startFromMs = trimStartMs,
                                        volume = 1.0f,
                                        looping = false,
                                        onCompletion = {
                                            isPreviewPlaying = false
                                            audioEngine.stopBackgroundMix()
                                        },
                                    )
                                    if (keepOriginalOverride && video.mediaSourceType == "sample") {
                                        audioEngine.playBackgroundMixLoop(scope, video.sampleAudioPreset, originalMixVolume * 0.25f)
                                    }
                                }
                            }
                        },
                        enabled = recordedFilePath != null,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (recordedFilePath != null) SyncCyan.copy(alpha = 0.2f) else StudioCardElevated)
                            .testTag("studio_preview_button"),
                    ) {
                        Icon(
                            imageVector = if (isPreviewPlaying) Icons.Filled.Stop else Icons.Filled.GraphicEq,
                            contentDescription = "Preview synced dub",
                            tint = if (recordedFilePath != null) SyncCyan else StudioTextSecondary,
                        )
                    }
                }

                // Primary Hero REC / STOP Trigger
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(PulseCoral)
                        .border(3.dp, Color.White, CircleShape)
                        .clickable {
                            if (recState.isRecording) {
                                val done = recorder.stopRecording()
                                audioEngine.stopAll()
                                recordedFilePath = done.outputFilePath
                                recordedDurationMs = done.elapsedMs.coerceAtLeast(1000L)
                                recordedPeaks = done.waveformPeaks
                                trimStartMs = 0L
                                trimEndMs = recordedDurationMs
                            } else {
                                if (hasMicPermission) {
                                    launchCountdownAndRecord()
                                } else {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        }
                        .testTag("studio_record_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (recState.isRecording) Icons.Filled.Stop else Icons.Filled.Mic,
                        contentDescription = if (recState.isRecording) "Stop recording" else "Start recording",
                        tint = Color.White,
                        modifier = Modifier.size(32.dp),
                    )
                }

                // Next / Publish Dub
                Button(
                    onClick = {
                        audioEngine.stopAll()
                        isPreviewPlaying = false
                        showPublishSheet = true
                    },
                    enabled = !recState.isRecording && recordedFilePath != null,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SyncCyan,
                        contentColor = VoidBlack,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("studio_next_button"),
                ) {
                    Text(
                        text = "Post",
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }

    if (showPublishSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var dubCaption by remember { mutableStateOf("My take on @${video.creatorHandle}'s clip!") }
        var dubTags by remember { mutableStateOf("${video.category}, ReVoice, Dub") }

        ModalBottomSheet(
            onDismissRequest = { showPublishSheet = false },
            sheetState = sheetState,
            containerColor = StudioSurface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Text(
                    text = "Post Dub Version",
                    style = MaterialTheme.typography.headlineMedium,
                    color = StudioTextPrimary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = buildString {
                        append("Linked to @${video.creatorHandle}'s base video • Offset ${formatOffsetMs(audioOffsetMs)}")
                        if (isDualCharacter) {
                            append(" • ")
                            append(
                                when (selectedRole) {
                                    "boy" -> "Boy Voice"
                                    "girl" -> "Girl Voice"
                                    else -> "Both Voices"
                                }
                            )
                        }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = SyncCyan,
                    fontFamily = MonoFont,
                )
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = dubCaption,
                    onValueChange = { if (it.length <= 280) dubCaption = it },
                    label = { Text("Caption") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = dubTags,
                    onValueChange = { dubTags = it },
                    label = { Text("Hashtags (comma separated)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = {
                        val path = recordedFilePath ?: return@Button
                        val tagsList = dubTags.split(",").map { it.trim().removePrefix("#") }.filter { it.isNotBlank() }
                        showPublishSheet = false
                        onPublishDub(
                            dubCaption,
                            tagsList,
                            "local_m4a",
                            path,
                            audioOffsetMs,
                            trimStartMs,
                            trimEndMs.coerceAtLeast(trimStartMs + 500L),
                            recordedDurationMs.coerceAtLeast(500L),
                            !keepOriginalOverride,
                            if (keepOriginalOverride) originalMixVolume.toDouble() else 0.0,
                            recordedPeaks,
                            selectedRole,
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PulseCoral, contentColor = Color.White),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("publish_dub_button"),
                ) {
                    Text("Publish Re-Voice", fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
