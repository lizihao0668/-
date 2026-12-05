const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_prince_123";
const BOB_UID = "bob_knight_456";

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

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Little Prince",
      dailyGoal: 15,
      speechRatePercent: 100,
      currentStreak: 0,
      longestStreak: 0,
      lastCheckInDate: "",
      totalMasteredCount: 0,
      unlockedMedalIds: [],
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("wordProgress").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("checkIns").get());
});

test("Owner can create and partially update UserLearningProfile; invalid bounds and ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "小王子",
      dailyGoal: 15,
      speechRatePercent: 100,
      currentStreak: 0,
      longestStreak: 0,
      lastCheckInDate: "",
      totalMasteredCount: 0,
      unlockedMedalIds: [],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dailyGoal: 20,
      currentStreak: 3,
      longestStreak: 3,
      lastCheckInDate: "2026-12-05",
      totalMasteredCount: 15,
      unlockedMedalIds: ["medal_first_step", "medal_streak_3"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject out-of-range dailyGoal
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dailyGoal: 500,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Owner can manage wordProgress and checkIns subcollections; invalid enum or @DocumentId id field rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  // Empty collection list succeeds for owner
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("wordProgress").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("checkIns").get());

  // Create WordProgressRecord
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("wordProgress").doc("w001").set({
      userId: ALICE_UID,
      wordId: "w001",
      status: "MISTAKE",
      wrongCount: 1,
      correctStreak: 0,
      lastWrongDate: "2026-12-05",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update when mastered
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("wordProgress").doc("w001").update({
      status: "MASTERED",
      correctStreak: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject including "id" field on @DocumentId model
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("wordProgress").doc("w002").set({
      id: "w002",
      userId: ALICE_UID,
      wordId: "w002",
      status: "LEARNING",
      wrongCount: 0,
      correctStreak: 1,
      lastWrongDate: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject invalid status enum
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("wordProgress").doc("w003").set({
      userId: ALICE_UID,
      wordId: "w003",
      status: "HACKED",
      wrongCount: 0,
      correctStreak: 0,
      lastWrongDate: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Create DailyCheckInRecord
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("checkIns").doc("2026-12-05").set({
      userId: ALICE_UID,
      dateKey: "2026-12-05",
      wordsReviewed: 15,
      quizCorrectCount: 14,
      goalMet: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("checkIns").doc("2026-12-06").set({
      userId: ALICE_UID,
      dateKey: "2026-12-06",
      wordsReviewed: 15,
      quizCorrectCount: 15,
      goalMet: true,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Cross-user access is strictly denied across profile, wordProgress, and checkIns", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const past = new Date(Date.now() - 10000);
    const adminDb = context.firestore();
    await adminDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      dailyGoal: 15,
      speechRatePercent: 100,
      currentStreak: 2,
      longestStreak: 2,
      lastCheckInDate: "2026-12-05",
      totalMasteredCount: 15,
      unlockedMedalIds: [],
      createdAt: past,
      updatedAt: past,
    });
    await adminDb.collection("users").doc(BOB_UID).collection("wordProgress").doc("w001").set({
      userId: BOB_UID,
      wordId: "w001",
      status: "MISTAKE",
      wrongCount: 1,
      correctStreak: 0,
      lastWrongDate: "2026-12-05",
      createdAt: past,
      updatedAt: past,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).update({ dailyGoal: 5, updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("wordProgress").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("checkIns").get());
});
