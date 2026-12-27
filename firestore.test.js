const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_1";
const BOB_UID = "bob_uid_2";
const EVE_UID = "eve_uid_3";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validTimestamp() {
  return new Date(Date.now() - 1000);
}

function validAdoptionPayload(authorId = ALICE_UID) {
  const ts = validTimestamp();
  return {
    authorId,
    authorName: "Camila",
    petName: "Luna",
    animalType: "cat",
    sex: "female",
    ageGroup: "young",
    size: "small",
    breed: "Mestiza",
    description: "Gatita muy cariñosa busca hogar definitivo en Santiago.",
    vaccinated: true,
    sterilized: true,
    status: "available",
    latitude: -33.4372,
    longitude: -70.6506,
    locationLabel: "Providencia, Santiago",
    manualLocation: false,
    photoBase64: "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJ",
    commentCount: 0,
    reportCount: 0,
    createdAt: ts,
    updatedAt: ts,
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

test("Unauthenticated users cannot read or write adoptions or private chats", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("adoptions").where("status", "in", ["available", "adopted"]).get()
  );
  await assertFails(
    unauthDb.collection("adoptions").doc("adopt_1").set(validAdoptionPayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("adoption_chats").where("participantIds", "array-contains", ALICE_UID).get()
  );
});

test("Adoption lifecycle: author creates, community comments, author marks adopted, invalid fields rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { name: "Camila" }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { name: "Mateo" }).firestore();

  // Create valid adoption post (without @DocumentId `id`)
  await assertSucceeds(
    aliceDb.collection("adoptions").doc("adopt_1").set(validAdoptionPayload(ALICE_UID))
  );

  // Reject ghost `id` field
  await assertFails(
    aliceDb.collection("adoptions").doc("adopt_ghost").set({
      ...validAdoptionPayload(ALICE_UID),
      id: "adopt_ghost",
    })
  );

  // Reject author spoofing
  await assertFails(
    bobDb.collection("adoptions").doc("adopt_spoof").set(validAdoptionPayload(ALICE_UID))
  );

  // Community query matching SafePetRepository
  await assertSucceeds(
    bobDb.collection("adoptions").where("status", "in", ["available", "adopted"]).get()
  );

  // Unfiltered adoption_chats query fails; unfiltered adoptions query fails (includes removed docs)
  await assertFails(bobDb.collection("adoptions").get());

  // Bob posts a comment and increments commentCount atomically
  const commentBatch = bobDb.batch();
  commentBatch.set(
    bobDb.collection("adoptions").doc("adopt_1").collection("comments").doc("c_1"),
    {
      adoptionId: "adopt_1",
      adoptionStatus: "available",
      authorId: BOB_UID,
      authorName: "Mateo",
      text: "¿Se lleva bien con otros gatos?",
      createdAt: validTimestamp(),
    }
  );
  commentBatch.update(bobDb.collection("adoptions").doc("adopt_1"), {
    commentCount: 1,
    lastCommentId: "c_1",
    updatedAt: validTimestamp(),
  });
  await assertSucceeds(commentBatch.commit());

  // Matching Kotlin comment query
  await assertSucceeds(
    bobDb
      .collection("adoptions")
      .doc("adopt_1")
      .collection("comments")
      .where("adoptionStatus", "in", ["available", "adopted"])
      .get()
  );

  // Bob cannot mark Alice's pet as adopted
  await assertFails(
    bobDb.collection("adoptions").doc("adopt_1").update({
      status: "adopted",
      updatedAt: validTimestamp(),
    })
  );

  // Alice marks Luna as adopted
  await assertSucceeds(
    aliceDb.collection("adoptions").doc("adopt_1").update({
      status: "adopted",
      updatedAt: validTimestamp(),
    })
  );

  // Author Alice can still correct text or traits after adoption, whereas Bob cannot
  await assertSucceeds(
    aliceDb.collection("adoptions").doc("adopt_1").update({
      petName: "Luna Renombrada",
      updatedAt: validTimestamp(),
    })
  );
  await assertFails(
    bobDb.collection("adoptions").doc("adopt_1").update({
      petName: "Intruso",
      updatedAt: validTimestamp(),
    })
  );
});

