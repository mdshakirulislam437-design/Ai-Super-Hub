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

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validAliceProfile(now = new Date(Date.now() - 2000)) {
  return {
    uid: ALICE_UID,
    displayName: "Alice Rahman",
    email: "alice@example.com",
    photoUrl: "",
    appLanguageCode: "en",
    aiResponseLanguageCode: "auto",
    themePreference: "dark",
    subscriptionStatus: "free",
    emailVerified: true,
    createdAt: now,
    updatedAt: now,
  };
}

function validConversation(now = new Date(Date.now() - 2000)) {
  return {
    title: "Kotlin Coroutines Guide",
    lastMessage: "How does StateFlow work?",
    messageCount: 2,
    selectedModel: "auto",
    selectedProvider: "gemini",
    language: "en",
    isPinned: false,
    isArchived: false,
    createdAt: now,
    updatedAt: now,
  };
}

function validMessage(now = new Date(Date.now() - 1000)) {
  return {
    clientMessageId: "msg_uuid_1",
    role: "user",
    content: "How does StateFlow work?",
    model: "Auto",
    attachments: [{ name: "notes.pdf", mimeType: "application/pdf", sizeBytes: 1024 }],
    status: "sent",
    isDemoResponse: false,
    timestamp: now,
  };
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

test("Unauthenticated users cannot read, list, or write profiles, conversations, or messages", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("conversations").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("conv_1")
      .set(validConversation())
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("conv_1")
      .collection("messages")
      .doc("msg_1")
      .set(validMessage())
  );
});

test("Authenticated owner can CRUD own profile, conversations, and messages", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(profileRef.set(validAliceProfile()));
  await assertSucceeds(profileRef.get());

  // Empty conversation list succeeds
  await assertSucceeds(profileRef.collection("conversations").get());

  // Create conversation
  const convRef = profileRef.collection("conversations").doc("conv_1");
  await assertSucceeds(convRef.set(validConversation()));
  await assertSucceeds(convRef.get());

  // Pin, rename, archive update preserving createdAt
  await assertSucceeds(
    convRef.update({
      title: "Renamed Kotlin Guide",
      isPinned: true,
      isArchived: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Create and update message
  const msgRef = convRef.collection("messages").doc("msg_uuid_1");
  await assertSucceeds(msgRef.set(validMessage()));
  await assertSucceeds(convRef.collection("messages").get());
  await assertSucceeds(msgRef.update({ content: "Updated prompt content" }));

  // Delete message & conversation
  await assertSucceeds(msgRef.delete());
  await assertSucceeds(convRef.delete());
  await assertSucceeds(profileRef.delete());
});

test("Rejects cross-user conversation/message access, immutable edits, and invalid payloads", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set(validAliceProfile());
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("conv_1")
      .set(validConversation());
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("conv_1")
      .collection("messages")
      .doc("msg_uuid_1")
      .set(validMessage());
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Cross-user conversation & message isolation
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("conversations").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("conv_1")
      .update({ title: "Hijacked" })
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("conv_1")
      .collection("messages")
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("conv_1")
      .collection("messages")
      .doc("msg_uuid_1")
      .delete()
  );

  // Immutable createdAt and message role/timestamp protection
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("conv_1")
      .update({
        createdAt: new Date(Date.now() - 100),
        updatedAt: new Date(Date.now() - 100),
      })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("conv_1")
      .collection("messages")
      .doc("msg_uuid_1")
      .update({ role: "assistant" })
  );

  // Invalid role or extra @DocumentId 'id' rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("conv_2")
      .set({ ...validConversation(), id: "conv_2" })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("conv_1")
      .collection("messages")
      .doc("msg_bad")
      .set({ ...validMessage(), role: "admin" })
  );
});

function validImageHistory(now = new Date(Date.now() - 1500)) {
  return {
    prompt: "Minimalist geometric fox logo",
    provider: "gemini",
    model: "imagen-3.0-generate-002",
    storageRef: "/api/v1/images/assets/img_1",
    imageType: "generate",
    aspectRatio: "square",
    style: "minimalist",
    mimeType: "image/png",
    isFavorite: false,
    createdAt: now,
    updatedAt: now,
  };
}

