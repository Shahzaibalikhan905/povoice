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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.audio.AudioPlaybackEngine
import com.example.data.ActiveTrack
import com.example.data.CommentEntry
import com.example.data.DUB_CATEGORIES
import com.example.data.DubEntry
import com.example.data.GuestSampleData
import com.example.data.VideoClip
import com.example.data.formatCount
import com.example.data.formatOffsetMs
import com.example.data.formatTimecode
import com.example.data.resolveSampleDrawable
import com.example.data.resolveSampleVideoRes
import com.example.data.resolveVideoThumbnail
import com.example.ui.AppTab
import com.example.ui.components.AvatarBadge
import com.example.ui.components.VideoSurface
import com.example.ui.sheets.CharacterDubSheet
import com.example.ui.sheets.CommentsSheet
import com.example.ui.sheets.ExportShareSheet
import com.example.ui.sheets.ReportDialog
import com.example.ui.sheets.VersionsSheet
import com.example.ui.theme.DisplayFont
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

/**
 * Opens directly into the full-screen TikTok-style vertical swipeable feed with zero login gate.
 * Feed, Discover, Upload, Profile, One-Tap Dub Studio, Comments, Likes, Saves, and Reports all
 * work directly on launch.
 */
@Composable
fun GuestShell() {
    val scope = rememberCoroutineScope()
    val audioEngine = remember { AudioPlaybackEngine() }
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by remember { mutableStateOf(AppTab.FEED) }
    var selectedCategory by remember { mutableStateOf("All") }
    var isMuted by remember { mutableStateOf(false) }
    var isPaused by remember { mutableStateOf(false) }
    var elapsedMs by remember { mutableLongStateOf(0L) }
    var activeTracks by remember { mutableStateOf<Map<String, ActiveTrack>>(emptyMap()) }
    var localVideos by remember { mutableStateOf(GuestSampleData.videos) }
    var localDubsByVideo by remember { mutableStateOf(GuestSampleData.dubsByVideo) }
    var localCommentsByVideo by remember { mutableStateOf(GuestSampleData.commentsByVideo) }
    var localLikes by remember { mutableStateOf<Set<String>>(emptySet()) }
    var localBookmarks by remember { mutableStateOf<Set<String>>(emptySet()) }
    var localFollowing by remember { mutableStateOf<Set<String>>(emptySet()) }

    var dubStudioVideo by remember { mutableStateOf<VideoClip?>(null) }
    var dubStudioRole by remember { mutableStateOf("single") }
    var characterPickerVideo by remember { mutableStateOf<VideoClip?>(null) }
    var versionsSheetVideo by remember { mutableStateOf<VideoClip?>(null) }
    var commentsSheetState by remember { mutableStateOf<Pair<VideoClip, ActiveTrack>?>(null) }
    var exportSheetState by remember { mutableStateOf<Pair<VideoClip, DubEntry?>?>(null) }
    var reportTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var jumpVideoId by remember { mutableStateOf<String?>(null) }

    val filteredVideos = remember(selectedCategory, localVideos) {
        if (selectedCategory == "All") localVideos
        else localVideos.filter {
            it.category.equals(selectedCategory, ignoreCase = true) ||
                it.hashtags.any { t -> t.equals(selectedCategory, ignoreCase = true) }
        }
    }

    val pagerState = rememberPagerState(pageCount = { filteredVideos.size.coerceAtLeast(1) })

    LaunchedEffect(jumpVideoId, filteredVideos) {
        val id = jumpVideoId ?: return@LaunchedEffect
        val idx = filteredVideos.indexOfFirst { it.id == id }
        if (idx >= 0) {
            pagerState.scrollToPage(idx)
            isPaused = false
            elapsedMs = 0L
        }
        jumpVideoId = null
    }

    val currentVideo = filteredVideos.getOrNull(pagerState.currentPage)
    val currentTrack: ActiveTrack = currentVideo?.let { activeTracks[it.id] ?: ActiveTrack.Original } ?: ActiveTrack.Original
    val isFeedActive = selectedTab == AppTab.FEED && dubStudioVideo == null

    LaunchedEffect(currentVideo?.id, currentTrack, isPaused, isMuted, isFeedActive) {
        audioEngine.stopAll()
        elapsedMs = 0L
        if (!isFeedActive || isPaused || currentVideo == null) return@LaunchedEffect

        if (!isMuted) {
            val isSampleClip = currentVideo.mediaSourceType == "sample"
            val hasRealMp4 = isSampleClip && resolveSampleVideoRes(currentVideo.mediaKey) != null
            when (currentTrack) {
                is ActiveTrack.Original -> {
                    if (isSampleClip && currentVideo.hasOriginalAudio && !hasRealMp4) {
                        audioEngine.playSynthLoop(scope, currentVideo.sampleAudioPreset, volume = 0.48f, isDubVoice = false)
                    }
                }
                is ActiveTrack.Dub -> {
                    val dub = currentTrack.dub
                    val offsetDelay = dub.audioOffsetMs.coerceAtLeast(0L)
                    if (offsetDelay > 0L) delay(offsetDelay)
                    val isRealFile = dub.audioSourceType == "local_m4a" && File(dub.audioUri).exists()
                    if (isRealFile) {
                        audioEngine.playAudioFile(dub.audioUri, startFromMs = dub.trimStartMs, volume = 1.0f, looping = true)
                    } else {
                        audioEngine.playSynthLoop(scope, dub.audioUri.ifBlank { currentVideo.sampleAudioPreset }, volume = 0.52f, isDubVoice = true)
                    }
                    if (isSampleClip && !hasRealMp4 && !dub.originalAudioRemoved && dub.originalMixVolume > 0.01) {
                        audioEngine.playBackgroundMixLoop(scope, currentVideo.sampleAudioPreset, (dub.originalMixVolume * 0.35).toFloat())
                    }
                }
            }
        }
    }

    LaunchedEffect(currentVideo?.id, isPaused, isFeedActive) {
        val duration = currentVideo?.durationMs?.coerceAtLeast(1000L) ?: return@LaunchedEffect
        if (!isFeedActive || isPaused) return@LaunchedEffect
        while (isActive) {
            delay(100L)
            elapsedMs = (elapsedMs + 100L) % duration
        }
    }

    DisposableEffect(Unit) {
        onDispose { audioEngine.stopAll() }
    }

    // Full-screen One-Tap Dub Studio works directly from the guest feed too!
    val studioClip = dubStudioVideo
    if (studioClip != null) {
        DubStudioScreen(
            video = studioClip,
            audioEngine = audioEngine,
            initialRole = dubStudioRole,
            onClose = { dubStudioVideo = null },
            onPublishDub = { caption, tags, sourceType, audioUri, offsetMs, trimStart, trimEnd, duration, origRemoved, mixVol, peaks, role ->
                val newDub = DubEntry(
                    id = "local_${System.currentTimeMillis()}",
                    videoId = studioClip.id,
                    userId = "local_user",
                    creatorHandle = "you",
                    creatorDisplayName = "You",
                    creatorAvatarColorHex = "#00E5C3",
                    caption = caption,
                    category = studioClip.category,
                    hashtags = tags,
                    audioSourceType = sourceType,
                    audioUri = audioUri,
                    audioOffsetMs = offsetMs,
                    trimStartMs = trimStart,
                    trimEndMs = trimEnd,
                    durationMs = duration,
                    originalAudioRemoved = origRemoved,
                    originalMixVolume = mixVol,
                    waveformPeaks = peaks.map { it.toDouble() },
                    characterRole = role,
                    likesCount = 1L,
                )
                localDubsByVideo = localDubsByVideo.toMutableMap().apply {
                    put(studioClip.id, listOf(newDub) + (get(studioClip.id).orEmpty()))
                }
                activeTracks = activeTracks.toMutableMap().apply {
                    put(studioClip.id, ActiveTrack.Dub(newDub))
                }
                dubStudioVideo = null
                jumpVideoId = studioClip.id
                selectedTab = AppTab.FEED
                scope.launch {
                    snackbarHostState.showSnackbar("Dub posted & synced in your feed!")
                }
            },
        )
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp
        val navItems = listOf(
            Triple(AppTab.FEED, "Feed", Pair(Icons.Filled.PlayArrow, Icons.Outlined.PlayArrow)),
            Triple(AppTab.DISCOVER, "Discover", Pair(Icons.Filled.Explore, Icons.Outlined.Explore)),
            Triple(AppTab.UPLOAD, "Upload", Pair(Icons.Filled.AddCircle, Icons.Outlined.AddCircleOutline)),
            Triple(AppTab.PROFILE, "Profile", Pair(Icons.Filled.Person, Icons.Outlined.Person)),
        )

        Scaffold(
            containerColor = VoidBlack,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = StudioSurface, contentColor = StudioTextPrimary) {
                        navItems.forEach { (tab, label, icons) ->
                            val isSelected = selectedTab == tab
                            NavigationBarItem(
                                selected = isSelected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (isSelected) icons.first else icons.second,
                                        contentDescription = label,
                                    )
                                },
                                label = { Text(label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = if (tab == AppTab.UPLOAD) Color.White else SyncCyan,
                                    selectedTextColor = if (tab == AppTab.UPLOAD) PulseCoral else SyncCyan,
                                    indicatorColor = if (tab == AppTab.UPLOAD) PulseCoral else SyncCyan.copy(alpha = 0.16f),
                                    unselectedIconColor = StudioTextSecondary,
                                    unselectedTextColor = StudioTextSecondary,
                                ),
                                modifier = Modifier.testTag("guest_nav_${label.lowercase()}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(containerColor = StudioSurface) {
                        navItems.forEach { (tab, label, icons) ->
                            val isSelected = selectedTab == tab
                            NavigationRailItem(
                                selected = isSelected,
                                onClick = { selectedTab = tab },
                                icon = { Icon(if (isSelected) icons.first else icons.second, contentDescription = label) },
                                label = { Text(label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = SyncCyan,
                                    selectedTextColor = SyncCyan,
                                    indicatorColor = SyncCyan.copy(alpha = 0.16f),
                                    unselectedIconColor = StudioTextSecondary,
                                    unselectedTextColor = StudioTextSecondary,
                                ),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (selectedTab) {
                        AppTab.FEED -> {
                            Box(modifier = Modifier.fillMaxSize().background(VoidBlack)) {
                                VerticalPager(
                                    state = pagerState,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("guest_vertical_feed_pager"),
                                ) { page ->
                                    val video = filteredVideos[page]
                                    val isCurrent = page == pagerState.currentPage && isFeedActive
                                    val track = activeTracks[video.id] ?: ActiveTrack.Original
                                    val videoDubs = localDubsByVideo[video.id].orEmpty()
                                    val isPlayingThis = isCurrent && !isPaused

                                    val likeKey = if (track is ActiveTrack.Dub) "dub_${track.dub.id}" else "video_${video.id}"
                                    val isLiked = localLikes.contains(likeKey)
                                    val isBookmarked = localBookmarks.contains(video.id)
                                    val activeHandle = if (track is ActiveTrack.Dub) track.dub.creatorHandle else video.creatorHandle
                                    val activeAvatarColor = if (track is ActiveTrack.Dub) track.dub.creatorAvatarColorHex else video.creatorAvatarColorHex
                                    val likesCount = (if (track is ActiveTrack.Dub) track.dub.likesCount else video.likesCount) + if (isLiked) 1L else 0L
                                    val commentsCount = if (track is ActiveTrack.Dub) track.dub.commentsCount else video.commentsCount

                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null,
                                            ) { isPaused = !isPaused }
                                    ) {
                                        val guestOriginalVol = if (!isPlayingThis || isMuted) {
                                            0f
                                        } else {
                                            when (track) {
                                                is ActiveTrack.Original -> if (video.hasOriginalAudio) 1f else 0f
                                                is ActiveTrack.Dub -> if (track.dub.originalAudioRemoved) 0f else track.dub.originalMixVolume.toFloat()
                                            }
                                        }
                                        VideoSurface(
                                            video = video,
                                            isPlaying = isPlayingThis,
                                            originalVolume = guestOriginalVol,
                                            elapsedMs = if (isCurrent) elapsedMs else 0L,
                                        )

                                        androidx.compose.animation.AnimatedVisibility(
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
                                                Icon(Icons.Filled.PlayArrow, contentDescription = "Paused", tint = Color.White, modifier = Modifier.size(44.dp))
                                            }
                                        }

                                        // Active Track Pill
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
                                                    .clickable { versionsSheetVideo = video },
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
                                                    )
                                                }
                                            }
                                        }

                                        // Right Action Rail
                                        Column(
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(end = 10.dp, bottom = 24.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.BottomCenter,
                                                modifier = Modifier.padding(bottom = 6.dp),
                                            ) {
                                                AvatarBadge(handle = activeHandle, colorHex = activeAvatarColor, size = 46.dp)
                                                Box(
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .size(22.dp)
                                                        .clip(CircleShape)
                                                        .background(if (localFollowing.contains(activeHandle)) SyncCyan else PulseCoral)
                                                        .clickable {
                                                            val wasFollowing = localFollowing.contains(activeHandle)
                                                            localFollowing = if (wasFollowing) localFollowing - activeHandle else localFollowing + activeHandle
                                                            scope.launch {
                                                                snackbarHostState.showSnackbar(
                                                                    if (wasFollowing) "Unfollowed @$activeHandle" else "Following @$activeHandle"
                                                                )
                                                            }
                                                        },
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(Icons.Filled.Add, contentDescription = "Follow", tint = Color.White, modifier = Modifier.size(14.dp))
                                                }
                                            }

                                            // Hero pulsing DUB button
                                            val pulseTransition = rememberInfiniteTransition(label = "guest_dub_pulse")
                                            val pulse by pulseTransition.animateFloat(
                                                initialValue = 1.0f,
                                                targetValue = 1.08f,
                                                animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
                                                label = "pulse",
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
                                                            .clickable {
                                                                audioEngine.stopAll()
                                                                if (video.characterCount >= 2L) {
                                                                    characterPickerVideo = video
                                                                } else {
                                                                    dubStudioRole = "single"
                                                                    dubStudioVideo = video
                                                                }
                                                            }
                                                            .testTag("guest_dub_this_button"),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        Icon(Icons.Filled.Mic, contentDescription = stringResource(R.string.dub_this), tint = Color.White, modifier = Modifier.size(28.dp))
                                                    }
                                                    if (video.characterCount >= 2L) {
                                                        Surface(
                                                            color = SyncCyan,
                                                            shape = CircleShape,
                                                            modifier = Modifier.border(1.5.dp, VoidBlack, CircleShape),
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
                                                    text = if (video.characterCount >= 2L) "B/G DUB" else "DUB",
                                                    fontFamily = MonoFont,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (video.characterCount >= 2L) SyncCyan else Color.White,
                                                )
                                            }

                                            GuestRailAction(
                                                icon = Icons.Filled.Layers,
                                                label = "${videoDubs.size + 1}",
                                                tint = SyncCyan,
                                                contentDescription = "Versions",
                                                onClick = { versionsSheetVideo = video },
                                            )
                                            GuestRailAction(
                                                icon = if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                                label = formatCount(likesCount),
                                                tint = if (isLiked) PulseCoral else Color.White,
                                                contentDescription = "Like",
                                                onClick = {
                                                    localLikes = if (isLiked) localLikes - likeKey else localLikes + likeKey
                                                },
                                            )
                                            GuestRailAction(
                                                icon = Icons.AutoMirrored.Filled.Comment,
                                                label = formatCount(commentsCount),
                                                tint = Color.White,
                                                contentDescription = "Comments",
                                                onClick = { commentsSheetState = video to track },
                                            )
                                            GuestRailAction(
                                                icon = if (isBookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                                label = if (isBookmarked) "Saved" else "Save",
                                                tint = if (isBookmarked) OriginalAmber else Color.White,
                                                contentDescription = "Save",
                                                onClick = {
                                                    localBookmarks = if (isBookmarked) localBookmarks - video.id else localBookmarks + video.id
                                                    scope.launch {
                                                        snackbarHostState.showSnackbar(
                                                            if (isBookmarked) "Removed from saved" else "Saved to your profile"
                                                        )
                                                    }
                                                },
                                            )
                                            IconButton(onClick = { exportSheetState = video to (track as? ActiveTrack.Dub)?.dub }) {
                                                Icon(Icons.Filled.Share, contentDescription = "Share", tint = Color.White, modifier = Modifier.size(22.dp))
                                            }
                                        }

                                        // Bottom Caption Overlay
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
                                                Surface(color = Color.White.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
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
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                video.hashtags.take(3).forEach { tag ->
                                                    Text(
                                                        text = "#$tag",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        color = SyncCyan,
                                                        modifier = Modifier.clickable {
                                                            if (tag in DUB_CATEGORIES) selectedCategory = tag
                                                        },
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.height(10.dp))
                                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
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
                                                    modifier = Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(2.dp)),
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

                                // Top Category Pills + Mute Toggle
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
                                        items(listOf("All") + DUB_CATEGORIES) { cat ->
                                            val isSelected = selectedCategory == cat
                                            Surface(
                                                color = if (isSelected) Color.White else GlassSurface,
                                                shape = RoundedCornerShape(999.dp),
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .border(1.dp, if (isSelected) Color.White else GlassBorder, RoundedCornerShape(999.dp))
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .clickable { selectedCategory = cat },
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
                                        onClick = { isMuted = !isMuted },
                                        modifier = Modifier.clip(CircleShape).background(GlassSurface),
                                    ) {
                                        Icon(
                                            imageVector = if (isMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                                            contentDescription = if (isMuted) "Unmute" else "Mute",
                                            tint = if (isMuted) PulseCoral else StudioTextPrimary,
                                        )
                                    }
                                }
                            }
                        }

                        AppTab.DISCOVER -> {
                            GuestDiscoverGrid(
                                videos = localVideos,
                                dubsByVideo = localDubsByVideo,
                                onWatch = { clip ->
                                    selectedCategory = "All"
                                    jumpVideoId = clip.id
                                    selectedTab = AppTab.FEED
                                },
                                onDub = { clip ->
                                    audioEngine.stopAll()
                                    if (clip.characterCount >= 2L) {
                                        characterPickerVideo = clip
                                    } else {
                                        dubStudioRole = "single"
                                        dubStudioVideo = clip
                                    }
                                },
                            )
                        }

                        AppTab.UPLOAD -> {
                            UploadContent(
                                isGuestMode = false,
                                onPublishVideo = { title, caption, category, hashtags, mediaSourceType, mediaKey, durationMs, hasOriginalAudio, sampleAudioPreset, characterCount, characterLabels, thumbnailUri ->
                                    val newClip = VideoClip(
                                        id = "local_vid_${System.currentTimeMillis()}",
                                        userId = "local_user",
                                        creatorHandle = "you",
                                        creatorDisplayName = "You",
                                        creatorAvatarColorHex = "#00E5C3",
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
                                        thumbnailUri = thumbnailUri,
                                    )
                                    localVideos = listOf(newClip) + localVideos
                                    selectedCategory = "All"
                                    jumpVideoId = newClip.id
                                    selectedTab = AppTab.FEED
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Video uploaded! Now playing in your feed.")
                                    }
                                },
                            )
                        }

                        AppTab.PROFILE -> {
                            LocalProfileScreen(
                                videos = localVideos,
                                dubsByVideo = localDubsByVideo,
                                likedKeys = localLikes,
                                bookmarkedVideoIds = localBookmarks,
                                onWatchVideo = { clip ->
                                    selectedCategory = "All"
                                    jumpVideoId = clip.id
                                    selectedTab = AppTab.FEED
                                },
                                onWatchDub = { parent, dub ->
                                    activeTracks = activeTracks.toMutableMap().apply {
                                        put(parent.id, ActiveTrack.Dub(dub))
                                    }
                                    selectedCategory = "All"
                                    jumpVideoId = parent.id
                                    selectedTab = AppTab.FEED
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    characterPickerVideo?.let { video ->
        CharacterDubSheet(
            video = video,
            onSelectRole = { role ->
                audioEngine.stopAll()
                dubStudioRole = role
                dubStudioVideo = video
            },
            onDismiss = { characterPickerVideo = null },
        )
    }

    versionsSheetVideo?.let { video ->
        VersionsSheet(
            video = video,
            dubs = localDubsByVideo[video.id].orEmpty(),
            activeTrack = activeTracks[video.id] ?: ActiveTrack.Original,
            userLikes = localLikes,
            onSelectTrack = { track ->
                activeTracks = activeTracks.toMutableMap().apply { put(video.id, track) }
            },
            onLikeDub = { dub ->
                val key = "dub_${dub.id}"
                localLikes = if (localLikes.contains(key)) localLikes - key else localLikes + key
            },
            onReVoice = {
                audioEngine.stopAll()
                if (video.characterCount >= 2L) {
                    characterPickerVideo = video
                } else {
                    dubStudioRole = "single"
                    dubStudioVideo = video
                }
            },
            onDismiss = { versionsSheetVideo = null },
        )
    }

    commentsSheetState?.let { (video, track) ->
        CommentsSheet(
            video = video,
            activeTrack = track,
            comments = localCommentsByVideo[video.id].orEmpty(),
            onPostComment = { type, text, voiceUri, voiceDuration ->
                val targetType = if (track is ActiveTrack.Dub) "dub" else "video"
                val targetId = if (track is ActiveTrack.Dub) track.dub.id else video.id
                val newComment = CommentEntry(
                    id = "cmt_${System.currentTimeMillis()}",
                    targetType = targetType,
                    targetId = targetId,
                    videoId = video.id,
                    userId = "local_user",
                    authorHandle = "you",
                    authorAvatarColorHex = "#00E5C3",
                    commentType = type,
                    text = text,
                    voiceAudioUri = voiceUri,
                    voiceDurationMs = voiceDuration,
                )
                localCommentsByVideo = localCommentsByVideo.toMutableMap().apply {
                    put(video.id, listOf(newComment) + (get(video.id).orEmpty()))
                }
            },
            onReportComment = { commentId ->
                commentsSheetState = null
                reportTarget = "comment" to commentId
            },
            onDismiss = { commentsSheetState = null },
        )
    }

    exportSheetState?.let { (video, dub) ->
        ExportShareSheet(
            video = video,
            dub = dub,
            onCopied = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
            onDismiss = { exportSheetState = null },
        )
    }

    reportTarget?.let { (type, _) ->
        ReportDialog(
            targetType = type,
            onSubmit = { reason, _ ->
                reportTarget = null
                scope.launch {
                    snackbarHostState.showSnackbar("Report submitted ($reason). Thank you!")
                }
            },
            onDismiss = { reportTarget = null },
        )
    }
}

@Composable
private fun GuestRailAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(onClick = onClick) {
            Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(28.dp))
        }
        Text(label, style = MaterialTheme.typography.labelMedium, color = Color.White)
    }
}

@Composable
private fun GuestDiscoverGrid(
    videos: List<VideoClip>,
    dubsByVideo: Map<String, List<DubEntry>>,
    onWatch: (VideoClip) -> Unit,
    onDub: (VideoClip) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 160.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                Text("Discover", style = MaterialTheme.typography.headlineLarge, color = StudioTextPrimary)
                Text("Tap any clip to watch or dub immediately", style = MaterialTheme.typography.bodyMedium, color = StudioTextSecondary)
                Spacer(Modifier.height(10.dp))
            }
        }
        items(videos, key = { it.id }) { clip ->
            val thumbModel = remember(clip.id, clip.mediaKey, clip.thumbnailUri) { resolveVideoThumbnail(clip) }
            val previewPainter = if (LocalInspectionMode.current) painterResource(resolveSampleDrawable(clip.mediaKey)) else null
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(9f / 13f)
                    .clip(RoundedCornerShape(18.dp))
                    .border(1.dp, StudioOutline, RoundedCornerShape(18.dp))
                    .clickable { onWatch(clip) },
            ) {
                AsyncImage(
                    model = thumbModel,
                    contentDescription = clip.title,
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.2f), Color.Transparent, Color.Black.copy(alpha = 0.88f))))
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp),
                    contentAlignment = Alignment.TopEnd,
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(PulseCoral)
                            .clickable { onDub(clip) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.Mic, contentDescription = "Dub clip", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    if (clip.characterCount >= 2L) {
                        Surface(
                            color = SyncCyan,
                            shape = CircleShape,
                            modifier = Modifier.border(1.dp, VoidBlack, CircleShape),
                        ) {
                            Text(
                                text = "2x",
                                fontFamily = MonoFont,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = VoidBlack,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
                Column(modifier = Modifier.align(Alignment.BottomStart).padding(10.dp)) {
                    Text(clip.title, style = MaterialTheme.typography.titleMedium, fontFamily = DisplayFont, color = StudioTextPrimary, maxLines = 1)
                    Text(
                        text = "${dubsByVideo[clip.id]?.size ?: 0} dubs • @${clip.creatorHandle}",
                        fontFamily = MonoFont,
                        fontSize = 10.sp,
                        color = SyncCyan,
                    )
                }
            }
        }
    }
}
