package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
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

class EMosqueRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")

    private fun currentDisplayName(): String =
        auth.currentUser?.displayName?.takeIf { it.isNotBlank() }?.take(80)
            ?: auth.currentUser?.email?.substringBefore("@")?.takeIf { it.isNotBlank() }?.take(80)
            ?: "Community Member"

    // Ensure private profile exists without overwriting createdAt on repeat logins
    suspend fun ensureUserProfile(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("users").document(uid)
        return try {
            val snap = docRef.get().await()
            val email = auth.currentUser?.email?.take(120)
            if (!snap.exists()) {
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", currentDisplayName())
                    if (!email.isNullOrBlank()) put("email", email)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            } else {
                val updates = buildMap<String, Any> {
                    put("displayName", currentDisplayName())
                    if (!email.isNullOrBlank()) put("email", email)
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    // ---- Realtime Streams ----

    fun observeMosques(): Flow<List<Mosque>> = flow {
        val uid = requireUserId()
        val path = "mosques"
        emitAll(
            db.collection(path)
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Mosque::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedBy { it.name.lowercase() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAnnouncements(): Flow<List<Announcement>> = flow {
        val uid = requireUserId()
        val path = "announcements"
        emitAll(
            db.collection(path)
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Announcement::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeEvents(): Flow<List<CommunityEvent>> = flow {
        val uid = requireUserId()
        val path = "events"
        emitAll(
            db.collection(path)
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CommunityEvent::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedBy { if (it.eventEpochMillis > 0L) it.eventEpochMillis else Long.MAX_VALUE }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeBookmarks(): Flow<Set<String>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/bookmarks"
        emitAll(
            db.collection("users").document(uid).collection("bookmarks")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.map { it.id }.toSet()
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    // ---- Mosque CRUD ----

    suspend fun saveMosque(draft: MosqueDraft): Result<String> {
        val isEdit = !draft.id.isNullOrBlank()
        var docPath = "mosques"
        return try {
            val uid = requireUserId()
            val name = draft.name.trim()
            val address = draft.address.trim()
            val city = draft.city.trim()
            val state = draft.state.trim()
            val country = draft.country.trim()
            val placeId = draft.placeId.trim()
            require(name.length in 2..100) { "Mosque name must be between 2 and 100 characters." }
            require(address.length in 4..200) { "Verified address must be between 4 and 200 characters." }
            require(city.length in 2..80) { "City must be between 2 and 80 characters." }

            if (!isEdit) {
                require(country.length in 2..80) { "Please select a country." }
                require(state.length in 2..80) { "Please select a state or union territory." }
                require(placeId.length in 5..256) {
                    "Please select a verified mosque from Google Maps before registering."
                }
            } else {
                if (country.isNotEmpty()) require(country.length <= 80) { "Country name is too long." }
                if (state.isNotEmpty()) require(state.length in 2..80) { "State name must be between 2 and 80 characters." }
                if (placeId.isNotEmpty()) require(placeId.length in 5..256) { "Invalid Google Maps Place ID." }
            }

            if (draft.latitude != null && draft.latitude !in -90.0..90.0) {
                throw IllegalArgumentException("Latitude must be between -90 and 90.")
            }
            if (draft.longitude != null && draft.longitude !in -180.0..180.0) {
                throw IllegalArgumentException("Longitude must be between -180 and 180.")
            }
            if (draft.capacity != null && draft.capacity !in 0L..100000L) {
                throw IllegalArgumentException("Capacity must be between 0 and 100,000.")
            }

            val safeImageKey = draft.imageKey.takeIf { it in listOf("hero", "courtyard", "lantern") } ?: "courtyard"
            val cleanAmenities = draft.amenities.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(12)
            val description = draft.description.trim().take(600)
            val contactPhone = draft.contactPhone.trim().take(30)

            val docRef = if (isEdit) {
                db.collection("mosques").document(draft.id!!)
            } else {
                db.collection("mosques").document()
            }
            docPath = docRef.path

            if (isEdit) {
                val updates = mutableMapOf<String, Any?>(
                    "name" to name,
                    "description" to description,
                    "address" to address,
                    "city" to city,
                    "country" to country,
                    "contactPhone" to contactPhone,
                    "amenities" to cleanAmenities,
                    "imageKey" to safeImageKey,
                    "prayerTimes" to draft.prayerTimes.toMap(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (state.isNotEmpty()) updates["state"] = state
                if (placeId.isNotEmpty()) updates["placeId"] = placeId
                updates["latitude"] = draft.latitude ?: FieldValue.delete()
                updates["longitude"] = draft.longitude ?: FieldValue.delete()
                updates["capacity"] = draft.capacity ?: FieldValue.delete()
                docRef.update(updates).await()
            } else {
                val payload = buildMap<String, Any> {
                    put("ownerUid", uid)
                    put("ownerName", currentDisplayName())
                    put("visibility", "public")
                    put("name", name)
                    if (description.isNotEmpty()) put("description", description)
                    put("address", address)
                    put("city", city)
                    put("state", state)
                    put("country", country)
                    put("placeId", placeId)
                    if (draft.latitude != null) put("latitude", draft.latitude)
                    if (draft.longitude != null) put("longitude", draft.longitude)
                    if (contactPhone.isNotEmpty()) put("contactPhone", contactPhone)
                    if (draft.capacity != null) put("capacity", draft.capacity)
                    put("amenities", cleanAmenities)
                    put("imageKey", safeImageKey)
                    put("prayerTimes", draft.prayerTimes.toMap())
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isEdit) OperationType.UPDATE else OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMosque(mosqueId: String): Result<Unit> {
        val docPath = "mosques/$mosqueId"
        return try {
            requireUserId()
            require(mosqueId.isNotBlank()) { "Invalid mosque ID." }
            db.collection("mosques").document(mosqueId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // ---- Bookmarks ----

    suspend fun toggleBookmark(mosque: Mosque, currentlyBookmarked: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("users").document(uid).collection("bookmarks").document(mosque.id)
        return try {
            if (currentlyBookmarked) {
                docRef.delete().await()
            } else {
                val payload = mapOf(
                    "mosqueId" to mosque.id,
                    "mosqueName" to mosque.name.trim().take(100).ifEmpty { "Mosque" },
                    "createdAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    // ---- Announcements ----

    suspend fun saveAnnouncement(
        announcementId: String? = null,
        mosque: Mosque,
        title: String,
        body: String,
        priority: AnnouncementPriority,
    ): Result<Unit> {
        val isEdit = !announcementId.isNullOrBlank()
        var docPath = "announcements"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim()
            val cleanBody = body.trim()
            require(cleanTitle.length in 2..120) { "Title must be between 2 and 120 characters." }
            require(cleanBody.length in 4..1000) { "Message must be between 4 and 1,000 characters." }

            val docRef = if (isEdit) {
                db.collection("announcements").document(announcementId!!)
            } else {
                db.collection("announcements").document()
            }
            docPath = docRef.path

            if (isEdit) {
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "body" to cleanBody,
                        "priority" to priority.name,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                val payload = mapOf(
                    "mosqueId" to mosque.id,
                    "mosqueName" to mosque.name.trim().take(100),
                    "ownerUid" to uid,
                    "visibility" to "public",
                    "title" to cleanTitle,
                    "body" to cleanBody,
                    "priority" to priority.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isEdit) OperationType.UPDATE else OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAnnouncement(announcementId: String): Result<Unit> {
        val docPath = "announcements/$announcementId"
        return try {
            requireUserId()
            db.collection("announcements").document(announcementId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // ---- Community Events ----

    suspend fun saveEvent(
        eventId: String? = null,
        mosque: Mosque,
        title: String,
        description: String,
        category: EventCategory,
        dateLabel: String,
        timeLabel: String,
        locationNote: String,
        eventEpochMillis: Long,
    ): Result<Unit> {
        val isEdit = !eventId.isNullOrBlank()
        var docPath = "events"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim()
            val cleanDate = dateLabel.trim()
            val cleanTime = timeLabel.trim()
            val cleanDesc = description.trim().take(1000)
            val cleanLoc = locationNote.trim().take(120)

            require(cleanTitle.length in 2..120) { "Event title must be between 2 and 120 characters." }
            require(cleanDate.length in 2..60) { "Please provide a date (e.g., Fri, Jan 2)." }
            require(cleanTime.length in 2..40) { "Please provide a time range (e.g., 7:30 PM)." }

            val docRef = if (isEdit) {
                db.collection("events").document(eventId!!)
            } else {
                db.collection("events").document()
            }
            docPath = docRef.path

            val safeEpoch = if (eventEpochMillis > 0L) eventEpochMillis else System.currentTimeMillis()

            if (isEdit) {
                val updates = mutableMapOf<String, Any>(
                    "title" to cleanTitle,
                    "description" to cleanDesc,
                    "category" to category.name,
                    "dateLabel" to cleanDate,
                    "timeLabel" to cleanTime,
                    "locationNote" to cleanLoc,
                    "eventEpochMillis" to safeEpoch,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.update(updates).await()
            } else {
                val payload = buildMap<String, Any> {
                    put("mosqueId", mosque.id)
                    put("mosqueName", mosque.name.trim().take(100))
                    put("ownerUid", uid)
                    put("visibility", "public")
                    put("title", cleanTitle)
                    if (cleanDesc.isNotEmpty()) put("description", cleanDesc)
                    put("category", category.name)
                    put("dateLabel", cleanDate)
                    put("timeLabel", cleanTime)
                    if (cleanLoc.isNotEmpty()) put("locationNote", cleanLoc)
                    put("eventEpochMillis", safeEpoch)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isEdit) OperationType.UPDATE else OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteEvent(eventId: String): Result<Unit> {
        val docPath = "events/$eventId"
        return try {
            requireUserId()
            db.collection("events").document(eventId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