test("Private DM chats: strict participant isolation between adopter, owner, and outsider Eve", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { name: "Camila" }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { name: "Mateo" }).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID, { name: "Eve" }).firestore();

  await assertSucceeds(
    aliceDb.collection("adoptions").doc("adopt_1").set(validAdoptionPayload(ALICE_UID))
  );

  const chatId = `adopt_1_${BOB_UID}`;
  const chatTs = validTimestamp();

  // Owner cannot create a DM with herself
  await assertFails(
    aliceDb.collection("adoption_chats").doc(`adopt_1_${ALICE_UID}`).set({
      adoptionId: "adopt_1",
      petName: "Luna",
      animalType: "cat",
      ownerId: ALICE_UID,
      ownerName: "Camila",
      adopterId: ALICE_UID,
      adopterName: "Camila",
      participantIds: [ALICE_UID, ALICE_UID],
      lastMessage: "",
      lastSenderId: "",
      messageCount: 0,
      createdAt: chatTs,
      updatedAt: chatTs,
    })
  );

  // Adopter Bob can check non-existent deterministic chatId before creating, outsider Eve cannot
  await assertSucceeds(bobDb.collection("adoption_chats").doc(chatId).get());
  await assertFails(eveDb.collection("adoption_chats").doc(chatId).get());

  // Adopter Bob creates private chat with adoption owner Alice
  await assertSucceeds(
    bobDb.collection("adoption_chats").doc(chatId).set({
      adoptionId: "adopt_1",
      petName: "Luna",
      animalType: "cat",
      ownerId: ALICE_UID,
      ownerName: "Camila",
      adopterId: BOB_UID,
      adopterName: "Mateo",
      participantIds: [ALICE_UID, BOB_UID],
      lastMessage: "",
      lastSenderId: "",
      messageCount: 0,
      createdAt: chatTs,
      updatedAt: chatTs,
    })
  );

  // Bob sends first private message atomically
  const msg1Batch = bobDb.batch();
  msg1Batch.set(
    bobDb.collection("adoption_chats").doc(chatId).collection("messages").doc("m_1"),
    {
      chatId,
      senderId: BOB_UID,
      senderName: "Mateo",
      participantIds: [ALICE_UID, BOB_UID],
      text: "Hola! Vivo cerca y me encantaría conocer a Luna.",
      createdAt: validTimestamp(),
    }
  );
  msg1Batch.update(bobDb.collection("adoption_chats").doc(chatId), {
    lastMessage: "Hola! Vivo cerca y me encantaría conocer a Luna.",
    lastSenderId: BOB_UID,
    messageCount: 1,
    updatedAt: validTimestamp(),
  });
  await assertSucceeds(msg1Batch.commit());

  // Alice replies privately
  const msg2Batch = aliceDb.batch();
  msg2Batch.set(
    aliceDb.collection("adoption_chats").doc(chatId).collection("messages").doc("m_2"),
    {
      chatId,
      senderId: ALICE_UID,
      senderName: "Camila",
      participantIds: [ALICE_UID, BOB_UID],
      text: "¡Claro! Podemos coordinar para mañana por la tarde.",
      createdAt: validTimestamp(),
    }
  );
  msg2Batch.update(aliceDb.collection("adoption_chats").doc(chatId), {
    lastMessage: "¡Claro! Podemos coordinar para mañana por la tarde.",
    lastSenderId: ALICE_UID,
    messageCount: 2,
    updatedAt: validTimestamp(),
  });
  await assertSucceeds(msg2Batch.commit());

  // Participants can query their chats & messages
  await assertSucceeds(
    aliceDb.collection("adoption_chats").where("participantIds", "array-contains", ALICE_UID).get()
  );
  await assertSucceeds(
    aliceDb
      .collection("adoption_chats")
      .doc(chatId)
      .collection("messages")
      .where("participantIds", "array-contains", ALICE_UID)
      .get()
  );

  // Unfiltered list on adoption_chats or messages MUST fail
  await assertFails(aliceDb.collection("adoption_chats").get());
  await assertFails(aliceDb.collection("adoption_chats").doc(chatId).collection("messages").get());

  // Outsider Eve CANNOT read the chat, list messages, inject a message, or spoof participantIds
  await assertFails(eveDb.collection("adoption_chats").doc(chatId).get());
  await assertFails(
    eveDb
      .collection("adoption_chats")
      .doc(chatId)
      .collection("messages")
      .where("participantIds", "array-contains", ALICE_UID)
      .get()
  );
  await assertFails(
    eveDb
      .collection("adoption_chats")
      .doc(chatId)
      .collection("messages")
      .where("participantIds", "array-contains", EVE_UID)
      .get()
  );
  await assertFails(
    eveDb.collection("adoption_chats").doc(chatId).collection("messages").doc("m_eve").set({
      chatId,
      senderId: EVE_UID,
      senderName: "Eve",
      participantIds: [ALICE_UID, EVE_UID],
      text: "Intrusión",
      createdAt: validTimestamp(),
    })
  );
});

function validPetPostPayload(authorId = ALICE_UID) {
  const ts = validTimestamp();
  return {
    authorId,
    authorName: "Camila",
    category: "lost",
    animalType: "dog",
    title: "Perrito perdido cerca del parque",
    description: "Perrito mediano con collar azul visto hace poco.",
    status: "active",
    latitude: -33.4372,
    longitude: -70.6506,
    locationLabel: "Parque Forestal",
    manualLocation: false,
    mediaType: "image",
    mediaBase64: "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJ",
    commentCount: 0,
    reportCount: 0,
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Moderation: pet_posts reporting prevents self-report/duplicates and hides post into under_review after >5 reports", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { name: "Camila" }).firestore();
  const postId = "post_mod_1";
  await assertSucceeds(
    aliceDb.collection("pet_posts").doc(postId).set(validPetPostPayload(ALICE_UID))
  );

  // Author Alice cannot report her own post
  const selfBatch = aliceDb.batch();
  selfBatch.set(aliceDb.collection("post_reports").doc(`post_${postId}_${ALICE_UID}`), {
    postId,
    reporterId: ALICE_UID,
    reason: "spam",
    status: "pending",
    createdAt: validTimestamp(),
  });
  selfBatch.update(aliceDb.collection("pet_posts").doc(postId), {
    reportCount: 1,
    updatedAt: validTimestamp(),
  });
  await assertFails(selfBatch.commit());

  // Arbitrary report ID (non-deterministic) must fail
  const bobDb = testEnv.authenticatedContext(BOB_UID, { name: "Mateo" }).firestore();
  await assertSucceeds(bobDb.collection("post_reports").doc(`post_${postId}_${BOB_UID}`).get());
  await assertFails(bobDb.collection("post_reports").doc(`post_${postId}_${ALICE_UID}`).get());
  await assertFails(
    bobDb.collection("post_reports").doc("random_report_id").set({
      postId,
      reporterId: BOB_UID,
      reason: "inappropriate_content",
      status: "pending",
      createdAt: validTimestamp(),
    })
  );

  // 5 distinct reporters keep status active (images are blurred at >=1 report)
  const fiveReporters = ["rep_u1", "rep_u2", "rep_u3", "rep_u4", "rep_u5"];
  for (let i = 0; i < fiveReporters.length; i++) {
    const uid = fiveReporters[i];
    const db = testEnv.authenticatedContext(uid).firestore();
    const batch = db.batch();
    batch.set(db.collection("post_reports").doc(`post_${postId}_${uid}`), {
      postId,
      reporterId: uid,
      reason: "inappropriate_content",
      status: "pending",
      createdAt: validTimestamp(),
    });
    batch.update(db.collection("pet_posts").doc(postId), {
      reportCount: i + 1,
      updatedAt: validTimestamp(),
    });
    await assertSucceeds(batch.commit());
  }

  // Same reporter cannot report twice with the deterministic ID
  const rep1Db = testEnv.authenticatedContext("rep_u1").firestore();
  await assertFails(
    rep1Db.collection("post_reports").doc(`post_${postId}_rep_u1`).set({
      postId,
      reporterId: "rep_u1",
      reason: "spam",
      status: "pending",
      createdAt: validTimestamp(),
    })
  );

  // At 5 -> 6 reports, keeping status 'active' MUST fail; must transition to 'under_review'
  const rep6Db = testEnv.authenticatedContext("rep_u6").firestore();
  await assertFails(
    rep6Db.collection("pet_posts").doc(postId).update({
      reportCount: 6,
      updatedAt: validTimestamp(),
    })
  );

  const sixthBatch = rep6Db.batch();
  sixthBatch.set(rep6Db.collection("post_reports").doc(`post_${postId}_rep_u6`), {
    postId,
    reporterId: "rep_u6",
    reason: "fraud_or_scam",
    details: "Publicación fraudulenta",
    status: "pending",
    createdAt: validTimestamp(),
  });
  sixthBatch.update(rep6Db.collection("pet_posts").doc(postId), {
    reportCount: 6,
    status: "under_review",
    updatedAt: validTimestamp(),
  });
  await assertSucceeds(sixthBatch.commit());

  // Once under_review (>5 reports), non-author cannot read it directly and community query excludes it
  await assertFails(bobDb.collection("pet_posts").doc(postId).get());
  const communitySnap = await assertSucceeds(
    bobDb.collection("pet_posts").where("status", "in", ["active", "resolved"]).get()
  );
  if (communitySnap.docs.some((d) => d.id === postId)) {
    throw new Error("under_review post should not appear in community query");
  }
});

