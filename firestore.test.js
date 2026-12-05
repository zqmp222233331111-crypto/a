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

function validProfile(uid, ts) {
  return {
    userId: uid,
    userName: "Rahul",
    userGender: "ladka",
    phoneNumber: "",
    musicApp: "yt_music",
    favoriteSong: "Kesariya",
    assistantName: "Maya",
    persona: "maya",
    voiceEngineMode: "agentic",
    selectedVoiceId: "Autonoe",
    companionLevel: "friendly",
    intenseAgeConfirmed: false,
    language: "bangla",
    autoMemoryEnabled: true,
    batterySaverEnabled: false,
    weatherCity: "Dhaka",
    createdAt: ts,
    updatedAt: ts,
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

test("Unauthenticated users: denied on all reads and writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/chats`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/memories`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/journals`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/rules`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/notifications`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/skills`).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, now))
  );
});

test("User profile: owner create, partial updates, and validation bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Valid create matching FirestoreRepository.ensureInitialUserData
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, created))
  );

  // Cannot list /users collection even as signed-in user
  await assertFails(aliceDb.collection("users").get());

  // Valid partial updates matching MayaViewModel
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      userName: "Ananya",
      userGender: "ladki",
      phoneNumber: "+8801700000000",
      musicApp: "spotify",
      favoriteSong: "Tum Hi Ho",
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      assistantName: "Jarvis",
      persona: "jarvis",
      language: "english",
      autoMemoryEnabled: false,
      companionLevel: "intense_18_plus",
      intenseAgeConfirmed: true,
      voiceEngineMode: "normal",
      selectedVoiceId: "Kore",
      batterySaverEnabled: true,
      weatherCity: "Kolkata",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable field mutation (userId or createdAt)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject invalid enum or unexpected ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      persona: "ultron",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp tampering
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      weatherCity: "Delhi",
      updatedAt: new Date(Date.now() + 120000),
    })
  );
});

test("Cross-user isolation: Bob cannot read, write, or delete Alice's profile or subcollections", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const past = new Date(Date.now() - 5000);
    await db.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, past));
    await db.collection(`users/${ALICE_UID}/memories`).doc("m1").set({
      userId: ALICE_UID,
      category: "about_me",
      content: "Alice lives in Dhaka",
      pinned: false,
      createdAt: past,
      updatedAt: past,
    });
    await db.collection(`users/${ALICE_UID}/chats`).doc("c1").set({
      userId: ALICE_UID,
      role: "user",
      text: "Hello Maya",
      personaId: "maya",
      companionLevelId: "friendly",
      restoredFromBackup: false,
      createdAt: past,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ userName: "Hack", updatedAt: now }));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).delete());

  await assertFails(bobDb.collection(`users/${ALICE_UID}/memories`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/memories`).doc("m1").get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/memories`).doc("m1").update({ pinned: true, updatedAt: now }));
  await assertFails(bobDb.collection(`users/${ALICE_UID}/memories`).doc("m1").delete());

  await assertFails(bobDb.collection(`users/${ALICE_UID}/chats`).get());
  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/chats`).doc("c2").set({
      userId: BOB_UID,
      role: "user",
      text: "Spoof",
      personaId: "maya",
      companionLevelId: "friendly",
      restoredFromBackup: false,
      createdAt: now,
    })
  );
});

test("Subcollections: chats, memories, journals, rules, and notifications mirror Kotlin payloads & queries", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 8000);
  const updated = new Date(Date.now() - 2000);

  // 1. Chats (without imageUri, and with imageUri, plus orderBy query)
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/chats`).doc("chat_1").set({
      userId: ALICE_UID,
      role: "user",
      text: "Kemon acho Maya?",
      personaId: "maya",
      companionLevelId: "friendly",
      restoredFromBackup: false,
      createdAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/chats`).doc("chat_2").set({
      userId: ALICE_UID,
      role: "assistant",
      text: "Bhalo achi!",
      imageUri: "content://media/picker/1",
      personaId: "maya",
      companionLevelId: "romantic",
      restoredFromBackup: false,
      createdAt: updated,
    })
  );
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/chats`).orderBy("createdAt", "asc").get()
  );
  // Reject @DocumentId `id` leakage or update on immutable chats
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/chats`).doc("chat_bad").set({
      id: "chat_bad",
      userId: ALICE_UID,
      role: "user",
      text: "Has id field",
      personaId: "maya",
      companionLevelId: "friendly",
      restoredFromBackup: false,
      createdAt: created,
    })
  );
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/chats`).doc("chat_1").update({ text: "edited" })
  );

  // 2. Memories (create, pin toggle, content edit, delete)
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/memories`).doc("mem_1").set({
      userId: ALICE_UID,
      category: "preference",
      content: "Likes black coffee",
      pinned: false,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/memories`).doc("mem_1").update({
      pinned: true,
      updatedAt: updated,
    })
  );
  // Reject invalid memory category
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/memories`).doc("mem_bad").set({
      userId: ALICE_UID,
      category: "passwords",
      content: "1234",
      pinned: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // 3. Journals (create, list, delete; reject update)
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/journals`).doc("j_1").set({
      userId: ALICE_UID,
      title: "Morning Vibe",
      content: "Productive coding morning.",
      moodLabel: "Focused",
      moodEmoji: "⚡",
      moodSubtext: "Kaam pe dhyan",
      createdAt: created,
    })
  );
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/journals`).get());
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/journals`).doc("j_1").update({ title: "Tamper" })
  );

  // 4. Rules (create, toggle enabled, delete)
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/rules`).doc("r_1").set({
      userId: ALICE_UID,
      ruleText: "Always reply briefly.",
      enabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/rules`).doc("r_1").update({
      enabled: false,
      updatedAt: updated,
    })
  );

  // 5. Notifications (create, where(read == false) query, mark read update)
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/notifications`).doc("n_1").set({
      userId: ALICE_UID,
      title: "Welcome",
      message: "Live Gemini active!",
      read: false,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/notifications`).where("read", "==", false).get()
  );
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/notifications`).doc("n_1").update({
      read: true,
      updatedAt: updated,
    })
  );
  // Reject updating notification title (not in affectedKeys allowlist)
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/notifications`).doc("n_1").update({
      title: "Spoofed",
      read: true,
      updatedAt: updated,
    })
  );

  // 6. Custom Skills (create, list, delete; reject update & cross-user read)
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/skills`).doc("sk_1").set({
      userId: ALICE_UID,
      title: "Morning Checklist",
      category: "Productivity",
      description: "Daily focus check",
      promptTemplate: "Give me 3 focus goals for: ",
      createdAt: created,
    })
  );
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/skills`).get());
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/skills`).doc("sk_1").update({ title: "Tamper" })
  );
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection(`users/${ALICE_UID}/skills`).get());
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/skills`).doc("sk_1").delete());
});
