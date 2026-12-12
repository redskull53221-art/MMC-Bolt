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
const ADMIN_UID = "admin_789";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

test("Unauthenticated user: denied from user profiles, conversations, usageLogs, and ai_admin", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("conversations").get()
  );
  await assertFails(unauthDb.collection("systemConfig").doc("ai_admin").get());
  await assertFails(
    unauthDb.collection("usageLogs").where("userId", "==", ALICE_UID).get()
  );
});

test("Public catalog: guests and users can read plans and public systemConfig, but cannot write", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("plans").doc("free").set({
      name: "FREE",
      monthlyPricePkr: 0,
      yearlyPricePkr: 0,
      questionLimit: 100,
      questionWindow: "rolling_hour",
      imageLimit: 1,
      imageWindow: "rolling_hour",
      allowedAssistants: ["FRIDAY"],
      freeImagesEnabled: false,
      enabled: true,
      updatedAt: new Date(Date.now() - 1000),
    });
    await db.collection("systemConfig").doc("public").set({
      platformName: "MMC BOLT",
      tagline: "Your Intelligence. Your Power.",
      announcementBanner: "",
      maintenanceMode: false,
      enabledAssistants: ["MMC_BOLT", "FRIDAY", "CODDER", "BIGAPPLE"],
      enabledPaymentProviders: ["stripe", "paypal", "jazzcash", "easypaisa"],
      updatedAt: new Date(Date.now() - 1000),
    });
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertSucceeds(unauthDb.collection("plans").get());
  await assertSucceeds(unauthDb.collection("systemConfig").doc("public").get());

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("plans").doc("free").update({ monthlyPricePkr: 999 })
  );
  await assertFails(
    aliceDb.collection("systemConfig").doc("public").update({ maintenanceMode: true })
  );
});

test("User profile: create free plan succeeds, self-upgrade or shadow field rejected, cross-user PII denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      planId: "free",
      banned: false,
      preferredTheme: "dark",
      preferredLanguage: "en",
      notificationsEnabled: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Allowed preference update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredTheme: "light",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject self-upgrading planId
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      planId: "mmc_plus",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject creating profile directly on pro plan
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      planId: "pro",
      banned: false,
      preferredTheme: "dark",
      preferredLanguage: "en",
      notificationsEnabled: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cross-user PII read denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
});

test("Conversations & messages: owner CRUD succeeds, cross-user denied, @DocumentId id injection rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").set({
      userId: ALICE_UID,
      title: "Homework Help",
      folder: "Homework",
      activeAssistant: "FRIDAY",
      lastMessagePreview: "Explain quadratic equations",
      messageCount: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("conv_1")
      .collection("messages")
      .doc("msg_1")
      .set({
        userId: ALICE_UID,
        conversationId: "conv_1",
        role: "user",
        assistantId: "FRIDAY",
        content: "Explain quadratic equations",
        feedback: "none",
        edited: false,
        createdAt: now,
        updatedAt: now,
      })
  );

  // List subcollection succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").get()
  );

  // Reject ghost `id` field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_2").set({
      id: "conv_2",
      userId: ALICE_UID,
      title: "Ghost",
      folder: "General",
      activeAssistant: "FRIDAY",
      lastMessagePreview: "",
      messageCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cross-user denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("conversations").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("conv_1")
      .collection("messages")
      .doc("msg_1")
      .get()
  );
});

