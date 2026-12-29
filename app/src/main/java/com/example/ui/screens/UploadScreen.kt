package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DUB_CATEGORIES
import com.example.data.VideoClip
import com.example.data.formatTimecode
import com.example.ui.ReVoiceViewModel
import com.example.ui.components.VideoSurface
import com.example.ui.theme.MonoFont
import com.example.ui.theme.OriginalAmber
import com.example.ui.theme.PulseCoral
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceVariant
import com.example.ui.theme.StudioTextPrimary
import com.example.ui.theme.StudioTextSecondary
import com.example.ui.theme.SyncCyan
import com.example.ui.theme.VoidBlack
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class PickedVideoInfo(
    val uriString: String,
    val filePath: String,
    val thumbnailUri: String?,
    val thumbnailPath: String?,
    val durationMs: Long,
    val extension: String,
    val resolution: String,
    val sizeLabel: String,
    val suggestedTitle: String,
)

private fun deleteFileQuietly(path: String?) {
    if (path.isNullOrBlank()) return
    try {
        File(path).delete()
    } catch (_: Exception) {
    }
}

private fun importVideoToInternalStorage(context: Context, uri: Uri): Result<PickedVideoInfo> {
    return try {
        var displayName: String? = null
        try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) displayName = cursor.getString(idx)
                }
            }
        } catch (_: Exception) {
        }

        val mimeType = try {
            context.contentResolver.getType(uri)
        } catch (_: Exception) {
            null
        }
        val nameExt = displayName?.substringAfterLast('.', "")?.lowercase()?.takeIf { it.matches(Regex("^[a-z0-9]{2,5}$")) }
        val mimeExt = mimeType?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }?.lowercase()
        val ext = (nameExt ?: mimeExt ?: "mp4").ifBlank { "mp4" }

        val uploadsDir = File(context.filesDir, "uploads").apply { mkdirs() }
        val stamp = System.currentTimeMillis()
        val destFile = File(uploadsDir, "upload_${stamp}.$ext")

        val input = context.contentResolver.openInputStream(uri)
            ?: return Result.failure(IllegalStateException("Could not open selected video."))
        input.use { inStream ->
            destFile.outputStream().use { outStream ->
                val buffer = ByteArray(64 * 1024)
                var read: Int
                while (inStream.read(buffer).also { read = it } != -1) {
                    outStream.write(buffer, 0, read)
                }
            }
        }

        if (destFile.length() == 0L) {
            destFile.delete()
            return Result.failure(IllegalStateException("Selected video file is empty."))
        }

        val sizeMb = destFile.length() / (1024.0 * 1024.0)
        val sizeLabel = if (sizeMb >= 1.0) String.format(java.util.Locale.US, "%.1f MB", sizeMb)
        else "${(destFile.length() / 1024L).coerceAtLeast(1L)} KB"

        var durMs = 15_000L
        var width = 0
        var height = 0
        var thumbUri: String? = null
        var thumbPath: String? = null

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(destFile.absolutePath)
            val extractedDur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            if (extractedDur != null && extractedDur >= 500L) {
                durMs = extractedDur
            }
            val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (rotation == 90 || rotation == 270) {
                width = rawH
                height = rawW
            } else {
                width = rawW
                height = rawH
            }

            val frameTimeUs = (durMs / 4L).coerceIn(0L, 5_000L) * 1000L
            val rawBitmap = retriever.getFrameAtTime(frameTimeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.getFrameAtTime(0L)
            if (rawBitmap != null) {
                val maxEdge = 720f
                val scale = minOf(1f, maxEdge / maxOf(rawBitmap.width, rawBitmap.height).toFloat())
                val finalBmp = if (scale < 0.99f) {
                    val matrix = Matrix().apply { postScale(scale, scale) }
                    Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true).also {
                        if (it !== rawBitmap) rawBitmap.recycle()
                    }
                } else {
                    rawBitmap
                }
                val thumbFile = File(uploadsDir, "thumb_${stamp}.jpg")
                thumbFile.outputStream().use { out ->
                    finalBmp.compress(Bitmap.CompressFormat.JPEG, 82, out)
                }
                finalBmp.recycle()
                thumbPath = thumbFile.absolutePath
                thumbUri = Uri.fromFile(thumbFile).toString()
            }
        } catch (_: Exception) {
            // Keep imported file even for unusual containers/codecs so MediaPlayer can still attempt playback
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }

        val resolution = if (width > 0 && height > 0) "${width}x${height}" else ""
        val cleanedName = displayName
            ?.substringBeforeLast('.')
            ?.replace(Regex("[_-]+"), " ")
            ?.trim()
            ?.take(60)
            .orEmpty()

        Result.success(
            PickedVideoInfo(
                uriString = Uri.fromFile(destFile).toString(),
                filePath = destFile.absolutePath,
                thumbnailUri = thumbUri,
                thumbnailPath = thumbPath,
                durationMs = durMs,
                extension = ext.uppercase(),
                resolution = resolution,
                sizeLabel = sizeLabel,
                suggestedTitle = cleanedName,
            )
        )
    } catch (e: Exception) {
        Result.failure(e)
    }
}

