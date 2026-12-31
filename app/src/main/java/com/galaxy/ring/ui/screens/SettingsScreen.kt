package com.galaxy.ring.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.galaxy.ring.GalaxyRingApp
import com.galaxy.ring.data.ConnectionState
import com.galaxy.ring.data.MonitorConfig
import com.galaxy.ring.data.MonitorMetric
import com.galaxy.ring.data.MonitoringSchedule
import com.galaxy.ring.data.MonitoringSettings
import com.galaxy.ring.data.ScreenBrightness
import com.galaxy.ring.sync.RingScheduledService
import com.galaxy.ring.ui.applyMonitoringChange
import com.galaxy.ring.ui.theme.SectionHeader
import com.galaxy.ring.ui.theme.ShapeMedium
import com.galaxy.ring.ui.theme.ShapeSmall
import com.galaxy.ring.ui.theme.Spacing
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    onOpenHealthRationale: () -> Unit,
    hasHealthPermissions: Boolean,
    onRequestHealthPermissions: () -> Unit = {},
    onOpenAdmin: () -> Unit = {},
    onOpenHistory: () -> Unit = {}
) {
    val context = LocalContext.current
    val app = GalaxyRingApp.instance
    val repo = app.healthRepository
    val scope = rememberCoroutineScope()
    var adminTapCount by remember { mutableIntStateOf(0) }
    var isAdminUnlocked by remember { mutableStateOf(true) }

    var isKeepConnected by remember { mutableStateOf(repo.isKeepConnected) }
    var isBondingEnabled by remember { mutableStateOf(repo.isBondingEnabled) }
    val monitoringSettings = remember { MonitoringSettings(context) }
    var selectedBrightness by remember { mutableStateOf(monitoringSettings.screenBrightness) }
    var brightnessStatusMessage by remember { mutableStateOf<String?>(null) }
    var showBatteryPromptDialog by remember { mutableStateOf(false) }

    var hrConfig by remember { mutableStateOf(monitoringSettings.config(MonitorMetric.HEART_RATE)) }
    var spo2Config by remember { mutableStateOf(monitoringSettings.config(MonitorMetric.SPO2)) }
    var hrvConfig by remember { mutableStateOf(monitoringSettings.config(MonitorMetric.HRV)) }
    var stressConfig by remember { mutableStateOf(monitoringSettings.config(MonitorMetric.STRESS)) }

    var apneaSnoring by remember { mutableStateOf(repo.apneaLoudSnoring) }
    var apneaSleepiness by remember { mutableStateOf(repo.apneaDaytimeSleepiness) }
    var apneaPauses by remember { mutableStateOf(repo.apneaObservedPauses) }

    val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    val isIgnoringBatteryOptimizations = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true
    } else true

    fun checkAndPromptBatteryOptimization() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !isIgnoringBatteryOptimizations) {
            showBatteryPromptDialog = true
        }
    }

    // Single shared path for pushing monitoring changes to the scheduler (A2-P2.5).
    // HeartScreen calls the same helper, so both screens produce the same service state.
    fun updateMonitoringService() {
        applyMonitoringChange(context) { checkAndPromptBatteryOptimization() }
    }

    if (showBatteryPromptDialog) {
        AlertDialog(
            onDismissRequest = { showBatteryPromptDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.BatteryAlert,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text("Battery Optimization Setting")
            },
            text = {
                Text("Android power managers put background processes into deep sleep. To keep Galaxy Ring connected and run scheduled checks reliably when the screen is locked, exclude the app from battery restrictions.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showBatteryPromptDialog = false
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                            try {
                                val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                context.startActivity(intent)
                            } catch (_: Exception) {
                                val appIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", context.packageName, null)
                                }
                                context.startActivity(appIntent)
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text("Exclude App", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showBatteryPromptDialog = false }) {
                    Text("Later")
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg)
    ) {
        item { Spacer(modifier = Modifier.height(Spacing.xs)) }

        // 1. Screen Brightness / Ring Display (Off / Dim / Soft / Strong)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = ShapeMedium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            ) {
                Column(modifier = Modifier.padding(Spacing.lg)) {
                    SectionHeader(
                        title = "Screen Brightness",
                        subtitle = "Current: ${selectedBrightness.label}"
                    )

                    Spacer(modifier = Modifier.height(Spacing.md))

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(Spacing.xs)
                    ) {
                        ScreenBrightness.values().forEach { brightness ->
                            val selected = selectedBrightness == brightness
                            val chipLabel = when (brightness) {
                                ScreenBrightness.OFF -> "Off"
                                ScreenBrightness.DIM -> "Dim"
                                ScreenBrightness.SOFT -> "Soft"
                                ScreenBrightness.STRONG -> "Strong"
                            }
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedBrightness = brightness
                                    monitoringSettings.screenBrightness = brightness
                                    scope.launch {
                                        val ok = app.bleRepository.setScreenBrightness(brightness, isUserInitiated = true)
                                        if (!ok && app.bleRepository.connectionState.value is ConnectionState.Ready) {
                                            brightnessStatusMessage = "Ring did not confirm display change"
                                        } else {
                                            brightnessStatusMessage = null
                                        }
                                    }
                                },
                                label = {
                                    Text(
                                        text = chipLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("brightness_chip_${brightness.name.lowercase()}"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        }
                    }

                    if (brightnessStatusMessage != null) {
                        Spacer(modifier = Modifier.height(Spacing.sm))
                        Text(
                            text = brightnessStatusMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.testTag("brightness_error_message")
                        )
                    }
                }
            }
        }

        // Biometric History & Calendar Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("history_calendar_entry_card"),
                shape = ShapeMedium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            ) {
                Column(modifier = Modifier.padding(Spacing.lg)) {
                    SectionHeader(
                        title = "Biometric Calendar & History",
                        subtitle = "Browse past days, timelines, and recorded vitals"
                    )

                    Spacer(modifier = Modifier.height(Spacing.md))

                    OutlinedButton(
                        onClick = onOpenHistory,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("open_history_calendar_button"),
                        shape = ShapeSmall
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(Spacing.sm))
                        Text(
                            text = "View History Calendar",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                }
            }
        }

        // 1. Connection Keep-Alive & Pairing Section
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = ShapeMedium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            ) {
                Column(modifier = Modifier.padding(Spacing.lg)) {
                    SectionHeader(
                        title = "Connection & Pairing",
                        subtitle = "Hold BLE GATT link and configure OS-level bonding"
                    )

                    Spacer(modifier = Modifier.height(Spacing.md))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Bluetooth,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(Spacing.md))
                            Column {
                                Text(
                                    text = "Keep ring connected",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Hold GATT connection via foreground service",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Switch(
                            checked = isKeepConnected,
                            onCheckedChange = { enabled ->
                                isKeepConnected = enabled
                                repo.isKeepConnected = enabled
                                if (enabled) {
                                    checkAndPromptBatteryOptimization()
                                    RingScheduledService.start(context)
                                } else {
                                    val anyEnabled = hrConfig.enabled || spo2Config.enabled || hrvConfig.enabled || stressConfig.enabled
                                    if (!anyEnabled) {
                                        RingScheduledService.stop(context)
                                    }
                                }
                            },
                            modifier = Modifier.testTag("keep_connected_toggle"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                checkedTrackColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(Spacing.lg))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Link,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(Spacing.md))
                            Column {
                                Text(
                                    text = "Pair / bond ring",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "OS-level bonding for faster reconnection",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Switch(
                            checked = isBondingEnabled,
                            onCheckedChange = { enabled ->
                                isBondingEnabled = enabled
                                repo.isBondingEnabled = enabled
                            },
                            modifier = Modifier.testTag("bonding_toggle"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                checkedTrackColor = MaterialTheme.colorScheme.tertiary
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(Spacing.md))
                    Text(
                        text = "Note: Pairing improves reconnection; keeping the link while the app is closed requires the foreground service notification ('Keep ring connected').",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 2. Health Monitoring Section
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = ShapeMedium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            ) {
                Column(modifier = Modifier.padding(Spacing.lg)) {
                    SectionHeader(
                        title = "Health Monitoring",
                        subtitle = "Automated background biometric logging"
                    )

                    Spacer(modifier = Modifier.height(Spacing.md))

                    // 1. All-day Heart Rate
                    HealthMonitoringMetricRow(
                        metric = MonitorMetric.HEART_RATE,
                        config = hrConfig,
                        onEnabledChange = { enabled ->
                            monitoringSettings.setEnabled(MonitorMetric.HEART_RATE, enabled)
                            hrConfig = monitoringSettings.config(MonitorMetric.HEART_RATE)
                            updateMonitoringService()
                        },
                        onIntervalChange = { minutes ->
                            monitoringSettings.setIntervalMin(MonitorMetric.HEART_RATE, minutes)
                            hrConfig = monitoringSettings.config(MonitorMetric.HEART_RATE)
                            updateMonitoringService()
                        }
                    )

                    Spacer(modifier = Modifier.height(Spacing.md))
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)))
                    Spacer(modifier = Modifier.height(Spacing.md))

                    // 2. Regular Blood oxygen
                    HealthMonitoringMetricRow(
                        metric = MonitorMetric.SPO2,
                        config = spo2Config,
                        onEnabledChange = { enabled ->
                            monitoringSettings.setEnabled(MonitorMetric.SPO2, enabled)
                            spo2Config = monitoringSettings.config(MonitorMetric.SPO2)
                            updateMonitoringService()
                        },
                        onIntervalChange = { minutes ->
                            monitoringSettings.setIntervalMin(MonitorMetric.SPO2, minutes)
                            spo2Config = monitoringSettings.config(MonitorMetric.SPO2)
                            updateMonitoringService()
                        }
                    )

                    Spacer(modifier = Modifier.height(Spacing.md))
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)))
                    Spacer(modifier = Modifier.height(Spacing.md))

                    // 3. Regular HRV
                    HealthMonitoringMetricRow(
                        metric = MonitorMetric.HRV,
                        config = hrvConfig,
                        onEnabledChange = { enabled ->
                            monitoringSettings.setEnabled(MonitorMetric.HRV, enabled)
                            hrvConfig = monitoringSettings.config(MonitorMetric.HRV)
                            updateMonitoringService()
                        },
                        onIntervalChange = { minutes ->
                            monitoringSettings.setIntervalMin(MonitorMetric.HRV, minutes)
                            hrvConfig = monitoringSettings.config(MonitorMetric.HRV)
                            updateMonitoringService()
                        }
                    )

                    Spacer(modifier = Modifier.height(Spacing.md))
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)))
                    Spacer(modifier = Modifier.height(Spacing.md))

                    // 4. Scheduled Stress
                    HealthMonitoringMetricRow(
                        metric = MonitorMetric.STRESS,
                        config = stressConfig,
                        onEnabledChange = { enabled ->
                            monitoringSettings.setEnabled(MonitorMetric.STRESS, enabled)
                            stressConfig = monitoringSettings.config(MonitorMetric.STRESS)
                            updateMonitoringService()
                        },
                        onIntervalChange = { minutes ->
                            monitoringSettings.setIntervalMin(MonitorMetric.STRESS, minutes)
                            stressConfig = monitoringSettings.config(MonitorMetric.STRESS)
                            updateMonitoringService()
                        }
                    )

                    Spacer(modifier = Modifier.height(Spacing.lg))
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)))
                    Spacer(modifier = Modifier.height(Spacing.lg))

                    // Last Run info
                    Text(
                        text = "Last Scheduled Run",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(Spacing.xxs))
                    val lastRunTime = if (repo.lastScheduleRunTimestamp > 0) {
                        SimpleDateFormat("MMM d, HH:mm:ss", Locale.getDefault()).format(Date(repo.lastScheduleRunTimestamp))
                    } else {
                        "Never run yet"
                    }
                    Text(
                        text = "Time: $lastRunTime",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (repo.lastScheduleRunResult != null) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Result: ${repo.lastScheduleRunResult}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (repo.lastScheduleRunResult?.contains("Error") == true || repo.lastScheduleRunResult?.contains("skipped") == true) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }

        // Sleep Breathing & Apnea Screening Self-Report Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = ShapeMedium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            ) {
                Column(modifier = Modifier.padding(Spacing.lg)) {
                    SectionHeader(
                        title = "Sleep Apnea Screening Symptoms",
                        subtitle = "Self-reported symptoms for overnight breathing risk heuristic"
                    )

                    Spacer(modifier = Modifier.height(Spacing.md))

                    Text(
                        text = "These indicators are used as weighted factors alongside your Galaxy Ring nocturnal SpO₂ and sleep continuity metrics in the Overnight Breathing Indicators screening card:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(Spacing.sm))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable {
                                val next = !apneaSnoring
                                apneaSnoring = next
                                repo.apneaLoudSnoring = next
                            }
                            .testTag("apnea_snoring_row"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = apneaSnoring,
                            onCheckedChange = { next ->
                                apneaSnoring = next
                                repo.apneaLoudSnoring = next
                            },
                            colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary)
                        )
                        Spacer(modifier = Modifier.width(Spacing.xs))
                        Text(
                            text = "Habitual or loud snoring",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable {
                                val next = !apneaSleepiness
                                apneaSleepiness = next
                                repo.apneaDaytimeSleepiness = next
                            }
                            .testTag("apnea_sleepiness_row"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = apneaSleepiness,
                            onCheckedChange = { next ->
                                apneaSleepiness = next
                                repo.apneaDaytimeSleepiness = next
                            },
                            colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary)
                        )
                        Spacer(modifier = Modifier.width(Spacing.xs))
                        Text(
                            text = "Excessive daytime tiredness / somnolence",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable {
                                val next = !apneaPauses
                                apneaPauses = next
                                repo.apneaObservedPauses = next
                            }
                            .testTag("apnea_pauses_row"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = apneaPauses,
                            onCheckedChange = { next ->
                                apneaPauses = next
                                repo.apneaObservedPauses = next
                            },
                            colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary)
                        )
                        Spacer(modifier = Modifier.width(Spacing.xs))
                        Text(
                            text = "Observed breathing pauses or gasping during sleep",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // 2. Battery Optimization & Background Execution Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = ShapeMedium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            ) {
                Column(modifier = Modifier.padding(Spacing.lg)) {
                    SectionHeader(
                        title = "Battery Optimization Exclusion",
                        subtitle = if (isIgnoringBatteryOptimizations) "Exclusion active (Unrestricted)" else "Optimization may pause checks"
                    )

                    Spacer(modifier = Modifier.height(Spacing.md))

                    Text(
                        text = "Android power managers put background processes into deep sleep. To keep scheduled checks running reliably when the screen is locked, exclude Galaxy Ring from battery restrictions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(Spacing.md))

                    OutlinedButton(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                try {
                                    val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                    context.startActivity(intent)
                                } catch (e: Exception) {
                                    val appIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                        data = Uri.fromParts("package", context.packageName, null)
                                    }
                                    context.startActivity(appIntent)
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("battery_optimization_button"),
                        shape = ShapeSmall
                    ) {
                        Icon(imageVector = Icons.Outlined.BatteryChargingFull, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(Spacing.sm))
                        Text(if (isIgnoringBatteryOptimizations) "Battery Settings (Active)" else "Exclude from Battery Restrictions")
                    }
                }
            }
        }

        // 3. Health Connect Integration Status Card
        item {
            val healthWriter = app.healthConnectWriter
            val lastWriteTime by healthWriter.lastWriteTimeFlow.collectAsState()
            val lastWriteError by healthWriter.lastWriteErrorFlow.collectAsState()
            val lastWriteStatus by healthWriter.lastWriteStatusFlow.collectAsState()

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = ShapeMedium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            ) {
                Column(modifier = Modifier.padding(Spacing.lg)) {
                    SectionHeader(
                        title = "Health Connect Status",
                        subtitle = if (hasHealthPermissions) "Permitted: Yes (All permissions granted)" else "Permitted: No (Permissions required)"
                    )

                    Spacer(modifier = Modifier.height(Spacing.md))

                    if (!hasHealthPermissions) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(ShapeSmall)
                                .background(MaterialTheme.colorScheme.error.copy(alpha = 0.12f))
                                .padding(Spacing.md)
                        ) {
                            Text(
                                text = "Health Connect permission required to write HR, SpO₂, steps, and sleep records to Android Health Connect.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(Spacing.sm))
                            Button(
                                onClick = onRequestHealthPermissions,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("connect_health_connect_button"),
                                shape = ShapeSmall,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            ) {
                                Text(
                                    text = "Connect Health Connect",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(Spacing.md))
                    }

                    // Status Breakdown
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ShapeSmall)
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            .padding(Spacing.md),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Permission granted:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (hasHealthPermissions) "Granted" else "Denied",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = if (hasHealthPermissions) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Last write time:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val timeText = if (lastWriteTime != null && lastWriteTime!! > 0L) {
                                SimpleDateFormat("MMM d, h:mm:ss a", Locale.US).format(Date(lastWriteTime!!))
                            } else {
                                "No writes yet"
                            }
                            Text(
                                text = timeText,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Last write result:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = lastWriteStatus,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (lastWriteTime != null) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Last error:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = lastWriteError ?: "None",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (lastWriteError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(Spacing.sm))

                    Text(
                        text = "Synchronizes steps, heart rate, oxygen saturation (SpO₂), skin temperature, and sleep stages directly with Android Health Connect.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(Spacing.sm))

                    // Helpful Tip for Sleep
                    Text(
                        text = "Tip: If sleep is empty after wearing the ring overnight, keep the ring connected for a few moments and tap Sync again.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Spacer(modifier = Modifier.height(Spacing.md))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable { onOpenHealthRationale() }
                            .testTag("health_rationale_row"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(Spacing.sm))
                        Text(
                            text = "View Permissions Rationale & Data Privacy",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Wellness Disclaimer & Privacy Notice (Google Play Health Apps compliance)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = ShapeMedium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
            ) {
                Column(modifier = Modifier.padding(Spacing.lg)) {
                    SectionHeader(
                        title = "Privacy & Wellness Notice",
                        subtitle = "How your data is handled"
                    )
                    Spacer(modifier = Modifier.height(Spacing.sm))
                    Text(
                        text = "Your biometric readings are stored locally on this device and synced only to Android Health Connect when you grant permission. You can revoke permissions at any time in Android settings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(Spacing.sm))
                    Text(
                        text = "Not a medical device: Metrics and insights are intended for general wellness and fitness purposes only, and are not intended to diagnose, treat, cure, or prevent any disease.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Advanced Section: Diagnostics & Admin (One entry point under Settings -> Advanced)
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_debug_top_card"),
                shape = ShapeMedium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            ) {
                Column(modifier = Modifier.padding(Spacing.lg)) {
                    SectionHeader(
                        title = "Advanced",
                        subtitle = "Diagnostics and troubleshooting tools"
                    )

                    Spacer(modifier = Modifier.height(Spacing.md))

                    Button(
                        onClick = onOpenAdmin,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("open_admin_panel_button"),
                        shape = ShapeSmall,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.BugReport,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(Spacing.sm))
                        Text(
                            text = "Open Admin Panel",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                }
            }
        }

        // App version info
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = ShapeMedium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(Spacing.lg),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Galaxy Ring Companion v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Dedicated companion for Galaxy Ring BLE peripherals",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(32.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HealthMonitoringMetricRow(
    metric: MonitorMetric,
    config: MonitorConfig,
    onEnabledChange: (Boolean) -> Unit,
    onIntervalChange: (Int) -> Unit
) {
    val intervalStr = if (config.intervalMin % 60 == 0) "${config.intervalMin / 60}h" else "${config.intervalMin}m"
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = metric.label,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (config.enabled) "Every $intervalStr" else "Disabled",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (config.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = config.enabled,
                onCheckedChange = onEnabledChange,
                modifier = Modifier.testTag("monitor_${metric.prefKey}_toggle"),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = MaterialTheme.colorScheme.primary
                )
            )
        }

        if (config.enabled) {
            Spacer(modifier = Modifier.height(Spacing.sm))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs)
            ) {
                MonitoringSchedule.INTERVAL_OPTIONS_MIN.forEach { minutes ->
                    val selected = config.intervalMin == minutes
                    val label = if (minutes % 60 == 0) "${minutes / 60}h" else "${minutes}m"
                    FilterChip(
                        selected = selected,
                        onClick = { onIntervalChange(minutes) },
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("interval_chip_${metric.prefKey}_$minutes"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                }
            }
        }
    }
}
