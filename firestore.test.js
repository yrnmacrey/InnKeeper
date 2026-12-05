const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_123";
const MANAGER_UID = "manager_456";
const OUTSIDER_UID = "outsider_789";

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

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("businesses").get());
  await assertFails(unauth.collection("users").doc(OWNER_UID).get());
  await assertFails(
    unauth.collection("businesses").doc("biz_1").set({
      ownerUid: OWNER_UID,
      memberUids: [OWNER_UID],
      name: "Fake Biz",
      businessType: "HOTEL",
      currencyCode: "KES",
      operatingDay: "2026-12-05",
      active: true,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("User profile isolation: owner can create/update own profile; cross-user denied", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const now = pastDate();

  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).set({
      userId: OWNER_UID,
      displayName: "Elena Vance",
      email: "elena@innkeeper.app",
      appearanceMode: "LIGHT",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).update({
      appearanceMode: "DARK",
      updatedAt: pastDate(1000),
    })
  );

  // Outsider cannot read or write owner's profile
  await assertFails(outsiderDb.collection("users").doc(OWNER_UID).get());
  await assertFails(
    outsiderDb.collection("users").doc(OWNER_UID).update({
      appearanceMode: "LIGHT",
      updatedAt: pastDate(500),
    })
  );
});

test("Business portfolio & multi-tenant isolation: memberUids query succeeds, unfiltered query fails", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const now = pastDate();

  await assertSucceeds(
    ownerDb.collection("businesses").doc("biz_1").set({
      ownerUid: OWNER_UID,
      memberUids: [OWNER_UID, MANAGER_UID],
      name: "Savanna Crest Lodge",
      businessType: "LODGE",
      currencyCode: "KES",
      taxRatePercent: 16,
      operatingDay: "2026-12-05",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Filtered query matching Kotlin repository succeeds
  await assertSucceeds(
    ownerDb.collection("businesses").where("memberUids", "array-contains", OWNER_UID).get()
  );

  // Unfiltered query rejected
  await assertFails(ownerDb.collection("businesses").get());

  // Outsider denied read and write
  await assertFails(outsiderDb.collection("businesses").doc("biz_1").get());
  await assertFails(
    outsiderDb.collection("businesses").where("memberUids", "array-contains", OWNER_UID).get()
  );
});

test("POS Orders, Payments & Audit: immutable ledger and non-destructive reversals", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const now = pastDate();

  await assertSucceeds(
    ownerDb.collection("businesses").doc("biz_1").set({
      ownerUid: OWNER_UID,
      memberUids: [OWNER_UID, MANAGER_UID],
      name: "Savanna Crest Bistro",
      businessType: "RESTAURANT",
      currencyCode: "KES",
      operatingDay: "2026-12-05",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  const orderRef = ownerDb.collection("businesses").doc("biz_1").collection("orders").doc("ord_1");
  await assertSucceeds(
    orderRef.set({
      businessId: "biz_1",
      branchId: "br_main",
      ownerUid: OWNER_UID,
      memberUids: [OWNER_UID, MANAGER_UID],
      orderNumber: "ORD-1001",
      receiptNumber: "RCP-1001",
      operatingDay: "2026-12-05",
      tableOrRoom: "Table 4",
      status: "ENTERED",
      kitchenStatus: "PENDING",
      barStatus: "NONE",
      subtotal: 2400,
      discountAmount: 0,
      taxAmount: 384,
      totalAmount: 2784,
      paidAmount: 0,
      waiterUid: OWNER_UID,
      waiterName: "Elena",
      activeRole: "WAITER",
      reprintCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Payment creation succeeds; update/delete forbidden
  const payRef = ownerDb.collection("businesses").doc("biz_1").collection("payments").doc("pay_1");
  await assertSucceeds(
    payRef.set({
      businessId: "biz_1",
      ownerUid: OWNER_UID,
      memberUids: [OWNER_UID, MANAGER_UID],
      orderId: "ord_1",
      receiptNumber: "RCP-1001",
      operatingDay: "2026-12-05",
      method: "MPESA",
      amount: 2784,
      referenceCode: "SK92X81MNP",
      verificationStatus: "MANUAL_UNVERIFIED",
      actorUid: OWNER_UID,
      actorName: "Elena",
      activeRole: "CASHIER",
      createdAt: now,
    })
  );
  await assertFails(payRef.update({ amount: 1 }));
  await assertFails(payRef.delete());

  // Order deletion forbidden
  await assertFails(orderRef.delete());

  // Order reversal locks terminal state
  await assertSucceeds(
    orderRef.update({
      status: "REVERSED",
      reversalReason: "Customer cancelled prior to prep",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    orderRef.update({
      status: "PAID",
      updatedAt: pastDate(500),
    })
  );

  // Audit event is strictly append-only
  const auditRef = ownerDb.collection("businesses").doc("biz_1").collection("auditEvents").doc("aud_1");
  await assertSucceeds(
    auditRef.set({
      businessId: "biz_1",
      ownerUid: OWNER_UID,
      memberUids: [OWNER_UID, MANAGER_UID],
      actorUid: OWNER_UID,
      actorName: "Elena",
      activeRole: "OWNER",
      action: "ORDER_REVERSED",
      previousValue: "ENTERED",
      newValue: "REVERSED",
      severity: "WARNING",
      createdAt: now,
    })
  );
  await assertFails(auditRef.update({ action: "TAMPERED" }));
  await assertFails(auditRef.delete());
});

test("Separation of duties on purchase approvals & staff role escalation prevention", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const managerDb = testEnv.authenticatedContext(MANAGER_UID).firestore();
  const now = pastDate();

  await assertSucceeds(
    ownerDb.collection("businesses").doc("biz_1").set({
      ownerUid: OWNER_UID,
      memberUids: [OWNER_UID, MANAGER_UID],
      name: "Harbour Bar",
      businessType: "BAR",
      currencyCode: "KES",
      operatingDay: "2026-12-05",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Manager creates purchase request
  const prRef = managerDb.collection("businesses").doc("biz_1").collection("purchaseRequests").doc("pr_1");
  await assertSucceeds(
    prRef.set({
      businessId: "biz_1",
      ownerUid: OWNER_UID,
      memberUids: [OWNER_UID, MANAGER_UID],
      itemName: "Single Malt Whiskey 750ml",
      storageLocation: "Bar Cellar",
      requestedQty: 12,
      estimatedUnitCost: 4500,
      status: "REQUESTED",
      requestedByUid: MANAGER_UID,
      requestedByName: "Marcus",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Manager CANNOT approve their own purchase request (separation of duties)
  await assertFails(
    prRef.update({
      status: "APPROVED",
      approvedByUid: MANAGER_UID,
      approvedByName: "Marcus",
      updatedAt: pastDate(1000),
    })
  );

  // Owner CAN approve manager's purchase request
  await assertSucceeds(
    ownerDb.collection("businesses").doc("biz_1").collection("purchaseRequests").doc("pr_1").update({
      status: "APPROVED",
      approvedByUid: OWNER_UID,
      approvedByName: "Elena",
      updatedAt: pastDate(500),
    })
  );

  // Staff member cannot escalate own assignedRoles
  const staffRef = ownerDb.collection("businesses").doc("biz_1").collection("staff").doc("st_1");
  await assertSucceeds(
    staffRef.set({
      businessId: "biz_1",
      ownerUid: OWNER_UID,
      memberUids: [OWNER_UID, MANAGER_UID],
      staffUid: MANAGER_UID,
      displayName: "Marcus",
      assignedRoles: ["BRANCH_MANAGER", "WAITER"],
      activeRole: "BRANCH_MANAGER",
      maxDiscountPercent: 10,
      canApprovePurchases: false,
      canCloseDay: true,
      clockedIn: false,
      suspended: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Manager can switch own activeRole between assignedRoles
  await assertSucceeds(
    managerDb.collection("businesses").doc("biz_1").collection("staff").doc("st_1").update({
      activeRole: "WAITER",
      updatedAt: pastDate(200),
    })
  );

  // Manager CANNOT elevate own assignedRoles or assign OWNER role
  await assertFails(
    managerDb.collection("businesses").doc("biz_1").collection("staff").doc("st_1").update({
      assignedRoles: ["OWNER", "BRANCH_MANAGER", "WAITER"],
      activeRole: "OWNER",
      updatedAt: pastDate(100),
    })
  );
});

test("Inventory movements, immutable Daily Close, Rooms & Chat formal approval", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const managerDb = testEnv.authenticatedContext(MANAGER_UID).firestore();
  const now = pastDate();

  await assertSucceeds(
    ownerDb.collection("businesses").doc("biz_1").set({
      ownerUid: OWNER_UID,
      memberUids: [OWNER_UID, MANAGER_UID],
      name: "Savanna Crest Resort",
      businessType: "RESORT",
      currencyCode: "KES",
      operatingDay: "2026-12-05",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Inventory item & append-only movement
  const invRef = ownerDb.collection("businesses").doc("biz_1").collection("inventoryItems").doc("inv_1");
  await assertSucceeds(
    invRef.set({
      businessId: "biz_1",
      ownerUid: OWNER_UID,
      memberUids: [OWNER_UID, MANAGER_UID],
      name: "Kenyan Ribeye",
      department: "Kitchen",
      storageLocation: "Cold Room",
      unit: "kg",
      currentStock: 12,
      minimumLevel: 5,
      maxCapacity: 30,
      avgDailyConsumption: 3,
      supplierLeadDays: 2,
      unitCost: 950,
      createdAt: now,
      updatedAt: now,
    })
  );

  const movRef = ownerDb.collection("businesses").doc("biz_1").collection("stockMovements").doc("mov_1");
  await assertSucceeds(
    movRef.set({
      businessId: "biz_1",
      ownerUid: OWNER_UID,
      memberUids: [OWNER_UID, MANAGER_UID],
      inventoryItemId: "inv_1",
      itemName: "Kenyan Ribeye",
      storageLocation: "Cold Room",
      movementType: "CONSUMPTION",
      quantityDelta: -1.5,
      unitCost: 950,
      operatingDay: "2026-12-05",
      actorUid: OWNER_UID,
      actorName: "Elena",
      activeRole: "WAITER",
      createdAt: now,
    })
  );
  await assertFails(movRef.update({ quantityDelta: 0 }));
  await assertFails(movRef.delete());

  // Daily Close snapshot is immutable once written
  const closeRef = ownerDb.collection("businesses").doc("biz_1").collection("dailyCloses").doc("dc_1");
  await assertSucceeds(
    closeRef.set({
      businessId: "biz_1",
      ownerUid: OWNER_UID,
      memberUids: [OWNER_UID, MANAGER_UID],
      operatingDay: "2026-12-05",
      nextOperatingDay: "2026-12-06",
      totalSales: 25000,
      recordedCash: 15000,
      physicalCash: 15000,
      cashVariance: 0,
      recordedMpesaManual: 10000,
      recordedMpesaVerified: 0,
      statementMpesa: 10000,
      mpesaVariance: 0,
      totalCardAndBank: 0,
      totalExpenses: 3200,
      outstandingOrdersCount: 0,
      closedByUid: OWNER_UID,
      closedByName: "Elena",
      activeRole: "OWNER",
      createdAt: now,
    })
  );
  await assertFails(closeRef.update({ totalSales: 99999 }));
  await assertFails(closeRef.delete());

  // Room status & folio update
  const roomRef = managerDb.collection("businesses").doc("biz_1").collection("rooms").doc("rm_101");
  await assertSucceeds(
    roomRef.set({
      businessId: "biz_1",
      ownerUid: OWNER_UID,
      memberUids: [OWNER_UID, MANAGER_UID],
      roomNumber: "101",
      roomType: "Suite",
      nightlyRate: 14000,
      status: "OCCUPIED",
      currentGuestName: "Amina K.",
      currentFolioBalance: 14000,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Manager sends approval request in chat; Owner formally approves it
  const msgRef = managerDb.collection("businesses").doc("biz_1").collection("messages").doc("msg_1");
  await assertSucceeds(
    msgRef.set({
      businessId: "biz_1",
      ownerUid: OWNER_UID,
      memberUids: [OWNER_UID, MANAGER_UID],
      channel: "DIRECT",
      senderUid: MANAGER_UID,
      senderName: "Marcus",
      senderRole: "BRANCH_MANAGER",
      body: "Approve emergency chiller compressor repair quote",
      approvalStatus: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    ownerDb.collection("businesses").doc("biz_1").collection("messages").doc("msg_1").update({
      approvalStatus: "APPROVED",
      updatedAt: pastDate(500),
    })
  );
});

test("Staff Invite creation, single-use acceptance, and tenant membership onboarding", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const joinerDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const now = pastDate();

  await assertSucceeds(
    ownerDb.collection("businesses").doc("biz_invite").set({
      ownerUid: OWNER_UID,
      memberUids: [OWNER_UID],
      name: "Harbour Lounge",
      businessType: "BAR",
      currencyCode: "KES",
      operatingDay: "2026-12-05",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  const inviteRef = ownerDb.collection("invites").doc("tok_abc123");
  await assertSucceeds(
    inviteRef.set({
      businessId: "biz_invite",
      businessName: "Harbour Lounge",
      ownerUid: OWNER_UID,
      memberUids: [OWNER_UID],
      invitedEmail: "staff@innkeeper.app",
      assignedRoles: ["WAITER", "CASHIER"],
      inviterUid: OWNER_UID,
      inviterName: "Elena",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Joiner reads single invite by ID & accepts it
  await assertSucceeds(joinerDb.collection("invites").doc("tok_abc123").get());
  await assertSucceeds(
    joinerDb.collection("invites").doc("tok_abc123").update({
      status: "ACCEPTED",
      acceptedByUid: OUTSIDER_UID,
      updatedAt: pastDate(1000),
    })
  );

  // Cannot accept twice (already ACCEPTED)
  await assertFails(
    joinerDb.collection("invites").doc("tok_abc123").update({
      status: "ACCEPTED",
      acceptedByUid: OUTSIDER_UID,
      updatedAt: pastDate(500),
    })
  );

  // Joiner adds self to business using lastInviteId
  await assertSucceeds(
    joinerDb.collection("businesses").doc("biz_invite").update({
      memberUids: [OWNER_UID, OUTSIDER_UID],
      lastInviteId: "tok_abc123",
      updatedAt: pastDate(500),
    })
  );
});

