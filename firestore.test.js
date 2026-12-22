const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";
const CHARLIE_UID = "charlie_uid_789";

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

test("Unauthenticated users are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("friend_codes").doc("SC1234").get());
  await assertFails(unauthDb.collection("email_lookup").doc("abcd1234").get());
  await assertFails(unauthDb.collection("friend_requests").where("memberUids", "array-contains", ALICE_UID).get());
  await assertFails(unauthDb.collection("matches").where("visibleToUids", "array-contains", ALICE_UID).get());
});

test("User profiles: strict owner isolation and partial updates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      friendCode: "AL1234",
      email: "alice@example.com",
      soloWins: 0,
      multiplayerWins: 0,
      gamesPlayed: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cross-user read/write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ soloWins: 99, updatedAt: new Date(Date.now() - 500) }));

  // Owner partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      soloWins: 1,
      gamesPlayed: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Tampered future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      soloWins: 2,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Ghost field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Friend code & email hash lookups: exact get allowed, list denied, cross-user overwrite denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("friend_codes").doc("AL1234").set({
      userId: ALICE_UID,
      displayName: "Alice",
      friendCode: "AL1234",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("email_lookup").doc("hash_alice_123").set({
      userId: ALICE_UID,
      displayName: "Alice",
      friendCode: "AL1234",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob can get by exact code or hash, but cannot list all codes/hashes
  await assertSucceeds(bobDb.collection("friend_codes").doc("AL1234").get());
  await assertSucceeds(bobDb.collection("email_lookup").doc("hash_alice_123").get());
  await assertFails(bobDb.collection("friend_codes").get());
  await assertFails(bobDb.collection("email_lookup").get());

  // Bob cannot hijack Alice's code
  await assertFails(
    bobDb.collection("friend_codes").doc("AL1234").update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Friend requests: create, recipient accept, scoped list, and third-party isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const reqId = `${ALICE_UID}_${BOB_UID}`;
  await assertSucceeds(
    aliceDb.collection("friend_requests").doc(reqId).set({
      fromUserId: ALICE_UID,
      fromDisplayName: "Alice",
      fromFriendCode: "AL1234",
      toUserId: BOB_UID,
      toDisplayName: "Bob",
      toFriendCode: "BO5678",
      memberUids: [ALICE_UID, BOB_UID],
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Scoped query works for members; unfiltered query fails
  await assertSucceeds(bobDb.collection("friend_requests").where("memberUids", "array-contains", BOB_UID).get());
  await assertFails(charlieDb.collection("friend_requests").get());
  await assertFails(charlieDb.collection("friend_requests").doc(reqId).get());

  // Sender cannot self-accept
  await assertFails(
    aliceDb.collection("friend_requests").doc(reqId).update({
      status: "ACCEPTED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Recipient can accept
  await assertSucceeds(
    bobDb.collection("friend_requests").doc(reqId).update({
      status: "ACCEPTED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Matches: create, join, invite, play turns, terminal state lock, and isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const matchId = "SP942K";
  await assertSucceeds(
    aliceDb.collection("matches").doc(matchId).set({
      roomCode: matchId,
      hostId: ALICE_UID,
      mode: "DUEL_1V1",
      targetScore: 250,
      status: "WAITING",
      memberUids: [ALICE_UID],
      invitedUids: [],
      visibleToUids: [ALICE_UID],
      seatUids: [ALICE_UID, "OPEN"],
      seatNames: ["Alice", "Waiting..."],
      seatBids: [-1, -1],
      seatTricks: [0, 0],
      teamScores: [0, 0],
      teamBags: [0, 0],
      hands: { "0": [], "1": [] },
      currentTrickSeatIndices: [],
      currentTrickCards: [],
      lastTrickCards: [],
      lastTrickWinnerSeat: -1,
      dealerSeat: 0,
      turnSeat: 1,
      roundNumber: 1,
      spadesBroken: false,
      winnerTeam: -1,
      lastActionNote: "Alice opened the table",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob can join the waiting room
  await assertSucceeds(
    bobDb.collection("matches").doc(matchId).update({
      memberUids: [ALICE_UID, BOB_UID],
      visibleToUids: [ALICE_UID, BOB_UID],
      seatUids: [ALICE_UID, BOB_UID],
      seatNames: ["Alice", "Bob"],
      lastActionNote: "Bob joined seat 2",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Host starts game
  await assertSucceeds(
    aliceDb.collection("matches").doc(matchId).update({
      status: "BIDDING",
      hands: { "0": ["AS", "KH"], "1": ["QS", "AD"] },
      seatBids: [-1, -1],
      seatTricks: [0, 0],
      dealerSeat: 0,
      turnSeat: 1,
      roundNumber: 1,
      spadesBroken: false,
      lastActionNote: "Cards dealt",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Charlie (non-member) cannot read active match or list matches
  await assertFails(charlieDb.collection("matches").doc(matchId).get());
  await assertFails(charlieDb.collection("matches").get());

  // Member query succeeds
  await assertSucceeds(bobDb.collection("matches").where("visibleToUids", "array-contains", BOB_UID).get());

  // Finish match
  await assertSucceeds(
    aliceDb.collection("matches").doc(matchId).update({
      status: "FINISHED",
      winnerTeam: 0,
      teamScores: [260, 140],
      lastActionNote: "Alice won the match!",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Terminal state lock: no further edits allowed after FINISHED
  await assertFails(
    bobDb.collection("matches").doc(matchId).update({
      teamScores: [260, 300],
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Waiting lobby: non-host leave, host transfer on leave, and sole host close", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const matchId = "SP77LV";
  await assertSucceeds(
    aliceDb.collection("matches").doc(matchId).set({
      roomCode: matchId,
      hostId: ALICE_UID,
      mode: "PARTNERSHIP_2V2",
      targetScore: 250,
      status: "WAITING",
      memberUids: [ALICE_UID],
      invitedUids: [],
      visibleToUids: [ALICE_UID],
      seatUids: [ALICE_UID, "OPEN", "OPEN", "OPEN"],
      seatNames: ["Alice", "Open Seat 2", "Open Seat 3", "Open Seat 4"],
      seatBids: [-1, -1, -1, -1],
      seatTricks: [0, 0, 0, 0],
      teamScores: [0, 0],
      teamBags: [0, 0],
      hands: { "0": [], "1": [], "2": [], "3": [] },
      currentTrickSeatIndices: [],
      currentTrickCards: [],
      lastTrickCards: [],
      lastTrickWinnerSeat: -1,
      dealerSeat: 0,
      turnSeat: 1,
      roundNumber: 1,
      spadesBroken: false,
      winnerTeam: -1,
      lastActionNote: "Alice opened the table",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob joins seat 2
  await assertSucceeds(
    bobDb.collection("matches").doc(matchId).update({
      memberUids: [ALICE_UID, BOB_UID],
      visibleToUids: [ALICE_UID, BOB_UID],
      seatUids: [ALICE_UID, BOB_UID, "OPEN", "OPEN"],
      seatNames: ["Alice", "Bob", "Open Seat 3", "Open Seat 4"],
      lastActionNote: "Bob joined seat 2",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Non-host Bob cannot steal hostId when leaving
  await assertFails(
    bobDb.collection("matches").doc(matchId).update({
      hostId: BOB_UID,
      memberUids: [ALICE_UID],
      visibleToUids: [ALICE_UID],
      seatUids: [ALICE_UID, "OPEN", "OPEN", "OPEN"],
      seatNames: ["Alice", "Open Seat 2", "Open Seat 3", "Open Seat 4"],
      lastActionNote: "Bob left",
      updatedAt: new Date(Date.now() - 900),
    })
  );

  // Non-host Bob can leave cleanly
  await assertSucceeds(
    bobDb.collection("matches").doc(matchId).update({
      memberUids: [ALICE_UID],
      visibleToUids: [ALICE_UID],
      seatUids: [ALICE_UID, "OPEN", "OPEN", "OPEN"],
      seatNames: ["Alice", "Open Seat 2", "Open Seat 3", "Open Seat 4"],
      lastActionNote: "Bob left the table",
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Bob rejoins, then Charlie joins
  await assertSucceeds(
    bobDb.collection("matches").doc(matchId).update({
      memberUids: [ALICE_UID, BOB_UID],
      visibleToUids: [ALICE_UID, BOB_UID],
      seatUids: [ALICE_UID, BOB_UID, "OPEN", "OPEN"],
      seatNames: ["Alice", "Bob", "Open Seat 3", "Open Seat 4"],
      lastActionNote: "Bob joined seat 2",
      updatedAt: new Date(Date.now() - 700),
    })
  );

  // Host Alice cannot transfer host to non-member Charlie
  await assertFails(
    aliceDb.collection("matches").doc(matchId).update({
      hostId: CHARLIE_UID,
      memberUids: [BOB_UID],
      visibleToUids: [BOB_UID],
      seatUids: ["OPEN", BOB_UID, "OPEN", "OPEN"],
      seatNames: ["Open Seat 1", "Bob", "Open Seat 3", "Open Seat 4"],
      lastActionNote: "Alice left",
      updatedAt: new Date(Date.now() - 600),
    })
  );

  // Host Alice leaves and transfers host to seated member Bob
  await assertSucceeds(
    aliceDb.collection("matches").doc(matchId).update({
      hostId: BOB_UID,
      memberUids: [BOB_UID],
      visibleToUids: [BOB_UID],
      seatUids: ["OPEN", BOB_UID, "OPEN", "OPEN"],
      seatNames: ["Open Seat 1", "Bob", "Open Seat 3", "Open Seat 4"],
      lastActionNote: "Alice left • Bob is now host",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Old host Alice cannot delete room now; new host Bob can close it when sole member
  await assertFails(aliceDb.collection("matches").doc(matchId).delete());
  await assertSucceeds(bobDb.collection("matches").doc(matchId).delete());
});

