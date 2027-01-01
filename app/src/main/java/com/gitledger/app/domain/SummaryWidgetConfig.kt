package com.gitledger.app.domain

import kotlin.math.roundToInt

enum class SummaryWidgetType(val wireValue: String, val label: String) {
    SPARKLINE("sparkline", "Sparkline"),
    HEATMAP("heatmap", "Heatmap"),
    GIT_DIFF("gitDiff", "Git Diff"),
    BRANCHES("branches", "Branch"),
    EMPTY("empty", "Kosong");

    companion object {
        fun fromWire(value: String?): SummaryWidgetType =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) || it.name.equals(value, ignoreCase = true) }
                ?: SPARKLINE
    }
}

enum class WidgetLayoutMode(val wireValue: String, val label: String) {
    SPLIT("split", "Split"),
    FULL("full", "Full");

    companion object {
        fun fromWire(value: String?): WidgetLayoutMode =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) || it.name.equals(value, ignoreCase = true) }
                ?: SPLIT
    }
}

enum class WidgetColorMode(val wireValue: String, val label: String) {
    WHITE("white", "Monokrom"),
    GIT_ACCENT("gitAccent", "Aksen Git");

    companion object {
        fun fromWire(value: String?): WidgetColorMode =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) || it.name.equals(value, ignoreCase = true) }
                ?: WHITE
    }
}

enum class WidgetEmptyStateMode(val wireValue: String, val label: String) {
    SUBTLE("subtle", "Halus"),
    HIDDEN("hidden", "Sembunyi");

    companion object {
        fun fromWire(value: String?): WidgetEmptyStateMode =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) || it.name.equals(value, ignoreCase = true) }
                ?: SUBTLE
    }
}

enum class SparklineCurve(val wireValue: String, val label: String) {
    LINEAR("linear", "Linear"),
    SMOOTH("smooth", "Halus"),
    STEP("step", "Step");

    companion object {
        fun fromWire(value: String?): SparklineCurve =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) || it.name.equals(value, ignoreCase = true) }
                ?: LINEAR
    }
}

enum class SparklineLineDash(val wireValue: String, val label: String) {
    SOLID("solid", "Solid"),
    DASHED("dashed", "Putus");

    companion object {
        fun fromWire(value: String?): SparklineLineDash =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) || it.name.equals(value, ignoreCase = true) }
                ?: SOLID
    }
}

enum class SparklineNodeStyle(val wireValue: String, val label: String) {
    HOLLOW("hollow", "Hollow"),
    SOLID("solid", "Solid");

    companion object {
        fun fromWire(value: String?): SparklineNodeStyle =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) || it.name.equals(value, ignoreCase = true) }
                ?: HOLLOW
    }
}

enum class HeatmapMetricSource(val wireValue: String, val label: String) {
    COMMIT_COUNT("commitCount", "Commit"),
    NET_FLOW("netFlow", "Net Flow"),
    INCOME("income", "Masuk"),
    EXPENSE("expense", "Keluar");

    companion object {
        fun fromWire(value: String?): HeatmapMetricSource =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) || it.name.equals(value, ignoreCase = true) }
                ?: COMMIT_COUNT
    }
}

enum class HeatmapIntensityStyle(val wireValue: String, val label: String) {
    MONOCHROME("monochrome", "Monokrom"),
    GIT_GREEN("gitGreen", "Hijau Git");

    companion object {
        fun fromWire(value: String?): HeatmapIntensityStyle =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) || it.name.equals(value, ignoreCase = true) }
                ?: MONOCHROME
    }
}

enum class GitDiffDisplayFormat(val wireValue: String, val label: String) {
    COMPACT("compact", "Ringkas"),
    PROPORTIONAL_BAR("proportionalBar", "Bar");

    companion object {
        fun fromWire(value: String?): GitDiffDisplayFormat =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) || it.name.equals(value, ignoreCase = true) }
                ?: COMPACT
    }
}

enum class GitDiffValueMode(val wireValue: String, val label: String) {
    NOMINAL("nominal", "Nominal"),
    PERCENTAGE("percentage", "Persen");

    companion object {
        fun fromWire(value: String?): GitDiffValueMode =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) || it.name.equals(value, ignoreCase = true) }
                ?: NOMINAL
    }
}

enum class GitDiffBorderStyle(val wireValue: String, val label: String) {
    HAIRLINE("hairline", "Hairline"),
    NONE("none", "Tanpa");

    companion object {
        fun fromWire(value: String?): GitDiffBorderStyle =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) || it.name.equals(value, ignoreCase = true) }
                ?: HAIRLINE
    }
}

enum class BranchConnectorStyle(val wireValue: String, val label: String) {
    TREE("tree", "Pohon"),
    FLAT("flat", "Datar");

    companion object {
        fun fromWire(value: String?): BranchConnectorStyle =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) || it.name.equals(value, ignoreCase = true) }
                ?: TREE
    }
}

enum class BranchSideMetric(val wireValue: String, val label: String) {
    BALANCE("balance", "Saldo"),
    PERCENTAGE("percentage", "Persen"),
    COMMIT_COUNT("commitCount", "Commit");

    companion object {
        fun fromWire(value: String?): BranchSideMetric =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) || it.name.equals(value, ignoreCase = true) }
                ?: BALANCE
    }
}

