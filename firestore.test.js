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

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("ideas").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("challenges").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("plans").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Intruder",
      membershipTier: "FREE",
      themeMode: "DARK",
      dailyAiCount: 0,
      dailyAiDate: "2026-12-24",
      totalIdeasGenerated: 0,
      totalWhatIfGenerated: 0,
      totalPlansCreated: 0,
      completedChallengesCount: 0,
      unlockedAchievements: [],
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("UserProfile create, update, immutability, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Spark",
      membershipTier: "FREE",
      themeMode: "DARK",
      dailyAiCount: 0,
      dailyAiDate: "2026-12-24",
      totalIdeasGenerated: 0,
      totalWhatIfGenerated: 0,
      totalPlansCreated: 0,
      completedChallengesCount: 0,
      unlockedAchievements: ["first_spark"],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid partial update (without touching membershipTier)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Creator",
      themeMode: "LIGHT",
      dailyAiCount: 2,
      updatedAt: pastDate(1000),
    })
  );

  // Client CANNOT grant themselves PREMIUM (must come from verified Payo webhook backend)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      membershipTier: "PREMIUM",
      updatedAt: pastDate(900),
    })
  );

  // Premium theme mode update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      themeMode: "OBSIDIAN_GOLD",
      updatedAt: pastDate(800),
    })
  );

  // Invalid theme mode rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      themeMode: "NEON_PINK",
      updatedAt: pastDate(700),
    })
  );

  // Cannot mutate createdAt
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Reject invalid membership tier
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      membershipTier: "ENTERPRISE",
      updatedAt: pastDate(500),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Future Alice",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Bob cannot read or modify Alice's profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hacked" }));
});

test("SavedIdea create, list, edit, favorite, ghost field & cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  // Empty list query succeeds without undefined property error
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("ideas").get()
  );

  // Create Idea Machine idea (no @DocumentId `id` field)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("ideas").doc("idea_1").set({
      userId: ALICE_UID,
      title: "Solar Study Lamp",
      description: "A foldable lamp charged during the day for evening reading.",
      category: "Technology",
      problemSolved: "Unreliable study lighting during power outages.",
      targetUsers: "Students in low-power areas.",
      howItWorks: "Compact solar panel feeds a LiFePO4 cell and adjustable LED strip.",
      materials: ["Solar panel", "LED strip", "Battery pack"],
      firstSteps: ["Sketch enclosure", "Source parts", "Wire prototype"],
      difficulty: "Intermediate",
      improvements: ["Add USB-C pass-through", "Include ambient brightness sensor"],
      collectionName: "School",
      favorite: false,
      source: "IDEA_MACHINE",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Create What If invention with optional fields
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("ideas").doc("idea_whatif_1").set({
      userId: ALICE_UID,
      title: "Sonic Plant Bookmark",
      description: "A bookmark that hums softly when reading breaks are due.",
      category: "Everyday problems",
      problemSolved: "Forgetting to water desk plants and take eye breaks.",
      targetUsers: "Avid readers and students.",
      howItWorks: "Tiny moisture probe and e-ink leaf strip attached to a magnetic clip.",
      materials: ["Magnetic clip", "Mini sensor"],
      firstSteps: ["Test clip strength", "Prototype reminder cadence"],
      difficulty: "Beginner",
      improvements: ["Solar thread recharge"],
      collectionName: "General",
      favorite: true,
      source: "WHAT_IF",
      whatIfA: "Bookmark",
      whatIfB: "Houseplant",
      advantages: ["Prevents eye strain", "Reminds to water plants"],
      limitations: ["Clip thickness near spine"],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject `@DocumentId` id field in write payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("ideas").doc("idea_bad").set({
      id: "idea_bad",
      userId: ALICE_UID,
      title: "Bad ID",
      description: "Contains forbidden id field.",
      category: "Science",
      problemSolved: "",
      targetUsers: "",
      howItWorks: "",
      materials: [],
      firstSteps: [],
      difficulty: "Beginner",
      improvements: [],
      collectionName: "General",
      favorite: false,
      source: "MANUAL",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial edit & favorite toggle
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("ideas").doc("idea_1").update({
      title: "Solar Study Lamp v2",
      favorite: true,
      collectionName: "Startup",
      updatedAt: pastDate(1000),
    })
  );

  // Bob cannot list, read, update, or delete Alice's ideas
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("ideas").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("ideas").doc("idea_1").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("ideas").doc("idea_1").delete()
  );
});

