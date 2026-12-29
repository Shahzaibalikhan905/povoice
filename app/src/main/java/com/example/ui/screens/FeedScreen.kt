package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.audio.AudioPlaybackEngine
import com.example.data.ActiveTrack
import com.example.data.DUB_CATEGORIES
import com.example.data.DubEntry
import com.example.data.UiState
import com.example.data.VideoClip
import com.example.data.formatCount
import com.example.data.formatOffsetMs
import com.example.data.formatTimecode
import com.example.data.resolveSampleVideoRes
import com.example.ui.ReVoiceViewModel
import com.example.ui.components.AvatarBadge
import com.example.ui.components.VideoSurface
import com.example.ui.theme.DisplayFont
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.MonoFont
import com.example.ui.theme.OriginalAmber
import com.example.ui.theme.PulseCoral
import com.example.ui.theme.StudioTextPrimary
import com.example.ui.theme.StudioTextSecondary
import com.example.ui.theme.SyncCyan
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.io.File

@Composable
fun FeedScreen(
    viewModel: ReVoiceViewModel,
    audioEngine: AudioPlaybackEngine,
    onPickDubCharacter: (VideoClip) -> Unit,
    onOpenVersions: (VideoClip) -> Unit,
    onOpenComments: (VideoClip, ActiveTrack) -> Unit,
    onOpenExport: (VideoClip, DubEntry?) -> Unit,
    onOpenReport: (String, String) -> Unit,
    isFeedActive: Boolean,
) {
    val videosState by viewModel.videosState.collectAsStateWithLifecycle()
    val filteredVideos by viewModel.filteredVideos.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val isMuted by viewModel.isMuted.collectAsStateWithLifecycle()
    val activeTracks by viewModel.activeTracks.collectAsStateWithLifecycle()
    val dubsByVideo by viewModel.dubsByVideo.collectAsStateWithLifecycle()
    val userLikes by viewModel.userLikes.collectAsStateWithLifecycle()
    val userBookmarks by viewModel.userBookmarks.collectAsStateWithLifecycle()
    val userFollowing by viewModel.userFollowing.collectAsStateWithLifecycle()
    val focusedVideoId by viewModel.focusedVideoId.collectAsStateWithLifecycle()

    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(pageCount = { filteredVideos.size.coerceAtLeast(1) })
    var isPaused by remember { mutableStateOf(false) }
    var elapsedMs by remember { mutableLongStateOf(0L) }

    // Scroll to jumped video if coming from Discover / Profile / Publish
    LaunchedEffect(focusedVideoId, filteredVideos) {
        val targetId = focusedVideoId ?: return@LaunchedEffect
        val idx = filteredVideos.indexOfFirst { it.id == targetId }
        if (idx >= 0) {
            pagerState.scrollToPage(idx)
            isPaused = false
            elapsedMs = 0L
            viewModel.consumeFocusedVideoId()
        }
    }

    val currentVideo = filteredVideos.getOrNull(pagerState.currentPage)
    val currentTrack: ActiveTrack = currentVideo?.let { activeTracks[it.id] ?: ActiveTrack.Original } ?: ActiveTrack.Original

    // Audio playback sync tied directly to active page, track, pause state, mute toggle & studio state
    LaunchedEffect(currentVideo?.id, currentTrack, isPaused, isMuted, isFeedActive) {
        audioEngine.stopAll()
        elapsedMs = 0L
        if (!isFeedActive || isPaused || currentVideo == null) return@LaunchedEffect

        if (!isMuted) {
            when (currentTrack) {
                is ActiveTrack.Original -> {
                    val hasRealMp4 = currentVideo.mediaSourceType == "sample" &&
                        resolveSampleVideoRes(currentVideo.mediaKey) != null
                    if (currentVideo.mediaSourceType == "sample" && currentVideo.hasOriginalAudio && !hasRealMp4) {
                        audioEngine.playSynthLoop(
                            scope = scope,
                            preset = currentVideo.sampleAudioPreset,
                            volume = 0.48f,
                            isDubVoice = false,
                        )
                    }
                }
                is ActiveTrack.Dub -> {
                    val dub = currentTrack.dub
                    val offsetDelay = dub.audioOffsetMs.coerceAtLeast(0L)
                    if (offsetDelay > 0L) delay(offsetDelay)
                    val isRealFile = dub.audioSourceType == "local_m4a" && File(dub.audioUri).exists()
                    if (isRealFile) {
                        audioEngine.playAudioFile(
                            path = dub.audioUri,
                            startFromMs = dub.trimStartMs,
                            volume = 1.0f,
                            looping = true,
                        )
                    } else {
                        audioEngine.playSynthLoop(
                            scope = scope,
                            preset = dub.audioUri.ifBlank { currentVideo.sampleAudioPreset },
                            volume = 0.52f,
                            isDubVoice = true,
                        )
                    }
                    // Only mix synth original bed when clip has no real MP4 file
                    val hasRealMp4 = currentVideo.mediaSourceType == "sample" &&
                        resolveSampleVideoRes(currentVideo.mediaKey) != null
                    if (!dub.originalAudioRemoved && dub.originalMixVolume > 0.01 &&
                        currentVideo.mediaSourceType == "sample" && !hasRealMp4
                    ) {
                        audioEngine.playBackgroundMixLoop(
                            scope = scope,
                            preset = currentVideo.sampleAudioPreset,
                            volume = (dub.originalMixVolume * 0.35).toFloat(),
                        )
                    }
                }
            }
        }
    }

    // Smooth timecode progress clock for active feed clip
    LaunchedEffect(currentVideo?.id, isPaused, isFeedActive) {
        val duration = currentVideo?.durationMs?.coerceAtLeast(1000L) ?: return@LaunchedEffect
        if (!isFeedActive || isPaused) return@LaunchedEffect
        while (isActive) {
            delay(100L)
            elapsedMs = (elapsedMs + 100L) % duration
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            audioEngine.stopAll()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
    ) {
        when (val state = videosState) {
            is UiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = PulseCoral)
                        Spacer(Modifier.height(12.dp))
                        Text("Loading dub feed...", color = StudioTextSecondary)
                    }
                }
            }

            is UiState.Error -> {
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = state.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }

            is UiState.Success -> {
                if (filteredVideos.isEmpty()) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Filled.Mic,
                                contentDescription = null,
                                tint = SyncCyan,
                                modifier = Modifier.size(48.dp),
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = "No clips in #$selectedCategory yet",
                                style = MaterialTheme.typography.titleLarge,
                                color = StudioTextPrimary,
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Tap Upload to drop the first dubbable template.",
                                color = StudioTextSecondary,
                            )
                        }
                    }
                } else {
                    VerticalPager(
                        state = pagerState,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("vertical_feed_pager"),
                    ) { page ->
                        val video = filteredVideos[page]
                        val isCurrent = page == pagerState.currentPage && isFeedActive
                        val track = activeTracks[video.id] ?: ActiveTrack.Original
                        val videoDubs = dubsByVideo[video.id].orEmpty()
                        val isPlayingThis = isCurrent && !isPaused

                        val videoOriginalVolume = if (!isPlayingThis || isMuted) {
                            0f
                        } else {
                            when (track) {
                                is ActiveTrack.Original -> if (video.hasOriginalAudio) 1f else 0f
                                is ActiveTrack.Dub -> if (track.dub.originalAudioRemoved) 0f else track.dub.originalMixVolume.toFloat()
                            }
                        }

                        val likeKey = if (track is ActiveTrack.Dub) "dub_${track.dub.id}" else "video_${video.id}"
                        val isLiked = userLikes.contains(likeKey)
                        val isBookmarked = userBookmarks.contains(video.id)
                        val activeCreatorUid = if (track is ActiveTrack.Dub) track.dub.userId else video.userId
                        val activeHandle = if (track is ActiveTrack.Dub) track.dub.creatorHandle else video.creatorHandle
                        val activeAvatarColor = if (track is ActiveTrack.Dub) track.dub.creatorAvatarColorHex else video.creatorAvatarColorHex
                        val isFollowing = userFollowing.contains(activeCreatorUid)
                        val isSelf = activeCreatorUid == viewModel.currentUserId
                        val likesCount = if (track is ActiveTrack.Dub) track.dub.likesCount else video.likesCount
                        val commentsCount = if (track is ActiveTrack.Dub) track.dub.commentsCount else video.commentsCount

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) { isPaused = !isPaused }
                        ) {
                            VideoSurface(
                                video = video,
                                isPlaying = isPlayingThis,
                                originalVolume = videoOriginalVolume,
                                elapsedMs = if (isCurrent) elapsedMs else 0L,
                            )

                            // Pause indicator overlay
                            AnimatedVisibility(
                                visible = isCurrent && isPaused,
                                enter = fadeIn(),
                                exit = fadeOut(),
                                modifier = Modifier.align(Alignment.Center),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(76.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.55f))
                                        .border(1.5.dp, Color.White.copy(alpha = 0.4f), CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = "Paused",
                                        tint = Color.White,
                                        modifier = Modifier.size(44.dp),
                                    )
                                }
                            }

                            // Active Audio Track Pill (Original vs Dub Version)
                            Row(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .windowInsetsPadding(WindowInsets.statusBars)
                                    .padding(top = 64.dp, start = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val isDub = track is ActiveTrack.Dub
                                val accent = if (isDub) SyncCyan else OriginalAmber
                                Surface(
                                    color = GlassSurface,
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier
                                        .border(1.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(999.dp))
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable { onOpenVersions(video) }
                                        .testTag("active_track_pill"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = if (isDub) Icons.Filled.GraphicEq else Icons.Filled.MusicNote,
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = when (track) {
                                                is ActiveTrack.Original -> if (video.hasOriginalAudio) {
                                                    "ORIGINAL SOUND • ${video.durationMs / 1000}s • @${video.creatorHandle}"
                                                } else {
                                                    "SILENT TEMPLATE • ${video.durationMs / 1000}s"
                                                }
                                                is ActiveTrack.Dub -> "DUB • @${track.dub.creatorHandle} • ${formatOffsetMs(track.dub.audioOffsetMs)}"
                                            },
                                            fontFamily = MonoFont,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = accent,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }

                            // Right Action Rail (all ≥48.dp touch targets!)
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(end = 10.dp, bottom = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                // Creator Avatar + Follow toggle
                                Box(
                                    contentAlignment = Alignment.BottomCenter,
                                    modifier = Modifier.padding(bottom = 6.dp),
                                ) {
                                    AvatarBadge(
                                        handle = activeHandle,
                                        colorHex = activeAvatarColor,
                                        size = 46.dp,
                                    )
                                    if (!isSelf) {
                                        Box(
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .background(if (isFollowing) SyncCyan else PulseCoral)
                                                .clickable { viewModel.toggleFollow(activeCreatorUid, activeHandle) }
                                                .testTag("follow_button"),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = if (isFollowing) Icons.Filled.Check else Icons.Filled.Add,
                                                contentDescription = if (isFollowing) "Following" else "Follow",
                                                tint = if (isFollowing) VoidBlack else Color.White,
                                                modifier = Modifier.size(14.dp),
                                            )
                                        }
                                    }
                                }

                                // HERO "DUB THIS" ONE-TAP BUTTON (single vs Boy/Girl picker for 2-character clips)
                                DubThisPulseButton(
                                    characterCount = video.characterCount,
                                    onClick = {
                                        audioEngine.stopAll()
                                        if (video.characterCount >= 2L) {
                                            onPickDubCharacter(video)
                                        } else {
                                            viewModel.openDubStudio(video, "single")
                                        }
                                    }
                                )

                                // Versions Stack
                                RailActionButton(
                                    icon = Icons.Filled.Layers,
                                    label = "${videoDubs.size + 1}",
                                    tint = SyncCyan,
                                    contentDescription = "Browse voice versions",
                                    tag = "versions_button",
                                    onClick = { onOpenVersions(video) },
                                )

                                // Like
                                RailActionButton(
                                    icon = if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                    label = formatCount(likesCount),
                                    tint = if (isLiked) PulseCoral else Color.White,
                                    contentDescription = "Like",
                                    tag = "like_button",
                                    onClick = {
                                        if (track is ActiveTrack.Dub) {
                                            viewModel.toggleLike("dub", track.dub.id)
                                        } else {
                                            viewModel.toggleLike("video", video.id)
                                        }
                                    },
                                )

                                // Comments (Text & Voice)
                                RailActionButton(
                                    icon = Icons.AutoMirrored.Filled.Comment,
                                    label = formatCount(commentsCount),
                                    tint = Color.White,
                                    contentDescription = "Comments",
                                    tag = "comments_button",
                                    onClick = { onOpenComments(video, track) },
                                )

                                // Bookmark
                                RailActionButton(
                                    icon = if (isBookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                    label = if (isBookmarked) "Saved" else "Save",
                                    tint = if (isBookmarked) OriginalAmber else Color.White,
                                    contentDescription = "Bookmark",
                                    tag = "bookmark_button",
                                    onClick = {
                                        viewModel.toggleBookmark(
                                            videoId = video.id,
                                            activeDubId = (track as? ActiveTrack.Dub)?.dub?.id,
                                        )
                                    },
                                )

                                // Share / Export + Report row
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    IconButton(
                                        onClick = { onOpenExport(video, (track as? ActiveTrack.Dub)?.dub) },
                                        modifier = Modifier.testTag("share_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Share,
                                            contentDescription = "Share and Export",
                                            tint = Color.White,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        val targetType = if (track is ActiveTrack.Dub) "dub" else "video"
                                        val targetId = if (track is ActiveTrack.Dub) track.dub.id else video.id
                                        onOpenReport(targetType, targetId)
                                    },
                                    modifier = Modifier.testTag("report_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Flag,
                                        contentDescription = "Report",
                                        tint = Color.White.copy(alpha = 0.72f),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }

                            // Bottom Info Overlay
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 88.dp, bottom = 18.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "@$activeHandle",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontFamily = DisplayFont,
                                        fontWeight = FontWeight.Bold,
                                        color = StudioTextPrimary,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Surface(
                                        color = Color.White.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(6.dp),
                                    ) {
                                        Text(
                                            text = video.category,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = StudioTextPrimary,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                    if (video.characterCount >= 2L) {
                                        Spacer(Modifier.width(6.dp))
                                        Surface(
                                            color = SyncCyan.copy(alpha = 0.22f),
                                            shape = RoundedCornerShape(6.dp),
                                            modifier = Modifier.border(
                                                1.dp,
                                                SyncCyan.copy(alpha = 0.7f),
                                                RoundedCornerShape(6.dp),
                                            ),
                                        ) {
                                            Text(
                                                text = "BOY / GIRL",
                                                fontFamily = MonoFont,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = SyncCyan,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.height(6.dp))

                                Text(
                                    text = if (track is ActiveTrack.Dub && track.dub.caption.isNotBlank()) track.dub.caption else video.caption,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = StudioTextPrimary.copy(alpha = 0.94f),
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )

                                Spacer(Modifier.height(6.dp))

                                // Hashtags
                                val displayTags = if (track is ActiveTrack.Dub && track.dub.hashtags.isNotEmpty()) {
                                    track.dub.hashtags
                                } else {
                                    video.hashtags
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    displayTags.take(3).forEach { tag ->
                                        Text(
                                            text = "#$tag",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = SyncCyan,
                                            modifier = Modifier.clickable {
                                                if (tag in DUB_CATEGORIES) viewModel.selectCategory(tag)
                                            },
                                        )
                                    }
                                }

                                Spacer(Modifier.height(10.dp))

                                // Mini timecode + playback progress bar
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(
                                        imageVector = if (isPaused) Icons.Filled.Pause else Icons.Filled.GraphicEq,
                                        contentDescription = null,
                                        tint = if (track is ActiveTrack.Dub) SyncCyan else OriginalAmber,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    val progress = if (video.durationMs > 0 && isCurrent) {
                                        (elapsedMs.toFloat() / video.durationMs.toFloat()).coerceIn(0f, 1f)
                                    } else 0f
                                    LinearProgressIndicator(
                                        progress = { progress },
                                        color = if (track is ActiveTrack.Dub) SyncCyan else OriginalAmber,
                                        trackColor = Color.White.copy(alpha = 0.2f),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(3.dp)
                                            .clip(RoundedCornerShape(2.dp)),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "${formatTimecode(if (isCurrent) elapsedMs else 0L)} / ${formatTimecode(video.durationMs)}",
                                        fontFamily = MonoFont,
                                        fontSize = 10.sp,
                                        color = Color.White.copy(alpha = 0.8f),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Top Overlay: Category Filter Pills + Mute Toggle
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 8.dp, start = 12.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(end = 8.dp),
            ) {
                val categories = listOf("All") + DUB_CATEGORIES
                items(categories) { cat ->
                    val isSelected = selectedCategory == cat
                    Surface(
                        color = if (isSelected) Color.White else GlassSurface,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .border(
                                1.dp,
                                if (isSelected) Color.White else GlassBorder,
                                RoundedCornerShape(999.dp),
                            )
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { viewModel.selectCategory(cat) }
                            .testTag("category_chip_${cat.lowercase()}"),
                    ) {
                        Text(
                            text = if (cat == "All") "For You" else "#$cat",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) VoidBlack else StudioTextPrimary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            }

            IconButton(
                onClick = { viewModel.toggleMute() },
                modifier = Modifier
                    .clip(CircleShape)
                    .background(GlassSurface)
                    .testTag("feed_mute_toggle"),
            ) {
                Icon(
                    imageVector = if (isMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                    contentDescription = if (isMuted) "Unmute feed" else "Mute feed",
                    tint = if (isMuted) PulseCoral else StudioTextPrimary,
                )
            }
        }
    }
}

@Composable
private fun DubThisPulseButton(
    characterCount: Long = 1L,
    onClick: () -> Unit,
) {
    val transition = rememberInfiniteTransition(label = "dub_pulse")
    val pulse by transition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pulse_scale",
    )

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.TopEnd) {
            Box(
                modifier = Modifier
                    .scale(pulse)
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(PulseCoral)
                    .border(2.dp, Color.White, CircleShape)
                    .clickable(onClick = onClick)
                    .testTag("dub_this_button"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Mic,
                    contentDescription = stringResource(R.string.dub_this),
                    tint = Color.White,
                    modifier = Modifier.size(28.dp),
                )
            }
            if (characterCount >= 2L) {
                Surface(
                    color = SyncCyan,
                    shape = CircleShape,
                    modifier = Modifier
                        .border(1.5.dp, VoidBlack, CircleShape),
                ) {
                    Text(
                        text = "2x",
                        fontFamily = MonoFont,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = VoidBlack,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = if (characterCount >= 2L) "B/G DUB" else "DUB",
            fontFamily = MonoFont,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = if (characterCount >= 2L) SyncCyan else Color.White,
        )
    }
}

@Composable
private fun RailActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    contentDescription: String,
    tag: String,
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.testTag(tag),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(28.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
        )
    }
}