data class SparklineMotionConfig(
    val loadMode: SparklineLoadMode = SparklineLoadMode.COMMIT_DRAW,
    val updateMode: SparklineLoadMode = SparklineLoadMode.SPRING_MORPH,
    val idleMode: WidgetIdleMode = WidgetIdleMode.NONE,
    val durationMs: Int = 480,
    val staggerSegmentMs: Int = 48,
    val pulseCycleMs: Int = 720,
    val nodeFadeDelayRatio: Float = 0.65f
) {
    fun sanitized(): SparklineMotionConfig = copy(
        durationMs = durationMs.coerceIn(250, 900),
        staggerSegmentMs = staggerSegmentMs.coerceIn(0, 200),
        pulseCycleMs = pulseCycleMs.coerceIn(400, 6000),
        nodeFadeDelayRatio = nodeFadeDelayRatio.coerceIn(0f, 0.95f)
    )
}

data class HeatmapMotionConfig(
    val loadMode: HeatmapLoadMode = HeatmapLoadMode.DIAGONAL_WAVE,
    val updateMode: HeatmapUpdateMode = HeatmapUpdateMode.INTENSITY_CROSSFADE,
    val cellStaggerMs: Int = 12,
    val loadFadeMs: Int = 260,
    val crossfadeMs: Int = 300,
    val scaleEffect: Boolean = false
) {
    fun sanitized(): HeatmapMotionConfig = copy(
        cellStaggerMs = cellStaggerMs.coerceIn(0, 80),
        loadFadeMs = loadFadeMs.coerceIn(80, 1000),
        crossfadeMs = crossfadeMs.coerceIn(80, 1000)
    )
}

data class GitDiffMotionConfig(
    val loadMode: GitDiffLoadMode = GitDiffLoadMode.EXPAND_BASELINE,
    val updateMode: GitDiffUpdateMode = GitDiffUpdateMode.SPLIT_SLIDE_MORPH,
    val loadDurationMs: Int = 480,
    val updateDurationMs: Int = 420,
    val origin: String = "center"
) {
    fun sanitized(): GitDiffMotionConfig = copy(
        loadDurationMs = loadDurationMs.coerceIn(120, 1200),
        updateDurationMs = updateDurationMs.coerceIn(120, 1200),
        origin = if (origin == "start" || origin == "center") origin else "center"
    )
}

data class BranchesMotionConfig(
    val loadMode: BranchesLoadMode = BranchesLoadMode.BRANCH_DRAW,
    val updateMode: BranchesUpdateMode = BranchesUpdateMode.REORDER_GLIDE,
    val mainLineDurationMs: Int = 264,
    val branchSweepDurationMs: Int = 240,
    val branchStaggerMs: Int = 75,
    val labelFadeDelayMs: Int = 200,
    val reorderDurationMs: Int = 360
) {
    fun sanitized(): BranchesMotionConfig = copy(
        mainLineDurationMs = mainLineDurationMs.coerceIn(80, 1000),
        branchSweepDurationMs = branchSweepDurationMs.coerceIn(80, 1000),
        branchStaggerMs = branchStaggerMs.coerceIn(0, 200),
        labelFadeDelayMs = labelFadeDelayMs.coerceIn(0, 500),
        reorderDurationMs = reorderDurationMs.coerceIn(120, 1200)
    )
}

data class SparklineWidgetConfig(
    val component: String = "GitLedgerSparkline",
    val widthPct: Int = 100,
    val height: Int = 70,
    val strokeWidth: Float = 1.6f,
    val lineDash: SparklineLineDash = SparklineLineDash.SOLID,
    val curve: SparklineCurve = SparklineCurve.LINEAR,
    val nodeRadius: Float = 2.8f,
    val nodeStyle: SparklineNodeStyle = SparklineNodeStyle.HOLLOW,
    val headRing: Boolean = true,
    val areaOpacity: Int = 14,
    val showGrid: Boolean = false,
    val showStems: Boolean = true,
    val showLabels: Boolean = true,
    val showEmptyText: Boolean = true,
    val pointsCount: Int = 7,
    val colorHex: String = "#f4f4f5",
    val motion: SparklineMotionConfig = SparklineMotionConfig(),
    val samplePoints: List<Int> = DEFAULT_SAMPLE_POINTS
) {
    fun sanitized(): SparklineWidgetConfig {
        val allowedPoints = setOf(5, 7, 10, 14)
        val safePointsCount = if (pointsCount in allowedPoints) pointsCount else 7
        val safeColor = normalizeHexColor(colorHex)
        val safeSamples = samplePoints.takeIf { it.size >= 2 } ?: DEFAULT_SAMPLE_POINTS
        return copy(
            component = "GitLedgerSparkline",
            widthPct = widthPct.coerceIn(55, 100),
            height = height.coerceIn(36, 140),
            strokeWidth = ((strokeWidth.coerceIn(0.8f, 4.0f)) * 10f).roundToInt() / 10f,
            nodeRadius = ((nodeRadius.coerceIn(0.0f, 6.0f)) * 10f).roundToInt() / 10f,
            areaOpacity = areaOpacity.coerceIn(0, 100),
            pointsCount = safePointsCount,
            colorHex = safeColor,
            motion = motion.sanitized(),
            samplePoints = safeSamples
        )
    }

    companion object {
        val DEFAULT_SAMPLE_POINTS = listOf(1400, 1850, 1620, 2100, 2020, 3680, 3420)
    }
}

data class HeatmapWidgetConfig(
    val weeksCount: Int = 8,
    val cellSize: Int = 10,
    val cellGap: Int = 3,
    val cellCornerRadius: Int = 2,
    val metricSource: HeatmapMetricSource = HeatmapMetricSource.COMMIT_COUNT,
    val showLabels: Boolean = true,
    val intensityStyle: HeatmapIntensityStyle = HeatmapIntensityStyle.MONOCHROME,
    val motion: HeatmapMotionConfig = HeatmapMotionConfig()
) {
    fun sanitized(): HeatmapWidgetConfig {
        val allowedWeeks = setOf(4, 8, 12)
        return copy(
            weeksCount = if (weeksCount in allowedWeeks) weeksCount else 8,
            cellSize = cellSize.coerceIn(6, 16),
            cellGap = cellGap.coerceIn(1, 6),
            cellCornerRadius = cellCornerRadius.coerceIn(0, 4),
            motion = motion.sanitized()
        )
    }
}

