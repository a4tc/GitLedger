package com.gitledger.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gitledger.app.domain.BranchConnectorStyle
import com.gitledger.app.domain.BranchSideMetric
import com.gitledger.app.domain.GitDiffBorderStyle
import com.gitledger.app.domain.GitDiffDisplayFormat
import com.gitledger.app.domain.GitDiffValueMode
import com.gitledger.app.domain.HeatmapIntensityStyle
import com.gitledger.app.domain.HeatmapMetricSource
import com.gitledger.app.domain.SparklineCurve
import com.gitledger.app.domain.SparklineLineDash
import com.gitledger.app.domain.SparklineNodeStyle
import com.gitledger.app.domain.SummaryWidgetConfig
import com.gitledger.app.domain.WidgetIdleMode
import com.gitledger.app.domain.SparklineLoadMode
import com.gitledger.app.domain.HeatmapUpdateMode
import com.gitledger.app.domain.HeatmapLoadMode
import com.gitledger.app.domain.GitDiffUpdateMode
import com.gitledger.app.domain.GitDiffLoadMode
import com.gitledger.app.domain.BranchesUpdateMode
import com.gitledger.app.domain.BranchesLoadMode
import com.gitledger.app.domain.SummaryWidgetConfigCodec
import com.gitledger.app.domain.SummaryWidgetPresets
import com.gitledger.app.domain.SummaryWidgetType
import com.gitledger.app.domain.TransactionKind
import com.gitledger.app.domain.WidgetColorMode
import com.gitledger.app.domain.WidgetEmptyStateMode
import com.gitledger.app.domain.WidgetLayoutMode
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlin.math.max
import kotlinx.coroutines.delay
import androidx.compose.runtime.LaunchedEffect

private enum class ConfigPanelTab(val label: String) {
    WIDGET("Widget"),
    SIZE("Ukuran"),
    STYLE("Gaya"),
    COLOR("Warna"),
    PRESET("Preset")
}

private val SparklineColorSwatches = listOf(
    "#f4f4f5" to "Putih",
    "#a1a1aa" to "Abu",
    "#4ade80" to "Hijau",
    "#f06a6a" to "Merah",
    "#e3b341" to "Amber"
)

