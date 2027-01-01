package com.gitledger.app

import com.gitledger.app.domain.LedgerResult
import com.gitledger.app.domain.SparklineCurve
import com.gitledger.app.domain.SparklineLineDash
import com.gitledger.app.domain.SparklineNodeStyle
import com.gitledger.app.domain.SummaryWidgetConfig
import com.gitledger.app.domain.SummaryWidgetConfigCodec
import com.gitledger.app.domain.SummaryWidgetType
import com.gitledger.app.domain.WidgetColorMode
import com.gitledger.app.domain.WidgetEmptyStateMode
import com.gitledger.app.domain.BranchesLoadMode
import com.gitledger.app.domain.GitDiffLoadMode
import com.gitledger.app.domain.HeatmapLoadMode
import com.gitledger.app.domain.SparklineLoadMode
import com.gitledger.app.domain.SummaryMotionConfig
import com.gitledger.app.domain.WidgetIdleMode
import com.gitledger.app.domain.WidgetLayoutMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SummaryWidgetConfigTest {

    @Test
    fun defaultConfigMatchesSparklineSpec() {
        val config = SummaryWidgetConfig.default()
        assertEquals(SummaryWidgetType.SPARKLINE, config.activeWidget)
        assertEquals(WidgetLayoutMode.SPLIT, config.layoutMode)
        assertEquals(145, config.heroMinHeight)
        assertEquals(WidgetColorMode.WHITE, config.colorMode)
        assertEquals(WidgetEmptyStateMode.SUBTLE, config.emptyStateMode)
        assertEquals("GitLedgerSparkline", config.sparkline.component)
        assertEquals(100, config.sparkline.widthPct)
        assertEquals(70, config.sparkline.height)
        assertEquals(1.6f, config.sparkline.strokeWidth, 0.001f)
        assertEquals(SparklineLineDash.SOLID, config.sparkline.lineDash)
        assertEquals(SparklineCurve.LINEAR, config.sparkline.curve)
        assertEquals(2.8f, config.sparkline.nodeRadius, 0.001f)
        assertEquals(SparklineNodeStyle.HOLLOW, config.sparkline.nodeStyle)
        assertTrue(config.sparkline.headRing)
        assertEquals(14, config.sparkline.areaOpacity)
        assertEquals(false, config.sparkline.showGrid)
        assertTrue(config.sparkline.showStems)
        assertTrue(config.sparkline.showLabels)
        assertTrue(config.sparkline.showEmptyText)
        assertEquals(7, config.sparkline.pointsCount)
        assertEquals("#f4f4f5", config.sparkline.colorHex)
        assertEquals(listOf(1400, 1850, 1620, 2100, 2020, 3680, 3420), config.sparkline.samplePoints)
    }

    @Test
    fun encodeAndDecodeRoundTripPreservesConfig() {
        val custom = SummaryWidgetConfig.default().copy(
            activeWidget = SummaryWidgetType.HEATMAP,
            layoutMode = WidgetLayoutMode.FULL,
            heroMinHeight = 190,
            colorMode = WidgetColorMode.GIT_ACCENT
        )
        val json = SummaryWidgetConfigCodec.encode(custom)
        val decoded = SummaryWidgetConfigCodec.decode(json)
        assertTrue(decoded is LedgerResult.Ok)
        assertEquals(custom.sanitized(), (decoded as LedgerResult.Ok).value)
    }

    @Test
    fun decodeAcceptsStandaloneSparklineSpecJson() {
        val spec = """
            {
              "component": "GitLedgerSparkline",
              "layoutMode": "full",
              "widthPct": 85,
              "height": 64,
              "heroMinHeight": 160,
              "strokeWidth": 2.0,
              "lineDash": "dashed",
              "curve": "smooth",
              "nodeRadius": 3.2,
              "nodeStyle": "solid",
              "headRing": false,
              "areaOpacity": 22,
              "showGrid": true,
              "showStems": false,
              "showLabels": false,
              "showEmptyText": true,
              "colorMode": "gitAccent",
              "pointsCount": 10,
              "colorHex": "#4ade80",
              "samplePoints": [100, 200, 150, 300]
            }
        """.trimIndent()
        val decoded = SummaryWidgetConfigCodec.decode(spec)
        assertTrue(decoded is LedgerResult.Ok)
        val cfg = (decoded as LedgerResult.Ok).value
        assertEquals(SummaryWidgetType.SPARKLINE, cfg.activeWidget)
        assertEquals(WidgetLayoutMode.FULL, cfg.layoutMode)
        assertEquals(85, cfg.sparkline.widthPct)
        assertEquals(64, cfg.sparkline.height)
        assertEquals(160, cfg.heroMinHeight)
        assertEquals(SparklineCurve.SMOOTH, cfg.sparkline.curve)
        assertEquals(SparklineLineDash.DASHED, cfg.sparkline.lineDash)
        assertEquals(SparklineNodeStyle.SOLID, cfg.sparkline.nodeStyle)
        assertEquals(10, cfg.sparkline.pointsCount)
        assertEquals("#4ade80", cfg.sparkline.colorHex)
    }

    @Test
    fun sanitizeClampsOutOfRangeValues() {
        val raw = SummaryWidgetConfig.default().copy(
            heroMinHeight = 500,
            sparkline = SummaryWidgetConfig.default().sparkline.copy(
                widthPct = 10,
                height = 999,
                strokeWidth = 9.0f,
                nodeRadius = -2.0f,
                areaOpacity = 150,
                pointsCount = 9,
                colorHex = "not-a-color"
            )
        ).sanitized()
        assertEquals(245, raw.heroMinHeight)
        assertEquals(55, raw.sparkline.widthPct)
        assertEquals(140, raw.sparkline.height)
        assertEquals(4.0f, raw.sparkline.strokeWidth, 0.001f)
        assertEquals(0.0f, raw.sparkline.nodeRadius, 0.001f)
        assertEquals(100, raw.sparkline.areaOpacity)
        assertEquals(7, raw.sparkline.pointsCount)
        assertEquals("#f4f4f5", raw.sparkline.colorHex)
    }

    @Test
    fun motionConfigDefaultsAndRoundTrip() {
        val def = SummaryWidgetConfig.default().motion
        assertEquals(SparklineLoadMode.COMMIT_DRAW, def.loadMode)
        assertEquals(SparklineLoadMode.SPRING_MORPH, def.updateMode)
        assertEquals(WidgetIdleMode.NONE, def.idleMode)
        assertEquals(480, def.durationMs)
        assertEquals("cubic-bezier(0.22, 1, 0.36, 1)", def.easing)
        assertTrue(def.counterRoll)
        assertTrue(def.calendarGlide)
        assertTrue(def.insertFlash)
        assertEquals(HeatmapLoadMode.DIAGONAL_WAVE, def.heatmapLoadMode)
        assertEquals(GitDiffLoadMode.EXPAND_BASELINE, def.gitDiffLoadMode)
        assertEquals(BranchesLoadMode.BRANCH_DRAW, def.branchesLoadMode)

        val custom = SummaryWidgetConfig.default().copy(
            motion = SummaryMotionConfig(
                loadMode = SparklineLoadMode.SCANLINE_REVEAL,
                updateMode = SparklineLoadMode.COMMIT_DRAW,
                idleMode = WidgetIdleMode.HEAD_PULSE,
                durationMs = 2000,
                counterRoll = false,
                calendarGlide = false,
                insertFlash = false,
                heatmapLoadMode = HeatmapLoadMode.RANDOM_WAVE
            )
        )
        val encoded = SummaryWidgetConfigCodec.encode(custom)
        val decoded = SummaryWidgetConfigCodec.decode(encoded)
        assertTrue(decoded is LedgerResult.Ok)
        val roundTripped = (decoded as LedgerResult.Ok).value.motion
        assertEquals(SparklineLoadMode.SCANLINE_REVEAL, roundTripped.loadMode)
        assertEquals(SparklineLoadMode.COMMIT_DRAW, roundTripped.updateMode)
        assertEquals(WidgetIdleMode.HEAD_PULSE, roundTripped.idleMode)
        assertEquals(900, roundTripped.durationMs)
        assertEquals(false, roundTripped.counterRoll)
        assertEquals(false, roundTripped.calendarGlide)
        assertEquals(false, roundTripped.insertFlash)
        assertEquals(HeatmapLoadMode.RANDOM_WAVE, roundTripped.heatmapLoadMode)
    }
}
