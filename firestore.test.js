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

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 2000) {
  return new Date(Date.now() - msAgo);
}

function futureDate(msAhead = 60000) {
  return new Date(Date.now() + msAhead);
}

async function seedProfile(uid, displayName, handle) {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const now = pastDate(10000);
    await context.firestore().collection("publicProfiles").doc(uid).set({
      userId: uid,
      displayName,
      handle,
      bio: "Bio",
      accentKey: "CORAL",
      visibility: "PUBLIC",
      postsCount: 0,
      followersCount: 0,
      followingCount: 0,
      createdAt: now,
      updatedAt: now,
    });
  });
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

// --- UNAUTHENTICATED DENIAL ---

test("Unauthenticated users cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("posts").where("visibility", "==", "PUBLIC").get());
  await assertFails(db.collection("stories").where("visibility", "==", "PUBLIC").get());
  await assertFails(db.collection("publicProfiles").where("visibility", "==", "PUBLIC").get());
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(
    db.collection("posts").doc("p1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorHandle: "alice",
      authorAccentKey: "CORAL",
      caption: "Nope",
      cardStyle: "SUNSET",
      topic: "DAILY",
      visibility: "PUBLIC",
      likesCount: 0,
      commentsCount: 0,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

// --- PRIVATE USER SPACE & ISOLATION ---

test("Private user prefs are strictly owner-isolated", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      darkTheme: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      darkTheme: true,
      updatedAt: pastDate(1000),
    })
  );

  // Cross-user read & write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      darkTheme: false,
      updatedAt: pastDate(1000),
    })
  );
  // Owner-scoped subcollections
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("savedPosts").doc("post1").set({
      postId: "post1",
      createdAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("savedPosts").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("savedPosts").get()
  );
});

// --- PUBLIC PROFILES & ATOMIC FOLLOW ---

