const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_rhd_123";
const ALICE_PLAYER_ID = "RHD-AL1C3001";
const BOB_UID = "bob_rhd_456";
const BOB_PLAYER_ID = "RHD-B0B45678";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function starterProfilePayload(
  uid,
  playerId = ALICE_PLAYER_ID,
  now = new Date(Date.now() - 2000)
) {
  return {
    userId: uid,
    playerId,
    credits: 150,
    equippedWeapon: "PISTOL",
    unlockedWeapons: ["PISTOL"],
    weaponLevels: { PISTOL: 1 },
    armorLevels: {},
    permanentBoostLevels: {},
    reserveMedPacks: 0,
    nanoArmorBoosts: 0,
    overchargeCells: 0,
    unlockedGlobalStage: 0,
    stageStars: {},
    bestScore: 0,
    bestWave: 1,
    lastRewardTxnId: "NONE",
    lastPurchaseTxnId: "NONE",
    createdAt: now,
    updatedAt: now,
  };
}

async function createAccountWithPlayerId(
  db,
  uid,
  playerId,
  overrides = {},
  now = new Date(Date.now() - 2000)
) {
  const batch = db.batch();
  const payload = { ...starterProfilePayload(uid, playerId, now), ...overrides };
  batch.set(db.collection("users").doc(uid), payload);
  batch.set(db.collection("player_ids").doc(playerId), {
    playerId,
    ownerUid: uid,
    createdAt: now,
  });
  return batch.commit();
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

test("Unauthenticated users cannot read or write any profile, player_id, or ledger", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(unauthDb.collection("player_ids").doc(ALICE_PLAYER_ID).get());
  await assertFails(unauthDb.collection("player_ids").get());
  await assertFails(createAccountWithPlayerId(unauthDb, ALICE_UID, ALICE_PLAYER_ID));
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("reward_ledger").get()
  );
});

test("Unique Player ID enforcement: rejects duplicate Player IDs, unreserved IDs, invalid formats, and ID edits", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const validNow = new Date(Date.now() - 2000);

  // Profile creation without claiming /player_ids/{playerId} fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set(starterProfilePayload(ALICE_UID, ALICE_PLAYER_ID, validNow))
  );

  // Invalid Player ID format rejected
  await assertFails(
    createAccountWithPlayerId(aliceDb, ALICE_UID, "INVALID-ID", {}, validNow)
  );

  // Alice creates account claiming ALICE_PLAYER_ID
  await assertSucceeds(
    createAccountWithPlayerId(aliceDb, ALICE_UID, ALICE_PLAYER_ID, {}, validNow)
  );

  // Bob CANNOT create an account reusing ALICE_PLAYER_ID (duplicate strictly prohibited!)
  await assertFails(
    createAccountWithPlayerId(bobDb, BOB_UID, ALICE_PLAYER_ID, {}, validNow)
  );

  // Bob CANNOT attach Alice's playerId without updating /player_ids
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set(starterProfilePayload(BOB_UID, ALICE_PLAYER_ID, validNow))
  );

  // Bob CANNOT list /player_ids or read Alice's player_id reservation
  await assertFails(bobDb.collection("player_ids").get());
  await assertFails(bobDb.collection("player_ids").doc(ALICE_PLAYER_ID).get());

  // Bob succeeds with his own unique BOB_PLAYER_ID
  await assertSucceeds(
    createAccountWithPlayerId(bobDb, BOB_UID, BOB_PLAYER_ID, {}, validNow)
  );

  // Alice cannot change or overwrite her playerId after creation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      playerId: BOB_PLAYER_ID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Starter-only account creation: rejects Guest-like migrations, tampered values, and extra fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const validNow = new Date(Date.now() - 2000);

  // Tampered credits rejected
  await assertFails(
    createAccountWithPlayerId(aliceDb, ALICE_UID, ALICE_PLAYER_ID, { credits: 99999 }, validNow)
  );

  // Out-of-bounds stage rejected
  await assertFails(
    createAccountWithPlayerId(aliceDb, ALICE_UID, ALICE_PLAYER_ID, { unlockedGlobalStage: 10 }, validNow)
  );

  // Ghost field rejected
  await assertFails(
    createAccountWithPlayerId(aliceDb, ALICE_UID, ALICE_PLAYER_ID, { isAdmin: true }, validNow)
  );

  // Legacy Guest-like pre-populated progression (credits 1450, MP5 unlocked, stage 3, stars) MUST be rejected
  await assertFails(
    createAccountWithPlayerId(
      bobDb,
      BOB_UID,
      BOB_PLAYER_ID,
      {
        credits: 1450,
        unlockedWeapons: ["PISTOL", "MP5"],
        equippedWeapon: "MP5",
        weaponLevels: { PISTOL: 1, MP5: 2 },
        unlockedGlobalStage: 3,
        stageStars: { "0": 3, "1": 2, "2": 3 },
        bestScore: 14200,
        bestWave: 3,
      },
      validNow
    )
  );

  // Only a clean starter profile succeeds
  await assertSucceeds(
    createAccountWithPlayerId(bobDb, BOB_UID, BOB_PLAYER_ID, {}, validNow)
  );

  // player_ids reservation cannot be updated or deleted
  await assertFails(
    bobDb.collection("player_ids").doc(BOB_PLAYER_ID).update({ ownerUid: ALICE_UID })
  );
  await assertFails(
    bobDb.collection("player_ids").doc(BOB_PLAYER_ID).delete()
  );
});

