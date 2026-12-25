package com.example.data.storage

import com.google.firebase.firestore.FieldValue

/**
 * Abstracción de almacenamiento multimedia para publicaciones de SafePet.
 *
 * Hoy utiliza [FirestoreInlineMediaStorage] (WebP/MP4 compactos en base64 dentro del documento).
 * Cuando se incorpore Cloudflare R2, basta crear una implementación `CloudflareR2MediaStorage`
 * que solicite URLs firmadas temporales a un Cloudflare Worker autenticado con Firebase Auth
 * (nunca incluir claves de R2 en el APK) y escriba `storageProvider = "r2"` junto con
 * `mediaUrl` / `thumbnailUrl` / `photoUrl`.
 */
interface MediaStorageProvider {
  val providerId: String

  fun postMediaCreateFields(
    mediaType: String,
    mediaBase64: String?,
    thumbnailBase64: String?,
    mediaUrl: String? = null,
    thumbnailUrl: String? = null,
  ): Map<String, Any>

  fun postMediaUpdateFields(
    mediaType: String,
    mediaBase64: String?,
    thumbnailBase64: String?,
    mediaUrl: String? = null,
    thumbnailUrl: String? = null,
  ): Map<String, Any>

  fun postMediaPurgeFields(): Map<String, Any>

  fun adoptionPhotoCreateFields(
    photoBase64: String,
    photoUrl: String? = null,
  ): Map<String, Any>

  fun adoptionPhotoPurgeFields(): Map<String, Any>
}

object FirestoreInlineMediaStorage : MediaStorageProvider {

  override val providerId: String = PROVIDER_FIRESTORE

  override fun postMediaCreateFields(
    mediaType: String,
    mediaBase64: String?,
    thumbnailBase64: String?,
    mediaUrl: String?,
    thumbnailUrl: String?,
  ): Map<String, Any> = buildMap {
    put("mediaType", mediaType)
    put("storageProvider", providerId)
    if (mediaType != "none") {
      mediaBase64?.takeIf { it.isNotEmpty() }?.let { put("mediaBase64", it) }
      thumbnailBase64?.takeIf { it.isNotEmpty() }?.let { put("thumbnailBase64", it) }
      mediaUrl?.takeIf { it.startsWith("https://") }?.let { put("mediaUrl", it) }
      thumbnailUrl?.takeIf { it.startsWith("https://") }?.let { put("thumbnailUrl", it) }
    }
  }

  override fun postMediaUpdateFields(
    mediaType: String,
    mediaBase64: String?,
    thumbnailBase64: String?,
    mediaUrl: String?,
    thumbnailUrl: String?,
  ): Map<String, Any> = buildMap {
    put("mediaType", mediaType)
    put("storageProvider", providerId)
    if (mediaType == "none") {
      put("mediaBase64", FieldValue.delete())
      put("thumbnailBase64", FieldValue.delete())
      put("mediaUrl", FieldValue.delete())
      put("thumbnailUrl", FieldValue.delete())
    } else {
      put("mediaBase64", mediaBase64?.takeIf { it.isNotEmpty() } ?: FieldValue.delete())
      put("thumbnailBase64", thumbnailBase64?.takeIf { it.isNotEmpty() } ?: FieldValue.delete())
      put("mediaUrl", mediaUrl?.takeIf { it.startsWith("https://") } ?: FieldValue.delete())
      put("thumbnailUrl", thumbnailUrl?.takeIf { it.startsWith("https://") } ?: FieldValue.delete())
    }
  }

  override fun postMediaPurgeFields(): Map<String, Any> = mapOf(
    "mediaType" to "none",
    "mediaBase64" to FieldValue.delete(),
    "thumbnailBase64" to FieldValue.delete(),
    "mediaUrl" to FieldValue.delete(),
    "thumbnailUrl" to FieldValue.delete(),
    "mediaPurgedAt" to FieldValue.serverTimestamp(),
  )

  override fun adoptionPhotoCreateFields(
    photoBase64: String,
    photoUrl: String?,
  ): Map<String, Any> = buildMap {
    put("photoBase64", photoBase64)
    put("storageProvider", providerId)
    photoUrl?.takeIf { it.startsWith("https://") }?.let { put("photoUrl", it) }
  }

  override fun adoptionPhotoPurgeFields(): Map<String, Any> = mapOf(
    "photoBase64" to "",
    "photoUrl" to FieldValue.delete(),
    "mediaPurgedAt" to FieldValue.serverTimestamp(),
  )

  const val PROVIDER_FIRESTORE = "firestore"
  const val PROVIDER_R2 = "r2"
}
