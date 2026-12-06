const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_swing_123";
const BOB_UID = "bob_swing_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validCreateTradePayload(uid = ALICE_UID, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    symbol: "HDFCBANK",
    companyName: "HDFC Bank Ltd",
    tradeMode: "SWING",
    entryPrice: 1720.0,
    targetPrice: 1850.0,
    stopLossPrice: 1660.0,
    quantity: 15,
    plannedDays: 14,
    status: "OPEN",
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

test("Unauthenticated user cannot read or write paper trades or portfolio settings", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("paper_trades").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("paper_trades")
      .doc("t1")
      .set(validCreateTradePayload())
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("paper_profile")
      .doc("settings")
      .get()
  );
});

test("Owner can list, create, update open swing trade, close it, and delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("paper_trades");

  // List empty subcollection succeeds
  await assertSucceeds(col.get());

  // Create valid swing trade
  await assertSucceeds(col.doc("trade_1").set(validCreateTradePayload()));

  // Edit open levels
  await assertSucceeds(
    col.doc("trade_1").update({
      targetPrice: 1890.0,
      stopLossPrice: 1675.0,
      plannedDays: 21,
      notes: "Cup and handle breakout",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Close open swing trade at target
  await assertSucceeds(
    col.doc("trade_1").update({
      status: "TARGET_HIT",
      exitPrice: 1890.0,
      actualDaysTaken: 9,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Terminal state lock: subsequent update on TARGET_HIT fails
  await assertFails(
    col.doc("trade_1").update({
      exitPrice: 1950.0,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Owner can delete trade
  await assertSucceeds(col.doc("trade_1").delete());
});

test("Enforces SWING-only rules, price validation, no ghost fields, and timestamp bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("paper_trades");

  // Reject intraday (< 2 days)
  await assertFails(
    col.doc("intraday_1").set(validCreateTradePayload(ALICE_UID, { plannedDays: 1 }))
  );

  // Reject non-SWING tradeMode
  await assertFails(
    col
      .doc("mode_1")
      .set(validCreateTradePayload(ALICE_UID, { tradeMode: "INTRADAY" }))
  );

  // Reject target <= entry
  await assertFails(
    col
      .doc("bad_target")
      .set(validCreateTradePayload(ALICE_UID, { targetPrice: 1700.0 }))
  );

  // Reject stopLoss >= entry
  await assertFails(
    col
      .doc("bad_sl")
      .set(validCreateTradePayload(ALICE_UID, { stopLossPrice: 1730.0 }))
  );

  // Reject extra id field or ghost field
  await assertFails(
    col.doc("ghost_id").set(validCreateTradePayload(ALICE_UID, { id: "ghost_id" }))
  );
  await assertFails(
    col
      .doc("ghost_field")
      .set(validCreateTradePayload(ALICE_UID, { isVerified: true }))
  );

  // Reject future client timestamp
  await assertFails(
    col.doc("future_ts").set(
      validCreateTradePayload(ALICE_UID, {
        createdAt: new Date(Date.now() + 60000),
      })
    )
  );
});

test("Cross-user isolation blocks Bob from reading or modifying Alice's swing trades and profile", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("paper_trades")
      .doc("alice_trade")
      .set(validCreateTradePayload(ALICE_UID));
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("paper_profile")
      .doc("settings")
      .set({
        userId: ALICE_UID,
        startingCapital: 500000.0,
        createdAt: new Date(Date.now() - 5000),
        updatedAt: new Date(Date.now() - 5000),
      });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("paper_trades").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("paper_trades")
      .doc("alice_trade")
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("paper_trades")
      .doc("alice_trade")
      .update({ notes: "Hijacked", updatedAt: new Date(Date.now() - 1000) })
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("paper_profile")
      .doc("settings")
      .get()
  );
});

test("Portfolio settings enforces docId 'settings' and capital bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const profileCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("paper_profile");

  const now = new Date(Date.now() - 2000);
  await assertSucceeds(
    profileCol.doc("settings").set({
      userId: ALICE_UID,
      startingCapital: 500000.0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    profileCol.doc("settings").update({
      startingCapital: 1000000.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject wrong docId or tiny capital
  await assertFails(
    profileCol.doc("custom").set({
      userId: ALICE_UID,
      startingCapital: 500000.0,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    profileCol.doc("settings").update({
      startingCapital: 100.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
