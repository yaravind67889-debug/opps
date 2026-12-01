const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_usr_123";
const BOB_UID = "bob_usr_456";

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

test("Unauthenticated user: cannot read or write user profiles or orders", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("orders").doc("ORD-2026-1001").get());
  await assertFails(unauthDb.collection("orders").get());
  await assertFails(
    unauthDb.collection("orders").doc("ORD-2026-1001").set({
      userId: ALICE_UID,
      customerEmail: "alice@example.com",
      idempotencyKey: "IDEM-1",
      variantId: "var_gp_500",
      productTitle: "Google Play",
      denomination: 500,
      quantity: 1,
      totalAmountInr: 480,
      assignedUpiAccountId: "upi_icici",
      assignedUpiVpa: "redeemhub@icici",
      status: "PENDING",
      paymentMethod: "UPI",
      sparksUsed: 0,
      sparksDiscountInr: 0,
      createdAt: new Date(Date.now() - 1000),
      expiresAt: Date.now() + 300000,
    })
  );
});

test("Public Storefront: Anyone can read categories and products, non-admin cannot write", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("categories").doc("cat_gaming").set({
      name: "Gaming",
      iconName: "sports_esports",
      colorHex: "#7C4DFF",
      productCount: 4,
    });
    await context.firestore().collection("products").doc("prod_gp").set({
      categoryId: "cat_gaming",
      title: "Google Play Gift Card",
      description: "Instant gift card",
      brand: "Google Play",
      badge: "INSTANT",
      rating: 4.9,
      isActive: true,
    });
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertSucceeds(unauthDb.collection("categories").doc("cat_gaming").get());
  await assertSucceeds(unauthDb.collection("products").doc("prod_gp").get());
  await assertSucceeds(unauthDb.collection("products").get());

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  await assertFails(
    aliceDb.collection("products").doc("prod_hack").set({ title: "Hacked" })
  );
});

test("Authenticated owner: user profile create/partial update and role-escalation rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const created = new Date(Date.now() - 2000);

  // Reject self-assigned ADMIN role
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      name: "Alice",
      email: "alice@example.com",
      role: "ADMIN",
      status: "VERIFIED",
      walletBalanceInr: 1000,
      sparks: 500,
      createdAt: created,
    })
  );

  // Valid USER profile creation (mirrors FirestoreSyncManager.syncUserProfile)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      name: "Alice",
      email: "alice@example.com",
      role: "USER",
      status: "VERIFIED",
      walletBalanceInr: 1000,
      sparks: 500,
      createdAt: created,
    })
  );

  // Valid partial update on subsequent sign-in (mirrors FirestoreSyncManager.syncUserProfile)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      name: "Alice Updated",
      walletBalanceInr: 1500,
      sparks: 600,
    })
  );

  // Reject immutable createdAt or role mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "ADMIN",
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
    })
  );
});

