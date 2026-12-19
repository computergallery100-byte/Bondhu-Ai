const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_user_123";
const BOB_UID = "bob_user_456";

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated user cannot read or write any Bondhu AI collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Hacker",
      language: "bn",
      themeMode: "dark",
      voiceLanguage: "bn-BD",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("conversations").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("reports").get()
  );
});

test("Owner can create, read, partially update, and delete user profile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(
    profileRef.set({
      userId: ALICE_UID,
      displayName: "Rahim Ahmed",
      email: "rahim@example.com",
      language: "bn",
      themeMode: "dark",
      voiceLanguage: "bn-BD",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(profileRef.get());

  await assertSucceeds(
    profileRef.update({
      language: "en",
      themeMode: "light",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field
  await assertFails(
    profileRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    profileRef.update({
      displayName: "Future User",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  await assertSucceeds(profileRef.delete());
});

test("Owner can create, list, rename, message, report, and delete conversation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const convRef = aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1");

  await assertSucceeds(
    convRef.set({
      userId: ALICE_UID,
      title: "বাংলা রচনা সাহায্য",
      toolType: "chat",
      preview: "একটি সুন্দর রচনা লিখো",
      messageCount: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Exact repository list query
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .orderBy("updatedAt", "desc")
      .get()
  );

  // Rename conversation (partial update)
  await assertSucceeds(
    convRef.update({
      title: "নতুন শিরোনাম",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject @DocumentId `id` field inside document payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_bad").set({
      id: "conv_bad",
      userId: ALICE_UID,
      title: "Bad Doc",
      toolType: "chat",
      preview: "",
      messageCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject immutable toolType change
  await assertFails(
    convRef.update({
      toolType: "pdf",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Add message (matches Kotlin ChatMessage map)
  const msgRef = convRef.collection("messages").doc("msg_1");
  await assertSucceeds(
    msgRef.set({
      userId: ALICE_UID,
      role: "user",
      content: "আমাকে বাংলাদেশের ইতিহাস বলো",
      hasAttachment: false,
      errorFlag: false,
      createdAt: created,
    })
  );

  await assertSucceeds(
    convRef.collection("messages").orderBy("createdAt", "asc").get()
  );

  // Update assistant response content
  const assistantRef = convRef.collection("messages").doc("msg_2");
  await assertSucceeds(
    assistantRef.set({
      userId: ALICE_UID,
      role: "assistant",
      content: "প্রাচীন বাংলা...",
      hasAttachment: false,
      errorFlag: false,
      createdAt: new Date(Date.now() - 2000),
    })
  );
  await assertSucceeds(
    assistantRef.update({
      content: "প্রাচীন বাংলা সমৃদ্ধ ইতিহাসের অধিকারী।",
      errorFlag: false,
    })
  );

  // Create safety report
  const reportRef = aliceDb.collection("users").doc(ALICE_UID).collection("reports").doc("rep_1");
  await assertSucceeds(
    reportRef.set({
      userId: ALICE_UID,
      conversationId: "conv_1",
      messageSnippet: "Some response text",
      reason: "Inaccurate information",
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // Reports cannot be modified after creation
  await assertFails(reportRef.update({ reason: "Tampered" }));

  // Owner deletes report, messages, and conversation
  await assertSucceeds(reportRef.delete());
  await assertSucceeds(msgRef.delete());
  await assertSucceeds(assistantRef.delete());
  await assertSucceeds(convRef.delete());
});

test("Cross-user isolation: Alice cannot read or modify Bob's data", async () => {
  const created = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      language: "en",
      themeMode: "dark",
      voiceLanguage: "en-US",
      createdAt: created,
      updatedAt: created,
    });
    await db.collection("users").doc(BOB_UID).collection("conversations").doc("bob_conv").set({
      userId: BOB_UID,
      title: "Bob Private Chat",
      toolType: "chat",
      preview: "Secret",
      messageCount: 1,
      createdAt: created,
      updatedAt: created,
    });
    await db
      .collection("users")
      .doc(BOB_UID)
      .collection("conversations")
      .doc("bob_conv")
      .collection("messages")
      .doc("bob_msg")
      .set({
        userId: BOB_UID,
        role: "user",
        content: "Private message",
        hasAttachment: false,
        errorFlag: false,
        createdAt: created,
      });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).update({ displayName: "Hacked" }));
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("conversations").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("conversations").doc("bob_conv").delete()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("conversations")
      .doc("bob_conv")
      .collection("messages")
      .get()
  );
});

test("Empty subcollection list succeeds for owner", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").get()
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("empty_conv")
      .collection("messages")
      .get()
  );
});