test("DailyChallenge create, complete update, and immutable fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(8000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("challenges").doc("day-2026-12-24").set({
      userId: ALICE_UID,
      dateKey: "2026-12-24",
      title: "Three-Object Storyboard",
      instructions: "Pick three items on your desk and sketch how they solve a morning commute problem.",
      category: "Creative thinking",
      difficulty: "Beginner",
      durationMinutes: 15,
      completed: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("challenges").doc("day-2026-12-24").update({
      completed: true,
      reflection: "Built a quick paper mockup using a clip and ruler.",
      updatedAt: pastDate(1000),
    })
  );

  // Cannot alter dateKey on update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("challenges").doc("day-2026-12-24").update({
      dateKey: "2026-12-25",
      updatedAt: pastDate(500),
    })
  );
});

test("ProjectPlan create, list, update, delete, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(8000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("plans").doc("plan_1").set({
      userId: ALICE_UID,
      ideaId: "idea_1",
      projectTitle: "Solar Study Lamp Prototype",
      goal: "Build a reliable weekend prototype under $25.",
      description: "Step-by-step plan to assemble and test a solar-powered reading lamp.",
      resources: ["5V solar cell", "LED bar", "Cardboard mockup"],
      stages: ["Research", "Prototype", "Test"],
      steps: ["Measure desk light", "Assemble circuit", "Log battery runtime"],
      difficulty: "Intermediate",
      potentialProblems: ["Cloudy weather charge drop"],
      improvements: ["Weatherproof hinge"],
      finalSummary: "A practical student build delivering clean study light.",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("plans").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("plans").doc("plan_1").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("plans").doc("plan_1").delete()
  );
});

test("Payo payment security: clients cannot self-grant Premium, forge transactions, or read audit logs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(8000);

  // Cannot create profile directly as PREMIUM
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Sneaky Alice",
      membershipTier: "PREMIUM",
      themeMode: "DARK",
      dailyAiCount: 0,
      dailyAiDate: "2026-12-24",
      totalIdeasGenerated: 0,
      totalWhatIfGenerated: 0,
      totalPlansCreated: 0,
      completedChallengesCount: 0,
      unlockedAchievements: [],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cannot write fake payment transaction
  await assertFails(
    aliceDb.collection("payment_transactions").doc("tx_fake").set({
      transactionId: "tx_fake",
      userId: ALICE_UID,
      planId: "premium_monthly",
      amount: 250,
      currency: "ETB",
      provider: "PAYO",
      status: "APPROVED",
      createdAtMs: Date.now(),
      updatedAtMs: Date.now(),
    })
  );

  // Cannot write fake entitlement
  await assertFails(
    aliceDb.collection("membership_entitlements").doc(ALICE_UID).set({
      userId: ALICE_UID,
      tier: "PREMIUM",
      status: "ACTIVE",
      expiresAtMs: Date.now() + 99999999,
      updatedAtMs: Date.now(),
    })
  );

  // Cannot read audit logs
  await assertFails(aliceDb.collection("payment_audit_logs").doc("log_1").get());

  // Seed legitimate backend-written records via rules disabled context
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("payment_transactions").doc("tx_real_1").set({
      transactionId: "tx_real_1",
      userId: ALICE_UID,
      planId: "premium_monthly",
      amount: 250,
      currency: "ETB",
      provider: "PAYO",
      status: "APPROVED",
      createdAtMs: Date.now() - 1000,
      updatedAtMs: Date.now() - 1000,
    });
    await adminDb.collection("membership_entitlements").doc(ALICE_UID).set({
      userId: ALICE_UID,
      tier: "PREMIUM",
      status: "ACTIVE",
      expiresAtMs: Date.now() + 86400000,
      updatedAtMs: Date.now() - 1000,
    });
  });

  // Owner can read own transaction & entitlement
  await assertSucceeds(aliceDb.collection("payment_transactions").doc("tx_real_1").get());
  await assertSucceeds(
    aliceDb.collection("payment_transactions").where("userId", "==", ALICE_UID).get()
  );
  await assertSucceeds(aliceDb.collection("membership_entitlements").doc(ALICE_UID).get());

  // Owner CANNOT update or delete own payment record
  await assertFails(
    aliceDb.collection("payment_transactions").doc("tx_real_1").update({ amount: 1 })
  );
  await assertFails(aliceDb.collection("payment_transactions").doc("tx_real_1").delete());

  // Bob CANNOT read Alice's transaction or entitlement
  await assertFails(bobDb.collection("payment_transactions").doc("tx_real_1").get());
  await assertFails(bobDb.collection("membership_entitlements").doc(ALICE_UID).get());
});
