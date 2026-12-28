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

test("Unauthenticated user cannot read or write any Maya collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("messages").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("memories").doc("m1").set({
    userId: ALICE_UID,
    title: "Favorite tea",
    content: "Darjeeling tea",
    category: "PREFERENCE",
    pinned: false,
    createdAt: now,
    updatedAt: now,
  }));
});

test("Owner can create, read, and partially update UserProfile; rejects spoofing and extra keys", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);
  const recent = new Date(Date.now() - 1000);

  await assertSucceeds(db.collection("users").doc(ALICE_UID).set({
    userId: ALICE_UID,
    displayName: "Surajit",
    preferredLanguage: "AUTO",
    memoryEnabled: true,
    voiceReplyEnabled: false,
    lastEmotion: "HAPPY",
    lastEmotionScore: 82,
    createdAt: past,
    updatedAt: past,
  }));

  await assertSucceeds(db.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());

  await assertSucceeds(db.collection("users").doc(ALICE_UID).update({
    preferredLanguage: "BENGALI",
    lastEmotion: "CALM",
    lastEmotionScore: 76,
    updatedAt: recent,
  }));

  // Immutable createdAt mutation must fail
  await assertFails(db.collection("users").doc(ALICE_UID).update({
    createdAt: recent,
    updatedAt: recent,
  }));

  // Extra ghost field must fail
  await assertFails(db.collection("users").doc(ALICE_UID).update({
    isAdmin: true,
    updatedAt: recent,
  }));
});

test("Owner can create, list, and delete ChatMessage; rejects cross-user and invalid role/future timestamp", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(db.collection("users").doc(ALICE_UID).collection("messages").doc("msg_1").set({
    userId: ALICE_UID,
    role: "MAYA",
    text: "Nomoshkar! Ami Maya. Kemon acho?",
    emotion: "HAPPY",
    emotionScore: 88,
    hasAttachment: false,
    createdAt: past,
  }));

  await assertSucceeds(db.collection("users").doc(ALICE_UID).collection("messages").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("messages").get());

  // Reject future timestamp
  await assertFails(db.collection("users").doc(ALICE_UID).collection("messages").doc("msg_future").set({
    userId: ALICE_UID,
    role: "USER",
    text: "Hi",
    emotion: "CALM",
    emotionScore: 50,
    hasAttachment: false,
    createdAt: new Date(Date.now() + 60000),
  }));

  await assertFails(db.collection("users").doc(ALICE_UID).collection("messages").doc("msg_bad_id").set({
    id: "msg_bad_id",
    userId: ALICE_UID,
    role: "USER",
    text: "Hi",
    emotion: "CALM",
    emotionScore: 50,
    hasAttachment: false,
    createdAt: past,
  }));

  await assertSucceeds(db.collection("users").doc(ALICE_UID).collection("messages").doc("msg_1").delete());
});

test("Owner can manage MemoryItem and AndroidBlueprint; cross-user denied", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 3000);
  const recent = new Date(Date.now() - 1000);

  await assertSucceeds(db.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").set({
    userId: ALICE_UID,
    title: "Language preference",
    content: "Loves friendly Bengali + Hinglish replies",
    category: "PREFERENCE",
    pinned: true,
    createdAt: past,
    updatedAt: past,
  }));

  await assertSucceeds(db.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").update({
    pinned: false,
    updatedAt: recent,
  }));

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").delete());

  await assertSucceeds(db.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").set({
    userId: ALICE_UID,
    appName: "NoteFlow",
    packageName: "com.maya.noteflow",
    summary: "Offline notes app",
    folderTree: "app/src/main/java/...",
    manifestXml: "<manifest/>",
    gradleKts: "plugins { }",
    mainActivityKt: "class MainActivity",
    buildGuide: "./gradlew assembleDebug",
    createdAt: past,
  }));

  await assertSucceeds(db.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").update({
    appName: "Tampered",
  }));
});
