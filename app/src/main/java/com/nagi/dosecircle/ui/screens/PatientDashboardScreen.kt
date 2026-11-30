
package com.nagi.dosecircle.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nagi.dosecircle.data.model.SharedProfile
import com.nagi.dosecircle.data.repository.PatientDoseEvent
import com.nagi.dosecircle.data.repository.PatientMedication
import com.nagi.dosecircle.util.RefillPrediction
import com.nagi.dosecircle.util.predictRunOut
import com.nagi.dosecircle.viewmodel.PatientDashboardViewModel
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

private val ColorTaken = Color(0xFF2E7D32)
private val ColorSkipped = Color(0xFFEF6C00)
private val ColorMissed = Color(0xFFC62828)
private val ColorPending = Color(0xFF1565C0)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PatientDashboardScreen(
    viewModel: PatientDashboardViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()

    val predictions = remember(state.medications) {
        state.medications.mapNotNull { medication ->
            try {
                if (medication.scheduleIsActive != true) {
                    return@mapNotNull null
                }

                val daysCount = medication.scheduleDaysCount
                    ?: return@mapNotNull null

                val timesPerDay = medication.times.size

                if (daysCount !in 1..7 || timesPerDay <= 0) {
                    return@mapNotNull null
                }

                val endDate = medication.scheduleEndDate?.let { millis ->
                    Instant.ofEpochMilli(millis)
                        .atZone(ZoneId.systemDefault())
                        .toLocalDate()
                }

                val result = predictRunOut(
                    stockCount = medication.stockCount,
                    timesPerDay = timesPerDay,
                    daysOfWeekCount = daysCount,
                    today = LocalDate.now(),
                    endDate = endDate
                )

                medication.id to result
            } catch (_: Exception) {
                null
            }
        }.toMap()
    }

    val soonMedications = state.medications.filter { medication ->
        val result = predictions[medication.id]
        result is RefillPrediction.RunsOut && result.daysLeft <= 5
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = state.patientName.ifBlank { "Patient Dashboard" }
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        },
        modifier = modifier
    ) { innerPadding ->
        when {
            state.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            state.accessDeniedMessage != null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = state.accessDeniedMessage ?: "You no longer have access.",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item(key = "patient_profile") {
                        PatientProfileSection(sharedProfile = state.sharedProfile)
                    }

                    if (soonMedications.isNotEmpty()) {
                        item(key = "refill_summary") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Needs refill soon",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = soonMedications.joinToString {
                                            it.name
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    if (state.recentDoses.isEmpty() && state.medications.isEmpty()) {
                        item(key = "empty_meds_doses") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No medications or dose history available yet.",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        // Today's counts
                        item(key = "today_counts") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Today's Summary",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CountCard("Taken", state.takenToday, ColorTaken, Modifier.weight(1f))
                                    CountCard("Skipped", state.skippedToday, ColorSkipped, Modifier.weight(1f))
                                    CountCard("Missed", state.missedToday, ColorMissed, Modifier.weight(1f))
                                    CountCard("Pending", state.pendingToday, ColorPending, Modifier.weight(1f))
                                }
                            }
                        }

                        // 7-day adherence
                        item(key = "adherence") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "7-Day Adherence",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${state.adherencePercent}%",
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        // Missed doses
                        if (state.missedDoses.isNotEmpty()) {
                            item(key = "missed_header") {
                                Text(
                                    text = "Missed doses",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = ColorMissed
                                )
                            }
                            items(state.missedDoses, key = { "missed_${it.id}" }) { dose ->
                                MissedDoseCard(dose = dose)
                            }
                        }

                        // Recent doses
                        item(key = "recent_header") {
                            Text(
                                text = "Recent doses",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (state.recentDoses.isEmpty()) {
                            item(key = "recent_empty") {
                                Text(
                                    text = "No doses recorded in the last 7 days.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            items(state.recentDoses, key = { "recent_${it.id}" }) { dose ->
                                RecentDoseCard(dose = dose)
                            }
                        }

                        // Medicines
                        item(key = "medicines_header") {
                            Text(
                                text = "Medicines",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (state.medications.isEmpty()) {
                            item(key = "medicines_empty") {
                                Text(
                                    text = "No medicines listed.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            items(state.medications, key = { "med_${it.id}" }) { medication ->
                                PatientMedicationCard(
                                    medication = medication,
                                    prediction = predictions[medication.id]
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CountCard(
    label: String,
    count: Int,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = accentColor.copy(alpha = 0.1f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = accentColor
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = accentColor
            )
        }
    }
}

@Composable
private fun MissedDoseCard(dose: PatientDoseEvent) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = ColorMissed.copy(alpha = 0.12f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Text(
                text = dose.medicationName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = ColorMissed
            )
            if (dose.dosage.isNotBlank()) {
                Text(
                    text = dose.dosage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Scheduled: ${formatDateTime(dose.scheduledTime)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RecentDoseCard(dose: PatientDoseEvent) {
    val chipColor = when (dose.status.uppercase(Locale.ROOT)) {
        "TAKEN" -> ColorTaken
        "SKIPPED" -> ColorSkipped
        "MISSED" -> ColorMissed
        else -> ColorPending
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = dose.medicationName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                if (dose.dosage.isNotBlank()) {
                    Text(
                        text = dose.dosage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = formatDateTime(dose.scheduledTime),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(chipColor)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = dose.status.uppercase(Locale.ROOT),
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun PatientMedicationCard(
    medication: PatientMedication,
    prediction: RefillPrediction?
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = medication.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )

                if (medication.isLowStock) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(ColorMissed)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "Low stock",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (medication.dosage.isNotBlank()) {
                Text(
                    text = "Dosage: ${medication.dosage}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (medication.times.isNotEmpty()) {
                val formattedTimes = medication.times.joinToString(", ") { (h, m) ->
                    String.format(Locale.getDefault(), "%02d:%02d", h, m)
                }
                Text(
                    text = "Times: $formattedTimes",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = "Stock: ${medication.stockCount}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            when (val result = prediction) {
                is RefillPrediction.RunsOut -> {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Runs out around ${
                            result.date.format(DateTimeFormatter.ofPattern("d MMM"))
                        } (${result.daysLeft} days left)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (result.daysLeft <= 5) {
                        Spacer(modifier = Modifier.height(2.dp))
                        RefillSoonBadge()
                    }
                }

                RefillPrediction.OutOfStock -> {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Out of stock",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                else -> Unit
            }
        }
    }
}

@Composable
private fun RefillSoonBadge() {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(ColorMissed)
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(
            text = "Refill soon",
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold
        )
    }
}

private fun formatDateTime(millis: Long): String {
    val sdf = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
    return sdf.format(Date(millis))
}

@Composable
private fun PatientProfileSection(
    sharedProfile: SharedProfile?,
    modifier: Modifier = Modifier
) {
    var isExpanded by remember { mutableStateOf(true) }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isExpanded = !isExpanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Profile",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = { isExpanded = !isExpanded }) {
                    Icon(
                        imageVector = if (isExpanded) {
                            Icons.Default.KeyboardArrowUp
                        } else {
                            Icons.Default.KeyboardArrowDown
                        },
                        contentDescription = if (isExpanded) "Collapse Profile" else "Expand Profile"
                    )
                }
            }

            if (isExpanded) {
                Spacer(modifier = Modifier.height(8.dp))
                if (sharedProfile == null || !sharedProfile.hasDisplayableInfo()) {
                    Text(
                        text = "Profile not shared",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (sharedProfile.fullName.isNotBlank()) {
                            ProfileInfoRow("Full name", sharedProfile.fullName)
                        }
                        if (sharedProfile.age != null) {
                            ProfileInfoRow("Age", "${sharedProfile.age}")
                        }
                        if (sharedProfile.bloodGroup.isNotBlank()) {
                            ProfileInfoRow("Blood group", sharedProfile.bloodGroup)
                        }
                        if (sharedProfile.allergies.isNotBlank()) {
                            ProfileInfoRow("Allergies", sharedProfile.allergies)
                        }
                        if (sharedProfile.longTermConditions.isNotBlank()) {
                            ProfileInfoRow("Long-term conditions", sharedProfile.longTermConditions)
                        }
                        if (sharedProfile.emergencyContactName.isNotBlank() || sharedProfile.emergencyContactPhone.isNotBlank()) {
                            val contact = listOf(sharedProfile.emergencyContactName, sharedProfile.emergencyContactPhone)
                                .filter { it.isNotBlank() }
                                .joinToString(" • ")
                            ProfileInfoRow("Emergency contact", contact)
                        }
                        if (sharedProfile.doctorName.isNotBlank() || sharedProfile.doctorPhone.isNotBlank()) {
                            val doctor = listOf(sharedProfile.doctorName, sharedProfile.doctorPhone)
                                .filter { it.isNotBlank() }
                                .joinToString(" • ")
                            ProfileInfoRow("Doctor", doctor)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileInfoRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.4f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.6f)
        )
    }
}
