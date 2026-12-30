package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class AnnouncementPriority(val label: String) {
    NORMAL("General"),
    IMPORTANT("Important"),
    URGENT("Urgent");

    companion object {
        fun fromRaw(raw: String?): AnnouncementPriority =
            entries.firstOrNull { it.name == raw } ?: NORMAL
    }
}

enum class EventCategory(val label: String) {
    LECTURE("Lecture"),
    COMMUNITY("Community"),
    YOUTH("Youth"),
    CHARITY("Charity"),
    QURAN("Quran"),
    IFTAR("Iftar");

    companion object {
        fun fromRaw(raw: String?): EventCategory =
            entries.firstOrNull { it.name == raw } ?: COMMUNITY
    }
}

@Keep
@IgnoreExtraProperties
data class PrayerTimes(
    val fajr: String = "05:30 AM",
    val dhuhr: String = "01:15 PM",
    val asr: String = "04:15 PM",
    val maghrib: String = "06:30 PM",
    val isha: String = "08:00 PM",
    val jummah: String = "01:30 PM",
) {
    fun toMap(): Map<String, String> = mapOf(
        "fajr" to fajr.trim().ifEmpty { "05:30 AM" },
        "dhuhr" to dhuhr.trim().ifEmpty { "01:15 PM" },
        "asr" to asr.trim().ifEmpty { "04:15 PM" },
        "maghrib" to maghrib.trim().ifEmpty { "06:30 PM" },
        "isha" to isha.trim().ifEmpty { "08:00 PM" },
        "jummah" to jummah.trim().ifEmpty { "01:30 PM" },
    )
}

@Keep
@IgnoreExtraProperties
data class Mosque(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val ownerName: String = "",
    val visibility: String = "public",
    val name: String = "",
    val description: String = "",
    val address: String = "",
    val city: String = "",
    val state: String = "",
    val country: String = "",
    val placeId: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val contactPhone: String = "",
    val capacity: Long? = null,
    val amenities: List<String> = emptyList(),
    val imageKey: String = "courtyard",
    val prayerTimes: PrayerTimes = PrayerTimes(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Announcement(
    @DocumentId val id: String = "",
    val mosqueId: String = "",
    val mosqueName: String = "",
    val ownerUid: String = "",
    val visibility: String = "public",
    val title: String = "",
    val body: String = "",
    val priority: String = AnnouncementPriority.NORMAL.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun parsedPriority(): AnnouncementPriority = AnnouncementPriority.fromRaw(priority)
}

@Keep
@IgnoreExtraProperties
data class CommunityEvent(
    @DocumentId val id: String = "",
    val mosqueId: String = "",
    val mosqueName: String = "",
    val ownerUid: String = "",
    val visibility: String = "public",
    val title: String = "",
    val description: String = "",
    val category: String = EventCategory.COMMUNITY.name,
    val dateLabel: String = "",
    val timeLabel: String = "",
    val locationNote: String = "",
    val eventEpochMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun parsedCategory(): EventCategory = EventCategory.fromRaw(category)
}

@Keep
@IgnoreExtraProperties
data class Bookmark(
    @DocumentId val id: String = "",
    val mosqueId: String = "",
    val mosqueName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class MosqueDraft(
    val id: String? = null,
    val name: String = "",
    val description: String = "",
    val address: String = "",
    val city: String = "",
    val state: String = "",
    val country: String = "",
    val placeId: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val contactPhone: String = "",
    val capacity: Long? = null,
    val amenities: List<String> = emptyList(),
    val imageKey: String = "courtyard",
    val prayerTimes: PrayerTimes = PrayerTimes(),
)

val AvailableMosqueAmenities = listOf(
    "Parking",
    "Wudu Area",
    "Women's Section",
    "Wheelchair Access",
    "Kids Area",
    "Quran School",
    "Library",
    "Community Hall",
    "Air Conditioning",
    "Nikah Services",
    "Janazah Support",
    "Food Pantry",
)