data class GitDiffWidgetConfig(
    val displayFormat: GitDiffDisplayFormat = GitDiffDisplayFormat.PROPORTIONAL_BAR,
    val valueMode: GitDiffValueMode = GitDiffValueMode.NOMINAL,
    val showPrefixSymbols: Boolean = true,
    val showNetDelta: Boolean = true,
    val borderStyle: GitDiffBorderStyle = GitDiffBorderStyle.HAIRLINE,
    val motion: GitDiffMotionConfig = GitDiffMotionConfig()
) {
    fun sanitized(): GitDiffWidgetConfig = copy(motion = motion.sanitized())
}

data class BranchesWidgetConfig(
    val maxBranches: Int = 3,
    val connectorStyle: BranchConnectorStyle = BranchConnectorStyle.TREE,
    val sideMetric: BranchSideMetric = BranchSideMetric.BALANCE,
    val includeSubCategories: Boolean = true,
    val motion: BranchesMotionConfig = BranchesMotionConfig()
) {
    fun sanitized(): BranchesWidgetConfig {
        val allowed = setOf(2, 3, 4)
        return copy(
            maxBranches = if (maxBranches in allowed) maxBranches else 3,
            motion = motion.sanitized()
        )
    }
}

enum class SparklineLoadMode(val wireValue: String, val label: String) {
    COMMIT_DRAW("commitDraw", "Draw"),
    SIGNAL_PULSE("signalPulse", "Pulse"),
    SPRING_MORPH("springMorph", "Spring"),
    STAGGER_SEGMENT("staggerSegment", "Segmen"),
    SCANLINE_REVEAL("scanlineReveal", "Scan");

    companion object {
        fun fromWire(value: String?): SparklineLoadMode =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) || it.name.equals(value, ignoreCase = true) }
                ?: COMMIT_DRAW
    }
}

enum class WidgetIdleMode(val wireValue: String, val label: String) {
    NONE("none", "Diam"),
    HEAD_PULSE("headPulse", "Detak");

    companion object {
        fun fromWire(value: String?): WidgetIdleMode =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) || it.name.equals(value, ignoreCase = true) }
                ?: NONE
    }
}

enum class HeatmapLoadMode(val wireValue: String, val label: String) {
    DIAGONAL_WAVE("diagonalWave", "Wave"),
    RANDOM_WAVE("randomWave", "Acak"),
    NONE("none", "Instan");

    companion object {
        fun fromWire(value: String?): HeatmapLoadMode =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) || it.name.equals(value, ignoreCase = true) }
                ?: DIAGONAL_WAVE
    }
}

enum class HeatmapUpdateMode(val wireValue: String, val label: String) {
    INTENSITY_CROSSFADE("intensityCrossfade", "Fade"),
    NONE("none", "Instan");

    companion object {
        fun fromWire(value: String?): HeatmapUpdateMode =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) || it.name.equals(value, ignoreCase = true) }
                ?: INTENSITY_CROSSFADE
    }
}

enum class GitDiffLoadMode(val wireValue: String, val label: String) {
    EXPAND_BASELINE("expandBaseline", "Expand"),
    NONE("none", "Instan");

    companion object {
        fun fromWire(value: String?): GitDiffLoadMode =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) || it.name.equals(value, ignoreCase = true) }
                ?: EXPAND_BASELINE
    }
}

enum class GitDiffUpdateMode(val wireValue: String, val label: String) {
    SPLIT_SLIDE_MORPH("splitSlideMorph", "Slide"),
    NONE("none", "Instan");

    companion object {
        fun fromWire(value: String?): GitDiffUpdateMode =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) || it.name.equals(value, ignoreCase = true) }
                ?: SPLIT_SLIDE_MORPH
    }
}

enum class BranchesLoadMode(val wireValue: String, val label: String) {
    BRANCH_DRAW("branchDraw", "Draw"),
    NONE("none", "Instan");

    companion object {
        fun fromWire(value: String?): BranchesLoadMode =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) || it.name.equals(value, ignoreCase = true) }
                ?: BRANCH_DRAW
    }
}

enum class BranchesUpdateMode(val wireValue: String, val label: String) {
    REORDER_GLIDE("reorderGlide", "Glide"),
    NONE("none", "Instan");

    companion object {
        fun fromWire(value: String?): BranchesUpdateMode =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) || it.name.equals(value, ignoreCase = true) }
                ?: REORDER_GLIDE
    }
}

