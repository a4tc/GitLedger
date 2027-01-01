package com.gitledger.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gitledger.app.domain.BranchConnectorStyle
import com.gitledger.app.domain.BranchSideMetric
import com.gitledger.app.domain.BranchesWidgetConfig
import com.gitledger.app.domain.Formatters
import com.gitledger.app.domain.GitDiffBorderStyle
import com.gitledger.app.domain.GitDiffDisplayFormat
import com.gitledger.app.domain.GitDiffValueMode
import com.gitledger.app.domain.GitDiffWidgetConfig
import com.gitledger.app.domain.HeatmapIntensityStyle
import com.gitledger.app.domain.HeatmapMetricSource
import com.gitledger.app.domain.HeatmapWidgetConfig
import com.gitledger.app.domain.LedgerSnapshot
import com.gitledger.app.domain.SparklineCurve
import com.gitledger.app.domain.SparklineLineDash
import com.gitledger.app.domain.SparklineNodeStyle
import com.gitledger.app.domain.SparklineWidgetConfig
import com.gitledger.app.domain.SummaryWidgetConfig
import com.gitledger.app.domain.SummaryWidgetType
import com.gitledger.app.domain.Transaction
import com.gitledger.app.domain.TransactionKind
import com.gitledger.app.domain.WidgetColorMode
import com.gitledger.app.domain.WidgetEmptyStateMode
import com.gitledger.app.domain.WidgetLayoutMode
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

private val IdLocale = Locale("id", "ID")
private val GitGreenLevels = listOf(
    Color(0xFF0E4429),
    Color(0xFF006D32),
    Color(0xFF26A641),
    Color(0xFF39D353)
)
private val HeatmapDayInitials = listOf("S", "S", "R", "K", "J", "S", "M")

data class SummaryWeeklyMetrics(
    val percentChange: Double,
    val commitCount: Int,
    val isPositiveOrFlat: Boolean
)

private data class GitDiffTotals(
    val income: Long,
    val expense: Long
)

@Composable
fun SummaryWidgetSlot(
    config: SummaryWidgetConfig,
    snapshot: LedgerSnapshot,
    transactions: List<Transaction>,
    vaultBalances: Map<String, Long>,
    weeklyMetrics: SummaryWeeklyMetrics,
    todayEpochDay: Long,
    isSimulation: Boolean = false,
    modifier: Modifier = Modifier
) {
    val p = LocalGitHubPalette.current
    val effectiveMetrics = if (isSimulation) {
        SummaryWeeklyMetrics(percentChange = 18.4, commitCount = 12, isPositiveOrFlat = true)
    } else {
        weeklyMetrics
    }
    val hasData = isSimulation || transactions.isNotEmpty()
    val hideWidgetBody = !isSimulation && !hasData && config.emptyStateMode == WidgetEmptyStateMode.HIDDEN

    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = config.heroMinHeight.dp),
        verticalArrangement = Arrangement.Bottom
    ) {
        if (config.layoutMode == WidgetLayoutMode.SPLIT) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                    contentAlignment = Alignment.BottomStart
                ) {
                    if (!hideWidgetBody) {
                        ActiveSummaryWidget(
                            config = config,
                            snapshot = snapshot,
                            transactions = transactions,
                            vaultBalances = vaultBalances,
                            todayEpochDay = todayEpochDay,
                            isSimulation = isSimulation,
                            p = p
                        )
                    }
                }
                WeeklyMetricsColumn(metrics = effectiveMetrics, p = p)
            }
        } else {
            if (!hideWidgetBody && config.activeWidget != SummaryWidgetType.EMPTY) {
                ActiveSummaryWidget(
                    config = config,
                    snapshot = snapshot,
                    transactions = transactions,
                    vaultBalances = vaultBalances,
                    todayEpochDay = todayEpochDay,
                    isSimulation = isSimulation,
                    p = p
                )
                Spacer(Modifier.height(14.dp))
            }
            WeeklyMetricsCompactRow(metrics = effectiveMetrics, p = p)
        }
    }
}

