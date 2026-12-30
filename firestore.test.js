const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";
const CAROL_UID = "carol_uid_003";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, ts) {
  return {
    userId: uid,
    displayName: "Alice",
    darkMode: false,
    soundEnabled: true,
    hapticsEnabled: true,
    ludoWins: 0,
    ludoPlayed: 0,
    snakesWins: 0,
    snakesPlayed: 0,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validRoom(code, hostUid, ts, maxPlayers = 4) {
  return {
    roomCode: code,
    hostUid,
    gameType: "LUDO",
    status: "WAITING",
    maxPlayers,
    memberUids: [hostUid],
    playerNames: ["Alice"],
    botCount: 0,
    botNames: [],
    currentTurnIndex: 0,
    diceValue: 0,
    rolled: false,
    consecutiveSixes: 0,
    ludoPositions: Array(16).fill(-1),
    snakesPositions: [0, 0, 0, 0],
    winnerUid: "",
    lastActionText: "Alice created the room",
    turnVersion: 0,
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write profiles, rooms, or messages", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts)));
  await assertFails(db.collection("rooms").doc("ABC234").get());
  await assertFails(db.collection("rooms").get());
  await assertFails(db.collection("rooms").doc("ABC234").set(validRoom("ABC234", ALICE_UID, ts)));
  await assertFails(db.collection("rooms").doc("ABC234").collection("messages").get());
});

test("UserProfile ownership, darkMode schema validation, and immutable createdAt", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Cross-user read & write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hacked", updatedAt: new Date(Date.now() - 1000) })
  );

  // Partial update allowed (darkMode toggle + stats)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      darkMode: true,
      ludoWins: 1,
      ludoPlayed: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable createdAt mutation denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Extra ghost field denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Multiplayer Room create, host bots, join, start, turn sync, and terminal lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_UID).firestore();
  const ts = new Date(Date.now() - 10000);

  // Host creates room
  await assertSucceeds(aliceDb.collection("rooms").doc("LUDO24").set(validRoom("LUDO24", ALICE_UID, ts, 3)));

  // Extra id field rejected (parity with @DocumentId)
  await assertFails(
    aliceDb.collection("rooms").doc("LUDO25").set({
      id: "LUDO25",
      ...validRoom("LUDO25", ALICE_UID, ts, 2),
    })
  );

  // Filtered list query succeeds; unfiltered list fails
  await assertSucceeds(aliceDb.collection("rooms").where("memberUids", "array-contains", ALICE_UID).get());
  await assertFails(aliceDb.collection("rooms").get());

  // Host adds a bot in waiting lobby
  await assertSucceeds(
    aliceDb.collection("rooms").doc("LUDO24").update({
      botCount: 1,
      botNames: ["Nova Bot"],
      lastActionText: "Host added Nova Bot",
      updatedAt: new Date(Date.now() - 4000),
    })
  );

  // Bob joins waiting room (1 human + 1 bot + Bob = 3/3)
  await assertSucceeds(
    bobDb.collection("rooms").doc("LUDO24").update({
      memberUids: [ALICE_UID, BOB_UID],
      playerNames: ["Alice", "Bob"],
      lastActionText: "Bob joined the lobby",
      updatedAt: new Date(Date.now() - 3000),
    })
  );

  // Bob (non-host) cannot add/remove bots
  await assertFails(
    bobDb.collection("rooms").doc("LUDO24").update({
      botCount: 0,
      botNames: [],
      lastActionText: "Unauthorized bot removal",
      updatedAt: new Date(Date.now() - 2800),
    })
  );

  // Carol cannot join full room (2 humans + 1 bot == 3 max)
  await assertFails(
    carolDb.collection("rooms").doc("LUDO24").update({
      memberUids: [ALICE_UID, BOB_UID, CAROL_UID],
      playerNames: ["Alice", "Bob", "Carol"],
      lastActionText: "Carol tried to sneak in",
      updatedAt: new Date(Date.now() - 2500),
    })
  );

  // Bob (non-host) cannot start the game
  await assertFails(
    bobDb.collection("rooms").doc("LUDO24").update({
      status: "PLAYING",
      lastActionText: "Unauthorized start",
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Host starts game
  await assertSucceeds(
    aliceDb.collection("rooms").doc("LUDO24").update({
      status: "PLAYING",
      lastActionText: "Game started!",
      updatedAt: new Date(Date.now() - 1800),
    })
  );

  // Non-member cannot submit a turn move
  await assertFails(
    carolDb.collection("rooms").doc("LUDO24").update({
      currentTurnIndex: 1,
      diceValue: 6,
      rolled: false,
      consecutiveSixes: 1,
      ludoPositions: Array(16).fill(-1),
      snakesPositions: [0, 0, 0, 0],
      status: "PLAYING",
      winnerUid: "",
      lastActionText: "Intrusion",
      turnVersion: 1,
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Member executes valid turn move incrementing turnVersion
  const nextLudo = Array(16).fill(-1);
  nextLudo[0] = 0;
  await assertSucceeds(
    aliceDb.collection("rooms").doc("LUDO24").update({
      currentTurnIndex: 0,
      diceValue: 6,
      rolled: false,
      consecutiveSixes: 1,
      ludoPositions: nextLudo,
      snakesPositions: [0, 0, 0, 0],
      status: "PLAYING",
      winnerUid: "",
      lastActionText: "Alice left yard!",
      turnVersion: 1,
      updatedAt: new Date(Date.now() - 1200),
    })
  );

  // Finish game (terminal state)
  await assertSucceeds(
    bobDb.collection("rooms").doc("LUDO24").update({
      currentTurnIndex: 1,
      diceValue: 4,
      rolled: false,
      consecutiveSixes: 0,
      ludoPositions: nextLudo,
      snakesPositions: [0, 0, 0, 0],
      status: "FINISHED",
      winnerUid: BOB_UID,
      lastActionText: "Bob wins!",
      turnVersion: 2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Further mutation after FINISHED is locked
  await assertFails(
    aliceDb.collection("rooms").doc("LUDO24").update({
      currentTurnIndex: 0,
      diceValue: 6,
      rolled: false,
      consecutiveSixes: 0,
      ludoPositions: nextLudo,
      snakesPositions: [0, 0, 0, 0],
      status: "PLAYING",
      winnerUid: "",
      lastActionText: "Reopen attempt",
      turnVersion: 3,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Room chat messages are strictly member-scoped and append-only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_UID).firestore();
  const ts = new Date(Date.now() - 10000);

  await assertSucceeds(aliceDb.collection("rooms").doc("CHAT99").set(validRoom("CHAT99", ALICE_UID, ts, 4)));
  await assertSucceeds(
    bobDb.collection("rooms").doc("CHAT99").update({
      memberUids: [ALICE_UID, BOB_UID],
      playerNames: ["Alice", "Bob"],
      lastActionText: "Bob joined",
      updatedAt: new Date(Date.now() - 5000),
    })
  );

  const msgRef = aliceDb.collection("rooms").doc("CHAT99").collection("messages").doc("msg001");
  await assertSucceeds(
    msgRef.set({
      senderUid: ALICE_UID,
      senderName: "Alice",
      text: "Ready to roll!",
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: new Date(Date.now() - 2000),
    })
  );

  // Bob (member) can read messages with matching array-contains query
  const bobMsgs = await assertSucceeds(
    bobDb.collection("rooms").doc("CHAT99").collection("messages")
      .where("memberUids", "array-contains", BOB_UID)
      .get()
  );
  if (bobMsgs.size !== 1) throw new Error("Expected Bob to see 1 message");

  // Carol (non-member) cannot read or send
  await assertFails(
    carolDb.collection("rooms").doc("CHAT99").collection("messages").doc("msg001").get()
  );
  await assertFails(
    carolDb.collection("rooms").doc("CHAT99").collection("messages").doc("msg002").set({
      senderUid: CAROL_UID,
      senderName: "Carol",
      text: "Sneaking in",
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: new Date(Date.now() - 1500),
    })
  );

  // Messages are immutable (no update or delete)
  await assertFails(msgRef.update({ text: "Edited!" }));
  await assertFails(msgRef.delete());
});

test("Friend codes, private friends list, and direct room invites enforce zero-trust rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_UID).firestore();
  const ts = new Date(Date.now() - 3000);

  // Alice and Bob publish friend codes (no PII)
  await assertSucceeds(
    aliceDb.collection("friendCodes").doc("ALICE1").set({
      friendCode: "ALICE1",
      userId: ALICE_UID,
      displayName: "Alice",
      online: true,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    bobDb.collection("friendCodes").doc("BOBBY2").set({
      friendCode: "BOBBY2",
      userId: BOB_UID,
      displayName: "Bob",
      online: true,
      updatedAt: ts,
    })
  );

  // Bob cannot overwrite Alice's friend code
  await assertFails(
    bobDb.collection("friendCodes").doc("ALICE1").update({
      online: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Querying online players succeeds
  const onlineSnap = await assertSucceeds(
    aliceDb.collection("friendCodes").where("online", "==", true).get()
  );
  if (onlineSnap.size !== 2) throw new Error("Expected 2 online players");

  // Alice adds Bob to private friends list
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("friends").doc(BOB_UID).set({
      friendUid: BOB_UID,
      displayName: "Bob",
      friendCode: "BOBBY2",
      addedAt: ts,
    })
  );

  // Self-add denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("friends").doc(ALICE_UID).set({
      friendUid: ALICE_UID,
      displayName: "Alice",
      friendCode: "ALICE1",
      addedAt: ts,
    })
  );

  // Bob cannot read Alice's private friends list
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("friends").get()
  );

  // Alice sends room invite to Bob
  const invRef = aliceDb.collection("roomInvites").doc("inv001");
  await assertSucceeds(
    invRef.set({
      fromUid: ALICE_UID,
      fromName: "Alice",
      toUid: BOB_UID,
      roomCode: "LUDO24",
      gameType: "LUDO",
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Carol cannot read Alice->Bob invite
  await assertFails(carolDb.collection("roomInvites").doc("inv001").get());

  // Bob queries incoming invites and accepts
  const invSnap = await assertSucceeds(
    bobDb.collection("roomInvites").where("toUid", "==", BOB_UID).get()
  );
  if (invSnap.size !== 1) throw new Error("Expected 1 incoming invite");

  await assertSucceeds(
    bobDb.collection("roomInvites").doc("inv001").update({
      status: "ACCEPTED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Solo human host with bots can delete active PLAYING room on leave, multi-human cannot", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  // Solo human + 3 bots room
  await assertSucceeds(aliceDb.collection("rooms").doc("SOLO01").set(validRoom("SOLO01", ALICE_UID, ts, 4)));
  await assertSucceeds(
    aliceDb.collection("rooms").doc("SOLO01").update({
      botCount: 3,
      botNames: ["Bot 1", "Bot 2", "Bot 3"],
      lastActionText: "Bots added",
      updatedAt: new Date(Date.now() - 4000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("rooms").doc("SOLO01").update({
      status: "PLAYING",
      lastActionText: "Started!",
      updatedAt: new Date(Date.now() - 3000),
    })
  );
  // Host leaves solo bot game -> delete succeeds!
  await assertSucceeds(aliceDb.collection("rooms").doc("SOLO01").delete());

  // 2-human room in PLAYING state cannot be deleted mid-game
  await assertSucceeds(aliceDb.collection("rooms").doc("DUO002").set(validRoom("DUO002", ALICE_UID, ts, 2)));
  await assertSucceeds(
    bobDb.collection("rooms").doc("DUO002").update({
      memberUids: [ALICE_UID, BOB_UID],
      playerNames: ["Alice", "Bob"],
      lastActionText: "Bob joined",
      updatedAt: new Date(Date.now() - 3500),
    })
  );
  await assertSucceeds(
    aliceDb.collection("rooms").doc("DUO002").update({
      status: "PLAYING",
      lastActionText: "Started!",
      updatedAt: new Date(Date.now() - 2500),
    })
  );
  await assertFails(aliceDb.collection("rooms").doc("DUO002").delete());
});
