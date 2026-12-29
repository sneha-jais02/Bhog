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
const ADMIN_UID = "admin_sneha";
const ADMIN_EMAIL = "sneha.jaiswal.2102@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const pastDate = (msAgo = 5000) => new Date(Date.now() - msAgo);

function validUserPayload(uid, role = "CUSTOMER", walletBalancePaise = 0) {
  const now = pastDate(5000);
  return {
    userId: uid,
    displayName: "Devotee User",
    email: role === "ADMIN" ? ADMIN_EMAIL : `${uid}@example.com`,
    phone: "+919820010808",
    role,
    walletBalancePaise,
    createdAt: now,
    updatedAt: now,
  };
}

function validOrderPayload(uid) {
  const now = pastDate(5000);
  return {
    userId: uid,
    customerName: "Alice",
    customerPhone: "+919820010808",
    addressText: "12 Lotus Heights, Andheri West, Mumbai - 400053",
    area: "Andheri West",
    pincode: "400053",
    slot: "6–7 AM",
    itemsSummary: "1× Fresh Marigold Mix",
    itemCount: 1,
    subtotalPaise: 4900,
    deliveryFeePaise: 0,
    totalPaise: 4900,
    paymentMethod: "UPI",
    paymentStatus: "TEST_PAID",
    paymentRef: "pay_test_AABB11",
    orderStatus: "PLACED",
    etaLabel: "Scheduled for 6–7 AM",
    rating: 0,
    sourceType: "ONCE",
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

test("Unauthenticated users cannot read or write Bhog collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("products").get());
  await assertFails(unauth.collection("orders").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("orders").doc("ord_1").set(validOrderPayload(ALICE_UID)));
});

test("User profile creation blocks self-assigned ADMIN role and initial wallet inflation", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, "CUSTOMER", 0)));
  await assertFails(alice.collection("users").doc(BOB_UID).set(validUserPayload(BOB_UID, "CUSTOMER", 0)));
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      role: "ADMIN",
      updatedAt: pastDate(1000),
    })
  );

  // Fresh attacker cannot self-create ADMIN or starting balance
  const eve = testEnv.authenticatedContext("eve_789", { email: "eve@example.com", email_verified: true }).firestore();
  await assertFails(eve.collection("users").doc("eve_789").set(validUserPayload("eve_789", "ADMIN", 0)));
  await assertFails(eve.collection("users").doc("eve_789").set(validUserPayload("eve_789", "CUSTOMER", 50000)));
});

test("Admin bootstrapped email with verified flag can manage theme settings and roles", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const spoofDb = testEnv.authenticatedContext("spoof_1", { email: ADMIN_EMAIL, email_verified: false }).firestore();

  const sitePayload = {
    themePreset: "TULSI_CREAM",
    shopName: "Bhog",
    tagline: "Fresh flowers every morning",
    heroTitle: "Morning temple blossoms",
    heroSubtitle: "Delivered by 7 AM",
    servicePincodes: ["400053", "400001"],
    deliverySlots: ["5–6 AM", "6–7 AM", "7–8 AM"],
    contactPhone: "+919820010808",
    updatedAt: pastDate(2000),
  };

  await assertFails(spoofDb.collection("settings").doc("site").set(sitePayload));
  await assertSucceeds(adminDb.collection("settings").doc("site").set(sitePayload));
  await assertSucceeds(adminDb.collection("users").doc(ADMIN_UID).set(validUserPayload(ADMIN_UID, "ADMIN", 0)));
});

test("Cross-user isolation on users, addresses, wallet transactions, and orders", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, "CUSTOMER", 50000));
    await db.collection("users").doc(BOB_UID).set(validUserPayload(BOB_UID, "CUSTOMER", 50000));
    await db.collection("orders").doc("alice_ord").set(validOrderPayload(ALICE_UID));
  });

  // Owner succeeds with scoped query matching Kotlin repository
  await assertSucceeds(alice.collection("orders").where("userId", "==", ALICE_UID).get());
  await assertSucceeds(alice.collection("orders").doc("alice_ord").get());

  // Unfiltered query & cross-user reads/writes fail
  await assertFails(bob.collection("orders").get());
  await assertFails(bob.collection("orders").doc("alice_ord").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bob.collection("orders").doc("alice_ord").update({
      orderStatus: "DELIVERED",
      updatedAt: pastDate(1000),
    })
  );
});

