const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const CUSTOMER_UID = "cust_alice_01";
const OTHER_CUSTOMER_UID = "cust_bob_02";
const AGENT_UID = "agent_marco_03";
const EMPLOYEE_UID = "emp_elena_04";
const ADMIN_UID = "admin_jhon_05";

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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("products").get());
  await assertFails(unauth.collection("applications").get());
  await assertFails(
    unauth.collection("users").doc(CUSTOMER_UID).set({
      userId: CUSTOMER_UID,
      fullName: "Alice Reyes",
      email: "alice@example.com",
      role: "CUSTOMER",
      active: true,
      termsAccepted: true,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Customer registration enforces CUSTOMER role and prevents privilege escalation", async () => {
  const alice = testEnv.authenticatedContext(CUSTOMER_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 1000);

  // Attempting to self-assign ADMIN role must fail
  await assertFails(
    alice.collection("users").doc(CUSTOMER_UID).set({
      userId: CUSTOMER_UID,
      fullName: "Alice Reyes",
      email: "alice@example.com",
      role: "ADMIN",
      active: true,
      termsAccepted: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid CUSTOMER registration succeeds
  await assertSucceeds(
    alice.collection("users").doc(CUSTOMER_UID).set({
      userId: CUSTOMER_UID,
      fullName: "Alice Reyes",
      email: "alice@example.com",
      mobileNumber: "09171234567",
      address: "Davao City, Philippines",
      role: "CUSTOMER",
      active: true,
      termsAccepted: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Customer cannot escalate own role via update
  await assertFails(
    alice.collection("users").doc(CUSTOMER_UID).update({
      role: "EMPLOYEE",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Applications enforce owner isolation, Submitted initial status, and query alignment", async () => {
  const alice = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const bob = testEnv.authenticatedContext(OTHER_CUSTOMER_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // Auto-approving on create must fail
  await assertFails(
    alice.collection("applications").doc("app_bad").set({
      userId: CUSTOMER_UID,
      referenceNumber: "LYR-2026-0001",
      applicantName: "Alice Reyes",
      applicantEmail: "alice@example.com",
      applicantPhone: "09171234567",
      applicantAddress: "Davao City",
      productId: "prod_tv_01",
      productName: "4K Smart OLED TV",
      productPricePhp: 42990,
      purchaseOption: "12 Months Installment",
      downPaymentPhp: 8598,
      monthlyAmortizationPhp: 3150,
      termMonths: 12,
      documentChecklist: ["Valid Government ID", "Proof of Income"],
      uploadedDocCount: 2,
      status: "Approved",
      latestRemarks: "Self approved",
      assignedAgentId: "",
      assignedEmployeeId: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid Submitted application succeeds (no @DocumentId `id` field)
  await assertSucceeds(
    alice.collection("applications").doc("app_01").set({
      userId: CUSTOMER_UID,
      referenceNumber: "LYR-2026-0001",
      applicantName: "Alice Reyes",
      applicantEmail: "alice@example.com",
      applicantPhone: "09171234567",
      applicantAddress: "Davao City",
      productId: "prod_tv_01",
      productName: "4K Smart OLED TV",
      productPricePhp: 42990,
      purchaseOption: "12 Months Installment",
      downPaymentPhp: 8598,
      monthlyAmortizationPhp: 3150,
      termMonths: 12,
      documentChecklist: ["Valid Government ID", "Proof of Income"],
      uploadedDocCount: 2,
      status: "Submitted",
      latestRemarks: "Application submitted for review.",
      assignedAgentId: AGENT_UID,
      assignedEmployeeId: EMPLOYEE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Scoped query succeeds; unfiltered query fails
  await assertSucceeds(
    alice.collection("applications").where("userId", "==", CUSTOMER_UID).get()
  );
  await assertFails(alice.collection("applications").get());

  // Other customer cannot read or update Alice's application
  await assertFails(bob.collection("applications").doc("app_01").get());
  await assertFails(
    bob.collection("applications").doc("app_01").update({
      status: "Cancelled",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Agent cannot approve application; Employee can review and update status", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(AGENT_UID).set({
      userId: AGENT_UID,
      fullName: "Marco Santos",
      email: "marco@example.com",
      role: "AGENT",
      active: true,
      termsAccepted: true,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(EMPLOYEE_UID).set({
      userId: EMPLOYEE_UID,
      fullName: "Elena Cruz",
      email: "elena@example.com",
      role: "EMPLOYEE",
      active: true,
      termsAccepted: true,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("applications").doc("app_02").set({
      userId: CUSTOMER_UID,
      referenceNumber: "LYR-2026-0002",
      applicantName: "Alice Reyes",
      applicantEmail: "alice@example.com",
      applicantPhone: "09171234567",
      applicantAddress: "Davao City",
      productId: "prod_ref_01",
      productName: "Inverter Refrigerator",
      productPricePhp: 32500,
      purchaseOption: "12 Months Installment",
      downPaymentPhp: 6500,
      monthlyAmortizationPhp: 2380,
      termMonths: 12,
      documentChecklist: ["Valid Government ID"],
      uploadedDocCount: 1,
      status: "Submitted",
      latestRemarks: "Submitted",
      assignedAgentId: AGENT_UID,
      assignedEmployeeId: EMPLOYEE_UID,
      createdAt: now,
      updatedAt: now,
    });
  });

  const agentDb = testEnv.authenticatedContext(AGENT_UID).firestore();
  const employeeDb = testEnv.authenticatedContext(EMPLOYEE_UID).firestore();

  // Agent cannot approve
  await assertFails(
    agentDb.collection("applications").doc("app_02").update({
      status: "Approved",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Employee can update status & remarks
  await assertSucceeds(
    employeeDb.collection("applications").doc("app_02").update({
      status: "Approved",
      latestRemarks: "Documents verified and credit approved.",
      assignedEmployeeId: EMPLOYEE_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Bootstrapped admin email with unverified token is rejected", async () => {
  const spoofedAdmin = testEnv.authenticatedContext(ADMIN_UID, {
    email: "detierjhon@gmail.com",
    email_verified: false,
  }).firestore();
  await assertFails(spoofedAdmin.collection("users").get());
});
