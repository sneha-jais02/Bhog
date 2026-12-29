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

  // Admin can edit own profile fields (keeping role ADMIN)
  await assertSucceeds(
    adminDb.collection("users").doc(ADMIN_UID).update({
      displayName: "Sneha (Owner)",
      updatedAt: pastDate(1000),
    })
  );

  // Admin CANNOT assign/change a role to itself
  await assertFails(
    adminDb.collection("users").doc(ADMIN_UID).update({
      role: "VENDOR",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    adminDb.collection("users").doc(ADMIN_UID).update({
      role: "CUSTOMER",
      updatedAt: pastDate(500),
    })
  );

  // Admin CAN assign non-admin roles to other users, and CANNOT promote another user to ADMIN
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, "CUSTOMER", 0));
  });
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).update({
      role: "VENDOR",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    adminDb.collection("users").doc(ALICE_UID).update({
      role: "ADMIN",
      updatedAt: pastDate(400),
    })
  );

  // If bootstrapped Admin doc was previously set to SUPPORT, owner can restore it back to ADMIN
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ADMIN_UID).update({
      role: "SUPPORT",
      updatedAt: pastDate(2000),
    });
  });
  await assertSucceeds(
    adminDb.collection("users").doc(ADMIN_UID).update({
      role: "ADMIN",
      updatedAt: pastDate(300),
    })
  );
  // Spoofed unverified admin email cannot self-elevate
  await assertFails(
    spoofDb.collection("users").doc(ADMIN_UID).update({
      role: "ADMIN",
      updatedAt: pastDate(200),
    })
  );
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

test("Atomic order + initial tracking event batch works for customer (UPI & WALLET) and blocks spoofing", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, "CUSTOMER", 50000));
    await db.collection("users").doc(BOB_UID).set(validUserPayload(BOB_UID, "CUSTOMER", 50000));
  });

  // 1. Atomic UPI order + initial tracking event (mirrors BhogRepository.placeOrder)
  const upiOrderRef = alice.collection("orders").doc("ord_atomic_upi");
  const upiEventRef = upiOrderRef.collection("events").doc("ev_atomic_1");
  const upiBatch = alice.batch();
  upiBatch.set(upiOrderRef, validOrderPayload(ALICE_UID));
  upiBatch.set(upiEventRef, {
    orderId: "ord_atomic_upi",
    status: "PLACED",
    title: "Order placed",
    note: "UPI Intent · Ref pay_test_AABB11",
    actorName: "Alice",
    actorRole: "CUSTOMER",
    createdAt: pastDate(2000),
  });
  await assertSucceeds(upiBatch.commit());

  // 2. Atomic WALLET order + tracking event + balance decrement + wallet tx
  const wltOrderRef = alice.collection("orders").doc("ord_atomic_wlt");
  const wltEventRef = wltOrderRef.collection("events").doc("ev_atomic_2");
  const aliceUserRef = alice.collection("users").doc(ALICE_UID);
  const wltTxRef = aliceUserRef.collection("wallet_transactions").doc("tx_wlt_1");
  const wltBatch = alice.batch();
  wltBatch.update(aliceUserRef, {
    walletBalancePaise: 45100,
    updatedAt: pastDate(1000),
  });
  wltBatch.set(wltOrderRef, {
    ...validOrderPayload(ALICE_UID),
    paymentMethod: "WALLET",
    paymentStatus: "PAID",
    paymentRef: "pay_wlt_CCDD22",
  });
  wltBatch.set(wltEventRef, {
    orderId: "ord_atomic_wlt",
    status: "PLACED",
    title: "Order placed",
    note: "Paid via Bhog Wallet · Ref pay_wlt_CCDD22",
    actorName: "Alice",
    actorRole: "CUSTOMER",
    createdAt: pastDate(1000),
  });
  wltBatch.set(wltTxRef, {
    userId: ALICE_UID,
    type: "ORDER_PAYMENT",
    amountPaise: 4900,
    balanceAfterPaise: 45100,
    title: "Order #C_WLT",
    paymentMethod: "WALLET",
    paymentRef: "pay_wlt_CCDD22",
    orderId: "ord_atomic_wlt",
    createdAt: pastDate(1000),
  });
  await assertSucceeds(wltBatch.commit());

  // 3. Negative: Bob cannot attach an event to Alice's order or create an orphan event
  await assertFails(
    bob.collection("orders").doc("ord_atomic_upi").collection("events").doc("ev_spoof").set({
      orderId: "ord_atomic_upi",
      status: "DELIVERED",
      title: "Fake delivery",
      note: "Spoofed event",
      actorName: "Bob",
      actorRole: "DELIVERY",
      createdAt: pastDate(1000),
    })
  );
  await assertFails(
    bob.collection("orders").doc("nonexistent_ord").collection("events").doc("ev_orphan").set({
      orderId: "nonexistent_ord",
      status: "PLACED",
      title: "Orphan event",
      note: "No parent order",
      actorName: "Bob",
      actorRole: "CUSTOMER",
      createdAt: pastDate(1000),
    })
  );
});

