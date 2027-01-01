package com.gitledger.app.ui

import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gitledger.app.domain.BranchConnectorStyle
import com.gitledger.app.domain.BranchSideMetric
import com.gitledger.app.domain.BranchesLoadMode
import com.gitledger.app.domain.BranchesWidgetConfig
import com.gitledger.app.domain.GitDiffBorderStyle
import com.gitledger.app.domain.GitDiffDisplayFormat
import com.gitledger.app.domain.GitDiffLoadMode
import com.gitledger.app.domain.GitDiffValueMode
import com.gitledger.app.domain.HeatmapIntensityStyle
import com.gitledger.app.domain.Formatters
import com.gitledger.app.domain.GitDiffWidgetConfig
import com.gitledger.app.domain.HeatmapLoadMode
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
import kotlin.math.pow
import kotlin.math.roundToInt

val EaseOutQuart: Easing = Easing { fraction -> 1f - (1f - fraction).pow(4) }
val StandardCubic: Easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

private val IdLocale = Locale("id", "ID")
private val MonoTabular = TextStyle(fontFamily = FontFamily.Monospace, fontFeatureSettings = "tnum")

private val Hairline12 = Color(0x1FF4F4F5)
private val Hairline14 = Color(0x24F4F4F5)
private val Hairline16 = Color(0x29F4F4F5)
private val SpineColor = Color(0x59F4F4F5)
private val CellBorderColor = Color(0x0FF4F4F5)
private val TrackBgColor = Color(0x14F4F4F5)
private val PureOledBlack = Color(0xFF000000)
private val FgPrimary = Color(0xFFF4F4F5)
private val Zinc200 = Color(0xFFE4E4E7)
private val Zinc300 = Color(0xFFD4D4D8)
private val Zinc400 = Color(0xFFA1A1AA)
private val Zinc500 = Color(0xFF71717A)
private val Zinc600 = Color(0xFF52525B)
private val Zinc700 = Color(0xFF3F3F46)

private data class MotionLabPalette(
    val stroke: Color,
    val pos: Color,
    val neg: Color,
    val hmLevels: Array<Color>,
    val dimHm: Color
)

private val OledLabPalette = MotionLabPalette(
    stroke = FgPrimary,
    pos = FgPrimary,
    neg = Zinc600,
    hmLevels = arrayOf(
        Color(0x0DF4F4F5),
        Color(0x33F4F4F5),
        Color(0x6BF4F4F5),
        Color(0xB3F4F4F5),
        FgPrimary
    ),
    dimHm = Color(0x0DF4F4F5)
)

private val AccentLabPalette = MotionLabPalette(
    stroke = FgPrimary,
    pos = Color(0xFF4ADE80),
    neg = Color(0xFFF87171),
    hmLevels = arrayOf(
        Color(0x0DF4F4F5),
        Color(0xFF0F3D21),
        Color(0xFF156B38),
        Color(0xFF22A559),
        Color(0xFF4ADE80)
    ),
    dimHm = Color(0x0DF4F4F5)
)

private fun paletteFor(colorMode: WidgetColorMode): MotionLabPalette =
    if (colorMode == WidgetColorMode.GIT_ACCENT) AccentLabPalette else OledLabPalette

private val InitialHeatmapLevels = intArrayOf(
    0, 1, 0, 2, 1, 0, 2, 1, 1, 2, 3, 1, 0, 2, 1, 0, 0, 1, 2, 4, 2, 1, 0, 1,
    2, 0, 3, 1, 2, 3, 1, 2, 1, 2, 0, 3, 4, 1, 0, 1, 0, 1, 2, 1, 3, 2, 1, 0,
    1, 0, 1, 2, 1, 4, 2, 1
)

@Composable
fun rememberReducedMotionEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        } catch (_: Exception) {
            false
        }
    }
}

fun effectiveDurationMs(durationMs: Int, reducedMotion: Boolean): Int =
    if (reducedMotion) 0 else durationMs.coerceIn(250, 900)

@Composable
fun rememberMotionEasing(easingSpec: String): Easing = remember(easingSpec) {
    val trimmed = easingSpec.trim()
    val prefix = "cubic-bezier("
    if (!trimmed.startsWith(prefix) || !trimmed.endsWith(")")) {
        StandardCubic
    } else {
        val parts = trimmed.removePrefix(prefix).removeSuffix(")").split(",")
        if (parts.size != 4) {
            StandardCubic
        } else {
            val a = parts[0].trim().toFloatOrNull()
            val b = parts[1].trim().toFloatOrNull()
            val c = parts[2].trim().toFloatOrNull()
            val d = parts[3].trim().toFloatOrNull()
            if (a == null || b == null || c == null || d == null) {
                StandardCubic
            } else {
                CubicBezierEasing(a.coerceIn(0f, 1f), b, c.coerceIn(0f, 1f), d)
            }
        }
    }
}

data class SummaryWeeklyMetrics(
    val percentChange: Double,
    val commitCount: Int,
    val isPositiveOrFlat: Boolean
)

data class SimulationDataOverride(
    val sparkPoints: List<Int>,
    val heatmapLevels: IntArray,
    val inflow: Long,
    val outflow: Long,
    val branches: List<Pair<String, Long>>
)

private data class GitDiffTotals(
    val income: Long,
    val expense: Long
)

private data class BranchRowItem(
    val id: String,
    val name: String,
    val balance: Long,
    val isMain: Boolean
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
    replayTrigger: Int = 0,
    reducedMotionOverride: Boolean? = null,
    simulationOverride: SimulationDataOverride? = null,
    modifier: Modifier = Modifier
) {
    val deviceReduced = rememberReducedMotionEnabled()
    val reducedMotion = reducedMotionOverride ?: (config.motion.respectReducedMotion && deviceReduced)
    val effectiveMetrics = if (isSimulation) {
        SummaryWeeklyMetrics(percentChange = 14.2, commitCount = 7, isPositiveOrFlat = true)
    } else {
        weeklyMetrics
    }
    val hasData = isSimulation || transactions.isNotEmpty()
    val hideWidgetBody = !isSimulation && !hasData && config.emptyStateMode == WidgetEmptyStateMode.HIDDEN
    val labPalette = paletteFor(config.colorMode)
    val durationMs = config.motion.durationMs.coerceIn(250, 900)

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
                        .padding(end = 10.dp),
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
                            hasData = hasData,
                            durationMs = durationMs,
                            reducedMotion = reducedMotion,
                            replayTrigger = replayTrigger,
                            simulationOverride = simulationOverride,
                            labPalette = labPalette
                        )
                    }
                }
                WeeklyMetricsColumn(metrics = effectiveMetrics, hasData = hasData, colorMode = config.colorMode, labPalette = labPalette)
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
                    hasData = hasData,
                    durationMs = durationMs,
                    reducedMotion = reducedMotion,
                    replayTrigger = replayTrigger,
                    simulationOverride = simulationOverride,
                    labPalette = labPalette
                )
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Hairline12)
                )
                Spacer(Modifier.height(8.dp))
            }
            WeeklyMetricsCompactRow(metrics = effectiveMetrics, hasData = hasData, colorMode = config.colorMode, labPalette = labPalette)
        }
    }
}