test("Cross-user isolation: Alice cannot read, update, or list Bob's profile or ledgers", async () => {
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertSucceeds(createAccountWithPlayerId(bobDb, BOB_UID, BOB_PLAYER_ID));

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("reward_ledger").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("armory_ledger").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).update({
      equippedWeapon: "PISTOL",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Anti-tamper store purchase: requires atomic armory_ledger batch and strictly decreases credits", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const userRef = aliceDb.collection("users").doc(ALICE_UID);
  await assertSucceeds(createAccountWithPlayerId(aliceDb, ALICE_UID, ALICE_PLAYER_ID));

  // Standalone update unlocking weapon WITHOUT paying or ledger fails
  await assertFails(
    userRef.update({
      credits: 150,
      unlockedWeapons: ["PISTOL", "MP5"],
      weaponLevels: { PISTOL: 1, MP5: 1 },
      equippedWeapon: "MP5",
      lastPurchaseTxnId: "txn_fake_1",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid atomic store purchase: Pistol L1 -> L2 for 75 CR (150 -> 75)
  const goodBatch = aliceDb.batch();
  const ts = new Date(Date.now() - 1000);
  goodBatch.update(userRef, {
    credits: 75,
    weaponLevels: { PISTOL: 2 },
    lastPurchaseTxnId: "txn_buy_1",
    updatedAt: ts,
  });
  goodBatch.set(userRef.collection("armory_ledger").doc("txn_buy_1"), {
    userId: ALICE_UID,
    actionType: "UPGRADE_WEAPON",
    itemKey: "PISTOL",
    cost: 75,
    newLevelOrCount: 2,
    createdAt: ts,
  });
  await assertSucceeds(goodBatch.commit());
});

test("Anti-tamper mission rewards: rejects unbacked credit inflation, stage skipping, or ledger tampering", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const userRef = aliceDb.collection("users").doc(ALICE_UID);
  await assertSucceeds(createAccountWithPlayerId(aliceDb, ALICE_UID, ALICE_PLAYER_ID));

  const ts = new Date(Date.now() - 1000);

  // Reject stage progression jump (0 -> 5 in one clear)
  const skipBatch = aliceDb.batch();
  skipBatch.update(userRef, {
    credits: 450,
    unlockedGlobalStage: 5,
    stageStars: { "0": 3 },
    bestScore: 5000,
    bestWave: 1,
    lastRewardTxnId: "txn_rew_skip",
    updatedAt: ts,
  });
  skipBatch.set(userRef.collection("reward_ledger").doc("txn_rew_skip"), {
    userId: ALICE_UID,
    stageGlobalIndex: 0,
    creditDelta: 300,
    starsEarned: 3,
    score: 5000,
    reason: "STAGE_CLEAR",
    createdAt: ts,
  });
  await assertFails(skipBatch.commit());

  // Valid atomic Stage 0 clear: +320 CR, unlocks stage 1, 3 stars
  const clearBatch = aliceDb.batch();
  clearBatch.update(userRef, {
    credits: 470,
    unlockedGlobalStage: 1,
    stageStars: { "0": 3 },
    bestScore: 4200,
    bestWave: 1,
    lastRewardTxnId: "txn_rew_1",
    updatedAt: ts,
  });
  clearBatch.set(userRef.collection("reward_ledger").doc("txn_rew_1"), {
    userId: ALICE_UID,
    stageGlobalIndex: 0,
    creditDelta: 320,
    starsEarned: 3,
    score: 4200,
    reason: "STAGE_CLEAR",
    createdAt: ts,
  });
  await assertSucceeds(clearBatch.commit());

  // Ledgers, player_id reservations, and profile cannot be deleted
  await assertFails(userRef.delete());
  await assertFails(aliceDb.collection("player_ids").doc(ALICE_PLAYER_ID).delete());
  await assertFails(userRef.collection("reward_ledger").doc("txn_rew_1").delete());
});

test("Weapon unlock and armor upgrade enforce +1 tier progression and weapon ownership", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const userRef = aliceDb.collection("users").doc(ALICE_UID);
  const ts0 = new Date(Date.now() - 5000);
  await assertSucceeds(createAccountWithPlayerId(aliceDb, ALICE_UID, ALICE_PLAYER_ID, {}, ts0));

  const rewBatch = aliceDb.batch();
  const ts1 = new Date(Date.now() - 3000);
  rewBatch.update(userRef, {
    credits: 470,
    unlockedGlobalStage: 1,
    stageStars: { "0": 2 },
    bestScore: 3100,
    bestWave: 1,
    lastRewardTxnId: "txn_rew_unlock_test",
    updatedAt: ts1,
  });
  rewBatch.set(userRef.collection("reward_ledger").doc("txn_rew_unlock_test"), {
    userId: ALICE_UID,
    stageGlobalIndex: 0,
    creditDelta: 320,
    starsEarned: 2,
    score: 3100,
    reason: "STAGE_CLEAR",
    createdAt: ts1,
  });
  await assertSucceeds(rewBatch.commit());

  // Unlock MP5
  const unlockBatch = aliceDb.batch();
  const ts2 = new Date(Date.now() - 2000);
  unlockBatch.update(userRef, {
    credits: 230,
    unlockedWeapons: ["PISTOL", "MP5"],
    equippedWeapon: "MP5",
    weaponLevels: { PISTOL: 1, MP5: 1 },
    lastPurchaseTxnId: "txn_unlock_mp5",
    updatedAt: ts2,
  });
  unlockBatch.set(userRef.collection("armory_ledger").doc("txn_unlock_mp5"), {
    userId: ALICE_UID,
    actionType: "UNLOCK_WEAPON",
    itemKey: "MP5",
    cost: 240,
    newLevelOrCount: 1,
    createdAt: ts2,
  });
  await assertSucceeds(unlockBatch.commit());

  // Reject skipping Armor directly to tier 3
  const badArmorBatch = aliceDb.batch();
  const ts3 = new Date(Date.now() - 1000);
  badArmorBatch.update(userRef, {
    credits: 140,
    armorLevels: { KEVLAR_CARRIER: 3 },
    lastPurchaseTxnId: "txn_bad_armor",
    updatedAt: ts3,
  });
  badArmorBatch.set(userRef.collection("armory_ledger").doc("txn_bad_armor"), {
    userId: ALICE_UID,
    actionType: "UPGRADE_ARMOR",
    itemKey: "KEVLAR_CARRIER",
    cost: 90,
    newLevelOrCount: 3,
    createdAt: ts3,
  });
  await assertFails(badArmorBatch.commit());

  // Valid Kevlar upgrade (0 -> 1)
  const goodArmorBatch = aliceDb.batch();
  goodArmorBatch.update(userRef, {
    credits: 140,
    armorLevels: { KEVLAR_CARRIER: 1 },
    lastPurchaseTxnId: "txn_good_armor",
    updatedAt: ts3,
  });
  goodArmorBatch.set(userRef.collection("armory_ledger").doc("txn_good_armor"), {
    userId: ALICE_UID,
    actionType: "UPGRADE_ARMOR",
    itemKey: "KEVLAR_CARRIER",
    cost: 90,
    newLevelOrCount: 1,
    createdAt: ts3,
  });
  await assertSucceeds(goodArmorBatch.commit());
});

test("Full 15-weapon arsenal supports weapon upgrade and mission reward without hitting CEL limits", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const userRef = aliceDb.collection("users").doc(ALICE_UID);
  const allWeapons = [
    "PISTOL", "REVOLVER", "MP5", "UZI", "REMINGTON_870",
    "SPAS_12", "AK47", "M4A1", "FAMAS", "M14",
    "P90", "M249", "BARRETT_M82", "RPG7", "MINIGUN"
  ];
  const allLevels = {};
  for (const w of allWeapons) allLevels[w] = 1;

  const ts0 = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("users").doc(ALICE_UID).set({
      ...starterProfilePayload(ALICE_UID, ALICE_PLAYER_ID, ts0),
      credits: 2000,
      unlockedWeapons: allWeapons,
      equippedWeapon: "MINIGUN",
      weaponLevels: allLevels,
    });
    await adminDb.collection("player_ids").doc(ALICE_PLAYER_ID).set({
      playerId: ALICE_PLAYER_ID,
      ownerUid: ALICE_UID,
      createdAt: ts0,
    });
  });

  const ts1 = new Date(Date.now() - 2000);
  const upgradeBatch = aliceDb.batch();
  upgradeBatch.update(userRef, {
    credits: 1400,
    weaponLevels: { ...allLevels, MINIGUN: 2 },
    lastPurchaseTxnId: "txn_up_minigun",
    updatedAt: ts1,
  });
  upgradeBatch.set(userRef.collection("armory_ledger").doc("txn_up_minigun"), {
    userId: ALICE_UID,
    actionType: "UPGRADE_WEAPON",
    itemKey: "MINIGUN",
    cost: 600,
    newLevelOrCount: 2,
    createdAt: ts1,
  });
  await assertSucceeds(upgradeBatch.commit());
});

