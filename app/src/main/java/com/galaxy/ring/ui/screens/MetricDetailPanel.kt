package com.galaxy.ring.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.galaxy.ring.data.MetricPoint
import com.galaxy.ring.data.MetricStats
import com.galaxy.ring.data.MonitoringSchedule
import com.galaxy.ring.data.SleepRecordParser
import com.galaxy.ring.ui.components.EmptyState
import com.galaxy.ring.ui.theme.Spacing
import java.util.Calendar

private fun startOfDay(timestamp: Long): Long = Calendar.getInstance().apply {
    timeInMillis = timestamp
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

private fun intervalLabel(minutes: Int): String =
    if (minutes % 60 == 0) "${minutes / 60}h" else "${minutes}m"

/**
 * Detail panel for one metric (HR, SpO2, HRV or Stress) and one selected day:
 *  - optional scheduled-monitoring toggle + interval
 *  - day line chart (00:00 - 24:00)
 *  - Min | Avg | Max
 *  - "Detailed data" list: time + value, newest first
 * Only real readings are drawn or listed; an empty day shows a message, never placeholder data.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MetricDetailPanel(
    title: String,
    unit: String,
    points: List<MetricPoint>,
    modifier: Modifier = Modifier,
    monitoringLabel: String? = null,
    monitoringEnabled: Boolean = true,
    intervalMinutes: Int = 30,
    onMonitoringEnabledChange: ((Boolean) -> Unit)? = null,
    onIntervalChange: ((Int) -> Unit)? = null,
    valueFormat: (Float) -> String = { it.toInt().toString() }
) {
    val sorted = points.sortedBy { it.timestamp }
    val stats = MetricStats.compute(sorted)
    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    val dotCenterColor = MaterialTheme.colorScheme.surface

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        if (onMonitoringEnabledChange != null) {
            Spacer(Modifier.height(Spacing.sm))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = monitoringLabel ?: "Scheduled monitoring",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = monitoringEnabled,
                    onCheckedChange = onMonitoringEnabledChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary
                    )
                )
            }
            if (onIntervalChange != null && monitoringEnabled) {
                Spacer(Modifier.height(Spacing.xs))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs)
                ) {
                    for (option in MonitoringSchedule.INTERVAL_OPTIONS_MIN) {
                        val selected = option == intervalMinutes
                        FilterChip(
                            selected = selected,
                            onClick = { onIntervalChange(option) },
                            label = {
                                Text(
                                    text = intervalLabel(option),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(Spacing.md))

        if (sorted.isEmpty() || stats == null) {
            EmptyState(
                message = "No readings for this day.",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = Spacing.xs),
                testTag = "metric_empty_state"
            )
            return@Column
        }

        val dayStart = startOfDay(sorted.first().timestamp)
        val dayMs = 24L * 60L * 60L * 1000L
        var lo = stats.min
        var hi = stats.max
        if (hi - lo < 1f) {
            lo -= 1f
            hi += 1f
        }
        val pad = (hi - lo) * 0.1f
        lo -= pad
        hi += pad

        Canvas(modifier = Modifier.fillMaxWidth().height(140.dp)) {
            for (r in 0..4) {
                val y = size.height * r / 4f
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
            }
            fun xOf(ts: Long) = ((ts - dayStart).coerceIn(0L, dayMs).toFloat() / dayMs) * size.width
            fun yOf(v: Float) = size.height - ((v - lo) / (hi - lo)) * size.height

            val path = Path()
            sorted.forEachIndexed { i, p ->
                val x = xOf(p.timestamp)
                val y = yOf(p.value)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = lineColor,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            for (p in sorted) {
                val center = Offset(xOf(p.timestamp), yOf(p.value))
                drawCircle(dotCenterColor, radius = 4.dp.toPx(), center = center)
                drawCircle(lineColor, radius = 2.75.dp.toPx(), center = center)
            }
        }
        Spacer(Modifier.height(Spacing.xs))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            for (label in listOf("00:00", "06:00", "12:00", "18:00", "24:00")) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(Spacing.md))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            StatCell("Min", valueFormat(stats.min), unit)
            StatCell("Avg", valueFormat(stats.avg), unit)
            StatCell("Max", valueFormat(stats.max), unit)
        }

        Spacer(Modifier.height(Spacing.lg))
        Text(
            text = "Detailed data",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(Spacing.xs))
        sorted.asReversed().forEachIndexed { idx, p ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = SleepRecordParser.formatClock(p.timestamp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (unit.isNotBlank()) "${valueFormat(p.value)} $unit" else valueFormat(p.value),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (idx < sorted.lastIndex) {
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )
            }
        }
    }
}

@Composable
private fun StatCell(label: String, value: String, unit: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (unit.isNotBlank()) {
            Text(
                text = unit,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
