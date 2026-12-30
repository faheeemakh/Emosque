package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.Mosque
import com.example.data.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MosqueCard
import com.example.ui.viewmodel.EMosqueViewModel
import com.example.ui.viewmodel.MosqueFilter
import com.example.util.LocationHelper
import com.example.util.MapsNavigator

private val ExploreHeaderBrush = Brush.linearGradient(
    colors = listOf(
        Color(0xFF0D5C46),
        Color(0xFF083D2E),
        Color(0xFF164F59),
    )
)

@Composable
fun ExploreScreen(
    viewModel: EMosqueViewModel,
    onMosqueClick: (String) -> Unit,
    onRegisterClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val mosquesState by viewModel.mosquesState.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarksState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val activeFilter by viewModel.activeFilter.collectAsStateWithLifecycle()
    val userLocation by viewModel.userLocation.collectAsStateWithLifecycle()
    val isFetchingLocation by viewModel.isFetchingLocation.collectAsStateWithLifecycle()

    var hasLocationPermission by remember {
        mutableStateOf(LocationHelper.hasLocationPermission(context))
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasLocationPermission = granted
        if (granted) {
            viewModel.refreshLocation(context, notifyOnResult = true)
        } else {
            viewModel.emitMessage("Location permission denied. You can still browse and navigate via Google Maps.")
        }
    }

    LaunchedEffect(hasLocationPermission) {
        if (hasLocationPermission && userLocation == null) {
            viewModel.refreshLocation(context, notifyOnResult = false)
        }
    }

    val allMosques = (mosquesState as? UiState.Success)?.data
    val filteredMosques = remember(
        allMosques,
        searchQuery,
        activeFilter,
        bookmarks,
        userLocation,
        viewModel.currentUserId,
    ) {
        if (allMosques == null) emptyList()
        else {
            val trimmedQuery = searchQuery.trim()
            val base = allMosques.filter { mosque ->
                val matchesQuery = trimmedQuery.isEmpty() ||
                    mosque.name.contains(trimmedQuery, ignoreCase = true) ||
                    mosque.city.contains(trimmedQuery, ignoreCase = true) ||
                    mosque.address.contains(trimmedQuery, ignoreCase = true)
                val matchesFilter = when (activeFilter) {
                    MosqueFilter.ALL, MosqueFilter.NEAREST -> true
                    MosqueFilter.SAVED -> mosque.id in bookmarks
                    MosqueFilter.MINE -> mosque.ownerUid == viewModel.currentUserId
                }
                matchesQuery && matchesFilter
            }
            if (activeFilter == MosqueFilter.NEAREST && userLocation != null) {
                base.sortedBy { m ->
                    if (m.latitude != null && m.longitude != null) {
                        LocationHelper.distanceKm(userLocation!!, m.latitude, m.longitude)
                    } else {
                        Double.MAX_VALUE
                    }
                }
            } else {
                base
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Editorial Sanctuary Header Banner
        item(key = "header", contentType = "header") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.extraLarge)
                    .background(ExploreHeaderBrush)
                    .padding(20.dp),
            ) {
                Column {
                    Text(
                        text = "ASSALAMU ALAIKUM",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFF6D997),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "EMosque",
                        style = MaterialTheme.typography.displayMedium,
                        color = Color(0xFFFAF8F3),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Discover nearby mosques, prayer schedules, and community updates.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFD7E6DF),
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            color = Color(0xFFF6E8CB),
                            shape = RoundedCornerShape(12.dp),
                            onClick = {
                                MapsNavigator.openNearbyMosques(
                                    context,
                                    userLocation?.latitude,
                                    userLocation?.longitude,
                                )
                            },
                            modifier = Modifier.testTag("nearby_google_maps_button"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Map,
                                    contentDescription = null,
                                    tint = Color(0xFF3E2804),
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(7.dp))
                                Text(
                                    text = stringResource(R.string.action_nearby_maps),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color(0xFF3E2804),
                                )
                            }
                        }

                        Surface(
                            color = Color(0x2BFAF8F3),
                            shape = RoundedCornerShape(12.dp),
                            onClick = {
                                if (hasLocationPermission) {
                                    viewModel.refreshLocation(context, notifyOnResult = true)
                                } else {
                                    locationPermissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION,
                                        )
                                    )
                                }
                            },
                            modifier = Modifier.testTag("refresh_location_button"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (isFetchingLocation) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = Color(0xFFFAF8F3),
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.MyLocation,
                                        contentDescription = null,
                                        tint = Color(0xFFFAF8F3),
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (hasLocationPermission) "Refresh GPS" else "Locate",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color(0xFFFAF8F3),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Search input
        item(key = "search", contentType = "search") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = viewModel::updateSearchQuery,
                placeholder = { Text("Search mosques by name, city, or street") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("search_mosques_input"),
            )
        }

        // Filter Chips
        item(key = "filters", contentType = "filters") {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(MosqueFilter.entries) { filter ->
                    val selected = filter == activeFilter
                    FilterChip(
                        selected = selected,
                        onClick = {
                            if (filter == MosqueFilter.NEAREST && !hasLocationPermission) {
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                    )
                                )
                            }
                            viewModel.updateFilter(filter)
                        },
                        label = { Text(filter.label) },
                        shape = CircleShape,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                        modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}"),
                    )
                }
            }
        }

        // Subtle location permission prompt when user hasn't enabled GPS yet
        if (!hasLocationPermission) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MyLocation,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Turn on location to see distances to nearby mosques.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(
                            onClick = {
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                    )
                                )
                            }
                        ) {
                            Text("Enable")
                        }
                    }
                }
            }
        }

        when (val state = mosquesState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }

            is UiState.Error -> {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Mosque,
                        title = "Unable to load mosques",
                        subtitle = state.message,
                    )
                }
            }

            is UiState.Success -> {
                if (filteredMosques.isEmpty()) {
                    item(key = "empty", contentType = "empty") {
                        val isCompletelyEmpty = state.data.isEmpty()
                        EmptyStateCard(
                            icon = Icons.Rounded.Mosque,
                            title = if (isCompletelyEmpty) {
                                stringResource(R.string.empty_mosques_title)
                            } else {
                                "No matching mosques"
                            },
                            subtitle = if (isCompletelyEmpty) {
                                stringResource(R.string.empty_mosques_subtitle)
                            } else {
                                "Try clearing your search or switching filters, or register a new mosque."
                            },
                            actionLabel = if (isCompletelyEmpty || activeFilter == MosqueFilter.MINE) {
                                stringResource(R.string.action_register_mosque)
                            } else {
                                null
                            },
                            onActionClick = if (isCompletelyEmpty || activeFilter == MosqueFilter.MINE) {
                                onRegisterClick
                            } else {
                                null
                            },
                            bannerRes = if (isCompletelyEmpty) R.drawable.img_hero_mosque_1798532558413 else null,
                        )
                    }
                } else {
                    item(key = "count", contentType = "count") {
                        Text(
                            text = "${filteredMosques.size} ${if (filteredMosques.size == 1) "Mosque" else "Mosques"}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    items(
                        items = filteredMosques,
                        key = { it.id },
                        contentType = { "mosque_card" },
                    ) { mosque ->
                        val isBookmarked = mosque.id in bookmarks
                        val onCardClick = remember(mosque.id) { { onMosqueClick(mosque.id) } }
                        val onBookmarkClick = remember(mosque.id, isBookmarked) {
                            { viewModel.toggleBookmark(mosque, isBookmarked) }
                        }
                        val onNavigateClick = remember(context, mosque.id, mosque.latitude, mosque.longitude, mosque.address) {
                            { MapsNavigator.openNavigation(context, mosque) }
                        }
                        MosqueCard(
                            mosque = mosque,
                            isBookmarked = isBookmarked,
                            isOwner = mosque.ownerUid == viewModel.currentUserId,
                            userLocation = userLocation,
                            onCardClick = onCardClick,
                            onBookmarkClick = onBookmarkClick,
                            onNavigateClick = onNavigateClick,
                        )
                    }
                }
            }
        }
    }
}