test("Player settings persist cleanly across logins and reject invalid or credit-tampered updates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const userRef = aliceDb.collection("users").doc(ALICE_UID);
  const validSettings = {
    soundEnabled: false,
    difficulty: "ELITE",
    movementMode: "FLOATING_JOYSTICK",
    shootingMode: "MANUAL",
    lastSelectedChapter: 4,
  };
  const ts0 = new Date(Date.now() - 4000);
  await assertSucceeds(
    createAccountWithPlayerId(aliceDb, ALICE_UID, ALICE_PLAYER_ID, { settings: validSettings }, ts0)
  );

  // Valid isolated settings update succeeds
  const ts1 = new Date(Date.now() - 2000);
  await assertSucceeds(
    userRef.update({
      settings: {
        soundEnabled: true,
        difficulty: "RECRUIT",
        movementMode: "NO_JOYSTICK",
        shootingMode: "AUTO",
        lastSelectedChapter: 2,
      },
      updatedAt: ts1,
    })
  );

  // Reject invalid difficulty / out-of-bounds chapter
  await assertFails(
    userRef.update({
      settings: {
        soundEnabled: true,
        difficulty: "GODMODE",
        movementMode: "FIXED_JOYSTICK",
        shootingMode: "AUTO",
        lastSelectedChapter: 99,
      },
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject tampering credits alongside a settings update
  await assertFails(
    userRef.update({
      settings: validSettings,
      credits: 99999,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Equipment store purchase, unlimited inventory, equipped ownership, and 3->1 craft_ledger combine", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const userRef = aliceDb.collection("users").doc(ALICE_UID);
  const ts0 = new Date(Date.now() - 10000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("users").doc(ALICE_UID).set({
      ...starterProfilePayload(ALICE_UID, ALICE_PLAYER_ID, ts0),
      credits: 500,
    });
    await adminDb.collection("player_ids").doc(ALICE_PLAYER_ID).set({
      playerId: ALICE_PLAYER_ID,
      ownerUid: ALICE_UID,
      createdAt: ts0,
    });
  });

  // 1. Reject tampered Common Gloves price (paying 10 CR instead of 50 CR)
  const ts1 = new Date(Date.now() - 8000);
  const badPriceBatch = aliceDb.batch();
  badPriceBatch.update(userRef, {
    credits: 490,
    gearInventory: { GLOVES_COMMON: 1 },
    lastPurchaseTxnId: "txn_bad_gloves",
    updatedAt: ts1,
  });
  badPriceBatch.set(userRef.collection("armory_ledger").doc("txn_bad_gloves"), {
    userId: ALICE_UID,
    actionType: "BUY_GEAR",
    itemKey: "GLOVES_COMMON",
    cost: 10,
    newLevelOrCount: 1,
    createdAt: ts1,
  });
  await assertFails(badPriceBatch.commit());

  // 2. Reject buying RARE gear directly in Store
  const buyRareBatch = aliceDb.batch();
  buyRareBatch.update(userRef, {
    credits: 450,
    gearInventory: { GLOVES_RARE: 1 },
    lastPurchaseTxnId: "txn_buy_rare",
    updatedAt: ts1,
  });
  buyRareBatch.set(userRef.collection("armory_ledger").doc("txn_buy_rare"), {
    userId: ALICE_UID,
    actionType: "BUY_GEAR",
    itemKey: "GLOVES_RARE",
    cost: 50,
    newLevelOrCount: 1,
    createdAt: ts1,
  });
  await assertFails(buyRareBatch.commit());

  // 3. Valid BUY_GEAR x3 for Common Gloves (50 CR each -> 500 -> 450 -> 400 -> 350)
  for (let i = 1; i <= 3; i++) {
    const t = new Date(Date.now() - (7000 - i * 500));
    const b = aliceDb.batch();
    b.update(userRef, {
      credits: 500 - i * 50,
      gearInventory: { GLOVES_COMMON: i },
      lastPurchaseTxnId: `txn_gloves_${i}`,
      updatedAt: t,
    });
    b.set(userRef.collection("armory_ledger").doc(`txn_gloves_${i}`), {
      userId: ALICE_UID,
      actionType: "BUY_GEAR",
      itemKey: "GLOVES_COMMON",
      cost: 50,
      newLevelOrCount: 1,
      createdAt: t,
    });
    await assertSucceeds(b.commit());
  }

  // 4. Reject equipping unowned rarity (GLOVES: UNCOMMON or RING: LEGENDARY)
  await assertFails(
    userRef.update({
      equippedGear: { GLOVES: "UNCOMMON" },
      updatedAt: new Date(Date.now() - 4000),
    })
  );

  // 5. Equip owned GLOVES: COMMON succeeds
  await assertSucceeds(
    userRef.update({
      equippedGear: { GLOVES: "COMMON" },
      updatedAt: new Date(Date.now() - 3500),
    })
  );

  // 6. Reject combining skipping rarity (COMMON -> RARE)
  const tsSkip = new Date(Date.now() - 3000);
  const skipCraftBatch = aliceDb.batch();
  skipCraftBatch.update(userRef, {
    gearInventory: { GLOVES_RARE: 1 },
    equippedGear: { GLOVES: "RARE" },
    lastCraftTxnId: "craft_skip",
    updatedAt: tsSkip,
  });
  skipCraftBatch.set(userRef.collection("craft_ledger").doc("craft_skip"), {
    userId: ALICE_UID,
    slot: "GLOVES",
    sourceRarity: "COMMON",
    targetRarity: "RARE",
    createdAt: tsSkip,
  });
  await assertFails(skipCraftBatch.commit());

  // 7. Reject unbacked direct gearInventory edit without craft_ledger
  await assertFails(
    userRef.update({
      gearInventory: { GLOVES_COMMON: 3, RING_LEGENDARY: 5 },
      updatedAt: new Date(Date.now() - 2500),
    })
  );

  // 8. Valid atomic 3->1 craft_ledger combine: 3 COMMON Gloves -> 1 UNCOMMON Gloves + auto-upgrade equipped slot
  const tsCraft = new Date(Date.now() - 2000);
  const craftBatch = aliceDb.batch();
  craftBatch.update(userRef, {
    gearInventory: { GLOVES_UNCOMMON: 1 },
    equippedGear: { GLOVES: "UNCOMMON" },
    lastCraftTxnId: "craft_gloves_1",
    updatedAt: tsCraft,
  });
  craftBatch.set(userRef.collection("craft_ledger").doc("craft_gloves_1"), {
    userId: ALICE_UID,
    slot: "GLOVES",
    sourceRarity: "COMMON",
    targetRarity: "UNCOMMON",
    createdAt: tsCraft,
  });
  await assertSucceeds(craftBatch.commit());

  // 9. Reject second combine when GLOVES_COMMON is now 0
  const tsCraft2 = new Date(Date.now() - 1500);
  const craftAgainBatch = aliceDb.batch();
  craftAgainBatch.update(userRef, {
    gearInventory: { GLOVES_UNCOMMON: 2 },
    lastCraftTxnId: "craft_gloves_2",
    updatedAt: tsCraft2,
  });
  craftAgainBatch.set(userRef.collection("craft_ledger").doc("craft_gloves_2"), {
    userId: ALICE_UID,
    slot: "GLOVES",
    sourceRarity: "COMMON",
    targetRarity: "UNCOMMON",
    createdAt: tsCraft2,
  });
  await assertFails(craftAgainBatch.commit());

  // 10. Mission reward_ledger supports Common gearDrops alongside credits
  const tsRew = new Date(Date.now() - 1000);
  const rewardDropBatch = aliceDb.batch();
  rewardDropBatch.update(userRef, {
    credits: 620,
    unlockedGlobalStage: 1,
    stageStars: { "0": 3 },
    bestScore: 5100,
    bestWave: 1,
    gearInventory: { GLOVES_UNCOMMON: 1, RING_COMMON: 2, SHOES_COMMON: 1 },
    lastRewardTxnId: "rew_with_drops",
    updatedAt: tsRew,
  });
  rewardDropBatch.set(userRef.collection("reward_ledger").doc("rew_with_drops"), {
    userId: ALICE_UID,
    stageGlobalIndex: 0,
    creditDelta: 270,
    starsEarned: 3,
    score: 5100,
    reason: "STAGE_CLEAR",
    gearDrops: { RING_COMMON: 2, SHOES_COMMON: 1 },
    createdAt: tsRew,
  });
  await assertSucceeds(rewardDropBatch.commit());
});

test("v1.2.0 Progression: XP/Gems mission rewards, UPGRADE_GEAR, BUY_SET_CRATE, canonical slots, and LEGENDARY->MYTHIC combine", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const userRef = aliceDb.collection("users").doc(ALICE_UID);
  const ts0 = new Date(Date.now() - 10000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("users").doc(ALICE_UID).set({
      ...starterProfilePayload(ALICE_UID, ALICE_PLAYER_ID, ts0),
      credits: 1200,
      gems: 100,
      totalLifetimeXp: 0,
      totalLevelsGained: 0,
      claimedChapterMilestones: [],
      gearInventory: { CHEST_LEGENDARY: 3 },
      gearItems: [
        { id: "lg1", slot: "CHEST", rarity: "LEGENDARY", level: 5, setId: "AEGIS" },
        { id: "lg2", slot: "CHEST", rarity: "LEGENDARY", level: 3, setId: "AEGIS" },
        { id: "lg3", slot: "CHEST", rarity: "LEGENDARY", level: 1, setId: "VANGUARD" },
      ],
      equippedGear: { CHEST: "LEGENDARY" },
      equippedGearIds: { CHEST: "lg1" },
    });
    await adminDb.collection("player_ids").doc(ALICE_PLAYER_ID).set({
      playerId: ALICE_PLAYER_ID,
      ownerUid: ALICE_UID,
      createdAt: ts0,
    });
  });

  // 1. Valid mission reward with xpDelta + gemDelta + BOOTS_COMMON drop
  const ts1 = new Date(Date.now() - 8000);
  const rwdBatch = aliceDb.batch();
  rwdBatch.update(userRef, {
    credits: 1500,
    gems: 105,
    totalLifetimeXp: 420,
    totalLevelsGained: 2,
    unlockedGlobalStage: 1,
    stageStars: { "0": 3 },
    bestScore: 7200,
    bestWave: 1,
    gearInventory: { CHEST_LEGENDARY: 3, BOOTS_COMMON: 1 },
    gearItems: [
      { id: "lg1", slot: "CHEST", rarity: "LEGENDARY", level: 5, setId: "AEGIS" },
      { id: "lg2", slot: "CHEST", rarity: "LEGENDARY", level: 3, setId: "AEGIS" },
      { id: "lg3", slot: "CHEST", rarity: "LEGENDARY", level: 1, setId: "VANGUARD" },
      { id: "drp1", slot: "BOOTS", rarity: "COMMON", level: 1, setId: "VANGUARD" },
    ],
    lastRewardTxnId: "rew_v120_1",
    updatedAt: ts1,
  });
  rwdBatch.set(userRef.collection("reward_ledger").doc("rew_v120_1"), {
    userId: ALICE_UID,
    stageGlobalIndex: 0,
    creditDelta: 300,
    xpDelta: 420,
    gemDelta: 5,
    starsEarned: 3,
    score: 7200,
    reason: "STAGE_CLEAR",
    gearDrops: { BOOTS_COMMON: 1 },
    createdAt: ts1,
  });
  await assertSucceeds(rwdBatch.commit());

  // 2. Reject unbacked gem inflation without ledger match
  const badGemBatch = aliceDb.batch();
  badGemBatch.update(userRef, {
    credits: 1500,
    gems: 9999,
    unlockedGlobalStage: 1,
    stageStars: { "0": 3 },
    bestScore: 7200,
    bestWave: 1,
    lastRewardTxnId: "rew_fake_gems",
    updatedAt: new Date(Date.now() - 7000),
  });
  badGemBatch.set(userRef.collection("reward_ledger").doc("rew_fake_gems"), {
    userId: ALICE_UID,
    stageGlobalIndex: 0,
    creditDelta: 0,
    gemDelta: 5,
    starsEarned: 0,
    score: 7200,
    reason: "MISSION_CHECKPOINT",
    createdAt: new Date(Date.now() - 7000),
  });
  await assertFails(badGemBatch.commit());

  // 3. Valid UPGRADE_GEAR atomic batch
  const ts2 = new Date(Date.now() - 6000);
  const upBatch = aliceDb.batch();
  upBatch.update(userRef, {
    credits: 1200,
    gems: 105,
    gearItems: [
      { id: "lg1", slot: "CHEST", rarity: "LEGENDARY", level: 6, setId: "AEGIS" },
      { id: "lg2", slot: "CHEST", rarity: "LEGENDARY", level: 3, setId: "AEGIS" },
      { id: "lg3", slot: "CHEST", rarity: "LEGENDARY", level: 1, setId: "VANGUARD" },
      { id: "drp1", slot: "BOOTS", rarity: "COMMON", level: 1, setId: "VANGUARD" },
    ],
    lastPurchaseTxnId: "ug_chest_1",
    updatedAt: ts2,
  });
  upBatch.set(userRef.collection("armory_ledger").doc("ug_chest_1"), {
    userId: ALICE_UID,
    actionType: "UPGRADE_GEAR",
    itemKey: "CHEST_LEGENDARY",
    cost: 300,
    gemCost: 0,
    newLevelOrCount: 6,
    createdAt: ts2,
  });
  await assertSucceeds(upBatch.commit());

  // 4. Valid BUY_SET_CRATE spending Gems
  const ts3 = new Date(Date.now() - 5000);
  const crateBatch = aliceDb.batch();
  crateBatch.update(userRef, {
    gems: 75,
    gearInventory: { CHEST_LEGENDARY: 3, BOOTS_COMMON: 1, PANTS_COMMON: 1 },
    gearItems: [
      { id: "lg1", slot: "CHEST", rarity: "LEGENDARY", level: 6, setId: "AEGIS" },
      { id: "lg2", slot: "CHEST", rarity: "LEGENDARY", level: 3, setId: "AEGIS" },
      { id: "lg3", slot: "CHEST", rarity: "LEGENDARY", level: 1, setId: "VANGUARD" },
      { id: "drp1", slot: "BOOTS", rarity: "COMMON", level: 1, setId: "VANGUARD" },
      { id: "crt1", slot: "PANTS", rarity: "COMMON", level: 1, setId: "AEGIS" },
    ],
    lastPurchaseTxnId: "crt_aegis_1",
    updatedAt: ts3,
  });
  crateBatch.set(userRef.collection("armory_ledger").doc("crt_aegis_1"), {
    userId: ALICE_UID,
    actionType: "BUY_SET_CRATE",
    itemKey: "AEGIS_PANTS_COMMON",
    cost: 0,
    gemCost: 30,
    newLevelOrCount: 1,
    createdAt: ts3,
  });
  await assertSucceeds(crateBatch.commit());

  // 5. Valid LEGENDARY -> MYTHIC combine with preservedLevel & craftedSetId
  const ts4 = new Date(Date.now() - 4000);
  const mythicBatch = aliceDb.batch();
  mythicBatch.update(userRef, {
    gearInventory: { CHEST_MYTHIC: 1, BOOTS_COMMON: 1, PANTS_COMMON: 1 },
    gearItems: [
      { id: "myth1", slot: "CHEST", rarity: "MYTHIC", level: 6, setId: "AEGIS" },
      { id: "drp1", slot: "BOOTS", rarity: "COMMON", level: 1, setId: "VANGUARD" },
      { id: "crt1", slot: "PANTS", rarity: "COMMON", level: 1, setId: "AEGIS" },
    ],
    equippedGear: { CHEST: "MYTHIC" },
    equippedGearIds: { CHEST: "myth1" },
    lastCraftTxnId: "crf_myth_1",
    updatedAt: ts4,
  });
  mythicBatch.set(userRef.collection("craft_ledger").doc("crf_myth_1"), {
    userId: ALICE_UID,
    slot: "CHEST",
    sourceRarity: "LEGENDARY",
    targetRarity: "MYTHIC",
    preservedLevel: 6,
    craftedSetId: "AEGIS",
    createdAt: ts4,
  });
  await assertSucceeds(mythicBatch.commit());
});

test("v1.4.0 Unlimited Inventory Subcollection: >300 items, cursor pagination, UID isolation, locked delete protection, and salvage_ledger", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceUserRef = aliceDb.collection("users").doc(ALICE_UID);
  const ts0 = new Date(Date.now() - 15000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("users").doc(ALICE_UID).set({
      ...starterProfilePayload(ALICE_UID, ALICE_PLAYER_ID, ts0),
      credits: 500,
    });
    await adminDb.collection("player_ids").doc(ALICE_PLAYER_ID).set({
      playerId: ALICE_PLAYER_ID,
      ownerUid: ALICE_UID,
      createdAt: ts0,
    });
  });

  // 1. Store 320 unique inventory items (>300) in /users/{uid}/inventory_items across categories
  const batchWrite = aliceDb.batch();
  for (let i = 0; i < 320; i++) {
    const itemId = `inv_${String(i).padStart(4, "0")}`;
    const isMaterial = i >= 310;
    const payload = {
      userId: ALICE_UID,
      id: itemId,
      category: isMaterial ? "UPGRADE_MATERIALS" : "EQUIPMENT",
      itemKey: isMaterial ? "TACTICAL_ALLOY" : "GLOVES_COMMON",
      displayName: isMaterial ? "Tactical Alloy" : "Vanguard Gloves",
      subtitle: isMaterial ? "Reinforced plating" : "COMMON • Gloves",
      rarity: "COMMON",
      level: 1,
      isLocked: i === 0, // Lock inv_0000
      createdAtMs: 1000 + i,
      updatedAt: ts0,
    };
    if (!isMaterial) {
      payload.slot = "GLOVES";
      payload.setId = "VANGUARD";
    }
    batchWrite.set(aliceUserRef.collection("inventory_items").doc(itemId), payload);
  }
  await assertSucceeds(batchWrite.commit());

  // 2. Cursor-based paginated read (limit + startAfter) returns distinct slices
  const colRef = aliceUserRef.collection("inventory_items");
  const page1 = await assertSucceeds(colRef.orderBy("createdAtMs").limit(100).get());
  assert.equal(page1.docs.length, 100);
  const page2 = await assertSucceeds(
    colRef.orderBy("createdAtMs").startAfter(page1.docs[page1.docs.length - 1]).limit(100).get()
  );
  assert.equal(page2.docs.length, 100);
  assert.notEqual(page1.docs[0].id, page2.docs[0].id);

  // 3. Cross-UID isolation: Bob cannot read, list, create, update, or delete Alice's inventory items
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("inventory_items").doc("inv_0000").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("inventory_items").limit(10).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("inventory_items").doc("inv_0001").delete());

  // 4. Locked item protection enforced by Rules: deleting locked inv_0000 fails, unlocking then deleting succeeds
  await assertFails(colRef.doc("inv_0000").delete());

  // 5. Unlock inv_0000 then dismantle inv_0000 & inv_0001 atomically with salvage_ledger
  const ts1 = new Date(Date.now() - 8000);
  await assertSucceeds(
    colRef.doc("inv_0000").update({
      isLocked: false,
      updatedAt: ts1,
    })
  );

  const salvageBatch = aliceDb.batch();
  salvageBatch.update(aliceUserRef, {
    credits: 532,
    lastSalvageTxnId: "slv_test_1",
    updatedAt: ts1,
  });
  salvageBatch.set(aliceUserRef.collection("salvage_ledger").doc("slv_test_1"), {
    userId: ALICE_UID,
    creditDelta: 32,
    salvagedCount: 2,
    createdAt: ts1,
  });
  salvageBatch.delete(colRef.doc("inv_0000"));
  salvageBatch.delete(colRef.doc("inv_0001"));
  salvageBatch.set(colRef.doc("mat_slv_1"), {
    userId: ALICE_UID,
    id: "mat_slv_1",
    category: "UPGRADE_MATERIALS",
    itemKey: "TACTICAL_ALLOY",
    displayName: "Tactical Alloy",
    subtitle: "Salvaged material",
    rarity: "COMMON",
    level: 1,
    isLocked: false,
    createdAtMs: 2000,
    updatedAt: ts1,
  });
  await assertSucceeds(salvageBatch.commit());
});





