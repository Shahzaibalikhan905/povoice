package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults.SecondaryIndicator
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.UiState
import com.example.data.formatCount
import com.example.data.formatOffsetMs
import com.example.ui.ReVoiceViewModel
import com.example.ui.components.AvatarBadge
import com.example.ui.components.WaveformBars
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
fun ProfileScreen(
    viewModel: ReVoiceViewModel,
    onSignOut: () -> Unit,
) {
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val videosState by viewModel.videosState.collectAsStateWithLifecycle()
    val dubsState by viewModel.dubsState.collectAsStateWithLifecycle()
    val userLikes by viewModel.userLikes.collectAsStateWithLifecycle()
    val userBookmarks by viewModel.userBookmarks.collectAsStateWithLifecycle()

    val allVideos = (videosState as? UiState.Success)?.data.orEmpty()
    val allDubs = (dubsState as? UiState.Success)?.data.orEmpty()

    val myTemplates = remember(allVideos, profile.userId) {
        allVideos.filter { it.userId == profile.userId }
    }
    val myDubs = remember(allDubs, profile.userId) {
        allDubs.filter { it.userId == profile.userId }
    }
    val likedVideos = remember(allVideos, userLikes) {
        allVideos.filter { userLikes.contains("video_${it.id}") }
    }
    val likedDubs = remember(allDubs, userLikes) {
        allDubs.filter { userLikes.contains("dub_${it.id}") }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showEditDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        // Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "@${profile.handle}",
                style = MaterialTheme.typography.titleLarge,
                fontFamily = DisplayFont,
                color = StudioTextPrimary,
            )
            Row {
                IconButton(onClick = { showEditDialog = true }, modifier = Modifier.testTag("edit_profile_button")) {
                    Icon(Icons.Filled.Edit, contentDescription = "Edit profile", tint = StudioTextPrimary)
                }
                IconButton(onClick = onSignOut, modifier = Modifier.testTag("sign_out_button")) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out", tint = PulseCoral)
                }
            }
        }

        // Creator Identity
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AvatarBadge(
                handle = profile.handle,
                colorHex = profile.avatarColorHex,
                size = 78.dp,
                borderColor = SyncCyan,
                borderWidth = 2.5.dp,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = profile.displayName,
                style = MaterialTheme.typography.headlineMedium,
                color = StudioTextPrimary,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = profile.bio.ifBlank { "Tap Edit to add your creator bio." },
                style = MaterialTheme.typography.bodyMedium,
                color = StudioTextSecondary,
            )
            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                StatPill("Templates", "${myTemplates.size}")
                StatPill("Dubs", "${myDubs.size}")
                StatPill("Saved", "${userBookmarks.size}")
                StatPill("Liked", "${likedVideos.size + likedDubs.size}")
            }
        }

        Spacer(Modifier.height(18.dp))

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = StudioSurface,
            contentColor = SyncCyan,
            indicator = { tabPositions ->
                if (selectedTab < tabPositions.size) {
                    SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        color = SyncCyan,
                    )
                }
            },
        ) {
            listOf("Templates", "Dubs", "Liked").forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = {
                        Text(
                            text = label,
                            color = if (selectedTab == idx) SyncCyan else StudioTextSecondary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    },
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (selectedTab) {
                0 -> {
                    if (myTemplates.isEmpty()) {
                        item { EmptyTabCard("No uploaded templates yet. Tap Upload to add your first clip.") }
                    } else {
                        items(myTemplates, key = { it.id }) { clip ->
                            Surface(
                                color = StudioSurfaceVariant,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, StudioOutline, RoundedCornerShape(16.dp))
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { viewModel.jumpToVideoInFeed(clip.id) },
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Filled.VideoLibrary, contentDescription = null, tint = OriginalAmber)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(clip.title, style = MaterialTheme.typography.titleMedium, color = StudioTextPrimary)
                                        Text(
                                            text = "#${clip.category} • ${clip.dubsCount} dubs • ${formatCount(clip.likesCount)} likes",
                                            fontFamily = MonoFont,
                                            fontSize = 10.sp,
                                            color = StudioTextSecondary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    if (myDubs.isEmpty()) {
                        item { EmptyTabCard("No dubs created yet. Tap Dub This on any video in the feed!") }
                    } else {
                        items(myDubs, key = { it.id }) { dub ->
                            Surface(
                                color = StudioSurfaceVariant,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, StudioOutline, RoundedCornerShape(16.dp))
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { viewModel.jumpToVideoInFeed(dub.videoId, dub = dub) },
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = SyncCyan)
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = dub.caption.ifBlank { "Voiceover Dub" },
                                                style = MaterialTheme.typography.titleMedium,
                                                color = StudioTextPrimary,
                                                maxLines = 1,
                                            )
                                            Text(
                                                text = "Offset ${formatOffsetMs(dub.audioOffsetMs)} • ${formatCount(dub.likesCount)} likes",
                                                fontFamily = MonoFont,
                                                fontSize = 10.sp,
                                                color = SyncCyan,
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    WaveformBars(
                                        peaks = dub.waveformPeaks.map { it.toFloat() },
                                        activeColor = SyncCyan,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(24.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                2 -> {
                    if (likedVideos.isEmpty() && likedDubs.isEmpty()) {
                        item { EmptyTabCard("Heart clips or dubs in the feed to save them here.") }
                    } else {
                        items(likedVideos, key = { "lv_${it.id}" }) { clip ->
                            Surface(
                                color = StudioSurfaceVariant,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.jumpToVideoInFeed(clip.id) },
                            ) {
                                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(clip.title, style = MaterialTheme.typography.titleMedium, color = StudioTextPrimary, modifier = Modifier.weight(1f))
                                    Text("VIDEO", fontFamily = MonoFont, fontSize = 10.sp, color = OriginalAmber)
                                }
                            }
                        }
                        items(likedDubs, key = { "ld_${it.id}" }) { dub ->
                            Surface(
                                color = StudioSurfaceVariant,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.jumpToVideoInFeed(dub.videoId, dub = dub) },
                            ) {
                                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(dub.caption.ifBlank { "@${dub.creatorHandle} dub" }, style = MaterialTheme.typography.titleMedium, color = StudioTextPrimary, modifier = Modifier.weight(1f))
                                    Text("DUB", fontFamily = MonoFont, fontSize = 10.sp, color = SyncCyan)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        var name by remember { mutableStateOf(profile.displayName) }
        var handle by remember { mutableStateOf(profile.handle) }
        var bio by remember { mutableStateOf(profile.bio) }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            containerColor = StudioSurface,
            title = { Text("Edit Profile", fontFamily = DisplayFont, color = StudioTextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { if (it.length <= 60) name = it }, label = { Text("Display Name") }, singleLine = true)
                    OutlinedTextField(value = handle, onValueChange = { if (it.length <= 32) handle = it }, label = { Text("Handle") }, singleLine = true)
                    OutlinedTextField(value = bio, onValueChange = { if (it.length <= 200) bio = it }, label = { Text("Bio") }, maxLines = 3)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateProfile(name, handle, bio)
                        showEditDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SyncCyan, contentColor = VoidBlack),
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text("Cancel", color = StudioTextSecondary) }
            },
        )
    }
}

@Composable
private fun StatPill(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = MaterialTheme.typography.titleLarge, fontFamily = DisplayFont, color = StudioTextPrimary)
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = StudioTextSecondary)
    }
}

@Composable
private fun EmptyTabCard(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 40.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = message, color = StudioTextSecondary, style = MaterialTheme.typography.bodyLarge)
    }
}
