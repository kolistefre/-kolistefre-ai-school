const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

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

test("Unauthenticated user: denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("enrollments").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("lectureProgress").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("quizAttempts").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("studyNotes").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Hacker",
      examGoal: "IIT_JEE",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("StudentProfile: owner create/update succeeds; cross-user, ghost field, and future timestamp fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Aarav Sharma",
      examGoal: "IIT_JEE",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update on allowed keys succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      examGoal: "NEET",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user read/write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      examGoal: "UPSC",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Ghost field / @DocumentId 'id' rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "admin",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Future timestamp rejected
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      examGoal: "IIT_JEE",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("BatchEnrollment: owner create, partial status update, list, delete; cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("enrollments").doc("lakshya_jee_2027").set({
      userId: ALICE_UID,
      batchId: "lakshya_jee_2027",
      batchTitle: "Lakshya JEE 2027",
      examCategory: "IIT_JEE",
      status: "ACTIVE",
      rollNumber: "KS-LAK-0001",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("enrollments").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("enrollments").doc("lakshya_jee_2027").update({
      status: "COMPLETED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("enrollments").get()
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("enrollments").doc("yakeen_neet").set({
      id: "yakeen_neet",
      userId: ALICE_UID,
      batchId: "yakeen_neet",
      batchTitle: "Yakeen NEET",
      examCategory: "NEET",
      status: "ACTIVE",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("enrollments").doc("lakshya_jee_2027").delete()
  );
});

test("LectureProgress: owner create, partial update, list; immutable batchId protected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("lectureProgress").doc("lec_kinematics_01").set({
      userId: ALICE_UID,
      lectureId: "lec_kinematics_01",
      batchId: "lakshya_jee_2027",
      completed: false,
      bookmarked: true,
      watchedSeconds: 420,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("lectureProgress").doc("lec_kinematics_01").update({
      completed: true,
      watchedSeconds: 1800,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("lectureProgress").doc("lec_kinematics_01").update({
      batchId: "other_batch",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("QuizAttempt: owner create and list succeed; tampering/updates rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("quizAttempts").doc("attempt_1").set({
      userId: ALICE_UID,
      quizId: "dpp_kinematics",
      quizTitle: "Kinematics DPP 01",
      subject: "Physics",
      score: 16,
      maxScore: 20,
      correctCount: 4,
      totalQuestions: 5,
      timeSpentSeconds: 185,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Updates to historical quiz attempts are forbidden
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("quizAttempts").doc("attempt_1").update({
      score: 20,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Invalid score bounds rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("quizAttempts").doc("attempt_2").set({
      userId: ALICE_UID,
      quizId: "dpp_kinematics",
      quizTitle: "Kinematics DPP 01",
      subject: "Physics",
      score: 16,
      maxScore: 20,
      correctCount: 10,
      totalQuestions: 5,
      timeSpentSeconds: 185,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("quizAttempts").get()
  );
});

test("StudyNote: owner CRUD succeeds; cross-user and oversized content fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("studyNotes").doc("note_1").set({
      userId: ALICE_UID,
      title: "Gauss Law Symmetry Doubt",
      content: "When choosing a Gaussian surface around an infinite line charge, why do flat caps have zero flux?",
      subject: "Physics",
      resolved: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("studyNotes").doc("note_1").update({
      resolved: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("studyNotes").doc("note_1").delete()
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("studyNotes").doc("note_2").set({
      userId: ALICE_UID,
      title: "Too long",
      content: "x".repeat(2005),
      subject: "Physics",
      resolved: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("RoleGrant: Master Admin manages role grants; verified teacher/staff read own grant; students & unverified spoofs denied", async () => {
  const adminUid = "admin_uid_001";
  const teacherUid = "teacher_uid_001";
  const studentUid = "student_uid_001";
  const now = new Date(Date.now() - 5000);

  const adminDb = testEnv.authenticatedContext(adminUid, {
    email: "kolistefre54@gmail.com",
    email_verified: true,
  }).firestore();

  const spoofedAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: "kolistefre54@gmail.com",
    email_verified: false,
  }).firestore();

  const teacherDb = testEnv.authenticatedContext(teacherUid, {
    email: "teacher1@gmail.com",
    email_verified: true,
  }).firestore();

  const studentDb = testEnv.authenticatedContext(studentUid, {
    email: "student1@gmail.com",
    email_verified: true,
  }).firestore();

  // Unauthenticated and spoofed (unverified) admin cannot write or list
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("roleGrants").get());
  await assertFails(
    spoofedAdminDb.collection("roleGrants").doc("rg_teacher_1").set({
      email: "teacher1@gmail.com",
      name: "Spoof Teacher",
      subjectOrDept: "Physics",
      role: "TEACHER",
      grantedByUid: "spoof_uid",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Master Admin creates a Teacher grant (mirrors RoleAccessRepository.upsertRoleGrant)
  await assertSucceeds(
    adminDb.collection("roleGrants").doc("rg_teacher_1").set({
      email: "teacher1@gmail.com",
      name: "Er. Raghav Sir",
      subjectOrDept: "Physics",
      role: "TEACHER",
      grantedByUid: adminUid,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Master Admin can list all grants and update role
  await assertSucceeds(adminDb.collection("roleGrants").get());
  await assertSucceeds(
    adminDb.collection("roleGrants").doc("rg_teacher_1").update({
      role: "TEACHER_AND_STAFF",
      grantedByUid: adminUid,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Verified Teacher querying ONLY their own email succeeds
  await assertSucceeds(
    teacherDb.collection("roleGrants").where("email", "==", "teacher1@gmail.com").get()
  );

  // Verified Student querying ONLY their own email returns empty (succeeds without leaking others)
  await assertSucceeds(
    studentDb.collection("roleGrants").where("email", "==", "student1@gmail.com").get()
  );

  // Student or Teacher CANNOT run unfiltered list or query someone else's email or create/escalate roles
  await assertFails(studentDb.collection("roleGrants").get());
  await assertFails(
    studentDb.collection("roleGrants").where("email", "==", "teacher1@gmail.com").get()
  );
  await assertFails(
    studentDb.collection("roleGrants").doc("rg_teacher_1").get()
  );
  await assertFails(
    studentDb.collection("roleGrants").doc("rg_self_escalate").set({
      email: "student1@gmail.com",
      name: "Self Escalate",
      subjectOrDept: "Physics",
      role: "TEACHER",
      grantedByUid: studentUid,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    teacherDb.collection("roleGrants").doc("rg_teacher_1").update({
      role: "STAFF",
      grantedByUid: teacherUid,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Ghost field & invalid email format rejected even for admin
  await assertFails(
    adminDb.collection("roleGrants").doc("rg_bad_email").set({
      email: "NOT_AN_EMAIL",
      name: "Bad",
      subjectOrDept: "Math",
      role: "TEACHER",
      grantedByUid: adminUid,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin can revoke/delete a grant
  await assertSucceeds(adminDb.collection("roleGrants").doc("rg_teacher_1").delete());
});

test("StudentRecord: student creates/updates own record; Admin reads/lists; other students & spoofs denied", async () => {
  const adminUid = "admin_uid_001";
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice.student@gmail.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob.student@gmail.com",
    email_verified: true,
  }).firestore();
  const adminDb = testEnv.authenticatedContext(adminUid, {
    email: "kolistefre54@gmail.com",
    email_verified: true,
  }).firestore();
  const spoofAdminDb = testEnv.authenticatedContext("spoof_admin", {
    email: "kolistefre54@gmail.com",
    email_verified: false,
  }).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const created = new Date(Date.now() - 10000);

  // Student creates own /studentRecords/{uid} matching StudentDirectoryRepository
  await assertSucceeds(
    aliceDb.collection("studentRecords").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice.student@gmail.com",
      displayName: "Alice Verma",
      phoneNumber: "+91 9876543210",
      address: "Sector 14, Gurugram",
      examGoal: "IIT_JEE",
      enrolledBatches: ["Lakshya JEE 2027"],
      enrolledBatchIds: ["lakshya_jee_2027"],
      batchRollNumbers: ["lakshya_jee_2027|Lakshya JEE 2027|KS-LAK-0001"],
      enrolledBatchCount: 1,
      completedLectures: 3,
      totalWatchSeconds: 1850,
      testsAttempted: 2,
      latestTestTitle: "Kinematics Mock 01",
      latestTestScore: "16/20 (80%)",
      totalCorrectAnswers: 8,
      totalQuestionsAttempted: 10,
      totalStudyNotes: 2,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Student partial update preserves createdAt and userId
  await assertSucceeds(
    aliceDb.collection("studentRecords").doc(ALICE_UID).update({
      phoneNumber: "+91 9988776655",
      totalWatchSeconds: 2400,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Student can read own record and run own-userId list query
  await assertSucceeds(aliceDb.collection("studentRecords").doc(ALICE_UID).get());
  await assertSucceeds(
    aliceDb.collection("studentRecords").where("userId", "==", ALICE_UID).get()
  );

  // Master Admin can get and list all student records
  await assertSucceeds(adminDb.collection("studentRecords").doc(ALICE_UID).get());
  await assertSucceeds(adminDb.collection("studentRecords").get());

  // Cross-student, unauthenticated, and unverified admin spoof reads/lists/writes denied
  await assertFails(unauthDb.collection("studentRecords").get());
  await assertFails(bobDb.collection("studentRecords").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("studentRecords").get());
  await assertFails(spoofAdminDb.collection("studentRecords").get());
  await assertFails(
    bobDb.collection("studentRecords").doc(ALICE_UID).update({
      totalWatchSeconds: 0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field (@DocumentId 'id'), immutable createdAt tamper, and oversized phone
  await assertFails(
    aliceDb.collection("studentRecords").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("studentRecords").doc(ALICE_UID).update({
      phoneNumber: "9".repeat(30),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("studentRecords").doc(BOB_UID).set({
      id: BOB_UID,
      userId: BOB_UID,
      email: "bob.student@gmail.com",
      displayName: "Bob",
      phoneNumber: "",
      address: "",
      examGoal: "NEET",
      enrolledBatches: [],
      enrolledBatchCount: 0,
      completedLectures: 0,
      totalWatchSeconds: 0,
      testsAttempted: 0,
      latestTestTitle: "",
      latestTestScore: "",
      totalCorrectAnswers: 0,
      totalQuestionsAttempted: 0,
      totalStudyNotes: 0,
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("StaffStudentRecord: Admin mirrors student records for authorized Staff; unauthorized Staff & students denied", async () => {
  const adminUid = "admin_uid_001";
  const adminDb = testEnv.authenticatedContext(adminUid, {
    email: "kolistefre54@gmail.com",
    email_verified: true,
  }).firestore();
  const staffDb = testEnv.authenticatedContext("staff_uid_1", {
    email: "staff1@gmail.com",
    email_verified: true,
  }).firestore();
  const unauthorizedStaffDb = testEnv.authenticatedContext("other_staff_uid", {
    email: "rogue@gmail.com",
    email_verified: true,
  }).firestore();
  const studentDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice.student@gmail.com",
    email_verified: true,
  }).firestore();
  const created = new Date(Date.now() - 10000);

  // Master Admin syncs Alice's record to /staffStudentRecords/{aliceUid}
  await assertSucceeds(
    adminDb.collection("staffStudentRecords").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice.student@gmail.com",
      displayName: "Alice Verma",
      phoneNumber: "+91 9876543210",
      address: "Gurugram, HR",
      examGoal: "IIT_JEE",
      enrolledBatches: ["Lakshya JEE 2027"],
      enrolledBatchIds: ["lakshya_jee_2027"],
      batchRollNumbers: ["lakshya_jee_2027|Lakshya JEE 2027|KS-LAK-0001"],
      enrolledBatchCount: 1,
      completedLectures: 4,
      totalWatchSeconds: 2400,
      testsAttempted: 1,
      latestTestTitle: "Electrostatics DPP",
      latestTestScore: "16/20 (80%)",
      totalCorrectAnswers: 4,
      totalQuestionsAttempted: 5,
      totalStudyNotes: 1,
      authorizedStaffEmails: ["staff1@gmail.com"],
      syncedByUid: adminUid,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Authorized Staff query with array-contains succeeds (matches StudentDirectoryRepository)
  await assertSucceeds(
    staffDb
      .collection("staffStudentRecords")
      .where("authorizedStaffEmails", "array-contains", "staff1@gmail.com")
      .get()
  );
  await assertSucceeds(
    staffDb.collection("staffStudentRecords").doc(ALICE_UID).get()
  );

  // Unauthorized staff / student / unfiltered queries denied
  await assertFails(staffDb.collection("staffStudentRecords").get());
  await assertFails(
    unauthorizedStaffDb.collection("staffStudentRecords").doc(ALICE_UID).get()
  );
  await assertFails(
    unauthorizedStaffDb
      .collection("staffStudentRecords")
      .where("authorizedStaffEmails", "array-contains", "staff1@gmail.com")
      .get()
  );
  await assertFails(
    studentDb.collection("staffStudentRecords").doc(ALICE_UID).get()
  );
  await assertFails(
    staffDb.collection("staffStudentRecords").doc(ALICE_UID).update({
      phoneNumber: "tampered",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Courses & StaffAccessEmails: Admin & authorized Staff publish courses with photos; Students search/read only; unauthorized writes denied", async () => {
  const adminUid = "admin_uid_001";
  const staffUid = "staff_uid_001";
  const adminDb = testEnv.authenticatedContext(adminUid, {
    email: "kolistefre54@gmail.com",
    email_verified: true,
  }).firestore();
  const staffDb = testEnv.authenticatedContext(staffUid, {
    email: "staff1@gmail.com",
    email_verified: true,
  }).firestore();
  const rogueStaffDb = testEnv.authenticatedContext("rogue_uid", {
    email: "rogue@gmail.com",
    email_verified: true,
  }).firestore();
  const studentDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice.student@gmail.com",
    email_verified: true,
  }).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const created = new Date(Date.now() - 10000);

  // Unauthenticated cannot read or list courses
  await assertFails(unauthDb.collection("courses").get());

  // Master Admin syncs staff1@gmail.com into /staffAccessEmails
  await assertSucceeds(
    adminDb.collection("staffAccessEmails").doc("staff1@gmail.com").set({
      email: "staff1@gmail.com",
      role: "STAFF",
      syncedByUid: adminUid,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Non-admin cannot modify /staffAccessEmails or list it
  await assertFails(staffDb.collection("staffAccessEmails").get());
  await assertFails(
    studentDb.collection("staffAccessEmails").doc("alice.student@gmail.com").set({
      email: "alice.student@gmail.com",
      role: "STAFF",
      syncedByUid: ALICE_UID,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Creating a course WITHOUT a Batch Manager fails ("No Batch Manager, No Batch")
  await assertFails(
    adminDb.collection("courses").doc("course_no_bm").set({
      title: "Unmanaged Course",
      subtitle: "Should fail without Batch Manager",
      examGoalName: "IIT_JEE",
      startDate: "Launched Today • Live + Recorded",
      priceTag: "₹2,999",
      originalPriceTag: "₹5,999",
      subjectsCsv: "Physics, Chemistry, Maths",
      facultyName: "Er. Raghav Sir",
      facultySubject: "Physics",
      coverImageUri: "",
      isTrending: true,
      tagLabel: "TRENDING",
      batchManagerName: "",
      batchManagerEmail: "",
      createdByRole: "Admin",
      createdByUid: adminUid,
      createdByEmail: "kolistefre54@gmail.com",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Master Admin creates a Trending course with a cover photo & assigned Batch Manager
  await assertSucceeds(
    adminDb.collection("courses").doc("course_admin_1").set({
      title: "Mission AI & JEE 2027",
      subtitle: "Complete Physics, Chemistry & Maths with daily live classes",
      examGoalName: "IIT_JEE",
      startDate: "Launched Today • Live + Recorded",
      priceTag: "₹2,999",
      originalPriceTag: "₹5,999",
      subjectsCsv: "Physics, Chemistry, Maths",
      facultyName: "Er. Raghav Sir",
      facultySubject: "Physics",
      coverImageUri: "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD/",
      isTrending: true,
      tagLabel: "TRENDING",
      batchManagerName: "Vikram Batch Manager",
      batchManagerEmail: "bm1@gmail.com",
      createdByRole: "Admin",
      createdByUid: adminUid,
      createdByEmail: "kolistefre54@gmail.com",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Authorized Staff creates & updates a course with assigned Batch Manager
  await assertSucceeds(
    staffDb.collection("courses").doc("course_staff_1").set({
      title: "Yakeen NEET Fast Track",
      subtitle: "NCERT line-by-line revision & mock tests",
      examGoalName: "NEET",
      startDate: "Launched Today • Live + Recorded",
      priceTag: "₹1,999",
      originalPriceTag: "₹4,999",
      subjectsCsv: "Biology, Chemistry, Physics",
      facultyName: "Dr. Meera Ma'am",
      facultySubject: "Chemistry",
      coverImageUri: "https://example.com/neet_cover.jpg",
      isTrending: false,
      tagLabel: "NEW LAUNCH",
      batchManagerName: "Neha Batch Manager",
      batchManagerEmail: "bm2@gmail.com",
      createdByRole: "Staff",
      createdByUid: staffUid,
      createdByEmail: "staff1@gmail.com",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    staffDb.collection("courses").doc("course_staff_1").update({
      priceTag: "₹1,499",
      isTrending: true,
      tagLabel: "TRENDING",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Signed-in Student can list and read courses for search bar & trending feed
  await assertSucceeds(studentDb.collection("courses").get());
  await assertSucceeds(studentDb.collection("courses").doc("course_staff_1").get());

  // Student and unauthorized email CANNOT create, update, or delete courses
  await assertFails(
    studentDb.collection("courses").doc("course_hack").set({
      title: "Hacked Course",
      subtitle: "Should fail",
      examGoalName: "IIT_JEE",
      startDate: "Today",
      priceTag: "Free",
      originalPriceTag: "",
      subjectsCsv: "Physics",
      facultyName: "Hacker",
      facultySubject: "Physics",
      coverImageUri: "",
      isTrending: true,
      tagLabel: "TRENDING",
      batchManagerName: "Fake BM",
      batchManagerEmail: "bm1@gmail.com",
      createdByRole: "Staff",
      createdByUid: ALICE_UID,
      createdByEmail: "alice.student@gmail.com",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    rogueStaffDb.collection("courses").doc("course_rogue").set({
      title: "Rogue Course",
      subtitle: "Should fail",
      examGoalName: "IIT_JEE",
      startDate: "Today",
      priceTag: "₹999",
      originalPriceTag: "₹2,999",
      subjectsCsv: "Physics",
      facultyName: "Rogue",
      facultySubject: "Physics",
      coverImageUri: "",
      isTrending: false,
      tagLabel: "COURSE",
      batchManagerName: "Rogue BM",
      batchManagerEmail: "bm1@gmail.com",
      createdByRole: "Staff",
      createdByUid: "rogue_uid",
      createdByEmail: "rogue@gmail.com",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(studentDb.collection("courses").doc("course_admin_1").delete());

  // Oversized coverImageUri (>250k chars) rejected
  await assertFails(
    adminDb.collection("courses").doc("course_oversized").set({
      title: "Huge Image",
      subtitle: "Oversized cover photo",
      examGoalName: "IIT_JEE",
      startDate: "Today",
      priceTag: "₹999",
      originalPriceTag: "₹1,999",
      subjectsCsv: "Physics",
      facultyName: "Admin",
      facultySubject: "Physics",
      coverImageUri: "a".repeat(250050),
      isTrending: false,
      tagLabel: "COURSE",
      batchManagerName: "Vikram Batch Manager",
      batchManagerEmail: "bm1@gmail.com",
      createdByRole: "Admin",
      createdByUid: adminUid,
      createdByEmail: "kolistefre54@gmail.com",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Staff & Admin can delete courses
  await assertSucceeds(staffDb.collection("courses").doc("course_staff_1").delete());
  await assertSucceeds(adminDb.collection("courses").doc("course_admin_1").delete());
});

test("HelplineConfig & CustomerService SupportTickets: Admin sets helpline; Student reads helpline & creates tickets; Staff & Admin reply", async () => {
  const adminUid = "admin_uid_001";
  const staffUid = "staff_uid_001";
  const adminDb = testEnv.authenticatedContext(adminUid, {
    email: "kolistefre54@gmail.com",
    email_verified: true,
  }).firestore();
  const staffDb = testEnv.authenticatedContext(staffUid, {
    email: "staff1@gmail.com",
    email_verified: true,
  }).firestore();
  const studentDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice.student@gmail.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob.student@gmail.com",
    email_verified: true,
  }).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const created = new Date(Date.now() - 10000);

  // Admin registers staff1@gmail.com in /staffAccessEmails
  await assertSucceeds(
    adminDb.collection("staffAccessEmails").doc("staff1@gmail.com").set({
      email: "staff1@gmail.com",
      role: "STAFF",
      syncedByUid: adminUid,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Admin sets official helpline number; Student reads it; Student & Staff cannot overwrite helpline
  await assertSucceeds(
    adminDb.collection("appConfig").doc("helpline").set({
      phoneNumber: "+91 98765 43210",
      supportHours: "Mon-Sat, 9 AM - 8 PM",
      supportNote: "Call or chat for batch, fees & technical help",
      updatedByUid: adminUid,
      updatedByEmail: "kolistefre54@gmail.com",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(studentDb.collection("appConfig").doc("helpline").get());
  await assertFails(unauthDb.collection("appConfig").doc("helpline").get());
  await assertFails(
    studentDb.collection("appConfig").doc("helpline").update({
      phoneNumber: "+91 11111 11111",
      updatedByUid: ALICE_UID,
      updatedByEmail: "alice.student@gmail.com",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    staffDb.collection("appConfig").doc("helpline").update({
      phoneNumber: "+91 22222 22222",
      updatedByUid: staffUid,
      updatedByEmail: "staff1@gmail.com",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Student raises support ticket; cross-student & fake pre-replied fields rejected
  await assertFails(
    studentDb.collection("supportTickets").doc("t_spoof").set({
      studentUid: ALICE_UID,
      studentName: "Alice",
      studentEmail: "alice.student@gmail.com",
      studentPhone: "+91 9876543210",
      category: "Course / Payment",
      subject: "Batch unlock",
      message: "Please help",
      status: "RESOLVED",
      replyText: "Fake reply",
      repliedByName: "Admin",
      repliedByRole: "Admin",
      repliedByEmail: "kolistefre54@gmail.com",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    studentDb.collection("supportTickets").doc("ticket_1").set({
      studentUid: ALICE_UID,
      studentName: "Alice Verma",
      studentEmail: "alice.student@gmail.com",
      studentPhone: "+91 9876543210",
      category: "Course / Payment",
      subject: "Need batch fee invoice",
      message: "Paid for Lakshya JEE batch, please share receipt.",
      status: "OPEN",
      replyText: "",
      repliedByName: "",
      repliedByRole: "",
      repliedByEmail: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Student reads own ticket list only; Bob denied
  await assertSucceeds(studentDb.collection("supportTickets").where("studentUid", "==", ALICE_UID).get());
  await assertFails(bobDb.collection("supportTickets").doc("ticket_1").get());
  await assertFails(bobDb.collection("supportTickets").get());

  // Admin lists all tickets and mirrors ticket_1 into /staffSupportTickets for Staff
  await assertSucceeds(adminDb.collection("supportTickets").get());
  await assertSucceeds(
    adminDb.collection("staffSupportTickets").doc("ticket_1").set({
      studentUid: ALICE_UID,
      studentName: "Alice Verma",
      studentEmail: "alice.student@gmail.com",
      studentPhone: "+91 9876543210",
      category: "Course / Payment",
      subject: "Need batch fee invoice",
      message: "Paid for Lakshya JEE batch, please share receipt.",
      status: "OPEN",
      replyText: "",
      repliedByName: "",
      repliedByRole: "",
      repliedByEmail: "",
      authorizedStaffEmails: ["staff1@gmail.com"],
      syncedByUid: adminUid,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Staff lists mirrored tickets via array-contains and replies to both /staffSupportTickets and /supportTickets
  await assertSucceeds(
    staffDb.collection("staffSupportTickets").where("authorizedStaffEmails", "array-contains", "staff1@gmail.com").get()
  );
  await assertSucceeds(
    staffDb.collection("staffSupportTickets").doc("ticket_1").update({
      replyText: "Your fee invoice has been emailed to alice.student@gmail.com.",
      repliedByName: "Staff Desk",
      repliedByRole: "Staff",
      repliedByEmail: "staff1@gmail.com",
      status: "REPLIED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    staffDb.collection("supportTickets").doc("ticket_1").update({
      replyText: "Your fee invoice has been emailed to alice.student@gmail.com.",
      repliedByName: "Staff Desk",
      repliedByRole: "Staff",
      repliedByEmail: "staff1@gmail.com",
      status: "REPLIED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Admin can also reply or resolve directly
  await assertSucceeds(
    adminDb.collection("supportTickets").doc("ticket_1").update({
      replyText: "Resolved by Master Admin.",
      repliedByName: "Master Admin",
      repliedByRole: "Admin",
      repliedByEmail: "kolistefre54@gmail.com",
      status: "RESOLVED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Multi-turn chatMessages follow-up by Student and Staff
  await assertSucceeds(
    studentDb.collection("supportTickets").doc("ticket_1").update({
      chatMessages: ["STUDENT|Alice Verma|Paid for Lakshya JEE batch", "STAFF|Staff Desk|Shared receipt", "STUDENT|Alice Verma|Thank you, received!"],
      status: "OPEN",
      updatedAt: new Date(Date.now() - 400),
    })
  );
});

test("CustomQuizzes & TeacherAccessEmails: Admin/Staff create Universal or Batch tests; Teacher creates Batch-only tests; Students read only", async () => {
  const adminUid = "admin_uid_001";
  const staffUid = "staff_uid_001";
  const teacherUid = "teacher_uid_001";
  const adminDb = testEnv.authenticatedContext(adminUid, {
    email: "kolistefre54@gmail.com",
    email_verified: true,
  }).firestore();
  const staffDb = testEnv.authenticatedContext(staffUid, {
    email: "staff1@gmail.com",
    email_verified: true,
  }).firestore();
  const teacherDb = testEnv.authenticatedContext(teacherUid, {
    email: "teacher1@gmail.com",
    email_verified: true,
  }).firestore();
  const studentDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice.student@gmail.com",
    email_verified: true,
  }).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    adminDb.collection("staffAccessEmails").doc("staff1@gmail.com").set({
      email: "staff1@gmail.com",
      role: "STAFF",
      syncedByUid: adminUid,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    adminDb.collection("teacherAccessEmails").doc("teacher1@gmail.com").set({
      email: "teacher1@gmail.com",
      role: "TEACHER",
      syncedByUid: adminUid,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Staff creates an open Universal Test for all students
  await assertSucceeds(
    staffDb.collection("customQuizzes").doc("c_quiz_univ_1").set({
      title: "All-India Open Scholarship Mock",
      subject: "Physics",
      examGoalName: "IIT_JEE",
      durationMinutes: 30,
      marksPerCorrect: 4,
      negativeMark: 1,
      difficulty: "Universal Mock",
      createdByRole: "Staff",
      universal: true,
      targetBatchId: "",
      targetBatchTitle: "",
      questionsJson: '[{"prompt":"F=ma?","optionA":"Yes","optionB":"No","optionC":"Maybe","optionD":"None","correctIndex":0,"explanation":"Newton 2nd law"}]',
      createdByUid: staffUid,
      createdByEmail: "staff1@gmail.com",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Teacher creates a Batch-Specific test
  await assertSucceeds(
    teacherDb.collection("customQuizzes").doc("c_quiz_batch_1").set({
      title: "Lakshya Electro Test",
      subject: "Physics",
      examGoalName: "IIT_JEE",
      durationMinutes: 20,
      marksPerCorrect: 4,
      negativeMark: 1,
      difficulty: "Batch Test",
      createdByRole: "Teacher",
      universal: false,
      targetBatchId: "lakshya_jee_2027",
      targetBatchTitle: "Lakshya JEE 2027",
      questionsJson: '[{"prompt":"Unit of flux?","optionA":"N*m^2/C","optionB":"V/m","optionC":"C/m","optionD":"J/C","correctIndex":0,"explanation":"Gauss"}]',
      createdByUid: teacherUid,
      createdByEmail: "teacher1@gmail.com",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Teacher CANNOT publish a Universal Test
  await assertFails(
    teacherDb.collection("customQuizzes").doc("c_quiz_teacher_univ_denied").set({
      title: "Teacher Universal Attempt",
      subject: "Physics",
      examGoalName: "IIT_JEE",
      durationMinutes: 20,
      marksPerCorrect: 4,
      negativeMark: 1,
      difficulty: "Mock",
      createdByRole: "Teacher",
      universal: true,
      targetBatchId: "",
      targetBatchTitle: "",
      questionsJson: '[{"prompt":"Q","optionA":"1","optionB":"2","optionC":"3","optionD":"4","correctIndex":0,"explanation":"E"}]',
      createdByUid: teacherUid,
      createdByEmail: "teacher1@gmail.com",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Non-universal test without targetBatchId is rejected
  await assertFails(
    adminDb.collection("customQuizzes").doc("c_quiz_missing_batch").set({
      title: "Broken Batch Test",
      subject: "Physics",
      examGoalName: "IIT_JEE",
      durationMinutes: 20,
      marksPerCorrect: 4,
      negativeMark: 1,
      difficulty: "Test Series",
      createdByRole: "Master Admin",
      universal: false,
      targetBatchId: "",
      targetBatchTitle: "",
      questionsJson: '[{"prompt":"Q","optionA":"1","optionB":"2","optionC":"3","optionD":"4","correctIndex":0,"explanation":"E"}]',
      createdByUid: adminUid,
      createdByEmail: "kolistefre54@gmail.com",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Student reads quizzes, cannot write/delete
  await assertSucceeds(studentDb.collection("customQuizzes").get());
  await assertFails(studentDb.collection("customQuizzes").doc("c_quiz_univ_1").delete());
  await assertSucceeds(teacherDb.collection("customQuizzes").doc("c_quiz_batch_1").delete());
});

test("Coupons: Master Admin creates/updates/deletes batch coupons; Students read only; Staff/Student writes denied", async () => {
  const adminUid = "admin_uid_001";
  const staffUid = "staff_uid_001";
  const adminDb = testEnv.authenticatedContext(adminUid, {
    email: "kolistefre54@gmail.com",
    email_verified: true,
  }).firestore();
  const staffDb = testEnv.authenticatedContext(staffUid, {
    email: "staff1@gmail.com",
    email_verified: true,
  }).firestore();
  const studentDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice.student@gmail.com",
    email_verified: true,
  }).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    adminDb.collection("coupons").doc("cpn_jee500").set({
      code: "JEE500",
      discountType: "FLAT_INR",
      discountValue: 500,
      targetBatchId: "lakshya_jee_2027",
      targetBatchTitle: "Lakshya JEE 2027",
      active: true,
      createdByUid: adminUid,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(studentDb.collection("coupons").get());
  await assertSucceeds(studentDb.collection("coupons").doc("cpn_jee500").get());

  // Staff & Student cannot create or modify coupons
  await assertFails(
    staffDb.collection("coupons").doc("cpn_staff_hack").set({
      code: "FREE100",
      discountType: "PERCENT",
      discountValue: 100,
      targetBatchId: "ALL",
      targetBatchTitle: "All Batches",
      active: true,
      createdByUid: staffUid,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    studentDb.collection("coupons").doc("cpn_jee500").delete()
  );

  // Invalid lowercase or >100% rejected even for Admin
  await assertFails(
    adminDb.collection("coupons").doc("cpn_bad").set({
      code: "jee500",
      discountType: "PERCENT",
      discountValue: 120,
      targetBatchId: "lakshya_jee_2027",
      targetBatchTitle: "Lakshya JEE 2027",
      active: true,
      createdByUid: adminUid,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    adminDb.collection("coupons").doc("cpn_jee500").update({
      active: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(adminDb.collection("coupons").doc("cpn_jee500").delete());
});

test("BatchManagerEmails, Scoped RoleGrants, BatchTeamAssignments & BatchNotifications: 1:1 Batch isolation enforced", async () => {
  const adminUid = "admin_uid_001";
  const bm1Uid = "bm1_uid_001";
  const bm2Uid = "bm2_uid_002";
  const teacherUid = "teacher_uid_001";
  const adminDb = testEnv.authenticatedContext(adminUid, {
    email: "kolistefre54@gmail.com",
    email_verified: true,
  }).firestore();
  const bm1Db = testEnv.authenticatedContext(bm1Uid, {
    email: "bm1@gmail.com",
    email_verified: true,
  }).firestore();
  const bm2Db = testEnv.authenticatedContext(bm2Uid, {
    email: "bm2@gmail.com",
    email_verified: true,
  }).firestore();
  const teacherDb = testEnv.authenticatedContext(teacherUid, {
    email: "teacher.batch1@gmail.com",
    email_verified: true,
  }).firestore();
  const studentDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice.student@gmail.com",
    email_verified: true,
  }).firestore();
  const created = new Date(Date.now() - 10000);

  // Master Admin registers Batch Manager 1 for lakshya_jee_2027 and Batch Manager 2 for yakeen_neet_2027
  await assertSucceeds(
    adminDb.collection("batchManagerEmails").doc("bm1@gmail.com").set({
      email: "bm1@gmail.com",
      name: "Vikram Manager",
      managedBatchId: "lakshya_jee_2027",
      managedBatchTitle: "Lakshya JEE 2027",
      syncedByUid: adminUid,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    adminDb.collection("batchManagerEmails").doc("bm2@gmail.com").set({
      email: "bm2@gmail.com",
      name: "Neha Manager",
      managedBatchId: "yakeen_neet_2027",
      managedBatchTitle: "Yakeen NEET 2027",
      syncedByUid: adminUid,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Batch Manager can read own batchManagerEmails doc only; cannot write/escalate or list all
  await assertSucceeds(bm1Db.collection("batchManagerEmails").doc("bm1@gmail.com").get());
  await assertFails(bm1Db.collection("batchManagerEmails").doc("bm2@gmail.com").get());
  await assertFails(bm1Db.collection("batchManagerEmails").get());
  await assertFails(
    bm1Db.collection("batchManagerEmails").doc("bm1@gmail.com").update({
      managedBatchId: "yakeen_neet_2027",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Batch Manager 1 hires a Teacher STRICTLY for lakshya_jee_2027 (grant + teacherAccessEmails + batchTeamAssignments)
  await assertSucceeds(
    bm1Db.collection("roleGrants").doc("grant_t_b1").set({
      email: "teacher.batch1@gmail.com",
      name: "Er. Ankit Physics",
      subjectOrDept: "Physics",
      role: "TEACHER",
      grantedByUid: bm1Uid,
      grantedByEmail: "bm1@gmail.com",
      managedBatchId: "lakshya_jee_2027",
      managedBatchTitle: "Lakshya JEE 2027",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    bm1Db.collection("teacherAccessEmails").doc("teacher.batch1@gmail.com").set({
      email: "teacher.batch1@gmail.com",
      role: "TEACHER",
      managedBatchId: "lakshya_jee_2027",
      syncedByUid: bm1Uid,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    bm1Db.collection("batchTeamAssignments").doc("lakshya_jee_2027__t1").set({
      batchId: "lakshya_jee_2027",
      batchTitle: "Lakshya JEE 2027",
      memberId: "team_t_b1",
      memberName: "Er. Ankit Physics",
      memberEmail: "teacher.batch1@gmail.com",
      memberRole: "TEACHER",
      assignedSubject: "Physics",
      managerEmail: "bm1@gmail.com",
      updatedByUid: bm1Uid,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Batch Manager 1 can hire Staff strictly for lakshya_jee_2027 too
  await assertSucceeds(
    bm1Db.collection("staffAccessEmails").doc("staff.batch1@gmail.com").set({
      email: "staff.batch1@gmail.com",
      role: "STAFF",
      managedBatchId: "lakshya_jee_2027",
      syncedByUid: bm1Uid,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Batch Manager 1 queries their own hired grants & assignments cleanly (no get() in list!)
  await assertSucceeds(
    bm1Db.collection("roleGrants").where("grantedByEmail", "==", "bm1@gmail.com").get()
  );
  await assertSucceeds(
    bm1Db.collection("batchTeamAssignments").where("managerEmail", "==", "bm1@gmail.com").get()
  );
  await assertSucceeds(
    teacherDb.collection("batchTeamAssignments").where("memberEmail", "==", "teacher.batch1@gmail.com").get()
  );

  // Batch Manager 1 CANNOT create another BATCH_MANAGER or hire for Batch 2!
  await assertFails(
    bm1Db.collection("roleGrants").doc("grant_bm_escalate").set({
      email: "friend@gmail.com",
      name: "Rogue BM",
      subjectOrDept: "Ops",
      role: "BATCH_MANAGER",
      grantedByUid: bm1Uid,
      grantedByEmail: "bm1@gmail.com",
      managedBatchId: "lakshya_jee_2027",
      managedBatchTitle: "Lakshya JEE 2027",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    bm1Db.collection("roleGrants").doc("grant_cross_batch").set({
      email: "hacker@gmail.com",
      name: "Cross Batch",
      subjectOrDept: "Chem",
      role: "TEACHER",
      grantedByUid: bm1Uid,
      grantedByEmail: "bm1@gmail.com",
      managedBatchId: "yakeen_neet_2027",
      managedBatchTitle: "Yakeen NEET 2027",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    bm1Db.collection("batchTeamAssignments").doc("yakeen_cross").set({
      batchId: "yakeen_neet_2027",
      batchTitle: "Yakeen NEET 2027",
      memberId: "team_x",
      memberName: "Cross Teacher",
      memberEmail: "cross@gmail.com",
      memberRole: "TEACHER",
      assignedSubject: "Chemistry",
      managerEmail: "bm1@gmail.com",
      updatedByUid: bm1Uid,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    bm2Db.collection("batchTeamAssignments").doc("lakshya_jee_2027__t1").delete()
  );

  // Batch Manager 1 sends a Batch Notification ONLY for lakshya_jee_2027
  await assertSucceeds(
    bm1Db.collection("batchNotifications").doc("notif_b1_1").set({
      batchId: "lakshya_jee_2027",
      batchTitle: "Lakshya JEE 2027",
      title: "Extra Physics Doubt Class at 6 PM",
      message: "Join Er. Ankit Physics live at 6:00 PM for Gauss Law PYQs.",
      category: "CLASS_UPDATE",
      senderUid: bm1Uid,
      senderName: "Vikram Manager",
      senderEmail: "bm1@gmail.com",
      senderRole: "Batch Manager",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Batch Manager 1 CANNOT send a notification to Batch 2; Teacher & Student CANNOT send notifications
  await assertFails(
    bm1Db.collection("batchNotifications").doc("notif_cross_denied").set({
      batchId: "yakeen_neet_2027",
      batchTitle: "Yakeen NEET 2027",
      title: "Cross Batch Spam",
      message: "Should fail",
      category: "ANNOUNCEMENT",
      senderUid: bm1Uid,
      senderName: "Vikram Manager",
      senderEmail: "bm1@gmail.com",
      senderRole: "Batch Manager",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    teacherDb.collection("batchNotifications").doc("notif_teacher_denied").set({
      batchId: "lakshya_jee_2027",
      batchTitle: "Lakshya JEE 2027",
      title: "Teacher Attempt",
      message: "Should fail",
      category: "ANNOUNCEMENT",
      senderUid: teacherUid,
      senderName: "Ankit",
      senderEmail: "teacher.batch1@gmail.com",
      senderRole: "Batch Manager",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Student queries notifications filtered by their enrolled batches (.where("batchId", "in", ...))
  await assertSucceeds(
    studentDb.collection("batchNotifications").where("batchId", "in", ["lakshya_jee_2027"]).get()
  );
  await assertFails(studentDb.collection("batchNotifications").doc("notif_b1_1").delete());
  await assertSucceeds(bm1Db.collection("batchNotifications").doc("notif_b1_1").delete());
});

test("BatchCounters, BatchStudentRecords & STUDENT_DATA_VIEWER: sequential roll numbers & strict read-only batch data isolation", async () => {
  const adminUid = "admin_uid_001";
  const bm1Uid = "bm1_uid_001";
  const bm2Uid = "bm2_uid_002";
  const viewerUid = "viewer_uid_001";

  const adminDb = testEnv.authenticatedContext(adminUid, {
    email: "kolistefre54@gmail.com",
    email_verified: true,
  }).firestore();
  const bm1Db = testEnv.authenticatedContext(bm1Uid, {
    email: "bm1@gmail.com",
    email_verified: true,
  }).firestore();
  const bm2Db = testEnv.authenticatedContext(bm2Uid, {
    email: "bm2@gmail.com",
    email_verified: true,
  }).firestore();
  const viewerDb = testEnv.authenticatedContext(viewerUid, {
    email: "viewer1@gmail.com",
    email_verified: true,
  }).firestore();
  const studentAliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice.student@gmail.com",
    email_verified: true,
  }).firestore();
  const studentBobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob.student@gmail.com",
    email_verified: true,
  }).firestore();
  const created = new Date(Date.now() - 10000);

  // Admin assigns BM1 to lakshya_jee_2027 and BM2 to yakeen_neet_2027
  await assertSucceeds(
    adminDb.collection("batchManagerEmails").doc("bm1@gmail.com").set({
      email: "bm1@gmail.com",
      name: "Vikram Manager",
      managedBatchId: "lakshya_jee_2027",
      managedBatchTitle: "Lakshya JEE 2027",
      syncedByUid: adminUid,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    adminDb.collection("batchManagerEmails").doc("bm2@gmail.com").set({
      email: "bm2@gmail.com",
      name: "Neha Manager",
      managedBatchId: "yakeen_neet_2027",
      managedBatchTitle: "Yakeen NEET 2027",
      syncedByUid: adminUid,
      createdAt: created,
      updatedAt: created,
    })
  );

  // BatchCounters: sequential +1 roll number counter; jumping numbers & listing denied
  await assertSucceeds(
    studentAliceDb.collection("batchCounters").doc("lakshya_jee_2027").set({
      batchId: "lakshya_jee_2027",
      lastRollSeq: 1,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    studentBobDb.collection("batchCounters").doc("lakshya_jee_2027").update({
      lastRollSeq: 2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    studentBobDb.collection("batchCounters").doc("lakshya_jee_2027").update({
      lastRollSeq: 99,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(studentAliceDb.collection("batchCounters").get());

  // BM1 hires viewer1@gmail.com as STUDENT_DATA_VIEWER strictly for lakshya_jee_2027
  await assertSucceeds(
    bm1Db.collection("roleGrants").doc("grant_viewer_b1").set({
      email: "viewer1@gmail.com",
      name: "Priya Data Viewer",
      subjectOrDept: "Student Records",
      role: "STUDENT_DATA_VIEWER",
      grantedByUid: bm1Uid,
      grantedByEmail: "bm1@gmail.com",
      managedBatchId: "lakshya_jee_2027",
      managedBatchTitle: "Lakshya JEE 2027",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    bm1Db.collection("batchTeamAssignments").doc("lakshya_jee_2027__viewer1").set({
      batchId: "lakshya_jee_2027",
      batchTitle: "Lakshya JEE 2027",
      memberId: "team_viewer_b1",
      memberName: "Priya Data Viewer",
      memberEmail: "viewer1@gmail.com",
      memberRole: "STUDENT_DATA_VIEWER",
      assignedSubject: "Student Records",
      managerEmail: "bm1@gmail.com",
      updatedByUid: bm1Uid,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Alice creates her BatchStudentRecord for lakshya_jee_2027 with Roll No KS-LAK-0001
  await assertSucceeds(
    studentAliceDb.collection("batchStudentRecords").doc("lakshya_jee_2027__" + ALICE_UID).set({
      batchId: "lakshya_jee_2027",
      batchTitle: "Lakshya JEE 2027",
      studentUid: ALICE_UID,
      email: "alice.student@gmail.com",
      displayName: "Alice Verma",
      phoneNumber: "+91 9876543210",
      address: "Gurugram",
      examGoal: "IIT_JEE",
      rollNumber: "KS-LAK-0001",
      completedLectures: 2,
      totalWatchSeconds: 1200,
      testsAttempted: 1,
      latestTestTitle: "Electrostatics Mock",
      latestTestScore: "16/20 (80%)",
      totalCorrectAnswers: 4,
      totalQuestionsAttempted: 5,
      totalStudyNotes: 1,
      batchManagerEmail: "bm1@gmail.com",
      authorizedViewerEmails: ["bm1@gmail.com"],
      updatedByUid: ALICE_UID,
      createdAt: created,
      updatedAt: created,
    })
  );

  // BM1 updates authorizedViewerEmails to include hired STUDENT_DATA_VIEWER viewer1@gmail.com
  await assertSucceeds(
    bm1Db.collection("batchStudentRecords").doc("lakshya_jee_2027__" + ALICE_UID).update({
      authorizedViewerEmails: ["bm1@gmail.com", "viewer1@gmail.com"],
      updatedByUid: bm1Uid,
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Alice updating stats preserves authorizedViewerEmails, and cannot wipe authorizedViewerEmails
  await assertSucceeds(
    studentAliceDb.collection("batchStudentRecords").doc("lakshya_jee_2027__" + ALICE_UID).update({
      totalWatchSeconds: 1500,
      updatedByUid: ALICE_UID,
      updatedAt: new Date(Date.now() - 700),
    })
  );
  await assertFails(
    studentAliceDb.collection("batchStudentRecords").doc("lakshya_jee_2027__" + ALICE_UID).update({
      authorizedViewerEmails: [],
      updatedByUid: ALICE_UID,
      updatedAt: new Date(Date.now() - 600),
    })
  );

  // BM1 and hired STUDENT_DATA_VIEWER can list lakshya_jee_2027 student data via array-contains
  await assertSucceeds(
    bm1Db.collection("batchStudentRecords").where("authorizedViewerEmails", "array-contains", "bm1@gmail.com").get()
  );
  await assertSucceeds(
    viewerDb.collection("batchStudentRecords").where("authorizedViewerEmails", "array-contains", "viewer1@gmail.com").get()
  );

  // Cross-batch BM2 & unauthorized student Bob CANNOT read/list lakshya_jee_2027 student records
  await assertFails(
    bm2Db.collection("batchStudentRecords").doc("lakshya_jee_2027__" + ALICE_UID).get()
  );
  await assertFails(
    bm2Db.collection("batchStudentRecords").where("authorizedViewerEmails", "array-contains", "bm1@gmail.com").get()
  );
  const bm2OwnSnap = await assertSucceeds(
    bm2Db.collection("batchStudentRecords").where("authorizedViewerEmails", "array-contains", "bm2@gmail.com").get()
  );
  if (!bm2OwnSnap.empty) {
    throw new Error("Expected empty query result for cross-batch BM2");
  }
  await assertFails(
    viewerDb.collection("batchStudentRecords").get()
  );
  await assertFails(
    studentBobDb.collection("batchStudentRecords").doc("lakshya_jee_2027__" + ALICE_UID).get()
  );

  // BM1 CANNOT tamper with student stats/rollNumber; STUDENT_DATA_VIEWER is STRICTLY read-only across the app
  await assertFails(
    bm1Db.collection("batchStudentRecords").doc("lakshya_jee_2027__" + ALICE_UID).update({
      rollNumber: "HACK-999",
      updatedByUid: bm1Uid,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    viewerDb.collection("batchStudentRecords").doc("lakshya_jee_2027__" + ALICE_UID).update({
      phoneNumber: "9999999999",
      updatedByUid: viewerUid,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    viewerDb.collection("batchNotifications").doc("notif_viewer_denied").set({
      batchId: "lakshya_jee_2027",
      batchTitle: "Lakshya JEE 2027",
      title: "Viewer Attempt",
      message: "Should fail",
      category: "ANNOUNCEMENT",
      senderUid: viewerUid,
      senderName: "Priya",
      senderEmail: "viewer1@gmail.com",
      senderRole: "Batch Manager",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    viewerDb.collection("staffStudentRecords").doc(ALICE_UID).get()
  );
});

test("16) Cloud Razorpay gateway config: Master Admin writes, signed-in students read, secret keys & non-admin writes denied", async () => {
  const adminUid = "master_admin_uid";
  const adminDb = testEnv.authenticatedContext(adminUid, {
    email: "kolistefre54@gmail.com",
    email_verified: true,
  }).firestore();
  const studentAliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice.student@gmail.com",
    email_verified: true,
  }).firestore();
  const staffDb = testEnv.authenticatedContext("staff_uid_gw", {
    email: "staff1@gmail.com",
    email_verified: true,
  }).firestore();
  const created = new Date(Date.now() - 2000);

  // Reject private secret keys in publicKeyId
  await assertFails(
    adminDb.collection("appConfig").doc("gateway").set({
      publicKeyId: "rzp_live_secret_do_not_put",
      backendBaseUrl: "",
      serverSecretNote: "Server only",
      updatedByUid: adminUid,
      updatedByEmail: "kolistefre54@gmail.com",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Master Admin writes Key ID alone (optional backend URL left blank)
  await assertSucceeds(
    adminDb.collection("appConfig").doc("gateway").set({
      publicKeyId: "rzp_live_9876543210abc",
      backendBaseUrl: "",
      serverSecretNote: "Direct Razorpay checkout active",
      updatedByUid: adminUid,
      updatedByEmail: "kolistefre54@gmail.com",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Master Admin can also update with an HTTPS verification server URL
  await assertSucceeds(
    adminDb.collection("appConfig").doc("gateway").update({
      backendBaseUrl: "https://pay.kolistefre.in/",
      updatedByUid: adminUid,
      updatedByEmail: "kolistefre54@gmail.com",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Any signed-in student can get appConfig/gateway, but cannot list appConfig or modify gateway
  await assertSucceeds(studentAliceDb.collection("appConfig").doc("gateway").get());
  await assertFails(studentAliceDb.collection("appConfig").get());
  await assertFails(
    studentAliceDb.collection("appConfig").doc("gateway").update({
      publicKeyId: "rzp_test_tampered",
      updatedByUid: ALICE_UID,
      updatedByEmail: "alice.student@gmail.com",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    staffDb.collection("appConfig").doc("gateway").set({
      publicKeyId: "rzp_test_staff_tamper",
      backendBaseUrl: "",
      serverSecretNote: "Tamper",
      updatedByUid: "staff_uid_gw",
      updatedByEmail: "staff1@gmail.com",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Master Admin can clear/delete gateway config
  await assertSucceeds(adminDb.collection("appConfig").doc("gateway").delete());
});

test("17) BatchStudentRestrictions: Admin authorizes BM removal -> BM blocks -> blocked student denied live chat & poll votes -> BM & Admin unblock", async () => {
  const adminUid = "admin_uid_17";
  const bm1Uid = "bm1_uid_17";
  const bm2Uid = "bm2_uid_17";
  const teacherUid = "teacher_uid_17";
  const adminDb = testEnv.authenticatedContext(adminUid, {
    email: "kolistefre54@gmail.com",
    email_verified: true,
  }).firestore();
  const bm1Db = testEnv.authenticatedContext(bm1Uid, {
    email: "bm1@gmail.com",
    email_verified: true,
  }).firestore();
  const bm2Db = testEnv.authenticatedContext(bm2Uid, {
    email: "bm2@gmail.com",
    email_verified: true,
  }).firestore();
  const teacherDb = testEnv.authenticatedContext(teacherUid, {
    email: "teacher.b1@gmail.com",
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice.student@gmail.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob.student@gmail.com",
    email_verified: true,
  }).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    adminDb.collection("batchManagerEmails").doc("bm1@gmail.com").set({
      email: "bm1@gmail.com",
      name: "Vikram BM",
      managedBatchId: "lakshya_jee_2027",
      managedBatchTitle: "Lakshya JEE 2027",
      syncedByUid: adminUid,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    adminDb.collection("batchManagerEmails").doc("bm2@gmail.com").set({
      email: "bm2@gmail.com",
      name: "Neha BM",
      managedBatchId: "yakeen_neet_2027",
      managedBatchTitle: "Yakeen NEET 2027",
      syncedByUid: adminUid,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    adminDb.collection("teacherAccessEmails").doc("teacher.b1@gmail.com").set({
      email: "teacher.b1@gmail.com",
      role: "TEACHER",
      managedBatchId: "lakshya_jee_2027",
      syncedByUid: adminUid,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Teacher creates live session & poll in lakshya_jee_2027
  await assertSucceeds(
    teacherDb.collection("liveSessions").doc("live_17_1").set({
      batchId: "lakshya_jee_2027",
      batchTitle: "Lakshya JEE 2027",
      teacherId: teacherUid,
      teacherName: "Er. Raghav Sir",
      teacherEmail: "teacher.b1@gmail.com",
      title: "Gauss Law Live",
      subject: "Physics",
      boardNote: "Flux = q/e0",
      boardFormula: "Phi = Q/eps0",
      status: "LIVE",
      recordingEnabled: true,
      recordingPublished: false,
      startedAtMillis: 1700000000000,
      endedAtMillis: 0,
      updatedByUid: teacherUid,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    teacherDb.collection("livePolls").doc("poll_17_1").set({
      sessionId: "live_17_1",
      batchId: "lakshya_jee_2027",
      batchTitle: "Lakshya JEE 2027",
      question: "SI unit of electric flux?",
      options: ["N*m^2/C", "V/m", "Tesla"],
      correctOptionIndex: 0,
      active: true,
      createdByUid: teacherUid,
      createdByEmail: "teacher.b1@gmail.com",
      createdByName: "Er. Raghav Sir",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Master Admin initializes Bob WITHOUT removal approval and Alice WITH removal approval
  const bobRestrId = "lakshya_jee_2027__" + BOB_UID;
  const aliceRestrId = "lakshya_jee_2027__" + ALICE_UID;

  await assertSucceeds(
    adminDb.collection("batchStudentRestrictions").doc(bobRestrId).set({
      batchId: "lakshya_jee_2027",
      batchTitle: "Lakshya JEE 2027",
      studentUid: BOB_UID,
      studentName: "Bob Kumar",
      studentEmail: "bob.student@gmail.com",
      rollNumber: "KS-LAK-0002",
      batchManagerEmail: "bm1@gmail.com",
      adminApprovedRemoval: false,
      adminDirectiveNote: "",
      blocked: false,
      blockedByRole: "",
      blockedByEmail: "",
      updatedByUid: adminUid,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    adminDb.collection("batchStudentRestrictions").doc(aliceRestrId).set({
      batchId: "lakshya_jee_2027",
      batchTitle: "Lakshya JEE 2027",
      studentUid: ALICE_UID,
      studentName: "Alice Verma",
      studentEmail: "alice.student@gmail.com",
      rollNumber: "KS-LAK-0001",
      batchManagerEmail: "bm1@gmail.com",
      adminApprovedRemoval: true,
      adminDirectiveNote: "Approved for removal by Master Admin",
      blocked: false,
      blockedByRole: "",
      blockedByEmail: "",
      updatedByUid: adminUid,
      createdAt: created,
      updatedAt: created,
    })
  );

  // BM1 CANNOT create new restrictions directly or block Bob without Admin approval
  await assertFails(
    bm1Db.collection("batchStudentRestrictions").doc("lakshya_jee_2027__rogue").set({
      batchId: "lakshya_jee_2027",
      batchTitle: "Lakshya JEE 2027",
      studentUid: "rogue",
      studentName: "Rogue",
      studentEmail: "rogue@gmail.com",
      rollNumber: "KS-LAK-0009",
      batchManagerEmail: "bm1@gmail.com",
      adminApprovedRemoval: true,
      adminDirectiveNote: "",
      blocked: true,
      blockedByRole: "Batch Manager",
      blockedByEmail: "bm1@gmail.com",
      updatedByUid: bm1Uid,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    bm1Db.collection("batchStudentRestrictions").doc(bobRestrId).update({
      blocked: true,
      blockedByRole: "Batch Manager",
      blockedByEmail: "bm1@gmail.com",
      updatedByUid: bm1Uid,
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // BM1 CAN block Alice because Admin approved her removal
  await assertSucceeds(
    bm1Db.collection("batchStudentRestrictions").doc(aliceRestrId).update({
      blocked: true,
      blockedByRole: "Batch Manager",
      blockedByEmail: "bm1@gmail.com",
      updatedByUid: bm1Uid,
      updatedAt: new Date(Date.now() - 1400),
    })
  );

  // Cross-batch BM2 & Alice cannot read/write or self-unblock
  await assertFails(bm2Db.collection("batchStudentRestrictions").doc(aliceRestrId).get());
  await assertFails(
    bm2Db.collection("batchStudentRestrictions").doc(aliceRestrId).update({
      blocked: false,
      blockedByRole: "Batch Manager",
      blockedByEmail: "bm2@gmail.com",
      updatedByUid: bm2Uid,
      updatedAt: new Date(Date.now() - 1300),
    })
  );
  await assertFails(
    aliceDb.collection("batchStudentRestrictions").doc(aliceRestrId).update({
      blocked: false,
      blockedByRole: "",
      blockedByEmail: "",
      updatedByUid: ALICE_UID,
      updatedAt: new Date(Date.now() - 1200),
    })
  );

  // Alice can read/list her own restriction; BM1 can query by batchManagerEmail
  await assertSucceeds(
    aliceDb.collection("batchStudentRestrictions").where("studentUid", "==", ALICE_UID).get()
  );
  await assertSucceeds(
    bm1Db.collection("batchStudentRestrictions").where("batchManagerEmail", "==", "bm1@gmail.com").get()
  );

  // Blocked Alice is DENIED live chat messages and poll votes in lakshya_jee_2027, while non-blocked Bob SUCCEEDS
  await assertFails(
    aliceDb.collection("liveChatMessages").doc("msg_alice_blocked").set({
      sessionId: "live_17_1",
      batchId: "lakshya_jee_2027",
      senderUid: ALICE_UID,
      senderName: "Alice Verma",
      senderRole: "STUDENT",
      message: "Hello live",
      doubt: false,
      createdAtMillis: 1700000001000,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    aliceDb.collection("livePollVotes").doc("poll_17_1__" + ALICE_UID).set({
      pollId: "poll_17_1",
      sessionId: "live_17_1",
      batchId: "lakshya_jee_2027",
      voterUid: ALICE_UID,
      voterName: "Alice Verma",
      selectedOptionIndex: 0,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    bobDb.collection("liveChatMessages").doc("msg_bob_ok").set({
      sessionId: "live_17_1",
      batchId: "lakshya_jee_2027",
      senderUid: BOB_UID,
      senderName: "Bob Kumar",
      senderRole: "STUDENT",
      message: "Present Sir!",
      doubt: false,
      createdAtMillis: 1700000002000,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    bobDb.collection("livePollVotes").doc("poll_17_1__" + BOB_UID).set({
      pollId: "poll_17_1",
      sessionId: "live_17_1",
      batchId: "lakshya_jee_2027",
      voterUid: BOB_UID,
      voterName: "Bob Kumar",
      selectedOptionIndex: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Batch Manager 1 unblocks Alice -> Alice can participate in live chat & poll votes again
  await assertSucceeds(
    bm1Db.collection("batchStudentRestrictions").doc(aliceRestrId).update({
      blocked: false,
      blockedByRole: "Batch Manager",
      blockedByEmail: "bm1@gmail.com",
      updatedByUid: bm1Uid,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("liveChatMessages").doc("msg_alice_unblocked").set({
      sessionId: "live_17_1",
      batchId: "lakshya_jee_2027",
      senderUid: ALICE_UID,
      senderName: "Alice Verma",
      senderRole: "STUDENT",
      message: "Thank you for unblocking!",
      doubt: false,
      createdAtMillis: 1700000003000,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("livePollVotes").doc("poll_17_1__" + ALICE_UID).set({
      pollId: "poll_17_1",
      sessionId: "live_17_1",
      batchId: "lakshya_jee_2027",
      voterUid: ALICE_UID,
      voterName: "Alice Verma",
      selectedOptionIndex: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Master Admin can also block & unblock directly
  await assertSucceeds(
    adminDb.collection("batchStudentRestrictions").doc(bobRestrId).update({
      blocked: true,
      blockedByRole: "Master Admin",
      blockedByEmail: "kolistefre54@gmail.com",
      updatedByUid: adminUid,
      updatedAt: new Date(Date.now() - 800),
    })
  );
  await assertSucceeds(
    adminDb.collection("batchStudentRestrictions").doc(bobRestrId).update({
      blocked: false,
      adminApprovedRemoval: false,
      adminDirectiveNote: "",
      blockedByRole: "Master Admin",
      blockedByEmail: "kolistefre54@gmail.com",
      updatedByUid: adminUid,
      updatedAt: new Date(Date.now() - 600),
    })
  );
});

test("18) LivePolls (Teacher-Only) & LiveClassNotes (Post-Live Notes): role & vote integrity enforced", async () => {
  const adminUid = "admin_uid_18";
  const bm1Uid = "bm1_uid_18";
  const staffUid = "staff_uid_18";
  const teacherUid = "teacher_uid_18";

  const adminDb = testEnv.authenticatedContext(adminUid, {
    email: "kolistefre54@gmail.com",
    email_verified: true,
  }).firestore();
  const bm1Db = testEnv.authenticatedContext(bm1Uid, {
    email: "bm1@gmail.com",
    email_verified: true,
  }).firestore();
  const staffDb = testEnv.authenticatedContext(staffUid, {
    email: "staff1@gmail.com",
    email_verified: true,
  }).firestore();
  const teacherDb = testEnv.authenticatedContext(teacherUid, {
    email: "teacher.b1@gmail.com",
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice.student@gmail.com",
    email_verified: true,
  }).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    adminDb.collection("teacherAccessEmails").doc("teacher.b1@gmail.com").set({
      email: "teacher.b1@gmail.com",
      role: "TEACHER",
      managedBatchId: "lakshya_jee_2027",
      syncedByUid: adminUid,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    adminDb.collection("batchManagerEmails").doc("bm1@gmail.com").set({
      email: "bm1@gmail.com",
      name: "Vikram BM",
      managedBatchId: "lakshya_jee_2027",
      managedBatchTitle: "Lakshya JEE 2027",
      syncedByUid: adminUid,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    adminDb.collection("staffAccessEmails").doc("staff1@gmail.com").set({
      email: "staff1@gmail.com",
      role: "STAFF",
      syncedByUid: adminUid,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Teacher creates and updates a Live Poll; Student, Batch Manager, and Staff are ALL DENIED creating polls
  await assertSucceeds(
    teacherDb.collection("livePolls").doc("poll_18_1").set({
      sessionId: "live_18_1",
      batchId: "lakshya_jee_2027",
      batchTitle: "Lakshya JEE 2027",
      question: "Did everyone understand Gauss Law?",
      options: ["Yes 100%", "Need 1 more example", "Repeat derivation"],
      correctOptionIndex: -1,
      active: true,
      createdByUid: teacherUid,
      createdByEmail: "teacher.b1@gmail.com",
      createdByName: "Er. Raghav Sir",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    aliceDb.collection("livePolls").doc("poll_student_denied").set({
      sessionId: "live_18_1",
      batchId: "lakshya_jee_2027",
      batchTitle: "Lakshya JEE 2027",
      question: "Student fake poll",
      options: ["A", "B"],
      correctOptionIndex: 0,
      active: true,
      createdByUid: ALICE_UID,
      createdByEmail: "alice.student@gmail.com",
      createdByName: "Alice",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    bm1Db.collection("livePolls").doc("poll_bm_denied").set({
      sessionId: "live_18_1",
      batchId: "lakshya_jee_2027",
      batchTitle: "Lakshya JEE 2027",
      question: "BM fake poll",
      options: ["A", "B"],
      correctOptionIndex: 0,
      active: true,
      createdByUid: bm1Uid,
      createdByEmail: "bm1@gmail.com",
      createdByName: "Vikram BM",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    staffDb.collection("livePolls").doc("poll_staff_denied").set({
      sessionId: "live_18_1",
      batchId: "lakshya_jee_2027",
      batchTitle: "Lakshya JEE 2027",
      question: "Staff fake poll",
      options: ["A", "B"],
      correctOptionIndex: 0,
      active: true,
      createdByUid: staffUid,
      createdByEmail: "staff1@gmail.com",
      createdByName: "Staff",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Student casts vote 1x (composite doc ID pollId__uid required); cannot vote on someone else's UID or modify vote
  await assertFails(
    aliceDb.collection("livePollVotes").doc("poll_18_1__" + BOB_UID).set({
      pollId: "poll_18_1",
      sessionId: "live_18_1",
      batchId: "lakshya_jee_2027",
      voterUid: ALICE_UID,
      voterName: "Alice",
      selectedOptionIndex: 0,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("livePollVotes").doc("poll_18_1__" + ALICE_UID).set({
      pollId: "poll_18_1",
      sessionId: "live_18_1",
      batchId: "lakshya_jee_2027",
      voterUid: ALICE_UID,
      voterName: "Alice",
      selectedOptionIndex: 0,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    aliceDb.collection("livePollVotes").doc("poll_18_1__" + ALICE_UID).update({
      selectedOptionIndex: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Only Teacher (or Admin) can close/end poll; Student & BM denied
  await assertFails(
    aliceDb.collection("livePolls").doc("poll_18_1").update({
      active: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bm1Db.collection("livePolls").doc("poll_18_1").update({
      active: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    teacherDb.collection("livePolls").doc("poll_18_1").update({
      active: false,
      updatedAt: new Date(Date.now() - 900),
    })
  );

  // Teacher publishes Post-Live Class Notes; Student reads; Student & BM denied writing
  await assertSucceeds(
    teacherDb.collection("liveClassNotes").doc("note_18_1").set({
      sessionId: "live_18_1",
      batchId: "lakshya_jee_2027",
      batchTitle: "Lakshya JEE 2027",
      sessionTitle: "Gauss Law Live",
      subject: "Physics",
      noteTitle: "Gauss Law Complete Summary & 5 PYQ Tricks",
      noteContent: "1. Closed surface flux depends only on enclosed charge.\n2. Use Gaussian symmetry for sphere/cylinder.",
      keyTakeaways: "Phi = Q_in / eps_0",
      teacherId: teacherUid,
      teacherName: "Er. Raghav Sir",
      teacherEmail: "teacher.b1@gmail.com",
      createdByUid: teacherUid,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(aliceDb.collection("liveClassNotes").get());
  await assertFails(
    aliceDb.collection("liveClassNotes").doc("note_student_denied").set({
      sessionId: "live_18_1",
      batchId: "lakshya_jee_2027",
      batchTitle: "Lakshya JEE 2027",
      sessionTitle: "Gauss Law Live",
      subject: "Physics",
      noteTitle: "Hack Note",
      noteContent: "Should fail",
      keyTakeaways: "",
      teacherId: ALICE_UID,
      teacherName: "Alice",
      teacherEmail: "alice.student@gmail.com",
      createdByUid: ALICE_UID,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    bm1Db.collection("liveClassNotes").doc("note_bm_denied").set({
      sessionId: "live_18_1",
      batchId: "lakshya_jee_2027",
      batchTitle: "Lakshya JEE 2027",
      sessionTitle: "Gauss Law Live",
      subject: "Physics",
      noteTitle: "BM Note",
      noteContent: "Should fail",
      keyTakeaways: "",
      teacherId: bm1Uid,
      teacherName: "Vikram BM",
      teacherEmail: "bm1@gmail.com",
      createdByUid: bm1Uid,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(teacherDb.collection("liveClassNotes").doc("note_18_1").delete());
});

test("19) Master Admin (global) & Batch Manager (batch-scoped) Student ID Deletion: strict scoping enforced", async () => {
  const adminUid = "admin_uid_19";
  const bm1Uid = "bm1_uid_19";
  const created = new Date(Date.now() - 10000);

  const adminDb = testEnv.authenticatedContext(adminUid, {
    email: "kolistefre54@gmail.com",
    email_verified: true,
  }).firestore();
  const bm1Db = testEnv.authenticatedContext(bm1Uid, {
    email: "bm1@gmail.com",
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice.student@gmail.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob.student@gmail.com",
    email_verified: true,
  }).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const rootDb = ctx.firestore();
    await rootDb.collection("batchManagerEmails").doc("bm1@gmail.com").set({
      email: "bm1@gmail.com",
      name: "Vikram BM",
      managedBatchId: "b1_del",
      managedBatchTitle: "Lakshya JEE 2027",
      syncedByUid: adminUid,
      createdAt: created,
      updatedAt: created,
    });

    // Alice records & user docs
    await rootDb.collection("studentRecords").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice.student@gmail.com",
      displayName: "Alice",
      phoneNumber: "9999999999",
      address: "Delhi",
      examGoal: "IIT_JEE",
      enrolledBatches: ["Lakshya JEE 2027"],
      enrolledBatchIds: ["b1_del"],
      batchRollNumbers: ["b1_del|Lakshya JEE 2027|LJ-001"],
      enrolledBatchCount: 1,
      completedLectures: 2,
      totalWatchSeconds: 1200,
      testsAttempted: 1,
      latestTestTitle: "Test 1",
      latestTestScore: "80/100 (80%)",
      totalCorrectAnswers: 20,
      totalQuestionsAttempted: 25,
      totalStudyNotes: 1,
      createdAt: created,
      updatedAt: created,
    });
    await rootDb.collection("staffStudentRecords").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice.student@gmail.com",
      displayName: "Alice",
      phoneNumber: "9999999999",
      address: "Delhi",
      examGoal: "IIT_JEE",
      enrolledBatches: ["Lakshya JEE 2027"],
      enrolledBatchIds: ["b1_del"],
      batchRollNumbers: ["b1_del|Lakshya JEE 2027|LJ-001"],
      enrolledBatchCount: 1,
      completedLectures: 2,
      totalWatchSeconds: 1200,
      testsAttempted: 1,
      latestTestTitle: "Test 1",
      latestTestScore: "80/100 (80%)",
      totalCorrectAnswers: 20,
      totalQuestionsAttempted: 25,
      totalStudyNotes: 1,
      authorizedStaffEmails: [],
      syncedByUid: adminUid,
      createdAt: created,
      updatedAt: created,
    });
    await rootDb.collection("batchStudentRecords").doc(`b1_del__${ALICE_UID}`).set({
      batchId: "b1_del",
      batchTitle: "Lakshya JEE 2027",
      studentUid: ALICE_UID,
      email: "alice.student@gmail.com",
      displayName: "Alice",
      phoneNumber: "9999999999",
      address: "Delhi",
      examGoal: "IIT_JEE",
      rollNumber: "LJ-001",
      completedLectures: 2,
      totalWatchSeconds: 1200,
      testsAttempted: 1,
      latestTestTitle: "Test 1",
      latestTestScore: "80/100 (80%)",
      totalCorrectAnswers: 20,
      totalQuestionsAttempted: 25,
      totalStudyNotes: 1,
      batchManagerEmail: "bm1@gmail.com",
      authorizedViewerEmails: ["bm1@gmail.com"],
      updatedByUid: ALICE_UID,
      createdAt: created,
      updatedAt: created,
    });
    await rootDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      examGoal: "IIT_JEE",
      createdAt: created,
      updatedAt: created,
    });
    await rootDb.collection("users").doc(ALICE_UID).collection("enrollments").doc("b1_del").set({
      userId: ALICE_UID,
      batchId: "b1_del",
      batchTitle: "Lakshya JEE 2027",
      examCategory: "IIT_JEE",
      status: "ACTIVE",
      rollNumber: "LJ-001",
      createdAt: created,
      updatedAt: created,
    });
    await rootDb.collection("users").doc(ALICE_UID).collection("studyNotes").doc("note_1").set({
      userId: ALICE_UID,
      title: "Vectors Note",
      content: "Dot product",
      subject: "Physics",
      resolved: false,
      createdAt: created,
      updatedAt: created,
    });

    // Bob records across b1_del and b2_other
    await rootDb.collection("studentRecords").doc(BOB_UID).set({
      userId: BOB_UID,
      email: "bob.student@gmail.com",
      displayName: "Bob",
      phoneNumber: "8888888888",
      address: "Mumbai",
      examGoal: "NEET",
      enrolledBatches: ["Lakshya JEE 2027", "Arjuna NEET"],
      enrolledBatchIds: ["b1_del", "b2_other"],
      batchRollNumbers: ["b1_del|Lakshya JEE 2027|LJ-002", "b2_other|Arjuna NEET|AN-002"],
      enrolledBatchCount: 2,
      completedLectures: 1,
      totalWatchSeconds: 600,
      testsAttempted: 0,
      latestTestTitle: "",
      latestTestScore: "",
      totalCorrectAnswers: 0,
      totalQuestionsAttempted: 0,
      totalStudyNotes: 0,
      createdAt: created,
      updatedAt: created,
    });
    await rootDb.collection("batchStudentRecords").doc(`b1_del__${BOB_UID}`).set({
      batchId: "b1_del",
      batchTitle: "Lakshya JEE 2027",
      studentUid: BOB_UID,
      email: "bob.student@gmail.com",
      displayName: "Bob",
      phoneNumber: "8888888888",
      address: "Mumbai",
      examGoal: "NEET",
      rollNumber: "LJ-002",
      completedLectures: 1,
      totalWatchSeconds: 600,
      testsAttempted: 0,
      latestTestTitle: "",
      latestTestScore: "",
      totalCorrectAnswers: 0,
      totalQuestionsAttempted: 0,
      totalStudyNotes: 0,
      batchManagerEmail: "bm1@gmail.com",
      authorizedViewerEmails: ["bm1@gmail.com"],
      updatedByUid: BOB_UID,
      createdAt: created,
      updatedAt: created,
    });
    await rootDb.collection("batchStudentRecords").doc(`b2_other__${BOB_UID}`).set({
      batchId: "b2_other",
      batchTitle: "Arjuna NEET",
      studentUid: BOB_UID,
      email: "bob.student@gmail.com",
      displayName: "Bob",
      phoneNumber: "8888888888",
      address: "Mumbai",
      examGoal: "NEET",
      rollNumber: "AN-002",
      completedLectures: 1,
      totalWatchSeconds: 600,
      testsAttempted: 0,
      latestTestTitle: "",
      latestTestScore: "",
      totalCorrectAnswers: 0,
      totalQuestionsAttempted: 0,
      totalStudyNotes: 0,
      batchManagerEmail: "bm2@gmail.com",
      authorizedViewerEmails: ["bm2@gmail.com"],
      updatedByUid: BOB_UID,
      createdAt: created,
      updatedAt: created,
    });
    await rootDb.collection("users").doc(BOB_UID).collection("enrollments").doc("b1_del").set({
      userId: BOB_UID,
      batchId: "b1_del",
      batchTitle: "Lakshya JEE 2027",
      examCategory: "NEET",
      status: "ACTIVE",
      rollNumber: "LJ-002",
      createdAt: created,
      updatedAt: created,
    });
    await rootDb.collection("users").doc(BOB_UID).collection("enrollments").doc("b2_other").set({
      userId: BOB_UID,
      batchId: "b2_other",
      batchTitle: "Arjuna NEET",
      examCategory: "NEET",
      status: "ACTIVE",
      rollNumber: "AN-002",
      createdAt: created,
      updatedAt: created,
    });
    await rootDb.collection("batchStudentRestrictions").doc(`b1_del__${BOB_UID}`).set({
      batchId: "b1_del",
      batchTitle: "Lakshya JEE 2027",
      studentUid: BOB_UID,
      studentName: "Bob",
      studentEmail: "bob.student@gmail.com",
      rollNumber: "LJ-002",
      batchManagerEmail: "bm1@gmail.com",
      adminApprovedRemoval: false,
      adminDirectiveNote: "",
      blocked: false,
      blockedByRole: "",
      blockedByEmail: "",
      updatedByUid: adminUid,
      createdAt: created,
      updatedAt: created,
    });
  });

  // 1) Master Admin deletes Alice's entire student ID globally + writes GLOBAL tombstone
  await assertSucceeds(adminDb.collection("users").doc(ALICE_UID).collection("enrollments").doc("b1_del").delete());
  await assertSucceeds(adminDb.collection("users").doc(ALICE_UID).collection("studyNotes").doc("note_1").delete());
  await assertSucceeds(adminDb.collection("users").doc(ALICE_UID).delete());
  await assertSucceeds(adminDb.collection("batchStudentRecords").doc(`b1_del__${ALICE_UID}`).delete());
  await assertSucceeds(adminDb.collection("staffStudentRecords").doc(ALICE_UID).delete());
  await assertSucceeds(adminDb.collection("studentRecords").doc(ALICE_UID).delete());
  await assertSucceeds(
    adminDb.collection("deletedStudentAccounts").doc(`ALL__${ALICE_UID}`).set({
      scope: "GLOBAL",
      studentUid: ALICE_UID,
      studentName: "Alice",
      studentEmail: "alice.student@gmail.com",
      batchId: "",
      batchTitle: "",
      deletedByRole: "Master Admin",
      deletedByEmail: "kolistefre54@gmail.com",
      reason: "Account deleted by Master Admin",
      updatedByUid: adminUid,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Alice can read and delete (acknowledge) her own deletion notice; Bob CANNOT read or delete Alice's notice
  await assertFails(bobDb.collection("deletedStudentAccounts").doc(`ALL__${ALICE_UID}`).get());
  await assertFails(bobDb.collection("deletedStudentAccounts").doc(`ALL__${ALICE_UID}`).delete());
  await assertSucceeds(aliceDb.collection("deletedStudentAccounts").where("studentUid", "==", ALICE_UID).get());
  await assertSucceeds(aliceDb.collection("deletedStudentAccounts").doc(`ALL__${ALICE_UID}`).delete());

  // 2) Batch Manager 1 CANNOT delete globally, CANNOT delete b2_other, CANNOT delete Bob's global studentRecord
  await assertFails(bm1Db.collection("studentRecords").doc(BOB_UID).delete());
  await assertFails(bm1Db.collection("batchStudentRecords").doc(`b2_other__${BOB_UID}`).delete());
  await assertFails(bm1Db.collection("users").doc(BOB_UID).collection("enrollments").doc("b2_other").delete());
  await assertFails(
    bm1Db.collection("deletedStudentAccounts").doc(`ALL__${BOB_UID}`).set({
      scope: "GLOBAL",
      studentUid: BOB_UID,
      studentName: "Bob",
      studentEmail: "bob.student@gmail.com",
      batchId: "",
      batchTitle: "",
      deletedByRole: "Batch Manager",
      deletedByEmail: "bm1@gmail.com",
      reason: "Not allowed globally",
      updatedByUid: bm1Uid,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    bm1Db.collection("deletedStudentAccounts").doc(`b2_other__${BOB_UID}`).set({
      scope: "BATCH",
      studentUid: BOB_UID,
      studentName: "Bob",
      studentEmail: "bob.student@gmail.com",
      batchId: "b2_other",
      batchTitle: "Arjuna NEET",
      deletedByRole: "Batch Manager",
      deletedByEmail: "bm1@gmail.com",
      reason: "Wrong batch",
      updatedByUid: bm1Uid,
      createdAt: created,
      updatedAt: created,
    })
  );

  // 3) Batch Manager 1 DIRECTLY deletes Bob's ID inside b1_del (no Admin approval needed)
  await assertSucceeds(bm1Db.collection("batchStudentRecords").doc(`b1_del__${BOB_UID}`).delete());
  await assertSucceeds(bm1Db.collection("batchStudentRestrictions").doc(`b1_del__${BOB_UID}`).delete());
  await assertSucceeds(bm1Db.collection("users").doc(BOB_UID).collection("enrollments").doc("b1_del").delete());
  await assertSucceeds(
    bm1Db.collection("deletedStudentAccounts").doc(`b1_del__${BOB_UID}`).set({
      scope: "BATCH",
      studentUid: BOB_UID,
      studentName: "Bob",
      studentEmail: "bob.student@gmail.com",
      batchId: "b1_del",
      batchTitle: "Lakshya JEE 2027",
      deletedByRole: "Batch Manager",
      deletedByEmail: "bm1@gmail.com",
      reason: "Removed from batch by Batch Manager",
      updatedByUid: bm1Uid,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Bob reads his BATCH deletion notice and acknowledges it
  await assertSucceeds(bobDb.collection("deletedStudentAccounts").where("studentUid", "==", BOB_UID).get());
  await assertSucceeds(bobDb.collection("deletedStudentAccounts").doc(`b1_del__${BOB_UID}`).delete());
});

test("20) /archivedBatches, /managerActivityLogs & Admin cross-collection staff removal work securely", async () => {
  const adminUid = "master_admin_uid";
  const adminEmail = "kolistefre54@gmail.com";
  const adminDb = testEnv.authenticatedContext(adminUid, {
    email: adminEmail,
    email_verified: true,
  }).firestore();
  const bm1Uid = "bm_activity_1";
  const bm1Email = "bm_activity1@gmail.com";
  const bm2Uid = "bm_activity_2";
  const bm2Email = "bm_activity2@gmail.com";
  const staffEmail = "bm_hired_staff@gmail.com";
  const bm1Db = testEnv.authenticatedContext(bm1Uid, {
    email: bm1Email,
    email_verified: true,
  }).firestore();
  const bm2Db = testEnv.authenticatedContext(bm2Uid, {
    email: bm2Email,
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob.student@gmail.com",
    email_verified: true,
  }).firestore();
  const created = new Date(Date.now() - 5000);

  // Seed BM1 -> batch_act_1, BM2 -> batch_act_2, and staff hired by BM1
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("batchManagerEmails").doc(bm1Email).set({
      email: bm1Email,
      name: "Manager One",
      managedBatchId: "batch_act_1",
      managedBatchTitle: "Lakshya Batch 1",
      syncedByUid: adminUid,
      createdAt: created,
      updatedAt: created,
    });
    await db.collection("batchManagerEmails").doc(bm2Email).set({
      email: bm2Email,
      name: "Manager Two",
      managedBatchId: "batch_act_2",
      managedBatchTitle: "Arjuna Batch 2",
      syncedByUid: adminUid,
      createdAt: created,
      updatedAt: created,
    });
    await db.collection("batchTeamAssignments").doc("batch_act_1__staffhash1").set({
      batchId: "batch_act_1",
      batchTitle: "Lakshya Batch 1",
      memberId: "tm_staff_1",
      memberName: "Hired Staff",
      memberEmail: staffEmail,
      memberRole: "STAFF",
      assignedSubject: "Support",
      managerEmail: bm1Email,
      updatedByUid: bm1Uid,
      createdAt: created,
      updatedAt: created,
    });
    await db.collection("staffAccessEmails").doc(staffEmail).set({
      email: staffEmail,
      role: "STAFF",
      managedBatchId: "batch_act_1",
      syncedByUid: bm1Uid,
      createdAt: created,
      updatedAt: created,
    });
  });

  // 1) Archived Batches: Master Admin can archive & restore built-in catalog batches; BM/student can read but not write
  await assertFails(
    bm1Db.collection("archivedBatches").doc("jee_lakshya_2027").set({
      batchId: "jee_lakshya_2027",
      title: "Lakshya JEE 2027",
      archivedByUid: bm1Uid,
      archivedByEmail: bm1Email,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    adminDb.collection("archivedBatches").doc("jee_lakshya_2027").set({
      batchId: "jee_lakshya_2027",
      title: "Lakshya JEE 2027",
      archivedByUid: adminUid,
      archivedByEmail: adminEmail,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(bobDb.collection("archivedBatches").get());
  await assertSucceeds(adminDb.collection("archivedBatches").doc("jee_lakshya_2027").delete());

  // 2) Manager Activity Logs: BM1 can log BLOCK_STUDENT & DELETE_STUDENT only for batch_act_1 as themselves
  await assertSucceeds(
    bm1Db.collection("managerActivityLogs").doc("log_bm1_block").set({
      actionType: "BLOCK_STUDENT",
      actorRole: "Batch Manager",
      actorEmail: bm1Email,
      actorName: "Manager One",
      actorUid: bm1Uid,
      batchId: "batch_act_1",
      batchTitle: "Lakshya Batch 1",
      studentUid: BOB_UID,
      studentName: "Bob Student",
      studentEmail: "bob.student@gmail.com",
      reason: "Spamming chat",
      createdAt: created,
    })
  );
  await assertSucceeds(
    bm1Db.collection("managerActivityLogs").doc("log_bm1_delete").set({
      actionType: "DELETE_STUDENT",
      actorRole: "Batch Manager",
      actorEmail: bm1Email,
      actorName: "Manager One",
      actorUid: bm1Uid,
      batchId: "batch_act_1",
      batchTitle: "Lakshya Batch 1",
      studentUid: BOB_UID,
      studentName: "Bob Student",
      studentEmail: "bob.student@gmail.com",
      reason: "ID removed by manager",
      createdAt: created,
    })
  );
  // Cannot spoof another batch or another BM's email
  await assertFails(
    bm1Db.collection("managerActivityLogs").doc("log_wrong_batch").set({
      actionType: "BLOCK_STUDENT",
      actorRole: "Batch Manager",
      actorEmail: bm1Email,
      actorName: "Manager One",
      actorUid: bm1Uid,
      batchId: "batch_act_2",
      batchTitle: "Arjuna Batch 2",
      studentUid: BOB_UID,
      studentName: "Bob Student",
      studentEmail: "bob.student@gmail.com",
      reason: "Wrong batch",
      createdAt: created,
    })
  );
  await assertFails(
    bm1Db.collection("managerActivityLogs").doc("log_spoof_bm2").set({
      actionType: "BLOCK_STUDENT",
      actorRole: "Batch Manager",
      actorEmail: bm2Email,
      actorName: "Manager Two",
      actorUid: bm1Uid,
      batchId: "batch_act_2",
      batchTitle: "Arjuna Batch 2",
      studentUid: BOB_UID,
      studentName: "Bob Student",
      studentEmail: "bob.student@gmail.com",
      reason: "Spoof",
      createdAt: created,
    })
  );
  // Immutable: update blocked for everyone, delete blocked for non-admin
  await assertFails(
    bm1Db.collection("managerActivityLogs").doc("log_bm1_block").update({ reason: "Tampered" })
  );
  await assertFails(
    bm1Db.collection("managerActivityLogs").doc("log_bm1_block").delete()
  );
  // BM2 cannot list all logs; BM1 can only list their own logs
  await assertFails(bm2Db.collection("managerActivityLogs").get());
  await assertSucceeds(bm1Db.collection("managerActivityLogs").where("actorEmail", "==", bm1Email).get());
  // Master Admin can list all activity logs & delete if needed
  await assertSucceeds(adminDb.collection("managerActivityLogs").get());

  // 3) Master Admin can list and remove BM-hired staff anywhere
  await assertSucceeds(
    adminDb.collection("batchTeamAssignments").where("memberEmail", "==", staffEmail).get()
  );
  await assertSucceeds(adminDb.collection("batchTeamAssignments").doc("batch_act_1__staffhash1").delete());
  await assertSucceeds(adminDb.collection("staffAccessEmails").doc(staffEmail).delete());
});

test("WebsiteFeedback: public read, signed-in validated create (no PII), immutable, Master Admin delete only", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();
  const adminDb = testEnv.authenticatedContext("master_admin_uid", {
    email: "kolistefre54@gmail.com",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  // Valid create by signed-in student succeeds
  await assertSucceeds(
    aliceDb.collection("websiteFeedback").doc("fb_alice_1").set({
      authorUid: ALICE_UID,
      authorName: "Alice Student",
      rating: 5,
      category: "Desktop Website",
      message: "Really helpful portal for attending live classes on my laptop!",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Everyone (including signed-out users) can read & list all feedback
  await assertSucceeds(unauthDb.collection("websiteFeedback").doc("fb_alice_1").get());
  await assertSucceeds(unauthDb.collection("websiteFeedback").get());
  await assertSucceeds(bobDb.collection("websiteFeedback").get());

  // Signed-out user cannot create feedback
  await assertFails(
    unauthDb.collection("websiteFeedback").doc("fb_anon_1").set({
      authorUid: "anon_uid",
      authorName: "Anon",
      rating: 5,
      category: "Other",
      message: "Anonymous spam attempt",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Spoofed authorUid rejected
  await assertFails(
    bobDb.collection("websiteFeedback").doc("fb_spoof_1").set({
      authorUid: ALICE_UID,
      authorName: "Fake Alice",
      rating: 1,
      category: "Other",
      message: "Pretending to be someone else",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Extra PII field (email) rejected
  await assertFails(
    bobDb.collection("websiteFeedback").doc("fb_pii_1").set({
      authorUid: BOB_UID,
      authorName: "Bob",
      email: "bob@example.com",
      rating: 4,
      category: "App Experience",
      message: "Accidentally attaching email field",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Invalid rating / message / category rejected
  await assertFails(
    bobDb.collection("websiteFeedback").doc("fb_bad_rating").set({
      authorUid: BOB_UID,
      authorName: "Bob",
      rating: 6,
      category: "App Experience",
      message: "Invalid rating above 5",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("websiteFeedback").doc("fb_short_msg").set({
      authorUid: BOB_UID,
      authorName: "Bob",
      rating: 4,
      category: "App Experience",
      message: "ok",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("websiteFeedback").doc("fb_bad_cat").set({
      authorUid: BOB_UID,
      authorName: "Bob",
      rating: 4,
      category: "Unknown Category",
      message: "Invalid category value",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Immutable: nobody (not even author or admin) can update feedback
  await assertFails(
    aliceDb.collection("websiteFeedback").doc("fb_alice_1").update({
      message: "Edited feedback",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    adminDb.collection("websiteFeedback").doc("fb_alice_1").update({
      rating: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Non-admin (including author and other users) cannot delete feedback
  await assertFails(unauthDb.collection("websiteFeedback").doc("fb_alice_1").delete());
  await assertFails(aliceDb.collection("websiteFeedback").doc("fb_alice_1").delete());
  await assertFails(bobDb.collection("websiteFeedback").doc("fb_alice_1").delete());

  // Master Admin CAN delete feedback
  await assertSucceeds(adminDb.collection("websiteFeedback").doc("fb_alice_1").delete());
});

test("LegalPages: public get, no list, Master Admin create/update only, no delete", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const adminUid = "master_admin_uid";
  const adminDb = testEnv.authenticatedContext(adminUid, {
    email: "kolistefre54@gmail.com",
    email_verified: true,
  }).firestore();
  const created = new Date(Date.now() - 5000);
  const updated = new Date(Date.now() - 1000);

  // Public & student cannot create/update legal pages
  await assertFails(
    unauthDb.collection("legalPages").doc("privacyPolicy").set({
      title: "Hacked Privacy",
      effectiveDate: "Dec 30, 2026",
      content: "Unauthorized content attempt here.",
      updatedByUid: "anon",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    aliceDb.collection("legalPages").doc("termsAndConditions").set({
      title: "Hacked Terms",
      effectiveDate: "Dec 30, 2026",
      content: "Unauthorized content attempt here.",
      updatedByUid: ALICE_UID,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Master Admin can create both privacyPolicy and termsAndConditions
  await assertSucceeds(
    adminDb.collection("legalPages").doc("privacyPolicy").set({
      title: "Privacy Policy",
      effectiveDate: "December 30, 2026",
      content: "Official Privacy Policy owned by Kolistefre Industries Private Limited.",
      updatedByUid: adminUid,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    adminDb.collection("legalPages").doc("termsAndConditions").set({
      title: "Terms & Conditions",
      effectiveDate: "December 30, 2026",
      content: "Official Terms & Conditions owned by Kolistefre Industries Private Limited.",
      updatedByUid: adminUid,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Everyone can read exact legal docs, but list is denied
  await assertSucceeds(unauthDb.collection("legalPages").doc("privacyPolicy").get());
  await assertSucceeds(unauthDb.collection("legalPages").doc("termsAndConditions").get());
  await assertSucceeds(aliceDb.collection("legalPages").doc("privacyPolicy").get());
  await assertFails(unauthDb.collection("legalPages").get());

  // Invalid doc id rejected even for Master Admin
  await assertFails(
    adminDb.collection("legalPages").doc("otherDoc").set({
      title: "Other",
      effectiveDate: "December 30, 2026",
      content: "Should not be permitted under legalPages.",
      updatedByUid: adminUid,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Master Admin can update while preserving createdAt
  await assertSucceeds(
    adminDb.collection("legalPages").doc("privacyPolicy").update({
      title: "Privacy Policy (Updated)",
      effectiveDate: "December 31, 2026",
      content: "Updated official Privacy Policy for Kolistefre Industries Private Limited.",
      updatedByUid: adminUid,
      updatedAt: updated,
    })
  );

  // Student cannot update; createdAt cannot change; nobody can delete
  await assertFails(
    aliceDb.collection("legalPages").doc("privacyPolicy").update({
      content: "Tampered by student account.",
      updatedByUid: ALICE_UID,
      updatedAt: updated,
    })
  );
  await assertFails(
    adminDb.collection("legalPages").doc("privacyPolicy").update({
      createdAt: updated,
      updatedAt: updated,
    })
  );
  await assertFails(adminDb.collection("legalPages").doc("privacyPolicy").delete());
});

test("Protected Data: Master Admin data can never be deleted; Staff and Batch Manager data only deletable by Master Admin", async () => {
  const adminUid = "master_admin_uid";
  const staffUid = "staff_uid_prot";
  const bmUid = "bm_uid_prot";
  const created = new Date(Date.now() - 10000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("staffAccessEmails").doc("staff.prot@gmail.com").set({
      email: "staff.prot@gmail.com",
      role: "STAFF",
      managedBatchId: "b_prot",
      syncedByUid: adminUid,
      createdAt: created,
      updatedAt: created,
    });
    await db.collection("batchManagerEmails").doc("bm.prot@gmail.com").set({
      email: "bm.prot@gmail.com",
      name: "BM Prot",
      managedBatchId: "b_prot",
      managedBatchTitle: "Protected Batch",
      syncedByUid: adminUid,
      createdAt: created,
      updatedAt: created,
    });
    await db.collection("roleGrants").doc("rg_staff_prot").set({
      email: "staff.prot@gmail.com",
      name: "Staff Prot",
      subjectOrDept: "Support",
      role: "STAFF",
      grantedByUid: adminUid,
      managedBatchId: "b_prot",
      managedBatchTitle: "Protected Batch",
      createdAt: created,
      updatedAt: created,
    });
    await db.collection("batchTeamAssignments").doc("b_prot__staff").set({
      batchId: "b_prot",
      batchTitle: "Protected Batch",
      memberId: "rg_staff_prot",
      memberName: "Staff Prot",
      memberEmail: "staff.prot@gmail.com",
      memberRole: "STAFF",
      assignedSubject: "Support",
      managerEmail: "bm.prot@gmail.com",
      updatedByUid: adminUid,
      createdAt: created,
      updatedAt: created,
    });

    for (const [uid, email, name] of [
      [adminUid, "kolistefre54@gmail.com", "Master Admin"],
      [staffUid, "staff.prot@gmail.com", "Staff Prot"],
      [bmUid, "bm.prot@gmail.com", "BM Prot"],
    ]) {
      await db.collection("users").doc(uid).set({
        userId: uid,
        displayName: name,
        examGoal: "IIT_JEE",
        createdAt: created,
        updatedAt: created,
      });
      await db.collection("users").doc(uid).collection("enrollments").doc("b_prot").set({
        userId: uid,
        batchId: "b_prot",
        batchTitle: "Protected Batch",
        examCategory: "IIT_JEE",
        status: "ACTIVE",
        createdAt: created,
        updatedAt: created,
      });
      await db.collection("studentRecords").doc(uid).set({
        userId: uid,
        email,
        displayName: name,
        phoneNumber: "",
        address: "",
        examGoal: "IIT_JEE",
        enrolledBatches: ["Protected Batch"],
        enrolledBatchCount: 1,
        completedLectures: 0,
        totalWatchSeconds: 0,
        testsAttempted: 0,
        latestTestTitle: "",
        latestTestScore: "",
        totalCorrectAnswers: 0,
        totalQuestionsAttempted: 0,
        totalStudyNotes: 0,
        createdAt: created,
        updatedAt: created,
      });
      await db.collection("batchStudentRecords").doc(`b_prot__${uid}`).set({
        batchId: "b_prot",
        batchTitle: "Protected Batch",
        studentUid: uid,
        email,
        displayName: name,
        phoneNumber: "",
        address: "",
        examGoal: "IIT_JEE",
        rollNumber: "KS-1",
        completedLectures: 0,
        totalWatchSeconds: 0,
        testsAttempted: 0,
        latestTestTitle: "",
        latestTestScore: "",
        totalCorrectAnswers: 0,
        totalQuestionsAttempted: 0,
        totalStudyNotes: 0,
        batchManagerEmail: "bm.prot@gmail.com",
        authorizedViewerEmails: ["bm.prot@gmail.com"],
        updatedByUid: adminUid,
        createdAt: created,
        updatedAt: created,
      });
    }
  });

  const adminDb = testEnv.authenticatedContext(adminUid, {
    email: "kolistefre54@gmail.com",
    email_verified: true,
  }).firestore();
  const staffDb = testEnv.authenticatedContext(staffUid, {
    email: "staff.prot@gmail.com",
    email_verified: true,
  }).firestore();
  const bmDb = testEnv.authenticatedContext(bmUid, {
    email: "bm.prot@gmail.com",
    email_verified: true,
  }).firestore();

  // Master Admin data can NEVER be deleted (even by self or BM)
  await assertFails(adminDb.collection("users").doc(adminUid).delete());
  await assertFails(adminDb.collection("users").doc(adminUid).collection("enrollments").doc("b_prot").delete());
  await assertFails(adminDb.collection("studentRecords").doc(adminUid).delete());
  await assertFails(adminDb.collection("batchStudentRecords").doc(`b_prot__${adminUid}`).delete());
  await assertFails(bmDb.collection("batchStudentRecords").doc(`b_prot__${adminUid}`).delete());
  await assertFails(bmDb.collection("users").doc(adminUid).collection("enrollments").doc("b_prot").delete());
  await assertFails(
    bmDb.collection("deletedStudentAccounts").doc(`b_prot__${adminUid}`).set({
      scope: "BATCH",
      studentUid: adminUid,
      studentName: "Master Admin",
      studentEmail: "kolistefre54@gmail.com",
      batchId: "b_prot",
      batchTitle: "Protected Batch",
      deletedByRole: "Batch Manager",
      deletedByEmail: "bm.prot@gmail.com",
      reason: "Attempt",
      updatedByUid: bmUid,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Staff & Batch Manager CANNOT self-delete or be deleted by Batch Manager
  await assertFails(staffDb.collection("users").doc(staffUid).delete());
  await assertFails(staffDb.collection("studentRecords").doc(staffUid).delete());
  await assertFails(bmDb.collection("users").doc(bmUid).delete());
  await assertFails(bmDb.collection("studentRecords").doc(bmUid).delete());
  await assertFails(bmDb.collection("staffAccessEmails").doc("staff.prot@gmail.com").delete());
  await assertFails(bmDb.collection("roleGrants").doc("rg_staff_prot").delete());
  await assertFails(bmDb.collection("batchTeamAssignments").doc("b_prot__staff").delete());
  await assertFails(bmDb.collection("batchStudentRecords").doc(`b_prot__${staffUid}`).delete());
  await assertFails(bmDb.collection("users").doc(staffUid).collection("enrollments").doc("b_prot").delete());
  await assertFails(
    bmDb.collection("deletedStudentAccounts").doc(`b_prot__${staffUid}`).set({
      scope: "BATCH",
      studentUid: staffUid,
      studentName: "Staff Prot",
      studentEmail: "staff.prot@gmail.com",
      batchId: "b_prot",
      batchTitle: "Protected Batch",
      deletedByRole: "Batch Manager",
      deletedByEmail: "bm.prot@gmail.com",
      reason: "Attempt",
      updatedByUid: bmUid,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Master Admin CAN explicitly delete Staff & Batch Manager records
  await assertSucceeds(adminDb.collection("batchTeamAssignments").doc("b_prot__staff").delete());
  await assertSucceeds(adminDb.collection("roleGrants").doc("rg_staff_prot").delete());
  await assertSucceeds(adminDb.collection("staffAccessEmails").doc("staff.prot@gmail.com").delete());
  await assertSucceeds(adminDb.collection("batchManagerEmails").doc("bm.prot@gmail.com").delete());
  await assertSucceeds(adminDb.collection("studentRecords").doc(staffUid).delete());
  await assertSucceeds(adminDb.collection("users").doc(staffUid).delete());
  await assertSucceeds(adminDb.collection("studentRecords").doc(bmUid).delete());
  await assertSucceeds(adminDb.collection("users").doc(bmUid).delete());
});
