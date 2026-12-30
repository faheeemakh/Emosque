package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.Announcement
import com.example.data.CommunityEvent
import com.example.data.EventCategory
import com.example.data.UiState
import com.example.ui.components.AnnouncementCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.EventCard
import com.example.ui.viewmodel.EMosqueViewModel
import com.example.util.MapsNavigator

@Composable
fun FeedScreen(
    viewModel: EMosqueViewModel,
    onMosqueClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val mosquesState by viewModel.mosquesState.collectAsStateWithLifecycle()
    val announcementsState by viewModel.announcementsState.collectAsStateWithLifecycle()
    val eventsState by viewModel.eventsState.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedCategory by remember { mutableStateOf<EventCategory?>(null) }

    var editingAnnouncement by remember { mutableStateOf<Announcement?>(null) }
    var deletingAnnouncement by remember { mutableStateOf<Announcement?>(null) }
    var editingEvent by remember { mutableStateOf<CommunityEvent?>(null) }
    var deletingEvent by remember { mutableStateOf<CommunityEvent?>(null) }

    val mosquesMap = remember(mosquesState) {
        (mosquesState as? UiState.Success)?.data?.associateBy { it.id } ?: emptyMap()
    }
    val allEvents = (eventsState as? UiState.Success)?.data
    val filteredEvents = remember(allEvents, selectedCategory) {
        if (allEvents == null) emptyList()
        else if (selectedCategory == null) allEvents
        else allEvents.filter { it.parsedCategory() == selectedCategory }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(
                text = "Community Hub",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "Latest announcements & gatherings from registered mosques.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text(stringResource(R.string.tab_announcements)) },
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text(stringResource(R.string.tab_events)) },
            )
        }

        if (selectedTab == 0) {
            when (val state = announcementsState) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> {
                    Box(Modifier.padding(16.dp)) {
                        EmptyStateCard(
                            icon = Icons.Rounded.Campaign,
                            title = "Could not load announcements",
                            subtitle = state.message,
                        )
                    }
                }
                is UiState.Success -> {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (state.data.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.Campaign,
                                    title = stringResource(R.string.empty_announcements_title),
                                    subtitle = stringResource(R.string.empty_announcements_subtitle),
                                    bannerRes = R.drawable.img_community_lantern_1798532557764,
                                )
                            }
                        } else {
                            items(
                                items = state.data,
                                key = { it.id },
                                contentType = { "announcement_card" },
                            ) { announcement ->
                                AnnouncementCard(
                                    announcement = announcement,
                                    showMosqueBadge = true,
                                    isOwner = announcement.ownerUid == viewModel.currentUserId,
                                    onMosqueClick = { onMosqueClick(announcement.mosqueId) },
                                    onEditClick = { editingAnnouncement = announcement },
                                    onDeleteClick = { deletingAnnouncement = announcement },
                                )
                            }
                        }
                    }
                }
            }
        } else {
            when (val state = eventsState) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> {
                    Box(Modifier.padding(16.dp)) {
                        EmptyStateCard(
                            icon = Icons.Rounded.Event,
                            title = "Could not load events",
                            subtitle = state.message,
                        )
                    }
                }
                is UiState.Success -> {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item(key = "event_filters", contentType = "filters") {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    FilterChip(
                                        selected = selectedCategory == null,
                                        onClick = { selectedCategory = null },
                                        label = { Text("All") },
                                        shape = CircleShape,
                                    )
                                }
                                items(EventCategory.entries) { category ->
                                    FilterChip(
                                        selected = selectedCategory == category,
                                        onClick = { selectedCategory = category },
                                        label = { Text(category.label) },
                                        shape = CircleShape,
                                    )
                                }
                            }
                        }

                        if (filteredEvents.isEmpty()) {
                            item(key = "events_empty", contentType = "empty") {
                                EmptyStateCard(
                                    icon = Icons.Rounded.Event,
                                    title = stringResource(R.string.empty_events_title),
                                    subtitle = stringResource(R.string.empty_events_subtitle),
                                    bannerRes = R.drawable.img_community_lantern_1798532557764,
                                )
                            }
                        } else {
                            items(
                                items = filteredEvents,
                                key = { it.id },
                                contentType = { "event_card" },
                            ) { event ->
                                val parentMosque = mosquesMap[event.mosqueId]
                                EventCard(
                                    event = event,
                                    showMosqueBadge = true,
                                    isOwner = event.ownerUid == viewModel.currentUserId,
                                    onMosqueClick = { onMosqueClick(event.mosqueId) },
                                    onNavigateClick = parentMosque?.let {
                                        { MapsNavigator.openNavigation(context, it) }
                                    },
                                    onEditClick = { editingEvent = event },
                                    onDeleteClick = { deletingEvent = event },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    editingAnnouncement?.let { target ->
        val parentMosque = mosquesMap[target.mosqueId]
        if (parentMosque != null) {
            PostAnnouncementSheet(
                mosque = parentMosque,
                existing = target,
                isSaving = isSaving,
                onDismiss = { editingAnnouncement = null },
                onSave = { title, body, priority ->
                    viewModel.saveAnnouncement(
                        announcementId = target.id,
                        mosque = parentMosque,
                        title = title,
                        body = body,
                        priority = priority,
                        onDone = { editingAnnouncement = null },
                    )
                },
            )
        }
    }

    deletingAnnouncement?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingAnnouncement = null },
            title = { Text("Delete announcement?") },
            text = { Text("Remove \"${target.title}\" from the community feed?") },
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

    editingEvent?.let { target ->
        val parentMosque = mosquesMap[target.mosqueId]
        if (parentMosque != null) {
            PostEventSheet(
                mosque = parentMosque,
                existing = target,
                isSaving = isSaving,
                onDismiss = { editingEvent = null },
                onSave = { title, desc, category, dateLabel, timeLabel, locationNote, epoch ->
                    viewModel.saveEvent(
                        eventId = target.id,
                        mosque = parentMosque,
                        title = title,
                        description = desc,
                        category = category,
                        dateLabel = dateLabel,
                        timeLabel = timeLabel,
                        locationNote = locationNote,
                        eventEpochMillis = epoch,
                        onDone = { editingEvent = null },
                    )
                },
            )
        }
    }

    deletingEvent?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingEvent = null },
            title = { Text("Delete event?") },
            text = { Text("Remove \"${target.title}\" from the community calendar?") },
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
