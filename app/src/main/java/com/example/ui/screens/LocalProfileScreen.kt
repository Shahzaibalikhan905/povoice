package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.DubEntry
import com.example.data.VideoClip
import com.example.data.formatTimecode
import com.example.data.resolveSampleDrawable
import com.example.data.resolveVideoThumbnail
import com.example.ui.components.AvatarBadge
import com.example.ui.theme.DisplayFont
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

@Composable
fun LocalProfileScreen(
    videos: List<VideoClip>,
    dubsByVideo: Map<String, List<DubEntry>>,
    likedKeys: Set<String>,
    bookmarkedVideoIds: Set<String>,
    onWatchVideo: (VideoClip) -> Unit,
    onWatchDub: (VideoClip, DubEntry) -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    val uploadedVideos = remember(videos) { videos.filter { it.userId == "local_user" } }
    val myDubs = remember(dubsByVideo) {
        dubsByVideo.values.flatten().filter { it.userId == "local_user" }
    }
    val savedVideos = remember(videos, bookmarkedVideoIds, likedKeys) {
        videos.filter { bookmarkedVideoIds.contains(it.id) || likedKeys.contains("video_${it.id}") }
    }
    val videoLookup = remember(videos) { videos.associateBy { it.id } }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 150.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "Profile",
                    style = MaterialTheme.typography.headlineLarge,
                    color = StudioTextPrimary,
                    modifier = Modifier.align(Alignment.Start),
                )
                Spacer(Modifier.height(14.dp))
                AvatarBadge(handle = "you", colorHex = "#00E5C3", size = 78.dp)
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Creator Studio",
                    style = MaterialTheme.typography.titleLarge,
                    fontFamily = DisplayFont,
                    color = StudioTextPrimary,
                )
                Text(
                    text = "@you",
                    fontFamily = MonoFont,
                    fontSize = 12.sp,
                    color = SyncCyan,
                )
                Spacer(Modifier.height(16.dp))

                Surface(
                    color = StudioSurface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, StudioOutline, RoundedCornerShape(16.dp)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        ProfileStatColumn(value = uploadedVideos.size.toString(), label = "Uploads", accent = SyncCyan)
                        ProfileStatColumn(value = myDubs.size.toString(), label = "Dubs", accent = PulseCoral)
                        ProfileStatColumn(value = savedVideos.size.toString(), label = "Saved/Liked", accent = OriginalAmber)
                    }
                }

                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("Uploads", "My Dubs", "Saved").forEachIndexed { idx, label ->
                        val active = selectedTab == idx
                        Surface(
                            color = if (active) PulseCoral else StudioSurfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { selectedTab = idx }
                                .testTag("local_profile_tab_$idx"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) Color.White else StudioTextSecondary,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }

        when (selectedTab) {
            0 -> {
                if (uploadedVideos.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        EmptyProfileHint(
                            icon = Icons.Filled.VideoLibrary,
                            title = "No uploaded videos yet",
                            subtitle = "Open the Upload tab to add a video from your gallery.",
                        )
                    }
                } else {
                    items(uploadedVideos, key = { it.id }) { clip ->
                        ProfileVideoTile(clip = clip, badgeText = formatTimecode(clip.durationMs), onClick = { onWatchVideo(clip) })
                    }
                }
            }
            1 -> {
                if (myDubs.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        EmptyProfileHint(
                            icon = Icons.Filled.GraphicEq,
                            title = "No dubs recorded yet",
                            subtitle = "Tap Dub This on any feed video to record your voiceover.",
                        )
                    }
                } else {
                    items(myDubs, key = { it.id }) { dub ->
                        val parent = videoLookup[dub.videoId]
                        if (parent != null) {
                            val badge = when (dub.characterRole) {
                                "boy" -> "BOY DUB"
                                "girl" -> "GIRL DUB"
                                "both" -> "DUET DUB"
                                else -> "MY DUB"
                            }
                            ProfileVideoTile(
                                clip = parent,
                                badgeText = badge,
                                subtitle = dub.caption.ifBlank { parent.title },
                                onClick = { onWatchDub(parent, dub) },
                            )
                        }
                    }
                }
            }
            else -> {
                if (savedVideos.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        EmptyProfileHint(
                            icon = Icons.Filled.PlayArrow,
                            title = "Nothing saved or liked yet",
                            subtitle = "Like or Save clips in the feed to find them here anytime.",
                        )
                    }
                } else {
                    items(savedVideos, key = { it.id }) { clip ->
                        ProfileVideoTile(clip = clip, badgeText = "#${clip.category}", onClick = { onWatchVideo(clip) })
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileStatColumn(value: String, label: String, accent: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = accent)
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = StudioTextSecondary)
    }
}

@Composable
private fun ProfileVideoTile(
    clip: VideoClip,
    badgeText: String,
    subtitle: String = clip.title,
    onClick: () -> Unit,
) {
    val thumbModel = remember(clip.id, clip.mediaKey, clip.thumbnailUri) { resolveVideoThumbnail(clip) }
    val previewPainter = if (LocalInspectionMode.current) painterResource(resolveSampleDrawable(clip.mediaKey)) else null
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(9f / 13f)
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, StudioOutline, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        AsyncImage(
            model = thumbModel,
            contentDescription = subtitle,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)))),
        )
        Surface(
            color = Color.Black.copy(alpha = 0.65f),
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp),
        ) {
            Text(
                text = badgeText,
                fontFamily = MonoFont,
                fontSize = 9.sp,
                color = SyncCyan,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelLarge,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp),
        )
    }
}

@Composable
private fun EmptyProfileHint(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 36.dp, horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = StudioTextSecondary, modifier = Modifier.size(40.dp))
        Spacer(Modifier.height(10.dp))
        Text(text = title, style = MaterialTheme.typography.titleMedium, color = StudioTextPrimary)
        Spacer(Modifier.height(4.dp))
        Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = StudioTextSecondary)
    }
}