test("Authenticated owner: UPI & Wallet order creation and UTR submission succeed; invalid transitions fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const created = new Date(Date.now() - 1000);

  // UPI order creation (mirrors FirestoreSyncManager.syncOrderToCloud)
  await assertSucceeds(
    aliceDb.collection("orders").doc("ORD-2026-1001").set({
      userId: ALICE_UID,
      customerEmail: "alice@example.com",
      idempotencyKey: "IDEM-12345",
      variantId: "var_gp_500",
      productTitle: "Google Play Gift Card",
      denomination: 500,
      quantity: 1,
      totalAmountInr: 480,
      assignedUpiAccountId: "upi_icici",
      assignedUpiVpa: "redeemhub@icici",
      screenshotAttached: false,
      status: "PENDING",
      paymentMethod: "UPI",
      sparksUsed: 2000,
      sparksDiscountInr: 20,
      codeExpirationDate: "31 Dec 2027",
      createdAt: created,
      expiresAt: Date.now() + 300000,
    })
  );

  // Wallet instant order creation
  await assertSucceeds(
    aliceDb.collection("orders").doc("ORD-2026-1002").set({
      userId: ALICE_UID,
      customerEmail: "alice@example.com",
      idempotencyKey: "IDEM-67890",
      variantId: "var_gp_500",
      productTitle: "Google Play Gift Card",
      denomination: 500,
      quantity: 1,
      totalAmountInr: 480,
      assignedUpiAccountId: "wallet_direct",
      assignedUpiVpa: "WALLET_BALANCE",
      screenshotAttached: false,
      status: "COMPLETED",
      paymentMethod: "WALLET",
      sparksUsed: 0,
      sparksDiscountInr: 0,
      codeExpirationDate: "31 Dec 2027",
      createdAt: created,
      expiresAt: Date.now() + 300000,
      revealedCode: "ENC:IV:CIPHER",
    })
  );

  // Invalid UTR/Txn ID (>12 chars) fails
  await assertFails(
    aliceDb.collection("orders").doc("ORD-2026-1001").update({
      utrNumber: "1234567890123",
      screenshotAttached: true,
      status: "PROCESSING",
    })
  );

  // Valid alphanumeric Transaction ID or shorter UTR submission succeeds
  await assertSucceeds(
    aliceDb.collection("orders").doc("ORD-2026-1001").update({
      utrNumber: "TXN98765",
      screenshotAttached: true,
      status: "PROCESSING",
    })
  );

  // Re-submitting UTR once PROCESSING is rejected (terminal/state lock)
  await assertFails(
    aliceDb.collection("orders").doc("ORD-2026-1001").update({
      utrNumber: "999999999999",
      screenshotAttached: true,
      status: "PROCESSING",
    })
  );
});

test("Cross-user isolation & filtered query alignment", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("orders").doc("ord_alice_secret").set({
      userId: ALICE_UID,
      customerEmail: "alice@example.com",
      idempotencyKey: "IDEM-SEC",
      variantId: "var_gp_500",
      productTitle: "Google Play",
      denomination: 500,
      quantity: 1,
      totalAmountInr: 480,
      assignedUpiAccountId: "upi_icici",
      assignedUpiVpa: "redeemhub@icici",
      status: "COMPLETED",
      paymentMethod: "WALLET",
      sparksUsed: 0,
      sparksDiscountInr: 0,
      createdAt: new Date(Date.now() - 10000),
      expiresAt: Date.now() + 300000,
      revealedCode: "ENC:IV:CIPHER",
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();

  await assertSucceeds(aliceDb.collection("orders").where("userId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("orders").get());

  await assertFails(bobDb.collection("orders").doc("ord_alice_secret").get());
  await assertFails(bobDb.collection("orders").where("userId", "==", ALICE_UID).get());
  await assertFails(bobDb.collection("orders").doc("ord_alice_secret").update({ status: "CANCELLED" }));
});

test("Email spoofing test: unverified admin email cannot act as admin", async () => {
  const spoofedAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: "redeemhub67889@gmail.com",
    email_verified: false,
  }).firestore();

  await assertFails(
    spoofedAdminDb.collection("categories").doc("cat_new").set({
      name: "Spoof",
      iconName: "bolt",
      colorHex: "#000000",
      productCount: 0,
    })
  );
});

test("Tournaments & Task Submissions: admin controls creation/review; user enrolls & submits own proof", async () => {
  const adminDb = testEnv.authenticatedContext("admin_uid_1", {
    email: "redeemhub67889@gmail.com",
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();

  // Admin creates tournament; non-admin cannot
  await assertFails(
    aliceDb.collection("tournaments").doc("tourn_1").set({
      id: "tourn_1",
      title: "Unauthorized Tourney",
      gameType: "SPEED_ARENA",
      mode: "SOLO",
      prizePoolSparks: 500,
      maxSlots: 10,
      enrolledCount: 0,
      isActive: true,
      createdAt: Date.now(),
    })
  );
  await assertSucceeds(
    adminDb.collection("tournaments").doc("tourn_1").set({
      id: "tourn_1",
      title: "Speed Rush Cup",
      gameType: "SPEED_ARENA",
      mode: "SOLO",
      prizePoolSparks: 500,
      roomCode: "RUSH2026",
      inviteLink: "",
      maxSlots: 10,
      enrolledCount: 0,
      isActive: true,
      createdAt: Date.now(),
    })
  );

  // User enrolls (+1 enrolledCount), cannot spoof prize pool
  await assertSucceeds(
    aliceDb.collection("tournaments").doc("tourn_1").update({ enrolledCount: 1 })
  );
  await assertFails(
    aliceDb.collection("tournaments").doc("tourn_1").update({ prizePoolSparks: 999999 })
  );

  // User submits task proof with status PENDING; cannot self-approve or read others' submissions
  await assertSucceeds(
    aliceDb.collection("task_submissions").doc("sub_1").set({
      id: "sub_1",
      taskId: "task_1",
      userId: ALICE_UID,
      userEmail: "alice@example.com",
      taskTitle: "Daily Check-in",
      proofContent: "Completed screenshot URL",
      proofType: "TEXT",
      status: "PENDING",
      timestamp: Date.now(),
    })
  );
  await assertFails(
    aliceDb.collection("task_submissions").doc("sub_1").update({ status: "APPROVED" })
  );
  await assertFails(
    bobDb.collection("task_submissions").doc("sub_1").get()
  );
  await assertSucceeds(
    aliceDb.collection("task_submissions").where("userId", "==", ALICE_UID).get()
  );
  await assertSucceeds(
    adminDb.collection("task_submissions").doc("sub_1").update({ status: "APPROVED" })
  );

  // Image proof with extractorHint succeeds for owner
  await assertSucceeds(
    aliceDb.collection("task_submissions").doc("sub_img_1").set({
      id: "sub_img_1",
      taskId: "task_ref",
      userId: ALICE_UID,
      userEmail: "alice@example.com",
      taskTitle: "Referral Proof",
      proofContent: "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD",
      proofType: "IMAGE",
      extractorHint: "Show verified referral username",
      rewardType: "WALLET",
      rewardAmount: 50,
      status: "PENDING",
      timestamp: Date.now(),
    })
  );
});

test("Leaderboard Profiles: signed-in users can read rankings & update own profile without PII", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();

  await assertFails(unauthDb.collection("leaderboard_profiles").get());

  await assertSucceeds(
    aliceDb.collection("leaderboard_profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      sparks: 1200,
      tasksCompletedCount: 4,
      combinedScore: 1600,
      updatedAt: Date.now(),
    })
  );

  // Reject PII fields on leaderboard_profiles
  await assertFails(
    bobDb.collection("leaderboard_profiles").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      email: "bob@example.com",
      sparks: 500,
      tasksCompletedCount: 1,
      combinedScore: 600,
      updatedAt: Date.now(),
    })
  );

  // Bob cannot overwrite Alice's leaderboard row, but can read the leaderboard list
  await assertFails(
    bobDb.collection("leaderboard_profiles").doc(ALICE_UID).update({ sparks: 0 })
  );
  await assertSucceeds(bobDb.collection("leaderboard_profiles").get());
});