@Composable
fun SummaryWidgetCompareGrid(
    config: SummaryWidgetConfig,
    snapshot: LedgerSnapshot,
    transactions: List<Transaction>,
    vaultBalances: Map<String, Long>,
    todayEpochDay: Long,
    isSimulation: Boolean,
    replayTrigger: Int,
    reducedMotion: Boolean,
    simulationOverride: SimulationDataOverride?,
    modifier: Modifier = Modifier
) {
    val labPalette = paletteFor(config.colorMode)
    val hasData = isSimulation || transactions.isNotEmpty()
    val durationMs = config.motion.durationMs.coerceIn(250, 900)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        CompareCell(label = "1. Sparkline — Commit Draw") {
            SparklineWidget(
                sparkline = config.sparkline,
                layoutMode = WidgetLayoutMode.FULL,
                transactions = transactions,
                todayEpochDay = todayEpochDay,
                isSimulation = isSimulation,
                hasData = hasData,
                durationMs = durationMs,
                reducedMotion = reducedMotion,
                replayTrigger = replayTrigger,
                simulationOverride = simulationOverride
            )
        }
        val heatmapLabel = when (config.motion.heatmapLoadMode) {
            HeatmapLoadMode.DIAGONAL_WAVE -> "2. Heatmap — Diagonal Wave"
            HeatmapLoadMode.RANDOM_WAVE -> "2. Heatmap — Random Wave"
            HeatmapLoadMode.NONE -> "2. Heatmap — Instan"
        }
        CompareCell(label = heatmapLabel) {
            HeatmapWidget(
                heatmap = config.heatmap,
                loadMode = config.motion.heatmapLoadMode,
                layoutMode = WidgetLayoutMode.SPLIT,
                colorMode = config.colorMode,
                transactions = transactions,
                todayEpochDay = todayEpochDay,
                isSimulation = isSimulation,
                hasData = hasData,
                reducedMotion = reducedMotion,
                replayTrigger = replayTrigger,
                simulationOverride = simulationOverride,
                labPalette = labPalette
            )
        }
        CompareCell(label = "3. Git Diff — Expand from Baseline") {
            GitDiffWidget(
                diff = config.gitDiff,
                loadMode = config.motion.gitDiffLoadMode,
                colorMode = config.colorMode,
                transactions = transactions,
                todayEpochDay = todayEpochDay,
                isSimulation = isSimulation,
                hasData = hasData,
                durationMs = durationMs,
                reducedMotion = reducedMotion,
                replayTrigger = replayTrigger,
                simulationOverride = simulationOverride,
                labPalette = labPalette
            )
        }
        CompareCell(label = "4. Branches — Branch Draw") {
            BranchesWidget(
                branches = config.branches,
                loadMode = config.motion.branchesLoadMode,
                snapshot = snapshot,
                transactions = transactions,
                vaultBalances = vaultBalances,
                isSimulation = isSimulation,
                hasData = hasData,
                durationMs = durationMs,
                reducedMotion = reducedMotion,
                replayTrigger = replayTrigger,
                simulationOverride = simulationOverride
            )
        }
    }
}

@Composable
private fun CompareCell(label: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Hairline14)
            .background(PureOledBlack)
            .padding(12.dp)
    ) {
        Text(
            text = label,
            color = Zinc400,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace
        )
        Spacer(Modifier.height(10.dp))
        content()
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
    hasData: Boolean,
    durationMs: Int,
    reducedMotion: Boolean,
    replayTrigger: Int,
    simulationOverride: SimulationDataOverride?,
    labPalette: MotionLabPalette
) {
    when (config.activeWidget) {
        SummaryWidgetType.SPARKLINE -> SparklineWidget(
            sparkline = config.sparkline,
            layoutMode = config.layoutMode,
            transactions = transactions,
            todayEpochDay = todayEpochDay,
            isSimulation = isSimulation,
            hasData = hasData,
            durationMs = durationMs,
            reducedMotion = reducedMotion,
            replayTrigger = replayTrigger,
            simulationOverride = simulationOverride
        )
        SummaryWidgetType.HEATMAP -> HeatmapWidget(
            heatmap = config.heatmap,
            loadMode = config.motion.heatmapLoadMode,
            layoutMode = config.layoutMode,
            colorMode = config.colorMode,
            transactions = transactions,
            todayEpochDay = todayEpochDay,
            isSimulation = isSimulation,
            hasData = hasData,
            reducedMotion = reducedMotion,
            replayTrigger = replayTrigger,
            simulationOverride = simulationOverride,
            labPalette = labPalette
        )
        SummaryWidgetType.GIT_DIFF -> GitDiffWidget(
            diff = config.gitDiff,
            loadMode = config.motion.gitDiffLoadMode,
            colorMode = config.colorMode,
            transactions = transactions,
            todayEpochDay = todayEpochDay,
            isSimulation = isSimulation,
            hasData = hasData,
            durationMs = durationMs,
            reducedMotion = reducedMotion,
            replayTrigger = replayTrigger,
            simulationOverride = simulationOverride,
            labPalette = labPalette
        )
        SummaryWidgetType.BRANCHES -> BranchesWidget(
            branches = config.branches,
            loadMode = config.motion.branchesLoadMode,
            snapshot = snapshot,
            transactions = transactions,
            vaultBalances = vaultBalances,
            isSimulation = isSimulation,
            hasData = hasData,
            durationMs = durationMs,
            reducedMotion = reducedMotion,
            replayTrigger = replayTrigger,
            simulationOverride = simulationOverride
        )
        SummaryWidgetType.EMPTY -> Spacer(Modifier.height(1.dp))
    }
}

