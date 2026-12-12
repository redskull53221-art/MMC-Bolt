package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.AssistantUsageSlice
import com.example.domain.model.DailyUsagePoint
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentPurple
import com.example.ui.theme.LocalMmcColors
import kotlin.math.ceil
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DailyQuestionsBarChart(
    points: List<DailyUsagePoint>,
    modifier: Modifier = Modifier
) {
    val palette = LocalMmcColors.current
    val textMeasurer = rememberTextMeasurer()

    var selectedIndex by remember(points.size) {
        mutableIntStateOf((points.lastIndex).coerceAtLeast(0))
    }
    var revealStarted by remember { mutableStateOf(false) }
    LaunchedEffect(points) {
        revealStarted = true
    }
    val animationProgress by animateFloatAsState(
        targetValue = if (revealStarted) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "questionsBarReveal"
    )

    val maxRaw = remember(points) { points.maxOfOrNull { it.questionsCount } ?: 0 }
    val yAxisMax = remember(maxRaw) { niceAxisMax(maxRaw, minimumMax = 4) }
    val selectedPoint = points.getOrNull(selectedIndex)
    val labelStyle = MaterialTheme.typography.labelSmall.copy(
        fontSize = 10.sp,
        color = palette.textSecondary
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.secondaryBg,
        border = BorderStroke(1.dp, palette.border),
        modifier = modifier
            .fillMaxWidth()
            .testTag("daily_questions_chart")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.usage_daily_questions_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = stringResource(R.string.usage_tap_inspect_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
                if (selectedPoint != null) {
                    ChartTooltipPill(
                        title = selectedPoint.fullLabel,
                        valueText = "${selectedPoint.questionsCount} ${if (selectedPoint.questionsCount == 1) "question" else "questions"}",
                        accent = AccentBlue
                    )
                }
            }

            if (selectedPoint != null && selectedPoint.assistantCounts.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    selectedPoint.assistantCounts.entries
                        .sortedByDescending { it.value }
                        .take(3)
                        .forEach { (assistant, count) ->
                            val accent = assistantAccentColor(assistant)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(accent)
                                )
                                Text(
                                    text = "${assistant.displayName}: $count",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                }
            }

            if (points.isEmpty()) {
                EmptyChartBox(message = stringResource(R.string.usage_no_questions_yet))
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(points) {
                                val leftPad = 32.dp.toPx()
                                val rightPad = 8.dp.toPx()
                                val plotWidth = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                                detectTapGestures { offset ->
                                    val idx = ((offset.x - leftPad) / plotWidth * points.size)
                                        .toInt()
                                        .coerceIn(0, points.lastIndex)
                                    selectedIndex = idx
                                }
                            }
                            .pointerInput(points) {
                                val leftPad = 32.dp.toPx()
                                val rightPad = 8.dp.toPx()
                                val plotWidth = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                                detectHorizontalDragGestures { change, _ ->
                                    val idx = ((change.position.x - leftPad) / plotWidth * points.size)
                                        .toInt()
                                        .coerceIn(0, points.lastIndex)
                                    selectedIndex = idx
                                }
                            }
                    ) {
                        val leftPad = 32.dp.toPx()
                        val rightPad = 8.dp.toPx()
                        val topPad = 10.dp.toPx()
                        val bottomPad = 24.dp.toPx()
                        val plotWidth = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                        val plotHeight = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)

                        // Dashed Y gridlines + ticks
                        val tickSteps = 4
                        for (step in 0..tickSteps) {
                            val ratio = step / tickSteps.toFloat()
                            val y = topPad + plotHeight * (1f - ratio)
                            val tickVal = (yAxisMax * ratio).roundToInt()

                            drawLine(
                                color = palette.border.copy(alpha = if (step == 0) 0.9f else 0.55f),
                                start = Offset(leftPad, y),
                                end = Offset(size.width - rightPad, y),
                                strokeWidth = 1.dp.toPx(),
                                pathEffect = if (step == 0) null else dashEffect
                            )

                            val measured = textMeasurer.measure(tickVal.toString(), labelStyle)
                            drawText(
                                textLayoutResult = measured,
                                topLeft = Offset(
                                    x = (leftPad - measured.size.width - 6.dp.toPx()).coerceAtLeast(0f),
                                    y = (y - measured.size.height / 2f).coerceIn(0f, size.height - measured.size.height)
                                )
                            )
                        }

                        // Bars + X labels
                        val slotWidth = plotWidth / points.size.toFloat()
                        val barWidth = (slotWidth * 0.56f).coerceIn(6.dp.toPx(), 28.dp.toPx())
                        val labelStep = when {
                            points.size <= 7 -> 1
                            points.size <= 14 -> 2
                            else -> 5
                        }

                        points.forEachIndexed { idx, point ->
                            val centerX = leftPad + slotWidth * (idx + 0.5f)
                            val valueFraction = (point.questionsCount.toFloat() / yAxisMax.toFloat())
                                .coerceIn(0f, 1f) * animationProgress
                            val barHeight = (plotHeight * valueFraction).let { h ->
                                if (point.questionsCount > 0) h.coerceAtLeast(4.dp.toPx()) else 0f
                            }
                            val isSelected = idx == selectedIndex

                            if (isSelected) {
                                drawRoundRect(
                                    color = AccentBlue.copy(alpha = 0.08f),
                                    topLeft = Offset(centerX - slotWidth * 0.44f, topPad),
                                    size = Size(slotWidth * 0.88f, plotHeight),
                                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                                )
                            }

                            if (barHeight > 0f) {
                                val topLeftY = topPad + plotHeight - barHeight
                                val barBrush = Brush.verticalGradient(
                                    colors = if (isSelected) {
                                        listOf(AccentBlue, AccentPurple)
                                    } else {
                                        listOf(AccentBlue.copy(alpha = 0.78f), AccentPurple.copy(alpha = 0.62f))
                                    },
                                    startY = topLeftY,
                                    endY = topPad + plotHeight
                                )
                                drawRoundRect(
                                    brush = barBrush,
                                    topLeft = Offset(centerX - barWidth / 2f, topLeftY),
                                    size = Size(barWidth, barHeight),
                                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                                )
                            }

                            if (shouldDrawAxisLabel(idx, points.size, labelStep)) {
                                val xStyle = if (isSelected) {
                                    labelStyle.copy(color = AccentBlue, fontWeight = FontWeight.Bold)
                                } else {
                                    labelStyle
                                }
                                val measuredX = textMeasurer.measure(point.shortLabel, xStyle)
                                drawText(
                                    textLayoutResult = measuredX,
                                    topLeft = Offset(
                                        x = (centerX - measuredX.size.width / 2f)
                                            .coerceIn(leftPad - 8f, size.width - measuredX.size.width),
                                        y = topPad + plotHeight + 6.dp.toPx()
                                    )
                                )
                            }
                        }
                    }

                    if (maxRaw == 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = 24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = palette.elevatedBg.copy(alpha = 0.92f),
                                border = BorderStroke(1.dp, palette.border)
                            ) {
                                Text(
                                    text = stringResource(R.string.usage_no_questions_yet),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BoltPointsAreaChart(
    points: List<DailyUsagePoint>,
    showCumulative: Boolean,
    onToggleMode: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalMmcColors.current
    val textMeasurer = rememberTextMeasurer()

    var selectedIndex by remember(points.size) {
        mutableIntStateOf((points.lastIndex).coerceAtLeast(0))
    }
    var revealStarted by remember { mutableStateOf(false) }
    LaunchedEffect(points, showCumulative) {
        revealStarted = true
    }
    val animationProgress by animateFloatAsState(
        targetValue = if (revealStarted) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "boltPointsAreaReveal"
    )

    val seriesValues = remember(points, showCumulative) {
        points.map { if (showCumulative) it.cumulativeBoltPoints else it.boltPointsEarned }
    }
    val maxRaw = remember(seriesValues) { seriesValues.maxOrNull() ?: 0 }
    val yAxisMax = remember(maxRaw) { niceAxisMax(maxRaw, minimumMax = 16) }
    val selectedPoint = points.getOrNull(selectedIndex)
    val selectedValue = seriesValues.getOrNull(selectedIndex) ?: 0
    val labelStyle = MaterialTheme.typography.labelSmall.copy(
        fontSize = 10.sp,
        color = palette.textSecondary
    )
    val lineColor = AccentEmerald

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.secondaryBg,
        border = BorderStroke(1.dp, palette.border),
        modifier = modifier
            .fillMaxWidth()
            .testTag("bolt_points_chart")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.usage_bolt_points_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = stringResource(R.string.usage_bolt_points_subtitle),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
                if (selectedPoint != null) {
                    ChartTooltipPill(
                        title = selectedPoint.fullLabel,
                        valueText = if (showCumulative) "$selectedValue BP" else "+$selectedValue BP",
                        accent = AccentEmerald
                    )
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = !showCumulative,
                    onClick = { onToggleMode(false) },
                    label = { Text(stringResource(R.string.usage_bp_mode_daily)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AccentEmerald.copy(alpha = 0.18f),
                        selectedLabelColor = AccentEmerald
                    ),
                    modifier = Modifier.testTag("bp_mode_daily_chip")
                )
                FilterChip(
                    selected = showCumulative,
                    onClick = { onToggleMode(true) },
                    label = { Text(stringResource(R.string.usage_bp_mode_cumulative)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AccentEmerald.copy(alpha = 0.18f),
                        selectedLabelColor = AccentEmerald
                    ),
                    modifier = Modifier.testTag("bp_mode_cumulative_chip")
                )
                if (selectedPoint != null) {
                    Text(
                        text = "${selectedPoint.activeMinutes} min active",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                }
            }

            if (points.isEmpty()) {
                EmptyChartBox(message = stringResource(R.string.usage_no_bp_yet))
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(points) {
                                val leftPad = 36.dp.toPx()
                                val rightPad = 12.dp.toPx()
                                val plotWidth = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                                detectTapGestures { offset ->
                                    val idx = if (points.size <= 1) 0 else {
                                        ((offset.x - leftPad) / plotWidth * (points.size - 1))
                                            .roundToInt()
                                            .coerceIn(0, points.lastIndex)
                                    }
                                    selectedIndex = idx
                                }
                            }
                            .pointerInput(points) {
                                val leftPad = 36.dp.toPx()
                                val rightPad = 12.dp.toPx()
                                val plotWidth = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                                detectHorizontalDragGestures { change, _ ->
                                    val idx = if (points.size <= 1) 0 else {
                                        ((change.position.x - leftPad) / plotWidth * (points.size - 1))
                                            .roundToInt()
                                            .coerceIn(0, points.lastIndex)
                                    }
                                    selectedIndex = idx
                                }
                            }
                    ) {
                        val leftPad = 36.dp.toPx()
                        val rightPad = 12.dp.toPx()
                        val topPad = 12.dp.toPx()
                        val bottomPad = 24.dp.toPx()
                        val plotWidth = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                        val plotHeight = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)

                        val tickSteps = 4
                        for (step in 0..tickSteps) {
                            val ratio = step / tickSteps.toFloat()
                            val y = topPad + plotHeight * (1f - ratio)
                            val tickVal = (yAxisMax * ratio).roundToInt()

                            drawLine(
                                color = palette.border.copy(alpha = if (step == 0) 0.9f else 0.55f),
                                start = Offset(leftPad, y),
                                end = Offset(size.width - rightPad, y),
                                strokeWidth = 1.dp.toPx(),
                                pathEffect = if (step == 0) null else dashEffect
                            )

                            val measured = textMeasurer.measure(tickVal.toString(), labelStyle)
                            drawText(
                                textLayoutResult = measured,
                                topLeft = Offset(
                                    x = (leftPad - measured.size.width - 6.dp.toPx()).coerceAtLeast(0f),
                                    y = (y - measured.size.height / 2f).coerceIn(0f, size.height - measured.size.height)
                                )
                            )
                        }

                        val coords = points.mapIndexed { idx, _ ->
                            val x = if (points.size <= 1) {
                                leftPad + plotWidth / 2f
                            } else {
                                leftPad + plotWidth * (idx.toFloat() / (points.size - 1).toFloat())
                            }
                            val valRatio = (seriesValues[idx].toFloat() / yAxisMax.toFloat())
                                .coerceIn(0f, 1f) * animationProgress
                            val y = topPad + plotHeight * (1f - valRatio)
                            Offset(x, y)
                        }

                        if (coords.size >= 2) {
                            val linePath = Path().apply {
                                moveTo(coords.first().x, coords.first().y)
                                for (i in 0 until coords.lastIndex) {
                                    val p0 = coords[i]
                                    val p1 = coords[i + 1]
                                    val midX = (p0.x + p1.x) / 2f
                                    cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                                }
                            }
                            val areaPath = Path().apply {
                                addPath(linePath)
                                lineTo(coords.last().x, topPad + plotHeight)
                                lineTo(coords.first().x, topPad + plotHeight)
                                close()
                            }

                            drawPath(
                                path = areaPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        lineColor.copy(alpha = 0.34f),
                                        AccentBlue.copy(alpha = 0.08f),
                                        Color.Transparent
                                    ),
                                    startY = topPad,
                                    endY = topPad + plotHeight
                                )
                            )
                            drawPath(
                                path = linePath,
                                brush = Brush.horizontalGradient(listOf(AccentBlue, lineColor)),
                                style = Stroke(
                                    width = 2.5.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }

                        val labelStep = when {
                            points.size <= 7 -> 1
                            points.size <= 14 -> 2
                            else -> 5
                        }

                        coords.forEachIndexed { idx, pt ->
                            val isSelected = idx == selectedIndex
                            if (isSelected) {
                                drawLine(
                                    color = lineColor.copy(alpha = 0.55f),
                                    start = Offset(pt.x, topPad),
                                    end = Offset(pt.x, topPad + plotHeight),
                                    strokeWidth = 1.2.dp.toPx(),
                                    pathEffect = dashEffect
                                )
                                drawCircle(
                                    color = lineColor.copy(alpha = 0.25f),
                                    radius = 9.dp.toPx(),
                                    center = pt
                                )
                                drawCircle(
                                    color = lineColor,
                                    radius = 4.5.dp.toPx(),
                                    center = pt
                                )
                                drawCircle(
                                    color = palette.secondaryBg,
                                    radius = 2.dp.toPx(),
                                    center = pt
                                )
                            } else if (points.size <= 14) {
                                drawCircle(
                                    color = lineColor,
                                    radius = 2.5.dp.toPx(),
                                    center = pt
                                )
                            }

                            if (shouldDrawAxisLabel(idx, points.size, labelStep)) {
                                val xStyle = if (isSelected) {
                                    labelStyle.copy(color = lineColor, fontWeight = FontWeight.Bold)
                                } else {
                                    labelStyle
                                }
                                val measuredX = textMeasurer.measure(points[idx].shortLabel, xStyle)
                                drawText(
                                    textLayoutResult = measuredX,
                                    topLeft = Offset(
                                        x = (pt.x - measuredX.size.width / 2f)
                                            .coerceIn(leftPad - 8f, size.width - measuredX.size.width),
                                        y = topPad + plotHeight + 6.dp.toPx()
                                    )
                                )
                            }
                        }
                    }

                    if (maxRaw == 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = 24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = palette.elevatedBg.copy(alpha = 0.92f),
                                border = BorderStroke(1.dp, palette.border)
                            ) {
                                Text(
                                    text = stringResource(R.string.usage_no_bp_yet),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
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
fun AssistantBreakdownCard(
    slices: List<AssistantUsageSlice>,
    modifier: Modifier = Modifier
) {
    val palette = LocalMmcColors.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.secondaryBg,
        border = BorderStroke(1.dp, palette.border),
        modifier = modifier
            .fillMaxWidth()
            .testTag("assistant_breakdown_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.usage_assistant_breakdown_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )

            if (slices.isEmpty()) {
                Text(
                    text = stringResource(R.string.usage_assistant_breakdown_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            } else {
                // Multi-segment proportion bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.elevatedBg),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    slices.forEach { slice ->
                        Box(
                            modifier = Modifier
                                .weight(slice.shareFraction.coerceAtLeast(0.05f))
                                .fillMaxHeight()
                                .background(assistantAccentColor(slice.assistant))
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    slices.forEach { slice ->
                        val accent = assistantAccentColor(slice.assistant)
                        val pct = (slice.shareFraction * 100f).roundToInt()
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    AssistantBadgeIcon(
                                        assistant = slice.assistant,
                                        size = 16.dp,
                                        tint = accent
                                    )
                                    Text(
                                        text = slice.assistant.displayName,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.textPrimary
                                    )
                                }
                                Text(
                                    text = "${slice.count} ($pct%)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = accent
                                )
                            }
                            LinearProgressIndicator(
                                progress = { slice.shareFraction.coerceIn(0f, 1f) },
                                color = accent,
                                trackColor = palette.elevatedBg,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartTooltipPill(
    title: String,
    valueText: String,
    accent: Color
) {
    val palette = LocalMmcColors.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.End
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
    }
}

@Composable
private fun EmptyChartBox(message: String) {
    val palette = LocalMmcColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary
        )
    }
}

private fun niceAxisMax(rawMax: Int, minimumMax: Int): Int {
    if (rawMax <= minimumMax) return minimumMax
    val step = ceil(rawMax / 4.0).toInt().coerceAtLeast(1)
    return step * 4
}

internal fun shouldDrawAxisLabel(index: Int, totalCount: Int, labelStep: Int): Boolean {
    if (totalCount <= 0 || index !in 0 until totalCount) return false
    val lastIndex = totalCount - 1
    if (index == lastIndex) return true
    if (labelStep <= 1) return true
    if (index % labelStep != 0) return false
    val minGapToLast = (labelStep / 2) + 1
    return (lastIndex - index) >= minGapToLast
}
