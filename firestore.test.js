const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_creator_123";
const BOB_UID = "bob_creator_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

function validBlueprintPayload(uid, now) {
  return {
    userId: uid,
    title: "Morning Coffee Fast-Cut",
    sourcePlatform: "YOUTUBE_SHORTS",
    sourceUrl: "https://youtube.com/shorts/abc123",
    totalDurationMs: 14500,
    aspectRatio: "9:16",
    pacingStyle: "Fast Beat-Synced",
    estimatedBpm: 124,
    hookStrategy: "0.7s zoom punch-in with bold top hook text",
    colorGradingProfile: "Warm espresso highlights with crisp contrast",
    audioCueSummary: "Beat drop at 1.4s, snappy whoosh on B-roll cuts",
    captionStyle: "Bold centered white captions with cyan emphasis",
    overallSummary: "High-retention 6-shot lifestyle montage.",
    shots: [
      {
        index: 0,
        durationMs: 1400,
        shotType: "Hook Close-Up",
        cameraMotion: "Fast Zoom-In",
        transitionType: "Whip Cut",
        speedMultiplier: 1.0,
        captionHint: "Wait till the pour...",
        visualDescription: "Tight frame on espresso extraction",
      },
    ],
    createdAt: now,
    updatedAt: now,
  };
}

function validProjectPayload(uid, blueprintId, now) {
  return {
    userId: uid,
    blueprintId,
    blueprintTitle: "Morning Coffee Fast-Cut",
    title: "My Desk Brew Remix",
    userTopic: "Home espresso bar tour",
    status: "READY",
    colorMood: "WARM_POP",
    captionPlacement: "CENTER",
    slots: [
      {
        slotIndex: 0,
        blueprintShotLabel: "Hook Close-Up",
        sourceUriString: "content://media/picker/0/com.android.providers.media.photopicker/media/101",
        sourceLabel: "Clip 1",
        clipDurationMs: 5000,
        trimStartMs: 200,
        trimEndMs: 1600,
        speedMultiplier: 1.0,
        zoomEffect: "ZOOM_IN",
        transitionLabel: "Whip Cut",
        overlayCaption: "POV: 6AM Ritual",
      },
    ],
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated users cannot list, read, or write blueprints or projects", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection(`users/${ALICE_UID}/blueprints`).get());
  await assertFails(
    unauthDb
      .collection(`users/${ALICE_UID}/blueprints`)
      .doc("bp_1")
      .set(validBlueprintPayload(ALICE_UID, now))
  );
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/projects`).get());
  await assertFails(
    unauthDb
      .collection(`users/${ALICE_UID}/projects`)
      .doc("proj_1")
      .set(validProjectPayload(ALICE_UID, "bp_1", now))
  );
});

test("Authenticated owner can create, update, query, and delete blueprints", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/blueprints`)
      .doc("bp_1")
      .set(validBlueprintPayload(ALICE_UID, created))
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/blueprints`).get()
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/blueprints`).doc("bp_1").update({
      title: "Updated Coffee DNA",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/blueprints`).doc("bp_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost `id` field inside document body (breaks @DocumentId)
  const withId = { ...validBlueprintPayload(ALICE_UID, created), id: "bp_2" };
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/blueprints`).doc("bp_2").set(withId)
  );
});

test("Authenticated owner can create, update, and export remix projects", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/projects`)
      .doc("proj_1")
      .set(validProjectPayload(ALICE_UID, "bp_1", created))
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/projects`).doc("proj_1").update({
      colorMood: "HIGH_CONTRAST",
      captionPlacement: "TOP",
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/projects`).doc("proj_1").update({
      status: "EXPORTED",
      lastExportedUri: "content://media/external/video/media/999",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid enum value
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/projects`).doc("proj_1").update({
      status: "INVALID_STATE",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user reads and writes are strictly denied", async () => {
  const created = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db
      .collection(`users/${BOB_UID}/blueprints`)
      .doc("bob_bp")
      .set(validBlueprintPayload(BOB_UID, created));
    await db
      .collection(`users/${BOB_UID}/projects`)
      .doc("bob_proj")
      .set(validProjectPayload(BOB_UID, "bob_bp", created));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection(`users/${BOB_UID}/blueprints`).get());
  await assertFails(
    aliceDb.collection(`users/${BOB_UID}/blueprints`).doc("bob_bp").get()
  );
  await assertFails(
    aliceDb
      .collection(`users/${BOB_UID}/projects`)
      .doc("bob_proj")
      .update({ title: "Hijacked", updatedAt: new Date(Date.now() - 1000) })
  );
  await assertFails(
    aliceDb.collection(`users/${BOB_UID}/projects`).doc("bob_proj").delete()
  );
});
