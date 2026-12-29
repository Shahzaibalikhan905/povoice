package com.example.ui.sheets

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.AudioPlaybackEngine
import com.example.audio.VoiceRecorderManager
import com.example.data.ActiveTrack
import com.example.data.CommentEntry
import com.example.data.DubEntry
import com.example.data.REPORT_REASONS
import com.example.data.VideoClip
import com.example.data.buildFfmpegMuxCommand
import com.example.data.formatCount
import com.example.data.formatOffsetMs
import com.example.data.formatTimecode
import com.example.ui.components.AvatarBadge
import com.example.ui.components.LevelMeterBar
import com.example.ui.components.WaveformBars
import com.example.ui.theme.DisplayFont
import com.example.ui.theme.MonoFont
import com.example.ui.theme.OriginalAmber
import com.example.ui.theme.PulseCoral
import com.example.ui.theme.StudioCardElevated
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceVariant
import com.example.ui.theme.StudioTextPrimary
import com.example.ui.theme.StudioTextSecondary
import com.example.ui.theme.SyncCyan
import com.example.ui.theme.VoidBlack
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VersionsSheet(
    video: VideoClip,
    dubs: List<DubEntry>,
    activeTrack: ActiveTrack,
    userLikes: Set<String>,
    onSelectTrack: (ActiveTrack) -> Unit,
    onLikeDub: (DubEntry) -> Unit,
    onReVoice: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = StudioSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Voice Versions",
                        style = MaterialTheme.typography.headlineMedium,
                        color = StudioTextPrimary,
                    )
                    Text(
                        text = "Ranked by likes • Base clip stored once",
                        style = MaterialTheme.typography.bodyMedium,
                        color = StudioTextSecondary,
                    )
                }
                Button(
                    onClick = {
                        onDismiss()
                        onReVoice()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PulseCoral, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Dub")
                }
            }

            Spacer(Modifier.height(14.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Original Track Row
                item {
                    val isSelected = activeTrack is ActiveTrack.Original
                    Surface(
                        color = if (isSelected) OriginalAmber.copy(alpha = 0.14f) else StudioSurfaceVariant,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                if (isSelected) OriginalAmber else StudioOutline,
                                RoundedCornerShape(16.dp),
                            )
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                onSelectTrack(ActiveTrack.Original)
                                onDismiss()
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(OriginalAmber.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Filled.MusicNote, contentDescription = null, tint = OriginalAmber)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (video.hasOriginalAudio) "Original Audio" else "Silent Base Template",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = OriginalAmber,
                                )
                                Text(
                                    text = "@${video.creatorHandle} • ${formatCount(video.likesCount)} likes",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = StudioTextSecondary,
                                )
                            }
                            if (isSelected) {
                                Text(
                                    text = "PLAYING",
                                    fontFamily = MonoFont,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = OriginalAmber,
                                )
                            }
                        }
                    }
                }

                // Community Dubs ranked by likes
                itemsIndexed(dubs, key = { _, d -> d.id }) { idx, dub ->
                    val isSelected = (activeTrack as? ActiveTrack.Dub)?.dub?.id == dub.id
                    val isLiked = userLikes.contains("dub_${dub.id}")
                    Surface(
                        color = if (isSelected) SyncCyan.copy(alpha = 0.14f) else StudioSurfaceVariant,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                if (isSelected) SyncCyan else StudioOutline,
                                RoundedCornerShape(16.dp),
                            )
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                onSelectTrack(ActiveTrack.Dub(dub))
                                onDismiss()
                            },
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "#${idx + 1}",
                                    fontFamily = MonoFont,
                                    fontWeight = FontWeight.Bold,
                                    color = SyncCyan,
                                    fontSize = 13.sp,
                                    modifier = Modifier.width(28.dp),
                                )
                                AvatarBadge(
                                    handle = dub.creatorHandle,
                                    colorHex = dub.creatorAvatarColorHex,
                                    size = 34.dp,
                                    borderWidth = 1.dp,
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "@${dub.creatorHandle}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = StudioTextPrimary,
                                        )
                                        if (dub.characterRole in listOf("boy", "girl", "both")) {
                                            Spacer(Modifier.width(6.dp))
                                            val roleColor = when (dub.characterRole) {
                                                "boy" -> SyncCyan
                                                "girl" -> PulseCoral
                                                else -> OriginalAmber
                                            }
                                            Surface(
                                                color = roleColor.copy(alpha = 0.2f),
                                                shape = RoundedCornerShape(6.dp),
                                                modifier = Modifier.border(
                                                    1.dp,
                                                    roleColor.copy(alpha = 0.7f),
                                                    RoundedCornerShape(6.dp),
                                                ),
                                            ) {
                                                Text(
                                                    text = dub.characterRole.uppercase(),
                                                    fontFamily = MonoFont,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = roleColor,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = "${formatOffsetMs(dub.audioOffsetMs)} • ${if (dub.originalAudioRemoved) "Orig deleted" else "Mixed"}",
                                        fontFamily = MonoFont,
                                        fontSize = 10.sp,
                                        color = StudioTextSecondary,
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { onLikeDub(dub) }) {
                                        Icon(
                                            imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                            contentDescription = "Like version",
                                            tint = if (isLiked) PulseCoral else StudioTextSecondary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                    Text(
                                        text = formatCount(dub.likesCount),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = StudioTextPrimary,
                                    )
                                }
                            }
                            if (dub.caption.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = dub.caption,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = StudioTextPrimary.copy(alpha = 0.9f),
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            WaveformBars(
                                peaks = dub.waveformPeaks.map { it.toFloat() },
                                activeColor = if (isSelected) SyncCyan else SyncCyan.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(26.dp),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentsSheet(
    video: VideoClip,
    activeTrack: ActiveTrack,
    comments: List<CommentEntry>,
    onPostComment: (commentType: String, text: String, voiceUri: String?, voiceDurationMs: Long) -> Unit,
    onReportComment: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val recorder = remember(context) { VoiceRecorderManager(context) }
    val commentAudioEngine = remember { AudioPlaybackEngine() }
    val recState by recorder.state.collectAsStateWithLifecycle()

    var draftText by remember { mutableStateOf("") }
    var playingCommentId by remember { mutableStateOf<String?>(null) }

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) recorder.startRecording(scope, subDir = "voice_comments")
    }

    DisposableEffect(Unit) {
        onDispose {
            recorder.release()
            commentAudioEngine.stopAll()
        }
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = StudioSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 8.dp),
        ) {
            Text(
                text = "Comments (${comments.size})",
                style = MaterialTheme.typography.headlineMedium,
                color = StudioTextPrimary,
            )
            Text(
                text = when (activeTrack) {
                    is ActiveTrack.Original -> "On original clip by @${video.creatorHandle}"
                    is ActiveTrack.Dub -> "On @${activeTrack.dub.creatorHandle}'s dub"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = StudioTextSecondary,
            )

            Spacer(Modifier.height(12.dp))

            if (comments.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Drop a text reply or record a quick voice comment!",
                        color = StudioTextSecondary,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(comments, key = { it.id }) { comment ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(StudioSurfaceVariant)
                                .padding(12.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            AvatarBadge(
                                handle = comment.authorHandle,
                                colorHex = comment.authorAvatarColorHex,
                                size = 34.dp,
                                borderWidth = 1.dp,
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "@${comment.authorHandle}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = SyncCyan,
                                )
                                if (comment.commentType == "voice") {
                                    Spacer(Modifier.height(4.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(StudioCardElevated)
                                            .clickable {
                                                val uri = comment.voiceAudioUri
                                                if (playingCommentId == comment.id) {
                                                    commentAudioEngine.stopAll()
                                                    playingCommentId = null
                                                } else if (!uri.isNullOrBlank() && File(uri).exists()) {
                                                    playingCommentId = comment.id
                                                    commentAudioEngine.playAudioFile(uri) {
                                                        playingCommentId = null
                                                    }
                                                }
                                            }
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (playingCommentId == comment.id) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                            contentDescription = "Play voice comment",
                                            tint = PulseCoral,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Icon(
                                            imageVector = Icons.Filled.GraphicEq,
                                            contentDescription = null,
                                            tint = SyncCyan,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = formatTimecode(comment.voiceDurationMs),
                                            fontFamily = MonoFont,
                                            fontSize = 11.sp,
                                            color = StudioTextPrimary,
                                        )
                                    }
                                } else {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = comment.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = StudioTextPrimary,
                                    )
                                }
                            }
                            IconButton(onClick = { onReportComment(comment.id) }) {
                                Icon(
                                    imageVector = Icons.Filled.Flag,
                                    contentDescription = "Report comment",
                                    tint = StudioTextSecondary.copy(alpha = 0.6f),
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            if (recState.isRecording) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(PulseCoral.copy(alpha = 0.16f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "REC ${formatTimecode(recState.elapsedMs)}",
                        fontFamily = MonoFont,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = PulseCoral,
                    )
                    Spacer(Modifier.width(10.dp))
                    LevelMeterBar(
                        level = recState.currentLevel,
                        modifier = Modifier
                            .weight(1f)
                            .height(8.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Button(
                        onClick = {
                            val finished = recorder.stopRecording()
                            val path = finished.outputFilePath
                            if (path != null) {
                                onPostComment("voice", "Voice comment", path, finished.elapsedMs.coerceAtLeast(500L))
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PulseCoral, contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text("Send")
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                                PackageManager.PERMISSION_GRANTED
                            if (granted) recorder.startRecording(scope, subDir = "voice_comments")
                            else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(StudioCardElevated)
                            .testTag("record_voice_comment_button"),
                    ) {
                        Icon(Icons.Filled.Mic, contentDescription = "Record voice comment", tint = PulseCoral)
                    }
                    Spacer(Modifier.width(8.dp))
                    OutlinedTextField(
                        value = draftText,
                        onValueChange = { if (it.length <= 400) draftText = it },
                        placeholder = { Text("Add a comment...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(6.dp))
                    IconButton(
                        onClick = {
                            if (draftText.isNotBlank()) {
                                onPostComment("text", draftText, null, 0L)
                                draftText = ""
                            }
                        },
                        enabled = draftText.isNotBlank(),
                        modifier = Modifier.testTag("send_comment_button"),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send comment",
                            tint = if (draftText.isNotBlank()) SyncCyan else StudioTextSecondary,
                        )
                    }
                }
            }
            Spacer(Modifier.height(22.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportShareSheet(
    video: VideoClip,
    dub: DubEntry?,
    onCopied: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val ffmpegCmd = remember(video, dub) { buildFfmpegMuxCommand(video, dub) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = StudioSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
        ) {
            Text(
                text = "Share & Flattened Export",
                style = MaterialTheme.typography.headlineMedium,
                color = StudioTextPrimary,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "ReVoice stores the base video once and syncs each voiceover as a lightweight .m4a file via video_id + audio_offset_ms. Use the FFmpeg spec below when flattening a video for external sharing.",
                style = MaterialTheme.typography.bodyMedium,
                color = StudioTextSecondary,
            )

            Spacer(Modifier.height(14.dp))

            Surface(
                color = VoidBlack,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, StudioOutline, RoundedCornerShape(14.dp)),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "SERVER-SIDE MUX COMMAND",
                        fontFamily = MonoFont,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = SyncCyan,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = ffmpegCmd,
                        fontFamily = MonoFont,
                        fontSize = 11.sp,
                        color = StudioTextPrimary,
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cb.setPrimaryClip(ClipData.newPlainText("FFmpeg command", ffmpegCmd))
                        onCopied("FFmpeg mux command copied")
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy Spec")
                }

                Button(
                    onClick = {
                        val shareText = if (dub != null) {
                            "Check out @${dub.creatorHandle}'s ReVoice dub on \"${video.title}\" (offset ${formatOffsetMs(dub.audioOffsetMs)})!\n\n$ffmpegCmd"
                        } else {
                            "Re-voice \"${video.title}\" by @${video.creatorHandle} on ReVoice!"
                        }
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }
                        context.startActivity(Intent.createChooser(intent, "Share ReVoice clip"))
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PulseCoral, contentColor = Color.White),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share Link", fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun ReportDialog(
    targetType: String,
    onSubmit: (reason: String, details: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedReason by remember { mutableStateOf(REPORT_REASONS.first()) }
    var details by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioSurface,
        title = {
            Text(
                text = "Report ${targetType.replaceFirstChar { it.uppercase() }}",
                fontFamily = DisplayFont,
                color = StudioTextPrimary,
            )
        },
        text = {
            Column {
                REPORT_REASONS.forEach { reason ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { selectedReason = reason }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = selectedReason == reason,
                            onClick = { selectedReason = reason },
                        )
                        Text(reason, color = StudioTextPrimary, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = details,
                    onValueChange = { if (it.length <= 500) details = it },
                    label = { Text("Optional details") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmit(selectedReason, details)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = PulseCoral, contentColor = Color.White),
            ) {
                Text("Submit Report")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = StudioTextSecondary)
            }
        },
    )
}
