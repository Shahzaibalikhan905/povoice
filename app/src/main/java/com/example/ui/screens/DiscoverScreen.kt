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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.DUB_CATEGORIES
import com.example.data.UiState
import com.example.data.VideoClip
import com.example.data.resolveSampleDrawable
import com.example.ui.ReVoiceViewModel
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
fun DiscoverScreen(
    viewModel: ReVoiceViewModel,
    onPickDubCharacter: (VideoClip) -> Unit,
) {
    val videosState by viewModel.videosState.collectAsStateWithLifecycle()
    val dubsByVideo by viewModel.dubsByVideo.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var activeCategory by remember { mutableStateOf("All") }

    val allVideos = (videosState as? UiState.Success)?.data.orEmpty()
    val filtered = remember(allVideos, query, activeCategory) {
        allVideos.filter { clip ->
            val matchCat = activeCategory == "All" ||
                clip.category.equals(activeCategory, ignoreCase = true) ||
                clip.hashtags.any { it.equals(activeCategory, ignoreCase = true) }
            val matchQuery = query.isBlank() ||
                clip.title.contains(query, ignoreCase = true) ||
                clip.caption.contains(query, ignoreCase = true) ||
                clip.creatorHandle.contains(query, ignoreCase = true) ||
                clip.hashtags.any { it.contains(query, ignoreCase = true) }
            matchCat && matchQuery
        }.sortedByDescending { dubsByVideo[it.id]?.size ?: 0 }
    }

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
                Text(
                    text = "Discover",
                    style = MaterialTheme.typography.headlineLarge,
                    color = StudioTextPrimary,
                )
                Text(
                    text = "Trending clips waiting for your voice",
                    style = MaterialTheme.typography.bodyMedium,
                    color = StudioTextSecondary,
                )
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search #Roast, creators, clips...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = SyncCyan) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SyncCyan,
                        unfocusedBorderColor = StudioOutline,
                        focusedContainerColor = StudioSurface,
                        unfocusedContainerColor = StudioSurface,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("All") + DUB_CATEGORIES) { cat ->
                        val selected = activeCategory == cat
                        Surface(
                            color = if (selected) PulseCoral else StudioSurfaceVariant,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { activeCategory = cat },
                        ) {
                            Text(
                                text = if (cat == "All") "Trending" else "#$cat",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }

        items(filtered, key = { it.id }) { clip ->
            DiscoverClipCard(
                clip = clip,
                dubCount = dubsByVideo[clip.id]?.size ?: clip.dubsCount.toInt(),
                onWatch = { viewModel.jumpToVideoInFeed(clip.id, activeCategory) },
                onDub = {
                    if (clip.characterCount >= 2L) onPickDubCharacter(clip)
                    else viewModel.openDubStudio(clip, "single")
                },
            )
        }
    }
}

@Composable
private fun DiscoverClipCard(
    clip: VideoClip,
    dubCount: Int,
    onWatch: () -> Unit,
    onDub: () -> Unit,
) {
    val resId = resolveSampleDrawable(clip.mediaKey)
    val previewPainter = if (LocalInspectionMode.current) painterResource(resId) else null

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(9f / 13f)
            .clip(RoundedCornerShape(18.dp))
            .background(StudioSurface)
            .border(1.dp, StudioOutline, RoundedCornerShape(18.dp))
            .clickable(onClick = onWatch),
    ) {
        if (clip.mediaSourceType == "sample") {
            AsyncImage(
                model = resId,
                contentDescription = clip.title,
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(listOf(Color(0xFF1E2235), Color(0xFF0D1420)))
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Mic, contentDescription = null, tint = SyncCyan, modifier = Modifier.size(36.dp))
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.25f), Color.Transparent, Color.Black.copy(alpha = 0.88f))
                    )
                )
        )

        // Category + Audio Status
        Surface(
            color = Color.Black.copy(alpha = 0.6f),
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp),
        ) {
            Text(
                text = if (clip.hasOriginalAudio) "#${clip.category}" else "TEMPLATE",
                fontFamily = MonoFont,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = if (clip.hasOriginalAudio) SyncCyan else OriginalAmber,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }

        // Quick Dub button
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
                    .clickable(onClick = onDub),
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

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp),
        ) {
            Text(
                text = clip.title,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = DisplayFont,
                color = StudioTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Layers, contentDescription = null, tint = SyncCyan, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "$dubCount dubs • @${clip.creatorHandle}",
                    fontFamily = MonoFont,
                    fontSize = 10.sp,
                    color = StudioTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
