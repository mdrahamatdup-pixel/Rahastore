const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_shopper";
const BOB_UID = "bob_shopper";
const ADMIN_EMAIL = "mdrahamatdup@gmail.com";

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function pastDate(msAgo = 1000) {
  return new Date(Date.now() - msAgo);
}

test("Unauthenticated users cannot read or write store collections", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("products").where("active", "==", true).get());
  await assertFails(db.collection("orders").where("userId", "==", ALICE_UID).get());
  await assertFails(db.collection("users").doc(ALICE_UID).get());
});

test("Verified admin can create, update, and delete products; shoppers cannot", async () => {
  const adminDb = testEnv.authenticatedContext("admin_uid", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();

  const ts = pastDate(5000);
  const productPayload = {
    title: "AeroPulse ANC Earbuds",
    description: "Hybrid noise cancelling wireless earbuds.",
    category: "Audio",
    brand: "AeroPulse",
    price: 34.99,
    originalPrice: 69.99,
    rating: 4.9,
    reviewCount: 412,
    soldCount: 2840,
    stock: 64,
    imageKey: "earbuds",
    sellerName: "AeroPulse Official",
    active: true,
    flashSale: true,
    freeDelivery: true,
    mallVerified: true,
    variants: ["Matte Black"],
    highlights: ["ANC"],
    createdAt: ts,
    updatedAt: ts,
  };

  await assertSucceeds(adminDb.collection("products").doc("prod_1").set(productPayload));
  await assertFails(aliceDb.collection("products").doc("prod_2").set(productPayload));
  await assertSucceeds(aliceDb.collection("products").where("active", "==", true).get());
  await assertFails(aliceDb.collection("products").doc("prod_1").delete());
  await assertSucceeds(adminDb.collection("products").doc("prod_1").update({
    price: 29.99,
    updatedAt: pastDate(500),
  }));
});

test("Spoofed unverified admin email is rejected", async () => {
  const spoofDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const ts = pastDate(3000);
  await assertFails(spoofDb.collection("products").doc("prod_hack").set({
    title: "Fake",
    description: "Fake item",
    category: "Audio",
    price: 10,
    originalPrice: 20,
    stock: 1,
    imageKey: "earbuds",
    active: true,
    flashSale: false,
    freeDelivery: false,
    mallVerified: false,
    createdAt: ts,
    updatedAt: ts,
  }));
});

test("Shopper cart is strictly isolated per user", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cart").doc("item_1").set({
      userId: ALICE_UID,
      productId: "prod_1",
      title: "AeroPulse Earbuds",
      price: 34.99,
      originalPrice: 69.99,
      quantity: 2,
      variant: "Matte Black",
      imageKey: "earbuds",
      selected: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("cart").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("cart").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("cart").doc("item_1").delete());
});

test("Orders enforce ownership on list/get/create and admin status updates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext("admin_uid", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const ts = pastDate(4000);

  await assertSucceeds(
    aliceDb.collection("orders").doc("ord_1").set({
      orderNumber: "RH-123456",
      userId: ALICE_UID,
      customerName: "Alice",
      phone: "01712345678",
      shippingAddress: "123 Market Road",
      city: "Dhaka",
      paymentMethod: "STRIPE_CARD",
      paymentStatus: "PAID_TEST",
      paymentReference: "pi_test_123",
      status: "PENDING",
      subtotal: 34.99,
      deliveryFee: 4.99,
      discount: 0.0,
      totalAmount: 39.98,
      itemCount: 1,
      items: [{ productId: "prod_1", title: "Earbuds", price: 34.99, quantity: 1, variant: "Black", imageKey: "earbuds" }],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(aliceDb.collection("orders").where("userId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("orders").get());
  await assertFails(bobDb.collection("orders").doc("ord_1").get());
  await assertFails(aliceDb.collection("orders").doc("ord_1").update({
    status: "DELIVERED",
    updatedAt: pastDate(500),
  }));
  await assertSucceeds(adminDb.collection("orders").doc("ord_1").update({
    status: "SHIPPED",
    updatedAt: pastDate(500),
  }));
  await assertSucceeds(adminDb.collection("orders").get());
});
