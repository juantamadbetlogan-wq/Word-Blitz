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

test("Unauthenticated user cannot read or write users, game_runs, or leaderboard", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("game_runs")
      .get()
  );
  await assertFails(
    unauthDb
      .collection("leaderboard")
      .where("mode", "==", "TIME_KILLER_45S")
      .get()
  );
  await assertFails(
    unauthDb.collection("leaderboard").doc(`${ALICE_UID}_TIME_KILLER_45S`).set({
      userId: ALICE_UID,
      displayName: "Alice",
      mode: "TIME_KILLER_45S",
      score: 120,
      wordsFoundCount: 4,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("User profile: owner create, partial update, cross-user denial, and ghost field denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      bestScore45s: 0,
      bestScore2m: 0,
      bestScore5m: 0,
      totalScore: 0,
      totalWordsFound: 0,
      gamesPlayed: 0,
      dailyStreak: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update preserving createdAt and userId
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      bestScore45s: 240,
      totalScore: 240,
      totalWordsFound: 8,
      gamesPlayed: 1,
      dailyStreak: 1,
      lastDailyDate: "2026-12-04",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable createdAt change rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Ghost field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read & write rejected
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Game runs subcollection: owner create/list succeed, update fails, cross-user fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("game_runs")
      .doc("run_1")
      .set({
        userId: ALICE_UID,
        mode: "TIME_KILLER_45S",
        score: 310,
        wordsFoundCount: 9,
        totalPossibleWords: 22,
        letters: "STREAM",
        durationSeconds: 45,
        createdAt: created,
      })
  );

  // List subcollection without secondary filter succeeds (even when empty for Bob)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("game_runs").get()
  );
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("game_runs").get()
  );

  // Immutable game_run update fails
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("game_runs")
      .doc("run_1")
      .update({ score: 9999 })
  );

  // Cross-user read & write fail
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("game_runs").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("game_runs")
      .doc("run_2")
      .set({
        userId: BOB_UID,
        mode: "TIME_KILLER_45S",
        score: 100,
        wordsFoundCount: 3,
        totalPossibleWords: 15,
        letters: "PLANET",
        durationSeconds: 45,
        createdAt: created,
      })
  );
});

