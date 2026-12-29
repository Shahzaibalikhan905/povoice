const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

function makeVideoPayload(userId, overrides = {}) {
  const now = pastDate();
  return {
    userId,
    visibility: "public",
    creatorHandle: "maya_dubs",
    creatorDisplayName: "Maya Lin",
    creatorAvatarColorHex: "#FF2D55",
    title: "Dramatic Balloon Cat",
    caption: "Wait for the zoom... strip the audio and give him a voice!",
    category: "Funny",
    hashtags: ["Funny", "CatTok", "ReVoice"],
    mediaSourceType: "sample",
    mediaKey: "clip_cat",
    durationMs: 12000,
    hasOriginalAudio: true,
    sampleAudioPreset: "comedy_bounce",
    likesCount: 0,
    dubsCount: 0,
    commentsCount: 0,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function makeDubPayload(userId, videoId, overrides = {}) {
  const now = pastDate();
  return {
    videoId,
    userId,
    visibility: "public",
    creatorHandle: "alex_vo",
    creatorDisplayName: "Alex Rivera",
    creatorAvatarColorHex: "#00E5C3",
    caption: "When the red balloon owes you rent",
    category: "Funny",
    hashtags: ["Funny", "Voiceover"],
    audioSourceType: "local_m4a",
    audioUri: "/data/user/0/com.aistudio.revoice.krmxpt/files/dubs/dub_1.m4a",
    storagePath: `dubs/${videoId}/dub_1.m4a`,
    audioOffsetMs: 40,
    trimStartMs: 0,
    trimEndMs: 10000,
    durationMs: 10000,
    originalAudioRemoved: true,
    originalMixVolume: 0.0,
    waveformPeaks: [0.2, 0.8, 0.6, 0.9, 0.4],
    likesCount: 0,
    commentsCount: 0,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("videos").where("visibility", "==", "public").get());
  await assertFails(unauth.collection("dubs").where("visibility", "==", "public").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("videos").doc("vid_1").set(makeVideoPayload(ALICE_UID)));
});

test("Private user profile is isolated to owner", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      displayName: "Alice",
      handle: "alice_vo",
      bio: "Voice actor",
      avatarColorHex: "#FF2D55",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).get());
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(bob.collection("users").doc(ALICE_UID).update({ bio: "hacked", updatedAt: now }));
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(100),
      updatedAt: pastDate(100),
    })
  );
});

test("Public profiles allow public reads and owner updates, plus follower +/-1", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();

  await assertSucceeds(
    alice.collection("publicProfiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      visibility: "public",
      displayName: "Alice",
      handle: "alice_vo",
      bio: "Dubbing comedy clips",
      avatarColorHex: "#FF2D55",
      followersCount: 0,
      dubsCount: 0,
      likesCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(bob.collection("publicProfiles").where("visibility", "==", "public").get());
  await assertSucceeds(bob.collection("publicProfiles").doc(ALICE_UID).update({ followersCount: 1, updatedAt: pastDate(500) }));
  await assertFails(bob.collection("publicProfiles").doc(ALICE_UID).update({ followersCount: 99, updatedAt: pastDate(500) }));
  await assertFails(bob.collection("publicProfiles").doc(ALICE_UID).update({ bio: "defaced", updatedAt: pastDate(500) }));
});

test("Videos require visibility filter on list, allow owner edit, and reject ghost/future fields", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(alice.collection("videos").doc("sample_cat").set(makeVideoPayload(ALICE_UID)));
  // Unfiltered list rejected
  await assertFails(bob.collection("videos").get());
  // Aligned filtered query succeeds
  await assertSucceeds(bob.collection("videos").where("visibility", "==", "public").get());
  // Owner can edit caption
  await assertSucceeds(
    alice.collection("videos").doc("sample_cat").update({ caption: "Updated caption", updatedAt: pastDate(100) })
  );
  // Bob cannot edit caption, can only increment likesCount by 1
  await assertFails(
    bob.collection("videos").doc("sample_cat").update({ caption: "Hijack", updatedAt: pastDate(100) })
  );
  await assertSucceeds(
    bob.collection("videos").doc("sample_cat").update({ likesCount: 1, updatedAt: pastDate(100) })
  );
  // Reject future timestamp & ghost field & @DocumentId 'id'
  await assertFails(
    alice.collection("videos").doc("bad_vid").set(makeVideoPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );
  await assertFails(
    alice.collection("videos").doc("ghost_vid").set(makeVideoPayload(ALICE_UID, { isVerified: true }))
  );
  await assertFails(
    alice.collection("videos").doc("id_vid").set(makeVideoPayload(ALICE_UID, { id: "id_vid" }))
  );
});

test("Dubs enforce existing parent videoId, sync schema, and public query filter", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  // Orphan dub fails without parent video
  await assertFails(bob.collection("dubs").doc("dub_orphan").set(makeDubPayload(BOB_UID, "missing_vid")));

  // Create parent video first
  await assertSucceeds(alice.collection("videos").doc("vid_parent").set(makeVideoPayload(ALICE_UID)));
  // Bob creates valid dub linked to vid_parent
  await assertSucceeds(bob.collection("dubs").doc("dub_1").set(makeDubPayload(BOB_UID, "vid_parent")));
  // Query matching Kotlin repository
  await assertSucceeds(
    alice.collection("dubs").where("visibility", "==", "public").where("videoId", "==", "vid_parent").get()
  );
  // Unfiltered query denied
  await assertFails(alice.collection("dubs").get());
  // Owner can nudge audioOffsetMs
  await assertSucceeds(
    bob.collection("dubs").doc("dub_1").update({ audioOffsetMs: -120, updatedAt: pastDate(100) })
  );
  // Alice cannot delete Bob's dub
  await assertFails(alice.collection("dubs").doc("dub_1").delete());
});

