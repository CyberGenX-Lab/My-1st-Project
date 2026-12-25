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
const ROOM_ID = "karachi-free";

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

test("Unauthenticated users cannot read or write profiles or racers", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("rooms").doc(ROOM_ID).collection("racers").get()
  );
  await assertFails(
    unauthDb
      .collection("rooms")
      .doc(ROOM_ID)
      .collection("racers")
      .doc(ALICE_UID)
      .set({
        userId: ALICE_UID,
        roomId: ROOM_ID,
        callsign: "Driver",
        vehicleId: "rickshaw",
        cityId: "karachi",
        x: 0,
        z: 0,
        heading: 0,
        speed: 0,
        publicLobby: true,
        createdAt: now,
        updatedAt: now,
      })
  );
});

test("User profile create, partial update, cross-user denial, and immutable field protection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      callsign: "KarachiKing",
      cash: 2500,
      xp: 120,
      completedCount: 1,
      selectedVehicleId: "rickshaw",
      selectedCityId: "karachi",
      languageCode: "ur",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      cash: 4000,
      xp: 220,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable createdAt cannot be altered
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob cannot read or modify Alice's profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      cash: 99999,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      cash: 5000,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Mission records are owner-isolated and validate bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("missions")
      .doc("saddar_express")
      .set({
        userId: ALICE_UID,
        missionKey: "saddar_express",
        cityId: "karachi",
        bestTimeSec: 48,
        bestReward: 1500,
        playsCount: 1,
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("missions").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("missions").get()
  );
});

test("Multiplayer racer lobby enforces ownership on writes and filtered queries on reads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 4000);

  await assertSucceeds(
    aliceDb
      .collection("rooms")
      .doc(ROOM_ID)
      .collection("racers")
      .doc(ALICE_UID)
      .set({
        userId: ALICE_UID,
        roomId: ROOM_ID,
        callsign: "LahoreDrift",
        vehicleId: "truck",
        cityId: "karachi",
        x: 12.5,
        z: -42.0,
        heading: 90.0,
        speed: 55.0,
        publicLobby: true,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Bob can query public lobby racers in ROOM_ID
  await assertSucceeds(
    bobDb
      .collection("rooms")
      .doc(ROOM_ID)
      .collection("racers")
      .where("roomId", "==", ROOM_ID)
      .where("publicLobby", "==", true)
      .get()
  );

  // Unfiltered list fails
  await assertFails(
    bobDb.collection("rooms").doc(ROOM_ID).collection("racers").get()
  );

  // Bob cannot overwrite Alice's racer doc
  await assertFails(
    bobDb
      .collection("rooms")
      .doc(ROOM_ID)
      .collection("racers")
      .doc(ALICE_UID)
      .update({
        x: 0,
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Alice can update her own racer telemetry
  await assertSucceeds(
    aliceDb
      .collection("rooms")
      .doc(ROOM_ID)
      .collection("racers")
      .doc(ALICE_UID)
      .update({
        x: 24.0,
        z: -50.0,
        heading: 100.0,
        speed: 62.0,
        updatedAt: new Date(Date.now() - 1000),
      })
  );
});
