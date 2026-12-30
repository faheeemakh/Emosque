package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Announcement
import com.example.data.AnnouncementPriority
import com.example.data.CommunityEvent
import com.example.data.EMosqueRepository
import com.example.data.EventCategory
import com.example.data.Mosque
import com.example.data.MosqueDraft
import com.example.data.UiState
import com.example.util.Coordinates
import com.example.util.LocationHelper
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class MosqueFilter(val label: String) {
    ALL("All"),
    NEAREST("Nearest"),
    SAVED("Saved"),
    MINE("My Mosques"),
}

class EMosqueViewModel(
    private val repository: EMosqueRepository,
    val currentUserId: String,
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _activeFilter = MutableStateFlow(MosqueFilter.ALL)
    val activeFilter: StateFlow<MosqueFilter> = _activeFilter.asStateFlow()

    private val _userLocation = MutableStateFlow<Coordinates?>(null)
    val userLocation: StateFlow<Coordinates?> = _userLocation.asStateFlow()

    private val _isFetchingLocation = MutableStateFlow(false)
    val isFetchingLocation: StateFlow<Boolean> = _isFetchingLocation.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile()
        }
    }

    val mosquesState: StateFlow<UiState<List<Mosque>>> = repository.observeMosques()
        .map<List<Mosque>, UiState<List<Mosque>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error((firestoreError ?: error).localizedMessage ?: "Failed to load mosques."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading,
        )

    val announcementsState: StateFlow<UiState<List<Announcement>>> = repository.observeAnnouncements()
        .map<List<Announcement>, UiState<List<Announcement>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error((firestoreError ?: error).localizedMessage ?: "Failed to load announcements."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading,
        )

    val eventsState: StateFlow<UiState<List<CommunityEvent>>> = repository.observeEvents()
        .map<List<CommunityEvent>, UiState<List<CommunityEvent>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error((firestoreError ?: error).localizedMessage ?: "Failed to load events."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading,
        )

    val bookmarksState: StateFlow<Set<String>> = repository.observeBookmarks()
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptySet())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptySet(),
        )

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateFilter(filter: MosqueFilter) {
        _activeFilter.value = filter
    }

    fun refreshLocation(context: Context, notifyOnResult: Boolean = false) {
        if (_isFetchingLocation.value) return
        viewModelScope.launch {
            _isFetchingLocation.value = true
            val coords = LocationHelper.fetchCurrentLocation(context.applicationContext)
            _userLocation.value = coords
            _isFetchingLocation.value = false
            if (notifyOnResult) {
                if (coords != null) {
                    _messages.tryEmit("Location updated for nearby sorting.")
                } else {
                    _messages.tryEmit("Could not read GPS location. Check device location settings.")
                }
            }
        }
    }

    fun toggleBookmark(mosque: Mosque, currentlyBookmarked: Boolean) {
        viewModelScope.launch {
            repository.toggleBookmark(mosque, currentlyBookmarked)
                .onSuccess {
                    _messages.tryEmit(
                        if (currentlyBookmarked) "Removed from saved mosques." else "Saved ${mosque.name}."
                    )
                }
                .onFailure {
                    _messages.tryEmit(it.localizedMessage ?: "Could not update bookmark.")
                }
        }
    }

    fun saveMosque(draft: MosqueDraft, onSaved: (String) -> Unit) {
        viewModelScope.launch {
            _isSaving.value = true
            repository.saveMosque(draft)
                .onSuccess { id ->
                    _isSaving.value = false
                    _messages.tryEmit(
                        if (draft.id.isNullOrBlank()) "Mosque registered successfully." else "Mosque updated."
                    )
                    onSaved(id)
                }
                .onFailure { error ->
                    _isSaving.value = false
                    _messages.tryEmit(error.localizedMessage ?: "Failed to save mosque.")
                }
        }
    }

    fun deleteMosque(mosqueId: String, onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteMosque(mosqueId)
                .onSuccess {
                    _messages.tryEmit("Mosque removed from directory.")
                    onDeleted()
                }
                .onFailure {
                    _messages.tryEmit(it.localizedMessage ?: "Could not delete mosque.")
                }
        }
    }

    fun saveAnnouncement(
        announcementId: String? = null,
        mosque: Mosque,
        title: String,
        body: String,
        priority: AnnouncementPriority,
        onDone: () -> Unit,
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            repository.saveAnnouncement(announcementId, mosque, title, body, priority)
                .onSuccess {
                    _isSaving.value = false
                    _messages.tryEmit(
                        if (announcementId == null) "Announcement published." else "Announcement updated."
                    )
                    onDone()
                }
                .onFailure {
                    _isSaving.value = false
                    _messages.tryEmit(it.localizedMessage ?: "Failed to save announcement.")
                }
        }
    }

    fun deleteAnnouncement(announcementId: String) {
        viewModelScope.launch {
            repository.deleteAnnouncement(announcementId)
                .onSuccess { _messages.tryEmit("Announcement deleted.") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to delete announcement.") }
        }
    }

    fun saveEvent(
        eventId: String? = null,
        mosque: Mosque,
        title: String,
        description: String,
        category: EventCategory,
        dateLabel: String,
        timeLabel: String,
        locationNote: String,
        eventEpochMillis: Long,
        onDone: () -> Unit,
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            repository.saveEvent(
                eventId = eventId,
                mosque = mosque,
                title = title,
                description = description,
                category = category,
                dateLabel = dateLabel,
                timeLabel = timeLabel,
                locationNote = locationNote,
                eventEpochMillis = eventEpochMillis,
            )
                .onSuccess {
                    _isSaving.value = false
                    _messages.tryEmit(
                        if (eventId == null) "Community event published." else "Event updated."
                    )
                    onDone()
                }
                .onFailure {
                    _isSaving.value = false
                    _messages.tryEmit(it.localizedMessage ?: "Failed to save event.")
                }
        }
    }

    fun deleteEvent(eventId: String) {
        viewModelScope.launch {
            repository.deleteEvent(eventId)
                .onSuccess { _messages.tryEmit("Event deleted.") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to delete event.") }
        }
    }

    fun emitMessage(text: String) {
        _messages.tryEmit(text)
    }
}