test("Image history subcollection enforces ownership, bounded storageRef, and favorite updates", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("images").get()
  );

  const imgRef = aliceDb.collection("users").doc(ALICE_UID).collection("images").doc("img_1");
  await assertSucceeds(imgRef.set(validImageHistory()));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("images").get());

  // Favorite toggle succeeds
  await assertSucceeds(
    imgRef.update({
      isFavorite: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject oversized base64/binary blob in storageRef
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("images")
      .doc("img_blob")
      .set({ ...validImageHistory(), storageRef: "data:image/png;base64," + "A".repeat(600) })
  );

  // Reject cross-user read or delete
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("images").doc("img_1").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("images").doc("img_1").delete()
  );

  await assertSucceeds(imgRef.delete());
});

function validVideoProject(now = new Date(Date.now() - 1500)) {
  return {
    ownerId: ALICE_UID,
    title: "Product Launch Teaser",
    projectType: "text_to_video",
    thumbnailUri: "content://media/external/images/media/42",
    aspectRatio: "16:9",
    projectStatus: "draft",
    videoClips: [],
    imageClips: [],
    audioTracks: [],
    textLayers: [],
    transitions: [],
    effects: [],
    exportSettings: { resolution: "1080p", fps: 30, format: "mp4" },
    duration: 0,
    createdAt: now,
    updatedAt: now,
  };
}

test("Video projects subcollection enforces ownership, bounded thumbnailUri, immutable createdAt, and CRUD", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("videoProjects").get()
  );

  const projRef = aliceDb.collection("users").doc(ALICE_UID).collection("videoProjects").doc("vp_1");
  await assertSucceeds(projRef.set(validVideoProject()));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("videoProjects").get());

  // Rename and aspect ratio update preserving ownerId & createdAt succeeds
  await assertSucceeds(
    projRef.update({
      title: "Product Launch Teaser v2",
      aspectRatio: "9:16",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject changing ownerId or createdAt
  await assertFails(
    projRef.update({
      ownerId: BOB_UID,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    projRef.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject oversized thumbnailUri / inline binary payload
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("videoProjects")
      .doc("vp_blob")
      .set({ ...validVideoProject(), thumbnailUri: "data:video/mp4;base64," + "A".repeat(600) })
  );

  // Reject cross-user read, write, or delete
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("videoProjects").doc("vp_1").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("videoProjects").doc("vp_1").delete()
  );

  await assertSucceeds(projRef.delete());
});

function validVideoGeneration(now = new Date(Date.now() - 1500)) {
  return {
    generationId: "vg_1",
    userId: ALICE_UID,
    projectId: "vp_1",
    provider: "gemini",
    model: "veo-2.0-generate-001",
    generationType: "text_to_video",
    prompt: "Golden hour drone shot gliding over lush misty hills",
    sourceImage: "",
    generatedVideoUri: "/api/v1/videos/assets/vg_1",
    thumbnailUri: "",
    aspectRatio: "16:9",
    duration: 6,
    status: "completed",
    isDemo: false,
    createdAt: now,
    updatedAt: now,
  };
}

test("Video generations subcollection enforces ownership, bounded URIs, immutable createdAt, and CRUD", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("videoGenerations").get()
  );

  const genRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("videoGenerations")
    .doc("vg_1");
  await assertSucceeds(genRef.set(validVideoGeneration()));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("videoGenerations").get()
  );

  // Status & project linking update succeeds when userId and createdAt preserved
  await assertSucceeds(
    genRef.update({
      projectId: "vp_2",
      status: "completed",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Reject oversized inline video blob in generatedVideoUri
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("videoGenerations")
      .doc("vg_blob")
      .set({
        ...validVideoGeneration(),
        generationId: "vg_blob",
        generatedVideoUri: "data:video/mp4;base64," + "A".repeat(600),
      })
  );

  // Reject cross-user read or delete
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("videoGenerations").doc("vg_1").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("videoGenerations").doc("vg_1").delete()
  );

  await assertSucceeds(genRef.delete());
});