data class SummaryMotionConfig(
    val respectReducedMotion: Boolean = true,
    val loadMode: SparklineLoadMode = SparklineLoadMode.COMMIT_DRAW,
    val updateMode: SparklineLoadMode = SparklineLoadMode.SPRING_MORPH,
    val idleMode: WidgetIdleMode = WidgetIdleMode.NONE,
    val durationMs: Int = 480,
    val easing: String = "cubic-bezier(0.22, 1, 0.36, 1)",
    val easingBezier: List<Float> = listOf(0.22f, 1.0f, 0.36f, 1.0f),
    val counterRoll: Boolean = true,
    val counterRollDurationMs: Int = 400,
    val calendarGlide: Boolean = true,
    val calendarGlideDampingRatio: Float = 0.82f,
    val calendarGlideStiffness: Float = 420f,
    val insertFlash: Boolean = true,
    val insertFlashDurationMs: Int = 900,
    val heatmapLoadMode: HeatmapLoadMode = HeatmapLoadMode.DIAGONAL_WAVE,
    val heatmapUpdateMode: HeatmapUpdateMode = HeatmapUpdateMode.INTENSITY_CROSSFADE,
    val gitDiffLoadMode: GitDiffLoadMode = GitDiffLoadMode.EXPAND_BASELINE,
    val gitDiffUpdateMode: GitDiffUpdateMode = GitDiffUpdateMode.SPLIT_SLIDE_MORPH,
    val branchesLoadMode: BranchesLoadMode = BranchesLoadMode.BRANCH_DRAW,
    val branchesUpdateMode: BranchesUpdateMode = BranchesUpdateMode.REORDER_GLIDE
) {
    fun sanitized(): SummaryMotionConfig = copy(
        durationMs = durationMs.coerceIn(250, 900),
        easingBezier = if (easingBezier.size == 4) easingBezier else listOf(0.22f, 1.0f, 0.36f, 1.0f),
        counterRollDurationMs = counterRollDurationMs.coerceIn(120, 1200),
        calendarGlideDampingRatio = calendarGlideDampingRatio.coerceIn(0.3f, 1.0f),
        calendarGlideStiffness = calendarGlideStiffness.coerceIn(100f, 1500f),
        insertFlashDurationMs = insertFlashDurationMs.coerceIn(120, 1200)
    )
}

data class SummaryWidgetConfig(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val activeWidget: SummaryWidgetType = SummaryWidgetType.SPARKLINE,
    val layoutMode: WidgetLayoutMode = WidgetLayoutMode.SPLIT,
    val heroMinHeight: Int = 145,
    val colorMode: WidgetColorMode = WidgetColorMode.WHITE,
    val emptyStateMode: WidgetEmptyStateMode = WidgetEmptyStateMode.SUBTLE,
    val sparkline: SparklineWidgetConfig = SparklineWidgetConfig(),
    val heatmap: HeatmapWidgetConfig = HeatmapWidgetConfig(),
    val gitDiff: GitDiffWidgetConfig = GitDiffWidgetConfig(),
    val branches: BranchesWidgetConfig = BranchesWidgetConfig(),
    val motion: SummaryMotionConfig = SummaryMotionConfig()
) {
    fun sanitized(): SummaryWidgetConfig = copy(
        schemaVersion = CURRENT_SCHEMA_VERSION,
        heroMinHeight = heroMinHeight.coerceIn(110, 245),
        sparkline = sparkline.sanitized(),
        heatmap = heatmap.sanitized(),
        gitDiff = gitDiff.sanitized(),
        branches = branches.sanitized(),
        motion = motion.sanitized()
    )

    companion object {
        const val CURRENT_SCHEMA_VERSION = 1

        fun default(): SummaryWidgetConfig = SummaryWidgetConfig()

        fun resetToDefault(): SummaryWidgetConfig = default()
    }
}

data class SummaryWidgetPreset(
    val id: String,
    val name: String,
    val description: String,
    val config: SummaryWidgetConfig
)

object SummaryWidgetPresets {
    val OLED_DEFAULT = SummaryWidgetPreset(
        id = "oled_default",
        name = "OLED Default",
        description = "Sparkline monokrom split",
        config = SummaryWidgetConfig.default()
    )

    val GIT_TERMINAL = SummaryWidgetPreset(
        id = "git_terminal",
        name = "Git Terminal",
        description = "Diff proporsional & monokrom",
        config = SummaryWidgetConfig(
            activeWidget = SummaryWidgetType.GIT_DIFF,
            layoutMode = WidgetLayoutMode.FULL,
            heroMinHeight = 132,
            colorMode = WidgetColorMode.WHITE,
            emptyStateMode = WidgetEmptyStateMode.SUBTLE,
            gitDiff = GitDiffWidgetConfig(
                displayFormat = GitDiffDisplayFormat.PROPORTIONAL_BAR,
                valueMode = GitDiffValueMode.NOMINAL,
                showPrefixSymbols = true,
                showNetDelta = true,
                borderStyle = GitDiffBorderStyle.HAIRLINE
            )
        )
    )

    val COMPACT_RAIL = SummaryWidgetPreset(
        id = "compact_rail",
        name = "Compact Rail",
        description = "Sparkline tipis 5 titik",
        config = SummaryWidgetConfig(
            activeWidget = SummaryWidgetType.SPARKLINE,
            layoutMode = WidgetLayoutMode.SPLIT,
            heroMinHeight = 116,
            colorMode = WidgetColorMode.WHITE,
            emptyStateMode = WidgetEmptyStateMode.SUBTLE,
            sparkline = SparklineWidgetConfig(
                widthPct = 92,
                height = 52,
                strokeWidth = 1.2f,
                lineDash = SparklineLineDash.DASHED,
                curve = SparklineCurve.STEP,
                nodeRadius = 2.0f,
                nodeStyle = SparklineNodeStyle.SOLID,
                headRing = false,
                areaOpacity = 0,
                showGrid = false,
                showStems = false,
                showLabels = false,
                showEmptyText = true,
                pointsCount = 5,
                colorHex = "#f4f4f5"
            )
        )
    )