test("Comments, private bookmarks/likes/following, and reporter-isolated reports", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();

  await assertSucceeds(
    alice.collection("comments").doc("c_1").set({
      targetType: "video",
      targetId: "vid_1",
      videoId: "vid_1",
      userId: ALICE_UID,
      visibility: "public",
      authorHandle: "alice_vo",
      authorAvatarColorHex: "#FF2D55",
      commentType: "text",
      text: "This dub had me crying!",
      voiceDurationMs: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bob.collection("comments").where("visibility", "==", "public").where("videoId", "==", "vid_1").get()
  );

  // Private bookmarks
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("bookmarks").doc("vid_1").set({
      videoId: "vid_1",
      createdAt: now,
    })
  );
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("bookmarks").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("bookmarks").get());

  // Private likes & following
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("likes").doc("video_vid_1").set({
      targetType: "video",
      targetId: "vid_1",
      createdAt: now,
    })
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("following").doc(BOB_UID).set({
      targetUserId: BOB_UID,
      targetHandle: "bob_vo",
      createdAt: now,
    })
  );

  // Reports are reporter-isolated
  await assertSucceeds(
    alice.collection("reports").doc("rep_1").set({
      reporterId: ALICE_UID,
      targetType: "video",
      targetId: "vid_1",
      reason: "Spam",
      details: "Duplicate upload",
      status: "open",
      createdAt: now,
    })
  );
  await assertSucceeds(alice.collection("reports").where("reporterId", "==", ALICE_UID).get());
  await assertFails(bob.collection("reports").doc("rep_1").get());
});

test("Single and dual-character video and dub role validation", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  // Valid 2-character video
  await assertSucceeds(
    alice.collection("videos").doc("dual_vid").set(
      makeVideoPayload(ALICE_UID, {
        characterCount: 2,
        characterLabels: ["Boy", "Girl"],
      })
    )
  );
  // Owner can update durationMs to 15 seconds
  await assertSucceeds(
    alice.collection("videos").doc("dual_vid").update({
      durationMs: 15000,
      hasOriginalAudio: true,
      updatedAt: pastDate(100),
    })
  );
  // Invalid characterCount rejected
  await assertFails(
    alice.collection("videos").doc("bad_count_vid").set(
      makeVideoPayload(ALICE_UID, {
        characterCount: 5,
      })
    )
  );
  // Valid girl-voice dub
  await assertSucceeds(
    bob.collection("dubs").doc("dub_girl").set(
      makeDubPayload(BOB_UID, "dual_vid", {
        characterRole: "girl",
      })
    )
  );
  // Invalid characterRole rejected
  await assertFails(
    bob.collection("dubs").doc("dub_bad_role").set(
      makeDubPayload(BOB_UID, "dual_vid", {
        characterRole: "alien",
      })
    )
  );
});