test("Moderation: adoptions reporting keeps <=5 visible and moves >5 to under_review", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { name: "Camila" }).firestore();
  const adoptionId = "adopt_mod_1";
  await assertSucceeds(
    aliceDb.collection("adoptions").doc(adoptionId).set(validAdoptionPayload(ALICE_UID))
  );

  const reporters = ["ar_1", "ar_2", "ar_3", "ar_4", "ar_5"];
  for (let i = 0; i < reporters.length; i++) {
    const uid = reporters[i];
    const db = testEnv.authenticatedContext(uid).firestore();
    const batch = db.batch();
    batch.set(db.collection("adoption_reports").doc(`adopt_${adoptionId}_${uid}`), {
      adoptionId,
      reporterId: uid,
      reason: "fraud_or_scam",
      status: "pending",
      createdAt: validTimestamp(),
    });
    batch.update(db.collection("adoptions").doc(adoptionId), {
      reportCount: i + 1,
      updatedAt: validTimestamp(),
    });
    await assertSucceeds(batch.commit());
  }

  // Still visible to community at 5 reports (with reportCount = 5 for blurring)
  const bobDb = testEnv.authenticatedContext(BOB_UID, { name: "Mateo" }).firestore();
  const visibleAtFive = await assertSucceeds(
    bobDb.collection("adoptions").where("status", "in", ["available", "adopted"]).get()
  );
  if (!visibleAtFive.docs.some((d) => d.id === adoptionId && d.data().reportCount === 5)) {
    throw new Error("Adoption with 5 reports should still be listed with reportCount === 5");
  }

  // 6th report triggers under_review
  const sixthDb = testEnv.authenticatedContext("ar_6").firestore();
  const sixthBatch = sixthDb.batch();
  sixthBatch.set(sixthDb.collection("adoption_reports").doc(`adopt_${adoptionId}_ar_6`), {
    adoptionId,
    reporterId: "ar_6",
    reason: "inappropriate_content",
    status: "pending",
    createdAt: validTimestamp(),
  });
  sixthBatch.update(sixthDb.collection("adoptions").doc(adoptionId), {
    reportCount: 6,
    status: "under_review",
    updatedAt: validTimestamp(),
  });
  await assertSucceeds(sixthBatch.commit());

  await assertFails(bobDb.collection("adoptions").doc(adoptionId).get());
  const visibleAfterSix = await assertSucceeds(
    bobDb.collection("adoptions").where("status", "in", ["available", "adopted"]).get()
  );
  if (visibleAfterSix.docs.some((d) => d.id === adoptionId)) {
    throw new Error("under_review adoption should be hidden from community query");
  }
});

