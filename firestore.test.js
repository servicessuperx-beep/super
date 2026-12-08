const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const ts = () => new Date(Date.now() - 5000);

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_kolkata";
const ADMIN_EMAIL = "superservice.kolkata@gmail.com";
const STAFF_UID = "staff_rahul";
const CLIENT_UID = "client_ananya";
const GUEST_UID = "guest_rohan";
const OTHER_UID = "other_user_999";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

function spoofedAdminContext() {
  return testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  });
}

function staffContext() {
  return testEnv.authenticatedContext(STAFF_UID, {
    email: "rahul.staff@gmail.com",
    email_verified: true,
  });
}

function clientContext() {
  return testEnv.authenticatedContext(CLIENT_UID, {
    email: "ananya.client@gmail.com",
    email_verified: true,
  });
}

function guestContext() {
  return testEnv.authenticatedContext(GUEST_UID, {
    email: "rohan.guest@gmail.com",
    email_verified: true,
  });
}

function otherContext() {
  return testEnv.authenticatedContext(OTHER_UID, {
    email: "other@gmail.com",
    email_verified: true,
  });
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

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("services").get());
  await assertFails(unauthDb.collection("service_requests").get());
  await assertFails(unauthDb.collection("staff_members").get());
  await assertFails(unauthDb.collection("invoices").get());
});

