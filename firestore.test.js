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

function validMosquePayload(ownerUid = ALICE_UID) {
  const now = new Date(Date.now() - 2000);
  return {
    ownerUid,
    ownerName: "Alice Rahman",
    visibility: "public",
    name: "Al-Noor Community Mosque",
    description: "Welcoming neighborhood masjid offering daily prayers and youth classes.",
    address: "142 Crescent Way",
    city: "Springfield",
    state: "Illinois",
    country: "United States",
    placeId: "ChIJd8BlQ2BZwokRAFUEcm_qrcA",
    latitude: 39.7817,
    longitude: -89.6501,
    contactPhone: "+1 555-0100",
    capacity: 450,
    amenities: ["Parking", "Wudu", "Women's Section"],
    imageKey: "courtyard",
    prayerTimes: {
      fajr: "05:30 AM",
      dhuhr: "01:15 PM",
      asr: "04:10 PM",
      maghrib: "06:22 PM",
      isha: "07:45 PM",
      jummah: "01:30 PM",
    },
    createdAt: now,
    updatedAt: now,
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

test("Unauthenticated users cannot read or write mosques, announcements, or events", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("mosques").where("visibility", "==", "public").get()
  );
  await assertFails(
    unauthDb.collection("mosques").doc("m_1").set(validMosquePayload())
  );
  await assertFails(
    unauthDb.collection("announcements").where("visibility", "==", "public").get()
  );
  await assertFails(
    unauthDb.collection("events").where("visibility", "==", "public").get()
  );
});

test("Owner can create, update prayer times, and delete mosque; shadow/spoof/cross-user writes fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("mosques").doc("m_noor").set(validMosquePayload(ALICE_UID))
  );

  // Reject extra @DocumentId 'id' field on fresh create
  await assertFails(
    aliceDb.collection("mosques").doc("m_extra").set({
      ...validMosquePayload(ALICE_UID),
      id: "m_extra",
    })
  );

  // Reject identity spoofing on create
  await assertFails(
    bobDb.collection("mosques").doc("m_spoof").set(validMosquePayload(ALICE_UID))
  );

  // Reject unverified mosque creation missing Google Maps placeId
  const missingPlaceId = { ...validMosquePayload(ALICE_UID) };
  delete missingPlaceId.placeId;
  await assertFails(
    aliceDb.collection("mosques").doc("m_unverified").set(missingPlaceId)
  );

  // Reject mosque creation missing state
  const missingState = { ...validMosquePayload(ALICE_UID) };
  delete missingState.state;
  await assertFails(
    aliceDb.collection("mosques").doc("m_nostate").set(missingState)
  );

  // Both Alice and Bob can read public mosque using aligned visibility query
  await assertSucceeds(
    bobDb.collection("mosques").where("visibility", "==", "public").get()
  );
  await assertSucceeds(bobDb.collection("mosques").doc("m_noor").get());

  // Unfiltered list query fails
  await assertFails(bobDb.collection("mosques").get());

  // Owner partial update of prayer times succeeds
  await assertSucceeds(
    aliceDb.collection("mosques").doc("m_noor").update({
      prayerTimes: {
        fajr: "05:25 AM",
        dhuhr: "01:15 PM",
        asr: "04:15 PM",
        maghrib: "06:25 PM",
        isha: "07:50 PM",
        jummah: "01:30 PM",
      },
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user update and delete fail
  await assertFails(
    bobDb.collection("mosques").doc("m_noor").update({
      name: "Hijacked Mosque",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection("mosques").doc("m_noor").delete());

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("mosques").doc("m_noor").update({
      name: "Future Edit",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Only mosque owner can publish announcements & events for their mosque", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("mosques").doc("m_noor").set(validMosquePayload(ALICE_UID))
  );

  // Alice can publish announcement for her own mosque
  await assertSucceeds(
    aliceDb.collection("announcements").doc("a_1").set({
      mosqueId: "m_noor",
      mosqueName: "Al-Noor Community Mosque",
      ownerUid: ALICE_UID,
      visibility: "public",
      title: "Jummah Parking Update",
      body: "Overflow parking is available at the community center lot.",
      priority: "IMPORTANT",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot publish announcement referencing Alice's mosque
  await assertFails(
    bobDb.collection("announcements").doc("a_bob").set({
      mosqueId: "m_noor",
      mosqueName: "Al-Noor Community Mosque",
      ownerUid: BOB_UID,
      visibility: "public",
      title: "Fake Notice",
      body: "Unauthorized post attempt.",
      priority: "URGENT",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice can publish event for her own mosque
  await assertSucceeds(
    aliceDb.collection("events").doc("e_1").set({
      mosqueId: "m_noor",
      mosqueName: "Al-Noor Community Mosque",
      ownerUid: ALICE_UID,
      visibility: "public",
      title: "Friday Seerah Circle",
      description: "Weekly reflection and dinner for families.",
      category: "LECTURE",
      dateLabel: "Fri, Jan 2",
      timeLabel: "7:30 PM - 9:00 PM",
      locationNote: "Main Prayer Hall",
      eventEpochMillis: Date.now() + 86400000,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Both users can list public announcements and events
  await assertSucceeds(
    bobDb.collection("announcements").where("visibility", "==", "public").get()
  );
  await assertSucceeds(
    bobDb.collection("events").where("visibility", "==", "public").get()
  );
});

test("Private profiles and bookmarks are isolated strictly to owner", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Rahman",
      email: "alice@example.com",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("bookmarks")
      .doc("m_noor")
      .set({
        mosqueId: "m_noor",
        mosqueName: "Al-Noor Community Mosque",
        createdAt: now,
      })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bookmarks").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("bookmarks").get()
  );
});