@Composable
private fun WeeklyMetricsColumn(
    metrics: SummaryWeeklyMetrics,
    hasData: Boolean,
    colorMode: WidgetColorMode,
    labPalette: MotionLabPalette
) {
    val arrow = if (!hasData) "→" else if (metrics.percentChange >= 0.0) "↗" else "↘"
    val pctText = if (!hasData) "+0,0%" else String.format(IdLocale, "%+.1f%%", metrics.percentChange)
    val pctColor = if (hasData && colorMode == WidgetColorMode.GIT_ACCENT) {
        if (metrics.percentChange >= 0.0) labPalette.pos else labPalette.neg
    } else {
        Zinc200
    }
    Column(
        modifier = Modifier.width(86.dp),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.Bottom
    ) {
        Text(
            text = "$arrow $pctText",
            color = pctColor,
            fontSize = 10.5.sp,
            style = MonoTabular,
            maxLines = 1
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "vs minggu lalu",
            color = Zinc500,
            fontSize = 8.5.sp,
            fontFamily = FontFamily.Monospace,
            maxLines = 1
        )
        Box(
            modifier = Modifier
                .padding(vertical = 8.dp)
                .width(28.dp)
                .height(1.dp)
                .background(Hairline14)
        )
        Text(
            text = if (hasData) "${metrics.commitCount} commit" else "0 commit",
            color = Zinc200,
            fontSize = 10.5.sp,
            style = MonoTabular,
            maxLines = 1
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "minggu ini",
            color = Zinc500,
            fontSize = 8.5.sp,
            fontFamily = FontFamily.Monospace,
            maxLines = 1
        )
    }
}

@Composable
private fun WeeklyMetricsCompactRow(
    metrics: SummaryWeeklyMetrics,
    hasData: Boolean,
    colorMode: WidgetColorMode,
    labPalette: MotionLabPalette
) {
    val arrow = if (!hasData) "→" else if (metrics.percentChange >= 0.0) "↗" else "↘"
    val pctText = if (!hasData) "+0,0%" else String.format(IdLocale, "%+.1f%%", metrics.percentChange)
    val pctColor = if (hasData && colorMode == WidgetColorMode.GIT_ACCENT) {
        if (metrics.percentChange >= 0.0) labPalette.pos else labPalette.neg
    } else {
        Zinc200
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = "$arrow $pctText", color = pctColor, fontSize = 9.5.sp, style = MonoTabular)
            Spacer(Modifier.width(4.dp))
            Text(text = "vs minggu lalu", color = Zinc500, fontSize = 9.5.sp, fontFamily = FontFamily.Monospace)
        }
        Text(
            text = if (hasData) "${metrics.commitCount} commit minggu ini" else "0 commit minggu ini",
            color = Zinc300,
            fontSize = 9.5.sp,
            style = MonoTabular
        )
    }
}

