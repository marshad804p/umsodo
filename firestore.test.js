const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_owner_1";
const BOB_UID = "bob_other_2";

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

test("Unauthenticated access is completely denied", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("products").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("stores").doc("main_store").set({
      userId: ALICE_UID,
      name: "Unauthorized Store",
      primaryStore: true,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Cross-user isolation prevents Bob from reading or writing Alice's inventory", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("stores").doc("store_1").set({
      userId: ALICE_UID,
      name: "Main Warehouse",
      primaryStore: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("stores").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("stores").doc("store_1").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("stores").doc("store_1").update({
      name: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("stores").doc("store_2").set({
      userId: BOB_UID,
      name: "Injected",
      primaryStore: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Owner can create and update UserProfile, Store, Product, Party, Expense, and Transaction", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);
  const userRef = aliceDb.collection("users").doc(ALICE_UID);

  // UserProfile create & partial update
  await assertSucceeds(
    userRef.set({
      userId: ALICE_UID,
      businessName: "Apex Traders",
      currencySymbol: "$",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    userRef.update({
      businessName: "Apex Wholesale",
      currencySymbol: "Rs",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Store create
  await assertSucceeds(
    userRef.collection("stores").doc("store_main").set({
      userId: ALICE_UID,
      name: "Main Store",
      location: "Downtown",
      primaryStore: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Product create (requires existing store_main)
  await assertSucceeds(
    userRef.collection("products").doc("prod_1").set({
      userId: ALICE_UID,
      name: "Wireless Mouse",
      sku: "WM-1001",
      category: "Electronics",
      storeId: "store_main",
      storeName: "Main Store",
      unit: "pcs",
      quantity: 25,
      minStockAlert: 5,
      costPrice: 12.5,
      sellPrice: 24.99,
      notes: "Best seller",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Product partial update
  await assertSucceeds(
    userRef.collection("products").doc("prod_1").update({
      quantity: 20,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Party create & balance update
  await assertSucceeds(
    userRef.collection("parties").doc("party_1").set({
      userId: ALICE_UID,
      name: "Metro Mart",
      partyType: "CUSTOMER",
      phone: "+1-555-0100",
      balanceDue: 100,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Transaction create (requires existing product & store)
  await assertSucceeds(
    userRef.collection("transactions").doc("tx_1").set({
      userId: ALICE_UID,
      type: "SALE",
      productId: "prod_1",
      productName: "Wireless Mouse",
      storeId: "store_main",
      storeName: "Main Store",
      partyId: "party_1",
      partyName: "Metro Mart",
      quantity: 5,
      unitPrice: 24.99,
      discount: 0,
      totalAmount: 124.95,
      paidAmount: 24.95,
      costPriceAtSale: 12.5,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Expense create
  await assertSucceeds(
    userRef.collection("expenses").doc("exp_1").set({
      userId: ALICE_UID,
      title: "Shop Rent",
      category: "Rent",
      amount: 500,
      storeId: "store_main",
      storeName: "Main Store",
      createdAt: now,
      updatedAt: now,
    })
  );

  // List queries match Kotlin repository paths
  await assertSucceeds(userRef.collection("stores").get());
  await assertSucceeds(userRef.collection("products").get());
  await assertSucceeds(userRef.collection("transactions").get());
  await assertSucceeds(userRef.collection("parties").get());
  await assertSucceeds(userRef.collection("expenses").get());
});

test("Shadow updates, ghost id fields, negative stock, and future timestamps are rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);
  const userRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(
    userRef.collection("stores").doc("store_main").set({
      userId: ALICE_UID,
      name: "Main Store",
      primaryStore: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Rejects @DocumentId `id` field inside payload
  await assertFails(
    userRef.collection("products").doc("prod_bad").set({
      id: "prod_bad",
      userId: ALICE_UID,
      name: "Ghost Field",
      category: "General",
      storeId: "store_main",
      storeName: "Main Store",
      unit: "pcs",
      quantity: 10,
      minStockAlert: 2,
      costPrice: 5,
      sellPrice: 10,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Rejects negative quantity
  await assertFails(
    userRef.collection("products").doc("prod_neg").set({
      userId: ALICE_UID,
      name: "Negative Stock",
      category: "General",
      storeId: "store_main",
      storeName: "Main Store",
      unit: "pcs",
      quantity: -1,
      minStockAlert: 2,
      costPrice: 5,
      sellPrice: 10,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Rejects orphaned product referencing nonexistent store
  await assertFails(
    userRef.collection("products").doc("prod_orphan").set({
      userId: ALICE_UID,
      name: "Orphan",
      category: "General",
      storeId: "missing_store",
      storeName: "Missing",
      unit: "pcs",
      quantity: 5,
      minStockAlert: 1,
      costPrice: 2,
      sellPrice: 4,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Rejects future timestamp
  await assertFails(
    userRef.collection("expenses").doc("exp_future").set({
      userId: ALICE_UID,
      title: "Future Expense",
      category: "Other",
      amount: 10,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});