test("Admin Alerts: signed-in users can create alerts; ONLY yaravind67889@gmail.com can read, update, or delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const otherAdminDb = testEnv.authenticatedContext("other_admin", { email: "redeemhub67889@gmail.com", email_verified: true }).firestore();
  const spoofedPrimaryAdminDb = testEnv.authenticatedContext("spoof_primary", { email: "yaravind67889@gmail.com", email_verified: false }).firestore();
  const primaryAdminDb = testEnv.authenticatedContext("primary_admin", { email: "yaravind67889@gmail.com", email_verified: true }).firestore();

  // Signed-in customer submits UTR -> creates admin alert
  await assertSucceeds(
    aliceDb.collection("admin_alerts").doc("alert_utr_ORD1").set({
      id: "alert_utr_ORD1",
      alertType: "ORDER_APPROVAL",
      title: "New Payment Approval Needed",
      message: "Order #ORD1 submitted UTR 123456789012",
      targetTab: "APPROVALS",
      isRead: false,
      triggeredByUid: ALICE_UID,
      createdAt: Date.now(),
    })
  );

  // Regular user and other admins CANNOT read or update admin alerts
  await assertFails(aliceDb.collection("admin_alerts").doc("alert_utr_ORD1").get());
  await assertFails(aliceDb.collection("admin_alerts").get());
  await assertFails(otherAdminDb.collection("admin_alerts").doc("alert_utr_ORD1").get());
  await assertFails(otherAdminDb.collection("admin_alerts").get());
  await assertFails(otherAdminDb.collection("admin_alerts").doc("alert_utr_ORD1").update({ isRead: true }));
  await assertFails(spoofedPrimaryAdminDb.collection("admin_alerts").get());

  // Primary alert admin (yaravind67889@gmail.com verified) CAN read, update, and delete
  await assertSucceeds(primaryAdminDb.collection("admin_alerts").doc("alert_utr_ORD1").get());
  await assertSucceeds(primaryAdminDb.collection("admin_alerts").get());
  await assertSucceeds(primaryAdminDb.collection("admin_alerts").doc("alert_utr_ORD1").update({ isRead: true }));
  await assertSucceeds(primaryAdminDb.collection("admin_alerts").doc("alert_utr_ORD1").delete());
});

