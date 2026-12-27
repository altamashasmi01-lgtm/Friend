const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const HOST_UID = "host_alice";
const PLAYER_UID = "player_bob";
const OUTSIDER_UID = "outsider_eve";
const ROOM_CODE = "TQ7K2M";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function makeRoomPayload(overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    roomCode: ROOM_CODE,
    hostUid: HOST_UID,
    hostName: "Alice",
    category: "CRICKET",
    questionCount: 10,
    secondsPerQuestion: 15,
    questionIds: ["cr_01", "cr_02", "cr_03"],
    status: "LOBBY",
    currentQuestionIndex: 0,
    questionStartedAtMs: 0,
    roundNumber: 1,
    memberUids: [HOST_UID],
    maxPlayers: 6,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function makePlayerPayload(uid, name, role = "PLAYER", overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    roomCode: ROOM_CODE,
    uid,
    displayName: name,
    avatarId: "bolt",
    role,
    score: 0,
    correctCount: 0,
    answeredCount: 0,
    totalResponseMs: 0,
    streak: 0,
    lastQuestionIndex: -1,
    lastAnswerIndex: -1,
    lastAnswerCorrect: false,
    lastPointsEarned: 0,
    lastReactionEmoji: "",
    lastReactionNonce: 0,
    lastReactionAtMs: 0,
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

test("Unauthenticated users cannot access profiles, rooms, players, or chat", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(HOST_UID).get());
  await assertFails(unauth.collection("rooms").doc(ROOM_CODE).get());
  await assertFails(unauth.collection("rooms").doc(ROOM_CODE).set(makeRoomPayload()));
  await assertFails(
    unauth.collection("rooms").doc(ROOM_CODE).collection("messages").doc("m1").get()
  );
});