    val GIT_ACCENT = SummaryWidgetPreset(
        id = "git_accent",
        name = "Aksen Git",
        description = "Heatmap 8 minggu hijau Git",
        config = SummaryWidgetConfig(
            activeWidget = SummaryWidgetType.HEATMAP,
            layoutMode = WidgetLayoutMode.SPLIT,
            heroMinHeight = 152,
            colorMode = WidgetColorMode.GIT_ACCENT,
            emptyStateMode = WidgetEmptyStateMode.SUBTLE,
            heatmap = HeatmapWidgetConfig(
                weeksCount = 8,
                cellSize = 9,
                cellGap = 3,
                cellCornerRadius = 1,
                metricSource = HeatmapMetricSource.NET_FLOW,
                showLabels = true,
                intensityStyle = HeatmapIntensityStyle.GIT_GREEN
            ),
            sparkline = SparklineWidgetConfig(
                curve = SparklineCurve.SMOOTH,
                areaOpacity = 18,
                colorHex = "#4ade80"
            )
        )
    )

    val ALL: List<SummaryWidgetPreset> = listOf(
        OLED_DEFAULT,
        GIT_TERMINAL,
        COMPACT_RAIL,
        GIT_ACCENT
    )
}

fun normalizeHexColor(raw: String?): String {
    if (raw == null) return "#f4f4f5"
    val cleaned = raw.trim().removePrefix("#").lowercase()
    val valid = cleaned.length == 6 && cleaned.all { it in '0'..'9' || it in 'a'..'f' }
    return if (valid) "#$cleaned" else "#f4f4f5"
}

object SummaryWidgetConfigCodec {

    fun encode(config: SummaryWidgetConfig): String {
        val c = config.sanitized()
        val s = c.sparkline
        val h = c.heatmap
        val d = c.gitDiff
        val b = c.branches
        val sb = StringBuilder()
        sb.append("{\n")
        sb.append("  \"schemaVersion\": ").append(c.schemaVersion).append(",\n")
        sb.append("  \"activeWidget\": \"").append(c.activeWidget.wireValue).append("\",\n")
        sb.append("  \"layoutMode\": \"").append(c.layoutMode.wireValue).append("\",\n")
        sb.append("  \"heroMinHeight\": ").append(c.heroMinHeight).append(",\n")
        sb.append("  \"colorMode\": \"").append(c.colorMode.wireValue).append("\",\n")
        sb.append("  \"emptyStateMode\": \"").append(c.emptyStateMode.wireValue).append("\",\n")
        sb.append("  \"sparkline\": {\n")
        sb.append("    \"component\": \"").append(s.component).append("\",\n")
        sb.append("    \"layoutMode\": \"").append(c.layoutMode.wireValue).append("\",\n")
        sb.append("    \"widthPct\": ").append(s.widthPct).append(",\n")
        sb.append("    \"height\": ").append(s.height).append(",\n")
        sb.append("    \"heroMinHeight\": ").append(c.heroMinHeight).append(",\n")
        sb.append("    \"strokeWidth\": ").append(formatOneDecimal(s.strokeWidth)).append(",\n")
        sb.append("    \"lineDash\": \"").append(s.lineDash.wireValue).append("\",\n")
        sb.append("    \"curve\": \"").append(s.curve.wireValue).append("\",\n")
        sb.append("    \"nodeRadius\": ").append(formatOneDecimal(s.nodeRadius)).append(",\n")
        sb.append("    \"nodeStyle\": \"").append(s.nodeStyle.wireValue).append("\",\n")
        sb.append("    \"headRing\": ").append(s.headRing).append(",\n")
        sb.append("    \"areaOpacity\": ").append(s.areaOpacity).append(",\n")
        sb.append("    \"showGrid\": ").append(s.showGrid).append(",\n")
        sb.append("    \"showStems\": ").append(s.showStems).append(",\n")
        sb.append("    \"showLabels\": ").append(s.showLabels).append(",\n")
        sb.append("    \"showEmptyText\": ").append(s.showEmptyText).append(",\n")
        sb.append("    \"colorMode\": \"").append(c.colorMode.wireValue).append("\",\n")
        sb.append("    \"pointsCount\": ").append(s.pointsCount).append(",\n")
        sb.append("    \"colorHex\": \"").append(s.colorHex).append("\",\n")
        sb.append("    \"samplePoints\": [").append(s.samplePoints.joinToString(", ")).append("]\n")
        sb.append("  },\n")
        sb.append("  \"heatmap\": {\n")
        sb.append("    \"weeksCount\": ").append(h.weeksCount).append(",\n")
        sb.append("    \"cellSize\": ").append(h.cellSize).append(",\n")
        sb.append("    \"cellGap\": ").append(h.cellGap).append(",\n")
        sb.append("    \"cellCornerRadius\": ").append(h.cellCornerRadius).append(",\n")
        sb.append("    \"metricSource\": \"").append(h.metricSource.wireValue).append("\",\n")
        sb.append("    \"showLabels\": ").append(h.showLabels).append(",\n")
        sb.append("    \"intensityStyle\": \"").append(h.intensityStyle.wireValue).append("\"\n")
        sb.append("  },\n")
        sb.append("  \"gitDiff\": {\n")
        sb.append("    \"displayFormat\": \"").append(d.displayFormat.wireValue).append("\",\n")
        sb.append("    \"valueMode\": \"").append(d.valueMode.wireValue).append("\",\n")
        sb.append("    \"showPrefixSymbols\": ").append(d.showPrefixSymbols).append(",\n")
        sb.append("    \"showNetDelta\": ").append(d.showNetDelta).append(",\n")
        sb.append("    \"borderStyle\": \"").append(d.borderStyle.wireValue).append("\"\n")
        sb.append("  },\n")
        sb.append("  \"branches\": {\n")
        sb.append("    \"maxBranches\": ").append(b.maxBranches).append(",\n")
        sb.append("    \"connectorStyle\": \"").append(b.connectorStyle.wireValue).append("\",\n")
        sb.append("    \"sideMetric\": \"").append(b.sideMetric.wireValue).append("\",\n")
        val m = c.motion
        sb.append("    \"includeSubCategories\": ").append(b.includeSubCategories).append("\n")
        sb.append("  },\n")
        sb.append("  \"motion\": {\n")
        sb.append("    \"loadMode\": \"").append(m.loadMode.wireValue).append("\",\n")
        sb.append("    \"updateMode\": \"").append(m.updateMode.wireValue).append("\",\n")
        sb.append("    \"idleMode\": \"").append(m.idleMode.wireValue).append("\",\n")
        sb.append("    \"durationMs\": ").append(m.durationMs).append(",\n")
        sb.append("    \"easing\": \"").append(m.easing).append("\",\n")
        sb.append("    \"counterRoll\": ").append(m.counterRoll).append(",\n")
        sb.append("    \"calendarGlide\": ").append(m.calendarGlide).append(",\n")
        sb.append("    \"insertFlash\": ").append(m.insertFlash).append(",\n")
        sb.append("    \"heatmapLoadMode\": \"").append(m.heatmapLoadMode.wireValue).append("\",\n")
        sb.append("    \"heatmapUpdateMode\": \"").append(m.heatmapUpdateMode.wireValue).append("\",\n")
        sb.append("    \"gitDiffLoadMode\": \"").append(m.gitDiffLoadMode.wireValue).append("\",\n")
        sb.append("    \"gitDiffUpdateMode\": \"").append(m.gitDiffUpdateMode.wireValue).append("\",\n")
        sb.append("    \"branchesLoadMode\": \"").append(m.branchesLoadMode.wireValue).append("\",\n")
        sb.append("    \"branchesUpdateMode\": \"").append(m.branchesUpdateMode.wireValue).append("\"\n")
        sb.append("  }\n")
        sb.append("}")
        return sb.toString()
    }