test("Author editing: creators can edit text, location, traits, and media on pet_posts and adoptions; non-authors and under_review edits fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { name: "Camila" }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { name: "Mateo" }).firestore();

  // 1. PetPost editing
  const postId = "post_edit_1";
  await assertSucceeds(
    aliceDb.collection("pet_posts").doc(postId).set(validPetPostPayload(ALICE_UID))
  );

  // Author updates text, category, location, and replaces mediaBase64
  await assertSucceeds(
    aliceDb.collection("pet_posts").doc(postId).update({
      category: "found",
      animalType: "cat",
      title: "Gatito encontrado actualizado",
      description: "Descripción corregida con calle exacta y nuevo collar.",
      latitude: -33.441,
      longitude: -70.652,
      locationLabel: "Barrio Yungay",
      manualLocation: true,
      mediaType: "image",
      mediaBase64: "bmV3X2ltYWdlX2Jhc2U2NA==",
      updatedAt: validTimestamp(),
    })
  );

  // Author removes media completely
  await assertSucceeds(
    aliceDb.collection("pet_posts").doc(postId).update({
      mediaType: "none",
      mediaBase64: null,
      thumbnailBase64: null,
      updatedAt: validTimestamp(),
    })
  );

  // Non-author Bob cannot edit Alice's post
  await assertFails(
    bobDb.collection("pet_posts").doc(postId).update({
      title: "Cambio malicioso",
      updatedAt: validTimestamp(),
    })
  );

  // Author cannot tamper with reportCount, commentCount, or set under_review directly
  await assertFails(
    aliceDb.collection("pet_posts").doc(postId).update({
      commentCount: 99,
      updatedAt: validTimestamp(),
    })
  );
  await assertFails(
    aliceDb.collection("pet_posts").doc(postId).update({
      status: "under_review",
      updatedAt: validTimestamp(),
    })
  );

  // 2. Adoption editing
  const adoptionId = "adopt_edit_1";
  await assertSucceeds(
    aliceDb.collection("adoptions").doc(adoptionId).set(validAdoptionPayload(ALICE_UID))
  );

  // Author updates pet details, health, photo, and clears optional breed
  await assertSucceeds(
    aliceDb.collection("adoptions").doc(adoptionId).update({
      petName: "Luna Estrella",
      animalType: "dog",
      sex: "female",
      ageGroup: "adult",
      size: "medium",
      breed: null,
      description: "Perrita muy noble, recién vacunada y buscando familia.",
      vaccinated: true,
      sterilized: false,
      latitude: -33.445,
      longitude: -70.648,
      locationLabel: "Ñuñoa, Santiago",
      manualLocation: true,
      photoBase64: "dXBkYXRlZF9waG90b19iYXNlNjQ=",
      updatedAt: validTimestamp(),
    })
  );

  // Non-author cannot edit adoption photo or text
  await assertFails(
    bobDb.collection("adoptions").doc(adoptionId).update({
      photoBase64: "ZmFrZV9waG90bw==",
      updatedAt: validTimestamp(),
    })
  );

  // Move post to under_review (>5 reports) and verify author CANNOT edit or reactivate it
  for (let i = 1; i <= 6; i++) {
    const uid = `rev_${i}`;
    const uDb = testEnv.authenticatedContext(uid).firestore();
    const batch = uDb.batch();
    batch.set(uDb.collection("post_reports").doc(`post_${postId}_${uid}`), {
      postId,
      reporterId: uid,
      reason: "spam",
      status: "pending",
      createdAt: validTimestamp(),
    });
    const postUpdate = { reportCount: i, updatedAt: validTimestamp() };
    if (i > 5) postUpdate.status = "under_review";
    batch.update(uDb.collection("pet_posts").doc(postId), postUpdate);
    await assertSucceeds(batch.commit());
  }

  await assertFails(
    aliceDb.collection("pet_posts").doc(postId).update({
      title: "Intento de editar en revisión",
      status: "active",
      updatedAt: validTimestamp(),
    })
  );
});

test("Public profiles: signed-in single get allowed, directory listing denied, owner-only writes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { name: "Camila" }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { name: "Mateo" }).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = validTimestamp();

  // Owner creates public profile
  await assertSucceeds(
    aliceDb.collection("public_profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Camila",
      photoUrl: "https://example.com/camila.jpg",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Another signed-in user can read single profile when tapping user name
  await assertSucceeds(bobDb.collection("public_profiles").doc(ALICE_UID).get());

  // Unauthenticated read or open directory listing fails
  await assertFails(unauthDb.collection("public_profiles").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("public_profiles").get());

  // Bob cannot spoof or overwrite Alice's public profile
  await assertFails(
    bobDb.collection("public_profiles").doc(ALICE_UID).update({
      displayName: "Hack",
      updatedAt: validTimestamp(),
    })
  );
});

test("Direct chats: text-only enforcement, participant isolation, and block/unblock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { name: "Camila" }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { name: "Mateo" }).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID, { name: "Eve" }).firestore();

  const sortedUids = [ALICE_UID, BOB_UID].sort();
  const chatId = `${sortedUids[0]}__${sortedUids[1]}`;
  const ts = validTimestamp();

  // Non-existent deterministic chatId check succeeds for participants, fails for outsider
  await assertSucceeds(bobDb.collection("direct_chats").doc(chatId).get());
  await assertFails(eveDb.collection("direct_chats").doc(chatId).get());

  // Create general private chat
  await assertSucceeds(
    bobDb.collection("direct_chats").doc(chatId).set({
      user1Id: sortedUids[0],
      user1Name: "Camila",
      user2Id: sortedUids[1],
      user2Name: "Mateo",
      participantIds: sortedUids,
      lastMessage: "",
      lastSenderId: "",
      messageCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Send valid text-only message atomically
  const msg1Batch = bobDb.batch();
  msg1Batch.set(
    bobDb.collection("direct_chats").doc(chatId).collection("messages").doc("dm_1"),
    {
      chatId,
      senderId: BOB_UID,
      senderName: "Mateo",
      participantIds: sortedUids,
      text: "Te comparto mi teléfono por aquí para coordinar.",
      createdAt: validTimestamp(),
    }
  );
  msg1Batch.update(bobDb.collection("direct_chats").doc(chatId), {
    lastMessage: "Te comparto mi teléfono por aquí para coordinar.",
    lastSenderId: BOB_UID,
    messageCount: 1,
    updatedAt: validTimestamp(),
  });
  await assertSucceeds(msg1Batch.commit());

  // Sending image/video fields in private chat MUST be rejected (text-only policy)
  await assertFails(
    aliceDb.collection("direct_chats").doc(chatId).collection("messages").doc("dm_media").set({
      chatId,
      senderId: ALICE_UID,
      senderName: "Camila",
      participantIds: sortedUids,
      text: "Mira esta foto",
      imageBase64: "fake_image",
      createdAt: validTimestamp(),
    })
  );
  await assertFails(
    aliceDb.collection("direct_chats").doc(chatId).collection("messages").doc("dm_video").set({
      chatId,
      senderId: ALICE_UID,
      senderName: "Camila",
      participantIds: sortedUids,
      text: "Video",
      mediaType: "video",
      createdAt: validTimestamp(),
    })
  );

  // Outsider Eve cannot read or message
  await assertFails(eveDb.collection("direct_chats").doc(chatId).get());
  await assertFails(
    eveDb.collection("direct_chats").doc(chatId).collection("messages")
      .where("participantIds", "array-contains", ALICE_UID).get()
  );

  // Alice blocks Bob
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("blocked_users").doc(BOB_UID).set({
      blockerId: ALICE_UID,
      blockedUserId: BOB_UID,
      blockedUserName: "Mateo",
      createdAt: validTimestamp(),
    })
  );

  // Outsider or blocked user cannot read Alice's block list
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("blocked_users").get()
  );

  // While blocked, neither Bob nor Alice can send messages in that chat
  const blockedBatch = bobDb.batch();
  blockedBatch.set(
    bobDb.collection("direct_chats").doc(chatId).collection("messages").doc("dm_blocked"),
    {
      chatId,
      senderId: BOB_UID,
      senderName: "Mateo",
      participantIds: sortedUids,
      text: "¿Sigues ahí?",
      createdAt: validTimestamp(),
    }
  );
  blockedBatch.update(bobDb.collection("direct_chats").doc(chatId), {
    lastMessage: "¿Sigues ahí?",
    lastSenderId: BOB_UID,
    messageCount: 2,
    updatedAt: validTimestamp(),
  });
  await assertFails(blockedBatch.commit());

  // Unblocking restores messaging
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("blocked_users").doc(BOB_UID).delete()
  );
  const unblockedBatch = aliceDb.batch();
  unblockedBatch.set(
    aliceDb.collection("direct_chats").doc(chatId).collection("messages").doc("dm_2"),
    {
      chatId,
      senderId: ALICE_UID,
      senderName: "Camila",
      participantIds: sortedUids,
      text: "Disculpa, ya desbloqueé el chat.",
      createdAt: validTimestamp(),
    }
  );
  unblockedBatch.update(aliceDb.collection("direct_chats").doc(chatId), {
    lastMessage: "Disculpa, ya desbloqueé el chat.",
    lastSenderId: ALICE_UID,
    messageCount: 2,
    updatedAt: validTimestamp(),
  });
  await assertSucceeds(unblockedBatch.commit());
});