@Composable
fun SummaryWidgetSettingsPanel(
    state: LedgerUiState,
    onBack: () -> Unit,
    onUpdateConfig: (SummaryWidgetConfig) -> Unit,
    onResetConfig: () -> Unit,
    onImportSpec: (String) -> Boolean,
    onNotify: (String) -> Unit
) {
    val p = LocalGitHubPalette.current
    val clipboard = LocalClipboardManager.current
    val config = state.summaryWidgetConfig
    val today = remember { LocalDate.now().toEpochDay() }
    var activeTab by remember { mutableStateOf(ConfigPanelTab.WIDGET) }
    var simulationMode by remember { mutableStateOf(true) }
    var replayTrigger by remember { mutableIntStateOf(0) }
    var autoLoop by remember { mutableStateOf(false) }
    var compareAllMode by remember { mutableStateOf(false) }
    var reducedMotionOverride by remember { mutableStateOf(false) }
    var simulationOverride by remember { mutableStateOf<SimulationDataOverride?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }

    LaunchedEffect(autoLoop, config.motion.durationMs, reducedMotionOverride, simulationMode) {
        if (!autoLoop || reducedMotionOverride || !simulationMode) return@LaunchedEffect
        val intervalMs = max(1200L, config.motion.durationMs.toLong() + 1100L)
        while (true) {
            delay(intervalMs)
            replayTrigger++
        }
    }

    val baseTxs = remember(state.snapshot.transactions, state.selectedVaultId) {
        if (state.selectedVaultId == null) {
            state.snapshot.transactions
        } else {
            state.snapshot.transactions.filter {
                it.vaultId == state.selectedVaultId || it.targetVaultId == state.selectedVaultId
            }
        }
    }
    val weeklyMetrics = remember(baseTxs, today) {
        val curStart = today - 6L
        val prevStart = today - 13L
        val prevEnd = today - 7L
        var curNet = 0L
        var prevNet = 0L
        var curCount = 0
        for (tx in baseTxs) {
            if (tx.dateEpochDay in curStart..today) {
                curCount++
                curNet += when (tx.kind) {
                    TransactionKind.INCOME -> tx.amount
                    TransactionKind.EXPENSE -> -tx.amount
                    TransactionKind.TRANSFER -> 0L
                }
            } else if (tx.dateEpochDay in prevStart..prevEnd) {
                prevNet += when (tx.kind) {
                    TransactionKind.INCOME -> tx.amount
                    TransactionKind.EXPENSE -> -tx.amount
                    TransactionKind.TRANSFER -> 0L
                }
            }
        }
        val pct = when {
            prevNet != 0L -> ((curNet - prevNet).toDouble() / abs(prevNet).toDouble()) * 100.0
            curNet > 0L -> 100.0
            curNet < 0L -> -100.0
            else -> 0.0
        }
        SummaryWeeklyMetrics(pct, curCount, curNet >= prevNet)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(p.bgCanvas)
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(3.dp))
                    .clickable(onClick = onBack)
                    .padding(vertical = 4.dp, horizontal = 2.dp)
            ) {
                Text(
                    text = "← ATUR",
                    color = p.textSecondary,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.8.sp
                )
            }
            Text(
                text = "TAMPILAN RINGKASAN",
                color = p.textPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.9.sp
            )
        }
        Spacer(Modifier.height(10.dp))
        HorizontalDivider(thickness = 0.75.dp, color = p.hairline)
        Spacer(Modifier.height(10.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(p.bgCanvas)
                .border(0.75.dp, p.border, RoundedCornerShape(3.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "PREVIEW · ${config.activeWidget.label.uppercase()}",
                    color = p.textDim,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.7.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    CompactSegmentChip(
                        label = "Data Asli",
                        selected = !simulationMode,
                        p = p,
                        onClick = { simulationMode = false }
                    )
                    CompactSegmentChip(
                        label = "Simulasi",
                        selected = simulationMode,
                        p = p,
                        onClick = { simulationMode = true }
                    )
                    CompactSegmentChip(
                        label = "Putar Ulang",
                        selected = false,
                        p = p,
                        onClick = { replayTrigger++ }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            if (compareAllMode) {
                SummaryWidgetCompareGrid(
                    config = config,
                    snapshot = state.snapshot,
                    transactions = baseTxs,
                    vaultBalances = state.vaultBalances,
                    todayEpochDay = today,
                    isSimulation = simulationMode,
                    replayTrigger = replayTrigger,
                    reducedMotion = reducedMotionOverride,
                    simulationOverride = simulationOverride
                )
            } else {
                SummaryWidgetSlot(
                    config = config,
                    snapshot = state.snapshot,
                    transactions = baseTxs,
                    vaultBalances = state.vaultBalances,
                    weeklyMetrics = weeklyMetrics,
                    todayEpochDay = today,
                    isSimulation = simulationMode,
                    replayTrigger = replayTrigger,
                    reducedMotionOverride = if (reducedMotionOverride) true else null,
                    simulationOverride = simulationOverride
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                CompactSegmentChip(
                    label = "Acak Data",
                    selected = false,
                    p = p,
                    onClick = {
                        simulationMode = true
                        val rng = Random(System.nanoTime())
                        simulationOverride = SimulationDataOverride(
                            sparkPoints = List(config.sparkline.pointsCount) { (rng.nextInt(800, 4600) / 10) * 10 },
                            heatmapLevels = IntArray(56) { rng.nextInt(0, 5) },
                            inflow = rng.nextLong(240, 660) * 10_000L,
                            outflow = rng.nextLong(80, 340) * 10_000L,
                            branches = listOf(
                                "Operasional" to rng.nextLong(30, 270) * 10_000L,
                                "Tabungan" to rng.nextLong(30, 270) * 10_000L,
                                "Konsumsi" to rng.nextLong(30, 270) * 10_000L
                            )
                        )
                    }
                )
                CompactSegmentChip(
                    label = if (autoLoop) "Loop: On" else "Loop: Off",
                    selected = autoLoop,
                    p = p,
                    onClick = { autoLoop = !autoLoop }
                )
                CompactSegmentChip(
                    label = if (compareAllMode) "Tunggal" else "Bandingkan 4×",
                    selected = compareAllMode,
                    p = p,
                    onClick = { compareAllMode = !compareAllMode }
                )
                CompactSegmentChip(
                    label = "Reduced",
                    selected = reducedMotionOverride,
                    p = p,
                    onClick = { reducedMotionOverride = !reducedMotionOverride }
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ConfigPanelTab.entries.forEach { tab ->
                val selected = tab == activeTab
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (selected) p.focus else p.bgCanvas)
                        .border(0.75.dp, if (selected) p.focus else p.hairline, RoundedCornerShape(3.dp))
                        .clickable { activeTab = tab }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = tab.label,
                        color = if (selected) p.bgCanvas else p.textSecondary,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        HorizontalDivider(thickness = 0.75.dp, color = p.hairline)

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { Spacer(Modifier.height(2.dp)) }

            item {
                when (activeTab) {
                    ConfigPanelTab.WIDGET -> WidgetTabSection(config, p, onUpdateConfig)
                    ConfigPanelTab.SIZE -> SizeTabSection(config, p, onUpdateConfig)
                    ConfigPanelTab.STYLE -> StyleTabSection(config, p, onUpdateConfig)
                    ConfigPanelTab.COLOR -> ColorTabSection(config, p, onUpdateConfig)
                    ConfigPanelTab.PRESET -> PresetTabSection(
                        config = config,
                        p = p,
                        onApplyPreset = {
                            onUpdateConfig(it)
                            onNotify("Preset diterapkan")
                        },
                        onReset = {
                            onResetConfig()
                            onNotify("Dikembalikan ke OLED Default")
                        },
                        onCopySpec = {
                            val json = SummaryWidgetConfigCodec.encodeActiveSpec(config)
                            clipboard.setText(AnnotatedString(json))
                            onNotify("Spec JSON disalin")
                        },
                        onOpenImport = { showImportDialog = true }
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showImportDialog) {
        ImportWidgetSpecDialog(
            onDismiss = { showImportDialog = false },
            onImport = { raw ->
                val ok = onImportSpec(raw)
                if (ok) showImportDialog = false
            }
        )
    }
}

@Composable
private fun WidgetTabSection(
    config: SummaryWidgetConfig,
    p: GitHubPalette,
    onUpdate: (SummaryWidgetConfig) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ControlGroupLabel("JENIS WIDGET", p)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SummaryWidgetType.entries.forEach { type ->
                CompactSegmentChip(
                    label = type.label,
                    selected = config.activeWidget == type,
                    p = p,
                    onClick = { onUpdate(config.copy(activeWidget = type)) }
                )
            }
        }

        ControlGroupLabel("MODE LAYOUT", p)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            WidgetLayoutMode.entries.forEach { mode ->
                CompactSegmentChip(
                    label = mode.label,
                    selected = config.layoutMode == mode,
                    p = p,
                    onClick = { onUpdate(config.copy(layoutMode = mode)) }
                )
            }
        }

        ControlGroupLabel("EMPTY STATE (0 COMMIT)", p)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            WidgetEmptyStateMode.entries.forEach { mode ->
                CompactSegmentChip(
                    label = mode.label,
                    selected = config.emptyStateMode == mode,
                    p = p,
                    onClick = { onUpdate(config.copy(emptyStateMode = mode)) }
                )
            }
        }

        when (config.activeWidget) {
            SummaryWidgetType.SPARKLINE -> {
                ControlGroupLabel("JUMLAH TITIK", p)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(5, 7, 10, 14).forEach { count ->
                        CompactSegmentChip(
                            label = "$count",
                            selected = config.sparkline.pointsCount == count,
                            p = p,
                            onClick = { onUpdate(config.copy(sparkline = config.sparkline.copy(pointsCount = count))) }
                        )
                    }
                }
            }
            SummaryWidgetType.HEATMAP -> {
                ControlGroupLabel("SUMBER METRIK", p)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HeatmapMetricSource.entries.forEach { src ->
                        CompactSegmentChip(
                            label = src.label,
                            selected = config.heatmap.metricSource == src,
                            p = p,
                            onClick = { onUpdate(config.copy(heatmap = config.heatmap.copy(metricSource = src))) }
                        )
                    }
                }
                ControlGroupLabel("RENTANG MINGGU", p)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(4, 8, 12).forEach { weeks ->
                        CompactSegmentChip(
                            label = "${weeks}m",
                            selected = config.heatmap.weeksCount == weeks,
                            p = p,
                            onClick = { onUpdate(config.copy(heatmap = config.heatmap.copy(weeksCount = weeks))) }
                        )
                    }
                }
            }
            SummaryWidgetType.GIT_DIFF -> {
                ControlGroupLabel("FORMAT NILAI", p)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GitDiffValueMode.entries.forEach { vm ->
                        CompactSegmentChip(
                            label = vm.label,
                            selected = config.gitDiff.valueMode == vm,
                            p = p,
                            onClick = { onUpdate(config.copy(gitDiff = config.gitDiff.copy(valueMode = vm))) }
                        )
                    }
                }
            }
            SummaryWidgetType.BRANCHES -> {
                ControlGroupLabel("METRIK SAMPING", p)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BranchSideMetric.entries.forEach { metric ->
                        CompactSegmentChip(
                            label = metric.label,
                            selected = config.branches.sideMetric == metric,
                            p = p,
                            onClick = { onUpdate(config.copy(branches = config.branches.copy(sideMetric = metric))) }
                        )
                    }
                }
                ControlGroupLabel("MAKSIMAL BRANCH", p)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(2, 3, 4).forEach { count ->
                        CompactSegmentChip(
                            label = "$count",
                            selected = config.branches.maxBranches == count,
                            p = p,
                            onClick = { onUpdate(config.copy(branches = config.branches.copy(maxBranches = count))) }
                        )
                    }
                }
            }
            SummaryWidgetType.EMPTY -> {
                Text(
                    text = "Slot tengah dibiarkan bersih tanpa elemen tambahan.",
                    color = p.textMuted,
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
private fun SizeTabSection(
    config: SummaryWidgetConfig,
    p: GitHubPalette,
    onUpdate: (SummaryWidgetConfig) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CompactSlider(
                label = "Hero min",
                valueText = "${config.heroMinHeight}dp",
                value = config.heroMinHeight.toFloat(),
                range = 110f..245f,
                p = p,
                modifier = Modifier.weight(1f),
                onValueChange = { onUpdate(config.copy(heroMinHeight = it.roundToInt())) }
            )
            when (config.activeWidget) {
                SummaryWidgetType.SPARKLINE -> CompactSlider(
                    label = "Lebar",
                    valueText = "${config.sparkline.widthPct}%",
                    value = config.sparkline.widthPct.toFloat(),
                    range = 55f..100f,
                    p = p,
                    modifier = Modifier.weight(1f),
                    onValueChange = {
                        onUpdate(config.copy(sparkline = config.sparkline.copy(widthPct = it.roundToInt())))
                    }
                )
                SummaryWidgetType.HEATMAP -> CompactSlider(
                    label = "Sel",
                    valueText = "${config.heatmap.cellSize}dp",
                    value = config.heatmap.cellSize.toFloat(),
                    range = 6f..16f,
                    p = p,
                    modifier = Modifier.weight(1f),
                    onValueChange = {
                        onUpdate(config.copy(heatmap = config.heatmap.copy(cellSize = it.roundToInt())))
                    }
                )
                else -> Spacer(Modifier.weight(1f))
            }
        }

        when (config.activeWidget) {
            SummaryWidgetType.SPARKLINE -> {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CompactSlider(
                        label = "Tinggi",
                        valueText = "${config.sparkline.height}dp",
                        value = config.sparkline.height.toFloat(),
                        range = 36f..140f,
                        p = p,
                        modifier = Modifier.weight(1f),
                        onValueChange = {
                            onUpdate(config.copy(sparkline = config.sparkline.copy(height = it.roundToInt())))
                        }
                    )
                    CompactSlider(
                        label = "Stroke",
                        valueText = formatCompactFloat(config.sparkline.strokeWidth),
                        value = config.sparkline.strokeWidth,
                        range = 0.8f..4.0f,
                        p = p,
                        modifier = Modifier.weight(1f),
                        onValueChange = {
                            val snapped = (it * 10f).roundToInt() / 10f
                            onUpdate(config.copy(sparkline = config.sparkline.copy(strokeWidth = snapped)))
                        }
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CompactSlider(
                        label = "Node",
                        valueText = formatCompactFloat(config.sparkline.nodeRadius),
                        value = config.sparkline.nodeRadius,
                        range = 0f..6f,
                        p = p,
                        modifier = Modifier.weight(1f),
                        onValueChange = {
                            val snapped = (it * 10f).roundToInt() / 10f
                            onUpdate(config.copy(sparkline = config.sparkline.copy(nodeRadius = snapped)))
                        }
                    )
                    CompactSlider(
                        label = "Area",
                        valueText = "${config.sparkline.areaOpacity}%",
                        value = config.sparkline.areaOpacity.toFloat(),
                        range = 0f..100f,
                        p = p,
                        modifier = Modifier.weight(1f),
                        onValueChange = {
                            onUpdate(config.copy(sparkline = config.sparkline.copy(areaOpacity = it.roundToInt())))
                        }
                    )
                }
            }
            SummaryWidgetType.HEATMAP -> {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CompactSlider(
                        label = "Jarak sel",
                        valueText = "${config.heatmap.cellGap}dp",
                        value = config.heatmap.cellGap.toFloat(),
                        range = 1f..6f,
                        p = p,
                        modifier = Modifier.weight(1f),
                        onValueChange = {
                            onUpdate(config.copy(heatmap = config.heatmap.copy(cellGap = it.roundToInt())))
                        }
                    )
                    CompactSlider(
                        label = "Radius",
                        valueText = "${config.heatmap.cellCornerRadius}dp",
                        value = config.heatmap.cellCornerRadius.toFloat(),
                        range = 0f..4f,
                        p = p,
                        modifier = Modifier.weight(1f),
                        onValueChange = {
                            onUpdate(config.copy(heatmap = config.heatmap.copy(cellCornerRadius = it.roundToInt())))
                        }
                    )
                }
            }
            else -> {
                Text(
                    text = "Atur tinggi minimum area tengah lewat slider Hero min.",
                    color = p.textMuted,
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
private fun StyleTabSection(
    config: SummaryWidgetConfig,
    p: GitHubPalette,
    onUpdate: (SummaryWidgetConfig) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when (config.activeWidget) {
            SummaryWidgetType.SPARKLINE -> {
                ControlGroupLabel("KURVA", p)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SparklineCurve.entries.forEach { curve ->
                        CompactSegmentChip(
                            label = curve.label,
                            selected = config.sparkline.curve == curve,
                            p = p,
                            onClick = { onUpdate(config.copy(sparkline = config.sparkline.copy(curve = curve))) }
                        )
                    }
                }
                ControlGroupLabel("GARIS & NODE", p)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SparklineLineDash.entries.forEach { dash ->
                        CompactSegmentChip(
                            label = dash.label,
                            selected = config.sparkline.lineDash == dash,
                            p = p,
                            onClick = { onUpdate(config.copy(sparkline = config.sparkline.copy(lineDash = dash))) }
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    SparklineNodeStyle.entries.forEach { ns ->
                        CompactSegmentChip(
                            label = ns.label,
                            selected = config.sparkline.nodeStyle == ns,
                            p = p,
                            onClick = { onUpdate(config.copy(sparkline = config.sparkline.copy(nodeStyle = ns))) }
                        )
                    }
                }
                ControlGroupLabel("ELEMEN", p)
                TwoColumnToggleRow(
                    leftLabel = "Head ring",
                    leftValue = config.sparkline.headRing,
                    onLeftToggle = { onUpdate(config.copy(sparkline = config.sparkline.copy(headRing = !config.sparkline.headRing))) },
                    rightLabel = "Grid",
                    rightValue = config.sparkline.showGrid,
                    onRightToggle = { onUpdate(config.copy(sparkline = config.sparkline.copy(showGrid = !config.sparkline.showGrid))) },
                    p = p
                )
                TwoColumnToggleRow(
                    leftLabel = "Stems",
                    leftValue = config.sparkline.showStems,
                    onLeftToggle = { onUpdate(config.copy(sparkline = config.sparkline.copy(showStems = !config.sparkline.showStems))) },
                    rightLabel = "Label",
                    rightValue = config.sparkline.showLabels,
                    onRightToggle = { onUpdate(config.copy(sparkline = config.sparkline.copy(showLabels = !config.sparkline.showLabels))) },
                    p = p
                )
                CompactToggleChip(
                    label = "Teks kosong (0 commit)",
                    checked = config.sparkline.showEmptyText,
                    p = p,
                    onClick = { onUpdate(config.copy(sparkline = config.sparkline.copy(showEmptyText = !config.sparkline.showEmptyText))) }
                )
            }
            SummaryWidgetType.HEATMAP -> {
                CompactToggleChip(
                    label = "Label hari & tanggal",
                    checked = config.heatmap.showLabels,
                    p = p,
                    onClick = { onUpdate(config.copy(heatmap = config.heatmap.copy(showLabels = !config.heatmap.showLabels))) }
                )
            }
            SummaryWidgetType.GIT_DIFF -> {
                ControlGroupLabel("FORMAT", p)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GitDiffDisplayFormat.entries.forEach { fmt ->
                        CompactSegmentChip(
                            label = fmt.label,
                            selected = config.gitDiff.displayFormat == fmt,
                            p = p,
                            onClick = { onUpdate(config.copy(gitDiff = config.gitDiff.copy(displayFormat = fmt))) }
                        )
                    }
                }
                ControlGroupLabel("BORDER", p)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GitDiffBorderStyle.entries.forEach { bs ->
                        CompactSegmentChip(
                            label = bs.label,
                            selected = config.gitDiff.borderStyle == bs,
                            p = p,
                            onClick = { onUpdate(config.copy(gitDiff = config.gitDiff.copy(borderStyle = bs))) }
                        )
                    }
                }
                TwoColumnToggleRow(
                    leftLabel = "Prefix +/-",
                    leftValue = config.gitDiff.showPrefixSymbols,
                    onLeftToggle = {
                        onUpdate(config.copy(gitDiff = config.gitDiff.copy(showPrefixSymbols = !config.gitDiff.showPrefixSymbols)))
                    },
                    rightLabel = "Net delta",
                    rightValue = config.gitDiff.showNetDelta,
                    onRightToggle = {
                        onUpdate(config.copy(gitDiff = config.gitDiff.copy(showNetDelta = !config.gitDiff.showNetDelta)))
                    },
                    p = p
                )
            }
            SummaryWidgetType.BRANCHES -> {
                ControlGroupLabel("KONEKTOR", p)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BranchConnectorStyle.entries.forEach { cs ->
                        CompactSegmentChip(
                            label = cs.label,
                            selected = config.branches.connectorStyle == cs,
                            p = p,
                            onClick = { onUpdate(config.copy(branches = config.branches.copy(connectorStyle = cs))) }
                        )
                    }
                }
                CompactToggleChip(
                    label = "Tampilkan sub-dompet/vault",
                    checked = config.branches.includeSubCategories,
                    p = p,
                    onClick = {
                        onUpdate(config.copy(branches = config.branches.copy(includeSubCategories = !config.branches.includeSubCategories)))
                    }
                )
            }
            SummaryWidgetType.EMPTY -> {
                Text(
                    text = "Tidak ada opsi gaya untuk mode kosong.",
                    color = p.textMuted,
                    fontSize = 11.sp
                )
            }
        }
        HorizontalDivider(thickness = 0.75.dp, color = p.hairline)
        MotionControlsSection(config = config, p = p, onUpdate = onUpdate)
    }
}

@Composable
private fun MotionControlsSection(
    config: SummaryWidgetConfig,
    p: GitHubPalette,
    onUpdate: (SummaryWidgetConfig) -> Unit
) {
    val motion = config.motion
    ControlGroupLabel("ANIMASI & MOTION", p)
    when (config.activeWidget) {
        SummaryWidgetType.SPARKLINE -> {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SparklineLoadMode.entries.forEach { mode ->
                    CompactSegmentChip(
                        label = mode.label,
                        selected = motion.loadMode == mode,
                        p = p,
                        onClick = { onUpdate(config.copy(motion = motion.copy(loadMode = mode))) }
                    )
                }
            }
            ControlGroupLabel("UPDATE & IDLE", p)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CompactSegmentChip(
                    label = "Spring",
                    selected = motion.updateMode == SparklineLoadMode.SPRING_MORPH,
                    p = p,
                    onClick = { onUpdate(config.copy(motion = motion.copy(updateMode = SparklineLoadMode.SPRING_MORPH))) }
                )
                CompactSegmentChip(
                    label = "Draw",
                    selected = motion.updateMode == SparklineLoadMode.COMMIT_DRAW,
                    p = p,
                    onClick = { onUpdate(config.copy(motion = motion.copy(updateMode = SparklineLoadMode.COMMIT_DRAW))) }
                )
                Spacer(Modifier.width(4.dp))
                WidgetIdleMode.entries.forEach { idle ->
                    CompactSegmentChip(
                        label = idle.label,
                        selected = motion.idleMode == idle,
                        p = p,
                        onClick = { onUpdate(config.copy(motion = motion.copy(idleMode = idle))) }
                    )
                }
            }
        }
        SummaryWidgetType.HEATMAP -> {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HeatmapLoadMode.entries.forEach { mode ->
                        CompactSegmentChip(
                            label = mode.label,
                            selected = motion.heatmapLoadMode == mode,
                            p = p,
                            onClick = { onUpdate(config.copy(motion = motion.copy(heatmapLoadMode = mode))) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HeatmapUpdateMode.entries.forEach { mode ->
                        CompactSegmentChip(
                            label = mode.label,
                            selected = motion.heatmapUpdateMode == mode,
                            p = p,
                            onClick = { onUpdate(config.copy(motion = motion.copy(heatmapUpdateMode = mode))) }
                        )
                    }
                }
            }
        }
        SummaryWidgetType.GIT_DIFF -> {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                GitDiffLoadMode.entries.forEach { mode ->
                    CompactSegmentChip(
                        label = mode.label,
                        selected = motion.gitDiffLoadMode == mode,
                        p = p,
                        onClick = { onUpdate(config.copy(motion = motion.copy(gitDiffLoadMode = mode))) }
                    )
                }
                Spacer(Modifier.width(4.dp))
                GitDiffUpdateMode.entries.forEach { mode ->
                    CompactSegmentChip(
                        label = mode.label,
                        selected = motion.gitDiffUpdateMode == mode,
                        p = p,
                        onClick = { onUpdate(config.copy(motion = motion.copy(gitDiffUpdateMode = mode))) }
                    )
                }
            }
        }
        SummaryWidgetType.BRANCHES -> {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BranchesLoadMode.entries.forEach { mode ->
                    CompactSegmentChip(
                        label = mode.label,
                        selected = motion.branchesLoadMode == mode,
                        p = p,
                        onClick = { onUpdate(config.copy(motion = motion.copy(branchesLoadMode = mode))) }
                    )
                }
                Spacer(Modifier.width(4.dp))
                BranchesUpdateMode.entries.forEach { mode ->
                    CompactSegmentChip(
                        label = mode.label,
                        selected = motion.branchesUpdateMode == mode,
                        p = p,
                        onClick = { onUpdate(config.copy(motion = motion.copy(branchesUpdateMode = mode))) }
                    )
                }
            }
        }
        SummaryWidgetType.EMPTY -> Unit
    }
    CompactSlider(
        label = "Durasi",
        valueText = "${motion.durationMs}ms",
        value = motion.durationMs.toFloat(),
        range = 250f..900f,
        onValueChange = { onUpdate(config.copy(motion = motion.copy(durationMs = it.roundToInt()))) },
        p = p,
        modifier = Modifier.fillMaxWidth()
    )
    TwoColumnToggleRow(
        leftLabel = "Counter roll",
        leftValue = motion.counterRoll,
        onLeftToggle = { onUpdate(config.copy(motion = motion.copy(counterRoll = !motion.counterRoll))) },
        rightLabel = "Calendar glide",
        rightValue = motion.calendarGlide,
        onRightToggle = { onUpdate(config.copy(motion = motion.copy(calendarGlide = !motion.calendarGlide))) },
        p = p
    )
    CompactToggleChip(
        label = "Flash insert transaksi baru",
        checked = motion.insertFlash,
        p = p,
        onClick = { onUpdate(config.copy(motion = motion.copy(insertFlash = !motion.insertFlash))) }
    )
}

