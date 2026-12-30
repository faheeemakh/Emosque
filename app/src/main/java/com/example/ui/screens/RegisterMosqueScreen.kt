package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AvailableMosqueAmenities
import com.example.data.GooglePlacesService
import com.example.data.LocationDirectoryService
import com.example.data.MosqueDraft
import com.example.data.PrayerTimes
import com.example.data.UiState
import com.example.data.VerifiedMosquePlace
import com.example.ui.components.AlphabeticalSelectionSheet
import com.example.ui.components.GoogleMapsMosqueSearchSection
import com.example.ui.components.MosquePhoto
import com.example.ui.components.StrictDropdownField
import com.example.ui.components.VerifiedMosqueCard
import com.example.ui.components.mosqueImageRes
import com.example.ui.viewmodel.EMosqueViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class ActiveLocationSheet { COUNTRY, STATE, CITY }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RegisterMosqueScreen(
    editingMosqueId: String?,
    viewModel: EMosqueViewModel,
    onBack: () -> Unit,
    onSaved: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val scope = rememberCoroutineScope()
    val mosquesState by viewModel.mosquesState.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    val existing = remember(mosquesState, editingMosqueId) {
        if (editingMosqueId == null) null
        else (mosquesState as? UiState.Success)?.data?.firstOrNull { it.id == editingMosqueId }
    }
    val isEditMode = existing != null
    val isPlacesConfigured = remember { GooglePlacesService.isConfigured() }

    // Cascading select-only location state (Country -> State -> City)
    var country by remember(existing) { mutableStateOf(existing?.country ?: "") }
    var state by remember(existing) { mutableStateOf(existing?.state ?: "") }
    var city by remember(existing) { mutableStateOf(existing?.city ?: "") }

    var countries by remember { mutableStateOf<List<String>>(emptyList()) }
    var states by remember { mutableStateOf<List<String>>(emptyList()) }
    var cities by remember { mutableStateOf<List<String>>(emptyList()) }

    var countriesLoading by remember { mutableStateOf(false) }
    var statesLoading by remember { mutableStateOf(false) }
    var citiesLoading by remember { mutableStateOf(false) }

    var countriesError by remember { mutableStateOf<String?>(null) }
    var statesError by remember { mutableStateOf<String?>(null) }
    var citiesError by remember { mutableStateOf<String?>(null) }

    var activeSheet by remember { mutableStateOf<ActiveLocationSheet?>(null) }

    // Google Maps verified mosque selection state
    var selectedPlace by remember(existing) {
        mutableStateOf(
            if (existing != null && existing.name.isNotBlank() && existing.address.isNotBlank()) {
                VerifiedMosquePlace(
                    placeId = existing.placeId,
                    name = existing.name,
                    address = existing.address,
                    latitude = existing.latitude,
                    longitude = existing.longitude,
                )
            } else null
        )
    }
    var mosqueSearchQuery by remember { mutableStateOf("") }
    var mosqueSuggestions by remember { mutableStateOf<List<VerifiedMosquePlace>>(emptyList()) }
    var isSearchingMosques by remember { mutableStateOf(false) }
    var mosqueSearchError by remember { mutableStateOf<String?>(null) }
    var hasSearchedMosques by remember { mutableStateOf(false) }
    var searchJob by remember { mutableStateOf<Job?>(null) }

    // Other editable mosque details
    var description by remember(existing) { mutableStateOf(existing?.description ?: "") }
    var contactPhone by remember(existing) { mutableStateOf(existing?.contactPhone ?: "") }
    var capacityText by remember(existing) { mutableStateOf(existing?.capacity?.toString() ?: "") }
    var imageKey by remember(existing) { mutableStateOf(existing?.imageKey ?: "courtyard") }
    var selectedAmenities by remember(existing) {
        mutableStateOf(existing?.amenities?.toSet() ?: setOf("Parking", "Wudu Area"))
    }
    var fajr by remember(existing) { mutableStateOf(existing?.prayerTimes?.fajr ?: "05:30 AM") }
    var dhuhr by remember(existing) { mutableStateOf(existing?.prayerTimes?.dhuhr ?: "01:15 PM") }
    var asr by remember(existing) { mutableStateOf(existing?.prayerTimes?.asr ?: "04:15 PM") }
    var maghrib by remember(existing) { mutableStateOf(existing?.prayerTimes?.maghrib ?: "06:30 PM") }
    var isha by remember(existing) { mutableStateOf(existing?.prayerTimes?.isha ?: "08:00 PM") }
    var jummah by remember(existing) { mutableStateOf(existing?.prayerTimes?.jummah ?: "01:30 PM") }
    var formError by remember { mutableStateOf<String?>(null) }

    fun loadCountries() {
        scope.launch {
            countriesLoading = true
            countriesError = null
            LocationDirectoryService.getCountries()
                .onSuccess { countries = it }
                .onFailure { countriesError = it.localizedMessage ?: "Failed to load countries." }
            countriesLoading = false
        }
    }

    fun loadStates(targetCountry: String) {
        if (targetCountry.isBlank()) return
        scope.launch {
            statesLoading = true
            statesError = null
            LocationDirectoryService.getStates(targetCountry)
                .onSuccess { list ->
                    if (country == targetCountry) states = list
                }
                .onFailure {
                    if (country == targetCountry) statesError = it.localizedMessage ?: "Failed to load states."
                }
            if (country == targetCountry) statesLoading = false
        }
    }

    fun loadCities(targetCountry: String, targetState: String) {
        if (targetCountry.isBlank() || targetState.isBlank()) return
        scope.launch {
            citiesLoading = true
            citiesError = null
            LocationDirectoryService.getCities(targetCountry, targetState)
                .onSuccess { list ->
                    if (country == targetCountry && state == targetState) cities = list
                }
                .onFailure {
                    if (country == targetCountry && state == targetState) {
                        citiesError = it.localizedMessage ?: "Failed to load cities."
                    }
                }
            if (country == targetCountry && state == targetState) citiesLoading = false
        }
    }

    fun clearMosqueSearchResults() {
        searchJob?.cancel()
        mosqueSearchQuery = ""
        mosqueSuggestions = emptyList()
        mosqueSearchError = null
        hasSearchedMosques = false
        isSearchingMosques = false
    }

    fun runMosqueSearch(queryText: String) {
        if (!isPlacesConfigured || country.isBlank() || state.isBlank() || city.isBlank()) return
        searchJob?.cancel()
        val targetCountry = country
        val targetState = state
        val targetCity = city
        searchJob = scope.launch {
            isSearchingMosques = true
            mosqueSearchError = null
            GooglePlacesService.searchMosques(
                query = queryText,
                city = targetCity,
                state = targetState,
                country = targetCountry,
            )
                .onSuccess { results ->
                    if (country == targetCountry && state == targetState && city == targetCity) {
                        mosqueSuggestions = results
                        hasSearchedMosques = true
                    }
                }
                .onFailure { err ->
                    if (country == targetCountry && state == targetState && city == targetCity) {
                        mosqueSuggestions = emptyList()
                        mosqueSearchError = err.localizedMessage ?: "Failed to search Google Maps."
                        hasSearchedMosques = true
                    }
                }
            if (country == targetCountry && state == targetState && city == targetCity) {
                isSearchingMosques = false
            }
        }
    }

    // Load A–Z country list immediately on open
    LaunchedEffect(Unit) {
        loadCountries()
    }

    // Preload downstream lists when editing an existing mosque with country/state saved
    LaunchedEffect(existing?.id) {
        if (existing != null) {
            if (existing.country.isNotBlank()) loadStates(existing.country)
            if (existing.country.isNotBlank() && existing.state.isNotBlank()) {
                loadCities(existing.country, existing.state)
            }
        }
    }

    // Debounced auto-search when user types in Google Maps search field after selecting city
    LaunchedEffect(mosqueSearchQuery, country, state, city, selectedPlace) {
        if (selectedPlace != null || !isPlacesConfigured) return@LaunchedEffect
        if (country.isBlank() || state.isBlank() || city.isBlank()) return@LaunchedEffect
        if (mosqueSearchQuery.trim().length < 2) return@LaunchedEffect
        delay(450L)
        runMosqueSearch(mosqueSearchQuery)
    }

    val canSubmit = if (isEditMode) {
        selectedPlace != null && city.isNotBlank()
    } else {
        country.isNotBlank() &&
            state.isNotBlank() &&
            city.isNotBlank() &&
            selectedPlace != null &&
            selectedPlace!!.placeId.length >= 5 &&
            selectedPlace!!.name.isNotBlank() &&
            selectedPlace!!.address.isNotBlank()
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = if (isEditMode) "Edit Mosque" else "Register Mosque",
                style = MaterialTheme.typography.headlineMedium,
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Text(
                    text = "1. Select Location (A–Z)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Choose Country, State, and City from the verified directory. Typing is disabled.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            item {
                StrictDropdownField(
                    label = "Country *",
                    value = country,
                    placeholder = "Select Country",
                    leadingIcon = Icons.Rounded.Public,
                    enabled = true,
                    isLoading = countriesLoading,
                    errorMessage = countriesError,
                    testTag = "country_dropdown_field",
                    onRetry = { loadCountries() },
                    onClick = { activeSheet = ActiveLocationSheet.COUNTRY },
                )
            }

            item {
                StrictDropdownField(
                    label = "State / Union Territory *",
                    value = state,
                    placeholder = if (country.isBlank()) "Select Country first" else "Select State / UT",
                    leadingIcon = Icons.Rounded.Map,
                    enabled = country.isNotBlank(),
                    isLoading = statesLoading,
                    errorMessage = statesError,
                    helperText = if (country.isBlank()) "Select a Country first to unlock States." else null,
                    testTag = "state_dropdown_field",
                    onRetry = { loadStates(country) },
                    onClick = { activeSheet = ActiveLocationSheet.STATE },
                )
            }

            item {
                StrictDropdownField(
                    label = "City / District *",
                    value = city,
                    placeholder = if (state.isBlank()) "Select State first" else "Select City / District",
                    leadingIcon = Icons.Rounded.LocationCity,
                    enabled = state.isNotBlank(),
                    isLoading = citiesLoading,
                    errorMessage = citiesError,
                    helperText = if (state.isBlank()) "Select a State first to unlock Cities." else null,
                    testTag = "city_dropdown_field",
                    onRetry = { loadCities(country, state) },
                    onClick = { activeSheet = ActiveLocationSheet.CITY },
                )
            }

            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "2. Select Verified Mosque (Google Maps)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Pick an existing mosque from Google Maps suggestions to save its verified name, address, and Place ID.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            item {
                val chosen = selectedPlace
                if (chosen != null) {
                    VerifiedMosqueCard(
                        place = chosen,
                        onChangeClick = {
                            selectedPlace = null
                            formError = null
                            clearMosqueSearchResults()
                        },
                    )
                } else {
                    GoogleMapsMosqueSearchSection(
                        city = city,
                        state = state,
                        country = country,
                        isApiKeyConfigured = isPlacesConfigured,
                        query = mosqueSearchQuery,
                        onQueryChange = {
                            mosqueSearchQuery = it.take(100)
                            formError = null
                        },
                        onSearchSubmit = { runMosqueSearch(mosqueSearchQuery) },
                        isSearching = isSearchingMosques,
                        searchError = mosqueSearchError,
                        hasSearched = hasSearchedMosques,
                        suggestions = mosqueSuggestions,
                        onSelectPlace = { picked ->
                            selectedPlace = picked
                            formError = null
                            mosqueSuggestions = emptyList()
                            mosqueSearchError = null
                        },
                    )
                }
            }

            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Mosque Details",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            item {
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(600) },
                    label = { Text("About the Mosque") },
                    placeholder = { Text("History, community programs, welcoming note...") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item {
                Text(text = "Cover Style", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    listOf("courtyard" to "Courtyard", "hero" to "Arches", "lantern" to "Lantern")
                        .forEach { (key, label) ->
                            val selected = imageKey == key
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outlineVariant,
                                        shape = RoundedCornerShape(12.dp),
                                    )
                                    .clickable { imageKey = key }
                                    .padding(4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f)) {
                                    MosquePhoto(
                                        drawableRes = mosqueImageRes(key),
                                        contentDescription = label,
                                        modifier = Modifier
                                            .matchParentSize()
                                            .clip(RoundedCornerShape(8.dp)),
                                    )
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Selected",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(4.dp)
                                                .size(20.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(vertical = 4.dp),
                                )
                            }
                        }
                }
            }

            item {
                Text(
                    text = "Daily Prayer Times",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PrayerInputField("Fajr", fajr, { fajr = it.take(20) }, Modifier.weight(1f))
                        PrayerInputField("Dhuhr", dhuhr, { dhuhr = it.take(20) }, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PrayerInputField("Asr", asr, { asr = it.take(20) }, Modifier.weight(1f))
                        PrayerInputField("Maghrib", maghrib, { maghrib = it.take(20) }, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PrayerInputField("Isha", isha, { isha = it.take(20) }, Modifier.weight(1f))
                        PrayerInputField("Jummah", jummah, { jummah = it.take(20) }, Modifier.weight(1f))
                    }
                }
            }

            item {
                Text(
                    text = "Contact & Capacity",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = contactPhone,
                        onValueChange = { contactPhone = it.take(30) },
                        label = { Text("Office Phone") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1.3f),
                    )
                    OutlinedTextField(
                        value = capacityText,
                        onValueChange = { capacityText = it.filter { ch -> ch.isDigit() }.take(6) },
                        label = { Text("Capacity") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(0.9f),
                    )
                }
            }

            item {
                Text(
                    text = "Amenities",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AvailableMosqueAmenities.forEach { amenity ->
                        val selected = amenity in selectedAmenities
                        FilterChip(
                            selected = selected,
                            onClick = {
                                selectedAmenities = if (selected) {
                                    selectedAmenities - amenity
                                } else {
                                    if (selectedAmenities.size < 12) selectedAmenities + amenity else selectedAmenities
                                }
                            },
                            label = { Text(amenity) },
                            shape = CircleShape,
                        )
                    }
                }
            }

            if (formError != null) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = formError!!,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
            }

            item {
                if (!canSubmit) {
                    Text(
                        text = if (isEditMode) {
                            "Select a verified mosque from Google Maps to save changes."
                        } else {
                            "Select Country, State, City, and a verified mosque from Google Maps to enable registration."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
                Button(
                    onClick = {
                        val chosen = selectedPlace
                        when {
                            !isEditMode && country.isBlank() -> formError = "Please select a Country."
                            !isEditMode && state.isBlank() -> formError = "Please select a State / Union Territory."
                            city.isBlank() -> formError = "Please select a City / District."
                            chosen == null || (!isEditMode && chosen.placeId.length < 5) ->
                                formError = "Please search and select a verified mosque from Google Maps."
                            else -> {
                                val draft = MosqueDraft(
                                    id = existing?.id,
                                    name = chosen.name,
                                    description = description,
                                    address = chosen.address,
                                    city = city,
                                    state = state,
                                    country = country,
                                    placeId = chosen.placeId,
                                    latitude = chosen.latitude,
                                    longitude = chosen.longitude,
                                    contactPhone = contactPhone,
                                    capacity = capacityText.toLongOrNull(),
                                    amenities = selectedAmenities.toList(),
                                    imageKey = imageKey,
                                    prayerTimes = PrayerTimes(
                                        fajr = fajr,
                                        dhuhr = dhuhr,
                                        asr = asr,
                                        maghrib = maghrib,
                                        isha = isha,
                                        jummah = jummah,
                                    ),
                                )
                                viewModel.saveMosque(draft, onSaved = onSaved)
                            }
                        }
                    },
                    enabled = !isSaving && canSubmit,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("save_mosque_button"),
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(if (isEditMode) "Save Changes" else "Register Verified Mosque")
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    when (activeSheet) {
        ActiveLocationSheet.COUNTRY -> AlphabeticalSelectionSheet(
            title = "Select Country",
            items = countries,
            selectedItem = country,
            isLoading = countriesLoading,
            errorMessage = countriesError,
            emptyMessage = "No countries available right now.",
            onRetry = { loadCountries() },
            onSelect = { picked ->
                activeSheet = null
                if (!picked.equals(country, ignoreCase = false)) {
                    country = picked
                    state = ""
                    city = ""
                    states = emptyList()
                    cities = emptyList()
                    statesError = null
                    citiesError = null
                    selectedPlace = null
                    formError = null
                    clearMosqueSearchResults()
                    loadStates(picked)
                }
            },
            onDismiss = { activeSheet = null },
        )

        ActiveLocationSheet.STATE -> AlphabeticalSelectionSheet(
            title = "Select State / UT",
            items = states,
            selectedItem = state,
            isLoading = statesLoading,
            errorMessage = statesError,
            emptyMessage = "No states or union territories returned for $country.",
            onRetry = { loadStates(country) },
            onSelect = { picked ->
                activeSheet = null
                if (!picked.equals(state, ignoreCase = false)) {
                    state = picked
                    city = ""
                    cities = emptyList()
                    citiesError = null
                    selectedPlace = null
                    formError = null
                    clearMosqueSearchResults()
                    loadCities(country, picked)
                }
            },
            onDismiss = { activeSheet = null },
        )

        ActiveLocationSheet.CITY -> AlphabeticalSelectionSheet(
            title = "Select City / District",
            items = cities,
            selectedItem = city,
            isLoading = citiesLoading,
            errorMessage = citiesError,
            emptyMessage = "No cities or districts returned for $state.",
            onRetry = { loadCities(country, state) },
            onSelect = { picked ->
                activeSheet = null
                if (!picked.equals(city, ignoreCase = false)) {
                    city = picked
                    selectedPlace = null
                    formError = null
                    clearMosqueSearchResults()
                    if (isPlacesConfigured) {
                        runMosqueSearch("")
                    }
                }
            },
            onDismiss = { activeSheet = null },
        )

        null -> Unit
    }
}

@Composable
private fun PrayerInputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier,
    )
}
