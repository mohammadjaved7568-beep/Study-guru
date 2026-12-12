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

function pastTime(offsetMs = 1000) {
  return new Date(Date.now() - offsetMs);
}

test("Unauthenticated users cannot read or write any student collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("subjects").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("materials").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("notes").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("testAttempts").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("studyTasks").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("chatMessages").get());
});

test("StudentProfile: valid create & partial update succeed; cross-user & ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastTime(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Aarav Sharma",
      studentClass: "Class 10",
      board: "CBSE",
      preferredLanguage: "Hinglish",
      explanationLength: "Medium",
      darkMode: false,
      ttsEnabled: true,
      dailyGoalMinutes: 90,
      streakDays: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partial update matching StudyRepository.updateProfile
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Aarav S.",
      studentClass: "Class 11",
      board: "CBSE",
      preferredLanguage: "English",
      explanationLength: "Detailed",
      darkMode: true,
      ttsEnabled: true,
      dailyGoalMinutes: 120,
      updatedAt: pastTime(1000),
    })
  );

  // Immutable createdAt change fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastTime(500),
      updatedAt: pastTime(500),
    })
  );

  // Ghost field fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastTime(500),
    })
  );

  // Bob cannot read or modify Alice's profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hacked", updatedAt: pastTime(500) }));
});

test("Subjects, Materials, and Notes: Kotlin-mirrored payloads succeed; extra id & cross-user fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastTime(3000);

  // Subject
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("subjects").doc("subj_1").set({
      userId: ALICE_UID,
      name: "Physics",
      colorHex: "#1D3557",
      iconKey: "science",
      totalChapters: 12,
      completedChapters: 2,
      targetGrade: "A+",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("subjects").doc("subj_1").update({
      completedChapters: 3,
      updatedAt: pastTime(1000),
    })
  );

  // StudyMaterial (mirrors StudyRepository.saveMaterial without null fields or id)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("materials").doc("mat_1").set({
      userId: ALICE_UID,
      subjectId: "subj_1",
      subjectName: "Physics",
      chapterTitle: "Laws of Motion",
      title: "Newton's Three Laws",
      sourceType: "PHOTO",
      language: "English",
      explanationLength: "Medium",
      extractedSummary: "Covers inertia, F=ma, and action-reaction pairs.",
      stepByStepLesson: "Step 1: First law defines inertia...",
      importantPoints: ["F = m * a", "Action and reaction act on different bodies"],
      realLifeExamples: ["Seatbelts during sudden braking"],
      formulasAndTerms: ["F = ma", "p = mv"],
      diagramGuide: "Free body diagram showing normal and gravity forces.",
      completed: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject extra @DocumentId `id` field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("materials").doc("mat_2").set({
      id: "mat_2",
      userId: ALICE_UID,
      subjectName: "Physics",
      chapterTitle: "Optics",
      title: "Refraction",
      sourceType: "TEXT",
      language: "Hindi",
      explanationLength: "Short",
      extractedSummary: "Snell's law",
      stepByStepLesson: "Step 1...",
      importantPoints: [],
      realLifeExamples: [],
      formulasAndTerms: [],
      completed: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // SmartNote
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").set({
      userId: ALICE_UID,
      materialId: "mat_1",
      subjectName: "Physics",
      chapterTitle: "Laws of Motion",
      noteType: "FLASHCARDS",
      title: "Motion Flashcards",
      content: "1. What is inertia?",
      flashcardsJson: "[{\"front\":\"F=?\",\"back\":\"ma\"}]",
      handwritingFriendly: true,
      pinned: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob cannot list Alice's empty or populated subcollections
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("subjects").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("materials").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notes").get());

  // Alice list queries succeed
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("subjects").orderBy("name", "asc").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("materials").orderBy("createdAt", "desc").get());
});

test("TestAttempts, StudyTasks, and TeacherMessages: create, update, immutability, and future timestamp rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastTime(2000);

  // TestAttempt (immutable after create)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("testAttempts").doc("att_1").set({
      userId: ALICE_UID,
      mode: "QUIZ_COMPETITION",
      subjectName: "Mathematics",
      chapterTitle: "Quadratics",
      difficulty: "Medium",
      totalQuestions: 5,
      correctCount: 4,
      earnedMarks: 4,
      totalMarks: 5,
      accuracyPercent: 80,
      durationSeconds: 95,
      weakTopics: ["Discriminant"],
      reviewSummary: "Great work on factoring.",
      createdAt: ts,
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("testAttempts").doc("att_1").update({
      earnedMarks: 5,
    })
  );

  // StudyTask
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("studyTasks").doc("task_1").set({
      userId: ALICE_UID,
      subjectName: "Mathematics",
      title: "Revise Discriminant",
      taskType: "REVISION",
      scheduledDate: "Today",
      scheduledTime: "17:00",
      durationMinutes: 45,
      reminderEnabled: true,
      completed: false,
      notes: "Focus on nature of roots",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("studyTasks").doc("task_1").update({
      completed: true,
      updatedAt: pastTime(500),
    })
  );

  // TeacherMessage (tampered future timestamp fails)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("chatMessages").doc("msg_1").set({
      userId: ALICE_UID,
      role: "user",
      subjectName: "Science",
      language: "English",
      explanationLength: "Short",
      text: "Why is the sky blue?",
      hasAttachment: false,
      createdAt: ts,
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("chatMessages").doc("msg_future").set({
      userId: ALICE_UID,
      role: "user",
      subjectName: "Science",
      language: "English",
      explanationLength: "Short",
      text: "Future message",
      hasAttachment: false,
      createdAt: new Date(Date.now() + 60000),
    })
  );
});