@Composable
private fun ColorTabSection(
    config: SummaryWidgetConfig,
    p: GitHubPalette,
    onUpdate: (SummaryWidgetConfig) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ControlGroupLabel("MODE WARNA", p)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            WidgetColorMode.entries.forEach { mode ->
                CompactSegmentChip(
                    label = mode.label,
                    selected = config.colorMode == mode,
                    p = p,
                    onClick = { onUpdate(config.copy(colorMode = mode)) }
                )
            }
        }

        if (config.activeWidget == SummaryWidgetType.SPARKLINE) {
            ControlGroupLabel("WARNA GARIS SPARKLINE", p)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SparklineColorSwatches.forEach { (hex, label) ->
                    val selected = config.sparkline.colorHex.equals(hex, ignoreCase = true)
                    val swatchColor = parseSwatchColor(hex)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .border(0.75.dp, if (selected) p.focus else p.hairline, RoundedCornerShape(3.dp))
                            .clickable { onUpdate(config.copy(sparkline = config.sparkline.copy(colorHex = hex))) }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(swatchColor)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = label,
                            color = if (selected) p.textPrimary else p.textMuted,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }

        if (config.activeWidget == SummaryWidgetType.HEATMAP) {
            ControlGroupLabel("INTENSITAS HEATMAP", p)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                HeatmapIntensityStyle.entries.forEach { style ->
                    CompactSegmentChip(
                        label = style.label,
                        selected = config.heatmap.intensityStyle == style,
                        p = p,
                        onClick = { onUpdate(config.copy(heatmap = config.heatmap.copy(intensityStyle = style))) }
                    )
                }
            }
        }
    }
}