test("UserProfile is private to its authenticated owner", async () => {
  const aliceDb = testEnv.authenticatedContext(HOST_UID).firestore();
  const eveDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(HOST_UID).set({
      userId: HOST_UID,
      displayName: "Alice",
      avatarId: "crown",
      preferredLang: "EN",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(HOST_UID).update({
      preferredLang: "HI",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(eveDb.collection("users").doc(HOST_UID).get());
  await assertFails(aliceDb.collection("users").get());
  await assertFails(
    aliceDb.collection("users").doc(HOST_UID).update({
      userId: OUTSIDER_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Host creates room + player atomically; friend joins atomically; outsider cannot read players/chat or hijack host", async () => {
  const hostDb = testEnv.authenticatedContext(HOST_UID).firestore();
  const playerDb = testEnv.authenticatedContext(PLAYER_UID).firestore();
  const eveDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  // Host atomic create
  const hostBatch = hostDb.batch();
  hostBatch.set(hostDb.collection("rooms").doc(ROOM_CODE), makeRoomPayload());
  hostBatch.set(
    hostDb.collection("rooms").doc(ROOM_CODE).collection("players").doc(HOST_UID),
    makePlayerPayload(HOST_UID, "Alice", "HOST")
  );
  await assertSucceeds(hostBatch.commit());

  // Unfiltered room list rejected
  await assertFails(eveDb.collection("rooms").get());
  // Member filtered room list succeeds
  await assertSucceeds(
    hostDb.collection("rooms").where("memberUids", "array-contains", HOST_UID).get()
  );

  // Outsider can lookup exact room code before joining, cannot list players or chat
  await assertSucceeds(playerDb.collection("rooms").doc(ROOM_CODE).get());
  await assertFails(
    eveDb.collection("rooms").doc(ROOM_CODE).collection("players").get()
  );
  await assertFails(
    eveDb.collection("rooms").doc(ROOM_CODE).collection("messages").get()
  );

  // Friend joins via atomic batch
  const joinBatch = playerDb.batch();
  joinBatch.update(playerDb.collection("rooms").doc(ROOM_CODE), {
    memberUids: [HOST_UID, PLAYER_UID],
    updatedAt: new Date(Date.now() - 500),
  });
  joinBatch.set(
    playerDb.collection("rooms").doc(ROOM_CODE).collection("players").doc(PLAYER_UID),
    makePlayerPayload(PLAYER_UID, "Bob", "PLAYER")
  );
  await assertSucceeds(joinBatch.commit());

  // Non-host cannot start the game
  await assertFails(
    playerDb.collection("rooms").doc(ROOM_CODE).update({
      status: "PLAYING",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Non-host cannot overwrite host score
  await assertFails(
    playerDb
      .collection("rooms")
      .doc(ROOM_CODE)
      .collection("players")
      .doc(HOST_UID)
      .update({
        score: 9999,
        updatedAt: new Date(Date.now() - 200),
      })
  );

  // Host starts game
  await assertSucceeds(
    hostDb.collection("rooms").doc(ROOM_CODE).update({
      status: "PLAYING",
      currentQuestionIndex: 0,
      questionStartedAtMs: Date.now(),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Player submits answer + reaction burst
  await assertSucceeds(
    playerDb
      .collection("rooms")
      .doc(ROOM_CODE)
      .collection("players")
      .doc(PLAYER_UID)
      .update({
        score: 1250,
        correctCount: 1,
        answeredCount: 1,
        totalResponseMs: 3200,
        streak: 1,
        lastQuestionIndex: 0,
        lastAnswerIndex: 1,
        lastAnswerCorrect: true,
        lastPointsEarned: 1250,
        lastReactionEmoji: "🔥",
        lastReactionNonce: 1,
        lastReactionAtMs: Date.now(),
        updatedAt: new Date(Date.now() - 100),
      })
  );

  // Chat messages allowed for members, immutable once sent, denied for outsiders
  await assertSucceeds(
    playerDb
      .collection("rooms")
      .doc(ROOM_CODE)
      .collection("messages")
      .doc("msg_1")
      .set({
        roomCode: ROOM_CODE,
        senderUid: PLAYER_UID,
        senderName: "Bob",
        senderAvatarId: "bolt",
        text: "Ready to win!",
        createdAt: new Date(Date.now() - 100),
      })
  );
  await assertFails(
    playerDb
      .collection("rooms")
      .doc(ROOM_CODE)
      .collection("messages")
      .doc("msg_1")
      .update({ text: "Edited!" })
  );
  await assertFails(
    eveDb
      .collection("rooms")
      .doc(ROOM_CODE)
      .collection("messages")
      .doc("msg_2")
      .set({
        roomCode: ROOM_CODE,
        senderUid: OUTSIDER_UID,
        senderName: "Eve",
        senderAvatarId: "star",
        text: "Spam",
        createdAt: new Date(Date.now() - 100),
      })
  );

  // Host resets room and player stats on Play Again
  const resetBatch = hostDb.batch();
  resetBatch.update(hostDb.collection("rooms").doc(ROOM_CODE), {
    status: "LOBBY",
    currentQuestionIndex: 0,
    questionStartedAtMs: 0,
    roundNumber: 2,
    questionIds: ["cr_04", "cr_05", "cr_06"],
    updatedAt: new Date(Date.now() - 50),
  });
  resetBatch.update(
    hostDb.collection("rooms").doc(ROOM_CODE).collection("players").doc(PLAYER_UID),
    {
      score: 0,
      correctCount: 0,
      answeredCount: 0,
      totalResponseMs: 0,
      streak: 0,
      lastQuestionIndex: -1,
      lastAnswerIndex: -1,
      lastAnswerCorrect: false,
      lastPointsEarned: 0,
      updatedAt: new Date(Date.now() - 50),
    }
  );
  await assertSucceeds(resetBatch.commit());

  // AI questions: host can write, members can read, non-host cannot write, outsider cannot read
  const aiQPayload = {
    roomCode: ROOM_CODE,
    questionId: "ai_101_00",
    category: "CRICKET",
    questionEn: "Which ground hosted the 2024 T20 World Cup final?",
    questionHi: "2024 T20 विश्व कप फाइनल किस मैदान पर खेला गया?",
    optionsEn: ["Bridgetown", "Melbourne", "Lord's", "Ahmedabad"],
    optionsHi: ["ब्रिजटाउन", "मेलबर्न", "लॉर्ड्स", "अहमदाबाद"],
    correctIndex: 0,
    explanationEn: "Kensington Oval in Bridgetown, Barbados hosted the final.",
    explanationHi: "फाइनल बारबाडोस के ब्रिजटाउन में केंसिंग्टन ओवल में हुआ था।",
    createdAt: new Date(Date.now() - 50),
  };
  await assertSucceeds(
    hostDb.collection("rooms").doc(ROOM_CODE).collection("questions").doc("ai_101_00").set(aiQPayload)
  );
  await assertSucceeds(
    playerDb.collection("rooms").doc(ROOM_CODE).collection("questions").get()
  );
  await assertFails(
    playerDb.collection("rooms").doc(ROOM_CODE).collection("questions").doc("ai_101_01").set({
      ...aiQPayload,
      questionId: "ai_101_01",
    })
  );
  await assertFails(
    eveDb.collection("rooms").doc(ROOM_CODE).collection("questions").get()
  );
});

test("Rejects extra ghost fields, future timestamps, and malformed room codes", async () => {
  const hostDb = testEnv.authenticatedContext(HOST_UID).firestore();
  await assertFails(
    hostDb.collection("rooms").doc(ROOM_CODE).set({
      ...makeRoomPayload(),
      id: ROOM_CODE, // @DocumentId must never be written
    })
  );
  await assertFails(
    hostDb.collection("rooms").doc(ROOM_CODE).set({
      ...makeRoomPayload(),
      createdAt: new Date(Date.now() + 60000), // future timestamp
    })
  );
  await assertFails(
    hostDb.collection("rooms").doc("bad").set(makeRoomPayload({ roomCode: "bad" }))
  );
});