test("Wallet top-up bounds, addresses, subscriptions, and order events follow parity rules", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, "CUSTOMER", 0)));

  // Bounded top-up succeeds; huge jump fails
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      walletBalancePaise: 50000,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      walletBalancePaise: 2500000,
      updatedAt: pastDate(500),
    })
  );

  // Order create rejects @DocumentId `id` field inside payload
  await assertFails(
    alice.collection("orders").doc("bad_ord").set({
      id: "bad_ord",
      ...validOrderPayload(ALICE_UID),
    })
  );

  // Valid order create + live tracking event + cancel while PLACED
  await assertSucceeds(alice.collection("orders").doc("ord_ok").set(validOrderPayload(ALICE_UID)));
  await assertSucceeds(
    alice.collection("orders").doc("ord_ok").collection("events").doc("ev_1").set({
      orderId: "ord_ok",
      status: "PLACED",
      title: "Order placed",
      note: "UPI · Ref pay_test_AABB11",
      actorName: "Alice",
      actorRole: "CUSTOMER",
      createdAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    alice.collection("orders").doc("ord_ok").update({
      orderStatus: "CANCELLED",
      updatedAt: pastDate(500),
    })
  );

  // Future timestamp rejected
  await assertFails(
    alice.collection("orders").doc("ord_future").set({
      ...validOrderPayload(ALICE_UID),
      createdAt: new Date(Date.now() + 120000),
      updatedAt: new Date(Date.now() + 120000),
    })
  );

  // Valid subscription create and 2-tap skip tomorrow
  await assertSucceeds(
    alice.collection("subscriptions").doc("sub_1").set({
      userId: ALICE_UID,
      productId: "prod_marigold_mix",
      productName: "Fresh Marigold Mix",
      unit: "250 g",
      imageKey: "img_cat_flowers",
      pricePaise: 4900,
      quantity: 1,
      slot: "6–7 AM",
      area: "Andheri West",
      addressText: "12 Lotus Heights, Andheri West - 400053",
      pincode: "400053",
      status: "ACTIVE",
      skippedDates: [],
      deliveredDates: [],
      startDate: "2026-12-28",
      createdAt: pastDate(3000),
      updatedAt: pastDate(3000),
    })
  );
  await assertSucceeds(
    alice.collection("subscriptions").doc("sub_1").update({
      skippedDates: ["2026-12-29"],
      updatedAt: pastDate(1000),
    })
  );
});

test("Support ticket blocks self-refund escalation by customer", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const supportDb = testEnv.authenticatedContext("sup_1", { email: "support@bhog.in", email_verified: true }).firestore();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc("sup_1").set(validUserPayload("sup_1", "SUPPORT", 0));
  });

  await assertFails(
    alice.collection("tickets").doc("t_bad").set({
      userId: ALICE_UID,
      customerName: "Alice",
      orderId: "ord_ok",
      category: "Freshness",
      subject: "Bad flowers",
      description: "Give me money",
      status: "REFUNDED",
      refundAmountPaise: 50000,
      createdAt: pastDate(2000),
      updatedAt: pastDate(2000),
    })
  );

  await assertSucceeds(
    alice.collection("tickets").doc("t_ok").set({
      userId: ALICE_UID,
      customerName: "Alice",
      orderId: "ord_ok",
      category: "Freshness",
      subject: "Delayed drop",
      description: "Morning garland arrived 20 minutes late.",
      status: "OPEN",
      refundAmountPaise: 0,
      createdAt: pastDate(2000),
      updatedAt: pastDate(2000),
    })
  );

  await assertSucceeds(
    supportDb.collection("tickets").doc("t_ok").update({
      status: "REFUNDED",
      resolutionNote: "Credited ₹49 to Bhog Wallet.",
      refundAmountPaise: 4900,
      assignedAgentName: "Priya",
      updatedAt: pastDate(500),
    })
  );
});