test("Flexible subscriptions support daily, weekends, custom days, edits, pause/resume, and legacy docs", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();

  const baseSub = {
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
    createdAt: pastDate(5000),
    updatedAt: pastDate(5000),
  };

  // Create weekend subscription
  await assertSucceeds(
    alice.collection("subscriptions").doc("sub_flex").set({
      ...baseSub,
      frequency: "WEEKENDS",
      deliveryDays: ["SAT", "SUN"],
    })
  );

  // Edit to custom days + quantity + slot + address
  await assertSucceeds(
    alice.collection("subscriptions").doc("sub_flex").update({
      frequency: "CUSTOM",
      deliveryDays: ["MON", "WED", "FRI"],
      quantity: 2,
      slot: "7–8 AM",
      area: "Bandra West",
      addressText: "4A Sea View, Bandra West - 400050",
      pincode: "400050",
      updatedAt: pastDate(2000),
    })
  );

  // Pause and resume
  await assertSucceeds(
    alice.collection("subscriptions").doc("sub_flex").update({
      status: "PAUSED",
      updatedAt: pastDate(1500),
    })
  );
  await assertSucceeds(
    alice.collection("subscriptions").doc("sub_flex").update({
      status: "ACTIVE",
      updatedAt: pastDate(1000),
    })
  );

  // Legacy subscription (no frequency/deliveryDays) still works and can be upgraded
  await assertSucceeds(alice.collection("subscriptions").doc("sub_legacy").set(baseSub));
  await assertSucceeds(
    alice.collection("subscriptions").doc("sub_legacy").update({
      status: "PAUSED",
      updatedAt: pastDate(1000),
    })
  );

  // Reject empty days and invalid day code
  await assertFails(
    alice.collection("subscriptions").doc("sub_flex").update({
      deliveryDays: [],
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    alice.collection("subscriptions").doc("sub_flex").update({
      deliveryDays: ["MON", "FUNDAY"],
      updatedAt: pastDate(500),
    })
  );

  // Atomic live subscription + first SUBSCRIPTION order + event + wallet debit + long HTTPS imageKey
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, "CUSTOMER", 50000));
  });
  const longSubUrl = "https://images.unsplash.com/photo-1606293926075-69a00dbfde81?auto=format&fit=crop&w=1080&q=80&bhog_sub=morning_marigold_daily";
  const subRef = alice.collection("subscriptions").doc("sub_live_1");
  const ordRef = alice.collection("orders").doc("ord_sub_live_1");
  const evRef = ordRef.collection("events").doc("ev_sub_live_1");
  const txRef = alice.collection("users").doc(ALICE_UID).collection("wallet_transactions").doc("tx_sub_live_1");
  const subBatch = alice.batch();
  subBatch.update(alice.collection("users").doc(ALICE_UID), {
    walletBalancePaise: 45100,
    updatedAt: pastDate(400),
  });
  subBatch.set(subRef, {
    ...baseSub,
    imageKey: longSubUrl,
    frequency: "DAILY",
    deliveryDays: ["MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN"],
    createdAt: pastDate(400),
    updatedAt: pastDate(400),
  });
  subBatch.set(ordRef, {
    ...validOrderPayload(ALICE_UID),
    paymentMethod: "WALLET",
    paymentStatus: "PAID",
    paymentRef: "pay_wlt_SUB111",
    subscriptionId: "sub_live_1",
    sourceType: "SUBSCRIPTION",
    etaLabel: "First drop · 6–7 AM (Daily)",
    createdAt: pastDate(400),
    updatedAt: pastDate(400),
  });
  subBatch.set(evRef, {
    orderId: "ord_sub_live_1",
    status: "PLACED",
    title: "Subscription activated",
    note: "LIVE Daily plan · First drop scheduled for 6–7 AM",
    actorName: "Alice",
    actorRole: "CUSTOMER",
    createdAt: pastDate(400),
  });
  subBatch.set(txRef, {
    userId: ALICE_UID,
    type: "SUBSCRIPTION_DEBIT",
    amountPaise: 4900,
    balanceAfterPaise: 45100,
    title: "Sub: Fresh Marigold Mix",
    paymentMethod: "WALLET",
    paymentRef: "pay_wlt_SUB111",
    orderId: "ord_sub_live_1",
    createdAt: pastDate(400),
  });
  await assertSucceeds(subBatch.commit());
});