test("User chat reports: spam, offensive messages, and sexual content allowed; self-reports and tampering denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { name: "Camila" }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { name: "Mateo" }).firestore();

  // Valid reports for spam, offensive, sexual_content
  for (const reason of ["spam_advertising", "offensive_messages", "sexual_content"]) {
    await assertSucceeds(
      aliceDb.collection("user_reports").doc(`rep_${reason}`).set({
        reporterId: ALICE_UID,
        reportedUserId: BOB_UID,
        reportedUserName: "Mateo",
        chatId: `${ALICE_UID}__${BOB_UID}`,
        messageExcerpt: "Mensaje reportado",
        reason,
        details: "Detalles del reporte",
        status: "pending",
        createdAt: validTimestamp(),
      })
    );
  }

  // Self-report must fail
  await assertFails(
    aliceDb.collection("user_reports").doc("rep_self").set({
      reporterId: ALICE_UID,
      reportedUserId: ALICE_UID,
      reportedUserName: "Camila",
      reason: "spam_advertising",
      status: "pending",
      createdAt: validTimestamp(),
    })
  );

  // Reporter can list own reports, Bob cannot list Alice's reports or modify them
  await assertSucceeds(
    aliceDb.collection("user_reports").where("reporterId", "==", ALICE_UID).get()
  );
  await assertFails(
    bobDb.collection("user_reports").where("reporterId", "==", ALICE_UID).get()
  );
  await assertFails(
    aliceDb.collection("user_reports").doc("rep_spam_advertising").delete()
  );
});

