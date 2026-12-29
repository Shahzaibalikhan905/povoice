package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ReVoiceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    // --- Profile ---

    suspend fun ensureUserProfile(): Result<PublicProfile> {
        var path = "users"
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Not signed in")
            val uid = user.uid
            val defaultName = (user.displayName?.takeIf { it.isNotBlank() } ?: "Creator").take(60)
            val rawHandle = defaultName.lowercase().replace(Regex("[^a-z0-9_]"), "_").trim('_')
            val defaultHandle = (rawHandle.ifBlank { "creator_${uid.take(5)}" }).take(28)
            val avatarColor = AVATAR_COLORS[kotlin.math.abs(uid.hashCode()) % AVATAR_COLORS.size]

            val privateRef = db.collection("users").document(uid)
            val publicRef = db.collection("publicProfiles").document(uid)
            path = privateRef.path

            val existingPrivate = privateRef.get().await()
            if (!existingPrivate.exists()) {
                val privatePayload = mapOf(
                    "userId" to uid,
                    "email" to user.email,
                    "displayName" to defaultName,
                    "handle" to defaultHandle,
                    "bio" to "Re-voicing viral clips one tap at a time.",
                    "avatarColorHex" to avatarColor,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                privateRef.set(privatePayload).await()
            }

            val existingPublic = publicRef.get().await()
            val profile = if (!existingPublic.exists()) {
                val publicPayload = mapOf(
                    "userId" to uid,
                    "visibility" to "public",
                    "displayName" to defaultName,
                    "handle" to defaultHandle,
                    "bio" to "Re-voicing viral clips one tap at a time.",
                    "avatarColorHex" to avatarColor,
                    "followersCount" to 0L,
                    "dubsCount" to 0L,
                    "likesCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                publicRef.set(publicPayload).await()
                PublicProfile(
                    id = uid,
                    userId = uid,
                    visibility = "public",
                    displayName = defaultName,
                    handle = defaultHandle,
                    bio = "Re-voicing viral clips one tap at a time.",
                    avatarColorHex = avatarColor,
                )
            } else {
                existingPublic.toObject(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: PublicProfile(id = uid, userId = uid, displayName = defaultName, handle = defaultHandle)
            }
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observePublicProfile(userId: String): Flow<PublicProfile?> =
        db.collection("publicProfiles").document(userId)
            .snapshots()
            .map { it.toObject(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                val fsError = unwrapFirestoreError(error)
                if (fsError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(fsError ?: error, OperationType.GET, "publicProfiles/$userId")
                }
                throw error
            }

    suspend fun updateProfile(displayName: String, handle: String, bio: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().take(60).ifBlank { "Creator" }
            val cleanHandle = handle.trim().lowercase().replace(Regex("[^a-z0-9_.]"), "_").take(32).ifBlank { "creator" }
            val cleanBio = bio.trim().take(200)
            path = "users/$uid"
            val batch = db.batch()
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "displayName" to cleanName,
                    "handle" to cleanHandle,
                    "bio" to cleanBio,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.update(
                db.collection("publicProfiles").document(uid),
                mapOf(
                    "displayName" to cleanName,
                    "handle" to cleanHandle,
                    "bio" to cleanBio,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Seed realistic sample videos + community dubs once if feed is empty ---

    suspend fun seedSamplesIfNeeded(profile: PublicProfile): Result<Unit> {
        var path = "videos"
        return try {
            val uid = requireUserId()
            val existingSnap = db.collection("videos")
                .whereEqualTo("visibility", "public")
                .limit(1)
                .get()
                .await()
            if (!existingSnap.isEmpty) {
                // Update any existing user-owned sample seed docs to 15s Pakistani drama metadata (keeping immutable mediaKey)
                val dramaUpdates = mapOf(
                    "sample_cat_balloon" to mapOf(
                        "title" to "Haveli Ka Faisla",
                        "caption" to "Intense solo dialogue scene! Tap Dub aur apni aawaz mein hero dialogue bolo.",
                        "category" to "Roast",
                        "hashtags" to listOf("Roast", "Challenges", "ReVoice"),
                        "durationMs" to 15000L,
                        "hasOriginalAudio" to true,
                        "characterCount" to 1L,
                        "characterLabels" to listOf("Main"),
                    ),
                    "sample_chef_wok" to mapOf(
                        "title" to "Lahore Ki Baarish",
                        "caption" to "Emotional solo rain monologue! Original OST suno ya apni poetry dub karo.",
                        "category" to "Poetry",
                        "hashtags" to listOf("Poetry", "Commentary", "ReVoice"),
                        "durationMs" to 15000L,
                        "hasOriginalAudio" to true,
                        "characterCount" to 1L,
                        "characterLabels" to listOf("Main"),
                    ),
                    "sample_rain_neon" to mapOf(
                        "title" to "Chai Par Shikwa",
                        "caption" to "2-character Pakistani drama rooftop scene! Sun ke Boy ya Girl voice dub karo.",
                        "category" to "Commentary",
                        "hashtags" to listOf("Commentary", "Challenges", "ReVoice"),
                        "durationMs" to 15000L,
                        "hasOriginalAudio" to true,
                        "characterCount" to 2L,
                        "characterLabels" to listOf("Boy", "Girl"),
                    ),
                    "sample_duck_prank" to mapOf(
                        "title" to "Mehndi Ka Hangama",
                        "caption" to "Funny biryani mehndi scene (2 characters)! Boy ya Girl voice select karke dub karo.",
                        "category" to "Funny",
                        "hashtags" to listOf("Funny", "Pranks", "ReVoice"),
                        "durationMs" to 15000L,
                        "hasOriginalAudio" to true,
                        "characterCount" to 2L,
                        "characterLabels" to listOf("Boy", "Girl"),
                    ),
                )
                for ((sampleId, fields) in dramaUpdates) {
                    val docRef = db.collection("videos").document(sampleId)
                    val snap = docRef.get().await()
                    if (snap.exists() && snap.getString("userId") == uid) {
                        val existingTitle = snap.getString("title") ?: ""
                        val dur = snap.getLong("durationMs") ?: 0L
                        if (existingTitle != fields["title"] || dur != 15000L) {
                            docRef.update(fields + ("updatedAt" to FieldValue.serverTimestamp())).await()
                        }
                    }
                }
                return Result.success(Unit)
            }

            val seedVideos = listOf(
                Triple(
                    "sample_cat_balloon",
                    mapOf(
                        "userId" to uid,
                        "visibility" to "public",
                        "creatorHandle" to "cat_cinema",
                        "creatorDisplayName" to "Cat Cinema",
                        "creatorAvatarColorHex" to "#FF2D55",
                        "title" to "Haveli Ka Faisla",
                        "caption" to "Intense solo dialogue scene! Tap Dub aur apni aawaz mein hero dialogue bolo.",
                        "category" to "Roast",
                        "hashtags" to listOf("Roast", "Challenges", "ReVoice"),
                        "mediaSourceType" to "sample",
                        "mediaKey" to "drama_haveli",
                        "storagePath" to "videos/seed/drama_haveli_monologue.mp4",
                        "durationMs" to 15000L,
                        "hasOriginalAudio" to true,
                        "sampleAudioPreset" to "comedy_bounce",
                        "likesCount" to 1420L,
                        "dubsCount" to 2L,
                        "commentsCount" to 2L,
                        "characterCount" to 1L,
                        "characterLabels" to listOf("Main"),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                    listOf(
                        "sample_dub_cat_1" to mapOf(
                            "videoId" to "sample_cat_balloon",
                            "userId" to uid,
                            "visibility" to "public",
                            "creatorHandle" to "zack_voices",
                            "creatorDisplayName" to "Zack Moore",
                            "creatorAvatarColorHex" to "#00E5C3",
                            "caption" to "POV: The balloon owes me three treats and thinks I forgot.",
                            "category" to "Funny",
                            "hashtags" to listOf("Funny", "Voiceover"),
                            "audioSourceType" to "sample_dub",
                            "audioUri" to "comedy_bounce",
                            "storagePath" to "dubs/sample_cat_balloon/sample_dub_cat_1.m4a",
                            "audioOffsetMs" to 40L,
                            "trimStartMs" to 0L,
                            "trimEndMs" to 15000L,
                            "durationMs" to 15000L,
                            "originalAudioRemoved" to true,
                            "originalMixVolume" to 0.0,
                            "waveformPeaks" to defaultSeedWaveform(1),
                            "likesCount" to 890L,
                            "commentsCount" to 0L,
                            "characterRole" to "single",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                        "sample_dub_cat_2" to mapOf(
                            "videoId" to "sample_cat_balloon",
                            "userId" to uid,
                            "visibility" to "public",
                            "creatorHandle" to "nina_drama",
                            "creatorDisplayName" to "Nina Park",
                            "creatorAvatarColorHex" to "#7C5CFF",
                            "caption" to "David Attenborough voiceover attempt #47.",
                            "category" to "Commentary",
                            "hashtags" to listOf("Commentary", "Funny"),
                            "audioSourceType" to "sample_dub",
                            "audioUri" to "rain_lofi",
                            "storagePath" to "dubs/sample_cat_balloon/sample_dub_cat_2.m4a",
                            "audioOffsetMs" to -60L,
                            "trimStartMs" to 0L,
                            "trimEndMs" to 15000L,
                            "durationMs" to 15000L,
                            "originalAudioRemoved" to true,
                            "originalMixVolume" to 0.0,
                            "waveformPeaks" to defaultSeedWaveform(2),
                            "likesCount" to 412L,
                            "commentsCount" to 0L,
                            "characterRole" to "single",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                ),
                Triple(
                    "sample_chef_wok",
                    mapOf(
                        "userId" to uid,
                        "visibility" to "public",
                        "creatorHandle" to "wok_master",
                        "creatorDisplayName" to "Kenji Sato",
                        "creatorAvatarColorHex" to "#FFB800",
                        "title" to "Lahore Ki Baarish",
                        "caption" to "Emotional solo rain monologue! Original OST suno ya apni poetry dub karo.",
                        "category" to "Poetry",
                        "hashtags" to listOf("Poetry", "Commentary", "ReVoice"),
                        "mediaSourceType" to "sample",
                        "mediaKey" to "drama_rain",
                        "storagePath" to "videos/seed/drama_lahore_rain.mp4",
                        "durationMs" to 15000L,
                        "hasOriginalAudio" to true,
                        "sampleAudioPreset" to "kitchen_beat",
                        "likesCount" to 2180L,
                        "dubsCount" to 1L,
                        "commentsCount" to 1L,
                        "characterCount" to 1L,
                        "characterLabels" to listOf("Main"),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                    listOf(
                        "sample_dub_chef_1" to mapOf(
                            "videoId" to "sample_chef_wok",
                            "userId" to uid,
                            "visibility" to "public",
                            "creatorHandle" to "roast_hq",
                            "creatorDisplayName" to "Samira Ali",
                            "creatorAvatarColorHex" to "#FF2D55",
                            "caption" to "When the recipe says 'medium heat' and you choose chaos.",
                            "category" to "Roast",
                            "hashtags" to listOf("Roast", "Funny"),
                            "audioSourceType" to "sample_dub",
                            "audioUri" to "kitchen_beat",
                            "storagePath" to "dubs/sample_chef_wok/sample_dub_chef_1.m4a",
                            "audioOffsetMs" to 0L,
                            "trimStartMs" to 0L,
                            "trimEndMs" to 15000L,
                            "durationMs" to 15000L,
                            "originalAudioRemoved" to true,
                            "originalMixVolume" to 0.0,
                            "waveformPeaks" to defaultSeedWaveform(3),
                            "likesCount" to 1245L,
                            "commentsCount" to 0L,
                            "characterRole" to "single",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                ),
                Triple(
                    "sample_rain_neon",
                    mapOf(
                        "userId" to uid,
                        "visibility" to "public",
                        "creatorHandle" to "midnight_frame",
                        "creatorDisplayName" to "Ren Takahashi",
                        "creatorAvatarColorHex" to "#38BDF8",
                        "title" to "Chai Par Shikwa",
                        "caption" to "2-character Pakistani drama rooftop scene! Sun ke Boy ya Girl voice dub karo.",
                        "category" to "Commentary",
                        "hashtags" to listOf("Commentary", "Challenges", "ReVoice"),
                        "mediaSourceType" to "sample",
                        "mediaKey" to "drama_chai",
                        "storagePath" to "videos/seed/drama_chai_confrontation.mp4",
                        "durationMs" to 15000L,
                        "hasOriginalAudio" to true,
                        "sampleAudioPreset" to "rain_lofi",
                        "likesCount" to 3050L,
                        "dubsCount" to 1L,
                        "commentsCount" to 1L,
                        "characterCount" to 2L,
                        "characterLabels" to listOf("Boy", "Girl"),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                    listOf(
                        "sample_dub_rain_1" to mapOf(
                            "videoId" to "sample_rain_neon",
                            "userId" to uid,
                            "visibility" to "public",
                            "creatorHandle" to "verse_flow",
                            "creatorDisplayName" to "Elena Cross",
                            "creatorAvatarColorHex" to "#00E5C3",
                            "caption" to "Six lines about chasing trains and quiet neon streets.",
                            "category" to "Poetry",
                            "hashtags" to listOf("Poetry", "Voiceover"),
                            "audioSourceType" to "sample_dub",
                            "audioUri" to "rain_lofi",
                            "storagePath" to "dubs/sample_rain_neon/sample_dub_rain_1.m4a",
                            "audioOffsetMs" to 120L,
                            "trimStartMs" to 0L,
                            "trimEndMs" to 15000L,
                            "durationMs" to 15000L,
                            "originalAudioRemoved" to false,
                            "originalMixVolume" to 0.25,
                            "waveformPeaks" to defaultSeedWaveform(4),
                            "likesCount" to 960L,
                            "commentsCount" to 0L,
                            "characterRole" to "girl",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                ),
                Triple(
                    "sample_duck_prank",
                    mapOf(
                        "userId" to uid,
                        "visibility" to "public",
                        "creatorHandle" to "goldie_pranks",
                        "creatorDisplayName" to "Liam Brooks",
                        "creatorAvatarColorHex" to "#FB7185",
                        "title" to "Mehndi Ka Hangama",
                        "caption" to "Funny biryani mehndi scene (2 characters)! Boy ya Girl voice select karke dub karo.",
                        "category" to "Funny",
                        "hashtags" to listOf("Funny", "Pranks", "ReVoice"),
                        "mediaSourceType" to "sample",
                        "mediaKey" to "drama_mehndi",
                        "storagePath" to "videos/seed/drama_mehndi_comedy.mp4",
                        "durationMs" to 15000L,
                        "hasOriginalAudio" to true,
                        "sampleAudioPreset" to "prank_sting",
                        "likesCount" to 1765L,
                        "dubsCount" to 1L,
                        "commentsCount" to 0L,
                        "characterCount" to 2L,
                        "characterLabels" to listOf("Boy", "Girl"),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                    listOf(
                        "sample_dub_prank_1" to mapOf(
                            "videoId" to "sample_duck_prank",
                            "userId" to uid,
                            "visibility" to "public",
                            "creatorHandle" to profile.handle.ifBlank { "comedy_lab" },
                            "creatorDisplayName" to profile.displayName.ifBlank { "Comedy Lab" },
                            "creatorAvatarColorHex" to "#FFB800",
                            "caption" to "Sir... do you pay bills in this living room or just squeak?",
                            "category" to "Pranks",
                            "hashtags" to listOf("Pranks", "Funny"),
                            "audioSourceType" to "sample_dub",
                            "audioUri" to "prank_sting",
                            "storagePath" to "dubs/sample_duck_prank/sample_dub_prank_1.m4a",
                            "audioOffsetMs" to 0L,
                            "trimStartMs" to 0L,
                            "trimEndMs" to 15000L,
                            "durationMs" to 15000L,
                            "originalAudioRemoved" to true,
                            "originalMixVolume" to 0.0,
                            "waveformPeaks" to defaultSeedWaveform(5),
                            "likesCount" to 634L,
                            "commentsCount" to 0L,
                            "characterRole" to "boy",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                ),
            )

            // Commit parent videos first so dubs pass exists() relational rule check
            val videoBatch = db.batch()
            seedVideos.forEach { (vidId, payload, _) ->
                videoBatch.set(db.collection("videos").document(vidId), payload)
            }
            videoBatch.commit().await()

            val dubBatch = db.batch()
            seedVideos.forEach { (_, _, dubs) ->
                dubs.forEach { (dubId, payload) ->
                    dubBatch.set(db.collection("dubs").document(dubId), payload)
                }
            }
            dubBatch.commit().await()

            // Add starter comments so the Comments sheet feels alive immediately
            val commentBatch = db.batch()
            commentBatch.set(
                db.collection("comments").document("seed_comment_1"),
                mapOf(
                    "targetType" to "video",
                    "targetId" to "sample_cat_balloon",
                    "videoId" to "sample_cat_balloon",
                    "userId" to uid,
                    "visibility" to "public",
                    "authorHandle" to "zack_voices",
                    "authorAvatarColorHex" to "#00E5C3",
                    "commentType" to "text",
                    "text" to "Stripping the original audio made this 10x easier to time!",
                    "voiceDurationMs" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            commentBatch.set(
                db.collection("comments").document("seed_comment_2"),
                mapOf(
                    "targetType" to "video",
                    "targetId" to "sample_cat_balloon",
                    "videoId" to "sample_cat_balloon",
                    "userId" to uid,
                    "visibility" to "public",
                    "authorHandle" to "nina_drama",
                    "authorAvatarColorHex" to "#7C5CFF",
                    "commentType" to "text",
                    "text" to "Try +80ms offset if you deliver the punchline right as he blinks.",
                    "voiceDurationMs" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            commentBatch.commit().await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Videos ---

    fun observePublicVideos(): Flow<List<VideoClip>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("videos")
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(VideoClip::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsError = unwrapFirestoreError(error)
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, "videos")
                    }
                    throw error
                }
        )
    }

    suspend fun publishVideo(
        profile: PublicProfile,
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
    ): Result<String> {
        var path = "videos"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("videos").document()
            path = docRef.path
            val safeCategory = if (category in DUB_CATEGORIES) category else "Funny"
            val cleanTags = hashtags.map { it.removePrefix("#").trim().take(40) }
                .filter { it.isNotBlank() }
                .distinct()
                .take(8)
            val safeCharCount = if (characterCount >= 2L) 2L else 1L
            val safeLabels = if (safeCharCount == 2L) listOf("Boy", "Girl") else listOf("Main")
            val payload = mapOf(
                "userId" to uid,
                "visibility" to "public",
                "creatorHandle" to profile.handle.ifBlank { "creator" }.take(40),
                "creatorDisplayName" to profile.displayName.ifBlank { "Creator" }.take(60),
                "creatorAvatarColorHex" to profile.avatarColorHex.ifBlank { "#FF2D55" },
                "title" to title.trim().ifBlank { "Untitled Clip" }.take(100),
                "caption" to caption.trim().take(300),
                "category" to safeCategory,
                "hashtags" to cleanTags,
                "mediaSourceType" to mediaSourceType,
                "mediaKey" to mediaKey.take(500),
                "storagePath" to "videos/$uid/${docRef.id}.mp4",
                "durationMs" to durationMs.coerceIn(1000L, 180000L),
                "hasOriginalAudio" to hasOriginalAudio,
                "sampleAudioPreset" to sampleAudioPreset.take(40),
                "likesCount" to 0L,
                "dubsCount" to 0L,
                "commentsCount" to 0L,
                "characterCount" to safeCharCount,
                "characterLabels" to safeLabels,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Dubs ---

    fun observeAllPublicDubs(): Flow<List<DubEntry>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("dubs")
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(DubEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.likesCount }
                }
                .catch { error ->
                    val fsError = unwrapFirestoreError(error)
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, "dubs")
                    }
                    throw error
                }
        )
    }

    suspend fun publishDub(
        profile: PublicProfile,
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
    ): Result<DubEntry> {
        var path = "dubs"
        return try {
            val uid = requireUserId()
            val dubRef = db.collection("dubs").document()
            path = dubRef.path
            val cleanTags = hashtags.map { it.removePrefix("#").trim().take(40) }
                .filter { it.isNotBlank() }
                .distinct()
                .take(8)
            val peaksDouble = waveformPeaks.take(64).map { it.toDouble().coerceIn(0.0, 1.0) }
            val safeDuration = durationMs.coerceIn(500L, 180000L)
            val safeTrimStart = trimStartMs.coerceIn(0L, safeDuration)
            val safeTrimEnd = trimEndMs.coerceIn(safeTrimStart, safeDuration)
            val safeOffset = audioOffsetMs.coerceIn(-5000L, 5000L)
            val safeMix = if (originalAudioRemoved) 0.0 else originalMixVolume.coerceIn(0.0, 1.0)
            val safeRole = if (characterRole in listOf("single", "boy", "girl", "both")) characterRole else "single"

            val payload = mapOf(
                "videoId" to parentVideo.id,
                "userId" to uid,
                "visibility" to "public",
                "creatorHandle" to profile.handle.ifBlank { "creator" }.take(40),
                "creatorDisplayName" to profile.displayName.ifBlank { "Creator" }.take(60),
                "creatorAvatarColorHex" to profile.avatarColorHex.ifBlank { "#00E5C3" },
                "caption" to caption.trim().take(300),
                "category" to parentVideo.category.ifBlank { "Funny" },
                "hashtags" to cleanTags,
                "audioSourceType" to audioSourceType,
                "audioUri" to audioUri.take(500),
                "storagePath" to "dubs/${parentVideo.id}/${dubRef.id}.m4a",
                "audioOffsetMs" to safeOffset,
                "trimStartMs" to safeTrimStart,
                "trimEndMs" to safeTrimEnd,
                "durationMs" to safeDuration,
                "originalAudioRemoved" to originalAudioRemoved,
                "originalMixVolume" to safeMix,
                "waveformPeaks" to peaksDouble,
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "characterRole" to safeRole,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            dubRef.set(payload).await()

            // Increment parent video's dubsCount
            db.collection("videos").document(parentVideo.id)
                .update(
                    mapOf(
                        "dubsCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()

            // Increment user's public profile dubsCount
            db.collection("publicProfiles").document(uid)
                .update(
                    mapOf(
                        "dubsCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()

            Result.success(
                DubEntry(
                    id = dubRef.id,
                    videoId = parentVideo.id,
                    userId = uid,
                    creatorHandle = profile.handle,
                    creatorDisplayName = profile.displayName,
                    creatorAvatarColorHex = profile.avatarColorHex,
                    caption = caption.trim(),
                    category = parentVideo.category,
                    hashtags = cleanTags,
                    audioSourceType = audioSourceType,
                    audioUri = audioUri,
                    storagePath = "dubs/${parentVideo.id}/${dubRef.id}.m4a",
                    audioOffsetMs = safeOffset,
                    trimStartMs = safeTrimStart,
                    trimEndMs = safeTrimEnd,
                    durationMs = safeDuration,
                    originalAudioRemoved = originalAudioRemoved,
                    originalMixVolume = safeMix,
                    waveformPeaks = peaksDouble,
                    characterRole = safeRole,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Likes, Bookmarks, Following ---

    fun observeUserLikes(userId: String): Flow<Set<String>> =
        db.collection("users").document(userId).collection("likes")
            .snapshots()
            .map { snapshot -> snapshot.documents.map { it.id }.toSet() }
            .catch { error ->
                val fsError = unwrapFirestoreError(error)
                if (fsError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(fsError ?: error, OperationType.LIST, "users/$userId/likes")
                }
                throw error
            }

    fun observeUserBookmarks(userId: String): Flow<Set<String>> =
        db.collection("users").document(userId).collection("bookmarks")
            .snapshots()
            .map { snapshot -> snapshot.documents.map { it.id }.toSet() }
            .catch { error ->
                val fsError = unwrapFirestoreError(error)
                if (fsError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(fsError ?: error, OperationType.LIST, "users/$userId/bookmarks")
                }
                throw error
            }

    fun observeUserFollowing(userId: String): Flow<Set<String>> =
        db.collection("users").document(userId).collection("following")
            .snapshots()
            .map { snapshot -> snapshot.documents.map { it.id }.toSet() }
            .catch { error ->
                val fsError = unwrapFirestoreError(error)
                if (fsError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(fsError ?: error, OperationType.LIST, "users/$userId/following")
                }
                throw error
            }

    suspend fun toggleLike(
        targetType: String,
        targetId: String,
        currentlyLiked: Boolean,
    ): Result<Unit> {
        var path = "likes"
        return try {
            val uid = requireUserId()
            val likeDocId = "${targetType}_$targetId"
            val likeRef = db.collection("users").document(uid).collection("likes").document(likeDocId)
            val targetCollection = if (targetType == "dub") "dubs" else "videos"
            val targetRef = db.collection(targetCollection).document(targetId)
            path = likeRef.path

            if (currentlyLiked) {
                likeRef.delete().await()
                targetRef.update(
                    mapOf(
                        "likesCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                likeRef.set(
                    mapOf(
                        "targetType" to targetType,
                        "targetId" to targetId,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                targetRef.update(
                    mapOf(
                        "likesCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleBookmark(
        videoId: String,
        dubId: String?,
        currentlyBookmarked: Boolean,
    ): Result<Unit> {
        var path = "bookmarks"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("bookmarks").document(videoId)
            path = ref.path
            if (currentlyBookmarked) {
                ref.delete().await()
            } else {
                val payload = mapOf(
                    "videoId" to videoId,
                    "dubId" to dubId,
                    "createdAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleFollow(
        targetUserId: String,
        targetHandle: String,
        currentlyFollowing: Boolean,
    ): Result<Unit> {
        var path = "following"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("following").document(targetUserId)
            path = ref.path
            if (currentlyFollowing) {
                ref.delete().await()
            } else {
                ref.set(
                    mapOf(
                        "targetUserId" to targetUserId,
                        "targetHandle" to targetHandle.take(40).ifBlank { "creator" },
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Comments ---

    fun observeComments(videoId: String): Flow<List<CommentEntry>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("comments")
                .whereEqualTo("visibility", "public")
                .whereEqualTo("videoId", videoId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CommentEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsError = unwrapFirestoreError(error)
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, "comments")
                    }
                    throw error
                }
        )
    }

    suspend fun addComment(
        profile: PublicProfile,
        videoId: String,
        targetType: String,
        targetId: String,
        commentType: String,
        text: String,
        voiceAudioUri: String? = null,
        voiceDurationMs: Long = 0L,
    ): Result<Unit> {
        var path = "comments"
        return try {
            val uid = requireUserId()
            val ref = db.collection("comments").document()
            path = ref.path
            val payload = mapOf(
                "targetType" to targetType,
                "targetId" to targetId,
                "videoId" to videoId,
                "userId" to uid,
                "visibility" to "public",
                "authorHandle" to profile.handle.ifBlank { "creator" }.take(40),
                "authorAvatarColorHex" to profile.avatarColorHex.ifBlank { "#FF2D55" },
                "commentType" to commentType,
                "text" to text.trim().take(400),
                "voiceAudioUri" to voiceAudioUri?.take(500),
                "voiceDurationMs" to voiceDurationMs.coerceIn(0L, 60000L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            ref.set(payload).await()

            val targetCol = if (targetType == "dub") "dubs" else "videos"
            db.collection(targetCol).document(targetId)
                .update(
                    mapOf(
                        "commentsCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Reports / Moderation ---

    suspend fun submitReport(
        targetType: String,
        targetId: String,
        reason: String,
        details: String,
    ): Result<Unit> {
        var path = "reports"
        return try {
            val uid = requireUserId()
            val ref = db.collection("reports").document()
            path = ref.path
            val safeReason = if (reason in REPORT_REASONS) reason else "Other"
            ref.set(
                mapOf(
                    "reporterId" to uid,
                    "targetType" to targetType,
                    "targetId" to targetId,
                    "reason" to safeReason,
                    "details" to details.trim().take(500),
                    "status" to "open",
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
}