test("Uploaded files subcollection blocks dangerous extensions/MIME types and enforces strict owner isolation", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  const validFile = {
    fileId: "file_1",
    ownerId: ALICE_UID,
    fileName: "report.pdf",
    serverFileName: "srv_abc123.pdf",
    mimeType: "application/pdf",
    sizeBytes: 2048,
    scanStatus: "validated",
    createdAt: now,
  };

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("files").get());
  const fileRef = aliceDb.collection("users").doc(ALICE_UID).collection("files").doc("file_1");
  await assertSucceeds(fileRef.set(validFile));

  // Dangerous extension or MIME rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("files").doc("file_bad").set({
      ...validFile,
      fileId: "file_bad",
      fileName: "payload.pdf.exe",
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("files").doc("file_html").set({
      ...validFile,
      fileId: "file_html",
      fileName: "xss.html",
      mimeType: "text/html",
    })
  );

  // Cross-user read/delete blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("files").doc("file_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("files").doc("file_1").delete());

  await assertSucceeds(fileRef.delete());
});

test("User profile rules enforce owner-only access, strict field validation, immutable fields, and unexpected-field rejection", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).set({
      ...validAliceProfile(),
      uid: BOB_UID,
      email: "bob@example.com",
    });
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const aliceRef = aliceDb.collection("users").doc(ALICE_UID);

  // Public access to private user profiles denied
  await assertFails(unauthDb.collection("users").doc(BOB_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validAliceProfile()));

  // Listing /users collection denied even for authenticated users
  await assertFails(aliceDb.collection("users").get());

  // Cross-user profile read, create, update, delete denied
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).update({ displayName: "Hacked Bob" }));
  await assertFails(aliceDb.collection("users").doc(BOB_UID).delete());

  // Unexpected fields, non-free subscriptionStatus, invalid photoUrl, and future timestamps rejected on create
  await assertFails(
    aliceRef.set({ ...validAliceProfile(), isAdmin: true })
  );
  await assertFails(
    aliceRef.set({ ...validAliceProfile(), role: "admin" })
  );
  await assertFails(
    aliceRef.set({ ...validAliceProfile(), id: ALICE_UID })
  );
  await assertFails(
    aliceRef.set({ ...validAliceProfile(), subscriptionStatus: "premium_monthly" })
  );
  await assertFails(
    aliceRef.set({ ...validAliceProfile(), photoUrl: "http://insecure.example.com/avatar.png" })
  );
  await assertFails(
    aliceRef.set({ ...validAliceProfile(), displayName: "" })
  );
  await assertFails(
    aliceRef.set({ ...validAliceProfile(), uid: BOB_UID })
  );
  await assertFails(
    aliceRef.set({ ...validAliceProfile(), createdAt: new Date(Date.now() + 60000) })
  );

  // Valid owner create & partial profile update succeed
  await assertSucceeds(aliceRef.set(validAliceProfile()));
  await assertSucceeds(
    aliceRef.update({
      displayName: "Alice R.",
      appLanguageCode: "bn",
      themePreference: "light",
      photoUrl: "https://lh3.googleusercontent.com/a/avatar",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Privilege escalation, immutable uid/createdAt mutation, or unexpected ghost field update rejected
  await assertFails(
    aliceRef.update({
      subscriptionStatus: "premium_monthly",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    aliceRef.update({
      uid: BOB_UID,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    aliceRef.update({
      createdAt: new Date(Date.now() - 200),
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    aliceRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Server-managed admin, admins, adminLogs, payments, credits, subscriptions, securityEvents, backups, and unlisted paths deny all client access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  for (const col of [
    "admin",
    "admins",
    "adminLogs",
    "payments",
    "credits",
    "subscriptions",
    "securityEvents",
    "backups",
    "publicSettings",
  ]) {
    await assertFails(aliceDb.collection(col).doc("doc_1").get());
    await assertFails(aliceDb.collection(col).doc("doc_1").set({ tampered: true }));
    await assertFails(unauthDb.collection(col).get());
  }
});


