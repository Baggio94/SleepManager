package com.med.sleepmanager.ui.screens

import android.content.Context
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.med.sleepmanager.R
import com.med.sleepmanager.history.BehaviorHistoryChart
import com.med.sleepmanager.history.BehaviorHistoryChartBuilder
import com.med.sleepmanager.history.BehaviorHistoryRecorder
import com.med.sleepmanager.history.BehaviorHistoryStore
import com.med.sleepmanager.history.BehaviorSession
import com.med.sleepmanager.history.BehaviorSessionEnd
import com.med.sleepmanager.history.BehaviorState
import com.med.sleepmanager.history.BehaviorTimeline
import com.med.sleepmanager.history.HistoryActivitySpan
import com.med.sleepmanager.history.HistoryRange
import com.med.sleepmanager.history.HistorySpan
import com.med.sleepmanager.ui.feedbackClick
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Muted green, kept distinct from the primary-colored activity track. */
private val ChargingColor = Color(0xFF6FBF8E)

/** Sky blue, so a docked display never reads as the navy "Awake" color. */
private val DisplayColor = Color(0xFF6CA6D9)

private val BatteryAreaHeight = 104.dp
private val TrackHeight = 10.dp
private val TrackGap = 8.dp
private val AxisHeight = 20.dp
private val LabelGutter = 56.dp

private const val RELOAD_INTERVAL_MS = 60_000L

/**
 * Seven-day battery and awake/standby history recorded by
 * BehaviorHistoryRecorder. The journal is read on an I/O thread; the chart
 * itself is drawn from an immutable [BehaviorHistoryChart].
 */