test("Security hardening: report inflation, duplicate adoption chat IDs, mediaType mismatch, mismatched comment status, and non-HTTPS photoUrl rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { name: "Camila" }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { name: "Mateo" }).firestore();
  const ts = validTimestamp();

  // Setup valid post & adoption
  const postId = "post_sec_1";
  const adoptionId = "adopt_sec_1";
  await assertSucceeds(
    aliceDb.collection("pet_posts").doc(postId).set(validPetPostPayload(ALICE_UID))
  );
  await assertSucceeds(
    aliceDb.collection("adoptions").doc(adoptionId).set(validAdoptionPayload(ALICE_UID))
  );

  // 1. Standalone reportCount inflation WITHOUT creating report doc MUST fail
  await assertFails(
    bobDb.collection("pet_posts").doc(postId).update({
      reportCount: 1,
      updatedAt: validTimestamp(),
    })
  );
  await assertFails(
    bobDb.collection("adoptions").doc(adoptionId).update({
      reportCount: 1,
      updatedAt: validTimestamp(),
    })
  );

  // 2. Non-deterministic adoption_chats ID MUST fail
  await assertFails(
    bobDb.collection("adoption_chats").doc("arbitrary_duplicate_chat_id").set({
      adoptionId,
      petName: "Luna",
      animalType: "cat",
      ownerId: ALICE_UID,
      ownerName: "Camila",
      adopterId: BOB_UID,
      adopterName: "Mateo",
      participantIds: [ALICE_UID, BOB_UID],
      lastMessage: "",
      lastSenderId: "",
      messageCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 3. pet_posts with mediaType 'none' and non-null mediaBase64 MUST fail
  await assertFails(
    aliceDb.collection("pet_posts").doc("post_bad_media").set({
      ...validPetPostPayload(ALICE_UID),
      mediaType: "none",
      mediaBase64: "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJ",
    })
  );

  // 4. Mismatched comment postStatus / adoptionStatus MUST fail
  const badPostComment = bobDb.batch();
  badPostComment.set(
    bobDb.collection("pet_posts").doc(postId).collection("comments").doc("c_bad"),
    {
      postId,
      postStatus: "resolved",
      authorId: BOB_UID,
      authorName: "Mateo",
      text: "Estado falso",
      createdAt: validTimestamp(),
    }
  );
  badPostComment.update(bobDb.collection("pet_posts").doc(postId), {
    commentCount: 1,
    lastCommentId: "c_bad",
    updatedAt: validTimestamp(),
  });
  await assertFails(badPostComment.commit());

  const badAdoptComment = bobDb.batch();
  badAdoptComment.set(
    bobDb.collection("adoptions").doc(adoptionId).collection("comments").doc("c_bad"),
    {
      adoptionId,
      adoptionStatus: "adopted",
      authorId: BOB_UID,
      authorName: "Mateo",
      text: "Estado falso",
      createdAt: validTimestamp(),
    }
  );
  badAdoptComment.update(bobDb.collection("adoptions").doc(adoptionId), {
    commentCount: 1,
    lastCommentId: "c_bad",
    updatedAt: validTimestamp(),
  });
  await assertFails(badAdoptComment.commit());

  // 5. Non-HTTPS photoUrl rejected on public_profiles and users
  await assertFails(
    aliceDb.collection("public_profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Camila",
      photoUrl: "http://insecure.example.com/pic.jpg",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("public_profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Camila",
      photoUrl: "javascript:alert(1)",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("public_profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Camila",
      photoUrl: "https://example.com/camila.jpg",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Lifecycle & R2 readiness: author can extend and purge expired media; non-author denied; active adoption requires photo; external URLs require https", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { name: "Camila" }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { name: "Mateo" }).firestore();
  const ts = validTimestamp();
  const futureExp = new Date(Date.now() + 14 * 24 * 60 * 60 * 1000);
  const extendedExp = new Date(Date.now() + 21 * 24 * 60 * 60 * 1000);

  // Create post with lifecycle + storageProvider fields
  await assertSucceeds(
    aliceDb.collection("pet_posts").doc("post_life_1").set({
      ...validPetPostPayload(ALICE_UID),
      storageProvider: "firestore",
      expiresAt: futureExp,
      extensionCount: 0,
    })
  );

  // Non-author Bob cannot extend or purge Alice's post
  await assertFails(
    bobDb.collection("pet_posts").doc("post_life_1").update({
      expiresAt: extendedExp,
      extensionCount: 1,
      updatedAt: validTimestamp(),
    })
  );

  // Author Alice extends +7 days
  await assertSucceeds(
    aliceDb.collection("pet_posts").doc("post_life_1").update({
      expiresAt: extendedExp,
      extensionCount: 1,
      updatedAt: validTimestamp(),
    })
  );

  // Author Alice closes expired post and purges inline media
  await assertSucceeds(
    aliceDb.collection("pet_posts").doc("post_life_1").update({
      status: "resolved",
      mediaType: "none",
      mediaBase64: null,
      thumbnailBase64: null,
      mediaPurgedAt: validTimestamp(),
      updatedAt: validTimestamp(),
    })
  );

  // Adoption with empty photoBase64 while available MUST fail (without photoUrl)
  await assertFails(
    aliceDb.collection("adoptions").doc("adopt_empty_avail").set({
      ...validAdoptionPayload(ALICE_UID),
      photoBase64: "",
      storageProvider: "firestore",
      expiresAt: futureExp,
      extensionCount: 0,
    })
  );

  // Valid adoption with R2-ready https photoUrl and empty inline photoBase64 succeeds
  await assertSucceeds(
    aliceDb.collection("adoptions").doc("adopt_r2_ready").set({
      ...validAdoptionPayload(ALICE_UID),
      photoBase64: "",
      photoUrl: "https://media.safepet.example/adoptions/luna.webp",
      storageProvider: "r2",
      expiresAt: futureExp,
      extensionCount: 0,
    })
  );

  // Non-https photoUrl MUST fail
  await assertFails(
    aliceDb.collection("adoptions").doc("adopt_bad_url").set({
      ...validAdoptionPayload(ALICE_UID),
      photoBase64: "",
      photoUrl: "http://insecure.example/luna.webp",
      storageProvider: "r2",
    })
  );

  // Available adoption closed & purged as adopted with empty photoBase64 succeeds
  await assertSucceeds(
    aliceDb.collection("adoptions").doc("adopt_life_1").set({
      ...validAdoptionPayload(ALICE_UID),
      storageProvider: "firestore",
      expiresAt: futureExp,
      extensionCount: 0,
    })
  );
  await assertSucceeds(
    aliceDb.collection("adoptions").doc("adopt_life_1").update({
      status: "adopted",
      photoBase64: "",
      mediaPurgedAt: validTimestamp(),
      updatedAt: validTimestamp(),
    })
  );
});

test("Audit #1 media bounds: image/video require payload or https url and enforce tightened base64 caps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { name: "Camila" }).firestore();
  const oversized250k = "a".repeat(250001);

  // Image without mediaBase64 or mediaUrl MUST fail
  await assertFails(
    aliceDb.collection("pet_posts").doc("post_img_empty").set({
      ...validPetPostPayload(ALICE_UID),
      mediaType: "image",
      mediaBase64: null,
    })
  );

  // Video without thumbnailBase64 or thumbnailUrl MUST fail
  await assertFails(
    aliceDb.collection("pet_posts").doc("post_vid_nothumb").set({
      ...validPetPostPayload(ALICE_UID),
      mediaType: "video",
      mediaBase64: "AAAA",
      thumbnailBase64: null,
    })
  );

  // Valid video with thumbnailBase64 succeeds
  await assertSucceeds(
    aliceDb.collection("pet_posts").doc("post_vid_ok").set({
      ...validPetPostPayload(ALICE_UID),
      mediaType: "video",
      mediaBase64: "AAAA",
      thumbnailBase64: "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJ",
    })
  );

  // Valid image with HTTPS mediaUrl and no inline base64 succeeds
  await assertSucceeds(
    aliceDb.collection("pet_posts").doc("post_img_url").set({
      ...validPetPostPayload(ALICE_UID),
      mediaType: "image",
      mediaBase64: null,
      mediaUrl: "https://media.safepet.example/posts/kai.webp",
      storageProvider: "r2",
    })
  );

  // Oversized image base64 (> 250KB) MUST fail on both pet_posts and adoptions
  await assertFails(
    aliceDb.collection("pet_posts").doc("post_img_big").set({
      ...validPetPostPayload(ALICE_UID),
      mediaType: "image",
      mediaBase64: oversized250k,
    })
  );
  await assertFails(
    aliceDb.collection("adoptions").doc("adopt_img_big").set({
      ...validAdoptionPayload(ALICE_UID),
      photoBase64: oversized250k,
    })
  );
});

test("Audit #2 anti-impersonation: token-bound author/sender names, reserved profile names blocked, peer names verified", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { name: "Camila" }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { name: "Mateo" }).firestore();
  const noNameDb = testEnv.authenticatedContext("noname_uid").firestore();
  const ts = validTimestamp();

  // Setup valid post, adoption, and public profile for Alice
  await assertSucceeds(
    aliceDb.collection("pet_posts").doc("post_imp_1").set(validPetPostPayload(ALICE_UID))
  );
  await assertSucceeds(
    aliceDb.collection("adoptions").doc("adopt_imp_1").set(validAdoptionPayload(ALICE_UID))
  );
  await assertSucceeds(
    aliceDb.collection("public_profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Cami Providencia",
      photoUrl: "https://example.com/camila.jpg",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reserved staff terms blocked on users and public_profiles
  for (const reserved of ["SafePet Admin", "Moderador", "Soporte", "Staff Oficial"]) {
    await assertFails(
      bobDb.collection("public_profiles").doc(BOB_UID).set({
        userId: BOB_UID,
        displayName: reserved,
        createdAt: ts,
        updatedAt: ts,
      })
    );
    await assertFails(
      bobDb.collection("users").doc(BOB_UID).set({
        userId: BOB_UID,
        displayName: reserved,
        notificationsEnabled: true,
        alertRadiusKm: 5,
        createdAt: ts,
        updatedAt: ts,
      })
    );
  }

  // Legitimate custom nickname on users succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Cami Providencia",
      notificationsEnabled: true,
      alertRadiusKm: 5,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Impersonation rejected on pet_posts and adoptions create
  await assertFails(
    aliceDb.collection("pet_posts").doc("post_spoof_name").set({
      ...validPetPostPayload(ALICE_UID),
      authorName: "Mateo",
    })
  );
  await assertFails(
    aliceDb.collection("adoptions").doc("adopt_spoof_name").set({
      ...validAdoptionPayload(ALICE_UID),
      authorName: "SafePet Admin",
    })
  );

  // Impersonation rejected on pet_posts comment and adoptions comment
  const spoofPostComment = bobDb.batch();
  spoofPostComment.set(
    bobDb.collection("pet_posts").doc("post_imp_1").collection("comments").doc("c_imp_1"),
    {
      postId: "post_imp_1",
      postStatus: "active",
      authorId: BOB_UID,
      authorName: "Camila",
      text: "Soy Camila falsa",
      createdAt: validTimestamp(),
    }
  );
  spoofPostComment.update(bobDb.collection("pet_posts").doc("post_imp_1"), {
    commentCount: 1,
    lastCommentId: "c_imp_1",
    updatedAt: validTimestamp(),
  });
  await assertFails(spoofPostComment.commit());

  const spoofAdoptComment = bobDb.batch();
  spoofAdoptComment.set(
    bobDb.collection("adoptions").doc("adopt_imp_1").collection("comments").doc("c_imp_a1"),
    {
      adoptionId: "adopt_imp_1",
      adoptionStatus: "available",
      authorId: BOB_UID,
      authorName: "SafePet Admin",
      text: "Soy admin falso",
      createdAt: validTimestamp(),
    }
  );
  spoofAdoptComment.update(bobDb.collection("adoptions").doc("adopt_imp_1"), {
    commentCount: 1,
    lastCommentId: "c_imp_a1",
    updatedAt: validTimestamp(),
  });
  await assertFails(spoofAdoptComment.commit());

  // Spoofed adopterName or ownerName on adoption_chats MUST fail
  const adoptChatId = `adopt_imp_1_${BOB_UID}`;
  await assertFails(
    bobDb.collection("adoption_chats").doc(adoptChatId).set({
      adoptionId: "adopt_imp_1",
      petName: "Luna",
      animalType: "cat",
      ownerId: ALICE_UID,
      ownerName: "Camila",
      adopterId: BOB_UID,
      adopterName: "SafePet Admin",
      participantIds: [ALICE_UID, BOB_UID],
      lastMessage: "",
      lastSenderId: "",
      messageCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    bobDb.collection("adoption_chats").doc(adoptChatId).set({
      adoptionId: "adopt_imp_1",
      petName: "Luna",
      animalType: "cat",
      ownerId: ALICE_UID,
      ownerName: "Dueña Falsa",
      adopterId: BOB_UID,
      adopterName: "Mateo",
      participantIds: [ALICE_UID, BOB_UID],
      lastMessage: "",
      lastSenderId: "",
      messageCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Create valid adoption chat, then verify spoofed message senderName fails
  await assertSucceeds(
    bobDb.collection("adoption_chats").doc(adoptChatId).set({
      adoptionId: "adopt_imp_1",
      petName: "Luna",
      animalType: "cat",
      ownerId: ALICE_UID,
      ownerName: "Camila",
      adopterId: BOB_UID,
      adopterName: "Mateo",
      participantIds: [ALICE_UID, BOB_UID],
      lastMessage: "",
      lastSenderId: "",
      messageCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  const spoofAdoptMsg = bobDb.batch();
  spoofAdoptMsg.set(
    bobDb.collection("adoption_chats").doc(adoptChatId).collection("messages").doc("m_spoof"),
    {
      chatId: adoptChatId,
      senderId: BOB_UID,
      senderName: "Camila",
      participantIds: [ALICE_UID, BOB_UID],
      text: "Mensaje suplantado",
      createdAt: validTimestamp(),
    }
  );
  spoofAdoptMsg.update(bobDb.collection("adoption_chats").doc(adoptChatId), {
    lastMessage: "Mensaje suplantado",
    lastSenderId: BOB_UID,
    messageCount: 1,
    updatedAt: validTimestamp(),
  });
  await assertFails(spoofAdoptMsg.commit());

  // Direct chat: wrong caller name AND wrong peer name (vs public_profiles) MUST fail
  const sortedUids = [ALICE_UID, BOB_UID].sort();
  const dmId = `${sortedUids[0]}__${sortedUids[1]}`;
  await assertFails(
    bobDb.collection("direct_chats").doc(dmId).set({
      user1Id: sortedUids[0],
      user1Name: "Cami Providencia",
      user2Id: sortedUids[1],
      user2Name: "SafePet Admin",
      participantIds: sortedUids,
      lastMessage: "",
      lastSenderId: "",
      messageCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    bobDb.collection("direct_chats").doc(dmId).set({
      user1Id: sortedUids[0],
      user1Name: "Nombre Inventado",
      user2Id: sortedUids[1],
      user2Name: "Mateo",
      participantIds: sortedUids,
      lastMessage: "",
      lastSenderId: "",
      messageCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    bobDb.collection("direct_chats").doc(dmId).set({
      user1Id: sortedUids[0],
      user1Name: "Cami Providencia",
      user2Id: sortedUids[1],
      user2Name: "Mateo",
      participantIds: sortedUids,
      lastMessage: "",
      lastSenderId: "",
      messageCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  const spoofDmMsg = bobDb.batch();
  spoofDmMsg.set(
    bobDb.collection("direct_chats").doc(dmId).collection("messages").doc("dm_spoof"),
    {
      chatId: dmId,
      senderId: BOB_UID,
      senderName: "Camila",
      participantIds: sortedUids,
      text: "Mensaje directo suplantado",
      createdAt: validTimestamp(),
    }
  );
  spoofDmMsg.update(bobDb.collection("direct_chats").doc(dmId), {
    lastMessage: "Mensaje directo suplantado",
    lastSenderId: BOB_UID,
    messageCount: 1,
    updatedAt: validTimestamp(),
  });
  await assertFails(spoofDmMsg.commit());

  // User without token.name can only post as "Amante Animal"
  await assertFails(
    noNameDb.collection("pet_posts").doc("post_noname_bad").set({
      ...validPetPostPayload("noname_uid"),
      authorName: "Mateo",
    })
  );
  await assertSucceeds(
    noNameDb.collection("pet_posts").doc("post_noname_ok").set({
      ...validPetPostPayload("noname_uid"),
      authorName: "Amante Animal",
    })
  );
});

test("Audit #3 comment counters: standalone inflation, missing/fake/reused/foreign lastCommentId rejected; valid atomic batch succeeds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { name: "Camila" }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { name: "Mateo" }).firestore();

  const postId = "post_cnt_1";
  const adoptId = "adopt_cnt_1";
  await assertSucceeds(
    aliceDb.collection("pet_posts").doc(postId).set(validPetPostPayload(ALICE_UID))
  );
  await assertSucceeds(
    aliceDb.collection("adoptions").doc(adoptId).set(validAdoptionPayload(ALICE_UID))
  );

  // Standalone counter inflation without creating a comment MUST fail
  await assertFails(
    bobDb.collection("pet_posts").doc(postId).update({
      commentCount: 1,
      updatedAt: validTimestamp(),
    })
  );
  await assertFails(
    bobDb.collection("adoptions").doc(adoptId).update({
      commentCount: 1,
      updatedAt: validTimestamp(),
    })
  );

  // Fake lastCommentId not created in the same batch MUST fail
  await assertFails(
    bobDb.collection("pet_posts").doc(postId).update({
      commentCount: 1,
      lastCommentId: "fake_id_1",
      updatedAt: validTimestamp(),
    })
  );
  await assertFails(
    bobDb.collection("adoptions").doc(adoptId).update({
      commentCount: 1,
      lastCommentId: "fake_id_2",
      updatedAt: validTimestamp(),
    })
  );

  // Valid atomic batch succeeds on pet_posts
  const okPostBatch = bobDb.batch();
  okPostBatch.set(
    bobDb.collection("pet_posts").doc(postId).collection("comments").doc("pc_1"),
    {
      postId,
      postStatus: "active",
      authorId: BOB_UID,
      authorName: "Mateo",
      text: "Lo vi cerca del metro!",
      createdAt: validTimestamp(),
    }
  );
  okPostBatch.update(bobDb.collection("pet_posts").doc(postId), {
    commentCount: 1,
    lastCommentId: "pc_1",
    updatedAt: validTimestamp(),
  });
  await assertSucceeds(okPostBatch.commit());

  // Reusing already-existing lastCommentId MUST fail
  await assertFails(
    bobDb.collection("pet_posts").doc(postId).update({
      commentCount: 2,
      lastCommentId: "pc_1",
      updatedAt: validTimestamp(),
    })
  );

  // Alice trying to bump counter while pointing to Bob's new comment MUST fail
  const hijackBatch = aliceDb.batch();
  hijackBatch.set(
    aliceDb.collection("pet_posts").doc(postId).collection("comments").doc("pc_bob_spoof"),
    {
      postId,
      postStatus: "active",
      authorId: BOB_UID,
      authorName: "Mateo",
      text: "Spoof",
      createdAt: validTimestamp(),
    }
  );
  hijackBatch.update(aliceDb.collection("pet_posts").doc(postId), {
    commentCount: 2,
    lastCommentId: "pc_bob_spoof",
    updatedAt: validTimestamp(),
  });
  await assertFails(hijackBatch.commit());

  // Valid atomic batch succeeds on adoptions
  const okAdoptBatch = bobDb.batch();
  okAdoptBatch.set(
    bobDb.collection("adoptions").doc(adoptId).collection("comments").doc("ac_1"),
    {
      adoptionId: adoptId,
      adoptionStatus: "available",
      authorId: BOB_UID,
      authorName: "Mateo",
      text: "¿Sigue disponible?",
      createdAt: validTimestamp(),
    }
  );
  okAdoptBatch.update(bobDb.collection("adoptions").doc(adoptId), {
    commentCount: 1,
    lastCommentId: "ac_1",
    updatedAt: validTimestamp(),
  });
  await assertSucceeds(okAdoptBatch.commit());

  // Reusing existing commentId on adoptions MUST fail
  await assertFails(
    bobDb.collection("adoptions").doc(adoptId).update({
      commentCount: 2,
      lastCommentId: "ac_1",
      updatedAt: validTimestamp(),
    })
  );
});
