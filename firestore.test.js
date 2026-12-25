const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_001";
const ADMIN_EMAIL = "anishk802211@gmail.com";
const SALES_A_UID = "sales_a_001";
const SALES_B_UID = "sales_b_002";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function adminDb() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
}

function unverifiedAdminSpoofDb() {
  return testEnv.authenticatedContext("spoof_001", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
}

function salesmanDb(uid = SALES_A_UID) {
  return testEnv.authenticatedContext(uid, {
    email: `${uid}@example.com`,
    email_verified: true,
  }).firestore();
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any business data", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("products").where("status", "==", "ACTIVE").get());
  await assertFails(db.collection("customers").where("createdByUid", "==", SALES_A_UID).get());
  await assertFails(db.collection("orders").where("salesmanUid", "==", SALES_A_UID).get());
  await assertFails(db.collection("users").doc(SALES_A_UID).get());
});

test("Unverified email spoof cannot escalate to Admin", async () => {
  const spoofDb = unverifiedAdminSpoofDb();
  const now = new Date(Date.now() - 1000);
  await assertFails(
    spoofDb.collection("products").doc("prod_1").set({
      name: "Spoof Product",
      brand: "Fake",
      category: "Dog Food",
      unit: "1kg",
      mrp: 500,
      purchasePrice: 300,
      sellingPrice: 450,
      stockQty: 10,
      lowStockThreshold: 5,
      status: "ACTIVE",
      createdByUid: "spoof_001",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("User profile: salesman cannot self-assign ADMIN role", async () => {
  const sDb = salesmanDb(SALES_A_UID);
  const now = new Date(Date.now() - 1000);
  await assertFails(
    sDb.collection("users").doc(SALES_A_UID).set({
      userId: SALES_A_UID,
      displayName: "Ravi",
      email: "ravi@example.com",
      role: "ADMIN",
      status: "ACTIVE",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    sDb.collection("users").doc(SALES_A_UID).set({
      userId: SALES_A_UID,
      displayName: "Ravi",
      email: "ravi@example.com",
      role: "SALESMAN",
      status: "ACTIVE",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Products: Admin creates/updates/deletes; Salesman can only list ACTIVE", async () => {
  const aDb = adminDb();
  const sDb = salesmanDb();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aDb.collection("products").doc("prod_active").set({
      name: "Drools Focus Puppy",
      brand: "Drools",
      category: "Dog Food",
      unit: "3kg",
      mrp: 1100,
      purchasePrice: 780,
      sellingPrice: 950,
      stockQty: 40,
      lowStockThreshold: 10,
      status: "ACTIVE",
      createdByUid: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Salesman cannot create/update/delete product
  await assertFails(
    sDb.collection("products").doc("prod_active").update({ sellingPrice: 1, updatedAt: new Date(Date.now() - 500) })
  );
  // Salesman aligned active query succeeds; unfiltered query fails
  await assertSucceeds(sDb.collection("products").where("status", "==", "ACTIVE").get());
  await assertFails(sDb.collection("products").get());
  // Admin can list all products
  await assertSucceeds(aDb.collection("products").get());
});

test("Customers & Orders: Salesman isolation and Admin-only approval", async () => {
  const aDb = adminDb();
  const sADb = salesmanDb(SALES_A_UID);
  const sBDb = salesmanDb(SALES_B_UID);
  const now = new Date(Date.now() - 5000);

  // Salesman A creates customer
  await assertSucceeds(
    sADb.collection("customers").doc("cust_1").set({
      name: "Amit Verma",
      businessName: "Happy Paws Pet Shop",
      mobile: "9876543210",
      address: "Sector 18, Noida",
      city: "Noida",
      gstNumber: "09AABCU9603R1ZM",
      createdByUid: SALES_A_UID,
      createdByName: "Ravi Kumar",
      totalOrders: 0,
      totalSpent: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cross-user customer read denied
  await assertFails(sBDb.collection("customers").doc("cust_1").get());

  // Salesman A cannot submit pre-APPROVED order
  await assertFails(
    sADb.collection("orders").doc("ord_bad").set({
      orderNumber: "GSP-10001",
      orderDateMillis: Date.now() - 1000,
      salesmanUid: SALES_A_UID,
      salesmanName: "Ravi Kumar",
      customerId: "cust_1",
      customerName: "Amit Verma",
      items: [{ productId: "prod_1", productName: "Drools", brand: "Drools", quantity: 2, mrp: 1100, sellingPrice: 950, lineTotal: 1900 }],
      primaryProductName: "Drools",
      primaryBrand: "Drools",
      totalQuantity: 2,
      totalMrp: 2200,
      totalAmount: 1900,
      discountAmount: 100,
      finalAmount: 1800,
      amountPaid: 0,
      paymentStatus: "PENDING",
      orderStatus: "APPROVED",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Salesman A submits valid PENDING order
  await assertSucceeds(
    sADb.collection("orders").doc("ord_1").set({
      orderNumber: "GSP-10002",
      orderDateMillis: Date.now() - 1000,
      salesmanUid: SALES_A_UID,
      salesmanName: "Ravi Kumar",
      customerId: "cust_1",
      customerName: "Amit Verma",
      items: [{ productId: "prod_1", productName: "Drools", brand: "Drools", quantity: 2, mrp: 1100, sellingPrice: 950, lineTotal: 1900 }],
      primaryProductName: "Drools",
      primaryBrand: "Drools",
      totalQuantity: 2,
      totalMrp: 2200,
      totalAmount: 1900,
      discountAmount: 100,
      finalAmount: 1800,
      amountPaid: 0,
      paymentStatus: "PENDING",
      orderStatus: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Salesman A cannot approve own order; Salesman B cannot read it
  await assertFails(
    sADb.collection("orders").doc("ord_1").update({
      orderStatus: "APPROVED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(sBDb.collection("orders").doc("ord_1").get());

  // Salesman A scoped query succeeds; unfiltered query fails
  await assertSucceeds(sADb.collection("orders").where("salesmanUid", "==", SALES_A_UID).get());
  await assertFails(sADb.collection("orders").get());

  // Admin approves order & records payment
  await assertSucceeds(
    aDb.collection("orders").doc("ord_1").update({
      orderStatus: "APPROVED",
      paymentStatus: "PAID",
      amountPaid: 1800,
      approvedAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