test("Public profile create/update & atomic follow/unfollow", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(5000);

  // Valid create (no `id` key)
  await assertSucceeds(
    aliceDb.collection("publicProfiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      handle: "alice_dev",
      bio: "Hello Pulse",
      accentKey: "CORAL",
      visibility: "PUBLIC",
      postsCount: 0,
      followersCount: 0,
      followingCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject extra @DocumentId `id` field
  await assertFails(
    bobDb.collection("publicProfiles").doc(BOB_UID).set({
      id: BOB_UID,
      userId: BOB_UID,
      displayName: "Bob",
      handle: "bob_dev",
      bio: "",
      accentKey: "INDIGO",
      visibility: "PUBLIC",
      postsCount: 0,
      followersCount: 0,
      followingCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await seedProfile(BOB_UID, "Bob", "bob_dev");

  // Filtered directory query succeeds; unfiltered fails
  await assertSucceeds(
    aliceDb.collection("publicProfiles").where("visibility", "==", "PUBLIC").get()
  );
  await assertFails(aliceDb.collection("publicProfiles").get());

  // Cross-user profile edit denied
  await assertFails(
    bobDb.collection("publicProfiles").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: pastDate(1000),
    })
  );

  // Spoofed followersCount increment without follower edge doc fails
  await assertFails(
    aliceDb.collection("publicProfiles").doc(BOB_UID).update({
      followersCount: 1,
      updatedAt: pastDate(1000),
    })
  );

  // Atomic follow batch succeeds
  const followBatch = aliceDb.batch();
  followBatch.set(
    aliceDb.collection("publicProfiles").doc(BOB_UID).collection("followers").doc(ALICE_UID),
    {
      followerId: ALICE_UID,
      targetUserId: BOB_UID,
      createdAt: pastDate(1000),
    }
  );
  followBatch.set(
    aliceDb.collection("users").doc(ALICE_UID).collection("following").doc(BOB_UID),
    {
      targetUserId: BOB_UID,
      createdAt: pastDate(1000),
    }
  );
  followBatch.update(aliceDb.collection("publicProfiles").doc(BOB_UID), {
    followersCount: 1,
    updatedAt: pastDate(1000),
  });
  followBatch.update(aliceDb.collection("publicProfiles").doc(ALICE_UID), {
    followingCount: 1,
    updatedAt: pastDate(1000),
  });
  await assertSucceeds(followBatch.commit());

  // Atomic unfollow batch succeeds
  const unfollowBatch = aliceDb.batch();
  unfollowBatch.delete(
    aliceDb.collection("publicProfiles").doc(BOB_UID).collection("followers").doc(ALICE_UID)
  );
  unfollowBatch.delete(
    aliceDb.collection("users").doc(ALICE_UID).collection("following").doc(BOB_UID)
  );
  unfollowBatch.update(aliceDb.collection("publicProfiles").doc(BOB_UID), {
    followersCount: 0,
    updatedAt: pastDate(500),
  });
  unfollowBatch.update(aliceDb.collection("publicProfiles").doc(ALICE_UID), {
    followingCount: 0,
    updatedAt: pastDate(500),
  });
  await assertSucceeds(unfollowBatch.commit());
});

// --- POSTS, ATOMIC LIKES & COMMENTS ---

test("Posts CRUD, query alignment, atomic likes, and comments", async () => {
  await seedProfile(ALICE_UID, "Alice", "alice_dev");
  await seedProfile(BOB_UID, "Bob", "bob_dev");

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(8000);

  // Create valid post (no `id`)
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorHandle: "alice_dev",
      authorAccentKey: "CORAL",
      caption: "Golden hour on Pulse!",
      cardStyle: "SUNSET",
      topic: "PHOTO",
      location: "San Francisco",
      visibility: "PUBLIC",
      likesCount: 0,
      commentsCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("posts").doc("post_future").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorHandle: "alice_dev",
      authorAccentKey: "CORAL",
      caption: "Future post",
      cardStyle: "SUNSET",
      topic: "DAILY",
      visibility: "PUBLIC",
      likesCount: 0,
      commentsCount: 0,
      createdAt: futureDate(),
      updatedAt: futureDate(),
    })
  );

  // Reject insecure http:// imageUrl
  await assertFails(
    aliceDb.collection("posts").doc("post_http").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorHandle: "alice_dev",
      authorAccentKey: "CORAL",
      caption: "Bad url",
      imageUrl: "http://example.com/photo.jpg",
      cardStyle: "SUNSET",
      topic: "DAILY",
      visibility: "PUBLIC",
      likesCount: 0,
      commentsCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Filtered feed query succeeds; unfiltered fails
  await assertSucceeds(
    bobDb.collection("posts").where("visibility", "==", "PUBLIC").get()
  );
  await assertFails(bobDb.collection("posts").get());

  // Spoofed likesCount without like edge fails
  await assertFails(
    bobDb.collection("posts").doc("post_1").update({
      likesCount: 1,
      updatedAt: pastDate(1000),
    })
  );

  // Atomic like batch succeeds
  const likeBatch = bobDb.batch();
  likeBatch.set(
    bobDb.collection("posts").doc("post_1").collection("likes").doc(BOB_UID),
    {
      userId: BOB_UID,
      postId: "post_1",
      createdAt: pastDate(1000),
    }
  );
  likeBatch.set(
    bobDb.collection("users").doc(BOB_UID).collection("likedPosts").doc("post_1"),
    {
      postId: "post_1",
      createdAt: pastDate(1000),
    }
  );
  likeBatch.update(bobDb.collection("posts").doc("post_1"), {
    likesCount: 1,
    updatedAt: pastDate(1000),
  });
  await assertSucceeds(likeBatch.commit());

  // Comment create + counter increment batch succeeds
  const commentBatch = bobDb.batch();
  commentBatch.set(
    bobDb.collection("posts").doc("post_1").collection("comments").doc("c_1"),
    {
      postId: "post_1",
      authorId: BOB_UID,
      authorName: "Bob",
      authorHandle: "bob_dev",
      authorAccentKey: "INDIGO",
      text: "Love the colors!",
      createdAt: pastDate(1000),
      updatedAt: pastDate(1000),
    }
  );
  commentBatch.update(bobDb.collection("posts").doc("post_1"), {
    commentsCount: 1,
    updatedAt: pastDate(1000),
  });
  await assertSucceeds(commentBatch.commit());

  // Filtered comments query succeeds; unfiltered fails
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_1").collection("comments").where("postId", "==", "post_1").get()
  );
  await assertFails(
    aliceDb.collection("posts").doc("post_1").collection("comments").get()
  );

  // Cross-user post delete denied; non-author comment delete denied
  await assertFails(bobDb.collection("posts").doc("post_1").delete());
  await assertFails(
    aliceDb.collection("posts").doc("post_1").collection("comments").doc("c_1").delete()
  );

  // Author can delete own comment and own post
  await assertSucceeds(
    bobDb.collection("posts").doc("post_1").collection("comments").doc("c_1").delete()
  );
  await assertSucceeds(aliceDb.collection("posts").doc("post_1").delete());
});

// --- STORIES & NOTIFICATIONS ---

test("Stories and notifications enforce ownership and actor integrity", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(3000);

  await assertSucceeds(
    aliceDb.collection("stories").doc("story_1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorHandle: "alice_dev",
      authorAccentKey: "CORAL",
      text: "Morning vibes",
      cardStyle: "AURORA",
      visibility: "PUBLIC",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("stories").where("visibility", "==", "PUBLIC").get()
  );
  await assertFails(bobDb.collection("stories").get());
  await assertFails(bobDb.collection("stories").doc("story_1").delete());

  // Cross-user notification with real actorId succeeds
  await assertSucceeds(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_1").set({
      recipientId: ALICE_UID,
      actorId: BOB_UID,
      actorName: "Bob",
      actorHandle: "bob_dev",
      type: "LIKE",
      postId: "post_1",
      snippet: "Nice shot!",
      read: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Spoofed actorId denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_spoof").set({
      recipientId: ALICE_UID,
      actorId: "someone_else",
      actorName: "Bob",
      actorHandle: "bob_dev",
      type: "LIKE",
      read: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read Alice's notifications; Alice can read and mark read
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_1").update({
      read: true,
      updatedAt: pastDate(500),
    })
  );
});
