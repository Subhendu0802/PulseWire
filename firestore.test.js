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

test("Unauthenticated users cannot read or write any PulseWire user data", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection(`users/${ALICE_UID}/watchlist`).get());
  await assertFails(
    unauthDb.doc(`users/${ALICE_UID}/watchlist/NVDA`).set({
      userId: ALICE_UID,
      symbol: "NVDA",
      name: "NVIDIA Corp.",
      sector: "Semiconductors",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/alerts`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/saved_articles`).get());
  await assertFails(unauthDb.doc(`users/${ALICE_UID}/preferences/settings`).get());
});

test("Watchlist CRUD follows exact Kotlin payload and rejects tampering", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  // Valid create matching Kotlin WatchlistRepository (no `id` field)
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/watchlist/NVDA`).set({
      userId: ALICE_UID,
      symbol: "NVDA",
      name: "NVIDIA Corp.",
      sector: "Semiconductors",
      targetPrice: 150.0,
      notes: "Data center demand catalyst",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid partial update preserving userId & createdAt
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/watchlist/NVDA`).update({
      targetPrice: 165.5,
      notes: "Raised after earnings call",
      updatedAt: updated,
    })
  );

  // List own empty or non-empty subcollection succeeds
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/watchlist`).get());

  // Cross-user read & write denied
  await assertFails(bobDb.doc(`users/${ALICE_UID}/watchlist/NVDA`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/watchlist`).get());
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/watchlist/NVDA`).update({
      notes: "Tampered",
      updatedAt: updated,
    })
  );

  // Shadow field / @DocumentId `id` key rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/watchlist/AAPL`).set({
      id: "AAPL",
      userId: ALICE_UID,
      symbol: "AAPL",
      name: "Apple Inc.",
      sector: "Technology",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Immutable createdAt change rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/watchlist/NVDA`).update({
      createdAt: updated,
      updatedAt: updated,
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/watchlist/MSFT`).set({
      userId: ALICE_UID,
      symbol: "MSFT",
      name: "Microsoft",
      sector: "Technology",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  await assertSucceeds(aliceDb.doc(`users/${ALICE_UID}/watchlist/NVDA`).delete());
});

test("Custom alerts CRUD validates enum, bounds, and ownership", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 8000);
  const updated = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/alerts/alert_1`).set({
      userId: ALICE_UID,
      alertType: "PRICE_ABOVE",
      symbolOrKeyword: "NVDA",
      thresholdValue: 145.0,
      enabled: true,
      triggered: false,
      label: "NVDA breaks $145",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Toggle enabled & triggered
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/alerts/alert_1`).update({
      enabled: false,
      triggered: true,
      updatedAt: updated,
    })
  );

  // Reject invalid alertType
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/alerts/alert_bad`).set({
      userId: ALICE_UID,
      alertType: "INVALID_TYPE",
      symbolOrKeyword: "TSLA",
      thresholdValue: 200.0,
      enabled: true,
      triggered: false,
      label: "Bad alert",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject negative threshold
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/alerts/alert_neg`).set({
      userId: ALICE_UID,
      alertType: "PRICE_BELOW",
      symbolOrKeyword: "SPY",
      thresholdValue: -10.0,
      enabled: true,
      triggered: false,
      label: "Negative threshold",
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Saved articles and preferences enforce strict schema and owner isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 8000);
  const updated = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/saved_articles/art_100`).set({
      userId: ALICE_UID,
      articleKey: "art_100",
      title: "Semiconductor capex rises across Asia",
      source: "Global Markets",
      category: "TECH",
      summary: "Major foundries lifted capital guidance for next quarter.",
      articleUrl: "https://example.com/article",
      publishedLabel: "10m ago",
      relatedTicker: "NVDA",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/saved_articles/art_100`).get()
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/preferences/settings`).set({
      userId: ALICE_UID,
      refreshIntervalSec: 30,
      pushNotificationsEnabled: true,
      compactMode: false,
      breakingOnlyAlerts: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/preferences/settings`).update({
      refreshIntervalSec: 60,
      compactMode: true,
      planTier: "PRO",
      subscriptionBilling: "YEARLY",
      lastPaymentId: "pay_test_12345",
      updatedAt: updated,
    })
  );

  // Reject invalid planTier
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/preferences/settings`).update({
      planTier: "ULTIMATE",
      updatedAt: updated,
    })
  );

  // Reject out-of-range refresh interval
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/preferences/settings`).update({
      refreshIntervalSec: 9999,
      updatedAt: updated,
    })
  );
});