@Composable
private fun SparklineWidget(
    sparkline: SparklineWidgetConfig,
    layoutMode: WidgetLayoutMode,
    transactions: List<Transaction>,
    todayEpochDay: Long,
    isSimulation: Boolean,
    hasData: Boolean,
    durationMs: Int,
    reducedMotion: Boolean,
    replayTrigger: Int,
    simulationOverride: SimulationDataOverride?
) {
    val targetValues = remember(transactions, todayEpochDay, sparkline.pointsCount, isSimulation, sparkline.samplePoints, simulationOverride) {
        if (isSimulation) {
            val src = simulationOverride?.sparkPoints ?: sparkline.samplePoints
            buildSimulationSparklinePoints(src, sparkline.pointsCount)
        } else {
            buildLiveSparklinePoints(transactions, todayEpochDay, sparkline.pointsCount)
        }
    }
    var fromValues by remember { mutableStateOf(targetValues) }
    var lastTargetValues by remember { mutableStateOf(targetValues) }
    var isMorphMode by remember { mutableStateOf(false) }
    var hasLoadedOnce by remember { mutableStateOf(false) }
    val loadClock = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val pulseClock = remember { Animatable(0f) }

    val loadKey = "$layoutMode-$hasData-$isSimulation-$replayTrigger-${sparkline.pointsCount}"
    LaunchedEffect(loadKey, reducedMotion) {
        if (!hasData || reducedMotion) {
            fromValues = targetValues
            lastTargetValues = targetValues
            isMorphMode = false
            loadClock.snapTo(1f)
            pulseClock.snapTo(0f)
            hasLoadedOnce = true
            return@LaunchedEffect
        }
        isMorphMode = false
        fromValues = targetValues
        lastTargetValues = targetValues
        pulseClock.snapTo(0f)
        loadClock.snapTo(0f)
        loadClock.animateTo(1f, tween(durationMillis = durationMs, easing = LinearEasing))
        hasLoadedOnce = true
        pulseClock.snapTo(0f)
        pulseClock.animateTo(1f, tween(durationMillis = 720, easing = StandardCubic))
    }

    val dataSignature = remember(targetValues) { targetValues.contentHashCode() }
    LaunchedEffect(dataSignature) {
        if (!hasLoadedOnce || !hasData) return@LaunchedEffect
        if (dataSignature == lastTargetValues.contentHashCode()) return@LaunchedEffect
        if (reducedMotion) {
            fromValues = targetValues
            lastTargetValues = targetValues
            loadClock.snapTo(1f)
            return@LaunchedEffect
        }
        fromValues = resampleFloatArray(lastTargetValues, targetValues.size)
        lastTargetValues = targetValues
        isMorphMode = true
        loadClock.snapTo(0f)
        loadClock.animateTo(1f, tween(durationMillis = durationMs, easing = LinearEasing))
    }

    val cursorAlpha = if (!hasData && !reducedMotion) {
        val transition = rememberInfiniteTransition(label = "cursorBlink")
        transition.animateFloat(
            initialValue = 1f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 550, easing = { if (it < 0.99f) 0f else 1f }),
                repeatMode = RepeatMode.Reverse
            ),
            label = "cursorBlinkAlpha"
        )
    } else {
        null
    }

    val firstLabel = remember(todayEpochDay, sparkline.pointsCount) {
        Formatters.shortDate(todayEpochDay - (sparkline.pointsCount - 1).toLong())
    }
    val lastLabel = remember(todayEpochDay) { Formatters.shortDate(todayEpochDay) }
    val peakText = remember(targetValues) {
        var maxV = 0f
        for (i in targetValues.indices) if (targetValues[i] > maxV) maxV = targetValues[i]
        String.format(IdLocale, "↑ %.2fjt", maxV / 1000f)
    }
    val widthFraction = (sparkline.widthPct.coerceIn(55, 100)) / 100f

    if (!hasData) {
        Column(modifier = Modifier.fillMaxWidth(widthFraction)) {
            Text(
                text = "○ HEAD → main",
                color = Zinc600,
                fontSize = 8.5.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(sparkline.height.dp)
                    .drawWithCache {
                        val padX = 7.dp.toPx()
                        val baseY = size.height - 6.dp.toPx()
                        val dash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx()))
                        val lineW = 1.4.dp.toPx()
                        val nodeR = 2.8.dp.toPx()
                        val nodeStroke = Stroke(width = 1.4.dp.toPx())
                        onDrawBehind {
                            drawLine(
                                color = Zinc700,
                                start = Offset(padX, baseY),
                                end = Offset(size.width - padX, baseY),
                                strokeWidth = lineW,
                                pathEffect = dash
                            )
                            val center = Offset(padX, baseY)
                            drawCircle(color = PureOledBlack, radius = nodeR, center = center)
                            drawCircle(color = Zinc500, radius = nodeR, center = center, style = nodeStroke)
                        }
                    }
            )
            if (sparkline.showEmptyText) {
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "awaiting initial commit",
                        color = Zinc500,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "_",
                        color = Zinc500,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.graphicsLayer { alpha = cursorAlpha?.value ?: 1f }
                    )
                }
            }
        }
        return
    }

    Column(modifier = Modifier.fillMaxWidth(widthFraction)) {
        if (sparkline.showLabels) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "log --graph · ${targetValues.size}pt",
                    color = Zinc500,
                    fontSize = 8.5.sp,
                    style = MonoTabular
                )
                Text(
                    text = peakText,
                    color = Zinc300,
                    fontSize = 8.5.sp,
                    style = MonoTabular
                )
            }
            Spacer(Modifier.height(4.dp))
        }

        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(sparkline.height.dp)
                .drawWithCache {
                    val padX = 7.dp.toPx()
                    val padTop = 8.dp.toPx()
                    val padBottom = 6.dp.toPx()
                    val baseY = size.height - padBottom
                    val plotW = (size.width - padX * 2f).coerceAtLeast(1f)
                    val plotH = (size.height - padTop - padBottom).coerceAtLeast(1f)
                    val baselineW = 1.dp.toPx()
                    val lineStroke = Stroke(
                        width = sparkline.strokeWidth.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = if (sparkline.lineDash == SparklineLineDash.DASHED) {
                            PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))
                        } else {
                            null
                        }
                    )
                    val stemW = 0.8.dp.toPx()
                    val stemDash = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 2.dp.toPx()))
                    val nodeStroke = Stroke(width = 1.35.dp.toPx())
                    val haloStroke = Stroke(width = 1.dp.toPx())
                    val areaBrush = Brush.verticalGradient(
                        0f to FgPrimary.copy(alpha = (sparkline.areaOpacity / 100f).coerceIn(0f, 1f)),
                        1f to FgPrimary.copy(alpha = 0f),
                        startY = 0f,
                        endY = size.height
                    )
                    val baseNodeR = sparkline.nodeRadius.dp.toPx()
                    val lastNodeR = if (baseNodeR > 0f) 3.3.dp.toPx() else 0f
                    val haloOffsetPx = 3.1.dp.toPx()

                    val reusableLinePath = Path()
                    val reusablePartialPath = Path()
                    val reusableAreaPath = Path()
                    val reusableMeasure = PathMeasure()
                    val workValues = FloatArray(targetValues.size)
                    val coords = Array(targetValues.size) { Offset.Zero }

                    onDrawBehind {
                        val raw = loadClock.value.coerceIn(0f, 1f)
                        val t = EaseOutQuart.transform(raw)
                        val count = targetValues.size
                        if (count == 0) return@onDrawBehind

                        if (isMorphMode) {
                            for (i in 0 until count) {
                                val fv = if (i < fromValues.size) fromValues[i] else targetValues[i]
                                workValues[i] = fv + (targetValues[i] - fv) * t
                            }
                        } else {
                            for (i in 0 until count) {
                                workValues[i] = targetValues[i]
                            }
                        }

                        var minV = workValues[0]
                        var maxV = workValues[0]
                        for (i in 1 until count) {
                            val v = workValues[i]
                            if (v < minV) minV = v
                            if (v > maxV) maxV = v
                        }
                        val span = max(1f, maxV - minV)
                        val denom = max(1, count - 1).toFloat()
                        for (i in 0 until count) {
                            val x = padX + (i / denom) * plotW
                            val y = padTop + (1f - (workValues[i] - minV) / span) * plotH
                            coords[i] = Offset(x, y)
                        }

                        buildPathInto(reusableLinePath, coords, sparkline.curve)
                        reusableAreaPath.rewind()
                        reusableAreaPath.addPath(reusableLinePath)
                        reusableAreaPath.lineTo(coords[count - 1].x, baseY)
                        reusableAreaPath.lineTo(coords[0].x, baseY)
                        reusableAreaPath.close()

                        drawLine(
                            color = Hairline12,
                            start = Offset(0f, baseY),
                            end = Offset(size.width, baseY),
                            strokeWidth = baselineW
                        )

                        val areaAlpha = if (isMorphMode) 1f else ((t - 0.12f) / 0.88f).coerceIn(0f, 1f)
                        if (sparkline.areaOpacity > 0 && areaAlpha > 0f) {
                            drawPath(path = reusableAreaPath, brush = areaBrush, alpha = areaAlpha)
                        }

                        if (sparkline.showStems) {
                            for (i in 0 until count) {
                                val p = coords[i]
                                if (isMorphMode) {
                                    drawLine(
                                        color = Hairline16,
                                        start = p,
                                        end = Offset(p.x, baseY),
                                        strokeWidth = stemW,
                                        pathEffect = stemDash
                                    )
                                } else {
                                    val triggerAt = (i / denom) * 0.92f
                                    if (t >= triggerAt) {
                                        val lp = ((t - triggerAt) / 0.18f).coerceIn(0f, 1f)
                                        val stemY1 = baseY + (p.y - baseY) * lp
                                        drawLine(
                                            color = Hairline16.copy(alpha = Hairline16.alpha * lp * 0.9f),
                                            start = Offset(p.x, stemY1),
                                            end = Offset(p.x, baseY),
                                            strokeWidth = stemW,
                                            pathEffect = stemDash
                                        )
                                    }
                                }
                            }
                        }

                        if (isMorphMode || raw >= 1f) {
                            drawPath(path = reusableLinePath, color = FgPrimary, style = lineStroke)
                        } else {
                            reusableMeasure.setPath(reusableLinePath, false)
                            val totalLen = reusableMeasure.length
                            if (totalLen > 0f) {
                                reusablePartialPath.rewind()
                                reusableMeasure.getSegment(0f, totalLen * t, reusablePartialPath, true)
                                drawPath(path = reusablePartialPath, color = FgPrimary, style = lineStroke)
                            }
                        }

                        if (baseNodeR > 0f) {
                            val pulseT = pulseClock.value.coerceIn(0f, 1f)
                            for (i in 0 until count) {
                                val p = coords[i]
                                val isLast = i == count - 1
                                val nodeAlpha = if (isMorphMode || raw >= 1f) {
                                    1f
                                } else {
                                    val triggerAt = (i / denom) * 0.92f
                                    if (t < triggerAt) 0f else ((t - triggerAt) / 0.18f).coerceIn(0f, 1f)
                                }
                                if (nodeAlpha <= 0f) continue

                                val r = if (isLast) lastNodeR else baseNodeR
                                if (isLast && sparkline.headRing) {
                                    val baseHaloR = r + haloOffsetPx
                                    drawCircle(
                                        color = Color(0x57F4F4F5).copy(alpha = 0.34f * nodeAlpha),
                                        radius = baseHaloR,
                                        center = p,
                                        style = haloStroke
                                    )
                                    if (!reducedMotion && pulseT > 0f && pulseT < 1f) {
                                        val pulseR = baseHaloR * (1f + 1.15f * pulseT)
                                        val pulseA = 0.72f * (1f - pulseT)
                                        drawCircle(
                                            color = FgPrimary,
                                            radius = pulseR,
                                            center = p,
                                            style = haloStroke,
                                            alpha = pulseA
                                        )
                                    }
                                }
                                val solidFill = if (isLast && sparkline.nodeStyle == SparklineNodeStyle.HOLLOW) true else sparkline.nodeStyle == SparklineNodeStyle.SOLID
                                drawCircle(
                                    color = if (solidFill) FgPrimary else PureOledBlack,
                                    radius = r,
                                    center = p,
                                    alpha = nodeAlpha
                                )
                                drawCircle(
                                    color = FgPrimary,
                                    radius = r,
                                    center = p,
                                    style = nodeStroke,
                                    alpha = nodeAlpha
                                )
                            }
                        }
                    }
                }
        )

        if (sparkline.showLabels) {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(text = firstLabel, color = Zinc600, fontSize = 8.sp, style = MonoTabular)
                Text(text = lastLabel, color = Zinc400, fontSize = 8.sp, style = MonoTabular)
            }
        }
    }
}

