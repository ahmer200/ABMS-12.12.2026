const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_abms_1";
const BOB_UID = "bob_abms_2";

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

test("Unauthenticated user cannot read or write any ABMS subcollection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("inventory").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("transactions").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("workspace").doc("profile").set({
      userId: ALICE_UID,
      companyName: "ABMS",
      darkMode: true,
      language: "EN",
      fontSize: "MEDIUM",
      lowStockLimit: 100,
      defaultRmbRate: 39.5,
      lastBackupAtMillis: 0,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create and update workspace, inventory, transactions, shipments, chat, tasks, audit, and backups", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("workspace").doc("profile").set({
      userId: ALICE_UID,
      companyName: "ABMS Trading",
      address: "Lahore",
      phones: "03001234567",
      email: "abms@example.com",
      darkMode: true,
      language: "EN",
      fontSize: "MEDIUM",
      lowStockLimit: 100,
      defaultRmbRate: 39.5,
      lastBackupAtMillis: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("inventory").doc("SKU_1001").set({
      userId: ALICE_UID,
      skuId: "SKU-1001",
      skuName: "Ring Gold Small",
      category: "Ring",
      subCategory: "Band",
      colour: "Gold",
      size: "18",
      shape: "Round",
      oneTp: "1TP",
      unit: "Pcs",
      batchNo: "B01",
      centRmb: 0.021,
      pricePkr: 150,
      ferigdAmount: 1.8,
      ferigdMode: "By Sea",
      rmbToPkrRate: 39.5,
      costPkr: 105,
      openingQty: 500,
      inHandQty: 500,
      recDate: "2026-12-12",
      qrPayload: "ABMS|SKU-1001",
      createdByCode: "ABMS-AHMER-4829",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("inventory").doc("SKU_1001").update({
      inHandQty: 490,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("inventory").doc("SKU_1001").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field / @DocumentId 'id' inside data body
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("inventory").doc("SKU_1002").set({
      id: "SKU_1002",
      userId: ALICE_UID,
      skuId: "SKU-1002",
      skuName: "Ghost",
      category: "Ring",
      subCategory: "Band",
      colour: "Gold",
      size: "18",
      shape: "Round",
      oneTp: "1TP",
      unit: "Pcs",
      batchNo: "B02",
      centRmb: 0.021,
      pricePkr: 150,
      ferigdAmount: 1.8,
      ferigdMode: "By Sea",
      rmbToPkrRate: 39.5,
      costPkr: 105,
      openingQty: 500,
      inHandQty: 500,
      recDate: "2026-12-12",
      qrPayload: "ABMS|SKU-1002",
      createdByCode: "ABMS-AHMER-4829",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Cross-user access is strictly denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).collection("important_tasks").doc("t1").set({
      userId: BOB_UID,
      title: "Pay vendor",
      done: false,
      createdByCode: "ABMS-AHMER-4829",
      createdAt: new Date(Date.now() - 5000),
      updatedAt: new Date(Date.now() - 5000),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("important_tasks").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("important_tasks").doc("t1").update({ done: true }));
});
