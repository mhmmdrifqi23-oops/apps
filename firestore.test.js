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

function buildValidTransaction(userId, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    userId,
    receiptNumber: "KK-261214-101",
    customerOrPlate: "B 1234 XYZ / Pak Budi",
    serviceDescription: "Ganti Ball Joint & Tie Rod Kiri",
    serviceFee: 250000,
    grossAmount: 850000,
    paymentMethod: "QRIS",
    inputBy: "SAYA",
    parts: [
      { name: "Ball Joint", sourceType: "BUY_NEW", buyPrice: 220000, customerPrice: 350000 },
      { name: "Tie Rod End", sourceType: "STOCK", buyPrice: 0, customerPrice: 250000 },
    ],
    totalPartsCost: 220000,
    totalCustomerPartsPrice: 600000,
    kioskFee: 50000,
    workerShare: 100000,
    netProfit: 480000,
    mySharePercent: 50,
    myShareAmount: 240000,
    partnerShareAmount: 240000,
    settlementStatus: "PENDING",
    proofImageBase64: "dGVzdF9wcm9vZl9qcGVn",
    transactionDateMillis: Date.now(),
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Unauthenticated user: cannot read or write profiles or transactions", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("transactions").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1")
      .set(buildValidTransaction(ALICE_UID))
  );
});

test("Authenticated owner: valid WorkshopProfile create & partial update succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      workshopName: "Bengkel Kaki-Kaki Jaya",
      workshopAddress: "Jl. Otomotif No. 12",
      workshopPhone: "08123456789",
      defaultMySharePercent: 50,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      workshopName: "Bengkel Kaki-Kaki Jaya Utama",
      defaultMySharePercent: 60,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Authenticated owner: valid WorkshopTransaction with customer part prices, serviceFee, and proof photo succeeds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_001")
      .set(buildValidTransaction(ALICE_UID))
  );

  // Also test transaction without optional proofImageBase64
  const txNoProof = buildValidTransaction(ALICE_UID);
  delete txNoProof.proofImageBase64;
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_002")
      .set(txNoProof)
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_001")
      .update({
        settlementStatus: "SETTLED",
        updatedAt: new Date(Date.now() - 500),
      })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_001").delete()
  );
});

test("Security bounds: reject ghost fields, oversized proofImageBase64, invalid enums, and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_bad_id")
      .set(buildValidTransaction(ALICE_UID, { id: "tx_bad_id" }))
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_ghost")
      .set(buildValidTransaction(ALICE_UID, { isAdmin: true }))
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_huge_img")
      .set(buildValidTransaction(ALICE_UID, { proofImageBase64: "A".repeat(360000) }))
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_enum")
      .set(buildValidTransaction(ALICE_UID, { paymentMethod: "BITCOIN" }))
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_future")
      .set(buildValidTransaction(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );
});

test("Cross-user isolation: Alice cannot read, update, or delete Bob's transactions", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("users").doc(BOB_UID)
      .collection("transactions").doc("bob_tx_1")
      .set(buildValidTransaction(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("transactions").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("transactions").doc("bob_tx_1").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("transactions").doc("bob_tx_1")
      .update({ settlementStatus: "SETTLED", updatedAt: new Date(Date.now() - 500) })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("transactions").doc("bob_tx_1").delete()
  );
});