test("Leaderboard: filtered mode query succeeds, unfiltered fails, high-score monotonicity & cross-user isolation enforced", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const entryId = `${ALICE_UID}_TIME_KILLER_45S`;

  await assertSucceeds(
    aliceDb.collection("leaderboard").doc(entryId).set({
      userId: ALICE_UID,
      displayName: "Alice",
      mode: "TIME_KILLER_45S",
      score: 250,
      wordsFoundCount: 7,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Higher score update succeeds
  await assertSucceeds(
    aliceDb.collection("leaderboard").doc(entryId).update({
      score: 420,
      wordsFoundCount: 11,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Lower score update rejected
  await assertFails(
    aliceDb.collection("leaderboard").doc(entryId).update({
      score: 100,
      wordsFoundCount: 3,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user overwrite rejected
  await assertFails(
    bobDb.collection("leaderboard").doc(entryId).update({
      score: 999,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Spoofed userId on create rejected
  await assertFails(
    bobDb.collection("leaderboard").doc(`${ALICE_UID}_TIME_KILLER_2M`).set({
      userId: ALICE_UID,
      displayName: "FakeAlice",
      mode: "TIME_KILLER_2M",
      score: 500,
      wordsFoundCount: 12,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Mode-filtered query succeeds (matches Kotlin Repository query)
  await assertSucceeds(
    bobDb
      .collection("leaderboard")
      .where("mode", "==", "TIME_KILLER_45S")
      .get()
  );

  // Unfiltered query rejected
  await assertFails(bobDb.collection("leaderboard").get());

  await assertSucceeds(
    aliceDb.collection("leaderboard").doc(`${ALICE_UID}_SOLO_CATEGORY`).set({
      userId: ALICE_UID,
      displayName: "Alice",
      mode: "SOLO_CATEGORY",
      score: 680,
      wordsFoundCount: 18,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    bobDb
      .collection("leaderboard")
      .where("mode", "==", "SOLO_CATEGORY")
      .get()
  );

  // Tampered future timestamp rejected
  await assertFails(
    bobDb.collection("leaderboard").doc(`${BOB_UID}_TIME_KILLER_45S`).set({
      userId: BOB_UID,
      displayName: "Bob",
      mode: "TIME_KILLER_45S",
      score: 300,
      wordsFoundCount: 8,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Async Challenge Mode: 2-write flow, participant scoping, and cross-user tampering denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext("eve_789").firestore();
  const created = new Date(Date.now() - 5000);
  const challengeId = "challenge_alice_bob_1";

  // Write #1: Challenger Alice plays locally and posts completed score as PENDING challenge for Bob
  await assertSucceeds(
    aliceDb.collection("duel_challenges").doc(challengeId).set({
      challengerId: ALICE_UID,
      challengerName: "Alice",
      opponentId: BOB_UID,
      opponentName: "Bob",
      participantUids: [ALICE_UID, BOB_UID],
      status: "PENDING",
      modeId: "TIME_KILLER_45S",
      categoryId: "ANIMALS",
      durationSeconds: 45,
      boardSeed: 123456,
      challengerScore: 420,
      challengerWords: 7,
      challengerBoards: 1,
      challengerLastWord: "FALCON",
      challengerDone: true,
      opponentScore: 0,
      opponentWords: 0,
      opponentBoards: 0,
      opponentLastWord: "",
      opponentDone: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Scoped participantUids query succeeds for Alice and Bob, fails for Eve or unfiltered
  await assertSucceeds(
    bobDb
      .collection("duel_challenges")
      .where("participantUids", "array-contains", BOB_UID)
      .get()
  );
  await assertFails(eveDb.collection("duel_challenges").doc(challengeId).get());
  await assertFails(eveDb.collection("duel_challenges").get());

  // Alice cannot tamper with Bob's opponentScore
  await assertFails(
    aliceDb.collection("duel_challenges").doc(challengeId).update({
      opponentScore: 0,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Non-participant Eve cannot update
  await assertFails(
    eveDb.collection("duel_challenges").doc(challengeId).update({
      challengerScore: 9999,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Write #2: Opponent Bob plays locally on the same seed and completes PENDING -> COMPLETED in 1 write
  await assertSucceeds(
    bobDb.collection("duel_challenges").doc(challengeId).update({
      status: "COMPLETED",
      opponentScore: 510,
      opponentWords: 9,
      opponentBoards: 1,
      opponentLastWord: "PANTHER",
      opponentDone: true,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Category records: any player can claim when strictly surpassing highScore, lower score rejected", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("category_records").get());

  // Alice sets initial ANIMALS record
  await assertSucceeds(
    aliceDb.collection("category_records").doc("ANIMALS").set({
      categoryId: "ANIMALS",
      holderUid: ALICE_UID,
      holderName: "Alice",
      highScore: 400,
      wordsFound: 6,
      updatedAt: now,
    })
  );

  // Bob cannot overwrite with a lower or equal score
  await assertFails(
    bobDb.collection("category_records").doc("ANIMALS").update({
      holderUid: BOB_UID,
      holderName: "Bob",
      highScore: 400,
      wordsFound: 6,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob succeeds when strictly surpassing Alice's highScore
  await assertSucceeds(
    bobDb.collection("category_records").doc("ANIMALS").update({
      holderUid: BOB_UID,
      holderName: "Bob",
      highScore: 525,
      wordsFound: 8,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Real-time list succeeds for signed-in users
  await assertSucceeds(aliceDb.collection("category_records").get());
});

test("Avatars, coins, progression fields, and new unlockable categories pass Firestore rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      avatarId: "preset:3",
      bestScore45s: 0,
      bestScore2m: 0,
      bestScore5m: 0,
      totalScore: 0,
      totalWordsFound: 0,
      gamesPlayed: 0,
      dailyStreak: 0,
      coins: 50,
      challengesCount: 0,
      unlockedCategories: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Update avatar, coins, challengesCount, unlockedCategories
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      avatarId: "b64:AAAA",
      coins: 200,
      challengesCount: 3,
      unlockedCategories: ["SCIENCE", "BIOLOGY"],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Leaderboard create and avatar-only update (keeping same score) succeed
  const entryId = `${ALICE_UID}_TIME_KILLER_45S`;
  await assertSucceeds(
    aliceDb.collection("leaderboard").doc(entryId).set({
      userId: ALICE_UID,
      displayName: "Alice",
      avatarId: "preset:3",
      mode: "TIME_KILLER_45S",
      score: 300,
      wordsFoundCount: 7,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("leaderboard").doc(entryId).update({
      avatarId: "b64:BBBB",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // New unlockable category records succeed
  await assertSucceeds(
    aliceDb.collection("category_records").doc("CHEMISTRY").set({
      categoryId: "CHEMISTRY",
      holderUid: ALICE_UID,
      holderName: "Alice",
      highScore: 310,
      wordsFound: 6,
      updatedAt: now,
    })
  );
});

test("Mega Grid mode and mega_records: surpassing wordsFound in 2 minutes succeeds, lower rejected", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("mega_records").get());

  // MEGA_GRID leaderboard & profile updates succeed
  await assertSucceeds(
    aliceDb.collection("leaderboard").doc(`${ALICE_UID}_MEGA_GRID`).set({
      userId: ALICE_UID,
      displayName: "Alice",
      avatarId: "preset:1",
      mode: "MEGA_GRID",
      score: 1850,
      wordsFoundCount: 24,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    bobDb.collection("leaderboard").where("mode", "==", "MEGA_GRID").get()
  );

  // Alice sets Science 2-min Mega Grid record (24 words)
  await assertSucceeds(
    aliceDb.collection("mega_records").doc("SCIENCE").set({
      categoryId: "SCIENCE",
      holderUid: ALICE_UID,
      holderName: "Alice",
      wordsFound: 24,
      score: 1850,
      durationSeconds: 120,
      updatedAt: now,
    })
  );

  // Bob cannot overwrite with fewer words (20 < 24), even with higher score
  await assertFails(
    bobDb.collection("mega_records").doc("SCIENCE").update({
      holderUid: BOB_UID,
      holderName: "Bob",
      wordsFound: 20,
      score: 2100,
      durationSeconds: 120,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob succeeds when beating Alice's 24 words (25 words) using 4 minutes (240s)
  await assertSucceeds(
    bobDb.collection("mega_records").doc("SCIENCE").update({
      holderUid: BOB_UID,
      holderName: "Bob",
      wordsFound: 25,
      score: 1920,
      durationSeconds: 240,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // 40s minimum succeeds on new category
  await assertSucceeds(
    aliceDb.collection("mega_records").doc("BIOLOGY").set({
      categoryId: "BIOLOGY",
      holderUid: ALICE_UID,
      holderName: "Alice",
      wordsFound: 12,
      score: 800,
      durationSeconds: 40,
      updatedAt: now,
    })
  );

  // Out-of-bounds duration (< 40s or > 240s) rejected
  await assertFails(
    aliceDb.collection("mega_records").doc("MATH").set({
      categoryId: "MATH",
      holderUid: ALICE_UID,
      holderName: "Alice",
      wordsFound: 10,
      score: 600,
      durationSeconds: 30,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("mega_records").doc("MATH").set({
      categoryId: "MATH",
      holderUid: ALICE_UID,
      holderName: "Alice",
      wordsFound: 10,
      score: 600,
      durationSeconds: 300,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("mega_records").get());
});