@Composable
internal fun BatteryHistoryCard() {
    val context = LocalContext.current
    var range by rememberSaveable { mutableStateOf(HistoryRange.DAY) }
    val loaded by produceState<LoadedHistory?>(initialValue = null, context) {
        while (true) {
            value = withContext(Dispatchers.IO) { loadHistory(context) }
            delay(RELOAD_INTERVAL_MS)
        }
    }
    val window = remember(loaded, range) { loaded?.let { historyWindow(it, range) } }
    val chart = remember(loaded, window) {
        if (loaded == null || window == null) {
            null
        } else {
            BehaviorHistoryChartBuilder.build(
                sessions = loaded!!.sessions,
                fromMs = window.fromMs,
                toMs = window.toMs
            )
        }
    }
    var selectedStartMs by remember(range) { mutableStateOf<Long?>(null) }

    StatsCard(
        title = stringResource(R.string.history_title),
        modifier = Modifier.testTag("history_card")
    ) {
        HistoryRangeSelector(range = range, onRangeChange = { range = it })

        when {
            chart == null -> Box(Modifier.fillMaxWidth().height(chartHeight(2)))
            chart.isEmpty -> Text(
                stringResource(R.string.history_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            else -> {
                val selected = chart.activity.firstOrNull {
                    it.session.startedAt == selectedStartMs
                } ?: chart.activity.last()

                val summary = historySummary(chart)
                Text(
                    summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                window?.recordingSinceMs?.let { since ->
                    Text(
                        stringResource(
                            R.string.history_recording_since,
                            remember(since) { formatMoment(since) }
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HistoryChart(
                    chart = chart,
                    range = range,
                    selected = selected,
                    contentDescription = stringResource(
                        R.string.history_chart_content_description,
                        stringResource(
                            if (range == HistoryRange.DAY) {
                                R.string.history_range_day
                            } else {
                                R.string.history_range_week
                            }
                        ),
                        summary
                    ),
                    onSelect = { selectedStartMs = it.session.startedAt }
                )

                HistoryLegend(chart)

                HistorySelectionDetails(
                    chart = chart,
                    selected = selected
                )
            }
        }

        Text(
            stringResource(R.string.history_footer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private class LoadedHistory(
    val sessions: List<BehaviorSession>,
    val loadedAtMs: Long
)

/**
 * The visible time window. While history is younger than the selected range
 * (fresh install or update), the chart zooms onto what was recorded instead
 * of showing an almost empty day or week.
 */
private class HistoryWindow(val fromMs: Long, val toMs: Long, val recordingSinceMs: Long?)

private const val FRAME_PADDING_MS = 10L * 60 * 1000
private const val MIN_WINDOW_MS = 60L * 60 * 1000

private fun historyWindow(loaded: LoadedHistory, range: HistoryRange): HistoryWindow {
    val to = loaded.loadedAtMs
    val rangeStart = to - range.durationMs
    val firstRecorded = loaded.sessions.minOfOrNull { it.startedAt }
    // Only zoom when history covers clearly less than the range (< 90 %).
    if (firstRecorded == null || to - firstRecorded >= range.durationMs * 9 / 10) {
        return HistoryWindow(rangeStart, to, null)
    }
    val from = minOf(firstRecorded - FRAME_PADDING_MS, to - MIN_WINDOW_MS)
        .coerceAtLeast(rangeStart)
    return HistoryWindow(from, to, firstRecorded)
}

private fun formatMoment(timeMs: Long): String {
    val zone = ZoneId.systemDefault()
    val locale = Locale.getDefault()
    val moment = Instant.ofEpochMilli(timeMs).atZone(zone)
    val time = moment.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale))
    return if (moment.toLocalDate() == ZonedDateTime.now(zone).toLocalDate()) {
        time
    } else {
        "${moment.format(DateTimeFormatter.ofPattern("EEE d", locale))}, $time"
    }
}

private fun loadHistory(context: Context): LoadedHistory {
    val now = System.currentTimeMillis()
    val sessions = runCatching {
        BehaviorTimeline.build(
            observations = BehaviorHistoryStore.observations(context),
            activeRunId = BehaviorHistoryRecorder.activeRunId,
            nowWallTimeMs = now,
            nowElapsedTimeMs = SystemClock.elapsedRealtime()
        )
    }.getOrDefault(emptyList())
    return LoadedHistory(sessions, now)
}

private fun chartHeight(tracks: Int): Dp =
    BatteryAreaHeight + TrackGap * 2 + (TrackHeight + TrackGap) * tracks + AxisHeight

@Composable
private fun HistoryRangeSelector(
    range: HistoryRange,
    onRangeChange: (HistoryRange) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        listOf(
            HistoryRange.DAY to R.string.history_range_day,
            HistoryRange.WEEK to R.string.history_range_week
        ).forEach { (option, label) ->
            val selected = option == range
            OutlinedButton(
                onClick = feedbackClick { onRangeChange(option) },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .testTag("history_range_${option.name.lowercase(Locale.US)}")
                    .semantics { this.selected = selected },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (selected) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    contentColor = if (selected) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
            ) {
                Text(stringResource(label))
            }
        }
    }
}

@Composable
private fun historySummary(chart: BehaviorHistoryChart): String {
    val awake = stringResource(
        R.string.history_summary_awake,
        formatSleepSessionDuration(chart.awakeMs)
    )
    return when (chart.protectedWakeCount) {
        0 -> awake
        1 -> awake + " · " + stringResource(R.string.history_summary_false_wakes_singular)
        else -> awake + " · " + stringResource(
            R.string.history_summary_false_wakes_plural,
            chart.protectedWakeCount
        )
    }
}

@Composable
private fun HistoryChart(
    chart: BehaviorHistoryChart,
    range: HistoryRange,
    selected: HistoryActivitySpan,
    contentDescription: String,
    onSelect: (HistoryActivitySpan) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = colors.onSurfaceVariant)
    val textMeasurer = rememberTextMeasurer()

    val trackLabels = buildList {
        add(stringResource(R.string.history_track_activity))
        add(stringResource(R.string.history_track_power))
        if (chart.hasLidData) add(stringResource(R.string.history_track_lid))
        if (chart.hasDisplayData) add(stringResource(R.string.history_track_display))
    }
    val axisLabels = remember(chart.fromMs, chart.toMs) {
        axisTicks(chart.fromMs, chart.toMs)
    }

    val palette = ChartPalette(
        awake = colors.primary,
        standby = colors.primary.copy(alpha = 0.32f),
        battery = colors.primary,
        charging = ChargingColor,
        lid = colors.onSurfaceVariant.copy(alpha = 0.32f),
        display = DisplayColor,
        track = colors.surfaceContainerHighest,
        grid = colors.outlineVariant,
        selection = colors.onSurface.copy(alpha = 0.08f),
        selectionEdge = colors.primary.copy(alpha = 0.6f),
        marker = colors.onSurface.copy(alpha = 0.75f),
        gap = colors.onSurfaceVariant.copy(alpha = 0.35f)
    )

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(chartHeight(trackLabels.size))
            .testTag("history_chart")
            .semantics { this.contentDescription = contentDescription }
            .pointerInput(chart) {
                detectTapGestures { position ->
                    val gutter = LabelGutter.toPx()
                    val plotWidth = size.width - gutter
                    if (position.x < gutter || plotWidth <= 0f) return@detectTapGestures
                    val fraction = (position.x - gutter) / plotWidth
                    val time = chart.fromMs + ((chart.toMs - chart.fromMs) * fraction).toLong()
                    chart.activityAt(time)?.let(onSelect)
                }
            }
    ) {
        val gutter = LabelGutter.toPx()
        val plotLeft = gutter
        val plotRight = size.width
        val plotWidth = (plotRight - plotLeft).coerceAtLeast(1f)
        val span = (chart.toMs - chart.fromMs).coerceAtLeast(1L).toFloat()
        fun x(timeMs: Long): Float = plotLeft + (timeMs - chart.fromMs) / span * plotWidth

        val batteryTop = 6.dp.toPx()
        val batteryBottom = BatteryAreaHeight.toPx()
        fun y(percent: Double): Float =
            batteryBottom - (percent.coerceIn(0.0, 100.0) / 100.0).toFloat() *
                (batteryBottom - batteryTop)

        val trackHeight = TrackHeight.toPx()
        val trackGap = TrackGap.toPx()
        val tracksTop = batteryBottom + trackGap * 2
        val contentBottom = tracksTop + trackLabels.size * (trackHeight + trackGap) - trackGap

        // Grid and percent labels.
        listOf(100.0, 50.0, 0.0).forEach { level ->
            val gy = y(level)
            drawLine(palette.grid, Offset(plotLeft, gy), Offset(plotRight, gy), 1f)
            drawLabel(textMeasurer, "${level.toInt()}%", labelStyle, gutter - 8.dp.toPx(), gy, alignEnd = true)
        }
        axisLabels.forEach { tick ->
            val tx = x(tick.timeMs)
            if (tx in plotLeft..plotRight) {
                drawLine(palette.grid.copy(alpha = 0.5f), Offset(tx, batteryTop), Offset(tx, contentBottom), 1f)
            }
        }

        // Recording gaps: hatched across the whole plot height.
        chart.gaps.forEach { gap ->
            drawHatch(x(gap.startMs), x(gap.endMs), batteryTop, contentBottom, palette.gap)
        }

        // Selected period.
        val selLeft = x(selected.span.startMs)
        val selRight = maxOf(x(selected.span.endMs), selLeft + 2.dp.toPx())
        drawRect(palette.selection, Offset(selLeft, batteryTop), Size(selRight - selLeft, contentBottom - batteryTop))
        drawLine(palette.selectionEdge, Offset(selLeft, batteryTop), Offset(selLeft, contentBottom), 1.dp.toPx())
        drawLine(palette.selectionEdge, Offset(selRight, batteryTop), Offset(selRight, contentBottom), 1.dp.toPx())

        // Battery line.
        clipRect(left = plotLeft, top = 0f, right = plotRight, bottom = batteryBottom + 2.dp.toPx()) {
            chart.batteryLines.forEach { line ->
                if (line.size == 1) {
                    drawCircle(palette.battery, 2.dp.toPx(), Offset(x(line[0].timeMs), y(line[0].percent)))
                } else {
                    val path = Path()
                    line.forEachIndexed { index, point ->
                        val px = x(point.timeMs)
                        val py = y(point.percent)
                        if (index == 0) path.moveTo(px, py) else path.lineTo(px, py)
                    }
                    drawPath(
                        path,
                        palette.battery,
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
            }
        }

        // Tracks.
        val minWidth = 1.5.dp.toPx()
        trackLabels.forEachIndexed { index, label ->
            val top = tracksTop + index * (trackHeight + trackGap)
            drawLabel(textMeasurer, label, labelStyle, gutter - 8.dp.toPx(), top + trackHeight / 2, alignEnd = true)
            drawRoundRect(
                palette.track,
                Offset(plotLeft, top),
                Size(plotWidth, trackHeight),
                CornerRadius(trackHeight / 2)
            )
            fun bar(spanItem: HistorySpan, color: Color) {
                val left = x(spanItem.startMs).coerceIn(plotLeft, plotRight)
                val right = maxOf(x(spanItem.endMs).coerceIn(plotLeft, plotRight), left + minWidth)
                drawRect(color, Offset(left, top), Size(right - left, trackHeight))
            }
            when (index) {
                0 -> chart.activity.forEach {
                    bar(it.span, if (it.session.state == BehaviorState.AWAKE) palette.awake else palette.standby)
                }
                1 -> chart.externalPower.forEach { bar(it, palette.charging) }
                2 -> if (chart.hasLidData) {
                    chart.lidClosed.forEach { bar(it, palette.lid) }
                } else {
                    chart.externalDisplay.forEach { bar(it, palette.display) }
                }
                else -> chart.externalDisplay.forEach { bar(it, palette.display) }
            }
        }

        // Blocked false wakes, just above the activity track.
        chart.protectedWakes.forEach { time ->
            drawCircle(palette.marker, 2.5.dp.toPx(), Offset(x(time), tracksTop - trackGap * 0.75f))
        }

        // Time axis.
        val axisY = contentBottom + AxisHeight.toPx() / 2 + 2.dp.toPx()
        axisLabels.forEach { tick ->
            val center = if (tick.labelCenterMs != null) x(tick.labelCenterMs) else x(tick.timeMs)
            drawLabel(textMeasurer, tick.label, labelStyle, center, axisY, center = true, minX = plotLeft, maxX = plotRight)
        }
    }
}

private class ChartPalette(
    val awake: Color,
    val standby: Color,
    val battery: Color,
    val charging: Color,
    val lid: Color,
    val display: Color,
    val track: Color,
    val grid: Color,
    val selection: Color,
    val selectionEdge: Color,
    val marker: Color,
    val gap: Color
)

private fun DrawScope.drawHatch(left: Float, right: Float, top: Float, bottom: Float, color: Color) {
    if (right <= left) return
    val step = 6.dp.toPx()
    clipRect(left = left, top = top, right = right, bottom = bottom) {
        var start = left - (bottom - top)
        while (start < right) {
            drawLine(color, Offset(start, bottom), Offset(start + (bottom - top), top), 1.dp.toPx())
            start += step
        }
    }
}

private fun DrawScope.drawLabel(
    measurer: androidx.compose.ui.text.TextMeasurer,
    text: String,
    style: TextStyle,
    x: Float,
    centerY: Float,
    alignEnd: Boolean = false,
    center: Boolean = false,
    minX: Float = 0f,
    maxX: Float = Float.MAX_VALUE
) {
    val layout = measurer.measure(text, style)
    val width = layout.size.width.toFloat()
    val left = when {
        alignEnd -> x - width
        center -> (x - width / 2).coerceIn(minX, (maxX - width).coerceAtLeast(minX))
        else -> x
    }
    drawText(layout, topLeft = Offset(left, centerY - layout.size.height / 2f))
}

private class AxisTick(val timeMs: Long, val label: String, val labelCenterMs: Long? = null)

private val TickStepsMinutes = listOf(15L, 30L, 60L, 120L, 180L, 360L)

private fun axisTicks(fromMs: Long, toMs: Long): List<AxisTick> {
    val zone = ZoneId.systemDefault()
    val locale = Locale.getDefault()
    val spanMinutes = (toMs - fromMs) / 60_000L
    return when {
        spanMinutes <= 36 * 60 -> {
            // About four time labels, on round local times.
            val step = TickStepsMinutes.firstOrNull { spanMinutes / it <= 4 } ?: 360L
            val formatter = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale)
            val start = Instant.ofEpochMilli(fromMs).atZone(zone).truncatedTo(ChronoUnit.MINUTES)
            val minuteOfDay = start.hour * 60L + start.minute
            val first = start.minusMinutes(minuteOfDay % step)
            generateSequence(first) { it.plusMinutes(step) }
                .map { it.toInstant().toEpochMilli() to it }
                .dropWhile { it.first <= fromMs }
                .takeWhile { it.first < toMs }
                .map { (time, dateTime) -> AxisTick(time, dateTime.format(formatter)) }
                .toList()
        }
        else -> {
            val formatter = DateTimeFormatter.ofPattern("EEE d", locale)
            val first = Instant.ofEpochMilli(fromMs).atZone(zone).toLocalDate().plusDays(1)
            generateSequence(first) { it.plusDays(1) }
                .map { it.atStartOfDay(zone) }
                .takeWhile { it.toInstant().toEpochMilli() < toMs }
                .map { midnight ->
                    val time = midnight.toInstant().toEpochMilli()
                    val noon = midnight.plusHours(12).toInstant().toEpochMilli()
                    AxisTick(time, midnight.format(formatter), noon.takeIf { it < toMs })
                }
                .filter { it.labelCenterMs != null }
                .toList()
        }
    }
}

@Composable
private fun HistoryLegend(chart: BehaviorHistoryChart) {
    val colors = MaterialTheme.colorScheme
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        LegendItem(colors.primary, stringResource(R.string.history_state_awake))
        LegendItem(colors.primary.copy(alpha = 0.32f), stringResource(R.string.history_state_standby))
        LegendItem(ChargingColor, stringResource(R.string.history_legend_charging))
        if (chart.hasLidData) {
            LegendItem(colors.onSurfaceVariant.copy(alpha = 0.32f), stringResource(R.string.history_legend_lid_closed))
        }
        if (chart.hasDisplayData) {
            LegendItem(DisplayColor, stringResource(R.string.history_legend_display))
        }
        if (chart.gaps.isNotEmpty()) {
            LegendItem(
                colors.onSurfaceVariant.copy(alpha = 0.55f),
                stringResource(R.string.history_legend_not_recorded),
                hatched = true
            )
        }
    }
}

@Composable
private fun LegendItem(color: Color, label: String, hatched: Boolean = false) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (hatched) {
            // Same diagonal hatching as unrecorded periods on the chart.
            Canvas(Modifier.size(10.dp)) {
                drawHatch(0f, size.width, 0f, size.height, color)
            }
        } else {
            Box(Modifier.size(8.dp).background(color, CircleShape))
        }
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun HistorySelectionDetails(
    chart: BehaviorHistoryChart,
    selected: HistoryActivitySpan
) {
    val session = selected.session
    val ongoing = session.end == BehaviorSessionEnd.ONGOING
    val stateLabel = stringResource(
        if (session.state == BehaviorState.AWAKE) R.string.history_state_awake else R.string.history_state_standby
    )
    val now = stringResource(R.string.history_detail_now)
    val period = remember(session.startedAt, session.endedAt, ongoing, now) {
        formatPeriod(session.startedAt, session.endedAt, if (ongoing) now else null)
    }

    Column(
        modifier = Modifier.testTag("history_selection"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            stringResource(R.string.history_detail_title, stateLabel, period),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )

        val startPercent = session.startBattery?.let { it.precisePercent ?: it.percent?.toDouble() }
        val endPercent = session.endBattery?.let { it.precisePercent ?: it.percent?.toDouble() }
        val battery = when {
            startPercent != null && endPercent != null -> stringResource(
                R.string.history_detail_battery,
                stringResource(R.string.stats_percent_value, formatPercentOneDecimal(startPercent)),
                stringResource(R.string.stats_percent_value, formatPercentOneDecimal(endPercent))
            )
            startPercent != null -> stringResource(
                R.string.stats_percent_value,
                formatPercentOneDecimal(startPercent)
            )
            else -> stringResource(R.string.stats_unavailable)
        }
        val powerSummary = chart.powerDuring(HistorySpan(session.startedAt, session.endedAt))
        val power = stringResource(
            when (powerSummary) {
                BehaviorHistoryChart.PowerSummary.ON_BATTERY -> R.string.history_power_on_battery
                BehaviorHistoryChart.PowerSummary.CHARGING -> R.string.history_power_charging
                BehaviorHistoryChart.PowerSummary.PARTLY_CHARGING -> R.string.history_power_partly_charging
            }
        )

        StatsGrid(
            metrics = buildList {
                add(
                    stringResource(R.string.stats_duration) to
                        formatSleepSessionDuration(session.endedAt - session.startedAt)
                )
                add(stringResource(R.string.history_detail_battery_label) to battery)
                add(stringResource(R.string.history_track_power) to power)
                standbyDrain(session, startPercent, endPercent, powerSummary)?.let { (drop, perHour) ->
                    add(
                        stringResource(R.string.stats_drain) to stringResource(
                            R.string.history_drain_value,
                            formatPercentOneDecimal(drop),
                            stringResource(R.string.stats_percent_per_hour_value, formatPercentTwoDecimals(perHour))
                        )
                    )
                }
                if (session.protectedWakeCount > 0) {
                    add(
                        stringResource(R.string.history_false_wakes_label) to
                            session.protectedWakeCount.toString()
                    )
                }
            }
        )
    }
}

/** Battery used during an on-battery standby of at least 10 minutes. */
private fun standbyDrain(
    session: BehaviorSession,
    startPercent: Double?,
    endPercent: Double?,
    power: BehaviorHistoryChart.PowerSummary
): Pair<Double, Double>? {
    if (session.state != BehaviorState.STANDBY) return null
    if (power != BehaviorHistoryChart.PowerSummary.ON_BATTERY) return null
    if (startPercent == null || endPercent == null) return null
    val hours = (session.endedAt - session.startedAt) / 3_600_000.0
    if (hours < 10.0 / 60) return null
    val drop = (startPercent - endPercent).coerceAtLeast(0.0)
    return drop to drop / hours
}

private fun formatPeriod(startMs: Long, endMs: Long, ongoingLabel: String?): String {
    val zone = ZoneId.systemDefault()
    val locale = Locale.getDefault()
    val day = DateTimeFormatter.ofPattern("EEE d", locale)
    val time = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale)
    val start: ZonedDateTime = Instant.ofEpochMilli(startMs).atZone(zone)
    val end: ZonedDateTime = Instant.ofEpochMilli(endMs).atZone(zone)
    val endText = ongoingLabel ?: if (start.toLocalDate() == end.toLocalDate()) {
        end.format(time)
    } else {
        "${end.format(day)} ${end.format(time)}"
    }
    return "${start.format(day)} ${start.format(time)} – $endText"
}
