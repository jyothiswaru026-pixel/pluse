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
const CHARLIE_UID = "charlie_789";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 2000) {
  return new Date(Date.now() - msAgo);
}

function futureTimestampMillis(days = 14) {
  return Date.now() + days * 86400000;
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

test("Unauthenticated users are denied across all NEXORA collections", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("opportunities").where("visibility", "==", "PUBLIC").get());
  await assertFails(db.collection("publicProfiles").where("visibility", "==", "PUBLIC").get());
  await assertFails(db.collection("applications").where("applicantId", "==", ALICE_UID).get());
  await assertFails(db.collection("users").doc(ALICE_UID).get());
});

test("User settings and saved opportunities are strictly owner-isolated", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(4000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      darkTheme: true,
      appAlerts: true,
      oppAlerts: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      darkTheme: false,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("savedOpportunities").doc("opp_1").set({
      opportunityId: "opp_1",
      createdAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("savedOpportunities").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("savedOpportunities").get()
  );
});

test("Public profiles support creation, filtered list, and owner-only edits", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(4000);

  await assertSucceeds(
    aliceDb.collection("publicProfiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Vance",
      handle: "alice_vance",
      headline: "Product Designer",
      bio: "Designing modern SaaS products.",
      skills: ["Figma", "Design Systems"],
      location: "Remote",
      accentKey: "PURPLE",
      visibility: "PUBLIC",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    bobDb.collection("publicProfiles").where("visibility", "==", "PUBLIC").get()
  );
  await assertFails(bobDb.collection("publicProfiles").get());

  await assertFails(
    bobDb.collection("publicProfiles").doc(ALICE_UID).update({
      headline: "Hijacked",
      updatedAt: pastDate(500),
    })
  );
});

test("Opportunities CRUD, query alignment, atomic apply/withdraw, and review rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate(6000);

  // Alice publishes an opportunity
  await assertSucceeds(
    aliceDb.collection("opportunities").doc("opp_1").set({
      authorId: ALICE_UID,
      authorName: "Alice Vance",
      organization: "Nexora Labs",
      title: "Senior Product Designer",
      description: "Lead our cross-platform design system and shape new collaborative tools.",
      category: "DESIGN",
      locationType: "REMOTE",
      location: "Global Remote",
      opportunityType: "FULL_TIME",
      skills: ["Figma", "Prototyping", "UX"],
      deadlineMillis: futureTimestampMillis(21),
      coverStyle: "ELECTRIC",
      visibility: "PUBLIC",
      applicantsCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Filtered query succeeds; unfiltered fails
  await assertSucceeds(
    bobDb.collection("opportunities").where("visibility", "==", "PUBLIC").get()
  );
  await assertFails(bobDb.collection("opportunities").get());

  // Reject spoofed applicantsCount without application doc
  await assertFails(
    bobDb.collection("opportunities").doc("opp_1").update({
      applicantsCount: 1,
      updatedAt: pastDate(500),
    })
  );

  // Bob submits deterministic atomic application batch
  const appId = `opp_1_${BOB_UID}`;
  const applyBatch = bobDb.batch();
  applyBatch.set(bobDb.collection("applications").doc(appId), {
    applicantId: BOB_UID,
    applicantName: "Bob Rivera",
    applicantHandle: "bob_rivera",
    applicantHeadline: "Design Engineer",
    opportunityId: "opp_1",
    opportunityTitle: "Senior Product Designer",
    organization: "Nexora Labs",
    ownerId: ALICE_UID,
    coverNote: "I have 6 years of experience building scalable design systems.",
    portfolioUrl: "https://example.com/bob",
    status: "SUBMITTED",
    createdAt: pastDate(1000),
    updatedAt: pastDate(1000),
  });
  applyBatch.update(bobDb.collection("opportunities").doc("opp_1"), {
    applicantsCount: 1,
    updatedAt: pastDate(1000),
  });
  await assertSucceeds(applyBatch.commit());

  // Queries for applicant and owner succeed; Charlie is denied
  await assertSucceeds(
    bobDb.collection("applications").where("applicantId", "==", BOB_UID).get()
  );
  await assertSucceeds(
    aliceDb.collection("applications").where("ownerId", "==", ALICE_UID).get()
  );
  await assertFails(charlieDb.collection("applications").doc(appId).get());

  // Owner updates status to IN_REVIEW
  await assertSucceeds(
    aliceDb.collection("applications").doc(appId).update({
      status: "IN_REVIEW",
      updatedAt: pastDate(400),
    })
  );

  // Applicant withdraws atomically (-1)
  const withdrawBatch = bobDb.batch();
  withdrawBatch.delete(bobDb.collection("applications").doc(appId));
  withdrawBatch.update(bobDb.collection("opportunities").doc("opp_1"), {
    applicantsCount: 0,
    updatedAt: pastDate(200),
  });
  await assertSucceeds(withdrawBatch.commit());
});

test("Notifications support cross-user application alerts and self activity alerts", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(2000);

  await assertSucceeds(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n1").set({
      recipientId: ALICE_UID,
      actorId: BOB_UID,
      actorName: "Bob Rivera",
      type: "APPLICATION_RECEIVED",
      opportunityId: "opp_1",
      snippet: "New application received",
      read: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n2").set({
      recipientId: ALICE_UID,
      actorId: ALICE_UID,
      actorName: "Alice Vance",
      type: "OPPORTUNITY_LIVE",
      opportunityId: "opp_1",
      snippet: "Published live",
      read: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n1").update({
      read: true,
      updatedAt: pastDate(200),
    })
  );
});
