package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.Announcement
import com.example.data.AnnouncementPriority
import com.example.data.CommunityEvent
import com.example.data.EventCategory
import com.example.data.Mosque
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PostAnnouncementSheet(
    mosque: Mosque,
    existing: Announcement?,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (title: String, body: String, priority: AnnouncementPriority) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var body by remember(existing) { mutableStateOf(existing?.body ?: "") }
    var priority by remember(existing) { mutableStateOf(existing?.parsedPriority() ?: AnnouncementPriority.NORMAL) }
    var localError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (existing == null) "Post Announcement" else "Edit Announcement",
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                text = mosque.name,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(120); localError = null },
                label = { Text("Headline") },
                placeholder = { Text("e.g., Updated Jummah Timing") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("announcement_title_input"),
            )

            OutlinedTextField(
                value = body,
                onValueChange = { body = it.take(1000); localError = null },
                label = { Text("Message") },
                placeholder = { Text("Share details with the community...") },
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("announcement_body_input"),
            )

            Text("Priority", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AnnouncementPriority.entries.forEach { level ->
                    FilterChip(
                        selected = priority == level,
                        onClick = { priority = level },
                        label = { Text(level.label) },
                        shape = CircleShape,
                    )
                }
            }

            if (localError != null) {
                Text(
                    text = localError!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    when {
                        title.trim().length < 2 -> localError = "Please enter a short headline (min 2 chars)."
                        body.trim().length < 4 -> localError = "Please write a message (min 4 chars)."
                        else -> onSave(title, body, priority)
                    }
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("publish_announcement_button"),
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(if (existing == null) "Publish Announcement" else "Save Changes")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PostEventSheet(
    mosque: Mosque,
    existing: CommunityEvent?,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        description: String,
        category: EventCategory,
        dateLabel: String,
        timeLabel: String,
        locationNote: String,
        eventEpochMillis: Long,
    ) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val defaultDateLabel = remember {
        SimpleDateFormat("EEE, MMM d", Locale.US).format(Date(System.currentTimeMillis() + 86_400_000L))
    }

    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var description by remember(existing) { mutableStateOf(existing?.description ?: "") }
    var category by remember(existing) { mutableStateOf(existing?.parsedCategory() ?: EventCategory.COMMUNITY) }
    var dateLabel by remember(existing) { mutableStateOf(existing?.dateLabel ?: defaultDateLabel) }
    var timeLabel by remember(existing) { mutableStateOf(existing?.timeLabel ?: "7:30 PM - 9:00 PM") }
    var locationNote by remember(existing) { mutableStateOf(existing?.locationNote ?: "") }
    var localError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (existing == null) "Add Community Event" else "Edit Event",
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                text = mosque.name,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(120); localError = null },
                label = { Text("Event Title") },
                placeholder = { Text("e.g., Friday Seerah Circle") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("event_title_input"),
            )

            Text("Category", style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                EventCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat.label) },
                        shape = CircleShape,
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = dateLabel,
                    onValueChange = { dateLabel = it.take(60); localError = null },
                    label = { Text("Date") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = timeLabel,
                    onValueChange = { timeLabel = it.take(40); localError = null },
                    label = { Text("Time") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                )
            }

            OutlinedTextField(
                value = locationNote,
                onValueChange = { locationNote = it.take(120) },
                label = { Text("Hall / Room (Optional)") },
                placeholder = { Text("e.g., Main Prayer Hall") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it.take(1000) },
                label = { Text("Description (Optional)") },
                placeholder = { Text("Speaker, registration details, refreshments...") },
                minLines = 3,
                maxLines = 5,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            if (localError != null) {
                Text(
                    text = localError!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    when {
                        title.trim().length < 2 -> localError = "Please enter an event title."
                        dateLabel.trim().length < 2 -> localError = "Please enter the event date."
                        timeLabel.trim().length < 2 -> localError = "Please enter the event time."
                        else -> onSave(
                            title,
                            description,
                            category,
                            dateLabel,
                            timeLabel,
                            locationNote,
                            existing?.eventEpochMillis?.takeIf { it > 0L } ?: System.currentTimeMillis(),
                        )
                    }
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("publish_event_button"),
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(if (existing == null) "Publish Event" else "Save Changes")
            }
        }
    }
}