private fun buildPathInto(path: Path, points: Array<Offset>, curve: SparklineCurve) {
    path.rewind()
    if (points.isEmpty()) return
    path.moveTo(points[0].x, points[0].y)
    if (points.size == 1) return
    when (curve) {
        SparklineCurve.LINEAR -> {
            for (i in 1 until points.size) path.lineTo(points[i].x, points[i].y)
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
}

private fun buildRandomCellRanks(count: Int, seed: Long): IntArray {
    val order = IntArray(count) { it }
    val rng = kotlin.random.Random(seed)
    for (i in count - 1 downTo 1) {
        val j = rng.nextInt(i + 1)
        val tmp = order[i]
        order[i] = order[j]
        order[j] = tmp
    }
    val ranks = IntArray(count)
    for (step in 0 until count) {
        ranks[order[step]] = step
    }
    return ranks
}

@Composable
private fun HeatmapWidget(
    heatmap: HeatmapWidgetConfig,
    loadMode: HeatmapLoadMode,
    layoutMode: WidgetLayoutMode,
    colorMode: WidgetColorMode,
    transactions: List<Transaction>,
    todayEpochDay: Long,
    isSimulation: Boolean,
    hasData: Boolean,
    reducedMotion: Boolean,
    replayTrigger: Int,
    simulationOverride: SimulationDataOverride?,
    labPalette: MotionLabPalette
) {
    val totalCells = (heatmap.weeksCount * 7).coerceIn(28, 84)
    val cols = if (layoutMode == WidgetLayoutMode.FULL) 14 else 8
    val rows = (totalCells + cols - 1) / cols
    val hmPalette = remember(colorMode, heatmap.intensityStyle, labPalette) {
        if (heatmap.intensityStyle == HeatmapIntensityStyle.GIT_GREEN) {
            paletteFor(WidgetColorMode.GIT_ACCENT)
        } else {
            labPalette
        }
    }
    val levels = remember(transactions, todayEpochDay, heatmap.metricSource, totalCells, isSimulation, simulationOverride) {
        if (isSimulation) {
            val base = simulationOverride?.heatmapLevels ?: InitialHeatmapLevels
            IntArray(totalCells) { base[it % base.size] }
        } else {
            buildLiveHeatmapLevels(transactions, todayEpochDay, heatmap.metricSource, totalCells)
        }
    }
    var prevLevels by remember(totalCells) { mutableStateOf(levels) }
    var lastLevels by remember(totalCells) { mutableStateOf(levels) }
    var isCrossfade by remember { mutableStateOf(false) }
    var hasLoadedOnce by remember { mutableStateOf(false) }
    var shuffleRanks by remember(totalCells) { mutableStateOf(IntArray(totalCells) { it }) }

    val totalWaveMs = when (loadMode) {
        HeatmapLoadMode.RANDOM_WAVE -> ((totalCells - 1).coerceAtLeast(0) * 10) + 260
        HeatmapLoadMode.DIAGONAL_WAVE -> ((rows - 1 + cols - 1) * 12) + 260
        HeatmapLoadMode.NONE -> 0
    }
    val instantMode = reducedMotion || loadMode == HeatmapLoadMode.NONE
    val waveClock = remember(totalWaveMs) { Animatable(if (instantMode) totalWaveMs.toFloat() else 0f) }
    val crossfadeClock = remember { Animatable(1f) }

    val loadKey = "$layoutMode-$hasData-$isSimulation-$loadMode-$totalCells-$replayTrigger"
    LaunchedEffect(loadKey, reducedMotion) {
        if (instantMode) {
            prevLevels = levels
            lastLevels = levels
            isCrossfade = false
            waveClock.snapTo(totalWaveMs.toFloat())
            crossfadeClock.snapTo(1f)
            hasLoadedOnce = true
            return@LaunchedEffect
        }
        if (loadMode == HeatmapLoadMode.RANDOM_WAVE) {
            shuffleRanks = buildRandomCellRanks(totalCells, System.nanoTime())
        }
        isCrossfade = false
        prevLevels = levels
        lastLevels = levels
        waveClock.snapTo(0f)
        waveClock.animateTo(totalWaveMs.toFloat(), tween(durationMillis = totalWaveMs, easing = LinearEasing))
        hasLoadedOnce = true
    }

    val levelsHash = remember(levels) { levels.contentHashCode() }
    LaunchedEffect(levelsHash, colorMode, heatmap.intensityStyle) {
        if (!hasLoadedOnce) return@LaunchedEffect
        if (reducedMotion) {
            prevLevels = levels
            lastLevels = levels
            crossfadeClock.snapTo(1f)
            return@LaunchedEffect
        }
        prevLevels = if (lastLevels.size == levels.size) lastLevels else levels
        lastLevels = levels
        isCrossfade = true
        crossfadeClock.snapTo(0f)
        crossfadeClock.animateTo(1f, tween(durationMillis = 300, easing = StandardCubic))
    }

    val cellSizeDp = heatmap.cellSize.dp
    val gapDp = heatmap.cellGap.dp
    val cornerDp = heatmap.cellCornerRadius.dp
    val totalW = cellSizeDp * cols + gapDp * (cols - 1)
    val totalH = cellSizeDp * rows + gapDp * (rows - 1)

    Column {
        if (heatmap.showLabels) {
            Text(
                text = "aktivitas commit · ${heatmap.weeksCount} minggu",
                color = Zinc500,
                fontSize = 8.5.sp,
                fontFamily = FontFamily.Monospace
            )
            Spacer(Modifier.height(6.dp))
        }
        Spacer(
            modifier = Modifier
                .width(totalW)
                .height(totalH)
                .drawWithCache {
                    val cellPx = cellSizeDp.toPx()
                    val gapPx = gapDp.toPx()
                    val stepPx = cellPx + gapPx
                    val radius = CornerRadius(cornerDp.toPx(), cornerDp.toPx())
                    val borderStroke = Stroke(width = 1.dp.toPx())
                    val cellSize = Size(cellPx, cellPx)
                    onDrawBehind {
                        val elapsedMs = waveClock.value
                        val fadeT = crossfadeClock.value.coerceIn(0f, 1f)
                        for (idx in 0 until totalCells) {
                            val r = idx / cols
                            val c = idx % cols
                            val delayMs = if (loadMode == HeatmapLoadMode.RANDOM_WAVE && idx < shuffleRanks.size) {
                                shuffleRanks[idx] * 10f
                            } else {
                                (r + c) * 12f
                            }
                            val localT = ((elapsedMs - delayMs) / 260f).coerceIn(0f, 1f)
                            val waveAlpha = if (isCrossfade || instantMode) 1f else StandardCubic.transform(localT)
                            val targetLvl = if (hasData) levels[idx].coerceIn(0, 4) else 0
                            val targetColor = if (hasData) hmPalette.hmLevels[targetLvl] else hmPalette.dimHm
                            val drawColor = if (isCrossfade && hasData && idx < prevLevels.size) {
                                val oldLvl = prevLevels[idx].coerceIn(0, 4)
                                val oldColor = hmPalette.hmLevels[oldLvl]
                                androidx.compose.ui.graphics.lerp(oldColor, targetColor, fadeT)
                            } else {
                                targetColor
                            }
                            val topLeft = Offset(c * stepPx, r * stepPx)
                            drawRoundRect(
                                color = drawColor,
                                topLeft = topLeft,
                                size = cellSize,
                                cornerRadius = radius,
                                alpha = waveAlpha
                            )
                            drawRoundRect(
                                color = CellBorderColor,
                                topLeft = topLeft,
                                size = cellSize,
                                cornerRadius = radius,
                                style = borderStroke,
                                alpha = waveAlpha
                            )
                        }
                    }
                }
        )
        if (heatmap.showLabels) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "$totalCells hari terakhir",
                color = Zinc600,
                fontSize = 8.sp,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Composable
private fun GitDiffWidget(
    diff: GitDiffWidgetConfig,
    loadMode: GitDiffLoadMode,
    colorMode: WidgetColorMode,
    transactions: List<Transaction>,
    todayEpochDay: Long,
    isSimulation: Boolean,
    hasData: Boolean,
    durationMs: Int,
    reducedMotion: Boolean,
    replayTrigger: Int,
    simulationOverride: SimulationDataOverride?,
    labPalette: MotionLabPalette
) {
    val totals = remember(transactions, todayEpochDay, isSimulation, simulationOverride) {
        if (isSimulation) {
            GitDiffTotals(
                income = simulationOverride?.inflow ?: 4_850_000L,
                expense = simulationOverride?.outflow ?: 1_430_000L
            )
        } else {
            val start = todayEpochDay - 29L
            var inc = 0L
            var exp = 0L
            for (i in transactions.indices) {
                val tx = transactions[i]
                if (tx.dateEpochDay in start..todayEpochDay) {
                    when (tx.kind) {
                        TransactionKind.INCOME -> inc += tx.amount
                        TransactionKind.EXPENSE -> exp += tx.amount
                        TransactionKind.TRANSFER -> Unit
                    }
                }
            }
            GitDiffTotals(income = inc, expense = exp)
        }
    }
    val inflow = if (hasData) totals.income else 0L
    val outflow = if (hasData) totals.expense else 0L
    val total = inflow + outflow
    val targetInPct = if (total > 0L) ((inflow.toDouble() / total.toDouble()) * 100.0).roundToInt() else 0
    val targetOutPct = if (total > 0L) 100 - targetInPct else 0
    val net = inflow - outflow

    val targetInFrac = targetInPct / 100f
    val targetOutFrac = targetOutPct / 100f

    val posColor by animateColorAsState(
        targetValue = labPalette.pos,
        animationSpec = if (reducedMotion) snap() else tween(280),
        label = "diffPosColor"
    )
    val negColor by animateColorAsState(
        targetValue = labPalette.neg,
        animationSpec = if (reducedMotion) snap() else tween(280),
        label = "diffNegColor"
    )

    val instantMode = reducedMotion || loadMode == GitDiffLoadMode.NONE
    val loadClock = remember { Animatable(if (instantMode) durationMs.toFloat() else 0f) }
    val inFracAnim = remember { Animatable(if (instantMode) targetInFrac else 0f) }
    val outFracAnim = remember { Animatable(if (instantMode) targetOutFrac else 0f) }
    var hasLoadedOnce by remember { mutableStateOf(false) }

    val loadKey = "$hasData-$isSimulation-$loadMode-$replayTrigger"
    LaunchedEffect(loadKey, reducedMotion) {
        if (instantMode) {
            loadClock.snapTo(durationMs.toFloat())
            inFracAnim.snapTo(targetInFrac)
            outFracAnim.snapTo(targetOutFrac)
            hasLoadedOnce = true
            return@LaunchedEffect
        }
        hasLoadedOnce = false
        loadClock.snapTo(0f)
        inFracAnim.snapTo(0f)
        outFracAnim.snapTo(0f)
        loadClock.animateTo(durationMs.toFloat(), tween(durationMillis = durationMs, easing = LinearEasing))
        inFracAnim.snapTo(targetInFrac)
        outFracAnim.snapTo(targetOutFrac)
        hasLoadedOnce = true
    }

    LaunchedEffect(targetInFrac, targetOutFrac) {
        if (!hasLoadedOnce) return@LaunchedEffect
        if (reducedMotion) {
            inFracAnim.snapTo(targetInFrac)
            outFracAnim.snapTo(targetOutFrac)
        } else {
            inFracAnim.animateTo(targetInFrac, tween(durationMillis = 420, easing = StandardCubic))
            outFracAnim.animateTo(targetOutFrac, tween(durationMillis = 420, easing = StandardCubic))
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "git diff --stat · jan",
            color = Zinc500,
            fontSize = 8.5.sp,
            fontFamily = FontFamily.Monospace
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val inPrimary = if (diff.valueMode == GitDiffValueMode.PERCENTAGE) "$targetInPct%" else Formatters.rupiah(inflow)
            val inSecondary = if (diff.valueMode == GitDiffValueMode.PERCENTAGE) Formatters.rupiah(inflow) else "$targetInPct%"
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Text(text = if (diff.showPrefixSymbols) "+ " else "", color = posColor, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, style = MonoTabular)
                Text(text = inPrimary, color = Zinc200, fontSize = 10.5.sp, style = MonoTabular, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(text = inSecondary, color = Zinc500, fontSize = 9.sp, style = MonoTabular)
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val outPrimary = if (diff.valueMode == GitDiffValueMode.PERCENTAGE) "$targetOutPct%" else Formatters.rupiah(outflow)
            val outSecondary = if (diff.valueMode == GitDiffValueMode.PERCENTAGE) Formatters.rupiah(outflow) else "$targetOutPct%"
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Text(text = if (diff.showPrefixSymbols) "- " else "", color = negColor, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, style = MonoTabular)
                Text(text = outPrimary, color = Zinc400, fontSize = 10.5.sp, style = MonoTabular, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(text = outSecondary, color = Zinc600, fontSize = 9.sp, style = MonoTabular)
        }
        if (diff.displayFormat == GitDiffDisplayFormat.PROPORTIONAL_BAR) {
            Spacer(Modifier.height(8.dp))
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .drawWithCache {
                        val gap = 2.dp.toPx()
                        onDrawBehind {
                            drawRect(color = TrackBgColor, size = size)
                            val curIn = if (hasLoadedOnce) {
                                inFracAnim.value
                            } else {
                                val t = StandardCubic.transform((loadClock.value / durationMs.toFloat()).coerceIn(0f, 1f))
                                targetInFrac * t
                            }
                            val curOut = if (hasLoadedOnce) {
                                outFracAnim.value
                            } else {
                                val t = StandardCubic.transform((loadClock.value / durationMs.toFloat()).coerceIn(0f, 1f))
                                targetOutFrac * t
                            }
                            val usableW = (size.width - gap).coerceAtLeast(0f)
                            val inW = usableW * curIn.coerceIn(0f, 1f)
                            val outW = usableW * curOut.coerceIn(0f, 1f)
                            if (inW > 0f) {
                                drawRect(color = posColor, topLeft = Offset.Zero, size = Size(inW, size.height))
                            }
                            if (outW > 0f) {
                                val outX = if (inW > 0f) inW + gap else 0f
                                drawRect(color = negColor, topLeft = Offset(outX, 0f), size = Size(outW, size.height))
                            }
                        }
                    }
            )
        }
        if (diff.borderStyle == GitDiffBorderStyle.HAIRLINE) {
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .graphicsLayer {
                        val hlDur = (durationMs * 0.8f).roundToInt().coerceAtLeast(1)
                        val t = if (instantMode || hasLoadedOnce) 1f else StandardCubic.transform((loadClock.value / hlDur.toFloat()).coerceIn(0f, 1f))
                        transformOrigin = TransformOrigin(0.5f, 0.5f)
                        scaleX = t
                    }
                    .background(Hairline16)
            )
        }
        if (diff.showNetDelta) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "net ${if (net >= 0L) "+" else "-"}${Formatters.rupiah(abs(net))}",
                color = Zinc500,
                fontSize = 8.5.sp,
                style = MonoTabular
            )
        }
    }
}

@Composable
private fun BranchesWidget(
    branches: BranchesWidgetConfig,
    loadMode: BranchesLoadMode,
    snapshot: LedgerSnapshot,
    transactions: List<Transaction>,
    vaultBalances: Map<String, Long>,
    isSimulation: Boolean,
    hasData: Boolean,
    durationMs: Int,
    reducedMotion: Boolean,
    replayTrigger: Int,
    simulationOverride: SimulationDataOverride?
) {
    val rows = remember(snapshot.vaults, transactions, vaultBalances, branches.maxBranches, isSimulation, hasData, simulationOverride) {
        if (!hasData) {
            listOf(BranchRowItem("main", "main", 0L, true))
        } else if (isSimulation) {
            val sim = simulationOverride?.branches ?: listOf(
                "Operasional" to 1_850_000L,
                "Tabungan" to 1_120_000L,
                "Konsumsi" to 450_000L
            )
            sim.map { BranchRowItem(it.first.lowercase(IdLocale), it.first, it.second, false) }
                .sortedByDescending { it.balance }
                .take(branches.maxBranches)
        } else {
            val activeVaults = snapshot.vaults.filter { !it.archived }
            if (activeVaults.isEmpty()) {
                listOf(BranchRowItem("main", "main", vaultBalances.values.sum(), true))
            } else {
                activeVaults.map { vault ->
                    BranchRowItem(vault.id, vault.name, vaultBalances[vault.id] ?: 0L, false)
                }.sortedByDescending { it.balance }.take(branches.maxBranches)
            }
        }
    }

    val rowHeight = 26.dp
    val totalHeight = rowHeight * rows.size
    val spineDurMs = (durationMs * 0.55f).roundToInt().coerceAtLeast(1)
    val totalDrawMs = max(spineDurMs, 200 + (rows.size * 2 - 1).coerceAtLeast(0) * 40 + 220)
    val instantMode = reducedMotion || loadMode == BranchesLoadMode.NONE
    val totalBalance = remember(rows) { rows.sumOf { abs(it.balance) }.coerceAtLeast(1L) }
    val showTree = branches.connectorStyle == BranchConnectorStyle.TREE
    val drawClock = remember { Animatable(if (instantMode) totalDrawMs.toFloat() else 0f) }

    val loadKey = "$hasData-$isSimulation-$loadMode-$replayTrigger-${branches.maxBranches}"
    LaunchedEffect(loadKey, reducedMotion) {
        if (instantMode) {
            drawClock.snapTo(totalDrawMs.toFloat())
            return@LaunchedEffect
        }
        drawClock.snapTo(0f)
        drawClock.animateTo(totalDrawMs.toFloat(), tween(durationMillis = totalDrawMs, easing = LinearEasing))
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = if (!hasData) "git branch -v" else "main · ${rows.size} kategori",
            color = Zinc500,
            fontSize = 8.5.sp,
            fontFamily = FontFamily.Monospace
        )
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(totalHeight)
        ) {
            if (showTree) {
                Box(
                    modifier = Modifier
                        .padding(start = 4.dp, top = 4.dp, bottom = 8.dp)
                        .width(1.dp)
                        .fillMaxHeight()
                        .graphicsLayer {
                            val t = if (instantMode) 1f else StandardCubic.transform((drawClock.value / spineDurMs.toFloat()).coerceIn(0f, 1f))
                            transformOrigin = TransformOrigin(0.5f, 0f)
                            scaleY = t
                        }
                        .background(SpineColor)
                )
            }
            rows.forEachIndexed { idx, row ->
                key(row.id) {
                    val targetY by animateDpAsState(
                        targetValue = rowHeight * idx,
                        animationSpec = if (reducedMotion) snap() else tween(durationMillis = 360, easing = StandardCubic),
                        label = "branchRowY_${row.id}"
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(rowHeight)
                            .offset { IntOffset(0, targetY.roundToPx()) },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        ) {
                            if (showTree) {
                                Box(
                                    modifier = Modifier
                                        .padding(start = 4.dp)
                                        .width(12.dp)
                                        .height(1.dp)
                                        .graphicsLayer {
                                            val delay = 120f + idx * 75f
                                            val t = if (instantMode) 1f else StandardCubic.transform(((drawClock.value - delay) / 240f).coerceIn(0f, 1f))
                                            transformOrigin = TransformOrigin(0f, 0.5f)
                                            scaleX = t
                                        }
                                        .background(SpineColor)
                                )
                                Spacer(Modifier.width(6.dp))
                            }
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (idx == 0) FgPrimary else PureOledBlack)
                                    .then(if (idx == 0) Modifier else Modifier.border(1.dp, Zinc400, CircleShape))
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = row.name,
                                color = Zinc200,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.graphicsLayer {
                                    val delay = 200f + (idx * 2) * 40f
                                    alpha = if (instantMode) 1f else StandardCubic.transform(((drawClock.value - delay) / 220f).coerceIn(0f, 1f))
                                }
                            )
                        }
                        val metricText = when (branches.sideMetric) {
                            BranchSideMetric.BALANCE -> if (row.isMain && !hasData) "Rp 0,00" else Formatters.rupiah(row.balance)
                            BranchSideMetric.PERCENTAGE -> if (!hasData) "0%" else "${((abs(row.balance).toDouble() / totalBalance.toDouble()) * 100.0).roundToInt()}%"
                            BranchSideMetric.COMMIT_COUNT -> {
                                val count = if (!hasData) 0 else if (isSimulation) (idx + 2) * 2 else transactions.count { it.vaultId == row.id || it.targetVaultId == row.id }
                                "$count commit"
                            }
                        }
                        Text(
                            text = metricText,
                            color = Zinc400,
                            fontSize = 10.sp,
                            style = MonoTabular,
                            maxLines = 1,
                            modifier = Modifier.graphicsLayer {
                                val delay = 200f + (idx * 2 + 1) * 40f
                                alpha = if (instantMode) 1f else StandardCubic.transform(((drawClock.value - delay) / 220f).coerceIn(0f, 1f))
                            }
                        )
                    }
                }
            }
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
            dailyDelta[(tx.dateEpochDay - startDay).toInt()] += delta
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