test("Device Bindings removed: all reads and writes to device_bindings are denied", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const adminDb = testEnv.authenticatedContext("admin_uid_1", { email: "redeemhub67889@gmail.com", email_verified: true }).firestore();

  await assertFails(unauthDb.collection("device_bindings").doc("dev_1").get());
  await assertFails(aliceDb.collection("device_bindings").doc("dev_1").get());
  await assertFails(aliceDb.collection("device_bindings").doc("dev_1").set({
    deviceId: "dev_1",
    userId: ALICE_UID,
    email: "alice@example.com",
  }));
  await assertFails(adminDb.collection("device_bindings").get());
  await assertFails(adminDb.collection("device_bindings").doc("dev_1").delete());
});

test("Admin Catalog & Product Creation: batch product+variant write succeeds; invalid IDs and non-admin writes fail", async () => {
  const adminDb = testEnv.authenticatedContext("admin_uid_1", {
    email: "yaravind67889@gmail.com",
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();

  const prodId = "prod_custom_101";
  const varId = "var_custom_101";
  const batch = adminDb.batch();
  batch.set(adminDb.collection("products").doc(prodId), {
    id: prodId,
    categoryId: "cat_gaming",
    title: "Valorant Points Card",
    description: "Instant region free code",
    brand: "Riot Games",
    badge: "HOT DEAL",
    rating: 4.8,
    colorGradientStart: "#1E88E5",
    colorGradientEnd: "#0D47A1",
    imageUrl: "",
    isActive: true,
  });
  batch.set(adminDb.collection("product_variants").doc(varId), {
    id: varId,
    productId: prodId,
    denominationInr: 1000,
    discountPercent: 10,
    priceInr: 900,
    stockCount: 0,
    promoOffer: "NONE",
  });
  await assertSucceeds(batch.commit());

  // Invalid document ID with spaces must be rejected by isValidId()
  await assertFails(
    adminDb.collection("products").doc("invalid space id").set({
      id: "invalid space id",
      categoryId: "cat_gaming",
      title: "Bad ID",
      description: "",
      brand: "Brand",
      badge: "FEATURED",
      isActive: true,
    })
  );

  // Admin UPI account, Task, and Hero Banner writes succeed; non-admin writes fail
  await assertSucceeds(
    adminDb.collection("upi_accounts").doc("upi_primary_1").set({
      id: "upi_primary_1",
      accountName: "Hub Merchant",
      upiVpa: "hubmerchant@bank",
      bankName: "Bank",
      isActive: true,
      priorityOrder: 0,
      receivedOrderCount: 0,
      dailyOrderCount: 0,
      dailyLimit: 10,
      lastUsedDate: "",
      lastAssignedAt: 0,
      isPausedByLimit: false,
    })
  );
  await assertSucceeds(
    adminDb.collection("tasks").doc("task_ref_1").set({
      id: "task_ref_1",
      title: "Invite a Friend",
      description: "Share referral code",
      rewardCoins: 100,
      rewardType: "WALLET",
      rewardAmount: 100,
      category: "REFERRAL",
      proofType: "IMAGE",
      extractorHint: "Attach referral screenshot",
      isCompleted: false,
    })
  );
  await assertSucceeds(
    adminDb.collection("hero_banners").doc("banner_1").set({
      id: "banner_1",
      title: "Flash Drop",
      subtitle: "Up to 15% off",
      badge: "NEW",
      imageUrl: "",
      sortOrder: 0,
      isActive: true,
    })
  );

  await assertFails(
    aliceDb.collection("upi_accounts").doc("upi_alice").set({
      id: "upi_alice",
      accountName: "Alice",
      upiVpa: "alice@bank",
    })
  );
  await assertFails(
    aliceDb.collection("hero_banners").doc("banner_alice").set({
      id: "banner_alice",
      title: "Hack",
      isActive: true,
    })
  );
  await assertFails(
    aliceDb.collection("tasks").doc("task_alice").set({
      id: "task_alice",
      title: "Fake Task",
    })
  );
});

test("User Order Expiry & Field Integrity: owner can expire own PENDING order, cannot tamper price", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const created = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("orders").doc("ORD-EXP-1").set({
      userId: ALICE_UID,
      customerEmail: "alice@example.com",
      idempotencyKey: "IDEM-EXP",
      variantId: "var_1",
      productTitle: "Gift Card",
      denomination: 500,
      quantity: 1,
      totalAmountInr: 450,
      assignedUpiAccountId: "upi_1",
      assignedUpiVpa: "merchant@bank",
      status: "PENDING",
      paymentMethod: "UPI",
      sparksUsed: 0,
      sparksDiscountInr: 0,
      createdAt: created,
      expiresAt: Date.now() - 1000,
    })
  );

  // Tampering totalAmountInr is denied
  await assertFails(
    aliceDb.collection("orders").doc("ORD-EXP-1").update({
      totalAmountInr: 1,
      status: "EXPIRED",
    })
  );

  // Valid PENDING -> EXPIRED transition succeeds
  await assertSucceeds(
    aliceDb.collection("orders").doc("ORD-EXP-1").update({
      status: "EXPIRED",
    })
  );

  // Set up reserved code for expired order
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("inventory_codes").doc("code_101").set({
      id: "code_101",
      variantId: "var_1",
      encryptedCode: "ENC:1",
      status: "RESERVED",
      orderId: "ORD-EXP-1",
      assignedAt: Date.now() - 3000,
      expirationDate: "31 Dec 2027",
    });
  });

  // User successfully releases reserved code back to AVAILABLE after order expiry
  await assertSucceeds(
    aliceDb.collection("inventory_codes").doc("code_101").update({
      status: "AVAILABLE",
      orderId: null,
      assignedAt: null,
    })
  );
});