test("UsageLogs & Payments: user scoped queries succeed, unfiltered fail, fake verified payment rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("usageLogs").doc("log_1").set({
      userId: ALICE_UID,
      assistantId: "FRIDAY",
      requestType: "chat",
      status: "reserved",
      estimatedTokens: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("usageLogs").where("userId", "==", ALICE_UID).get()
  );
  await assertFails(aliceDb.collection("usageLogs").get());

  // Payment creation must be pending_verification; creating directly as verified must fail
  await assertFails(
    aliceDb.collection("payments").doc("pay_1").set({
      userId: ALICE_UID,
      planId: "pro",
      billingCycle: "monthly",
      provider: "stripe",
      amountPkr: 1499,
      status: "verified",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("payments").doc("pay_2").set({
      userId: ALICE_UID,
      planId: "pro",
      billingCycle: "monthly",
      provider: "stripe",
      amountPkr: 1499,
      status: "pending_verification",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Admin RBAC: email spoofing without email_verified rejected; verified bootstrap admin succeeds", async () => {
  const spoofDb = testEnv
    .authenticatedContext("spoof_uid", {
      email: "redskull53221@gmail.com",
      email_verified: false,
    })
    .firestore();
  await assertFails(spoofDb.collection("systemConfig").doc("ai_admin").get());

  const realAdminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: "redskull53221@gmail.com",
      email_verified: true,
    })
    .firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    realAdminDb.collection("systemConfig").doc("ai_admin").set({
      generalModelId: "gemini-3.8-flash",
      fridayModelId: "gemini-3.8-flash",
      codderModelId: "gemini-4-argon",
      imageModelId: "gemini-nano-banana-2.1",
      fallbackModelId: "gemini-3.5-flash-lite",
      totalApiRequests: 0,
      totalImageRequests: 0,
      totalErrors: 0,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    realAdminDb.collection("adminAuditLogs").doc("audit_1").set({
      adminUid: ADMIN_UID,
      adminEmail: "redskull53221@gmail.com",
      action: "INIT_AI_CONFIG",
      targetId: "ai_admin",
      details: "Initialized model routing",
      createdAt: now,
    })
  );
});

test("SharedConversations: owner create/update/delete succeeds, exact ID get works for public, list and cross-user mutation fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);

  // Unauthenticated cannot create
  await assertFails(
    unauthDb.collection("sharedConversations").doc("shr_public_1").set({
      userId: ALICE_UID,
      conversationId: "conv_1",
      title: "Public Chat",
      folder: "General",
      activeAssistant: "MMC_BOLT",
      authorDisplayName: "Alice",
      messageCount: 1,
      messages: [{ role: "user", assistantId: "MMC_BOLT", content: "Hello", createdAtMs: Date.now() }],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner create succeeds
  await assertSucceeds(
    aliceDb.collection("sharedConversations").doc("shr_public_1").set({
      userId: ALICE_UID,
      conversationId: "conv_1",
      title: "Kotlin Coroutines Guide",
      folder: "Coding",
      activeAssistant: "CODDER",
      authorDisplayName: "Alice",
      messageCount: 2,
      messages: [
        { role: "user", assistantId: "CODDER", content: "Explain StateFlow", createdAtMs: Date.now() - 1000 },
        { role: "assistant", assistantId: "CODDER", content: "StateFlow holds state...", createdAtMs: Date.now() },
      ],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Anyone with exact ID (guest or another user) can get
  await assertSucceeds(unauthDb.collection("sharedConversations").doc("shr_public_1").get());
  await assertSucceeds(bobDb.collection("sharedConversations").doc("shr_public_1").get());

  // Unauthenticated and cross-user collection list denied (non-enumerable)
  await assertFails(unauthDb.collection("sharedConversations").get());
  await assertFails(bobDb.collection("sharedConversations").where("userId", "==", ALICE_UID).get());

  // Owner scoped list succeeds
  await assertSucceeds(aliceDb.collection("sharedConversations").where("userId", "==", ALICE_UID).get());

  // Cross-user update and delete denied
  await assertFails(
    bobDb.collection("sharedConversations").doc("shr_public_1").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("sharedConversations").doc("shr_public_1").delete());

  // Owner partial update and revoke delete succeed
  await assertSucceeds(
    aliceDb.collection("sharedConversations").doc("shr_public_1").update({
      title: "Kotlin StateFlow Guide",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(aliceDb.collection("sharedConversations").doc("shr_public_1").delete());
});

test("Feedback & message rating: owner create/update/delete succeeds, invalid rating or cross-user access fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const realAdminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: "redskull53221@gmail.com",
      email_verified: true,
    })
    .firestore();
  const now = new Date(Date.now() - 2000);

  // Seed message document
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("conv_1")
      .collection("messages")
      .doc("msg_ai_1")
      .set({
        userId: ALICE_UID,
        conversationId: "conv_1",
        role: "assistant",
        assistantId: "FRIDAY",
        content: "Here is the answer.",
        feedback: "none",
        edited: false,
        createdAt: now,
        updatedAt: now,
      })
  );

  // Unauthenticated access denied
  await assertFails(unauthDb.collection("feedback").doc("fb_alice_msg1").get());
  await assertFails(
    unauthDb.collection("feedback").doc("fb_alice_msg1").set({
      userId: ALICE_UID,
      conversationId: "conv_1",
      messageId: "msg_ai_1",
      assistantId: "FRIDAY",
      rating: "up",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner create succeeds
  await assertSucceeds(
    aliceDb.collection("feedback").doc("fb_alice_msg1").set({
      userId: ALICE_UID,
      conversationId: "conv_1",
      messageId: "msg_ai_1",
      assistantId: "FRIDAY",
      rating: "up",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Invalid rating rejected
  await assertFails(
    aliceDb.collection("feedback").doc("fb_alice_bad").set({
      userId: ALICE_UID,
      conversationId: "conv_1",
      messageId: "msg_ai_1",
      assistantId: "FRIDAY",
      rating: "none",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner updates rating (up -> down) preserving immutable fields
  await assertSucceeds(
    aliceDb.collection("feedback").doc("fb_alice_msg1").update({
      assistantId: "FRIDAY",
      rating: "down",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner cannot tamper with createdAt or userId
  await assertFails(
    aliceDb.collection("feedback").doc("fb_alice_msg1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Message document feedback field updates cleanly
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("conv_1")
      .collection("messages")
      .doc("msg_ai_1")
      .update({
        feedback: "down",
        updatedAt: new Date(Date.now() - 500),
      })
  );

  // Cross-user get, list, update, delete denied
  await assertFails(bobDb.collection("feedback").doc("fb_alice_msg1").get());
  await assertFails(bobDb.collection("feedback").where("userId", "==", ALICE_UID).get());
  await assertFails(bobDb.collection("feedback").get());
  await assertFails(
    bobDb.collection("feedback").doc("fb_alice_msg1").update({
      rating: "up",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("feedback").doc("fb_alice_msg1").delete());

  // Owner scoped list succeeds; admin unfiltered list succeeds
  await assertSucceeds(aliceDb.collection("feedback").where("userId", "==", ALICE_UID).get());
  await assertSucceeds(realAdminDb.collection("feedback").get());

  // Owner can delete their feedback when toggling off
  await assertSucceeds(aliceDb.collection("feedback").doc("fb_alice_msg1").delete());
});