@Composable
private fun ActiveSummaryWidget(
    config: SummaryWidgetConfig,
    snapshot: LedgerSnapshot,
    transactions: List<Transaction>,
    vaultBalances: Map<String, Long>,
    todayEpochDay: Long,
    isSimulation: Boolean,
    p: GitHubPalette
) {
    when (config.activeWidget) {
        SummaryWidgetType.SPARKLINE -> SparklineWidget(
            sparkline = config.sparkline,
            colorMode = config.colorMode,
            transactions = transactions,
            todayEpochDay = todayEpochDay,
            isSimulation = isSimulation,
            p = p
        )
        SummaryWidgetType.HEATMAP -> HeatmapWidget(
            heatmap = config.heatmap,
            colorMode = config.colorMode,
            transactions = transactions,
            todayEpochDay = todayEpochDay,
            isSimulation = isSimulation,
            p = p
        )
        SummaryWidgetType.GIT_DIFF -> GitDiffWidget(
            diff = config.gitDiff,
            colorMode = config.colorMode,
            transactions = transactions,
            todayEpochDay = todayEpochDay,
            isSimulation = isSimulation,
            p = p
        )
        SummaryWidgetType.BRANCHES -> BranchesWidget(
            branches = config.branches,
            colorMode = config.colorMode,
            snapshot = snapshot,
            transactions = transactions,
            vaultBalances = vaultBalances,
            isSimulation = isSimulation,
            p = p
        )
        SummaryWidgetType.EMPTY -> Spacer(Modifier.height(1.dp))
    }
}