@Composable
private fun PresetTabSection(
    config: SummaryWidgetConfig,
    p: GitHubPalette,
    onApplyPreset: (SummaryWidgetConfig) -> Unit,
    onReset: () -> Unit,
    onCopySpec: () -> Unit,
    onOpenImport: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ControlGroupLabel("PRESET CEPAT", p)
        SummaryWidgetPresets.ALL.forEach { preset ->
            val isMatch = preset.config.activeWidget == config.activeWidget &&
                preset.config.layoutMode == config.layoutMode &&
                preset.config.heroMinHeight == config.heroMinHeight &&
                preset.config.colorMode == config.colorMode
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(3.dp))
                    .border(0.75.dp, if (isMatch) p.focus else p.hairline, RoundedCornerShape(3.dp))
                    .clickable { onApplyPreset(preset.config) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = preset.name,
                        color = p.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = preset.description,
                        color = p.textMuted,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = if (isMatch) "aktif" else "pakai",
                    color = if (isMatch) p.textPrimary else p.textDim,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        HorizontalDivider(thickness = 0.75.dp, color = p.hairline)
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CompactActionChip(
                label = "Salin Spec",
                modifier = Modifier.weight(1f),
                p = p,
                onClick = onCopySpec
            )
            CompactActionChip(
                label = "Impor Spec",
                modifier = Modifier.weight(1f),
                p = p,
                onClick = onOpenImport
            )
            CompactActionChip(
                label = "Reset Default",
                modifier = Modifier.weight(1f),
                p = p,
                onClick = onReset
            )
        }
    }
}

