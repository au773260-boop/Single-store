package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class StoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")
    }

    fun isCurrentUserAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.email == ADMIN_EMAIL && user.isEmailVerified
    }

    fun observeApps(includeDrafts: Boolean): Flow<List<StoreApp>> = flow {
        val uid = requireUserId()
        val path = "storeApps"
        val query = if (includeDrafts && isCurrentUserAdmin()) {
            db.collection("storeApps")
        } else {
            db.collection("storeApps").whereEqualTo("published", true)
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StoreApp::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeFavorites(userId: String): Flow<List<FavoriteApp>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch for favorites observation." }
        val path = "users/$uid/favorites"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("favorites")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FavoriteApp::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeReviews(appId: String): Flow<List<AppReview>> = flow {
        val uid = requireUserId()
        require(appId.isNotBlank()) { "App ID must not be blank" }
        val path = "storeApps/$appId/reviews"
        emitAll(
            db.collection("storeApps")
                .document(appId)
                .collection("reviews")
                .whereEqualTo("visible", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AppReview::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createApp(
        title: String,
        tagline: String,
        description: String,
        developerName: String,
        category: AppCategory,
        version: String,
        sizeLabel: String,
        downloadUrl: String,
        iconUrl: String,
        accentHex: String,
        published: Boolean,
        featured: Boolean
    ): Result<Unit> {
        var docPath = "storeApps"
        return try {
            val uid = requireUserId()
            check(isCurrentUserAdmin()) { "Only the store admin can publish apps." }

            val cleanTitle = title.trim()
            val cleanTagline = tagline.trim()
            val cleanDesc = description.trim()
            val cleanDev = developerName.trim()
            val cleanVersion = version.trim()
            val cleanSize = sizeLabel.trim()
            val cleanDownload = downloadUrl.trim()
            val cleanIcon = iconUrl.trim()
            val cleanHex = accentHex.trim()

            validateAppFields(
                cleanTitle, cleanTagline, cleanDesc, cleanDev,
                cleanVersion, cleanSize, cleanDownload, cleanIcon, cleanHex
            )

            val docRef = db.collection("storeApps").document()
            docPath = docRef.path

            val payload = mapOf(
                "ownerId" to uid,
                "title" to cleanTitle,
                "tagline" to cleanTagline,
                "description" to cleanDesc,
                "developerName" to cleanDev,
                "category" to category.name,
                "version" to cleanVersion,
                "sizeLabel" to cleanSize,
                "downloadUrl" to cleanDownload,
                "iconUrl" to cleanIcon,
                "accentHex" to cleanHex,
                "published" to published,
                "featured" to featured,
                "downloads" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateApp(
        appId: String,
        title: String,
        tagline: String,
        description: String,
        developerName: String,
        category: AppCategory,
        version: String,
        sizeLabel: String,
        downloadUrl: String,
        iconUrl: String,
        accentHex: String,
        published: Boolean,
        featured: Boolean
    ): Result<Unit> {
        var docPath = "storeApps/$appId"
        return try {
            requireUserId()
            check(isCurrentUserAdmin()) { "Only the store admin can edit apps." }
            require(appId.isNotBlank()) { "App ID must not be blank." }

            val cleanTitle = title.trim()
            val cleanTagline = tagline.trim()
            val cleanDesc = description.trim()
            val cleanDev = developerName.trim()
            val cleanVersion = version.trim()
            val cleanSize = sizeLabel.trim()
            val cleanDownload = downloadUrl.trim()
            val cleanIcon = iconUrl.trim()
            val cleanHex = accentHex.trim()

            validateAppFields(
                cleanTitle, cleanTagline, cleanDesc, cleanDev,
                cleanVersion, cleanSize, cleanDownload, cleanIcon, cleanHex
            )

            val docRef = db.collection("storeApps").document(appId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "title" to cleanTitle,
                    "tagline" to cleanTagline,
                    "description" to cleanDesc,
                    "developerName" to cleanDev,
                    "category" to category.name,
                    "version" to cleanVersion,
                    "sizeLabel" to cleanSize,
                    "downloadUrl" to cleanDownload,
                    "iconUrl" to cleanIcon,
                    "accentHex" to cleanHex,
                    "published" to published,
                    "featured" to featured,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteApp(appId: String): Result<Unit> {
        var docPath = "storeApps/$appId"
        return try {
            requireUserId()
            check(isCurrentUserAdmin()) { "Only the store admin can delete apps." }
            require(appId.isNotBlank()) { "App ID must not be blank." }
            val docRef = db.collection("storeApps").document(appId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordDownload(appId: String): Result<Unit> {
        var docPath = "storeApps/$appId"
        return try {
            requireUserId()
            require(appId.isNotBlank()) { "App ID must not be blank." }
            val docRef = db.collection("storeApps").document(appId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "downloads" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleFavorite(userId: String, appId: String, isFavorite: Boolean): Result<Unit> {
        var docPath = "users/$userId/favorites/$appId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch for favorites write." }
            require(appId.isNotBlank()) { "App ID must not be blank." }
            val docRef = db.collection("users").document(uid).collection("favorites").document(appId)
            docPath = docRef.path
            if (isFavorite) {
                docRef.delete().await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "appId" to appId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitReview(
        userId: String,
        appId: String,
        authorName: String,
        rating: Int,
        comment: String,
        hasExistingReview: Boolean
    ): Result<Unit> {
        var docPath = "storeApps/$appId/reviews/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch for review write." }
            require(appId.isNotBlank()) { "App ID must not be blank." }
            val cleanAuthor = authorName.trim().ifBlank { "Store User" }.take(60)
            val cleanComment = comment.trim()
            require(rating in 1..5) { "Rating must be between 1 and 5 stars." }
            require(cleanComment.length <= 500) { "Review cannot exceed 500 characters." }

            val docRef = db.collection("storeApps").document(appId).collection("reviews").document(uid)
            docPath = docRef.path

            if (hasExistingReview) {
                docRef.update(
                    mapOf(
                        "authorName" to cleanAuthor,
                        "rating" to rating.toLong(),
                        "comment" to cleanComment,
                        "visible" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "appId" to appId,
                        "authorName" to cleanAuthor,
                        "rating" to rating.toLong(),
                        "comment" to cleanComment,
                        "visible" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteReview(userId: String, appId: String): Result<Unit> {
        var docPath = "storeApps/$appId/reviews/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch for review delete." }
            require(appId.isNotBlank()) { "App ID must not be blank." }
            val docRef = db.collection("storeApps").document(appId).collection("reviews").document(uid)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun validateAppFields(
        title: String,
        tagline: String,
        description: String,
        developerName: String,
        version: String,
        sizeLabel: String,
        downloadUrl: String,
        iconUrl: String,
        accentHex: String
    ) {
        require(title.length in 1..80) { "Title must be 1 to 80 characters." }
        require(tagline.length in 1..120) { "Tagline must be 1 to 120 characters." }
        require(description.length in 1..2000) { "Description must be 1 to 2000 characters." }
        require(developerName.length in 1..80) { "Publisher name must be 1 to 80 characters." }
        require(version.length in 1..24) { "Version must be 1 to 24 characters." }
        require(sizeLabel.length in 1..24) { "Size label must be 1 to 24 characters." }
        require(downloadUrl.length in 10..500 && downloadUrl.startsWith("https://")) {
            "Download URL must start with https://"
        }
        require(iconUrl.length <= 500 && (iconUrl.isEmpty() || iconUrl.startsWith("https://"))) {
            "Icon URL must be empty or start with https://"
        }
        require(HEX_REGEX.matches(accentHex)) { "Accent color must be #RRGGBB." }
    }

    companion object {
        const val ADMIN_EMAIL = "au773260@gmail.com"
        private val HEX_REGEX = Regex("^#[0-9A-Fa-f]{6}$")
    }
}
