const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_student_1";
const BOB_UID = "bob_student_2";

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

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
}

test("Unauthenticated user: denied all reads and writes across collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("notes").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("studyTasks").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("notes").doc("n1").set({
      userId: ALICE_UID,
      title: "Hack",
      subject: "Accountancy",
      chapter: "Journal",
      board: "HSC",
      classLevel: "CLASS_11",
      language: "ENGLISH",
      lengthMode: "SHORT_REVISION",
      difficulty: "BEGINNER",
      contentMarkdown: "Body",
      sourceType: "MANUAL",
      pinned: false,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("StudentProfile: owner create, partial update, shadow/future-timestamp/list rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Aarav Deshmukh",
      board: "HSC",
      classLevel: "CLASS_12",
      preferredLanguage: "ENGLISH",
      themeMode: "DARK",
      responseDepth: "STEP_BY_STEP",
      selectedSubjects: ["Accountancy", "Economics"],
      weakTopics: ["Cash Flow Statement"],
      dailyGoalMinutes: 90,
      todayStudiedMinutes: 30,
      streakDays: 4,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Listing /users collection is strictly forbidden
  await assertFails(aliceDb.collection("users").get());

  // Valid partial update preserving createdAt and userId
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredLanguage: "MARATHI",
      todayStudiedMinutes: 45,
      updatedAt: pastDate(1000),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Reject createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(100),
      updatedAt: pastDate(100),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      board: "CBSE",
      classLevel: "CLASS_11",
      preferredLanguage: "ENGLISH",
      themeMode: "DARK",
      responseDepth: "CONCISE",
      selectedSubjects: ["Economics"],
      weakTopics: [],
      dailyGoalMinutes: 60,
      todayStudiedMinutes: 0,
      streakDays: 0,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: pastDate(),
    })
  );
});

test("StudyNote: owner CRUD, @DocumentId id key rejection, cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(5000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("notes")
      .doc("note_1")
      .set({
        userId: ALICE_UID,
        title: "Partnership Final Accounts",
        subject: "Accountancy",
        chapter: "Partnership Final Accounts",
        board: "HSC",
        classLevel: "CLASS_12",
        language: "ENGLISH",
        lengthMode: "DETAILED",
        difficulty: "EXAM_READY",
        contentMarkdown: "# Adjustments\n- Closing stock",
        sourceType: "AI_GENERATED",
        pinned: true,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Empty or populated subcollection list works for owner
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").get()
  );

  // Partial update works
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("notes")
      .doc("note_1")
      .update({
        pinned: false,
        contentMarkdown: "# Updated Notes",
        updatedAt: pastDate(1000),
      })
  );

  // Reject @DocumentId "id" key inside payload
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("notes")
      .doc("note_2")
      .set({
        id: "note_2",
        userId: ALICE_UID,
        title: "Invalid",
        subject: "Economics",
        chapter: "Demand",
        board: "HSC",
        classLevel: "CLASS_12",
        language: "ENGLISH",
        lengthMode: "SHORT_REVISION",
        difficulty: "BEGINNER",
        contentMarkdown: "Body",
        sourceType: "MANUAL",
        pinned: false,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Cross-user isolation
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("notes")
      .doc("note_1")
      .delete()
  );
});

test("TestResult, StudyTask, StudyDocument, ChatSession & ChatMessage rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(5000);

  // TestResult create (immutable)
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("testResults")
      .doc("res_1")
      .set({
        userId: ALICE_UID,
        title: "Law of Demand Quiz",
        subject: "Economics",
        chapter: "Demand Analysis",
        board: "HSC",
        classLevel: "CLASS_12",
        mode: "MCQ",
        totalQuestions: 5,
        correctAnswers: 4,
        scorePercent: 80,
        durationSeconds: 180,
        weakTopicsDetected: ["Giffen Paradox"],
        summaryFeedback: "Strong grasp of determinants.",
        createdAt: created,
        updatedAt: created,
      })
  );

  // TestResult update forbidden
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("testResults")
      .doc("res_1")
      .update({ scorePercent: 100, updatedAt: pastDate() })
  );

  // StudyTask create & toggle completed
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("studyTasks")
      .doc("task_1")
      .set({
        userId: ALICE_UID,
        title: "Solve 3 Balance Sheet problems",
        subject: "Accountancy",
        chapter: "Final Accounts",
        scheduledDate: "2026-12-03",
        estimatedMinutes: 45,
        priority: "HIGH",
        completed: false,
        createdAt: created,
        updatedAt: created,
      })
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("studyTasks")
      .doc("task_1")
      .update({ completed: true, updatedAt: pastDate(500) })
  );

  // StudyDocument create
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("documents")
      .doc("doc_1")
      .set({
        userId: ALICE_UID,
        fileName: "HSC_Accountancy_2025.pdf",
        docCategory: "QUESTION_PAPER",
        subject: "Accountancy",
        pageCount: 8,
        summary: "Board sample paper covering Partnership & Cash Flow.",
        keyConcepts: ["Sacrifice Ratio", "Operating Activities"],
        localFileName: "doc_1.pdf",
        createdAt: created,
        updatedAt: created,
      })
  );

  // ChatSession & ChatMessage create
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("chatSessions")
      .doc("sess_1")
      .set({
        userId: ALICE_UID,
        title: "Cash Flow Doubt",
        subject: "Accountancy",
        mode: "SOLVER",
        lastMessagePreview: "How is depreciation treated?",
        createdAt: created,
        updatedAt: created,
      })
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("chatSessions")
      .doc("sess_1")
      .collection("messages")
      .doc("msg_1")
      .set({
        userId: ALICE_UID,
        role: "USER",
        text: "How is depreciation treated in Indirect Method?",
        hasAttachment: false,
        attachmentLabel: "",
        createdAt: created,
        updatedAt: created,
      })
  );
});