@Composable
private fun ImportWidgetSpecDialog(
    onDismiss: () -> Unit,
    onImport: (String) -> Unit
) {
    val p = LocalGitHubPalette.current
    var draft by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.glassElevated,
        titleContentColor = p.textPrimary,
        textContentColor = p.textMuted,
        shape = RoundedCornerShape(6.dp),
        title = { Text("Impor Spec JSON", fontSize = 14.sp, fontWeight = FontWeight.Medium) },
        text = {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text("{\"component\": \"GitLedgerSparkline\", ...}", fontSize = 11.sp, fontFamily = FontFamily.Monospace) },
                modifier = Modifier.fillMaxWidth().height(150.dp),
                textStyle = androidx.compose.ui.text.TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = p.textPrimary
                )
            )
        },
        confirmButton = {
            TextButton(onClick = { onImport(draft) }) {
                Text("Terapkan", color = p.textPrimary, fontFamily = FontFamily.Monospace)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = p.textMuted, fontFamily = FontFamily.Monospace)
            }
        }
    )
}

@Composable
private fun ControlGroupLabel(text: String, p: GitHubPalette) {
    Text(
        text = text,
        color = p.textDim,
        fontSize = 9.sp,
        fontFamily = FontFamily.Monospace,
        letterSpacing = 0.8.sp
    )
}