test("Role-based access enforces Support reschedule, Admin logo/banner/categories, Vendor own products, and Delivery limits", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const supportDb = testEnv.authenticatedContext("sup_role", { email: "sup@bhog.in", email_verified: true }).firestore();
  const vendorDb = testEnv.authenticatedContext("ven_role", { email: "ven@bhog.in", email_verified: true }).firestore();
  const deliveryDb = testEnv.authenticatedContext("del_role", { email: "del@bhog.in", email_verified: true }).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc("sup_role").set(validUserPayload("sup_role", "SUPPORT", 0));
    await db.collection("users").doc("ven_role").set(validUserPayload("ven_role", "VENDOR", 0));
    await db.collection("users").doc("del_role").set(validUserPayload("del_role", "DELIVERY", 0));
    await db.collection("orders").doc("ord_rbac").set(validOrderPayload(ALICE_UID));
    await db.collection("products").doc("prod_other").set({
      name: "Other Vendor Flower",
      description: "Desc",
      categoryId: "cat_flowers",
      categoryName: "Flowers",
      pricePaise: 5000,
      unit: "250 g",
      imageKey: "img_cat_flowers",
      keywords: "flower",
      templeOrigin: "Farm",
      vendorId: "other_ven",
      vendorName: "Other",
      stockQty: 10,
      subscribable: true,
      active: true,
      rating: 4.8,
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    });
  });

  // Admin: update site settings with logoKey & bannerKey + add category
  await assertSucceeds(
    adminDb.collection("settings").doc("site").set({
      themePreset: "KESARI_BLUE",
      shopName: "Bhog",
      tagline: "Fresh morning flowers",
      heroTitle: "Dawn Pooja Blossoms",
      heroSubtitle: "Delivered by 7 AM",
      servicePincodes: ["400053"],
      deliverySlots: ["5–6 AM", "6–7 AM", "7–8 AM"],
      contactPhone: "+919820010808",
      logoKey: "ic_bhog_logo",
      bannerKey: "img_cat_diya_kit",
      updatedAt: pastDate(2000),
    })
  );
  await assertSucceeds(
    adminDb.collection("categories").doc("cat_garlands").set({
      name: "Garlands",
      iconKey: "flowers",
      imageKey: "img_cat_flowers",
      sortOrder: 2,
      active: true,
      updatedAt: pastDate(2000),
    })
  );

  // Vendor: create & edit own product, blocked from editing other vendor's product
  await assertSucceeds(
    vendorDb.collection("products").doc("prod_ven_own").set({
      name: "Mogra Garland",
      description: "Fresh morning garland",
      categoryId: "cat_garlands",
      categoryName: "Garlands",
      pricePaise: 6500,
      unit: "1 garland",
      imageKey: "img_cat_flowers",
      keywords: "mogra gajra",
      templeOrigin: "Nashik Farm",
      vendorId: "ven_role",
      vendorName: "Nashik Florals",
      stockQty: 25,
      subscribable: true,
      active: true,
      rating: 4.9,
      createdAt: pastDate(2000),
      updatedAt: pastDate(2000),
    })
  );
  const longHttpsUrl = "https://images.unsplash.com/photo-1606293926075-69a00dbfde81?auto=format&fit=crop&w=1080&q=80&bhog_vendor=nashik_florals_morning";
  await assertSucceeds(
    vendorDb.collection("products").doc("prod_ven_own").update({
      pricePaise: 7000,
      stockQty: 18,
      imageKey: longHttpsUrl,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    vendorDb.collection("products").doc("prod_other").update({
      pricePaise: 100,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    vendorDb.collection("products").doc("prod_other").delete()
  );
  await assertSucceeds(
    vendorDb.collection("products").doc("prod_ven_own").delete()
  );

  // Support: can reschedule slot + etaLabel, blocked from modifying totalPaise
  await assertSucceeds(
    supportDb.collection("orders").doc("ord_rbac").update({
      slot: "7–8 AM",
      etaLabel: "Rescheduled to 7–8 AM",
      updatedAt: pastDate(1500),
    })
  );
  await assertFails(
    supportDb.collection("orders").doc("ord_rbac").update({
      totalPaise: 0,
      updatedAt: pastDate(1000),
    })
  );

  // Delivery: can mark OUT_FOR_DELIVERY & DELIVERED, blocked from editing totalPaise or categories
  await assertSucceeds(
    deliveryDb.collection("orders").doc("ord_rbac").update({
      orderStatus: "OUT_FOR_DELIVERY",
      etaLabel: "Arriving in 15 mins",
      deliveryPartnerId: "del_role",
      deliveryPartnerName: "Raju",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    deliveryDb.collection("orders").doc("ord_rbac").update({
      totalPaise: 100,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    deliveryDb.collection("categories").doc("cat_garlands").delete()
  );
});



