package com.example.data.repository

import com.example.base.FirestoreEmulatorTestBase
import com.example.data.model.AnimalType
import com.example.data.model.PostCategory
import com.example.data.model.ReportReason
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class SafePetRepositoryRuleTest : FirestoreEmulatorTestBase() {

  @Test
  fun ensureUserProfile_createsAndObservesFirestoreProfileForSignedInUser() = runBlocking {
    val uniqueEmail = "nuevo_${UUID.randomUUID().toString().take(8)}@safepet.test"
    val uid = signInTestUser(uniqueEmail)

    val repo = SafePetRepository(firestore, auth)
    withTimeout(DEFAULT_TIMEOUT_MS) {
      repo.ensureUserProfile("Camila Rojas", null).getOrThrow()
    }
    val profile = withTimeout(FLOW_TIMEOUT_MS) {
      repo.observeUserProfile(uid).first { it != null }
    }
    assertEquals("Camila Rojas", profile?.displayName)
  }

  @Test
  fun createPost_andObserveCommunityPosts_succeedsForSignedInUser() = runBlocking {
    signInTestUser(ALICE_EMAIL)
    val repo = SafePetRepository(firestore, auth)
    repo.ensureUserProfile("Ana", null).getOrThrow()

    val uniqueTitle = "Gatito perdido ${UUID.randomUUID().toString().take(6)}"
    val postId =
      withTimeout(DEFAULT_TIMEOUT_MS) {
        repo
          .createPost(
            category = PostCategory.LOST,
            animalType = AnimalType.CAT,
            title = uniqueTitle,
            description = "Gatito naranja con collar rojo visto cerca de la plaza.",
            latitude = -33.4372,
            longitude = -70.6506,
            locationLabel = "Plaza Italia",
            isManualLocation = true,
          )
          .getOrThrow()
      }
    assertTrue(postId.isNotBlank())

    val posts =
      withTimeout(FLOW_TIMEOUT_MS) {
        repo.observeCommunityPosts().first { list -> list.any { it.id == postId } }
      }
    val created = posts.first { it.id == postId }
    assertEquals(uniqueTitle, created.title)
    assertEquals(true, created.manualLocation)
  }

  @Test
  fun addComment_andReportPost_updatesCountsAndEnforcesIsolation() = runBlocking {
    signInTestUser(ALICE_EMAIL)
    val aliceRepo = SafePetRepository(firestore, auth)
    val postId =
      withTimeout(DEFAULT_TIMEOUT_MS) {
        aliceRepo
          .createPost(
            category = PostCategory.ABUSE,
            animalType = AnimalType.DOG,
            title = "Alerta de maltrato ${UUID.randomUUID().toString().take(6)}",
            description = "Perrito sin agua ni sombra en patio delantero.",
            latitude = -33.44,
            longitude = -70.65,
            locationLabel = "Av. Providencia 1200",
            isManualLocation = false,
          )
          .getOrThrow()
      }

    // Bob adds a comment and reports the post
    val bobUid = signInTestUser(BOB_EMAIL)
    val bobRepo = SafePetRepository(firestore, auth)

    val commentId =
      withTimeout(DEFAULT_TIMEOUT_MS) {
        bobRepo.addComment(postId, "active", "¿Ya se avisó al municipio?").getOrThrow()
      }
    assertTrue(commentId.isNotBlank())

    val comments =
      withTimeout(FLOW_TIMEOUT_MS) {
        bobRepo.observeComments(postId).first { list -> list.any { it.id == commentId } }
      }
    assertEquals("¿Ya se avisó al municipio?", comments.first { it.id == commentId }.text)

    val outcome =
      withTimeout(DEFAULT_TIMEOUT_MS) {
        bobRepo.reportPost(postId, ReportReason.WRONG_LOCATION, "La dirección no coincide.").getOrThrow()
      }
    assertTrue(outcome.reportId.isNotBlank())
    assertEquals(1L, outcome.newReportCount)
    assertEquals(false, outcome.movedToManualReview)

    // Duplicate report by same user is blocked
    val duplicateResult = withTimeout(DEFAULT_TIMEOUT_MS) {
      bobRepo.reportPost(postId, ReportReason.SPAM, null)
    }
    assertTrue(duplicateResult.isFailure)

    val reportedIds =
      withTimeout(FLOW_TIMEOUT_MS) {
        bobRepo.observeMyReportedPostIds(bobUid).first { it.contains(postId) }
      }
    assertTrue(reportedIds.contains(postId))

    // Four more distinct reporters bring reportCount to 5 (still visible with blurred media)
    val extraReporters = listOf("r2@safepet.test", "r3@safepet.test", "r4@safepet.test", "r5@safepet.test")
    extraReporters.forEach { email ->
      signInTestUser(email)
      val rRepo = SafePetRepository(firestore, auth)
      val extraOutcome = withTimeout(DEFAULT_TIMEOUT_MS) {
        rRepo.reportPost(postId, ReportReason.INAPPROPRIATE_CONTENT, null).getOrThrow()
      }
      assertEquals(false, extraOutcome.movedToManualReview)
    }

    // 6th distinct reporter exceeds 5 reports and moves post to under_review
    signInTestUser("r6@safepet.test")
    val sixthRepo = SafePetRepository(firestore, auth)
    val sixthOutcome = withTimeout(DEFAULT_TIMEOUT_MS) {
      sixthRepo.reportPost(postId, ReportReason.FRAUD_OR_SCAM, "Contenido fraudulento").getOrThrow()
    }
    assertEquals(6L, sixthOutcome.newReportCount)
    assertEquals(true, sixthOutcome.movedToManualReview)

    val remainingPosts = withTimeout(FLOW_TIMEOUT_MS) {
      sixthRepo.observeCommunityPosts().first { list -> list.none { it.id == postId } }
    }
    assertTrue(remainingPosts.none { it.id == postId })
  }

  @Test
  fun observeUserProfile_crossUserAccess_failsWithPermissionDenied() = runBlocking {
    val aliceUid = signInTestUser(ALICE_EMAIL)
    val aliceRepo = SafePetRepository(firestore, auth)
    withTimeout(DEFAULT_TIMEOUT_MS) { aliceRepo.ensureUserProfile("Alice", null).getOrThrow() }

    signInTestUser(BOB_EMAIL)
    val bobRepo = SafePetRepository(firestore, auth)

    var thrown: Throwable? = null
    try {
      withTimeout(FLOW_TIMEOUT_MS) { bobRepo.observeUserProfile(aliceUid).first() }
    } catch (e: Throwable) {
      thrown = e
    }
    val firestoreException = thrown?.unwrapFirestoreException()
    assertNotNull("Expected FirebaseFirestoreException for cross-user profile read", firestoreException)
    assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, firestoreException?.code)
  }

  @Test
  fun fetchPosts_unauthenticated_failsWithPermissionDenied() = runBlocking {
    auth.signOut()
    val repo = SafePetRepository(firestore, auth)
    val result = withTimeout(DEFAULT_TIMEOUT_MS) { repo.fetchRecentActivePostsOnce() }
    assertTrue(result.isFailure)
  }

  @Test
  fun updatePost_andUpdateAdoption_persistEditedFieldsAndMedia() = runBlocking {
    signInTestUser(ALICE_EMAIL)
    val postRepo = SafePetRepository(firestore, auth)
    val adoptionRepo = AdoptionRepository(firestore, auth)

    val postId =
      withTimeout(DEFAULT_TIMEOUT_MS) {
        postRepo
          .createPost(
            category = PostCategory.LOST,
            animalType = AnimalType.DOG,
            title = "Perrito perdido original",
            description = "Descripción original antes de editar.",
            latitude = -33.4372,
            longitude = -70.6506,
            locationLabel = "Plaza Italia",
            isManualLocation = false,
            mediaType = "image",
            mediaBase64 = "b3JpZ2luYWxfaW1hZ2U=",
          )
          .getOrThrow()
      }

    withTimeout(DEFAULT_TIMEOUT_MS) {
      postRepo
        .updatePost(
          postId = postId,
          category = PostCategory.FOUND,
          animalType = AnimalType.CAT,
          title = "Gatito encontrado editado",
          description = "Descripción actualizada con imagen nueva.",
          status = "resolved",
          latitude = -33.4410,
          longitude = -70.6520,
          locationLabel = "Barrio Bellavista",
          isManualLocation = true,
          mediaType = "none",
          mediaBase64 = null,
          thumbnailBase64 = null,
        )
        .getOrThrow()
    }

    val updatedPost =
      withTimeout(FLOW_TIMEOUT_MS) {
        postRepo.observeCommunityPosts().first { list ->
          list.any { it.id == postId && it.title == "Gatito encontrado editado" }
        }.first { it.id == postId }
      }
    assertEquals("found", updatedPost.category)
    assertEquals("cat", updatedPost.animalType)
    assertEquals("resolved", updatedPost.status)
    assertEquals("none", updatedPost.mediaType)
    assertEquals(null, updatedPost.mediaBase64)

    val adoptionId =
      withTimeout(DEFAULT_TIMEOUT_MS) {
        adoptionRepo
          .createAdoption(
            petName = "Simón",
            animalType = com.example.data.model.AdoptionAnimalType.DOG,
            sex = com.example.data.model.PetSex.MALE,
            ageGroup = com.example.data.model.PetAgeGroup.PUPPY,
            size = com.example.data.model.PetSize.SMALL,
            breed = "Mestizo",
            description = "Cachorro juguetón buscando familia.",
            vaccinated = false,
            sterilized = false,
            latitude = -33.4372,
            longitude = -70.6506,
            locationLabel = "Santiago Centro",
            isManualLocation = false,
            photoBase64 = "cGhvdG9fMQ==",
          )
          .getOrThrow()
      }

    withTimeout(DEFAULT_TIMEOUT_MS) {
      adoptionRepo
        .updateAdoption(
          adoptionId = adoptionId,
          petName = "Simón Editado",
          animalType = com.example.data.model.AdoptionAnimalType.DOG,
          sex = com.example.data.model.PetSex.MALE,
          ageGroup = com.example.data.model.PetAgeGroup.YOUNG,
          size = com.example.data.model.PetSize.MEDIUM,
          breed = null,
          description = "Descripción actualizada con nueva foto y vacunas.",
          vaccinated = true,
          sterilized = true,
          status = "available",
          latitude = -33.4500,
          longitude = -70.6600,
          locationLabel = "Providencia",
          isManualLocation = true,
          photoBase64 = "cGhvdG9fMg==",
        )
        .getOrThrow()
    }

    val updatedAdoption =
      withTimeout(FLOW_TIMEOUT_MS) {
        adoptionRepo.observeAdoptions().first { list ->
          list.any { it.id == adoptionId && it.petName == "Simón Editado" }
        }.first { it.id == adoptionId }
      }
    assertEquals("young", updatedAdoption.ageGroup)
    assertEquals("medium", updatedAdoption.size)
    assertEquals(null, updatedAdoption.breed)
    assertEquals(true, updatedAdoption.vaccinated)
    assertEquals(true, updatedAdoption.sterilized)
    assertEquals("cGhvdG9fMg==", updatedAdoption.photoBase64)
  }

  private companion object {
    const val ALICE_EMAIL = "alice_safepet@test.com"
    const val BOB_EMAIL = "bob_safepet@test.com"
    const val DEFAULT_TIMEOUT_MS = 5000L
    const val FLOW_TIMEOUT_MS = 4000L
  }
}
