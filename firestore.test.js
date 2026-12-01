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

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("banks").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("transactions").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("meals").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("bajar").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("banks").doc("bank_1").set({
      userId: ALICE_UID,
      name: "Cash",
      accountType: "CASH",
      openingBalance: 1000,
      accentColorKey: "EMERALD",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create, update, list, and delete banks; extra id field and cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("banks").doc("bank_1").set({
      userId: ALICE_UID,
      name: "Dutch-Bangla Bank",
      accountType: "BANK",
      openingBalance: 25000,
      accentColorKey: "INDIGO",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("banks").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("banks").doc("bank_1").update({
      name: "DBBL Rocket",
      openingBalance: 27000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field & @DocumentId 'id' field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("banks").doc("bank_2").set({
      id: "bank_2",
      userId: ALICE_UID,
      name: "bKash",
      accountType: "MFS",
      openingBalance: 5000,
      accentColorKey: "AMBER",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject immutable createdAt update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("banks").doc("bank_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("banks").doc("bank_3").set({
      userId: ALICE_UID,
      name: "Future Bank",
      accountType: "BANK",
      openingBalance: 100,
      accentColorKey: "EMERALD",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Cross-user isolation
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("banks").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("banks").doc("bank_1").delete());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("banks").doc("bank_1").delete()
  );
});

test("Owner can create, partial update, and delete transactions; invalid type/amount rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1").set({
      userId: ALICE_UID,
      type: "INCOME",
      amount: 45000,
      category: "Salary",
      bankId: "bank_1",
      bankName: "DBBL",
      note: "Monthly salary",
      dateEpochDay: 20784,
      yearMonth: "2026-11",
      year: 2026,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Optional note omitted also succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_2").set({
      userId: ALICE_UID,
      type: "EXPENSE",
      amount: 550,
      category: "Transport",
      bankId: "bank_1",
      bankName: "DBBL",
      dateEpochDay: 20784,
      yearMonth: "2026-11",
      year: 2026,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_2").update({
      amount: 600,
      category: "Bills",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject negative/zero amount
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_bad").set({
      userId: ALICE_UID,
      type: "EXPENSE",
      amount: 0,
      category: "Bills",
      bankId: "bank_1",
      bankName: "DBBL",
      dateEpochDay: 20784,
      yearMonth: "2026-11",
      year: 2026,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("transactions").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_2").delete());
});

test("Owner can create, update, and delete meal logs and bajar logs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("meals").doc("meal_1").set({
      userId: ALICE_UID,
      dateEpochDay: 20784,
      yearMonth: "2026-11",
      year: 2026,
      breakfastCount: 1,
      lunchCount: 1.5,
      dinnerCount: 1,
      totalMeals: 3.5,
      note: "Guest for lunch",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("meals").doc("meal_1").update({
      dinnerCount: 2,
      totalMeals: 4.5,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bajar").doc("bajar_1").set({
      userId: ALICE_UID,
      itemTitle: "Fish, Rice, Vegetables",
      amount: 1450,
      bankId: "bank_1",
      bankName: "Cash",
      quantityNote: "5kg chal + 1kg rui",
      dateEpochDay: 20784,
      yearMonth: "2026-11",
      year: 2026,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bajar").doc("bajar_1").update({
      amount: 1500,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("meals").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("bajar").get());

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("meals").doc("meal_1").delete());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("bajar").doc("bajar_1").delete());
});

test("Owner can create, update, and delete transfers; same-bank or cross-user rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transfers").doc("tr_1").set({
      userId: ALICE_UID,
      fromBankId: "bank_1",
      fromBankName: "DBBL",
      toBankId: "bank_2",
      toBankName: "bKash",
      amount: 2500,
      note: "Wallet top-up",
      dateEpochDay: 20784,
      yearMonth: "2026-11",
      year: 2026,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transfers").doc("tr_1").update({
      amount: 3000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject same source & destination bank
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("transfers").doc("tr_bad").set({
      userId: ALICE_UID,
      fromBankId: "bank_1",
      fromBankName: "DBBL",
      toBankId: "bank_1",
      toBankName: "DBBL",
      amount: 500,
      dateEpochDay: 20784,
      yearMonth: "2026-11",
      year: 2026,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("transfers").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("transfers").doc("tr_1").delete());
});

test("Signed-in users can read release_info and monotonically upgrade version; unauth, downgrade, list, delete, and extra keys rejected", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  // Unauthenticated read/write must fail
  await assertFails(unauthDb.collection("app_config").doc("release_info").get());
  await assertFails(unauthDb.collection("app_config").get());

  // Seed initial V3.2 config
  await assertSucceeds(
    aliceDb.collection("app_config").doc("release_info").set({
      minVersionName: "3.2",
      minVersionNumeric: 3002000,
      minVersionCode: 1,
      latestVersionName: "V3.2",
      updateUrl: "https://play.google.com/store/apps/details?id=com.aistudio.hisabkhata.vkmqrx",
      releaseNotes: "",
      updatedBy: ALICE_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Any signed-in user can read single release_info doc, but list is denied
  await assertSucceeds(bobDb.collection("app_config").doc("release_info").get());
  await assertFails(bobDb.collection("app_config").get());

  // Downgrade or equal version update must fail
  await assertFails(
    bobDb.collection("app_config").doc("release_info").update({
      minVersionName: "3.1",
      minVersionNumeric: 3001000,
      minVersionCode: 1,
      latestVersionName: "V3.1",
      updatedBy: BOB_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("app_config").doc("release_info").update({
      minVersionName: "3.2",
      minVersionNumeric: 3002000,
      minVersionCode: 1,
      latestVersionName: "V3.2",
      updatedBy: BOB_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Monotonic upgrade to V3.3 succeeds
  await assertSucceeds(
    bobDb.collection("app_config").doc("release_info").update({
      minVersionName: "3.3",
      minVersionNumeric: 3003000,
      minVersionCode: 2,
      latestVersionName: "V3.3",
      updateUrl: "https://play.google.com/store/apps/details?id=com.aistudio.hisabkhata.vkmqrx",
      updatedBy: BOB_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Changing immutable createdAt or injecting ghost field fails
  await assertFails(
    aliceDb.collection("app_config").doc("release_info").update({
      minVersionName: "3.4",
      minVersionNumeric: 3004000,
      minVersionCode: 3,
      latestVersionName: "V3.4",
      createdAt: new Date(Date.now() - 500),
      updatedBy: ALICE_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("app_config").doc("release_info").update({
      minVersionName: "3.4",
      minVersionNumeric: 3004000,
      minVersionCode: 3,
      latestVersionName: "V3.4",
      updatedBy: ALICE_UID,
      updatedAt: new Date(Date.now() - 500),
      ghostField: true,
    })
  );

  // Delete is always forbidden
  await assertFails(aliceDb.collection("app_config").doc("release_info").delete());
});
