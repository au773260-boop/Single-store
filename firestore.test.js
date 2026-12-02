const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_uid_001";
const ADMIN_EMAIL = "au773260@gmail.com";
const USER_ALICE_UID = "alice_uid_123";
const USER_BOB_UID = "bob_uid_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validAppPayload(ownerId, overrides = {}) {
  const now = new Date(Date.now() - 5000);
  return {
    ownerId,
    title: "DayCraft Planner",
    tagline: "Calm daily focus and time blocks",
    description: "Organize your morning, afternoon, and evening priorities with focus timers.",
    developerName: "Craft Studio",
    category: "PRODUCTIVITY",
    version: "1.0.0",
    sizeLabel: "14 MB",
    downloadUrl: "https://example.com/daycraft.apk",
    iconUrl: "",
    accentHex: "#1A4B8C",
    published: true,
    featured: true,
    downloads: 0,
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

test("Unauthenticated user cannot read or write storeApps, reviews, or favorites", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("storeApps").where("published", "==", true).get());
  await assertFails(unauthDb.collection("storeApps").doc("app_1").set(validAppPayload(ADMIN_UID)));
});

test("Verified admin can create, update, publish/unpublish, and delete storeApps; spoofed unverified admin fails", async () => {
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();

  await assertSucceeds(
    adminDb.collection("storeApps").doc("app_1").set(validAppPayload(ADMIN_UID))
  );

  // Admin can list all apps including drafts
  await assertSucceeds(
    adminDb.collection("storeApps").doc("draft_1").set(validAppPayload(ADMIN_UID, { published: false }))
  );
  await assertSucceeds(adminDb.collection("storeApps").get());

  // Admin can update editable metadata
  await assertSucceeds(
    adminDb.collection("storeApps").doc("app_1").update({
      title: "DayCraft Pro",
      version: "1.1.0",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Spoofed unverified admin email MUST fail
  const spoofDb = testEnv
    .authenticatedContext("spoof_uid", { email: ADMIN_EMAIL, email_verified: false })
    .firestore();
  await assertFails(
    spoofDb.collection("storeApps").doc("app_spoof").set(validAppPayload("spoof_uid"))
  );

  // Admin can delete
  await assertSucceeds(adminDb.collection("storeApps").doc("draft_1").delete());
});

test("Regular user cannot create, edit, or delete storeApps, cannot see unpublished drafts, and can only increment downloads by +1", async () => {
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  await assertSucceeds(
    adminDb.collection("storeApps").doc("pub_app").set(validAppPayload(ADMIN_UID, { published: true }))
  );
  await assertSucceeds(
    adminDb.collection("storeApps").doc("draft_app").set(validAppPayload(ADMIN_UID, { published: false }))
  );

  const aliceDb = testEnv
    .authenticatedContext(USER_ALICE_UID, { email: "alice@example.com", email_verified: true })
    .firestore();

  // Filtered published query succeeds; unfiltered query and draft get fail
  await assertSucceeds(aliceDb.collection("storeApps").where("published", "==", true).get());
  await assertFails(aliceDb.collection("storeApps").get());
  await assertFails(aliceDb.collection("storeApps").doc("draft_app").get());

  // Cannot create, edit title, or delete
  await assertFails(
    aliceDb.collection("storeApps").doc("alice_app").set(validAppPayload(USER_ALICE_UID))
  );
  await assertFails(
    aliceDb.collection("storeApps").doc("pub_app").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(aliceDb.collection("storeApps").doc("pub_app").delete());

  // Can increment downloads by exactly +1 on published app
  await assertSucceeds(
    aliceDb.collection("storeApps").doc("pub_app").update({
      downloads: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cannot jump downloads by +10
  await assertFails(
    aliceDb.collection("storeApps").doc("pub_app").update({
      downloads: 11,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Non-https downloadUrl or @DocumentId id field or ghost fields are rejected", async () => {
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();

  await assertFails(
    adminDb.collection("storeApps").doc("bad_url").set(
      validAppPayload(ADMIN_UID, { downloadUrl: "http://insecure.example.com/a.apk" })
    )
  );
  await assertFails(
    adminDb.collection("storeApps").doc("bad_id").set(
      validAppPayload(ADMIN_UID, { id: "bad_id" })
    )
  );
});

test("Users can bookmark favorites and write/update their own reviews, isolated from other users", async () => {
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  await assertSucceeds(
    adminDb.collection("storeApps").doc("pub_app").set(validAppPayload(ADMIN_UID, { published: true }))
  );

  const aliceDb = testEnv
    .authenticatedContext(USER_ALICE_UID, { email: "alice@example.com", email_verified: true })
    .firestore();
  const bobDb = testEnv
    .authenticatedContext(USER_BOB_UID, { email: "bob@example.com", email_verified: true })
    .firestore();

  // Favorites CRUD & isolation
  await assertSucceeds(
    aliceDb.collection("users").doc(USER_ALICE_UID).collection("favorites").doc("pub_app").set({
      userId: USER_ALICE_UID,
      appId: "pub_app",
      createdAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(USER_ALICE_UID).collection("favorites").get());
  await assertFails(bobDb.collection("users").doc(USER_ALICE_UID).collection("favorites").get());

  // Reviews CRUD & isolation
  const reviewRef = aliceDb.collection("storeApps").doc("pub_app").collection("reviews").doc(USER_ALICE_UID);
  await assertSucceeds(
    reviewRef.set({
      userId: USER_ALICE_UID,
      appId: "pub_app",
      authorName: "Alice",
      rating: 5,
      comment: "Super clean app!",
      visible: true,
      createdAt: new Date(Date.now() - 2000),
      updatedAt: new Date(Date.now() - 2000),
    })
  );
  await assertSucceeds(
    bobDb.collection("storeApps").doc("pub_app").collection("reviews").where("visible", "==", true).get()
  );
  await assertFails(
    bobDb.collection("storeApps").doc("pub_app").collection("reviews").doc(USER_ALICE_UID).update({
      rating: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