    fun encodeActiveSpec(config: SummaryWidgetConfig): String {
        val c = config.sanitized()
        if (c.activeWidget != SummaryWidgetType.SPARKLINE) {
            return encode(c)
        }
        val s = c.sparkline
        return buildString {
            append("{\n")
            append("  \"component\": \"GitLedgerSparkline\",\n")
            append("  \"layoutMode\": \"").append(c.layoutMode.wireValue).append("\",\n")
            append("  \"widthPct\": ").append(s.widthPct).append(",\n")
            append("  \"height\": ").append(s.height).append(",\n")
            append("  \"heroMinHeight\": ").append(c.heroMinHeight).append(",\n")
            append("  \"strokeWidth\": ").append(formatOneDecimal(s.strokeWidth)).append(",\n")
            append("  \"lineDash\": \"").append(s.lineDash.wireValue).append("\",\n")
            append("  \"curve\": \"").append(s.curve.wireValue).append("\",\n")
            append("  \"nodeRadius\": ").append(formatOneDecimal(s.nodeRadius)).append(",\n")
            append("  \"nodeStyle\": \"").append(s.nodeStyle.wireValue).append("\",\n")
            append("  \"headRing\": ").append(s.headRing).append(",\n")
            append("  \"areaOpacity\": ").append(s.areaOpacity).append(",\n")
            append("  \"showGrid\": ").append(s.showGrid).append(",\n")
            append("  \"showStems\": ").append(s.showStems).append(",\n")
            append("  \"showLabels\": ").append(s.showLabels).append(",\n")
            append("  \"showEmptyText\": ").append(s.showEmptyText).append(",\n")
            append("  \"colorMode\": \"").append(c.colorMode.wireValue).append("\",\n")
            append("  \"pointsCount\": ").append(s.pointsCount).append(",\n")
            append("  \"colorHex\": \"").append(s.colorHex).append("\",\n")
            append("  \"samplePoints\": [").append(s.samplePoints.joinToString(", ")).append("]\n")
            append("}")
        }
    }

    fun decode(raw: String): LedgerResult<SummaryWidgetConfig> {
        return try {
            val parser = SimpleJsonParser(raw)
            val root = parser.parseObject()
            parser.ensureEnd()
            val defaults = SummaryWidgetConfig.default()

            if (root["component"] == "GitLedgerSparkline" && root["sparkline"] == null) {
                val sparkline = decodeSparkline(root, defaults.sparkline)
                return LedgerResult.Ok(
                    defaults.copy(
                        activeWidget = SummaryWidgetType.SPARKLINE,
                        layoutMode = WidgetLayoutMode.fromWire(root.str("layoutMode") ?: defaults.layoutMode.wireValue),
                        heroMinHeight = root.int("heroMinHeight", defaults.heroMinHeight),
                        colorMode = WidgetColorMode.fromWire(root.str("colorMode") ?: defaults.colorMode.wireValue),
                        sparkline = sparkline
                    ).sanitized()
                )
            }

            val sparklineObj = root.obj("sparkline")
            val heatmapObj = root.obj("heatmap")
            val diffObj = root.obj("gitDiff")
            val branchObj = root.obj("branches")
            val motionObj = root.obj("motion")

            val config = SummaryWidgetConfig(
                schemaVersion = root.int("schemaVersion", SummaryWidgetConfig.CURRENT_SCHEMA_VERSION),
                activeWidget = SummaryWidgetType.fromWire(root.str("activeWidget")),
                layoutMode = WidgetLayoutMode.fromWire(root.str("layoutMode") ?: sparklineObj?.str("layoutMode")),
                heroMinHeight = root.int("heroMinHeight", sparklineObj?.int("heroMinHeight", defaults.heroMinHeight) ?: defaults.heroMinHeight),
                colorMode = WidgetColorMode.fromWire(root.str("colorMode") ?: sparklineObj?.str("colorMode")),
                emptyStateMode = WidgetEmptyStateMode.fromWire(root.str("emptyStateMode")),
                sparkline = if (sparklineObj != null) decodeSparkline(sparklineObj, defaults.sparkline) else defaults.sparkline,
                heatmap = if (heatmapObj != null) decodeHeatmap(heatmapObj, defaults.heatmap) else defaults.heatmap,
                gitDiff = if (diffObj != null) decodeGitDiff(diffObj, defaults.gitDiff) else defaults.gitDiff,
                branches = if (branchObj != null) decodeBranches(branchObj, defaults.branches) else defaults.branches,
                motion = if (motionObj != null) decodeMotion(motionObj, defaults.motion) else defaults.motion
            ).sanitized()
            LedgerResult.Ok(config)
        } catch (e: Exception) {
            LedgerResult.Err(ValidationError("Format JSON spec tidak valid: ${e.message ?: "kesalahan parse"}"))
        }
    }