@Composable
private fun CompactSegmentChip(
    label: String,
    selected: Boolean,
    p: GitHubPalette,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(3.dp))
            .background(if (selected) p.focus else p.bgCanvas)
            .border(0.75.dp, if (selected) p.focus else p.hairline, RoundedCornerShape(3.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp)
    ) {
        Text(
            text = label,
            color = if (selected) p.bgCanvas else p.textSecondary,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            maxLines = 1
        )
    }
}

@Composable
private fun CompactToggleChip(
    label: String,
    checked: Boolean,
    p: GitHubPalette,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(3.dp))
            .border(0.75.dp, if (checked) p.textSecondary else p.hairline, RoundedCornerShape(3.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = if (checked) p.textPrimary else p.textMuted,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = 6.dp)
        )
        Text(
            text = if (checked) "ON" else "OFF",
            color = if (checked) p.textPrimary else p.textDim,
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun TwoColumnToggleRow(
    leftLabel: String,
    leftValue: Boolean,
    onLeftToggle: () -> Unit,
    rightLabel: String,
    rightValue: Boolean,
    onRightToggle: () -> Unit,
    p: GitHubPalette
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CompactToggleChip(leftLabel, leftValue, p, Modifier.weight(1f), onLeftToggle)
        CompactToggleChip(rightLabel, rightValue, p, Modifier.weight(1f), onRightToggle)
    }
}

@Composable
private fun CompactSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    p: GitHubPalette,
    modifier: Modifier = Modifier,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, color = p.textMuted, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
            Text(valueText, color = p.textPrimary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = p.focus,
                activeTrackColor = p.focus,
                inactiveTrackColor = p.hairline
            ),
            modifier = Modifier.height(28.dp)
        )
    }
}

@Composable
private fun CompactActionChip(
    label: String,
    modifier: Modifier = Modifier,
    p: GitHubPalette,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(3.dp))
            .border(0.75.dp, p.border, RoundedCornerShape(3.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = p.textPrimary,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun formatCompactFloat(value: Float): String {
    val scaled = (value * 10f).roundToInt()
    val whole = scaled / 10
    val frac = abs(scaled % 10)
    return "$whole.$frac"
}

private fun parseSwatchColor(hex: String): Color {
    return try {
        val cleaned = hex.trim().removePrefix("#")
        Color((0xFF000000L or cleaned.toLong(16)).toInt())
    } catch (_: Exception) {
        Color(0xFFF4F4F5)
    }
}