private fun resampleFloatArray(src: FloatArray, targetCount: Int): FloatArray {
    if (src.isEmpty()) return FloatArray(targetCount)
    if (src.size == targetCount) return src.copyOf()
    val out = FloatArray(targetCount)
    val lastIdx = src.lastIndex
    val denom = max(1, targetCount - 1).toFloat()
    for (i in 0 until targetCount) {
        val pos = (i / denom) * lastIdx
        val lo = pos.toInt().coerceIn(0, lastIdx)
        val hi = (lo + 1).coerceIn(0, lastIdx)
        out[i] = src[lo] + (src[hi] - src[lo]) * (pos - lo)
    }
    return out
}

private fun buildLiveHeatmapLevels(
    transactions: List<Transaction>,
    todayEpochDay: Long,
    metricSource: HeatmapMetricSource,
    totalCells: Int = 56
): IntArray {
    val startDay = todayEpochDay - (totalCells - 1).toLong()
    val totals = LongArray(totalCells)
    var maxVal = 1L
    for (i in transactions.indices) {
        val tx = transactions[i]
        if (tx.dateEpochDay in startDay..todayEpochDay) {
            val idx = (tx.dateEpochDay - startDay).toInt()
            val add = when (metricSource) {
                HeatmapMetricSource.COMMIT_COUNT -> 1L
                HeatmapMetricSource.INCOME -> if (tx.kind == TransactionKind.INCOME) tx.amount else 0L
                HeatmapMetricSource.EXPENSE -> if (tx.kind == TransactionKind.EXPENSE) tx.amount else 0L
                HeatmapMetricSource.NET_FLOW -> if (tx.kind == TransactionKind.TRANSFER) 0L else tx.amount
            }
            totals[idx] += add
            if (totals[idx] > maxVal) maxVal = totals[idx]
        }
    }
    return IntArray(56) { idx ->
        val raw = totals[idx]
        if (raw <= 0L) 0 else ((raw.toFloat() / maxVal.toFloat()) * 4f).roundToInt().coerceIn(1, 4)
    }
}