test("Game Scores: user can record own game score with userId matching auth.uid", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();

  await assertSucceeds(
    aliceDb.collection("game_scores").doc("score_1").set({
      id: "score_1",
      userId: ALICE_UID,
      gameType: "REACTION",
      score: 215,
      rating: "Pro Gamer Level",
      challengeToken: "tok_123",
      timestamp: Date.now(),
    })
  );

  // Bob cannot record score with Alice's userId
  await assertFails(
    bobDb.collection("game_scores").doc("score_2").set({
      id: "score_2",
      userId: ALICE_UID,
      gameType: "REACTION",
      score: 100,
      rating: "Average",
      challengeToken: "tok_456",
      timestamp: Date.now(),
    })
  );
});

test("Notifications & Campaigns: admin can create notifications for users; non-admin cannot send to other users", async () => {
  const adminDb = testEnv.authenticatedContext("admin_uid_1", {
    email: "yaravind67889@gmail.com",
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();

  // Admin sends campaign notification to Alice
  await assertSucceeds(
    adminDb.collection("notifications").doc("notif_camp_1").set({
      id: "notif_camp_1",
      userId: ALICE_UID,
      title: "Flash Drop 20% Off",
      message: "Enjoy 20% discount on Steam gift cards today!",
      type: "PROMO",
      isRead: false,
      timestamp: Date.now(),
    })
  );

  // Alice can read her notification
  await assertSucceeds(aliceDb.collection("notifications").doc("notif_camp_1").get());

  // Bob cannot read Alice's notification
  await assertFails(bobDb.collection("notifications").doc("notif_camp_1").get());

  // Alice cannot send notification targeting Bob
  await assertFails(
    aliceDb.collection("notifications").doc("notif_hack_1").set({
      id: "notif_hack_1",
      userId: BOB_UID,
      title: "Spam",
      message: "Unsolicited message",
      type: "PROMO",
      isRead: false,
      timestamp: Date.now(),
    })
  );
});