@Composable
private fun WeeklyMetricsColumn(
    metrics: SummaryWeeklyMetrics,
    p: GitHubPalette
) {
    val arrow = when {
        metrics.percentChange > 0.0 -> "↗"
        metrics.percentChange < 0.0 -> "↘"
        else -> "→"
    }
    val pctText = String.format(IdLocale, "%+.1f%%", metrics.percentChange)
    val trendColor = when {
        metrics.percentChange > 0.0 -> p.success
        metrics.percentChange < 0.0 -> p.danger
        else -> p.textMuted
    }
    Column(horizontalAlignment = Alignment.End) {
        Text(
            text = "$arrow $pctText",
            color = trendColor,
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "vs minggu lalu",
            color = p.textMuted,
            fontSize = 10.sp,
            maxLines = 1
        )
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .width(24.dp)
                .height(0.75.dp)
                .background(p.hairline)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "${metrics.commitCount} commit",
            color = p.textSecondary,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            maxLines = 1
        )
        Text(
            text = "minggu ini",
            color = p.textMuted,
            fontSize = 10.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun WeeklyMetricsCompactRow(
    metrics: SummaryWeeklyMetrics,
    p: GitHubPalette
) {
    val arrow = when {
        metrics.percentChange > 0.0 -> "↗"
        metrics.percentChange < 0.0 -> "↘"
        else -> "→"
    }
    val pctText = String.format(IdLocale, "%+.1f%%", metrics.percentChange)
    val trendColor = when {
        metrics.percentChange > 0.0 -> p.success
        metrics.percentChange < 0.0 -> p.danger
        else -> p.textMuted
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "$arrow $pctText",
                color = trendColor,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "vs minggu lalu",
                color = p.textMuted,
                fontSize = 10.sp
            )
        }
        Text(
            text = "${metrics.commitCount} commit minggu ini",
            color = p.textSecondary,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
private fun SparklineWidget(
    sparkline: SparklineWidgetConfig,
    colorMode: WidgetColorMode,
    transactions: List<Transaction>,
    todayEpochDay: Long,
    isSimulation: Boolean,
    p: GitHubPalette
) {
    val series = remember(transactions, todayEpochDay, sparkline.pointsCount, isSimulation, sparkline.samplePoints) {
        if (isSimulation) {
            buildSimulationSparklinePoints(sparkline.samplePoints, sparkline.pointsCount)
        } else {
            buildLiveSparklinePoints(transactions, todayEpochDay, sparkline.pointsCount)
        }
    }
    val isEmptySeries = !isSimulation && transactions.isEmpty()
    val widthFraction = (sparkline.widthPct.coerceIn(55, 100)) / 100f
    val customStroke = remember(sparkline.colorHex, p.isDark, p.textPrimary) {
        parseHexColorOrFallback(sparkline.colorHex, if (p.isDark) Color(0xFFF4F4F5) else p.textPrimary)
    }
    val strokeColor = if (colorMode == WidgetColorMode.GIT_ACCENT) {
        val delta = series.lastOrNull()?.minus(series.firstOrNull() ?: 0f) ?: 0f
        when {
            isEmptySeries -> p.textDim
            delta > 0f -> p.success
            delta < 0f -> p.danger
            else -> customStroke
        }
    } else {
        if (isEmptySeries) p.textDim else customStroke
    }
    val firstLabel = remember(todayEpochDay, sparkline.pointsCount) {
        Formatters.shortDate(todayEpochDay - (sparkline.pointsCount - 1).toLong())
    }
    val lastLabel = remember(todayEpochDay) {
        Formatters.shortDate(todayEpochDay)
    }
    val bgColor = p.bgCanvas
    val hairlineColor = p.hairline
    val dimColor = p.textDim

    Column(modifier = Modifier.fillMaxWidth(widthFraction)) {
        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(sparkline.height.dp)
                .drawWithCache {
                    val nodePx = sparkline.nodeRadius.dp.toPx()
                    val strokePx = sparkline.strokeWidth.dp.toPx()
                    val padX = max(nodePx * (if (sparkline.headRing) 2.2f else 1.3f), 4.dp.toPx())
                    val padTop = max(nodePx * (if (sparkline.headRing) 2.2f else 1.4f), 6.dp.toPx())
                    val padBottom = max(nodePx * 1.4f, 6.dp.toPx())
                    val plotW = (size.width - padX * 2f).coerceAtLeast(1f)
                    val plotH = (size.height - padTop - padBottom).coerceAtLeast(1f)
                    val baseY = padTop + plotH
                    val gridEffect = if (sparkline.showGrid) {
                        PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
                    } else {
                        null
                    }
                    val emptyDash = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx()))
                    val emptyNodeStroke = Stroke(width = 1.2.dp.toPx())
                    val lineStroke = Stroke(
                        width = strokePx,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = if (sparkline.lineDash == SparklineLineDash.DASHED) {
                            PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
                        } else {
                            null
                        }
                    )
                    val hollowNodeStroke = Stroke(width = max(1.1.dp.toPx(), strokePx * 0.78f))
                    val stemColor = strokeColor.copy(alpha = 0.16f)
                    val areaColor = strokeColor.copy(alpha = (sparkline.areaOpacity / 100f).coerceIn(0f, 1f))
                    val haloColor = strokeColor.copy(alpha = 0.24f)

                    var minV = if (series.isNotEmpty()) series[0] else 0f
                    var maxV = minV
                    for (i in 1 until series.size) {
                        val v = series[i]
                        if (v < minV) minV = v
                        if (v > maxV) maxV = v
                    }
                    val span = (maxV - minV).takeIf { it > 0.0001f } ?: 1f
                    val isFlat = abs(maxV - minV) <= 0.0001f
                    val coords = Array(series.size) { idx ->
                        val x = if (series.size <= 1) padX + plotW / 2f else padX + (plotW * idx / (series.size - 1).toFloat())
                        val norm = if (isFlat) 0.5f else (series[idx] - minV) / span
                        val y = padTop + plotH * (1f - norm)
                        Offset(x, y)
                    }
                    val linePath = buildSparklinePath(coords, sparkline.curve)
                    val fillPath = if (!isEmptySeries && sparkline.areaOpacity > 0 && coords.size >= 2) {
                        Path().apply {
                            addPath(linePath)
                            lineTo(coords[coords.lastIndex].x, baseY)
                            lineTo(coords[0].x, baseY)
                            close()
                        }
                    } else {
                        null
                    }
                    val gridStrokeW = 0.75.dp.toPx()
                    val stemStrokeW = 0.8.dp.toPx()
                    val emptyStrokeW = 1.dp.toPx()
                    val emptyMidY = padTop + plotH * 0.62f

                    onDrawBehind {
                        if (gridEffect != null) {
                            for (i in 0..3) {
                                val gy = padTop + (plotH * i / 3f)
                                drawLine(
                                    color = hairlineColor,
                                    start = Offset(padX, gy),
                                    end = Offset(padX + plotW, gy),
                                    strokeWidth = gridStrokeW,
                                    pathEffect = gridEffect
                                )
                            }
                        }

                        if (isEmptySeries) {
                            drawLine(
                                color = dimColor.copy(alpha = 0.7f),
                                start = Offset(padX, emptyMidY),
                                end = Offset(padX + plotW, emptyMidY),
                                strokeWidth = emptyStrokeW,
                                pathEffect = emptyDash
                            )
                            if (nodePx > 0f) {
                                val endCenter = Offset(padX + plotW, emptyMidY)
                                drawCircle(color = bgColor, radius = nodePx, center = endCenter)
                                drawCircle(color = dimColor, radius = nodePx, center = endCenter, style = emptyNodeStroke)
                            }
                            return@onDrawBehind
                        }

                        if (sparkline.showStems) {
                            for (i in coords.indices) {
                                val pt = coords[i]
                                drawLine(
                                    color = stemColor,
                                    start = pt,
                                    end = Offset(pt.x, baseY),
                                    strokeWidth = stemStrokeW
                                )
                            }
                        }

                        if (fillPath != null) {
                            drawPath(path = fillPath, color = areaColor)
                        }

                        drawPath(path = linePath, color = strokeColor, style = lineStroke)

                        if (nodePx > 0f) {
                            val lastIndex = coords.lastIndex
                            for (i in coords.indices) {
                                val pt = coords[i]
                                if (i == lastIndex && sparkline.headRing) {
                                    drawCircle(color = haloColor, radius = nodePx * 2.0f, center = pt)
                                }
                                if (sparkline.nodeStyle == SparklineNodeStyle.HOLLOW) {
                                    drawCircle(color = bgColor, radius = nodePx, center = pt)
                                    drawCircle(color = strokeColor, radius = nodePx, center = pt, style = hollowNodeStroke)
                                } else {
                                    drawCircle(color = strokeColor, radius = nodePx, center = pt)
                                }
                            }
                        }
                    }
                }
        )

        if (isEmptySeries && sparkline.showEmptyText) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "menunggu commit pertama",
                color = p.textDim,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        } else if (sparkline.showLabels) {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = firstLabel,
                    color = p.textMuted,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace
                )
                val peakText = if (isSimulation) "${series.size} titik" else "${sparkline.pointsCount}h"
                Text(
                    text = peakText,
                    color = p.textDim,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = lastLabel,
                    color = p.textMuted,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

private fun buildSparklinePath(points: Array<Offset>, curve: SparklineCurve): Path {
    val path = Path()
    if (points.isEmpty()) return path
    path.moveTo(points[0].x, points[0].y)
    if (points.size == 1) return path
    when (curve) {
        SparklineCurve.LINEAR -> {
            for (i in 1 until points.size) {
                path.lineTo(points[i].x, points[i].y)
            }
        }
        SparklineCurve.STEP -> {
            for (i in 1 until points.size) {
                val prev = points[i - 1]
                val curr = points[i]
                path.lineTo(curr.x, prev.y)
                path.lineTo(curr.x, curr.y)
            }
        }
        SparklineCurve.SMOOTH -> {
            for (i in 1 until points.size) {
                val prev = points[i - 1]
                val curr = points[i]
                val cx = (prev.x + curr.x) / 2f
                path.cubicTo(cx, prev.y, cx, curr.y, curr.x, curr.y)
            }
        }
    }
    return path
}

@Composable
private fun HeatmapWidget(
    heatmap: HeatmapWidgetConfig,
    colorMode: WidgetColorMode,
    transactions: List<Transaction>,
    todayEpochDay: Long,
    isSimulation: Boolean,
    p: GitHubPalette
) {
    val weeks = heatmap.weeksCount
    val flatValues = remember(transactions, todayEpochDay, weeks, heatmap.metricSource, isSimulation) {
        if (isSimulation) {
            buildSimulationHeatmapArray(weeks)
        } else {
            buildLiveHeatmapArray(transactions, todayEpochDay, weeks, heatmap.metricSource)
        }
    }
    val useGreen = heatmap.intensityStyle == HeatmapIntensityStyle.GIT_GREEN || colorMode == WidgetColorMode.GIT_ACCENT
    val maxLevel = remember(flatValues) {
        var highest = 1
        for (i in flatValues.indices) {
            if (flatValues[i] > highest) highest = flatValues[i]
        }
        highest
    }
    val gridWidthDp = (weeks * heatmap.cellSize + (weeks - 1) * heatmap.cellGap).dp
    val gridHeightDp = (7 * heatmap.cellSize + 6 * heatmap.cellGap).dp
    val scrollState = rememberScrollState()
    val emptyCellColor = if (p.isDark) Color(0xFF161616) else Color(0xFFECECEC)
    val monoPalette = remember(p.isDark) {
        if (p.isDark) {
            arrayOf(Color(0xFF3F3F46), Color(0xFF71717A), Color(0xFFB4B4BA), Color(0xFFF4F4F5))
        } else {
            arrayOf(Color(0xFFD4D4D8), Color(0xFFA1A1AA), Color(0xFF52525B), Color(0xFF18181B))
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Top) {
            if (heatmap.showLabels) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(heatmap.cellGap.dp),
                    modifier = Modifier.padding(end = 6.dp)
                ) {
                    for (i in HeatmapDayInitials.indices) {
                        Text(
                            text = HeatmapDayInitials[i],
                            color = p.textDim,
                            fontSize = 8.sp,
                            lineHeight = heatmap.cellSize.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.height(heatmap.cellSize.dp)
                        )
                    }
                }
            }
            Box(modifier = Modifier.horizontalScroll(scrollState)) {
                Spacer(
                    modifier = Modifier
                        .width(gridWidthDp)
                        .height(gridHeightDp)
                        .drawWithCache {
                            val cellPx = heatmap.cellSize.dp.toPx()
                            val gapPx = heatmap.cellGap.dp.toPx()
                            val stepPx = cellPx + gapPx
                            val cellSizeObj = Size(cellPx, cellPx)
                            val radiusObj = CornerRadius(heatmap.cellCornerRadius.dp.toPx(), heatmap.cellCornerRadius.dp.toPx())
                            onDrawBehind {
                                for (w in 0 until weeks) {
                                    val x = w * stepPx
                                    for (d in 0 until 7) {
                                        val raw = flatValues[w * 7 + d]
                                        val fill = if (raw <= 0) {
                                            emptyCellColor
                                        } else {
                                            val level = ((raw.toFloat() / maxLevel.toFloat()) * 4f).roundToInt().coerceIn(1, 4)
                                            if (useGreen) GitGreenLevels[level - 1] else monoPalette[level - 1]
                                        }
                                        drawRoundRect(
                                            color = fill,
                                            topLeft = Offset(x, d * stepPx),
                                            size = cellSizeObj,
                                            cornerRadius = radiusObj
                                        )
                                    }
                                }
                            }
                        }
                )
            }
        }
        if (heatmap.showLabels) {
            Spacer(Modifier.height(5.dp))
            val startLabel = remember(todayEpochDay, weeks) {
                Formatters.shortDate(todayEpochDay - (weeks * 7L - 1L))
            }
            val metricLabel = heatmap.metricSource.label.lowercase(IdLocale)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = startLabel,
                    color = p.textDim,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "${weeks}m · $metricLabel",
                    color = p.textMuted,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "kini",
                    color = p.textDim,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

@Composable
private fun GitDiffWidget(
    diff: GitDiffWidgetConfig,
    colorMode: WidgetColorMode,
    transactions: List<Transaction>,
    todayEpochDay: Long,
    isSimulation: Boolean,
    p: GitHubPalette
) {
    val totals = remember(transactions, todayEpochDay, isSimulation) {
        if (isSimulation) {
            GitDiffTotals(income = 7_250_000L, expense = 2_890_000L)
        } else {
            val start = todayEpochDay - 6L
            var income = 0L
            var expense = 0L
            for (i in transactions.indices) {
                val tx = transactions[i]
                if (tx.dateEpochDay in start..todayEpochDay) {
                    when (tx.kind) {
                        TransactionKind.INCOME -> income += tx.amount
                        TransactionKind.EXPENSE -> expense += tx.amount
                        TransactionKind.TRANSFER -> Unit
                    }
                }
            }
            GitDiffTotals(income = income, expense = expense)
        }
    }
    val income = totals.income
    val expense = totals.expense
    val totalFlow = (income + expense).coerceAtLeast(1L)
    val net = income - expense
    val incomeRatio = if (income + expense == 0L) 0f else income.toFloat() / totalFlow.toFloat()
    val expenseRatio = if (income + expense == 0L) 0f else expense.toFloat() / totalFlow.toFloat()
    val savingsPct = if (income > 0L) ((net.toDouble() / income.toDouble()) * 100.0) else 0.0

    val useAccent = colorMode == WidgetColorMode.GIT_ACCENT
    val inColor = if (useAccent) p.success else p.textPrimary
    val outColor = if (useAccent) p.danger else p.textSecondary
    val outBarColor = outColor.copy(alpha = if (useAccent) 0.9f else 0.45f)
    val hairlineColor = p.hairline

    val inPrefix = if (diff.showPrefixSymbols) "+" else ""
    val outPrefix = if (diff.showPrefixSymbols) "-" else ""
    val inText = if (diff.valueMode == GitDiffValueMode.NOMINAL) {
        "$inPrefix${Formatters.rupiah(income)}"
    } else {
        "$inPrefix${(incomeRatio * 100f).roundToInt()}%"
    }
    val outText = if (diff.valueMode == GitDiffValueMode.NOMINAL) {
        "$outPrefix${Formatters.rupiah(expense)}"
    } else {
        "$outPrefix${(expenseRatio * 100f).roundToInt()}%"
    }

    val containerModifier = if (diff.borderStyle == GitDiffBorderStyle.HAIRLINE) {
        Modifier
            .fillMaxWidth()
            .border(0.75.dp, p.hairline, RoundedCornerShape(3.dp))
            .padding(horizontal = 10.dp, vertical = 9.dp)
    } else {
        Modifier.fillMaxWidth()
    }

    Column(modifier = containerModifier) {
        Text(
            text = "diff 7h terakhir",
            color = p.textDim,
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = inText,
                color = inColor,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = outText,
                color = outColor,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (diff.displayFormat == GitDiffDisplayFormat.PROPORTIONAL_BAR) {
            Spacer(Modifier.height(7.dp))
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .drawWithCache {
                        val fullRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                        val segRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
                        val gap = if (income > 0L && expense > 0L) 2.dp.toPx() else 0f
                        val usableW = (size.width - gap).coerceAtLeast(1f)
                        val inSize = Size(usableW * incomeRatio, size.height)
                        val outOffset = Offset(inSize.width + gap, 0f)
                        val outSize = Size(usableW * expenseRatio, size.height)
                        onDrawBehind {
                            if (income == 0L && expense == 0L) {
                                drawRoundRect(color = hairlineColor, cornerRadius = fullRadius, size = size)
                            } else {
                                if (inSize.width > 0f) {
                                    drawRoundRect(color = inColor, topLeft = Offset.Zero, size = inSize, cornerRadius = segRadius)
                                }
                                if (outSize.width > 0f) {
                                    drawRoundRect(color = outBarColor, topLeft = outOffset, size = outSize, cornerRadius = segRadius)
                                }
                            }
                        }
                    }
            )
        }
        if (diff.showNetDelta) {
            Spacer(Modifier.height(7.dp))
            if (diff.borderStyle == GitDiffBorderStyle.HAIRLINE) {
                HorizontalDivider(thickness = 0.75.dp, color = p.hairline)
                Spacer(Modifier.height(6.dp))
            }
            val netSign = if (net > 0L) "+" else ""
            val ratioText = String.format(IdLocale, "%.0f%%", savingsPct)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "net $netSign${Formatters.rupiah(net)}",
                    color = if (useAccent && net > 0L) p.success else if (useAccent && net < 0L) p.danger else p.textSecondary,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "rasio $ratioText",
                    color = p.textMuted,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

private data class BranchRowItem(
    val name: String,
    val balance: Long,
    val commits: Int,
    val isMain: Boolean
)

@Composable
private fun BranchesWidget(
    branches: BranchesWidgetConfig,
    colorMode: WidgetColorMode,
    snapshot: LedgerSnapshot,
    transactions: List<Transaction>,
    vaultBalances: Map<String, Long>,
    isSimulation: Boolean,
    p: GitHubPalette
) {
    val rows = remember(snapshot.vaults, transactions, vaultBalances, branches, isSimulation) {
        if (isSimulation) {
            val sim = listOf(
                BranchRowItem("main", 5_070_000L, 12, true),
                BranchRowItem("bca", 4_500_000L, 6, false),
                BranchRowItem("gopay", 350_000L, 4, false),
                BranchRowItem("cash", 220_000L, 2, false)
            )
            if (!branches.includeSubCategories) sim.take(1) else sim.take(branches.maxBranches)
        } else {
            val totalBalance = vaultBalances.values.sum()
            val mainRow = BranchRowItem("main", totalBalance, transactions.size, true)
            if (!branches.includeSubCategories) {
                listOf(mainRow)
            } else {
                val activeVaults = snapshot.vaults.filter { !it.archived }
                val vaultItems = activeVaults.map { vault ->
                    var commitCount = 0
                    for (i in transactions.indices) {
                        val tx = transactions[i]
                        if (tx.vaultId == vault.id || tx.targetVaultId == vault.id) commitCount++
                    }
                    BranchRowItem(vault.name.lowercase(IdLocale), vaultBalances[vault.id] ?: 0L, commitCount, false)
                }.sortedByDescending { abs(it.balance) }
                (listOf(mainRow) + vaultItems).take(branches.maxBranches)
            }
        }
    }
    val totalAbs = remember(rows) {
        var subSum = 0L
        for (i in rows.indices) {
            if (!rows[i].isMain) subSum += abs(rows[i].balance)
        }
        when {
            subSum > 0L -> subSum
            rows.isNotEmpty() && abs(rows[0].balance) > 0L -> abs(rows[0].balance)
            else -> 1L
        }
    }
    val accent = if (colorMode == WidgetColorMode.GIT_ACCENT) p.success else p.textPrimary

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        for (idx in rows.indices) {
            val row = rows[idx]
            val isLast = idx == rows.lastIndex
            val metricText = when (branches.sideMetric) {
                BranchSideMetric.BALANCE -> Formatters.rupiah(row.balance)
                BranchSideMetric.PERCENTAGE -> {
                    val pct = if (row.isMain) 100 else ((abs(row.balance).toDouble() / totalAbs.toDouble()) * 100.0).roundToInt()
                    "$pct%"
                }
                BranchSideMetric.COMMIT_COUNT -> "${row.commits} commit"
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                ) {
                    if (branches.connectorStyle == BranchConnectorStyle.TREE) {
                        val connector = when {
                            row.isMain -> "●"
                            isLast -> "└─"
                            else -> "├─"
                        }
                        Text(
                            text = connector,
                            color = if (row.isMain) accent else p.textDim,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.width(20.dp)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .padding(end = 7.dp)
                                .size(if (row.isMain) 5.dp else 4.dp)
                                .clip(RoundedCornerShape(1.dp))
                                .background(if (row.isMain) accent else p.textDim)
                        )
                    }
                    Text(
                        text = row.name,
                        color = if (row.isMain) p.textPrimary else p.textSecondary,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = if (row.isMain) FontWeight.Medium else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = metricText,
                    color = if (row.isMain) accent else p.textMuted,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1
                )
            }
        }
        if (!isSimulation && snapshot.vaults.isEmpty()) {
            Text(
                text = "cabang kosong · tambah vault",
                color = p.textDim,
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

private fun buildLiveSparklinePoints(
    transactions: List<Transaction>,
    todayEpochDay: Long,
    pointsCount: Int
): FloatArray {
    if (transactions.isEmpty()) return FloatArray(pointsCount)
    val startDay = todayEpochDay - (pointsCount - 1).toLong()
    val dailyDelta = LongArray(pointsCount)
    var baseline = 0L
    for (i in transactions.indices) {
        val tx = transactions[i]
        val delta = when (tx.kind) {
            TransactionKind.INCOME -> tx.amount
            TransactionKind.EXPENSE -> -tx.amount
            TransactionKind.TRANSFER -> 0L
        }
        if (tx.dateEpochDay < startDay) {
            baseline += delta
        } else if (tx.dateEpochDay in startDay..todayEpochDay) {
            val idx = (tx.dateEpochDay - startDay).toInt()
            dailyDelta[idx] += delta
        }
    }
    val result = FloatArray(pointsCount)
    var running = baseline
    for (i in 0 until pointsCount) {
        running += dailyDelta[i]
        result[i] = running.toFloat()
    }
    return result
}

private fun buildSimulationSparklinePoints(samplePoints: List<Int>, targetCount: Int): FloatArray {
    if (samplePoints.isEmpty()) return FloatArray(targetCount)
    if (samplePoints.size == targetCount) {
        return FloatArray(targetCount) { idx -> samplePoints[idx].toFloat() }
    }
    if (targetCount < samplePoints.size) {
        val offset = samplePoints.size - targetCount
        return FloatArray(targetCount) { idx -> samplePoints[offset + idx].toFloat() }
    }
    val result = FloatArray(targetCount)
    val denom = (targetCount - 1).toFloat()
    val lastIdx = samplePoints.lastIndex
    for (i in 0 until targetCount) {
        val pos = i.toFloat() / denom * lastIdx.toFloat()
        val low = pos.toInt().coerceIn(0, lastIdx)
        val high = (low + 1).coerceIn(0, lastIdx)
        val frac = pos - low
        result[i] = samplePoints[low] + (samplePoints[high] - samplePoints[low]) * frac
    }
    return result
}

private fun buildLiveHeatmapArray(
    transactions: List<Transaction>,
    todayEpochDay: Long,
    weeks: Int,
    metricSource: HeatmapMetricSource
): IntArray {
    val totalDays = weeks * 7
    val startDay = todayEpochDay - (totalDays - 1).toLong()
    val dailyTotals = LongArray(totalDays)
    for (i in transactions.indices) {
        val tx = transactions[i]
        if (tx.dateEpochDay in startDay..todayEpochDay) {
            val idx = (tx.dateEpochDay - startDay).toInt()
            val add = when (metricSource) {
                HeatmapMetricSource.COMMIT_COUNT -> 1L
                HeatmapMetricSource.INCOME -> if (tx.kind == TransactionKind.INCOME) tx.amount else 0L
                HeatmapMetricSource.EXPENSE -> if (tx.kind == TransactionKind.EXPENSE) tx.amount else 0L
                HeatmapMetricSource.NET_FLOW -> when (tx.kind) {
                    TransactionKind.INCOME -> tx.amount
                    TransactionKind.EXPENSE -> tx.amount
                    TransactionKind.TRANSFER -> 0L
                }
            }
            dailyTotals[idx] += add
        }
    }
    return IntArray(totalDays) { idx ->
        val raw = dailyTotals[idx]
        if (metricSource == HeatmapMetricSource.COMMIT_COUNT) {
            raw.toInt()
        } else {
            (raw / 1000L).toInt().coerceAtLeast(if (raw > 0L) 1 else 0)
        }
    }
}

private fun buildSimulationHeatmapArray(weeks: Int): IntArray {
    val pattern = intArrayOf(
        0, 1, 0, 2, 1, 0, 0,
        1, 0, 3, 1, 2, 1, 0,
        0, 2, 1, 0, 3, 2, 1,
        2, 1, 4, 2, 1, 0, 1
    )
    val totalDays = weeks * 7
    return IntArray(totalDays) { idx -> pattern[idx % pattern.size] }
}

private fun parseHexColorOrFallback(hex: String, fallback: Color): Color {
    return try {
        val cleaned = hex.trim().removePrefix("#")
        if (cleaned.length != 6) return fallback
        Color((0xFF000000L or cleaned.toLong(16)).toInt())
    } catch (_: Exception) {
        fallback
    }
}
