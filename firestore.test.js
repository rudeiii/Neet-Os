const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_001";
const ADMIN_EMAIL = "siddharth15raj@gmail.com";
const STUDENT_A = "student_a_123";
const STUDENT_B = "student_b_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 2000) {
  return new Date(Date.now() - msAgo);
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

// --- 1. AUTHENTICATION & ADMIN ESCALATION ---

test("Unauthenticated users cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("officialSyllabi").where("publicationStatus", "==", "PUBLISHED").get());
  await assertFails(db.collection("sharedResources").where("publicationStatus", "==", "PUBLISHED").get());
  await assertFails(db.collection("users").doc(STUDENT_A).get());
});

test("Students cannot grant themselves admin privileges or spoof unverified admin email", async () => {
  const studentDb = testEnv.authenticatedContext(STUDENT_A, {
    email: "student@example.com",
    email_verified: true,
  }).firestore();

  await assertFails(
    studentDb.collection("admins").doc(STUDENT_A).set({
      email: "student@example.com",
      grantedAt: pastDate(),
    })
  );

  // Email spoofing test: matching email but email_verified == false MUST fail
  const spoofedAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();

  await assertFails(
    spoofedAdminDb.collection("officialSyllabi").doc("syl_spoof").set({
      title: "Spoofed Syllabus",
      academicYear: "2026-27",
      version: "v1.0",
      publicationStatus: "PUBLISHED",
      chapters: [],
      createdBy: "spoof_uid",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

// --- 2. OFFICIAL SYLLABUS REPOSITORY ---

test("Admin can create, update, and publish official syllabus; students read published only and cannot write", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  const studentDb = testEnv.authenticatedContext(STUDENT_A, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();

  // Admin creates DRAFT syllabus
  await assertSucceeds(
    adminDb.collection("officialSyllabi").doc("neet_2027_v1").set({
      title: "NEET UG 2027 Official Syllabus",
      academicYear: "2026-27",
      version: "v1.0",
      publicationStatus: "DRAFT",
      sourceDocumentName: "nmc_neet_2027.pdf",
      chapters: [{ id: "phy_1", subject: "Physics", chapterName: "Laws of Motion" }],
      createdBy: ADMIN_UID,
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );

  // Student CANNOT read DRAFT syllabus
  await assertFails(studentDb.collection("officialSyllabi").doc("neet_2027_v1").get());
  await assertFails(studentDb.collection("officialSyllabi").get());

  // Admin publishes syllabus
  await assertSucceeds(
    adminDb.collection("officialSyllabi").doc("neet_2027_v1").update({
      publicationStatus: "PUBLISHED",
      publishedAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Student CAN read published syllabus & list with PUBLISHED filter
  await assertSucceeds(studentDb.collection("officialSyllabi").doc("neet_2027_v1").get());
  await assertSucceeds(
    studentDb.collection("officialSyllabi").where("publicationStatus", "==", "PUBLISHED").get()
  );

  // Student CANNOT modify or delete official syllabus
  await assertFails(
    studentDb.collection("officialSyllabi").doc("neet_2027_v1").update({
      title: "Hacked Syllabus",
      updatedAt: pastDate(),
    })
  );
  await assertFails(studentDb.collection("officialSyllabi").doc("neet_2027_v1").delete());
});

// --- 3. SHARED STUDY RESOURCES & CHUNKS (SEPARATE REPOSITORY) ---

test("Admin manages shared resources & chunks; students read published only and cannot write", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  const studentDb = testEnv.authenticatedContext(STUDENT_A, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    adminDb.collection("sharedResources").doc("res_bio_01").set({
      title: "NCERT Biology Cell Unit Notes",
      description: "Detailed cell structure and division notes",
      subject: "Biology",
      chapter: "Cell: The Unit of Life",
      topic: "Organelles",
      resourceType: "STUDY_NOTES",
      academicYear: "2026-27",
      originalFileName: "cell_notes.pdf",
      fileSize: 245000,
      fileType: "application/pdf",
      version: "1.0",
      adminId: ADMIN_UID,
      publicationStatus: "DRAFT",
      processingStatus: "COMPLETED",
      contentHash: "a1b2c3d4e5f60718",
      extractedTextStatus: "LOCAL_TEXT",
      pageCount: 12,
      chunkCount: 1,
      downloadAllowed: true,
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );

  await assertSucceeds(
    adminDb.collection("resourceChunks").doc("chunk_bio_01_0").set({
      resourceId: "res_bio_01",
      resourceTitle: "NCERT Biology Cell Unit Notes",
      subject: "Biology",
      chapter: "Cell: The Unit of Life",
      topic: "Organelles",
      pageNumber: 1,
      chunkIndex: 0,
      content: "Mitochondria are powerhouses of the cell producing ATP.",
      publicationStatus: "DRAFT",
      createdAt: pastDate(4000),
    })
  );

  // Student blocked from DRAFT resource and chunk
  await assertFails(studentDb.collection("sharedResources").doc("res_bio_01").get());
  await assertFails(studentDb.collection("resourceChunks").doc("chunk_bio_01_0").get());

  // Publish both
  await assertSucceeds(
    adminDb.collection("sharedResources").doc("res_bio_01").update({
      publicationStatus: "PUBLISHED",
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    adminDb.collection("resourceChunks").doc("chunk_bio_01_0").update({
      publicationStatus: "PUBLISHED",
    })
  );

  // Student reads published resource and queries published chunks
  await assertSucceeds(
    studentDb.collection("sharedResources").where("publicationStatus", "==", "PUBLISHED").get()
  );
  await assertSucceeds(
    studentDb
      .collection("resourceChunks")
      .where("publicationStatus", "==", "PUBLISHED")
      .where("resourceId", "==", "res_bio_01")
      .get()
  );

  // Student cannot publish, modify, or delete resources
  await assertFails(
    studentDb.collection("sharedResources").doc("res_bio_01").update({
      title: "Tampered",
      updatedAt: pastDate(),
    })
  );
  await assertFails(studentDb.collection("sharedResources").doc("res_bio_01").delete());
});

// --- 4. STUDENT PROFILE & CROSS-STUDENT ISOLATION ---

test("Student owns private profile & subcollections; cannot access another student's data or inject ghost fields", async () => {
  const aliceDb = testEnv.authenticatedContext(STUDENT_A).firestore();
  const bobDb = testEnv.authenticatedContext(STUDENT_B).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  const created = pastDate(8000);

  // Alice creates valid profile
  await assertSucceeds(
    aliceDb.collection("users").doc(STUDENT_A).set({
      userId: STUDENT_A,
      displayName: "Aarav Sharma",
      email: "aarav@example.com",
      targetExamDate: "2027-05-02",
      dailyStudyHours: 8,
      sleepTime: "23:00",
      wakeUpTime: "06:00",
      coachingHours: 4,
      breakMinutes: 15,
      preferredSubject: "Biology",
      selectedSyllabusType: "OFFICIAL",
      accountStatus: "ACTIVE",
      onboardingCompleted: true,
      totalStudyMinutes: 0,
      completedChaptersCount: 0,
      totalTestsTaken: 0,
      averageAccuracy: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Shadow update test: Ghost field rejected
  await assertFails(
    aliceDb.collection("users").doc(STUDENT_A).update({
      isAdmin: true,
      updatedAt: pastDate(1000),
    })
  );

  // Alice cannot alter her own accountStatus
  await assertFails(
    aliceDb.collection("users").doc(STUDENT_A).update({
      accountStatus: "SUSPENDED",
      updatedAt: pastDate(1000),
    })
  );

  // Admin CAN read student profile and suspend/activate account
  await assertSucceeds(adminDb.collection("users").doc(STUDENT_A).get());
  await assertSucceeds(adminDb.collection("users").get());
  await assertSucceeds(
    adminDb.collection("users").doc(STUDENT_A).update({
      accountStatus: "SUSPENDED",
      updatedAt: pastDate(1000),
    })
  );

  // Bob CANNOT read or write Alice's profile
  await assertFails(bobDb.collection("users").doc(STUDENT_A).get());
  await assertFails(
    bobDb.collection("users").doc(STUDENT_A).update({
      displayName: "Hijacked",
      updatedAt: pastDate(),
    })
  );

  // Alice creates private schedule, practice attempt, test attempt, and session
  await assertSucceeds(
    aliceDb.collection("users").doc(STUDENT_A).collection("schedules").doc("sched_daily_1").set({
      userId: STUDENT_A,
      mode: "DAILY",
      title: "Today's NEET Plan",
      summary: "Focus on Mechanics and Cell Biology",
      syllabusId: "neet_2027_v1",
      syllabusVersion: "v1.0",
      items: [{ id: "t1", subject: "Physics", completed: false }],
      milestones: [],
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(STUDENT_A).collection("studySessions").doc("sess_1").set({
      userId: STUDENT_A,
      mode: "POMODORO",
      subject: "Physics",
      chapter: "Laws of Motion",
      durationMinutes: 25,
      dayKey: "2026-12-14",
      createdAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(STUDENT_A).collection("testAttempts").doc("test_1").set({
      userId: STUDENT_A,
      testType: "CHAPTER",
      title: "Laws of Motion Test",
      subject: "Physics",
      chapter: "Laws of Motion",
      totalQuestions: 10,
      correctCount: 8,
      incorrectCount: 1,
      unattemptedCount: 1,
      marksObtained: 31,
      maxMarks: 40,
      positiveMarks: 4,
      negativeMarks: 1,
      accuracyPercent: 88.9,
      durationSeconds: 600,
      configuredMinutes: 15,
      subjectBreakdown: { Physics: 31 },
      weakTopics: ["Friction"],
      createdAt: created,
    })
  );

  // Bob CANNOT read or write any of Alice's subcollections
  await assertFails(bobDb.collection("users").doc(STUDENT_A).collection("schedules").get());
  await assertFails(bobDb.collection("users").doc(STUDENT_A).collection("studySessions").get());
  await assertFails(bobDb.collection("users").doc(STUDENT_A).collection("testAttempts").get());
});

// --- 5. AI USAGE TELEMETRY ---

test("Students can log own AI usage; only admins can view all students' AI usage logs", async () => {
  const aliceDb = testEnv.authenticatedContext(STUDENT_A).firestore();
  const bobDb = testEnv.authenticatedContext(STUDENT_B).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    aliceDb.collection("aiUsageLogs").doc("log_1").set({
      userId: STUDENT_A,
      studentName: "Aarav Sharma",
      feature: "DAILY_SCHEDULE",
      modelId: "gemini-4-hydrogen",
      estimatedInputTokens: 450,
      estimatedOutputTokens: 900,
      latencyMs: 3200,
      status: "SUCCESS",
      dayKey: "2026-12-14",
      createdAt: pastDate(),
    })
  );

  // Alice cannot spoof Bob's userId
  await assertFails(
    aliceDb.collection("aiUsageLogs").doc("log_spoof").set({
      userId: STUDENT_B,
      studentName: "Bob",
      feature: "DAILY_SCHEDULE",
      modelId: "gemini-4-hydrogen",
      estimatedInputTokens: 100,
      estimatedOutputTokens: 100,
      latencyMs: 1000,
      status: "SUCCESS",
      dayKey: "2026-12-14",
      createdAt: pastDate(),
    })
  );

  // Bob cannot read Alice's logs or list all logs
  await assertFails(bobDb.collection("aiUsageLogs").doc("log_1").get());
  await assertFails(bobDb.collection("aiUsageLogs").get());

  // Admin can list all AI usage logs
  await assertSucceeds(adminDb.collection("aiUsageLogs").get());
});

// --- 6. CUSTOM CLAIM & SERVER-SIDE UID ALLOWLIST ADMIN AUTHORIZATION ---

test("Firebase custom claim admin=true and server-side /admins/{uid} allowlist grant admin access without bootstrap email", async () => {
  const claimAdminUid = "claim_admin_777";
  const allowlistAdminUid = "allowlist_admin_888";

  // Seed server-side UID allowlist entry directly (client writes to /admins are forbidden)
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("admins").doc(allowlistAdminUid).set({
      role: "ADMIN",
      grantedAt: pastDate(5000),
    });
  });

  // 1) Custom claim { admin: true } works regardless of email
  const claimAdminDb = testEnv.authenticatedContext(claimAdminUid, {
    email: "other-admin@example.com",
    email_verified: true,
    admin: true,
  }).firestore();

  await assertSucceeds(
    claimAdminDb.collection("officialSyllabi").doc("syl_claim_1").set({
      title: "NEET UG Custom Claim Syllabus",
      academicYear: "2026-27",
      version: "v2.0",
      publicationStatus: "PUBLISHED",
      chapters: [{ id: "bio_1", subject: "Biology", chapterName: "Genetics" }],
      createdBy: claimAdminUid,
      publishedAt: pastDate(1000),
      createdAt: pastDate(2000),
      updatedAt: pastDate(1000),
    })
  );

  // 2) Server-side /admins/{uid} allowlist works regardless of email or custom claim
  const allowlistAdminDb = testEnv.authenticatedContext(allowlistAdminUid, {
    email: "allowlist-admin@example.com",
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    allowlistAdminDb.collection("announcements").doc("ann_allow_1").set({
      title: "Mock Test Schedule Updated",
      message: "Full NEET Biology and Physics revision starts Monday.",
      priority: "URGENT",
      publicationStatus: "PUBLISHED",
      adminId: allowlistAdminUid,
      createdAt: pastDate(2000),
      updatedAt: pastDate(1000),
    })
  );

  // 3) Regular student cannot spoof admin: false or write announcements
  const fakeClaimStudentDb = testEnv.authenticatedContext(STUDENT_A, {
    email: "student@example.com",
    email_verified: true,
    admin: false,
  }).firestore();

  await assertFails(
    fakeClaimStudentDb.collection("announcements").doc("ann_spoof").set({
      title: "Fake Notice",
      message: "Unauthorized announcement attempt.",
      priority: "NORMAL",
      publicationStatus: "PUBLISHED",
      adminId: STUDENT_A,
      createdAt: pastDate(2000),
      updatedAt: pastDate(1000),
    })
  );
});

// --- 7. ANNOUNCEMENT PRIORITY SCHEMA VALIDATION ---

test("Announcements accept NORMAL, IMPORTANT, URGENT and reject invalid HIGH priority", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
    admin: true,
  }).firestore();
  const studentDb = testEnv.authenticatedContext(STUDENT_A).firestore();

  for (const priority of ["NORMAL", "IMPORTANT", "URGENT"]) {
    await assertSucceeds(
      adminDb.collection("announcements").doc(`ann_${priority}`).set({
        title: `Notice ${priority}`,
        message: "Official NEET exam preparation update.",
        priority,
        publicationStatus: "PUBLISHED",
        adminId: ADMIN_UID,
        createdAt: pastDate(2000),
        updatedAt: pastDate(1000),
      })
    );
  }

  // Invalid priority "HIGH" MUST be rejected by rules
  await assertFails(
    adminDb.collection("announcements").doc("ann_invalid_high").set({
      title: "Invalid Priority Notice",
      message: "Should fail schema validation.",
      priority: "HIGH",
      publicationStatus: "PUBLISHED",
      adminId: ADMIN_UID,
      createdAt: pastDate(2000),
      updatedAt: pastDate(1000),
    })
  );

  // Student can list PUBLISHED announcements
  await assertSucceeds(
    studentDb.collection("announcements").where("publicationStatus", "==", "PUBLISHED").get()
  );
});

// --- 8. AUTHENTICATED CONNECTION ROUND-TRIP & PROFILE SCHEMA VALIDATION ---

test("Authenticated student profile read/write/touch round-trip succeeds and invalid short fields are rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(STUDENT_A, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();

  const created = pastDate(5000);
  const profileRef = aliceDb.collection("users").doc(STUDENT_A);

  // Invalid short targetExamDate (<8 chars) MUST be rejected by rules
  await assertFails(
    profileRef.set({
      userId: STUDENT_A,
      displayName: "Alice",
      email: "alice@example.com",
      targetExamDate: "2027",
      dailyStudyHours: 8,
      sleepTime: "23:00",
      wakeUpTime: "06:00",
      coachingHours: 4,
      breakMinutes: 15,
      preferredSubject: "Balanced",
      selectedSyllabusType: "OFFICIAL",
      accountStatus: "ACTIVE",
      onboardingCompleted: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid create -> read -> updatedAt-only connectivity touch -> read succeeds
  await assertSucceeds(
    profileRef.set({
      userId: STUDENT_A,
      displayName: "Alice",
      email: "alice@example.com",
      targetExamDate: "2027-05-02",
      dailyStudyHours: 8,
      sleepTime: "23:00",
      wakeUpTime: "06:00",
      coachingHours: 4,
      breakMinutes: 15,
      preferredSubject: "Balanced",
      selectedSyllabusType: "OFFICIAL",
      accountStatus: "ACTIVE",
      onboardingCompleted: false,
      totalStudyMinutes: 0,
      completedChaptersCount: 0,
      totalTestsTaken: 0,
      averageAccuracy: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(profileRef.get());
  await assertSucceeds(profileRef.update({ updatedAt: pastDate(500) }));
  await assertSucceeds(profileRef.get());
});