@Composable
fun UploadScreen(
    viewModel: ReVoiceViewModel,
) {
    UploadContent(
        isGuestMode = false,
        onPublishVideo = { title, caption, category, hashtags, mediaSourceType, mediaKey, durationMs, hasOriginalAudio, sampleAudioPreset, characterCount, characterLabels, _ ->
            viewModel.publishVideo(
                title = title,
                caption = caption,
                category = category,
                hashtags = hashtags,
                mediaSourceType = mediaSourceType,
                mediaKey = mediaKey,
                durationMs = durationMs,
                hasOriginalAudio = hasOriginalAudio,
                sampleAudioPreset = sampleAudioPreset,
                characterCount = characterCount,
                characterLabels = characterLabels,
            )
        },
    )
}

@Composable
fun UploadContent(
    isGuestMode: Boolean = false,
    onPublishVideo: (
        title: String,
        caption: String,
        category: String,
        hashtags: List<String>,
        mediaSourceType: String,
        mediaKey: String,
        durationMs: Long,
        hasOriginalAudio: Boolean,
        sampleAudioPreset: String,
        characterCount: Long,
        characterLabels: List<String>,
        thumbnailUri: String?,
    ) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var pickedVideo by remember { mutableStateOf<PickedVideoInfo?>(null) }
    var isCopyingVideo by remember { mutableStateOf(false) }
    var copyError by remember { mutableStateOf<String?>(null) }
    var title by remember { mutableStateOf("") }
    var caption by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Funny") }
    var hashtags by remember { mutableStateOf("ReVoice, Funny") }
    var publishAsCleanTemplate by remember { mutableStateOf(false) }
    var selectedSampleFallback by remember { mutableStateOf("drama_chai") }
    var characterCount by remember { mutableLongStateOf(1L) }

    fun handlePickedUri(uri: Uri?) {
        if (uri == null) return
        copyError = null
        isCopyingVideo = true
        val prevVideo = pickedVideo
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                importVideoToInternalStorage(context, uri)
            }
            isCopyingVideo = false
            result.onSuccess { info ->
                deleteFileQuietly(prevVideo?.filePath)
                deleteFileQuietly(prevVideo?.thumbnailPath)
                pickedVideo = info
                if (title.isBlank() && info.suggestedTitle.isNotBlank()) {
                    title = info.suggestedTitle
                }
            }.onFailure { err ->
                copyError = err.message ?: "Failed to load selected video."
            }
        }
    }

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> handlePickedUri(uri) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> handlePickedUri(uri) }

    val previewVideo = remember(pickedVideo, publishAsCleanTemplate, selectedSampleFallback, title) {
        val pv = pickedVideo
        VideoClip(
            id = "preview",
            title = title.ifBlank { "Preview Clip" },
            mediaSourceType = if (pv != null) "local_uri" else "sample",
            mediaKey = pv?.uriString ?: selectedSampleFallback,
            durationMs = pv?.durationMs ?: 15_000L,
            hasOriginalAudio = !publishAsCleanTemplate,
            thumbnailUri = pv?.thumbnailUri,
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .windowInsetsPadding(WindowInsets.statusBars)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        Text(
            text = "Upload Video",
            style = MaterialTheme.typography.headlineLarge,
            color = StudioTextPrimary,
        )
        Text(
            text = if (isGuestMode) {
                "Pick a video from your gallery to add straight to your local feed & dub studio."
            } else {
                "Upload a video with original audio or publish a clean silent template for others to dub."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = StudioTextSecondary,
        )

        Spacer(Modifier.height(16.dp))

        // Video Picker / Preview Area
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(StudioSurface)
                .border(1.dp, if (pickedVideo != null) SyncCyan else StudioOutline, RoundedCornerShape(20.dp))
                .clickable(enabled = !isCopyingVideo) {
                    galleryPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                    )
                }
                .testTag("pick_video_button"),
            contentAlignment = Alignment.Center,
        ) {
            val activePicked = pickedVideo
            when {
                isCopyingVideo -> {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = SyncCyan, modifier = Modifier.size(36.dp))
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Preparing video for feed playback...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = StudioTextPrimary,
                        )
                    }
                }
                activePicked != null -> {
                    VideoSurface(
                        video = previewVideo,
                        isPlaying = true,
                        originalVolume = if (publishAsCleanTemplate) 0f else 0.7f,
                    )
                    IconButton(
                        onClick = {
                            deleteFileQuietly(activePicked.filePath)
                            deleteFileQuietly(activePicked.thumbnailPath)
                            pickedVideo = null
                        },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.65f))
                            .testTag("clear_picked_video_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Remove video",
                            tint = Color.White,
                        )
                    }
                    Surface(
                        color = Color.Black.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(12.dp),
                    ) {
                        val metaParts = buildList {
                            add(activePicked.extension)
                            if (activePicked.resolution.isNotBlank()) add(activePicked.resolution)
                            add(formatTimecode(activePicked.durationMs))
                            add(activePicked.sizeLabel)
                        }.joinToString(" • ")
                        Text(
                            text = metaParts,
                            fontFamily = MonoFont,
                            fontSize = 10.sp,
                            color = SyncCyan,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
                else -> {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Filled.CloudUpload,
                            contentDescription = "Select video",
                            tint = SyncCyan,
                            modifier = Modifier.size(44.dp),
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Select Any Video",
                            style = MaterialTheme.typography.titleMedium,
                            color = StudioTextPrimary,
                        )
                        Text(
                            text = "MP4, MOV, MKV, WEBM, 3GP, AVI • Any length",
                            style = MaterialTheme.typography.bodyMedium,
                            color = StudioTextSecondary,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                color = StudioSurfaceVariant,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .border(1.dp, SyncCyan.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = !isCopyingVideo) {
                        galleryPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    }
                    .testTag("pick_gallery_button"),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.VideoLibrary, contentDescription = null, tint = SyncCyan, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Gallery", fontWeight = FontWeight.Bold, color = StudioTextPrimary)
                }
            }

            Surface(
                color = StudioSurfaceVariant,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .border(1.dp, PulseCoral.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = !isCopyingVideo) {
                        filePicker.launch(arrayOf("video/*"))
                    }
                    .testTag("pick_files_button"),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = PulseCoral, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Files / All", fontWeight = FontWeight.Bold, color = StudioTextPrimary)
                }
            }
        }

        if (copyError != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = copyError.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = PulseCoral,
            )
        }

        if (pickedVideo == null) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Or start from a sample 15s live video:",
                style = MaterialTheme.typography.labelLarge,
                color = StudioTextSecondary,
            )
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(
                    listOf(
                        "drama_chai" to "Street",
                        "drama_haveli" to "Parotha",
                        "drama_mehndi" to "Cat",
                        "drama_rain" to "Chai",
                    )
                ) { (key, label) ->
                    val selected = selectedSampleFallback == key
                    Surface(
                        color = if (selected) SyncCyan.copy(alpha = 0.2f) else StudioSurfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .border(1.dp, if (selected) SyncCyan else StudioOutline, RoundedCornerShape(10.dp))
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { selectedSampleFallback = key },
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) SyncCyan else StudioTextPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Clean Template vs Original Audio Card
        Surface(
            color = StudioSurface,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, if (publishAsCleanTemplate) SyncCyan.copy(alpha = 0.6f) else OriginalAmber.copy(alpha = 0.6f), RoundedCornerShape(16.dp)),
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (publishAsCleanTemplate) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                    contentDescription = null,
                    tint = if (publishAsCleanTemplate) SyncCyan else OriginalAmber,
                    modifier = Modifier.size(26.dp),
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (publishAsCleanTemplate) "Clean Dubbing Template" else "Keep Original Audio",
                        style = MaterialTheme.typography.titleMedium,
                        color = StudioTextPrimary,
                    )
                    Text(
                        text = if (publishAsCleanTemplate) "Audio stripped so others can dub immediately." else "Plays original sound in feed; dubbing still strips it.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = StudioTextSecondary,
                    )
                }
                Switch(
                    checked = publishAsCleanTemplate,
                    onCheckedChange = { publishAsCleanTemplate = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = VoidBlack,
                        checkedTrackColor = SyncCyan,
                        uncheckedThumbColor = VoidBlack,
                        uncheckedTrackColor = OriginalAmber,
                    ),
                    modifier = Modifier.testTag("clean_template_toggle"),
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // Characters in Video Selector (Single vs Two Characters Boy / Girl)
        Surface(
            color = StudioSurface,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, StudioOutline, RoundedCornerShape(16.dp)),
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "Characters in Video",
                    style = MaterialTheme.typography.titleMedium,
                    color = StudioTextPrimary,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (characterCount == 1L) {
                        "Shows a single Dub button."
                    } else {
                        "Shows Boy Voice / Girl Voice dub options."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = StudioTextSecondary,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val isSingle = characterCount == 1L
                    Surface(
                        color = if (isSingle) SyncCyan.copy(alpha = 0.2f) else StudioSurfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .border(
                                width = if (isSingle) 1.5.dp else 1.dp,
                                color = if (isSingle) SyncCyan else StudioOutline,
                                shape = RoundedCornerShape(12.dp),
                            )
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { characterCount = 1L }
                            .testTag("upload_character_single"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Person,
                                contentDescription = null,
                                tint = if (isSingle) SyncCyan else StudioTextSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Single",
                                fontWeight = FontWeight.Bold,
                                color = if (isSingle) SyncCyan else StudioTextPrimary,
                            )
                        }
                    }

                    val isDual = characterCount == 2L
                    Surface(
                        color = if (isDual) PulseCoral.copy(alpha = 0.2f) else StudioSurfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .border(
                                width = if (isDual) 1.5.dp else 1.dp,
                                color = if (isDual) PulseCoral else StudioOutline,
                                shape = RoundedCornerShape(12.dp),
                            )
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { characterCount = 2L }
                            .testTag("upload_character_dual"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.People,
                                contentDescription = null,
                                tint = if (isDual) PulseCoral else StudioTextSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "2 (Boy/Girl)",
                                fontWeight = FontWeight.Bold,
                                color = if (isDual) PulseCoral else StudioTextPrimary,
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        OutlinedTextField(
            value = title,
            onValueChange = { if (it.length <= 80) title = it },
            label = { Text("Clip Title") },
            placeholder = { Text("e.g. Dramatic Chai Scene") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = caption,
            onValueChange = { if (it.length <= 280) caption = it },
            label = { Text("Caption & Dub Prompt") },
            placeholder = { Text("Tell creators what kind of voiceover fits best...") },
            maxLines = 3,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        Text("Category", style = MaterialTheme.typography.labelLarge, color = StudioTextSecondary)
        Spacer(Modifier.height(6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(DUB_CATEGORIES) { cat ->
                val selected = selectedCategory == cat
                Surface(
                    color = if (selected) PulseCoral else StudioSurfaceVariant,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { selectedCategory = cat },
                ) {
                    Text(
                        text = "#$cat",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = hashtags,
            onValueChange = { hashtags = it },
            label = { Text("Hashtags (comma separated)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(20.dp))

        Button(
            onClick = {
                val safeTitle = title.ifBlank { "Untitled Dub Clip" }
                val tags = hashtags.split(",").map { it.trim().removePrefix("#") }.filter { it.isNotBlank() }
                val preset = when (selectedCategory) {
                    "Roast" -> "kitchen_beat"
                    "Poetry" -> "rain_lofi"
                    "Pranks" -> "prank_sting"
                    else -> "comedy_bounce"
                }
                val pv = pickedVideo
                onPublishVideo(
                    safeTitle,
                    caption.ifBlank { "Tap Dub This and add your own voice!" },
                    selectedCategory,
                    tags.ifEmpty { listOf(selectedCategory, "ReVoice") },
                    if (pv != null) "local_uri" else "sample",
                    pv?.uriString ?: selectedSampleFallback,
                    pv?.durationMs ?: 15_000L,
                    !publishAsCleanTemplate,
                    if (publishAsCleanTemplate) "none" else preset,
                    characterCount,
                    if (characterCount == 2L) listOf("Boy", "Girl") else listOf("Main"),
                    pv?.thumbnailUri,
                )
                title = ""
                caption = ""
                pickedVideo = null
                characterCount = 1L
            },
            enabled = !isCopyingVideo,
            colors = ButtonDefaults.buttonColors(containerColor = PulseCoral, contentColor = Color.White),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("publish_video_button"),
        ) {
            Text(
                text = if (publishAsCleanTemplate) "Publish Clean Template" else "Upload to Feed",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
            )
        }

        Spacer(Modifier.height(24.dp))
    }
}
