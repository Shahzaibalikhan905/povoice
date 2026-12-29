package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ActiveTrack
import com.example.data.CommentEntry
import com.example.data.DubEntry
import com.example.data.PublicProfile
import com.example.data.ReVoiceRepository
import com.example.data.UiState
import com.example.data.VideoClip
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppTab { FEED, DISCOVER, UPLOAD, PROFILE }

private const val VM_TAG = "ReVoiceVM"
private const val STOP_TIMEOUT_MS = 5000L

class ReVoiceViewModel(
    private val repository: ReVoiceRepository,
    val currentUserId: String,
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(AppTab.FEED)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _selectedCategory = MutableStateFlow("All")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _activeTracks = MutableStateFlow<Map<String, ActiveTrack>>(emptyMap())
    val activeTracks: StateFlow<Map<String, ActiveTrack>> = _activeTracks.asStateFlow()

    private val _dubStudioVideo = MutableStateFlow<VideoClip?>(null)
    val dubStudioVideo: StateFlow<VideoClip?> = _dubStudioVideo.asStateFlow()

    private val _dubStudioRole = MutableStateFlow("single")
    val dubStudioRole: StateFlow<String> = _dubStudioRole.asStateFlow()

    private val _profile = MutableStateFlow(
        PublicProfile(
            id = currentUserId,
            userId = currentUserId,
            displayName = "Creator",
            handle = "creator",
            avatarColorHex = "#FF2D55",
        )
    )
    val profile: StateFlow<PublicProfile> = _profile.asStateFlow()

    private val _focusedVideoId = MutableStateFlow<String?>(null)
    val focusedVideoId: StateFlow<String?> = _focusedVideoId.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    val videosState: StateFlow<UiState<List<VideoClip>>> = repository.observePublicVideos()
        .map<List<VideoClip>, UiState<List<VideoClip>>> { UiState.Success(it) }
        .catch { error ->
            val fsError = unwrapFirestoreError(error)
            if (fsError == null && error is CancellationException) throw error
            val root = fsError ?: error
            Log.w(VM_TAG, "Error observing videos", root)
            emit(UiState.Error(root.message ?: "Unable to load video feed"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val dubsState: StateFlow<UiState<List<DubEntry>>> = repository.observeAllPublicDubs()
        .map<List<DubEntry>, UiState<List<DubEntry>>> { UiState.Success(it) }
        .catch { error ->
            val fsError = unwrapFirestoreError(error)
            if (fsError == null && error is CancellationException) throw error
            val root = fsError ?: error
            Log.w(VM_TAG, "Error observing dubs", root)
            emit(UiState.Error(root.message ?: "Unable to load dubs"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val dubsByVideo: StateFlow<Map<String, List<DubEntry>>> = dubsState
        .map { state ->
            when (state) {
                is UiState.Success -> state.data.groupBy { it.videoId }
                    .mapValues { (_, list) -> list.sortedByDescending { it.likesCount } }
                else -> emptyMap()
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyMap())

    val filteredVideos: StateFlow<List<VideoClip>> = combine(videosState, selectedCategory) { state, cat ->
        when (state) {
            is UiState.Success -> {
                if (cat == "All") state.data
                else state.data.filter { it.category.equals(cat, ignoreCase = true) || it.hashtags.any { t -> t.equals(cat, ignoreCase = true) } }
            }
            else -> emptyList()
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val userLikes: StateFlow<Set<String>> = repository.observeUserLikes(currentUserId)
        .catch { error ->
            val fsError = unwrapFirestoreError(error)
            if (fsError == null && error is CancellationException) throw error
            emit(emptySet())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val userBookmarks: StateFlow<Set<String>> = repository.observeUserBookmarks(currentUserId)
        .catch { error ->
            val fsError = unwrapFirestoreError(error)
            if (fsError == null && error is CancellationException) throw error
            emit(emptySet())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val userFollowing: StateFlow<Set<String>> = repository.observeUserFollowing(currentUserId)
        .catch { error ->
            val fsError = unwrapFirestoreError(error)
            if (fsError == null && error is CancellationException) throw error
            emit(emptySet())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    init {
        viewModelScope.launch {
            val profileResult = repository.ensureUserProfile()
            profileResult.onSuccess { p ->
                _profile.value = p
                repository.seedSamplesIfNeeded(p)
            }
        }
        viewModelScope.launch {
            repository.observePublicProfile(currentUserId)
                .catch { error ->
                    val fsError = unwrapFirestoreError(error)
                    if (fsError == null && error is CancellationException) throw error
                }
                .collect { updated ->
                    if (updated != null) {
                        _profile.value = updated
                    }
                }
        }
    }

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    fun selectCategory(category: String) {
        _selectedCategory.value = category
    }

    fun toggleMute() {
        _isMuted.value = !_isMuted.value
    }

    fun setActiveTrack(videoId: String, track: ActiveTrack) {
        _activeTracks.value = _activeTracks.value.toMutableMap().apply {
            put(videoId, track)
        }
    }

    fun openDubStudio(video: VideoClip, role: String = "single") {
        _dubStudioRole.value = if (video.characterCount >= 2L && role == "single") "boy" else role
        _dubStudioVideo.value = video
    }

    fun closeDubStudio() {
        _dubStudioVideo.value = null
    }

    fun jumpToVideoInFeed(videoId: String, category: String = "All", dub: DubEntry? = null) {
        _selectedCategory.value = category
        _focusedVideoId.value = videoId
        if (dub != null) {
            setActiveTrack(videoId, ActiveTrack.Dub(dub))
        }
        _selectedTab.value = AppTab.FEED
    }

    fun consumeFocusedVideoId() {
        _focusedVideoId.value = null
    }

    fun observeCommentsForVideo(videoId: String) = repository.observeComments(videoId)
        .catch { error ->
            val fsError = unwrapFirestoreError(error)
            if (fsError == null && error is CancellationException) throw error
            emit(emptyList<CommentEntry>())
        }

    fun toggleLike(targetType: String, targetId: String) {
        val key = "${targetType}_$targetId"
        val currentlyLiked = userLikes.value.contains(key)
        viewModelScope.launch {
            repository.toggleLike(targetType, targetId, currentlyLiked)
                .onFailure { _snackbarEvents.tryEmit("Could not update like. Please try again.") }
        }
    }

    fun toggleBookmark(videoId: String, activeDubId: String?) {
        val currentlyBookmarked = userBookmarks.value.contains(videoId)
        viewModelScope.launch {
            repository.toggleBookmark(videoId, activeDubId, currentlyBookmarked)
                .onSuccess {
                    _snackbarEvents.tryEmit(if (currentlyBookmarked) "Removed from Saved" else "Saved to bookmarks")
                }
                .onFailure { _snackbarEvents.tryEmit("Could not update bookmark") }
        }
    }

    fun toggleFollow(targetUserId: String, targetHandle: String) {
        if (targetUserId == currentUserId) return
        val currentlyFollowing = userFollowing.value.contains(targetUserId)
        viewModelScope.launch {
            repository.toggleFollow(targetUserId, targetHandle, currentlyFollowing)
                .onSuccess {
                    _snackbarEvents.tryEmit(if (currentlyFollowing) "Unfollowed @$targetHandle" else "Following @$targetHandle")
                }
                .onFailure { _snackbarEvents.tryEmit("Could not update follow status") }
        }
    }

    fun addComment(
        videoId: String,
        targetType: String,
        targetId: String,
        commentType: String,
        text: String,
        voiceAudioUri: String? = null,
        voiceDurationMs: Long = 0L,
    ) {
        viewModelScope.launch {
            repository.addComment(
                profile = _profile.value,
                videoId = videoId,
                targetType = targetType,
                targetId = targetId,
                commentType = commentType,
                text = text,
                voiceAudioUri = voiceAudioUri,
                voiceDurationMs = voiceDurationMs,
            ).onSuccess {
                _snackbarEvents.tryEmit(if (commentType == "voice") "Voice comment posted!" else "Comment posted!")
            }.onFailure {
                _snackbarEvents.tryEmit("Failed to post comment")
            }
        }
    }

    fun publishDub(
        parentVideo: VideoClip,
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
        characterRole: String = "single",
    ) {
        viewModelScope.launch {
            repository.publishDub(
                profile = _profile.value,
                parentVideo = parentVideo,
                caption = caption,
                hashtags = hashtags,
                audioSourceType = audioSourceType,
                audioUri = audioUri,
                audioOffsetMs = audioOffsetMs,
                trimStartMs = trimStartMs,
                trimEndMs = trimEndMs,
                durationMs = durationMs,
                originalAudioRemoved = originalAudioRemoved,
                originalMixVolume = originalMixVolume,
                waveformPeaks = waveformPeaks,
                characterRole = characterRole,
            ).onSuccess { newDub ->
                setActiveTrack(parentVideo.id, ActiveTrack.Dub(newDub))
                _dubStudioVideo.value = null
                _focusedVideoId.value = parentVideo.id
                _selectedTab.value = AppTab.FEED
                _snackbarEvents.tryEmit("Dub published & linked to @${parentVideo.creatorHandle}'s clip!")
            }.onFailure {
                _snackbarEvents.tryEmit("Could not publish dub. Check connection and try again.")
            }
        }
    }

    fun publishVideo(
        title: String,
        caption: String,
        category: String,
        hashtags: List<String>,
        mediaSourceType: String,
        mediaKey: String,
        durationMs: Long,
        hasOriginalAudio: Boolean,
        sampleAudioPreset: String,
        characterCount: Long = 1L,
        characterLabels: List<String> = if (characterCount >= 2L) listOf("Boy", "Girl") else listOf("Main"),
    ) {
        viewModelScope.launch {
            repository.publishVideo(
                profile = _profile.value,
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
            ).onSuccess { videoId ->
                _focusedVideoId.value = videoId
                _selectedCategory.value = "All"
                _selectedTab.value = AppTab.FEED
                _snackbarEvents.tryEmit(
                    if (hasOriginalAudio) "Video published with original audio!"
                    else "Clean template published — ready for dubs!"
                )
            }.onFailure {
                _snackbarEvents.tryEmit("Could not publish video")
            }
        }
    }

    fun updateProfile(displayName: String, handle: String, bio: String) {
        viewModelScope.launch {
            repository.updateProfile(displayName, handle, bio)
                .onSuccess { _snackbarEvents.tryEmit("Profile updated") }
                .onFailure { _snackbarEvents.tryEmit("Could not update profile") }
        }
    }

    fun submitReport(targetType: String, targetId: String, reason: String, details: String) {
        viewModelScope.launch {
            repository.submitReport(targetType, targetId, reason, details)
                .onSuccess { _snackbarEvents.tryEmit("Report submitted for moderation review.") }
                .onFailure { _snackbarEvents.tryEmit("Failed to submit report") }
        }
    }

    fun emitNotice(message: String) {
        _snackbarEvents.tryEmit(message)
    }

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
}
