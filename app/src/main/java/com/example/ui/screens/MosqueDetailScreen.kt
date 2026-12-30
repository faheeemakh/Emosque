package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PinDrop
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.Announcement
import com.example.data.CommunityEvent
import com.example.data.UiState
import com.example.ui.components.AnnouncementCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.EventCard
import com.example.ui.components.MosquePhoto
import com.example.ui.components.PrayerScheduleGrid
import com.example.ui.components.mosqueImageRes
import com.example.ui.viewmodel.EMosqueViewModel
import com.example.util.LocationHelper
import com.example.util.MapsNavigator

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MosqueDetailScreen(
    mosqueId: String,
    viewModel: EMosqueViewModel,
    onBack: () -> Unit,
    onEditMosque: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val mosquesState by viewModel.mosquesState.collectAsStateWithLifecycle()
    val announcementsState by viewModel.announcementsState.collectAsStateWithLifecycle()
    val eventsState by viewModel.eventsState.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarksState.collectAsStateWithLifecycle()
    val userLocation by viewModel.userLocation.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    var showDeleteMosqueDialog by remember { mutableStateOf(false) }
    var showAnnouncementSheet by remember { mutableStateOf(false) }
    var editingAnnouncement by remember { mutableStateOf<Announcement?>(null) }
    var deletingAnnouncement by remember { mutableStateOf<Announcement?>(null) }

    var showEventSheet by remember { mutableStateOf(false) }
    var editingEvent by remember { mutableStateOf<CommunityEvent?>(null) }
    var deletingEvent by remember { mutableStateOf<CommunityEvent?>(null) }

    val mosque = remember(mosquesState, mosqueId) {
        (mosquesState as? UiState.Success)?.data?.firstOrNull { it.id == mosqueId }
    }

    if (mosquesState is UiState.Loading) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    if (mosque == null) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            EmptyStateCard(
                icon = Icons.Rounded.LocationOn,
                title = "Mosque not found",
                subtitle = "This mosque may have been removed by its caretaker.",
                actionLabel = "Go Back",
                onActionClick = onBack,
            )
        }
        return
    }

    val isOwner = mosque.ownerUid == viewModel.currentUserId
    val isBookmarked = mosque.id in bookmarks
    val mosqueAnnouncements = remember(announcementsState, mosqueId) {
        (announcementsState as? UiState.Success)?.data?.filter { it.mosqueId == mosqueId } ?: emptyList()
    }
    val mosqueEvents = remember(eventsState, mosqueId) {
        (eventsState as? UiState.Success)?.data?.filter { it.mosqueId == mosqueId } ?: emptyList()
    }
    val distanceText = remember(mosque.latitude, mosque.longitude, userLocation) {
        if (userLocation != null && mosque.latitude != null && mosque.longitude != null) {
            LocationHelper.formatDistance(
                LocationHelper.distanceKm(userLocation!!, mosque.latitude, mosque.longitude)
            ) + " away"
        } else null
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Hero Photo Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f),
            ) {
                MosquePhoto(
                    drawableRes = mosqueImageRes(mosque.imageKey),
                    contentDescription = mosque.name,
                    modifier = Modifier.matchParentSize(),
                )
                val heroScrim = remember {
                    Brush.verticalGradient(
                        0.0f to Color(0x8806241C),
                        0.45f to Color(0x18000000),
                        1.0f to Color(0xDC06241C),
                    )
                }
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(heroScrim)
                )

                // Top Toolbar overlay
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                        .align(Alignment.TopStart),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(color = Color(0x9906241C), shape = CircleShape) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("detail_back_button")) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = Color(0xFFFAF8F3),
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(color = Color(0x9906241C), shape = CircleShape) {
                            IconButton(onClick = { MapsNavigator.shareMosque(context, mosque) }) {
                                Icon(
                                    Icons.Rounded.Share,
                                    contentDescription = "Share mosque",
                                    tint = Color(0xFFFAF8F3),
                                )
                            }
                        }
                        Surface(color = Color(0x9906241C), shape = CircleShape) {
                            IconButton(onClick = { viewModel.toggleBookmark(mosque, isBookmarked) }) {
                                Icon(
                                    if (isBookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                    contentDescription = "Bookmark mosque",
                                    tint = if (isBookmarked) Color(0xFFF6D997) else Color(0xFFFAF8F3),
                                )
                            }
                        }
                    }
                }

                // Bottom Mosque Title & Location
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(18.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (distanceText != null) {
                            Surface(color = Color(0xFFF6E8CB), shape = CircleShape) {
                                Text(
                                    text = distanceText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF3E2804),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                        if (mosque.placeId.isNotBlank()) {
                            Surface(color = Color(0xCC0D6E59), shape = CircleShape) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Verified,
                                        contentDescription = "Verified on Google Maps",
                                        tint = Color(0xFFFAF8F3),
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = "Google Verified",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFFAF8F3),
                                    )
                                }
                            }
                        }
                    }
                    if (distanceText != null || mosque.placeId.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                    }
                    Text(
                        text = mosque.name,
                        style = MaterialTheme.typography.headlineLarge,
                        color = Color(0xFFFAF8F3),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = listOf(mosque.address, mosque.city, mosque.state, mosque.country)
                            .filter { it.isNotBlank() }
                            .joinToString(", "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFE0ECE7),
                    )
                }
            }
        }

        // Direct Google Maps Actions
        item {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = { MapsNavigator.openNavigation(context, mosque) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .weight(1.4f)
                            .height(52.dp)
                            .testTag("detail_navigate_maps_button"),
                    ) {
                        Icon(Icons.Rounded.Directions, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.action_open_maps))
                    }

                    FilledTonalButton(
                        onClick = { MapsNavigator.openLocationPin(context, mosque) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(0.9f)
                            .height(52.dp)
                            .testTag("detail_view_pin_button"),
                    ) {
                        Icon(Icons.Rounded.PinDrop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_view_pin))
                    }
                }

                if (mosque.contactPhone.isNotBlank() || mosque.capacity != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (mosque.contactPhone.isNotBlank()) {
                            OutlinedButton(
                                onClick = { MapsNavigator.dialPhone(context, mosque.contactPhone) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(mosque.contactPhone, maxLines = 1)
                            }
                        }
                        if (mosque.capacity != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(0.75f)
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    Icon(
                                        Icons.Rounded.Groups,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "${mosque.capacity} cap.",
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                        }
                    }
                }

                if (isOwner) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "You manage this mosque",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            Row {
                                TextButton(onClick = { onEditMosque(mosque.id) }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Edit")
                                }
                                IconButton(onClick = { showDeleteMosqueDialog = true }) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete mosque",
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Daily Prayer Times Section
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                Text(
                    text = "Prayer Schedule",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Updated by ${mosque.ownerName.ifBlank { "Mosque Caretaker" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                PrayerScheduleGrid(prayerTimes = mosque.prayerTimes)
            }
        }

        // About & Amenities
        if (mosque.description.isNotBlank() || mosque.amenities.isNotEmpty()) {
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    if (mosque.description.isNotBlank()) {
                        Text(
                            text = "About",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = mosque.description,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(14.dp))
                    }
                    if (mosque.amenities.isNotEmpty()) {
                        Text(
                            text = "Facilities & Amenities",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            mosque.amenities.forEach { amenity ->
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = CircleShape,
                                ) {
                                    Text(
                                        text = amenity,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Announcements Section
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Announcements",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                if (isOwner) {
                    FilledTonalButton(
                        onClick = { showAnnouncementSheet = true },
                        modifier = Modifier.testTag("add_announcement_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Post")
                    }
                }
            }
        }

        if (mosqueAnnouncements.isEmpty()) {
            item {
                Box(Modifier.padding(horizontal = 16.dp)) {
                    EmptyStateCard(
                        icon = Icons.Rounded.Campaign,
                        title = "No announcements yet",
                        subtitle = if (isOwner) "Share Jummah notes, schedule updates, or notices with worshippers." else "Check back soon for updates from this mosque.",
                    )
                }
            }
        } else {
            items(mosqueAnnouncements, key = { it.id }) { announcement ->
                Box(Modifier.padding(horizontal = 16.dp)) {
                    AnnouncementCard(
                        announcement = announcement,
                        showMosqueBadge = false,
                        isOwner = isOwner,
                        onEditClick = { editingAnnouncement = announcement },
                        onDeleteClick = { deletingAnnouncement = announcement },
                    )
                }
            }
        }

        // Community Events Section
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Community Events",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                if (isOwner) {
                    FilledTonalButton(
                        onClick = { showEventSheet = true },
                        modifier = Modifier.testTag("add_event_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Event")
                    }
                }
            }
        }

        if (mosqueEvents.isEmpty()) {
            item {
                Box(Modifier.padding(horizontal = 16.dp)) {
                    EmptyStateCard(
                        icon = Icons.Rounded.Event,
                        title = "No upcoming events",
                        subtitle = if (isOwner) "Add lectures, Quran circles, youth nights, or charity drives." else "No scheduled gatherings listed yet.",
                    )
                }
            }
        } else {
            items(mosqueEvents, key = { it.id }) { event ->
                Box(Modifier.padding(horizontal = 16.dp)) {
                    EventCard(
                        event = event,
                        showMosqueBadge = false,
                        isOwner = isOwner,
                        onEditClick = { editingEvent = event },
                        onDeleteClick = { deletingEvent = event },
                    )
                }
            }
        }
    }

    if (showDeleteMosqueDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteMosqueDialog = false },
            title = { Text("Remove mosque?") },
            text = { Text("This will remove ${mosque.name} from the EMosque directory.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteMosqueDialog = false
                        viewModel.deleteMosque(mosque.id, onDeleted = onBack)
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteMosqueDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showAnnouncementSheet || editingAnnouncement != null) {
        PostAnnouncementSheet(
            mosque = mosque,
            existing = editingAnnouncement,
            isSaving = isSaving,
            onDismiss = {
                showAnnouncementSheet = false
                editingAnnouncement = null
            },
            onSave = { title, body, priority ->
                viewModel.saveAnnouncement(
                    announcementId = editingAnnouncement?.id,
                    mosque = mosque,
                    title = title,
                    body = body,
                    priority = priority,
                    onDone = {
                        showAnnouncementSheet = false
                        editingAnnouncement = null
                    },
                )
            },
        )
    }

    deletingAnnouncement?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingAnnouncement = null },
            title = { Text("Delete announcement?") },
            text = { Text("Remove \"${target.title}\"?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteAnnouncement(target.id)
                        deletingAnnouncement = null
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingAnnouncement = null }) { Text("Cancel") }
            },
        )
    }

    if (showEventSheet || editingEvent != null) {
        PostEventSheet(
            mosque = mosque,
            existing = editingEvent,
            isSaving = isSaving,
            onDismiss = {
                showEventSheet = false
                editingEvent = null
            },
            onSave = { title, desc, category, dateLabel, timeLabel, locationNote, epoch ->
                viewModel.saveEvent(
                    eventId = editingEvent?.id,
                    mosque = mosque,
                    title = title,
                    description = desc,
                    category = category,
                    dateLabel = dateLabel,
                    timeLabel = timeLabel,
                    locationNote = locationNote,
                    eventEpochMillis = epoch,
                    onDone = {
                        showEventSheet = false
                        editingEvent = null
                    },
                )
            },
        )
    }

    deletingEvent?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingEvent = null },
            title = { Text("Delete event?") },
            text = { Text("Remove \"${target.title}\"?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteEvent(target.id)
                        deletingEvent = null
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingEvent = null }) { Text("Cancel") }
            },
        )
    }
}