test("Email spoofing test: unverified admin email is rejected", async () => {
  const spoofDb = spoofedAdminContext().firestore();
  await assertFails(
    spoofDb.collection("services").doc("svc_1").set({
      title: "Debt Audit",
      category: "debt_management",
      description: "Full corporate debt audit service",
      estimatedDuration: "1 Week",
      priceInr: 15000,
      pricingUnit: "per case",
      isAvailable: true,
      availableSlots: ["10:00 AM"],
      createdByUid: "spoof_uid",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );
});

test("Admin can create, edit, and delete service and non-admin cannot", async () => {
  const adminDb = adminContext().firestore();
  const clientDb = clientContext().firestore();

  const payload = {
    title: "Commercial Debt Recovery",
    category: "debt_management",
    description: "End-to-end commercial debt collection & field follow-up.",
    estimatedDuration: "2-4 Weeks",
    priceInr: 12000,
    pricingUnit: "base retainer",
    isAvailable: true,
    availableSlots: ["10:00 AM", "02:30 PM"],
    createdByUid: ADMIN_UID,
    createdAt: ts(),
    updatedAt: ts(),
  };

  await assertSucceeds(adminDb.collection("services").doc("svc_debt_1").set(payload));
  await assertFails(
    clientDb.collection("services").doc("svc_debt_2").set({
      ...payload,
      createdByUid: CLIENT_UID,
    })
  );

  // Admin can edit catalog fields
  await assertSucceeds(
    adminDb.collection("services").doc("svc_debt_1").update({
      title: "Corporate & Commercial Debt Recovery",
      priceInr: 14500,
      isAvailable: false,
      updatedAt: ts(),
    })
  );

  // Non-admin cannot edit or delete catalog service
  await assertFails(
    clientDb.collection("services").doc("svc_debt_1").update({
      priceInr: 1,
      updatedAt: ts(),
    })
  );
  await assertFails(clientDb.collection("services").doc("svc_debt_1").delete());

  // Admin can delete catalog service
  await assertSucceeds(adminDb.collection("services").doc("svc_debt_1").delete());
});

test("Staff self-registration enforces pending status and blocks privilege escalation", async () => {
  const staffDb = staffContext().firestore();

  // Attempting to self-approve fails
  await assertFails(
    staffDb.collection("staff_members").doc(STAFF_UID).set({
      uid: STAFF_UID,
      fullName: "Rahul Sen",
      email: "rahul.staff@gmail.com",
      phone: "9830011223",
      roleTitle: "Field Recovery Officer",
      department: "Debt Management",
      status: "approved",
      permissions: ["manage_billing"],
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Valid pending registration succeeds
  await assertSucceeds(
    staffDb.collection("staff_members").doc(STAFF_UID).set({
      uid: STAFF_UID,
      fullName: "Rahul Sen",
      email: "rahul.staff@gmail.com",
      phone: "9830011223",
      roleTitle: "Field Recovery Officer",
      department: "Debt Management",
      status: "pending",
      permissions: [],
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Ghost field shadow update fails
  await assertFails(
    staffDb.collection("staff_members").doc(STAFF_UID).update({
      isAdmin: true,
      updatedAt: ts(),
    })
  );

  // Client cannot read staff PII
  const clientDb = clientContext().firestore();
  await assertFails(clientDb.collection("staff_members").doc(STAFF_UID).get());

  // Admin can approve staff and assign permissions
  const adminDb = adminContext().firestore();
  await assertSucceeds(
    adminDb.collection("staff_members").doc(STAFF_UID).update({
      status: "approved",
      permissions: ["manage_bookings", "manage_tasks", "manage_debt"],
      approvedByUid: ADMIN_UID,
      updatedAt: ts(),
    })
  );
});

test("Guest can post service request and approved staff/admin can list & update it, while other client cannot scrape", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("staff_members").doc(STAFF_UID).set({
      uid: STAFF_UID,
      fullName: "Rahul Sen",
      email: "rahul.staff@gmail.com",
      phone: "9830011223",
      roleTitle: "Field Officer",
      department: "Facility Management",
      status: "approved",
      permissions: ["manage_requests"],
      createdAt: ts(),
      updatedAt: ts(),
    });
  });

  const guestDb = guestContext().firestore();
  const staffDb = staffContext().firestore();
  const otherDb = otherContext().firestore();

  await assertSucceeds(
    guestDb.collection("service_requests").doc("req_1").set({
      requesterUid: GUEST_UID,
      requesterName: "Rohan Das",
      requesterPhone: "9876543210",
      requesterEmail: "rohan.guest@gmail.com",
      requesterRole: "guest",
      requestType: "facility_maintenance",
      subject: "HVAC Servicing Needed",
      description: "Central AC unit servicing at Salt Lake Sector V office.",
      location: "Salt Lake Sector V, Kolkata",
      priority: "high",
      status: "new",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Guest can query their own requests
  await assertSucceeds(
    guestDb.collection("service_requests").where("requesterUid", "==", GUEST_UID).get()
  );
  // Unfiltered list by guest/other fails (rules are not filters)
  await assertFails(otherDb.collection("service_requests").get());
  await assertFails(otherDb.collection("service_requests").doc("req_1").get());

  // Approved staff can list all service requests and update status
  await assertSucceeds(staffDb.collection("service_requests").get());
  await assertSucceeds(
    staffDb.collection("service_requests").doc("req_1").update({
      status: "assigned",
      assignedStaffUid: STAFF_UID,
      assignedStaffName: "Rahul Sen",
      staffRemarks: "Assigned for 11:00 AM inspection",
      updatedAt: ts(),
    })
  );
});

test("Booking requires existing service and enforces cross-user isolation", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("services").doc("svc_fac_1").set({
      title: "Corporate Deep Cleaning",
      category: "facility_management",
      description: "Sanitization and deep facility maintenance.",
      estimatedDuration: "6 Hours",
      priceInr: 4500,
      pricingUnit: "per visit",
      isAvailable: true,
      availableSlots: ["09:00 AM", "01:00 PM"],
      createdByUid: ADMIN_UID,
      createdAt: ts(),
      updatedAt: ts(),
    });
  });

  const clientDb = clientContext().firestore();
  const otherDb = otherContext().firestore();

  // Booking referencing non-existent service fails
  await assertFails(
    clientDb.collection("bookings").doc("bk_bad").set({
      clientUid: CLIENT_UID,
      clientName: "Ananya Roy",
      clientEmail: "ananya.client@gmail.com",
      clientPhone: "9831098310",
      serviceId: "non_existent",
      serviceTitle: "Fake",
      category: "facility_management",
      scheduledDate: "2026-11-15",
      scheduledSlot: "09:00 AM",
      address: "Park Street, Kolkata",
      notes: "",
      estimatedAmount: 4500,
      status: "pending",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Valid booking succeeds
  await assertSucceeds(
    clientDb.collection("bookings").doc("bk_1").set({
      clientUid: CLIENT_UID,
      clientName: "Ananya Roy",
      clientEmail: "ananya.client@gmail.com",
      clientPhone: "9831098310",
      serviceId: "svc_fac_1",
      serviceTitle: "Corporate Deep Cleaning",
      category: "facility_management",
      scheduledDate: "2026-11-15",
      scheduledSlot: "09:00 AM",
      address: "Park Street, Kolkata",
      notes: "2nd floor conference wing",
      estimatedAmount: 4500,
      status: "pending",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Cross-user read denied
  await assertFails(otherDb.collection("bookings").doc("bk_1").get());
  await assertSucceeds(clientDb.collection("bookings").where("clientUid", "==", CLIENT_UID).get());
});

test("Attendance GPS check-in and check-out rules work for approved staff only", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("staff_members").doc(STAFF_UID).set({
      uid: STAFF_UID,
      fullName: "Rahul Sen",
      email: "rahul.staff@gmail.com",
      phone: "9830011223",
      roleTitle: "Field Officer",
      department: "Debt Management",
      status: "approved",
      permissions: [],
      createdAt: ts(),
      updatedAt: ts(),
    });
  });

  const staffDb = staffContext().firestore();
  const otherDb = otherContext().firestore();

  await assertFails(
    otherDb.collection("attendance_logs").doc("att_bad").set({
      staffUid: OTHER_UID,
      staffName: "Other",
      roleTitle: "Guest",
      dateKey: "2026-11-12",
      monthKey: "2026-11",
      checkInTimeMs: 1762950000000,
      checkInLat: 22.5726,
      checkInLng: 88.3639,
      checkInAddress: "Kolkata",
      status: "checked_in",
      workSummary: "",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  await assertSucceeds(
    staffDb.collection("attendance_logs").doc("att_1").set({
      staffUid: STAFF_UID,
      staffName: "Rahul Sen",
      roleTitle: "Field Officer",
      dateKey: "2026-11-12",
      monthKey: "2026-11",
      checkInTimeMs: 1762950000000,
      checkInLat: 22.5726,
      checkInLng: 88.3639,
      checkInAddress: "2/H/26, Bipra Das Street, Kolkata",
      status: "checked_in",
      workSummary: "Field recovery visits",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  await assertSucceeds(
    staffDb.collection("attendance_logs").doc("att_1").update({
      checkOutTimeMs: 1762980000000,
      checkOutLat: 22.5740,
      checkOutLng: 88.3650,
      checkOutAddress: "Bipra Das Street, Kolkata",
      status: "checked_out",
      workSummary: "Completed 4 client visits",
      updatedAt: ts(),
    })
  );
});

test("Invoice payment update allowed for owner client and blocked for others", async () => {
  const adminDb = adminContext().firestore();
  const clientDb = clientContext().firestore();
  const otherDb = otherContext().firestore();

  await assertSucceeds(
    adminDb.collection("invoices").doc("inv_1").set({
      invoiceNumber: "SS-INV-2026-001",
      clientUid: CLIENT_UID,
      clientName: "Ananya Roy",
      clientEmail: "ananya.client@gmail.com",
      clientGstin: "19ABCDE1234F1Z5",
      companyGstin: "19GOAPS4314R1Z7",
      serviceTitle: "Commercial Debt Recovery",
      subtotal: 10000,
      gstRate: 18,
      gstAmount: 1800,
      totalAmount: 11800,
      dueDate: "2026-11-30",
      status: "unpaid",
      paidAmount: 0,
      paymentMethod: "",
      transactionRef: "",
      createdByUid: ADMIN_UID,
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  await assertFails(
    otherDb.collection("invoices").doc("inv_1").update({
      status: "paid",
      paidAmount: 11800,
      paymentMethod: "UPI",
      transactionRef: "UPI999",
      paidAtMs: 1762960000000,
      updatedAt: ts(),
    })
  );

  await assertSucceeds(
    clientDb.collection("invoices").doc("inv_1").update({
      status: "paid",
      paidAmount: 11800,
      paymentMethod: "UPI",
      transactionRef: "UPI12345678",
      paidAtMs: 1762960000000,
      updatedAt: ts(),
    })
  );
});

test("Admin can create, edit, and delete clients, staff details, and tasks while non-admin cannot", async () => {
  const adminDb = adminContext().firestore();
  const clientDb = clientContext().firestore();
  const staffDb = staffContext().firestore();

  // Client directory CRUD by Admin only
  await assertSucceeds(
    adminDb.collection("clients").doc("cli_1").set({
      clientName: "Bengal Logistics Pvt Ltd",
      contactPerson: "Subhajit Roy",
      email: "accounts@bengallogistics.in",
      phone: "9830012345",
      gstin: "19AAACB1234F1Z2",
      address: "Salt Lake Sector V, Kolkata-700091",
      serviceScope: "both",
      status: "active",
      notes: "Monthly facility + debt retainer",
      createdByUid: ADMIN_UID,
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  await assertFails(
    clientDb.collection("clients").doc("cli_2").set({
      clientName: "Fake Client",
      contactPerson: "X",
      email: "",
      phone: "9830000000",
      gstin: "",
      address: "Kolkata",
      serviceScope: "debt_management",
      status: "active",
      notes: "",
      createdByUid: CLIENT_UID,
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  await assertFails(clientDb.collection("clients").get());

  await assertSucceeds(
    adminDb.collection("clients").doc("cli_1").update({
      phone: "9830099999",
      status: "onboarding",
      notes: "Updated billing contact",
      updatedAt: ts(),
    })
  );

  await assertFails(clientDb.collection("clients").doc("cli_1").delete());
  await assertSucceeds(adminDb.collection("clients").doc("cli_1").delete());

  // Task edit and delete by Admin vs non-admin
  await assertSucceeds(
    adminDb.collection("tasks").doc("task_1").set({
      title: "Inspect HVAC Chiller",
      description: "Routine check",
      category: "facility",
      priority: "high",
      dueDate: "2026-11-15",
      dueTime: "10:00 AM",
      assignedStaffUid: STAFF_UID,
      assignedStaffName: "Rahul Sen",
      createdByUid: ADMIN_UID,
      relatedBookingId: "",
      status: "todo",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );
  await assertSucceeds(
    adminDb.collection("tasks").doc("task_1").update({
      title: "Inspect HVAC & DG Set",
      priority: "urgent",
      status: "in_progress",
      updatedAt: ts(),
    })
  );
  await assertFails(staffDb.collection("tasks").doc("task_1").delete());
  await assertSucceeds(adminDb.collection("tasks").doc("task_1").delete());

  // Staff details edit and delete by Admin
  await assertSucceeds(
    staffDb.collection("staff_members").doc(STAFF_UID).set({
      uid: STAFF_UID,
      fullName: "Rahul Sen",
      email: "rahul.staff@gmail.com",
      phone: "9830011223",
      roleTitle: "Field Officer",
      department: "Debt Management",
      status: "pending",
      permissions: [],
      createdAt: ts(),
      updatedAt: ts(),
    })
  );
  await assertSucceeds(
    adminDb.collection("staff_members").doc(STAFF_UID).update({
      fullName: "Rahul Sen Sharma",
      phone: "9830055555",
      status: "approved",
      approvedByUid: ADMIN_UID,
      updatedAt: ts(),
    })
  );
  await assertFails(clientDb.collection("staff_members").doc(STAFF_UID).delete());
  await assertSucceeds(adminDb.collection("staff_members").doc(STAFF_UID).delete());
});

test("Departments, internal messaging, work contacts, and 60-day admin recycle bin enforce access rules", async () => {
  const adminDb = adminContext().firestore();
  const staffDb = staffContext().firestore();
  const clientDb = clientContext().firestore();
  const otherDb = otherContext().firestore();

  // Seed approved staff
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("staff_members").doc(STAFF_UID).set({
      uid: STAFF_UID,
      fullName: "Rahul Sen",
      email: "rahul.staff@gmail.com",
      phone: "9830011223",
      roleTitle: "Field Officer",
      department: "Debt Management",
      status: "approved",
      permissions: ["manage_tasks"],
      createdAt: ts(),
      updatedAt: ts(),
    });
  });

  // Departments: Admin CRUD, non-admin denied write, signed-in read allowed
  await assertSucceeds(
    adminDb.collection("departments").doc("dept_legal").set({
      name: "Legal & Compliance",
      code: "LEGAL",
      headName: "A. Mukherjee",
      description: "Arbitration and statutory notices",
      isActive: true,
      createdByUid: ADMIN_UID,
      createdAt: ts(),
      updatedAt: ts(),
    })
  );
  await assertFails(
    staffDb.collection("departments").doc("dept_bad").set({
      name: "Rogue Dept",
      code: "ROG",
      headName: "",
      description: "",
      isActive: true,
      createdByUid: STAFF_UID,
      createdAt: ts(),
      updatedAt: ts(),
    })
  );
  await assertSucceeds(clientDb.collection("departments").get());
  await assertSucceeds(
    adminDb.collection("departments").doc("dept_legal").update({
      name: "Legal & Recovery Audit",
      updatedAt: ts(),
    })
  );
  await assertSucceeds(adminDb.collection("departments").doc("dept_legal").delete());

  // Work contacts: Guest/Client can register own client card and read Admin contact ONLY (cannot see staff or other client cards)
  await assertSucceeds(
    adminDb.collection("work_contacts").doc(ADMIN_UID).set({
      uid: ADMIN_UID,
      displayName: "Super Service Admin",
      email: ADMIN_EMAIL,
      phone: "9830000001",
      role: "admin",
      roleTitle: "System Admin",
      department: "Administration",
      updatedAt: ts(),
    })
  );
  await assertSucceeds(
    staffDb.collection("work_contacts").doc(STAFF_UID).set({
      uid: STAFF_UID,
      displayName: "Rahul Sen",
      email: "rahul.staff@gmail.com",
      phone: "9830011223",
      role: "staff",
      roleTitle: "Field Officer",
      department: "Debt Management",
      updatedAt: ts(),
    })
  );
  await assertSucceeds(
    clientDb.collection("work_contacts").doc(CLIENT_UID).set({
      uid: CLIENT_UID,
      displayName: "Ananya Roy",
      email: "ananya.client@gmail.com",
      phone: "9831098310",
      role: "client",
      roleTitle: "Client",
      department: "Client Account",
      updatedAt: ts(),
    })
  );
  await assertSucceeds(clientDb.collection("work_contacts").doc(ADMIN_UID).get());
  await assertSucceeds(
    clientDb.collection("work_contacts").where("role", "==", "admin").get()
  );
  await assertFails(clientDb.collection("work_contacts").doc(STAFF_UID).get());
  await assertFails(
    clientDb.collection("work_contacts").where("role", "in", ["admin", "staff"]).get()
  );
  await assertFails(otherDb.collection("work_contacts").doc(CLIENT_UID).get());
  await assertFails(clientDb.collection("work_contacts").get());

  // Internal messages: Guest/Client can call/message Admin ONLY (cannot initiate messages to Staff); Staff/Admin can message participants
  await assertFails(
    clientDb.collection("internal_messages").doc("im_guest_to_staff").set({
      conversationId: `${CLIENT_UID}__${STAFF_UID}`,
      participantUids: [CLIENT_UID, STAFF_UID],
      senderUid: CLIENT_UID,
      senderName: "Ananya Roy",
      senderRole: "client",
      recipientUid: STAFF_UID,
      recipientName: "Rahul Sen",
      recipientRole: "staff",
      body: "Trying to message staff directly",
      messageType: "text",
      isRead: false,
      createdAt: ts(),
    })
  );
  await assertSucceeds(
    clientDb.collection("internal_messages").doc("im_guest_to_admin").set({
      conversationId: `${ADMIN_UID}__${CLIENT_UID}`,
      participantUids: [CLIENT_UID, ADMIN_UID],
      senderUid: CLIENT_UID,
      senderName: "Ananya Roy",
      senderRole: "client",
      recipientUid: ADMIN_UID,
      recipientName: "Super Service Admin",
      recipientRole: "admin",
      body: "Direct inquiry to Admin only",
      messageType: "text",
      isRead: false,
      createdAt: ts(),
    })
  );
  await assertSucceeds(
    staffDb.collection("internal_messages").doc("im_1").set({
      conversationId: `${CLIENT_UID}__${STAFF_UID}`,
      participantUids: [STAFF_UID, CLIENT_UID],
      senderUid: STAFF_UID,
      senderName: "Rahul Sen",
      senderRole: "staff",
      recipientUid: CLIENT_UID,
      recipientName: "Ananya Roy",
      recipientRole: "client",
      body: "On site for inspection at 11 AM.",
      messageType: "text",
      isRead: false,
      createdAt: ts(),
    })
  );
  await assertSucceeds(
    clientDb.collection("internal_messages").where("participantUids", "array-contains", CLIENT_UID).get()
  );
  await assertFails(otherDb.collection("internal_messages").doc("im_1").get());
  await assertSucceeds(
    clientDb.collection("internal_messages").doc("im_1").update({ isRead: true })
  );

  // Recycle Bin: strictly Admin only, max 60 days retention
  const nowMs = Date.now();
  const sixtyDaysMs = 60 * 24 * 60 * 60 * 1000;
  await assertSucceeds(
    adminDb.collection("recycle_bin").doc("bin_1").set({
      entityType: "task",
      originalCollection: "tasks",
      originalDocId: "task_old",
      displayTitle: "Old Task",
      displaySubtitle: "2026-11-15",
      payloadJson: "{\"title\":\"Old Task\"}",
      deletedByUid: ADMIN_UID,
      deletedByEmail: ADMIN_EMAIL,
      deletedAtMs: nowMs,
      expiresAtMs: nowMs + sixtyDaysMs,
      createdAt: ts(),
    })
  );
  // Admin can list and get recycle_bin items
  await assertSucceeds(adminDb.collection("recycle_bin").get());
  await assertSucceeds(adminDb.collection("recycle_bin").doc("bin_1").get());
  // Staff and clients cannot list or get recycle_bin items
  await assertFails(staffDb.collection("recycle_bin").get());
  await assertFails(clientDb.collection("recycle_bin").get());
  await assertFails(staffDb.collection("recycle_bin").doc("bin_1").get());
  await assertFails(clientDb.collection("recycle_bin").doc("bin_1").get());
  await assertFails(
    adminDb.collection("recycle_bin").doc("bin_bad_ttl").set({
      entityType: "task",
      originalCollection: "tasks",
      originalDocId: "task_old2",
      displayTitle: "Too Long TTL",
      displaySubtitle: "",
      payloadJson: "{}",
      deletedByUid: ADMIN_UID,
      deletedByEmail: ADMIN_EMAIL,
      deletedAtMs: nowMs,
      expiresAtMs: nowMs + sixtyDaysMs + 100000,
      createdAt: ts(),
    })
  );
  await assertSucceeds(adminDb.collection("recycle_bin").doc("bin_1").delete());
});

test("Company profile, app updates, official documents, task follow-ups, and universal Admin edit/delete enforce rules", async () => {
  const adminDb = adminContext().firestore();
  const staffDb = staffContext().firestore();
  const clientDb = clientContext().firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("staff_members").doc(STAFF_UID).set({
      uid: STAFF_UID,
      fullName: "Rahul Sen",
      email: "rahul.staff@gmail.com",
      phone: "9830011223",
      roleTitle: "Field Officer",
      department: "Debt Management",
      status: "approved",
      permissions: ["manage_tasks"],
      createdAt: ts(),
      updatedAt: ts(),
    });
  });

  // 1. Company profile (Admin-only write, signed-in read)
  await assertSucceeds(
    adminDb.collection("company_profile").doc("primary").set({
      companyName: "Super Service",
      tagline: "Debt & Facility Management",
      registeredOffice: "2/H/26, Bipra Das Street, Kolkata-700009",
      gstin: "19GOAPS4314R1Z7",
      mobile: "6290242480",
      email: "superservice.kolkata@gmail.com",
      bankName: "SBI",
      accountNumber: "38375173941",
      ifscCode: "SBIN0006788",
      accountHolderName: "Super Service",
      upiId: "",
      paymentModesNote: "NEFT / RTGS / Bank QR Code",
      updatedByUid: ADMIN_UID,
      createdAt: ts(),
      updatedAt: ts(),
    })
  );
  await assertSucceeds(clientDb.collection("company_profile").doc("primary").get());
  await assertFails(
    staffDb.collection("company_profile").doc("primary").update({
      accountNumber: "99999999999",
      updatedByUid: STAFF_UID,
      updatedAt: ts(),
    })
  );

  // 2. App release updates (Admin-only publish, signed-in read)
  await assertSucceeds(
    adminDb.collection("app_config").doc("release").set({
      latestVersionCode: 2,
      latestVersionName: "2.0",
      featureTitle: "Official Documents, SBI QR & Follow-Up Directory",
      releaseNotes: "Added Letters/Notices/Quotations, 9h duty incl. 1h recess, SBI Bank QR.",
      updateUrl: "https://superservice-kolkata.example.com/release",
      isMandatory: false,
      publishedByUid: ADMIN_UID,
      createdAt: ts(),
      updatedAt: ts(),
    })
  );
  await assertSucceeds(clientDb.collection("app_config").doc("release").get());
  await assertFails(
    clientDb.collection("app_config").doc("release").update({
      latestVersionCode: 99,
      publishedByUid: CLIENT_UID,
      updatedAt: ts(),
    })
  );

  // 3. Task follow-up directory (Staff & Admin read/write, Admin-only delete)
  await assertSucceeds(
    staffDb.collection("task_follow_ups").doc("fu_1").set({
      taskId: "task_1",
      taskTitle: "Debtor Visit - Park Street",
      followUpDate: "2026-11-13",
      nextFollowUpDate: "2026-11-16",
      status: "in_progress",
      remarks: "Spoke with accounts team; cheque promised Monday.",
      staffUid: STAFF_UID,
      staffName: "Rahul Sen",
      contactPhone: "9830011223",
      createdByUid: STAFF_UID,
      createdAt: ts(),
      updatedAt: ts(),
    })
  );
  await assertFails(clientDb.collection("task_follow_ups").get());
  await assertFails(staffDb.collection("task_follow_ups").doc("fu_1").delete());
  await assertSucceeds(adminDb.collection("task_follow_ups").doc("fu_1").delete());

  // 4. Official documents (Letter / Notice / Quotation — Admin ONLY, optional stampSizePercent 50..160)
  await assertSucceeds(
    adminDb.collection("official_documents").doc("doc_1").set({
      docNumber: "SS-QUOT-2026-01",
      docType: "quotation",
      recipientName: "Bengal Logistics Pvt Ltd",
      recipientEmail: "accounts@bengal.in",
      recipientPhone: "9830012345",
      recipientAddress: "Salt Lake Sector V, Kolkata",
      subject: "Annual Facility Maintenance & Debt Retainer Quotation",
      bodyContent: "We are pleased to submit our comprehensive quotation for monthly facility upkeep.",
      amountInr: 45000,
      includeBankDetails: true,
      includeSeal: true,
      referenceImageMode: "both",
      stampSizePercent: 85,
      issueDate: "2026-11-13",
      validUntil: "2026-12-13",
      createdByUid: ADMIN_UID,
      createdAt: ts(),
      updatedAt: ts(),
    })
  );
  await assertSucceeds(
    adminDb.collection("official_documents").doc("doc_1").update({
      stampSizePercent: 135,
      updatedAt: ts(),
    })
  );
  await assertFails(
    adminDb.collection("official_documents").doc("doc_1").update({
      stampSizePercent: 20,
      updatedAt: ts(),
    })
  );
  await assertFails(
    adminDb.collection("official_documents").doc("doc_1").update({
      stampSizePercent: 200,
      updatedAt: ts(),
    })
  );
  await assertFails(staffDb.collection("official_documents").get());
  await assertFails(clientDb.collection("official_documents").doc("doc_1").get());
  await assertSucceeds(adminDb.collection("official_documents").doc("doc_1").delete());

  // 5. Client feedback & messages: Admin can edit, delete & restore
  await assertSucceeds(
    clientDb.collection("client_feedback").doc("fb_1").set({
      clientUid: CLIENT_UID,
      clientName: "Ananya Roy",
      serviceTitle: "Facility Cleaning",
      department: "Facility Management",
      rating: 5,
      comment: "Excellent team!",
      createdAt: ts(),
    })
  );
  await assertFails(staffDb.collection("client_feedback").doc("fb_1").delete());
  await assertSucceeds(adminDb.collection("client_feedback").doc("fb_1").update({ rating: 4, comment: "Verified review" }));
  await assertSucceeds(adminDb.collection("client_feedback").doc("fb_1").delete());
  // Admin restore of feedback on behalf of client
  await assertSucceeds(
    adminDb.collection("client_feedback").doc("fb_1").set({
      clientUid: CLIENT_UID,
      clientName: "Ananya Roy",
      serviceTitle: "Facility Cleaning",
      department: "Facility Management",
      rating: 4,
      comment: "Verified review",
      createdAt: ts(),
    })
  );
});

test("Only assigned staff member or Admin can mark a task completed", async () => {
  const SECOND_STAFF_UID = "staff_priya";
  const secondStaffDb = testEnv.authenticatedContext(SECOND_STAFF_UID, {
    email: "priya.staff@gmail.com",
    email_verified: true,
  }).firestore();
  const adminDb = adminContext().firestore();
  const staffDb = staffContext().firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("staff_members").doc(STAFF_UID).set({
      uid: STAFF_UID,
      fullName: "Rahul Sen",
      email: "rahul.staff@gmail.com",
      phone: "9830011223",
      roleTitle: "Field Officer",
      department: "Debt Management",
      status: "approved",
      permissions: ["manage_tasks"],
      createdAt: ts(),
      updatedAt: ts(),
    });
    await ctx.firestore().collection("staff_members").doc(SECOND_STAFF_UID).set({
      uid: SECOND_STAFF_UID,
      fullName: "Priya Das",
      email: "priya.staff@gmail.com",
      phone: "9830044556",
      roleTitle: "Facility Lead",
      department: "Facility Management",
      status: "approved",
      permissions: ["manage_tasks"],
      createdAt: ts(),
      updatedAt: ts(),
    });
  });

  // Approved staff cannot create an already-completed task
  await assertFails(
    staffDb.collection("tasks").doc("task_pre_done").set({
      title: "Pre-completed task",
      description: "Should be blocked",
      category: "debt_recovery",
      priority: "high",
      dueDate: "2026-11-15",
      dueTime: "10:00 AM",
      assignedStaffUid: STAFF_UID,
      assignedStaffName: "Rahul Sen",
      createdByUid: STAFF_UID,
      relatedBookingId: "",
      status: "completed",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Admin creates task assigned to Rahul Sen (STAFF_UID)
  await assertSucceeds(
    adminDb.collection("tasks").doc("task_auth_1").set({
      title: "Collect Commercial Cheque",
      description: "Visit Park Street office",
      category: "debt_recovery",
      priority: "urgent",
      dueDate: "2026-11-15",
      dueTime: "11:00 AM",
      assignedStaffUid: STAFF_UID,
      assignedStaffName: "Rahul Sen",
      createdByUid: ADMIN_UID,
      relatedBookingId: "",
      status: "todo",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Unassigned staff (Priya) cannot mark Rahul's task completed, even if attempting to reassign in same write
  await assertFails(
    secondStaffDb.collection("tasks").doc("task_auth_1").update({
      status: "completed",
      updatedAt: ts(),
    })
  );
  await assertFails(
    secondStaffDb.collection("tasks").doc("task_auth_1").update({
      status: "completed",
      assignedStaffUid: SECOND_STAFF_UID,
      updatedAt: ts(),
    })
  );

  // Assigned staff (Rahul) CAN mark their own task in_progress and completed
  await assertSucceeds(
    staffDb.collection("tasks").doc("task_auth_1").update({
      status: "in_progress",
      updatedAt: ts(),
    })
  );
  await assertSucceeds(
    staffDb.collection("tasks").doc("task_auth_1").update({
      status: "completed",
      updatedAt: ts(),
    })
  );

  // Admin can mark any task completed even if assigned to someone else
  await assertSucceeds(
    adminDb.collection("tasks").doc("task_auth_2").set({
      title: "DG Audit Inspection",
      description: "Sector V",
      category: "facility",
      priority: "high",
      dueDate: "2026-11-16",
      dueTime: "02:00 PM",
      assignedStaffUid: SECOND_STAFF_UID,
      assignedStaffName: "Priya Das",
      createdByUid: ADMIN_UID,
      relatedBookingId: "",
      status: "todo",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );
  await assertSucceeds(
    adminDb.collection("tasks").doc("task_auth_2").update({
      status: "completed",
      updatedAt: ts(),
    })
  );
});

test("Expenditure Book allows individual per-owner CRUD for approved Staff and Admin, with Admin-only Recycle Bin", async () => {
  const SECOND_STAFF_UID = "staff_priya";
  const adminDb = adminContext().firestore();
  const staffDb = staffContext().firestore();
  const secondStaffDb = testEnv.authenticatedContext(SECOND_STAFF_UID, {
    email: "priya.staff@gmail.com",
    email_verified: true,
  }).firestore();
  const clientDb = clientContext().firestore();
  const guestDb = guestContext().firestore();
  const otherDb = otherContext().firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("staff_members").doc(STAFF_UID).set({
      uid: STAFF_UID,
      fullName: "Rahul Sen",
      email: "rahul.staff@gmail.com",
      phone: "9830011223",
      roleTitle: "Field Officer",
      department: "Debt Management",
      status: "approved",
      permissions: ["manage_billing"],
      createdAt: ts(),
      updatedAt: ts(),
    });
    await ctx.firestore().collection("staff_members").doc(SECOND_STAFF_UID).set({
      uid: SECOND_STAFF_UID,
      fullName: "Priya Das",
      email: "priya.staff@gmail.com",
      phone: "9830044556",
      roleTitle: "Facility Lead",
      department: "Facility Management",
      status: "approved",
      permissions: ["manage_tasks"],
      createdAt: ts(),
      updatedAt: ts(),
    });
  });

  const basePayload = {
    expenseHead: "Field Conveyance",
    purpose: "Fuel & Field Conveyance",
    category: "Travel",
    expenseDate: "2026-11-16",
    monthKey: "2026-11",
    amountInr: 1250,
    paymentMode: "UPI",
    notes: "Field visits Salt Lake & Howrah",
    createdAt: ts(),
    updatedAt: ts(),
  };

  // Admin manages own entries (query aligned on createdByUid == ADMIN_UID)
  await assertSucceeds(
    adminDb.collection("expenditures").doc("exp_admin_1").set({
      ...basePayload,
      createdByUid: ADMIN_UID,
      createdByRole: "admin",
      createdByName: "Super Service Admin",
    })
  );
  await assertSucceeds(
    adminDb.collection("expenditures").where("createdByUid", "==", ADMIN_UID).get()
  );
  await assertSucceeds(
    adminDb.collection("expenditures").doc("exp_admin_1").update({
      amountInr: 1400,
      updatedAt: ts(),
    })
  );

  // Approved Staff A manages own entries (create, aligned query, update, delete)
  await assertSucceeds(
    staffDb.collection("expenditures").doc("exp_staff_1").set({
      ...basePayload,
      expenseHead: "Client Visit Fare",
      purpose: "Metro & Auto Conveyance",
      amountInr: 420,
      createdByUid: STAFF_UID,
      createdByRole: "staff",
      createdByName: "Rahul Sen",
    })
  );
  await assertSucceeds(
    staffDb.collection("expenditures").where("createdByUid", "==", STAFF_UID).get()
  );
  await assertSucceeds(
    staffDb.collection("expenditures").doc("exp_staff_1").update({
      amountInr: 550,
      updatedAt: ts(),
    })
  );

  // Approved Staff B creates own isolated entry
  await assertSucceeds(
    secondStaffDb.collection("expenditures").doc("exp_priya_1").set({
      ...basePayload,
      purpose: "Site Consumables",
      amountInr: 890,
      createdByUid: SECOND_STAFF_UID,
      createdByRole: "staff",
      createdByName: "Priya Das",
    })
  );

  // Isolation & anti-spoofing bounds
  await assertFails(staffDb.collection("expenditures").get());
  await assertFails(staffDb.collection("expenditures").doc("exp_admin_1").get());
  await assertFails(staffDb.collection("expenditures").doc("exp_priya_1").get());
  await assertFails(
    staffDb.collection("expenditures").doc("exp_priya_1").update({ amountInr: 1, updatedAt: ts() })
  );
  await assertFails(staffDb.collection("expenditures").doc("exp_admin_1").delete());
  await assertFails(staffDb.collection("expenditures").doc("exp_priya_1").delete());
  await assertFails(
    staffDb.collection("expenditures").doc("exp_spoof_role").set({
      ...basePayload,
      createdByUid: STAFF_UID,
      createdByRole: "admin",
      createdByName: "Rahul Sen",
    })
  );
  await assertFails(
    staffDb.collection("expenditures").doc("exp_spoof_uid").set({
      ...basePayload,
      createdByUid: ADMIN_UID,
      createdByRole: "staff",
      createdByName: "Rahul Sen",
    })
  );

  // Staff cannot access Admin Recycle Bin
  await assertFails(staffDb.collection("recycle_bin").get());

  // Client, Guest, and unapproved user are completely denied
  await assertFails(
    clientDb.collection("expenditures").where("createdByUid", "==", CLIENT_UID).get()
  );
  await assertFails(
    guestDb.collection("expenditures").doc("exp_guest").set({
      ...basePayload,
      createdByUid: GUEST_UID,
      createdByRole: "staff",
    })
  );
  await assertFails(
    otherDb.collection("expenditures").doc("exp_other").set({
      ...basePayload,
      createdByUid: OTHER_UID,
      createdByRole: "staff",
    })
  );
  await assertFails(clientDb.collection("expenditures").doc("exp_staff_1").delete());

  // Staff deletes own entry directly; Admin deletes and restores Admin entry via Recycle Bin
  await assertSucceeds(staffDb.collection("expenditures").doc("exp_staff_1").delete());
  await assertSucceeds(secondStaffDb.collection("expenditures").doc("exp_priya_1").delete());
  await assertSucceeds(adminDb.collection("expenditures").doc("exp_admin_1").delete());
  await assertSucceeds(
    adminDb.collection("expenditures").doc("exp_admin_1").set({
      ...basePayload,
      amountInr: 1400,
      createdByUid: ADMIN_UID,
      createdByRole: "admin",
      createdByName: "Super Service Admin",
    })
  );
  await assertSucceeds(adminDb.collection("expenditures").doc("exp_admin_1").delete());
});

test("Guest and Client can suggest services for catalogue with owner isolation and Admin-only review", async () => {
  const adminDb = adminContext().firestore();
  const guestDb = guestContext().firestore();
  const clientDb = clientContext().firestore();
  const otherDb = otherContext().firestore();

  await assertFails(
    guestDb.collection("service_suggestions").doc("sug_spoof_status").set({
      requesterUid: GUEST_UID,
      requesterName: "Rohan Das",
      requesterEmail: "rohan.guest@gmail.com",
      requesterPhone: "9876543210",
      requesterRole: "guest",
      suggestedTitle: "Solar Panel Cleaning",
      category: "facility_management",
      description: "Rooftop solar panel wash for commercial buildings.",
      expectedBudgetInr: 3500,
      preferredUnit: "per visit",
      status: "approved",
      adminNotes: "",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  await assertSucceeds(
    guestDb.collection("service_suggestions").doc("sug_1").set({
      requesterUid: GUEST_UID,
      requesterName: "Rohan Das",
      requesterEmail: "rohan.guest@gmail.com",
      requesterPhone: "9876543210",
      requesterRole: "guest",
      suggestedTitle: "Solar Panel Cleaning",
      category: "facility_management",
      description: "Rooftop solar panel wash for commercial buildings.",
      expectedBudgetInr: 3500,
      preferredUnit: "per visit",
      status: "pending",
      adminNotes: "",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  await assertSucceeds(
    clientDb.collection("service_suggestions").doc("sug_2").set({
      requesterUid: CLIENT_UID,
      requesterName: "Ananya Roy",
      requesterEmail: "ananya.client@gmail.com",
      requesterPhone: "9831098310",
      requesterRole: "client",
      suggestedTitle: "GST Reconciliation Audit",
      category: "debt_management",
      description: "Pre-legal B2B invoice reconciliation.",
      expectedBudgetInr: 8000,
      preferredUnit: "per case",
      status: "pending",
      adminNotes: "",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  await assertSucceeds(
    guestDb.collection("service_suggestions").where("requesterUid", "==", GUEST_UID).get()
  );
  await assertFails(otherDb.collection("service_suggestions").get());
  await assertFails(otherDb.collection("service_suggestions").doc("sug_1").get());
  await assertFails(
    guestDb.collection("service_suggestions").doc("sug_1").update({
      status: "approved",
      adminNotes: "Self approved",
      updatedAt: ts(),
    })
  );

  await assertSucceeds(adminDb.collection("service_suggestions").get());
  await assertSucceeds(
    adminDb.collection("service_suggestions").doc("sug_1").update({
      status: "approved",
      adminNotes: "Published to catalogue",
      updatedAt: ts(),
    })
  );
  await assertFails(clientDb.collection("service_suggestions").doc("sug_2").delete());
  await assertSucceeds(adminDb.collection("service_suggestions").doc("sug_1").delete());
});

test("Admin broadcasts, per-user broadcast receipts, and notification removal after read enforce access rules", async () => {
  const adminDb = adminContext().firestore();
  const staffDb = staffContext().firestore();
  const clientDb = clientContext().firestore();
  const guestDb = guestContext().firestore();
  const otherDb = otherContext().firestore();

  const bcastPayload = {
    title: "Holiday Schedule Update",
    body: "Office operates 10 AM - 4 PM tomorrow across Kolkata sites.",
    targetAudience: "all",
    createdByUid: ADMIN_UID,
    createdByName: "Super Service Admin",
    createdAt: ts(),
  };

  await assertSucceeds(
    adminDb.collection("broadcast_notifications").doc("bcast_1").set(bcastPayload)
  );
  await assertSucceeds(
    adminDb.collection("broadcast_notifications").doc("bcast_staff_only").set({
      ...bcastPayload,
      title: "Staff Dispatch Alert",
      targetAudience: "staff",
    })
  );
  await assertFails(
    staffDb.collection("broadcast_notifications").doc("bcast_bad").set({
      ...bcastPayload,
      createdByUid: STAFF_UID,
    })
  );
  await assertFails(
    clientDb.collection("broadcast_notifications").doc("bcast_1").delete()
  );

  await assertSucceeds(
    staffDb
      .collection("broadcast_notifications")
      .where("targetAudience", "in", ["staff", "all"])
      .get()
  );
  const guestBcastSnap = await assertSucceeds(
    guestDb
      .collection("broadcast_notifications")
      .where("targetAudience", "in", ["client", "guest", "all"])
      .get()
  );
  assert.ok(guestBcastSnap.docs.some((d) => d.id === "bcast_1"));
  assert.ok(guestBcastSnap.docs.every((d) => d.data().targetAudience !== "staff"));

  // Per-user read & remove-after-read receipts (cannot remove before reading)
  await assertFails(
    clientDb
      .collection("users")
      .doc(CLIENT_UID)
      .collection("broadcast_receipts")
      .doc("bcast_1")
      .set({ isRead: false, isRemoved: true, updatedAt: ts() })
  );
  await assertSucceeds(
    clientDb
      .collection("users")
      .doc(CLIENT_UID)
      .collection("broadcast_receipts")
      .doc("bcast_1")
      .set({ isRead: true, isRemoved: false, updatedAt: ts() })
  );
  await assertSucceeds(
    clientDb
      .collection("users")
      .doc(CLIENT_UID)
      .collection("broadcast_receipts")
      .doc("bcast_1")
      .update({ isRead: true, isRemoved: true, updatedAt: ts() })
  );
  await assertFails(
    otherDb
      .collection("users")
      .doc(CLIENT_UID)
      .collection("broadcast_receipts")
      .doc("bcast_1")
      .get()
  );

  // Personal notification: recipient sees only their own, cannot delete while unread, can delete after read
  await assertSucceeds(
    adminDb.collection("notifications").doc("notif_1").set({
      recipientUid: CLIENT_UID,
      title: "Invoice Issued",
      body: "SS-INV-2026-09 is ready.",
      type: "invoice",
      isRead: false,
      relatedId: "inv_9",
      createdByUid: ADMIN_UID,
      createdAt: ts(),
    })
  );
  await assertFails(guestDb.collection("notifications").doc("notif_1").get());
  await assertFails(clientDb.collection("notifications").doc("notif_1").delete());
  await assertSucceeds(
    clientDb.collection("notifications").doc("notif_1").update({ isRead: true })
  );
  await assertFails(otherDb.collection("notifications").doc("notif_1").delete());
  await assertSucceeds(clientDb.collection("notifications").doc("notif_1").delete());
  await assertSucceeds(adminDb.collection("broadcast_notifications").doc("bcast_1").delete());
  await assertSucceeds(adminDb.collection("broadcast_notifications").doc("bcast_staff_only").delete());
});

test("Staff directory details are accessible ONLY to Admin (and self), never to other approved staff or users", async () => {
  const SECOND_STAFF_UID = "staff_priya";
  const adminDb = adminContext().firestore();
  const staffDb = staffContext().firestore();
  const clientDb = clientContext().firestore();
  const guestDb = guestContext().firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("staff_members").doc(STAFF_UID).set({
      uid: STAFF_UID,
      fullName: "Rahul Sen",
      email: "rahul.staff@gmail.com",
      phone: "9830011223",
      roleTitle: "Field Officer",
      department: "Debt Management",
      status: "approved",
      permissions: ["manage_bookings", "manage_tasks"],
      createdAt: ts(),
      updatedAt: ts(),
    });
    await ctx.firestore().collection("staff_members").doc(SECOND_STAFF_UID).set({
      uid: SECOND_STAFF_UID,
      fullName: "Priya Das",
      email: "priya.staff@gmail.com",
      phone: "9830044556",
      roleTitle: "Facility Lead",
      department: "Facility Management",
      status: "approved",
      permissions: ["manage_tasks"],
      createdAt: ts(),
      updatedAt: ts(),
    });
  });

  // Admin can list and read all staff details
  await assertSucceeds(adminDb.collection("staff_members").get());
  await assertSucceeds(adminDb.collection("staff_members").doc(SECOND_STAFF_UID).get());

  // Approved staff can read ONLY own profile, never other staff or full directory list
  await assertSucceeds(staffDb.collection("staff_members").doc(STAFF_UID).get());
  await assertSucceeds(staffDb.collection("staff_members").where("uid", "==", STAFF_UID).get());
  await assertFails(staffDb.collection("staff_members").get());
  await assertFails(staffDb.collection("staff_members").doc(SECOND_STAFF_UID).get());

  // Client & Guest cannot list or read any staff details
  await assertFails(clientDb.collection("staff_members").get());
  await assertFails(clientDb.collection("staff_members").doc(STAFF_UID).get());
  await assertFails(guestDb.collection("staff_members").doc(STAFF_UID).get());
});

test("Sub-Catalogues under Catalogue and service subCategory linking enforce Admin-only CRUD/restore", async () => {
  const adminDb = adminContext().firestore();
  const staffDb = staffContext().firestore();
  const clientDb = clientContext().firestore();
  const guestDb = guestContext().firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("staff_members").doc(STAFF_UID).set({
      uid: STAFF_UID,
      fullName: "Rahul Sen",
      email: "rahul.staff@gmail.com",
      phone: "9830011223",
      roleTitle: "Field Officer",
      department: "Facility Management",
      status: "approved",
      permissions: ["manage_bookings"],
      createdAt: ts(),
      updatedAt: ts(),
    });
  });

  const subPayload = {
    name: "Commercial HVAC & Chiller",
    parentCategory: "facility_management",
    description: "Scheduled preventive HVAC and chiller maintenance.",
    isActive: true,
    displayOrder: 1,
    createdByUid: ADMIN_UID,
    createdAt: ts(),
    updatedAt: ts(),
  };

  // Non-admin cannot create sub-catalogue
  await assertFails(
    staffDb.collection("service_subcategories").doc("sub_bad_staff").set({
      ...subPayload,
      createdByUid: STAFF_UID,
    })
  );
  await assertFails(
    clientDb.collection("service_subcategories").doc("sub_bad_client").set({
      ...subPayload,
      createdByUid: CLIENT_UID,
    })
  );

  // Invalid parentCategory rejected even for Admin
  await assertFails(
    adminDb.collection("service_subcategories").doc("sub_bad_cat").set({
      ...subPayload,
      parentCategory: "invalid_category",
    })
  );

  // Admin creates valid sub-catalogue
  await assertSucceeds(adminDb.collection("service_subcategories").doc("sub_hvac_1").set(subPayload));

  // Signed-in users (Guest User & Staff) can read/list sub-catalogues
  await assertSucceeds(guestDb.collection("service_subcategories").get());
  await assertSucceeds(clientDb.collection("service_subcategories").doc("sub_hvac_1").get());
  await assertSucceeds(staffDb.collection("service_subcategories").get());

  // Non-admin cannot edit or delete sub-catalogue
  await assertFails(
    staffDb.collection("service_subcategories").doc("sub_hvac_1").update({
      name: "Hijacked HVAC",
      updatedAt: ts(),
    })
  );
  await assertFails(guestDb.collection("service_subcategories").doc("sub_hvac_1").delete());

  // Admin edits sub-catalogue and links a service item to it
  await assertSucceeds(
    adminDb.collection("service_subcategories").doc("sub_hvac_1").update({
      name: "HVAC & Chiller Systems",
      displayOrder: 2,
      updatedAt: ts(),
    })
  );
  await assertSucceeds(
    adminDb.collection("services").doc("svc_hvac_1").set({
      title: "Chiller Annual Overhaul",
      category: "facility_management",
      subCategoryId: "sub_hvac_1",
      subCategoryName: "HVAC & Chiller Systems",
      description: "Comprehensive industrial chiller servicing in Kolkata.",
      estimatedDuration: "1 Day",
      priceInr: 9500,
      pricingUnit: "per visit",
      isAvailable: true,
      availableSlots: ["09:00 AM", "02:00 PM"],
      createdByUid: ADMIN_UID,
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Admin deletes and restores sub-catalogue
  await assertSucceeds(adminDb.collection("service_subcategories").doc("sub_hvac_1").delete());
  await assertSucceeds(adminDb.collection("service_subcategories").doc("sub_hvac_1").set(subPayload));
});

test("App Sharing Link (appShareUrl) can be edited ONLY by Admin and read by all signed-in users", async () => {
  const adminDb = adminContext().firestore();
  const staffDb = staffContext().firestore();
  const clientDb = clientContext().firestore();
  const guestDb = guestContext().firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("staff_members").doc(STAFF_UID).set({
      uid: STAFF_UID,
      fullName: "Rahul Sen",
      email: "rahul.staff@gmail.com",
      phone: "9830011223",
      roleTitle: "Field Officer",
      department: "Debt Management",
      status: "approved",
      permissions: ["manage_bookings"],
      createdAt: ts(),
      updatedAt: ts(),
    });
  });

  await assertSucceeds(
    adminDb.collection("app_config").doc("release").set({
      latestVersionCode: 3,
      latestVersionName: "3.0",
      featureTitle: "Guest User Portal & Sub-Catalogues",
      releaseNotes: "Unified Guest User Portal and custom app share QR link.",
      updateUrl: "https://superservice.example.com/update",
      appShareUrl: "https://superservice.example.com/download",
      isMandatory: false,
      publishedByUid: ADMIN_UID,
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // All signed-in users can read the shared link for QR generation
  await assertSucceeds(guestDb.collection("app_config").doc("release").get());
  await assertSucceeds(staffDb.collection("app_config").doc("release").get());

  // Non-admin (Staff / Client / Guest) cannot edit appShareUrl
  await assertFails(
    staffDb.collection("app_config").doc("release").update({
      appShareUrl: "https://evil.example.com",
      publishedByUid: STAFF_UID,
      updatedAt: ts(),
    })
  );
  await assertFails(
    clientDb.collection("app_config").doc("release").update({
      appShareUrl: "https://evil.example.com",
      publishedByUid: CLIENT_UID,
      updatedAt: ts(),
    })
  );
  await assertFails(
    guestDb.collection("app_config").doc("release").update({
      appShareUrl: "https://evil.example.com",
      publishedByUid: GUEST_UID,
      updatedAt: ts(),
    })
  );

  // Admin can update appShareUrl
  await assertSucceeds(
    adminDb.collection("app_config").doc("release").update({
      appShareUrl: "https://play.google.com/store/apps/details?id=com.aistudio.superservice.kolkdx",
      publishedByUid: ADMIN_UID,
      updatedAt: ts(),
    })
  );
});

test("Attendance remarks: Admin can add/edit/delete/restore false-attendance remarks; Staff can view own only and cannot tamper", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("staff_members").doc(STAFF_UID).set({
      uid: STAFF_UID,
      fullName: "Rahul Sen",
      email: "rahul.staff@gmail.com",
      phone: "9830011223",
      roleTitle: "Field Officer",
      department: "Debt Management",
      status: "approved",
      permissions: [],
      createdAt: ts(),
      updatedAt: ts(),
    });
  });

  const adminDb = adminContext().firestore();
  const staffDb = staffContext().firestore();
  const guestDb = guestContext().firestore();

  // Approved staff CANNOT create attendance log pre-populated with admin remarks
  await assertFails(
    staffDb.collection("attendance_logs").doc("att_tamper").set({
      staffUid: STAFF_UID,
      staffName: "Rahul Sen",
      roleTitle: "Field Officer",
      dateKey: "2026-11-18",
      monthKey: "2026-11",
      checkInTimeMs: 1763450000000,
      checkInLat: 22.5726,
      checkInLng: 88.3639,
      checkInAddress: "Kolkata",
      status: "checked_in",
      workSummary: "Shift",
      adminRemarks: "Fake self-cleared note",
      remarkCategory: "general_note",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Valid attendance creation by approved staff succeeds
  await assertSucceeds(
    staffDb.collection("attendance_logs").doc("att_remark_1").set({
      staffUid: STAFF_UID,
      staffName: "Rahul Sen",
      roleTitle: "Field Officer",
      dateKey: "2026-11-18",
      monthKey: "2026-11",
      checkInTimeMs: 1763450000000,
      checkInLat: 22.5726,
      checkInLng: 88.3639,
      checkInAddress: "2/H/26, Bipra Das Street, Kolkata",
      status: "checked_in",
      workSummary: "Field visits",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Staff CANNOT add or edit adminRemarks on their own attendance log
  await assertFails(
    staffDb.collection("attendance_logs").doc("att_remark_1").update({
      adminRemarks: "Tried to add remark as staff",
      remarkCategory: "false_attendance",
      remarkUpdatedByName: "Rahul Sen",
      remarkUpdatedAtMs: 1763450100000,
      updatedAt: ts(),
    })
  );

  // Admin CAN add false_attendance remark
  await assertSucceeds(
    adminDb.collection("attendance_logs").doc("att_remark_1").update({
      adminRemarks: "False attendance flagged — GPS outside assigned beat.",
      remarkCategory: "false_attendance",
      remarkUpdatedByName: "Super Service Admin",
      remarkUpdatedAtMs: 1763450200000,
      updatedAt: ts(),
    })
  );

  // Staff CAN view own attendance log containing Admin remark; Guest CANNOT
  const snap = await assertSucceeds(
    staffDb.collection("attendance_logs").doc("att_remark_1").get()
  );
  assert.equal(snap.data().remarkCategory, "false_attendance");
  await assertFails(
    guestDb.collection("attendance_logs").doc("att_remark_1").get()
  );

  // Staff CANNOT edit or clear Admin remark
  await assertFails(
    staffDb.collection("attendance_logs").doc("att_remark_1").update({
      adminRemarks: "",
      remarkCategory: "",
      updatedAt: ts(),
    })
  );

  // Admin CAN edit remark
  await assertSucceeds(
    adminDb.collection("attendance_logs").doc("att_remark_1").update({
      adminRemarks: "Verified location mismatch on client site audit.",
      remarkCategory: "location_mismatch",
      remarkUpdatedByName: "Super Service Admin",
      remarkUpdatedAtMs: 1763450300000,
      updatedAt: ts(),
    })
  );

  // Admin CAN archive remark to recycle_bin and clear it from attendance_logs, then restore
  await assertSucceeds(
    adminDb.collection("recycle_bin").doc("bin_rem_1").set({
      entityType: "attendance_remark",
      originalCollection: "attendance_logs",
      originalDocId: "att_remark_1",
      displayTitle: "Rahul Sen (2026-11-18) — Attendance Remark",
      displaySubtitle: "Verified location mismatch",
      payloadJson: JSON.stringify({
        adminRemarks: "Verified location mismatch on client site audit.",
        remarkCategory: "location_mismatch",
        remarkUpdatedByName: "Super Service Admin",
        remarkUpdatedAtMs: 1763450300000,
      }),
      deletedByUid: ADMIN_UID,
      deletedByEmail: ADMIN_EMAIL,
      deletedAtMs: 1763450400000,
      expiresAtMs: 1763450400000 + 60 * 24 * 60 * 60 * 1000,
      createdAt: ts(),
    })
  );
  await assertSucceeds(
    adminDb.collection("attendance_logs").doc("att_remark_1").update({
      adminRemarks: "",
      remarkCategory: "",
      remarkUpdatedByName: "",
      remarkUpdatedAtMs: 0,
      updatedAt: ts(),
    })
  );
  await assertSucceeds(
    adminDb.collection("attendance_logs").doc("att_remark_1").update({
      adminRemarks: "Verified location mismatch on client site audit.",
      remarkCategory: "location_mismatch",
      remarkUpdatedByName: "Super Service Admin",
      remarkUpdatedAtMs: 1763450300000,
      updatedAt: ts(),
    })
  );
  await assertSucceeds(adminDb.collection("recycle_bin").doc("bin_rem_1").delete());
});

test("Admin Calendar Notebook: strictly Admin-only (create, edit, list, delete, restore); non-admin denied all operations", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("staff_members").doc(STAFF_UID).set({
      uid: STAFF_UID,
      fullName: "Rahul Sen",
      email: "rahul.staff@gmail.com",
      phone: "9830011223",
      roleTitle: "Field Officer",
      department: "Debt Management",
      status: "approved",
      permissions: ["manage_tasks"],
      createdAt: ts(),
      updatedAt: ts(),
    });
  });

  const adminDb = adminContext().firestore();
  const staffDb = staffContext().firestore();
  const clientDb = clientContext().firestore();
  const guestDb = guestContext().firestore();

  // Admin creates meeting note & daily note
  await assertSucceeds(
    adminDb.collection("admin_calendar_notes").doc("note_meeting_1").set({
      dateKey: "2026-11-19",
      noteType: "meeting",
      title: "Q4 Recovery Review Meeting",
      content: "Review top 10 overdue client portfolios and field beat allocation.",
      meetingTime: "11:00 AM",
      participants: "Admin, Regional Recovery Lead",
      location: "Kolkata Head Office",
      priority: "high",
      createdByUid: ADMIN_UID,
      updatedByUid: ADMIN_UID,
      createdAt: ts(),
      updatedAt: ts(),
    })
  );
  await assertSucceeds(
    adminDb.collection("admin_calendar_notes").doc("note_daily_1").set({
      dateKey: "2026-11-19",
      noteType: "daily_note",
      title: "Vendor Audit Follow-Up",
      content: "Confirm chiller maintenance vendor invoice approval before 5 PM.",
      meetingTime: "",
      participants: "",
      location: "",
      priority: "normal",
      createdByUid: ADMIN_UID,
      updatedByUid: ADMIN_UID,
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Admin can list and edit note
  const adminSnap = await assertSucceeds(adminDb.collection("admin_calendar_notes").get());
  assert.equal(adminSnap.size, 2);
  await assertSucceeds(
    adminDb.collection("admin_calendar_notes").doc("note_meeting_1").update({
      title: "Q4 Recovery & Facility Review Meeting",
      content: "Updated minutes: finalized recovery targets for Kolkata North.",
      meetingTime: "11:30 AM",
      participants: "Admin, Rahul Sen",
      location: "Conference Room A",
      priority: "urgent",
      noteType: "meeting",
      dateKey: "2026-11-19",
      updatedByUid: ADMIN_UID,
      updatedAt: ts(),
    })
  );

  // Approved Staff & Guest CANNOT get, list, create, update, or delete admin_calendar_notes
  await assertFails(staffDb.collection("admin_calendar_notes").doc("note_meeting_1").get());
  await assertFails(staffDb.collection("admin_calendar_notes").get());
  await assertFails(guestDb.collection("admin_calendar_notes").get());
  await assertFails(clientDb.collection("admin_calendar_notes").doc("note_daily_1").get());

  await assertFails(
    staffDb.collection("admin_calendar_notes").doc("note_staff_bad").set({
      dateKey: "2026-11-19",
      noteType: "daily_note",
      title: "Staff Unauthorized Note",
      content: "Should fail",
      meetingTime: "",
      participants: "",
      location: "",
      priority: "normal",
      createdByUid: STAFF_UID,
      updatedByUid: STAFF_UID,
      createdAt: ts(),
      updatedAt: ts(),
    })
  );
  await assertFails(
    staffDb.collection("admin_calendar_notes").doc("note_meeting_1").update({
      content: "Staff tamper",
      updatedByUid: STAFF_UID,
      updatedAt: ts(),
    })
  );
  await assertFails(staffDb.collection("admin_calendar_notes").doc("note_meeting_1").delete());
  await assertFails(guestDb.collection("admin_calendar_notes").doc("note_meeting_1").delete());

  // Admin archives to recycle_bin, deletes, and restores
  await assertSucceeds(
    adminDb.collection("recycle_bin").doc("bin_note_1").set({
      entityType: "admin_calendar_note",
      originalCollection: "admin_calendar_notes",
      originalDocId: "note_daily_1",
      displayTitle: "Vendor Audit Follow-Up",
      displaySubtitle: "Daily Note • 2026-11-19",
      payloadJson: JSON.stringify({
        dateKey: "2026-11-19",
        noteType: "daily_note",
        title: "Vendor Audit Follow-Up",
        content: "Confirm chiller maintenance vendor invoice approval before 5 PM.",
        meetingTime: "",
        participants: "",
        location: "",
        priority: "normal",
        createdByUid: ADMIN_UID,
        updatedByUid: ADMIN_UID,
      }),
      deletedByUid: ADMIN_UID,
      deletedByEmail: ADMIN_EMAIL,
      deletedAtMs: 1763500000000,
      expiresAtMs: 1763500000000 + 60 * 24 * 60 * 60 * 1000,
      createdAt: ts(),
    })
  );
  await assertSucceeds(adminDb.collection("admin_calendar_notes").doc("note_daily_1").delete());
  await assertSucceeds(
    adminDb.collection("admin_calendar_notes").doc("note_daily_1").set({
      dateKey: "2026-11-19",
      noteType: "daily_note",
      title: "Vendor Audit Follow-Up",
      content: "Confirm chiller maintenance vendor invoice approval before 5 PM.",
      meetingTime: "",
      participants: "",
      location: "",
      priority: "normal",
      createdByUid: ADMIN_UID,
      updatedByUid: ADMIN_UID,
      createdAt: ts(),
      updatedAt: ts(),
    })
  );
  await assertSucceeds(adminDb.collection("recycle_bin").doc("bin_note_1").delete());
});

test("Staff Statutory IDs & Salary Profiles: particular approved staff read-only own record; Admin-only create, edit, delete & restore", async () => {
  const STAFF_2_UID = "staff_priya";
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("staff_members").doc(STAFF_UID).set({
      uid: STAFF_UID,
      fullName: "Rahul Sen",
      email: "rahul.staff@gmail.com",
      phone: "9830011223",
      roleTitle: "Field Officer",
      department: "Debt Management",
      status: "approved",
      permissions: ["manage_tasks"],
      createdAt: ts(),
      updatedAt: ts(),
    });
    await ctx.firestore().collection("staff_members").doc(STAFF_2_UID).set({
      uid: STAFF_2_UID,
      fullName: "Priya Das",
      email: "priya.staff@gmail.com",
      phone: "9830099887",
      roleTitle: "Accounts Executive",
      department: "Finance",
      status: "approved",
      permissions: ["view_reports"],
      createdAt: ts(),
      updatedAt: ts(),
    });
  });

  const adminDb = adminContext().firestore();
  const staffDb = staffContext().firestore();
  const staff2Db = testEnv.authenticatedContext(STAFF_2_UID, {
    email: "priya.staff@gmail.com",
    email_verified: true,
  }).firestore();
  const pendingOtherDb = otherContext().firestore();
  const clientDb = clientContext().firestore();
  const guestDb = guestContext().firestore();

  const rahulSalary = {
    staffUid: STAFF_UID,
    staffName: "Rahul Sen",
    roleTitle: "Field Officer",
    department: "Debt Management",
    uanNumber: "101234567890",
    ipNumber: "3112345678",
    basicSalary: 18000,
    allowanceAmount: 12000,
    monthlySalary: 30000,
    epfPercent: 12.0,
    esiPercent: 3.25,
    pTaxAmount: 130.0,
    otherDeduction: 0,
    otherDeductionNote: "",
    createdByUid: ADMIN_UID,
    updatedByUid: ADMIN_UID,
    createdAt: ts(),
    updatedAt: ts(),
  };

  // Admin creates salary profiles for Rahul & Priya
  await assertSucceeds(adminDb.collection("staff_salaries").doc("sal_rahul").set(rahulSalary));
  await assertSucceeds(
    adminDb.collection("staff_salaries").doc("sal_priya").set({
      ...rahulSalary,
      staffUid: STAFF_2_UID,
      staffName: "Priya Das",
      roleTitle: "Accounts Executive",
      department: "Finance",
      uanNumber: "109876543210",
      ipNumber: "3198765432",
    })
  );

  // Admin can list all and update
  const adminList = await assertSucceeds(adminDb.collection("staff_salaries").get());
  assert.equal(adminList.size, 2);
  await assertSucceeds(
    adminDb.collection("staff_salaries").doc("sal_rahul").update({
      monthlySalary: 32000,
      updatedByUid: ADMIN_UID,
      updatedAt: ts(),
    })
  );

  // Particular approved Staff (Rahul) can read ONLY his own document and scoped query
  await assertSucceeds(staffDb.collection("staff_salaries").doc("sal_rahul").get());
  const ownScopedList = await assertSucceeds(
    staffDb.collection("staff_salaries").where("staffUid", "==", STAFF_UID).get()
  );
  assert.equal(ownScopedList.size, 1);

  // Staff CANNOT read Priya's salary, cannot run unfiltered list, and cannot create/update/delete
  await assertFails(staffDb.collection("staff_salaries").doc("sal_priya").get());
  await assertFails(staffDb.collection("staff_salaries").get());
  await assertFails(
    staff2Db.collection("staff_salaries").where("staffUid", "==", STAFF_UID).get()
  );
  await assertFails(
    staffDb.collection("staff_salaries").doc("sal_rahul").update({
      monthlySalary: 95000,
      updatedByUid: STAFF_UID,
      updatedAt: ts(),
    })
  );
  await assertFails(
    staffDb.collection("staff_salaries").doc("sal_self_hack").set({
      ...rahulSalary,
      createdByUid: STAFF_UID,
      updatedByUid: STAFF_UID,
    })
  );
  await assertFails(staffDb.collection("staff_salaries").doc("sal_rahul").delete());

  // Unapproved user, Client, and Guest are DENIED all read & write access
  await assertFails(pendingOtherDb.collection("staff_salaries").doc("sal_rahul").get());
  await assertFails(clientDb.collection("staff_salaries").doc("sal_rahul").get());
  await assertFails(guestDb.collection("staff_salaries").get());

  // Admin archives to recycle_bin, deletes, and restores
  await assertSucceeds(
    adminDb.collection("recycle_bin").doc("bin_sal_1").set({
      entityType: "staff_salary",
      originalCollection: "staff_salaries",
      originalDocId: "sal_rahul",
      displayTitle: "Rahul Sen",
      displaySubtitle: "UAN: 101234567890",
      payloadJson: JSON.stringify({
        staffUid: STAFF_UID,
        staffName: "Rahul Sen",
        roleTitle: "Field Officer",
        department: "Debt Management",
        uanNumber: "101234567890",
        ipNumber: "3112345678",
        basicSalary: 18000,
        allowanceAmount: 12000,
        monthlySalary: 32000,
        epfPercent: 12.0,
        esiPercent: 3.25,
        pTaxAmount: 130.0,
        otherDeduction: 0,
        otherDeductionNote: "",
      }),
      deletedByUid: ADMIN_UID,
      deletedByEmail: ADMIN_EMAIL,
      deletedAtMs: 1763500000000,
      expiresAtMs: 1763500000000 + 60 * 24 * 60 * 60 * 1000,
      createdAt: ts(),
    })
  );
  await assertSucceeds(adminDb.collection("staff_salaries").doc("sal_rahul").delete());
  await assertSucceeds(
    adminDb.collection("staff_salaries").doc("sal_rahul").set({
      ...rahulSalary,
      monthlySalary: 32000,
    })
  );
  await assertSucceeds(adminDb.collection("recycle_bin").doc("bin_sal_1").delete());
});

test("Paid Holidays (Sundays & National Holidays): Admin manage/edit/delete/restore; Approved Staff read-only; others denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("staff_members").doc(STAFF_UID).set({
      uid: STAFF_UID,
      fullName: "Rahul Sen",
      email: "rahul.staff@gmail.com",
      phone: "9830011223",
      roleTitle: "Field Officer",
      department: "Debt Management",
      status: "approved",
      permissions: ["manage_tasks"],
      createdAt: ts(),
      updatedAt: ts(),
    });
  });

  const adminDb = adminContext().firestore();
  const staffDb = staffContext().firestore();
  const clientDb = clientContext().firestore();
  const guestDb = guestContext().firestore();
  const pendingOtherDb = otherContext().firestore();

  const holidayPayload = {
    dateKey: "2026-11-15",
    monthKey: "2026-11",
    title: "Birsa Munda Jayanti (National Holiday)",
    holidayType: "national_holiday",
    paidHours: 8.5,
    notes: "1 Paid Holiday = 1 Working Day / 8.5 Hours",
    createdByUid: ADMIN_UID,
    updatedByUid: ADMIN_UID,
    createdAt: ts(),
    updatedAt: ts(),
  };

  // Admin can create, read, list, update
  await assertSucceeds(adminDb.collection("paid_holidays").doc("hol_20261115").set(holidayPayload));
  await assertSucceeds(
    adminDb.collection("paid_holidays").doc("hol_20261115").update({
      title: "Public National Holiday",
      updatedByUid: ADMIN_UID,
      updatedAt: ts(),
    })
  );

  // Approved staff can read/list paid holidays (for salary slip calculation), but CANNOT create/edit/delete
  const staffHolidays = await assertSucceeds(staffDb.collection("paid_holidays").get());
  assert.equal(staffHolidays.size, 1);
  await assertFails(
    staffDb.collection("paid_holidays").doc("hol_staff_bad").set({
      ...holidayPayload,
      createdByUid: STAFF_UID,
      updatedByUid: STAFF_UID,
    })
  );
  await assertFails(
    staffDb.collection("paid_holidays").doc("hol_20261115").update({
      paidHours: 16,
      updatedByUid: STAFF_UID,
      updatedAt: ts(),
    })
  );
  await assertFails(staffDb.collection("paid_holidays").doc("hol_20261115").delete());

  // Unapproved, Client & Guest are denied
  await assertFails(pendingOtherDb.collection("paid_holidays").get());
  await assertFails(clientDb.collection("paid_holidays").get());
  await assertFails(guestDb.collection("paid_holidays").doc("hol_20261115").get());

  // Admin archive to recycle_bin, delete, and restore
  await assertSucceeds(
    adminDb.collection("recycle_bin").doc("bin_hol_1").set({
      entityType: "paid_holiday",
      originalCollection: "paid_holidays",
      originalDocId: "hol_20261115",
      displayTitle: "Public National Holiday",
      displaySubtitle: "2026-11-15 • 8.5 hrs",
      payloadJson: JSON.stringify({
        dateKey: "2026-11-15",
        monthKey: "2026-11",
        title: "Public National Holiday",
        holidayType: "national_holiday",
        paidHours: 8.5,
        notes: "Restored",
      }),
      deletedByUid: ADMIN_UID,
      deletedByEmail: ADMIN_EMAIL,
      deletedAtMs: 1763500000000,
      expiresAtMs: 1763500000000 + 60 * 24 * 60 * 60 * 1000,
      createdAt: ts(),
    })
  );
  await assertSucceeds(adminDb.collection("paid_holidays").doc("hol_20261115").delete());
  await assertSucceeds(
    adminDb.collection("paid_holidays").doc("hol_20261115").set({
      ...holidayPayload,
      title: "Public National Holiday",
    })
  );
  await assertSucceeds(adminDb.collection("recycle_bin").doc("bin_hol_1").delete());
});

test("Stock & Inventory Register: Staff edit/manage/delete/use & Admin edit/manage/delete/restore; unassigned or non-staff denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("staff_members").doc(STAFF_UID).set({
      uid: STAFF_UID,
      fullName: "Rahul Sen",
      email: "rahul.staff@gmail.com",
      phone: "9830011223",
      roleTitle: "Field Officer",
      department: "Facility Management",
      status: "approved",
      permissions: ["manage_tasks"],
      createdAt: ts(),
      updatedAt: ts(),
    });
  });

  const adminDb = adminContext().firestore();
  const staffDb = staffContext().firestore();
  const otherDb = otherContext().firestore();
  const clientDb = clientContext().firestore();
  const guestDb = guestContext().firestore();

  const stockPayload = {
    dateKey: "2026-11-22",
    monthKey: "2026-11",
    itemName: "LED Floodlight 50W",
    quantity: 12,
    initialQuantity: 12,
    usedQuantity: 0,
    price: 950,
    remarks: "Site lighting kit",
    assignedStaffUid: STAFF_UID,
    assignedStaffName: "Rahul Sen",
    lastUsedByUid: "",
    lastUsedByName: "",
    lastUsedAtMs: 0,
    createdByUid: ADMIN_UID,
    createdByName: "Super Service Admin",
    updatedByUid: ADMIN_UID,
    createdAt: ts(),
    updatedAt: ts(),
  };

  // Admin creates stock item; Client/Guest/Other denied all operations
  await assertSucceeds(adminDb.collection("stock_items").doc("stk_1").set(stockPayload));
  await assertFails(clientDb.collection("stock_items").get());
  await assertFails(guestDb.collection("stock_items").doc("stk_1").get());
  await assertFails(otherDb.collection("stock_items").get());

  // Assigned approved staff can read, edit/manage, use item (reducing quantity), and log usage
  await assertSucceeds(staffDb.collection("stock_items").get());
  await assertSucceeds(
    staffDb.collection("stock_items").doc("stk_1").update({
      quantity: 9,
      usedQuantity: 3,
      lastUsedByUid: STAFF_UID,
      lastUsedByName: "Rahul Sen",
      lastUsedAtMs: 1763850000000,
      updatedByUid: STAFF_UID,
      updatedAt: ts(),
    })
  );
  await assertSucceeds(
    staffDb.collection("stock_usages").doc("use_1").set({
      stockItemId: "stk_1",
      itemName: "LED Floodlight 50W",
      dateKey: "2026-11-22",
      monthKey: "2026-11",
      usedQuantity: 3,
      remainingAfter: 9,
      unitPrice: 950,
      totalValue: 2850,
      taskId: "task_1",
      taskTitle: "Salt Lake Sector V Gate Lighting",
      remarks: "Installed 3 units",
      usedByUid: STAFF_UID,
      usedByName: "Rahul Sen",
      createdAt: ts(),
    })
  );

  // Staff can create their own stock entry and edit remarks/price
  await assertSucceeds(
    staffDb.collection("stock_items").doc("stk_2").set({
      ...stockPayload,
      itemName: "PVC Conduit Pipe",
      assignedStaffUid: "",
      assignedStaffName: "",
      createdByUid: STAFF_UID,
      createdByName: "Rahul Sen",
      updatedByUid: STAFF_UID,
    })
  );

  // Staff can archive stock item to recycle_bin and delete it from stock_items, but CANNOT read/restore recycle_bin
  await assertSucceeds(
    staffDb.collection("recycle_bin").doc("bin_stk_2").set({
      entityType: "stock_item",
      originalCollection: "stock_items",
      originalDocId: "stk_2",
      displayTitle: "PVC Conduit Pipe",
      displaySubtitle: "2026-11-22 • Qty: 12",
      payloadJson: JSON.stringify({
        dateKey: "2026-11-22",
        monthKey: "2026-11",
        itemName: "PVC Conduit Pipe",
        quantity: 12,
        initialQuantity: 12,
        usedQuantity: 0,
        price: 950,
        remarks: "Site lighting kit",
        assignedStaffUid: "",
        assignedStaffName: "",
        lastUsedByUid: "",
        lastUsedByName: "",
        lastUsedAtMs: 0,
        createdByName: "Rahul Sen",
      }),
      deletedByUid: STAFF_UID,
      deletedByEmail: "rahul.staff@gmail.com",
      deletedAtMs: 1763850000000,
      expiresAtMs: 1763850000000 + 60 * 24 * 60 * 60 * 1000,
      createdAt: ts(),
    })
  );
  await assertSucceeds(staffDb.collection("stock_items").doc("stk_2").delete());
  await assertFails(staffDb.collection("recycle_bin").get());
  await assertFails(staffDb.collection("recycle_bin").doc("bin_stk_2").delete());
  await assertFails(staffDb.collection("stock_usages").doc("use_1").delete());

  // Admin can restore the staff-deleted stock item from recycle_bin and remove usage logs
  await assertSucceeds(
    adminDb.collection("stock_items").doc("stk_2").set({
      ...stockPayload,
      itemName: "PVC Conduit Pipe",
      assignedStaffUid: "",
      assignedStaffName: "",
      createdByUid: ADMIN_UID,
      createdByName: "Rahul Sen",
      updatedByUid: ADMIN_UID,
    })
  );
  await assertSucceeds(adminDb.collection("recycle_bin").doc("bin_stk_2").delete());
  await assertSucceeds(adminDb.collection("stock_usages").doc("use_1").delete());
});

test("Approved Staff can create task assigned to another Staff member + notify + assignee completes it", async () => {
  const SECOND_STAFF_UID = "staff_priya";
  const secondStaffDb = testEnv.authenticatedContext(SECOND_STAFF_UID, {
    email: "priya.staff@gmail.com",
    email_verified: true,
  }).firestore();
  const staffDb = staffContext().firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("staff_members").doc(STAFF_UID).set({
      uid: STAFF_UID,
      fullName: "Rahul Sen",
      email: "rahul.staff@gmail.com",
      phone: "9830011223",
      roleTitle: "Field Officer",
      department: "Debt Management",
      status: "approved",
      permissions: ["manage_tasks"],
      createdAt: ts(),
      updatedAt: ts(),
    });
    await ctx.firestore().collection("staff_members").doc(SECOND_STAFF_UID).set({
      uid: SECOND_STAFF_UID,
      fullName: "Priya Das",
      email: "priya.staff@gmail.com",
      phone: "9830044556",
      roleTitle: "Facility Lead",
      department: "Facility Management",
      status: "approved",
      permissions: ["manage_tasks"],
      createdAt: ts(),
      updatedAt: ts(),
    });
  });

  // Staff #1 (Rahul) creates task assigned to Staff #2 (Priya)
  await assertSucceeds(
    staffDb.collection("tasks").doc("task_s2s_1").set({
      title: "Inspect Sector V Generator",
      description: "Check diesel reserve and starter battery",
      category: "facility",
      priority: "high",
      dueDate: "2026-11-26",
      dueTime: "11:00 AM",
      assignedStaffUid: SECOND_STAFF_UID,
      assignedStaffName: "Priya Das",
      createdByUid: STAFF_UID,
      relatedBookingId: "",
      status: "todo",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Staff #1 notifies Staff #2 and logs follow-up
  await assertSucceeds(
    staffDb.collection("notifications").doc("notif_s2s_1").set({
      recipientUid: SECOND_STAFF_UID,
      title: "New Task Assigned: Inspect Sector V Generator",
      body: "Due 2026-11-26 at 11:00 AM (HIGH priority).",
      type: "task_alert",
      isRead: false,
      relatedId: "task_s2s_1",
      createdByUid: STAFF_UID,
      createdAt: ts(),
    })
  );
  await assertSucceeds(
    staffDb.collection("task_follow_ups").doc("task_s2s_1").set({
      taskId: "task_s2s_1",
      taskTitle: "Inspect Sector V Generator",
      followUpDate: "2026-11-26",
      nextFollowUpDate: "2026-11-26",
      status: "pending",
      remarks: "Auto-synced from task",
      staffUid: SECOND_STAFF_UID,
      staffName: "Priya Das",
      contactPhone: "9830044556",
      createdByUid: STAFF_UID,
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Creator (Staff #1) cannot mark Staff #2's assigned task completed
  await assertFails(
    staffDb.collection("tasks").doc("task_s2s_1").update({
      status: "completed",
      updatedAt: ts(),
    })
  );

  // Assignee (Staff #2) CAN start and mark task completed
  await assertSucceeds(
    secondStaffDb.collection("tasks").doc("task_s2s_1").update({
      status: "in_progress",
      updatedAt: ts(),
    })
  );
  await assertSucceeds(
    secondStaffDb.collection("tasks").doc("task_s2s_1").update({
      status: "completed",
      updatedAt: ts(),
    })
  );
});

test("Admin can edit staff worked hours (checkInTimeMs, checkOutTimeMs, audit fields); Staff cannot tamper with worked hours", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("staff_members").doc(STAFF_UID).set({
      uid: STAFF_UID,
      fullName: "Rahul Sen",
      email: "rahul.staff@gmail.com",
      phone: "9830011223",
      roleTitle: "Field Officer",
      department: "Debt Management",
      status: "approved",
      permissions: [],
      createdAt: ts(),
      updatedAt: ts(),
    });
  });

  const adminDb = adminContext().firestore();
  const staffDb = staffContext().firestore();
  const inMs = 1762950000000;
  const outMs = inMs + 5 * 3600000;

  // Staff cannot forge hoursAdjustedByAdmin on create
  await assertFails(
    staffDb.collection("attendance_logs").doc("att_forged").set({
      staffUid: STAFF_UID,
      staffName: "Rahul Sen",
      roleTitle: "Field Officer",
      dateKey: "2026-11-12",
      monthKey: "2026-11",
      checkInTimeMs: inMs,
      checkInLat: 22.5726,
      checkInLng: 88.3639,
      checkInAddress: "Kolkata",
      status: "checked_in",
      workSummary: "",
      hoursAdjustedByAdmin: true,
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Staff logs check-in & check-out (5 hours)
  await assertSucceeds(
    staffDb.collection("attendance_logs").doc("att_hours_1").set({
      staffUid: STAFF_UID,
      staffName: "Rahul Sen",
      roleTitle: "Field Officer",
      dateKey: "2026-11-12",
      monthKey: "2026-11",
      checkInTimeMs: inMs,
      checkInLat: 22.5726,
      checkInLng: 88.3639,
      checkInAddress: "Salt Lake Sector V",
      status: "checked_in",
      workSummary: "Morning beat",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );
  await assertSucceeds(
    staffDb.collection("attendance_logs").doc("att_hours_1").update({
      checkOutTimeMs: outMs,
      checkOutLat: 22.574,
      checkOutLng: 88.365,
      checkOutAddress: "Park Street",
      status: "checked_out",
      workSummary: "Morning + Afternoon visits",
      updatedAt: ts(),
    })
  );

  // Staff CANNOT modify checkInTimeMs, checked-out checkOutTimeMs, or hoursAdjustedByAdmin
  await assertFails(
    staffDb.collection("attendance_logs").doc("att_hours_1").update({
      checkOutTimeMs: inMs + 10 * 3600000,
      updatedAt: ts(),
    })
  );
  await assertFails(
    staffDb.collection("attendance_logs").doc("att_hours_1").update({
      checkInTimeMs: inMs - 3600000,
      updatedAt: ts(),
    })
  );
  await assertFails(
    staffDb.collection("attendance_logs").doc("att_hours_1").update({
      hoursAdjustedByAdmin: true,
      hoursAdjustedNote: "Self edited",
      updatedAt: ts(),
    })
  );

  // Admin CAN edit worked hours cleanly (e.g., to 8.5 hours) with audit metadata
  await assertSucceeds(
    adminDb.collection("attendance_logs").doc("att_hours_1").update({
      checkInTimeMs: inMs,
      checkOutTimeMs: inMs + Math.round(8.5 * 3600000),
      status: "checked_out",
      checkOutAddress: "Park Street",
      hoursAdjustedByAdmin: true,
      hoursAdjustedNote: "Corrected missed afternoon punch",
      hoursAdjustedByName: "Super Service Admin",
      hoursAdjustedAtMs: Date.now(),
      updatedAt: ts(),
    })
  );

  // Admin invalid worked hours (checkOutTimeMs < checkInTimeMs) rejected
  await assertFails(
    adminDb.collection("attendance_logs").doc("att_hours_1").update({
      checkInTimeMs: inMs,
      checkOutTimeMs: inMs - 1000,
      updatedAt: ts(),
    })
  );
});

test("Attendance logs support internet_verified check-in and check-out time sources", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("staff_members").doc(STAFF_UID).set({
      uid: STAFF_UID,
      fullName: "Rahul Sen",
      email: "rahul.staff@gmail.com",
      phone: "9830011223",
      roleTitle: "Field Officer",
      department: "Debt Management",
      status: "approved",
      permissions: [],
      createdAt: ts(),
      updatedAt: ts(),
    });
  });

  const staffDb = staffContext().firestore();
  const inMs = 1763030000000;

  await assertSucceeds(
    staffDb.collection("attendance_logs").doc("att_inet_1").set({
      staffUid: STAFF_UID,
      staffName: "Rahul Sen",
      roleTitle: "Field Officer",
      dateKey: "2026-11-13",
      monthKey: "2026-11",
      checkInTimeMs: inMs,
      checkInLat: 22.5726,
      checkInLng: 88.3639,
      checkInAddress: "Salt Lake Sector V, Kolkata",
      status: "checked_in",
      workSummary: "Internet IST check-in",
      checkInTimeSource: "internet_verified",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Invalid time source value rejected
  await assertFails(
    staffDb.collection("attendance_logs").doc("att_inet_1").update({
      checkOutTimeMs: inMs + 8.5 * 3600000,
      checkOutLat: 22.5726,
      checkOutLng: 88.3639,
      checkOutAddress: "Park Street, Kolkata",
      status: "checked_out",
      workSummary: "Shift complete",
      checkOutTimeSource: "offline_clock_hack",
      updatedAt: ts(),
    })
  );

  await assertSucceeds(
    staffDb.collection("attendance_logs").doc("att_inet_1").update({
      checkOutTimeMs: inMs + Math.round(8.5 * 3600000),
      checkOutLat: 22.5726,
      checkOutLng: 88.3639,
      checkOutAddress: "Park Street, Kolkata",
      status: "checked_out",
      workSummary: "Shift complete",
      checkOutTimeSource: "internet_verified",
      updatedAt: ts(),
    })
  );
});

test("Contracts collection is strictly Admin-only (CRUD + Recycle Bin archive/restore) with validation and zero Staff/Client/Guest access", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("staff_members").doc(STAFF_UID).set({
      uid: STAFF_UID,
      fullName: "Rahul Sen",
      email: "rahul.staff@gmail.com",
      phone: "9830011223",
      roleTitle: "Field Officer",
      department: "Debt Management",
      status: "approved",
      permissions: [],
      createdAt: ts(),
      updatedAt: ts(),
    });
  });

  const adminDb = adminContext().firestore();
  const staffDb = staffContext().firestore();
  const clientDb = clientContext().firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  const validContract = {
    contractNumber: "SS-CON-2026-01",
    title: "Annual Facility & Debt Retainer",
    serviceScope: "both",
    description: "Housekeeping, security & invoice recovery AMC",
    status: "active",
    linkedClientUid: "client_doc_1",
    buyerName: "Bengal Tech Park Pvt Ltd",
    buyerContactPerson: "Sujoy Dutta",
    buyerPhone: "9830099111",
    buyerEmail: "accounts@bengaltech.in",
    buyerGstin: "19AAACB1234F1Z5",
    buyerAddress: "Sector V, Salt Lake, Kolkata",
    startDate: "2026-01-01",
    endDate: "2026-12-31",
    reminderDaysBefore: 30,
    reminderEnabled: true,
    lastReminderSentDateKey: "",
    contractValueInr: 1200000,
    billingCycle: "monthly",
    securityDepositInr: 100000,
    billingNotes: "Monthly GST invoice on 1st of month",
    linkedInvoiceIds: ["inv_1", "inv_2"],
    createdByUid: ADMIN_UID,
    updatedByUid: ADMIN_UID,
    createdAt: ts(),
    updatedAt: ts(),
  };

  // Admin can create, read, list, update, and send contract_expiry alert
  await assertSucceeds(adminDb.collection("contracts").doc("contract_1").set(validContract));
  await assertSucceeds(adminDb.collection("contracts").doc("contract_1").get());
  await assertSucceeds(adminDb.collection("contracts").get());

  await assertSucceeds(
    adminDb.collection("contracts").doc("contract_1").update({
      lastReminderSentDateKey: "2026-11-30",
      contractValueInr: 1350000,
      updatedAt: ts(),
    })
  );

  await assertSucceeds(
    adminDb.collection("notifications").doc("notif_contract_1").set({
      recipientUid: ADMIN_UID,
      title: "Contract Expiring Within 1 Month: Bengal Tech Park Pvt Ltd",
      body: "Contract SS-CON-2026-01 ends on 2026-12-31.",
      type: "contract_expiry",
      isRead: false,
      relatedId: "contract_1",
      createdByUid: ADMIN_UID,
      createdAt: ts(),
    })
  );

  // Invalid date ordering (endDate < startDate) rejected even for Admin
  await assertFails(
    adminDb.collection("contracts").doc("contract_bad_dates").set({
      ...validContract,
      startDate: "2026-12-31",
      endDate: "2026-01-01",
    })
  );

  // Staff, Client, and Unauthenticated users have ZERO access to contracts
  await assertFails(staffDb.collection("contracts").doc("contract_1").get());
  await assertFails(staffDb.collection("contracts").get());
  await assertFails(staffDb.collection("contracts").doc("contract_s").set(validContract));
  await assertFails(clientDb.collection("contracts").doc("contract_1").get());
  await assertFails(clientDb.collection("contracts").get());
  await assertFails(unauthDb.collection("contracts").doc("contract_1").get());

  // Admin archives to recycle_bin, deletes original, then restores contract back
  await assertSucceeds(
    adminDb.collection("recycle_bin").doc("bin_contract_1").set({
      entityType: "contract",
      originalCollection: "contracts",
      originalDocId: "contract_1",
      displayTitle: "SS-CON-2026-01 • Bengal Tech Park Pvt Ltd",
      displaySubtitle: "Annual Facility & Debt Retainer",
      payloadJson: JSON.stringify({ contractNumber: "SS-CON-2026-01" }),
      deletedByUid: ADMIN_UID,
      deletedByEmail: "superservice.kolkata@gmail.com",
      deletedAtMs: 1763500000000,
      expiresAtMs: 1763500000000 + 60 * 24 * 3600 * 1000,
      createdAt: ts(),
    })
  );
  await assertSucceeds(adminDb.collection("contracts").doc("contract_1").delete());
  await assertSucceeds(adminDb.collection("contracts").doc("contract_1").set(validContract));
});

test("Attendance check-in/out rejects legacy system_auto and auto_checkout while restricting attendance_alert to Admin only (for both Staff and Admin check-in/out)", async () => {
  const SECOND_STAFF_UID = "staff_priya";
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("staff_members").doc(STAFF_UID).set({
      uid: STAFF_UID,
      fullName: "Rahul Sen",
      email: "rahul.staff@gmail.com",
      phone: "9830011223",
      roleTitle: "Field Officer",
      department: "Debt Management",
      status: "approved",
      permissions: [],
      createdAt: ts(),
      updatedAt: ts(),
    });
    await ctx.firestore().collection("staff_members").doc(SECOND_STAFF_UID).set({
      uid: SECOND_STAFF_UID,
      fullName: "Priya Das",
      email: "priya.staff@gmail.com",
      phone: "9830044556",
      roleTitle: "Facility Supervisor",
      department: "Facility Management",
      status: "approved",
      permissions: [],
      createdAt: ts(),
      updatedAt: ts(),
    });
    await ctx.firestore().collection("work_contacts").doc(ADMIN_UID).set({
      uid: ADMIN_UID,
      displayName: "Super Service Admin",
      email: "superservice.kolkata@gmail.com",
      phone: "6290242480",
      role: "admin",
      roleTitle: "System Admin",
      department: "Administration",
      updatedAt: ts(),
    });
    await ctx.firestore().collection("work_contacts").doc(SECOND_STAFF_UID).set({
      uid: SECOND_STAFF_UID,
      displayName: "Priya Das",
      email: "priya.staff@gmail.com",
      phone: "9830044556",
      role: "staff",
      roleTitle: "Facility Supervisor",
      department: "Facility Management",
      updatedAt: ts(),
    });
  });

  const adminDb = adminContext().firestore();
  const staffDb = staffContext().firestore();
  const secondStaffDb = testEnv.authenticatedContext(SECOND_STAFF_UID, {
    email: "priya.staff@gmail.com",
    email_verified: true,
  }).firestore();
  const clientDb = clientContext().firestore();
  const inMs = 1763030000000;

  // Approved staff can list work_contacts to resolve Admin UID; Guest User cannot read staff contacts
  await assertSucceeds(staffDb.collection("work_contacts").get());
  await assertFails(clientDb.collection("work_contacts").doc(SECOND_STAFF_UID).get());

  // Staff checks in with internet_verified IST
  await assertSucceeds(
    staffDb.collection("attendance_logs").doc("att_alert_1").set({
      staffUid: STAFF_UID,
      staffName: "Rahul Sen",
      roleTitle: "Field Officer",
      dateKey: "2026-11-13",
      monthKey: "2026-11",
      checkInTimeMs: inMs,
      checkInLat: 22.5726,
      checkInLng: 88.3639,
      checkInAddress: "Salt Lake Sector V, Kolkata",
      status: "checked_in",
      workSummary: "Field beat start",
      checkInTimeSource: "internet_verified",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Legacy system_auto check-out timeSource is strictly rejected
  await assertFails(
    staffDb.collection("attendance_logs").doc("att_alert_1").update({
      checkOutTimeMs: inMs + 12 * 3600000,
      checkOutAddress: "Auto Check-Out (12h Limit)",
      status: "checked_out",
      workSummary: "Auto closed",
      checkOutTimeSource: "system_auto",
      updatedAt: ts(),
    })
  );

  // Legacy auto_checkout notification type is strictly rejected
  await assertFails(
    staffDb.collection("notifications").doc("notif_auto_legacy").set({
      recipientUid: STAFF_UID,
      title: "Auto Check-Out Completed",
      body: "Legacy auto checkout alert",
      type: "auto_checkout",
      isRead: false,
      relatedId: "att_alert_1",
      createdByUid: STAFF_UID,
      createdAt: ts(),
    })
  );

  // Staff check-in/out immediately notifies Admin ONLY
  await assertSucceeds(
    staffDb.collection("notifications").doc("notif_att_admin_from_staff").set({
      recipientUid: ADMIN_UID,
      title: "Attendance Checked In: Rahul Sen",
      body: "Rahul Sen Checked In at 02:43:20 PM IST (Lat: 22.57260, Lng: 88.36390) • Location: Salt Lake Sector V, Kolkata",
      type: "attendance_alert",
      isRead: false,
      relatedId: "att_alert_1",
      createdByUid: STAFF_UID,
      createdAt: ts(),
    })
  );

  // Admin check-in/out also notifies Admin ONLY
  await assertSucceeds(
    adminDb.collection("notifications").doc("notif_att_admin_from_admin").set({
      recipientUid: ADMIN_UID,
      title: "Attendance Checked In: Super Service Admin",
      body: "Super Service Admin Checked In at 02:45:00 PM IST (Lat: 22.57260, Lng: 88.36390) • Location: Kolkata HQ",
      type: "attendance_alert",
      isRead: false,
      relatedId: "att_admin_1",
      createdByUid: ADMIN_UID,
      createdAt: ts(),
    })
  );

  // Neither Staff nor Admin can send attendance_alert to other Staff, self-staff, or Guest
  await assertFails(
    staffDb.collection("notifications").doc("notif_att_staff2_denied").set({
      recipientUid: SECOND_STAFF_UID,
      title: "Attendance Checked In: Rahul Sen",
      body: "Should fail for non-admin recipient",
      type: "attendance_alert",
      isRead: false,
      relatedId: "att_alert_1",
      createdByUid: STAFF_UID,
      createdAt: ts(),
    })
  );
  await assertFails(
    staffDb.collection("notifications").doc("notif_att_self_denied").set({
      recipientUid: STAFF_UID,
      title: "Attendance Checked In: Rahul Sen",
      body: "Should fail for self non-admin recipient",
      type: "attendance_alert",
      isRead: false,
      relatedId: "att_alert_1",
      createdByUid: STAFF_UID,
      createdAt: ts(),
    })
  );
  await assertFails(
    adminDb.collection("notifications").doc("notif_att_admin_to_staff_denied").set({
      recipientUid: SECOND_STAFF_UID,
      title: "Attendance Checked In: Super Service Admin",
      body: "Admin attendance must not notify staff",
      type: "attendance_alert",
      isRead: false,
      relatedId: "att_admin_1",
      createdByUid: ADMIN_UID,
      createdAt: ts(),
    })
  );

  // Admin reads Admin attendance_alert notifications; Staff and Guest User cannot
  await assertSucceeds(adminDb.collection("notifications").doc("notif_att_admin_from_staff").get());
  await assertSucceeds(adminDb.collection("notifications").doc("notif_att_admin_from_admin").get());
  await assertFails(secondStaffDb.collection("notifications").doc("notif_att_admin_from_staff").get());
  await assertFails(clientDb.collection("notifications").doc("notif_att_admin_from_staff").get());

  // Guest User cannot forge an attendance_alert notification to Admin
  await assertFails(
    clientDb.collection("notifications").doc("notif_att_forged").set({
      recipientUid: ADMIN_UID,
      title: "Attendance Checked In: Fake",
      body: "Spoofed check-in",
      type: "attendance_alert",
      isRead: false,
      relatedId: "att_alert_1",
      createdByUid: CLIENT_UID,
      createdAt: ts(),
    })
  );
});