    private fun decodeSparkline(obj: Map<String, Any?>, base: SparklineWidgetConfig): SparklineWidgetConfig {
        val sampleList = (obj["samplePoints"] as? List<*>)
            ?.mapNotNull { (it as? Number)?.toInt() }
            ?.takeIf { it.size >= 2 }
            ?: base.samplePoints
        return base.copy(
            component = "GitLedgerSparkline",
            widthPct = obj.int("widthPct", base.widthPct),
            height = obj.int("height", base.height),
            strokeWidth = obj.float("strokeWidth", base.strokeWidth),
            lineDash = SparklineLineDash.fromWire(obj.str("lineDash") ?: base.lineDash.wireValue),
            curve = SparklineCurve.fromWire(obj.str("curve") ?: base.curve.wireValue),
            nodeRadius = obj.float("nodeRadius", base.nodeRadius),
            nodeStyle = SparklineNodeStyle.fromWire(obj.str("nodeStyle") ?: base.nodeStyle.wireValue),
            headRing = obj.bool("headRing", base.headRing),
            areaOpacity = obj.int("areaOpacity", base.areaOpacity),
            showGrid = obj.bool("showGrid", base.showGrid),
            showStems = obj.bool("showStems", base.showStems),
            showLabels = obj.bool("showLabels", base.showLabels),
            showEmptyText = obj.bool("showEmptyText", base.showEmptyText),
            pointsCount = obj.int("pointsCount", base.pointsCount),
            colorHex = obj.str("colorHex") ?: base.colorHex,
            samplePoints = sampleList
        )
    }

    private fun decodeHeatmap(obj: Map<String, Any?>, base: HeatmapWidgetConfig): HeatmapWidgetConfig =
        base.copy(
            weeksCount = obj.int("weeksCount", base.weeksCount),
            cellSize = obj.int("cellSize", base.cellSize),
            cellGap = obj.int("cellGap", base.cellGap),
            cellCornerRadius = obj.int("cellCornerRadius", base.cellCornerRadius),
            metricSource = HeatmapMetricSource.fromWire(obj.str("metricSource") ?: base.metricSource.wireValue),
            showLabels = obj.bool("showLabels", base.showLabels),
            intensityStyle = HeatmapIntensityStyle.fromWire(obj.str("intensityStyle") ?: base.intensityStyle.wireValue)
        )

    private fun decodeGitDiff(obj: Map<String, Any?>, base: GitDiffWidgetConfig): GitDiffWidgetConfig =
        base.copy(
            displayFormat = GitDiffDisplayFormat.fromWire(obj.str("displayFormat") ?: base.displayFormat.wireValue),
            valueMode = GitDiffValueMode.fromWire(obj.str("valueMode") ?: base.valueMode.wireValue),
            showPrefixSymbols = obj.bool("showPrefixSymbols", base.showPrefixSymbols),
            showNetDelta = obj.bool("showNetDelta", base.showNetDelta),
            borderStyle = GitDiffBorderStyle.fromWire(obj.str("borderStyle") ?: base.borderStyle.wireValue)
        )

    private fun decodeMotion(obj: Map<String, Any?>, base: SummaryMotionConfig): SummaryMotionConfig =
        base.copy(
            loadMode = SparklineLoadMode.fromWire(obj.str("loadMode") ?: base.loadMode.wireValue),
            updateMode = SparklineLoadMode.fromWire(obj.str("updateMode") ?: base.updateMode.wireValue),
            idleMode = WidgetIdleMode.fromWire(obj.str("idleMode") ?: base.idleMode.wireValue),
            durationMs = obj.int("durationMs", base.durationMs),
            easing = obj.str("easing") ?: base.easing,
            counterRoll = obj.bool("counterRoll", base.counterRoll),
            calendarGlide = obj.bool("calendarGlide", base.calendarGlide),
            insertFlash = obj.bool("insertFlash", base.insertFlash),
            heatmapLoadMode = HeatmapLoadMode.fromWire(obj.str("heatmapLoadMode") ?: base.heatmapLoadMode.wireValue),
            heatmapUpdateMode = HeatmapUpdateMode.fromWire(obj.str("heatmapUpdateMode") ?: base.heatmapUpdateMode.wireValue),
            gitDiffLoadMode = GitDiffLoadMode.fromWire(obj.str("gitDiffLoadMode") ?: base.gitDiffLoadMode.wireValue),
            gitDiffUpdateMode = GitDiffUpdateMode.fromWire(obj.str("gitDiffUpdateMode") ?: base.gitDiffUpdateMode.wireValue),
            branchesLoadMode = BranchesLoadMode.fromWire(obj.str("branchesLoadMode") ?: base.branchesLoadMode.wireValue),
            branchesUpdateMode = BranchesUpdateMode.fromWire(obj.str("branchesUpdateMode") ?: base.branchesUpdateMode.wireValue)
        )

