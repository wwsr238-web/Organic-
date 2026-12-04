const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_creator_01";
const BOB_UID = "bob_creator_02";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfilePayload(uid, now) {
  return {
    userId: uid,
    displayName: "Alice Creator",
    email: "alice@example.com",
    creatorHandle: "@alice.reels",
    preferredCountries: ["USA", "UK", "Germany"],
    analyticsAuthorized: false,
    createdAt: now,
    updatedAt: now,
  };
}

function validCampaignPayload(uid, now) {
  return {
    userId: uid,
    reelUrl: "https://www.instagram.com/reel/C8xYzAb1234/",
    reelShortcode: "C8xYzAb1234",
    title: "Minimalist Desk Setup Tour",
    nicheTopic: "Productivity & Desk Tech",
    targetCountries: ["USA", "UK", "Canada"],
    status: "READY",
    cdnEdgeRegion: "US-East (Virginia)",
    cdnLatencyMs: 42,
    cdnVerified: true,
    aiHashtags: ["#desksetup", "#techminimal", "#productivityreels"],
    aiCommunities: ["US Desk Setup Creators", "UK Minimal Tech"],
    aiRecommendations: "Use crisp captions in US/UK English and highlight monitor lighting in the first 1.5s.",
    aiPeakWindow: "18:00-20:00 EST / 19:00-21:00 GMT",
    analyticsSource: "NONE",
    totalVerifiedViews: 0,
    viewsUsa: 0,
    viewsUk: 0,
    viewsGermany: 0,
    viewsCanada: 0,
    viewsAustralia: 0,
    topAgeGroup: "",
    audienceFemalePct: 0,
    audienceMalePct: 0,
    savesCount: 0,
    sharesCount: 0,
    createdAt: now,
    updatedAt: now,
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

test("Unauthenticated users cannot read or write profiles or campaigns", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, now))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("campaigns").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("campaigns")
      .doc("camp_1")
      .set(validCampaignPayload(ALICE_UID, now))
  );
});

test("Owner can create, read, and update their profile; cross-user and list denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, created))
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredCountries: ["USA", "Germany", "Australia"],
      analyticsAuthorized: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // List on /users is denied (PII isolation)
  await assertFails(aliceDb.collection("users").get());
  // Cross-user read/write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Owner can create, list, and partially update campaigns; @DocumentId id key and shadow fields rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("campaigns")
      .doc("camp_01")
      .set(validCampaignPayload(ALICE_UID, created))
  );

  // Filtered/unfiltered list under owner's subcollection succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("campaigns").get()
  );

  // Action 1: CDN Edge Telemetry update
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("campaigns")
      .doc("camp_01")
      .update({
        cdnEdgeRegion: "EU-Central (Frankfurt)",
        cdnLatencyMs: 28,
        cdnVerified: true,
        updatedAt: new Date(Date.now() - 2000),
      })
  );

  // Action 3: Verified Analytics update
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("campaigns")
      .doc("camp_01")
      .update({
        analyticsSource: "CREATOR_VERIFIED",
        totalVerifiedViews: 14200,
        viewsUsa: 6400,
        viewsUk: 3100,
        viewsGermany: 2100,
        viewsCanada: 1500,
        viewsAustralia: 1100,
        topAgeGroup: "25-34",
        audienceFemalePct: 54,
        audienceMalePct: 46,
        savesCount: 420,
        sharesCount: 190,
        updatedAt: new Date(Date.now() - 1500),
      })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("campaigns")
      .doc("camp_01")
      .update({
        createdAt: new Date(Date.now() - 500),
        updatedAt: new Date(Date.now() - 500),
      })
  );

  // Reject ghost field / @DocumentId id field on create
  const withId = validCampaignPayload(ALICE_UID, created);
  withId.id = "camp_02";
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("campaigns")
      .doc("camp_02")
      .set(withId)
  );

  // Reject non-HTTPS URL
  const insecureUrl = validCampaignPayload(ALICE_UID, created);
  insecureUrl.reelUrl = "http://instagram.com/reel/abc";
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("campaigns")
      .doc("camp_03")
      .set(insecureUrl)
  );

  // Terminal state lock on ARCHIVED
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("campaigns")
      .doc("camp_01")
      .update({
        status: "ARCHIVED",
        updatedAt: new Date(Date.now() - 1000),
      })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("campaigns")
      .doc("camp_01")
      .update({
        status: "ACTIVE",
        updatedAt: new Date(Date.now() - 500),
      })
  );

  // Cross-user isolation
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("campaigns").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("campaigns")
      .doc("camp_01")
      .delete()
  );
});