    private fun decodeBranches(obj: Map<String, Any?>, base: BranchesWidgetConfig): BranchesWidgetConfig =
        base.copy(
            maxBranches = obj.int("maxBranches", base.maxBranches),
            connectorStyle = BranchConnectorStyle.fromWire(obj.str("connectorStyle") ?: base.connectorStyle.wireValue),
            sideMetric = BranchSideMetric.fromWire(obj.str("sideMetric") ?: base.sideMetric.wireValue),
            includeSubCategories = obj.bool("includeSubCategories", base.includeSubCategories)
        )

    private fun formatOneDecimal(value: Float): String {
        val scaled = (value * 10f).roundToInt()
        val whole = scaled / 10
        val frac = kotlin.math.abs(scaled % 10)
        return "$whole.$frac"
    }

    private fun Map<String, Any?>.str(key: String): String? = this[key] as? String
    private fun Map<String, Any?>.int(key: String, fallback: Int): Int = (this[key] as? Number)?.toInt() ?: fallback
    private fun Map<String, Any?>.float(key: String, fallback: Float): Float = (this[key] as? Number)?.toFloat() ?: fallback
    private fun Map<String, Any?>.bool(key: String, fallback: Boolean): Boolean = (this[key] as? Boolean) ?: fallback
    @Suppress("UNCHECKED_CAST")
    private fun Map<String, Any?>.obj(key: String): Map<String, Any?>? = this[key] as? Map<String, Any?>
}

private class SimpleJsonParser(private val src: String) {
    private var idx = 0

    fun parseObject(): Map<String, Any?> {
        skipWs()
        expect('{')
        val map = LinkedHashMap<String, Any?>()
        skipWs()
        if (peek() == '}') {
            idx++
            return map
        }
        while (true) {
            skipWs()
            val key = parseString()
            skipWs()
            expect(':')
            skipWs()
            map[key] = parseValue()
            skipWs()
            val c = peek()
            if (c == ',') {
                idx++
                continue
            }
            if (c == '}') {
                idx++
                return map
            }
            throw IllegalArgumentException("Expected ',' or '}' at $idx")
        }
    }

    fun ensureEnd() {
        skipWs()
        if (idx < src.length) {
            throw IllegalArgumentException("Unexpected trailing character at $idx")
        }
    }

    private fun parseValue(): Any? {
        skipWs()
        return when (val c = peek()) {
            '{' -> parseObject()
            '[' -> parseArray()
            '"' -> parseString()
            't' -> parseLiteral("true", true)
            'f' -> parseLiteral("false", false)
            'n' -> parseLiteral("null", null)
            '-', in '0'..'9' -> parseNumber()
            else -> throw IllegalArgumentException("Unexpected character '$c' at $idx")
        }
    }

    private fun parseArray(): List<Any?> {
        expect('[')
        val list = ArrayList<Any?>()
        skipWs()
        if (peek() == ']') {
            idx++
            return list
        }
        while (true) {
            skipWs()
            list.add(parseValue())
            skipWs()
            val c = peek()
            if (c == ',') {
                idx++
                continue
            }
            if (c == ']') {
                idx++
                return list
            }
            throw IllegalArgumentException("Expected ',' or ']' at $idx")
        }
    }

    private fun parseString(): String {
        expect('"')
        val sb = StringBuilder()
        while (idx < src.length) {
            val c = src[idx++]
            when (c) {
                '"' -> return sb.toString()
                '\\' -> {
                    if (idx >= src.length) throw IllegalArgumentException("Unterminated escape")
                    when (val esc = src[idx++]) {
                        '"', '\\', '/' -> sb.append(esc)
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (idx + 4 > src.length) throw IllegalArgumentException("Invalid unicode escape")
                            val code = src.substring(idx, idx + 4).toInt(16)
                            sb.append(code.toChar())
                            idx += 4
                        }
                        else -> throw IllegalArgumentException("Invalid escape '\\$esc'")
                    }
                }
                else -> sb.append(c)
            }
        }
        throw IllegalArgumentException("Unterminated string")
    }

    private fun parseNumber(): Number {
        val start = idx
        if (peek() == '-') idx++
        while (idx < src.length && src[idx] in '0'..'9') idx++
        var isFloat = false
        if (idx < src.length && src[idx] == '.') {
            isFloat = true
            idx++
            while (idx < src.length && src[idx] in '0'..'9') idx++
        }
        if (idx < src.length && (src[idx] == 'e' || src[idx] == 'E')) {
            isFloat = true
            idx++
            if (idx < src.length && (src[idx] == '+' || src[idx] == '-')) idx++
            while (idx < src.length && src[idx] in '0'..'9') idx++
        }
        val token = src.substring(start, idx)
        return if (isFloat) token.toDouble() else token.toLong()
    }

    private fun parseLiteral(literal: String, value: Any?): Any? {
        if (!src.startsWith(literal, idx)) {
            throw IllegalArgumentException("Expected '$literal' at $idx")
        }
        idx += literal.length
        return value
    }

    private fun expect(expected: Char) {
        if (idx >= src.length || src[idx] != expected) {
            throw IllegalArgumentException("Expected '$expected' at $idx")
        }
        idx++
    }

    private fun peek(): Char {
        if (idx >= src.length) throw IllegalArgumentException("Unexpected end of JSON")
        return src[idx]
    }

    private fun skipWs() {
        while (idx < src.length && src[idx].isWhitespace()) idx++
    }
}
