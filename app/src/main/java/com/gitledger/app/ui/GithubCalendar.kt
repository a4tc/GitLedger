package com.gitledger.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gitledger.app.domain.DebtSummary
import com.gitledger.app.domain.Formatters
import com.gitledger.app.domain.Transaction
import com.gitledger.app.domain.TransactionKind
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt

@Composable
fun MonthTimelineStrip(
    year: Int,
    month: Int,
    selectedDay: Long,
    transactions: List<Transaction>,
    debtSummaries: List<DebtSummary>,
    onSelectDay: (Long) -> Unit,
    onShiftMonth: (Int) -> Unit,
    onOpenDebts: () -> Unit,
    calendarGlide: Boolean = true,
    calendarGlideDampingRatio: Float = 0.82f,
    calendarGlideStiffness: Float = 420f,
    reducedMotion: Boolean = false,
    modifier: Modifier = Modifier
) {
    val p = LocalGitHubPalette.current
    val ym = remember(year, month) { YearMonth.of(year.coerceIn(2000, 2100), month.coerceIn(1, 12)) }
    val daysInMonth = ym.lengthOfMonth()
    val startEpoch = remember(ym) { ym.atDay(1).toEpochDay() }
    val endEpoch = remember(ym) { ym.atEndOfMonth().toEpochDay() }

    val txStats = remember(transactions, startEpoch, endEpoch) {
        val counts = HashMap<Long, Int>()
        var incomes = 0
        for (tx in transactions) {
            if (tx.dateEpochDay in startEpoch..endEpoch) {
                counts[tx.dateEpochDay] = (counts[tx.dateEpochDay] ?: 0) + 1
                if (tx.kind == TransactionKind.INCOME) incomes++
            }
        }
        Pair(counts, incomes)
    }
    val txCountByDay = txStats.first
    val incomeCount = txStats.second

    val debtStats = remember(debtSummaries, startEpoch, endEpoch) {
        val days = HashSet<Long>()
        var active = 0
        for (s in debtSummaries) {
            if (!s.isSettled) {
                active++
                if (s.debt.createdEpochDay in startEpoch..endEpoch) days.add(s.debt.createdEpochDay)
                s.debt.dueEpochDay?.let { due -> if (due in startEpoch..endEpoch) days.add(due) }
            }
        }
        Pair(days, active)
    }
    val debtDays = debtStats.first
    val activeDebtCount = debtStats.second

    val scrollState = rememberScrollState()
    val cellWidth = 22.dp
    val ringSize = 18.dp
    val density = LocalDensity.current
    val cellWidthPx = with(density) { cellWidth.toPx() }
    val ringSizePx = with(density) { ringSize.toPx() }
    val monthTotalWidth = cellWidth * daysInMonth

    val dayMeta = remember(ym) {
        List(daysInMonth) { idx ->
            val date = ym.atDay(idx + 1)
            Triple(idx + 1, date.toEpochDay(), Formatters.weekdayInitialId(date.dayOfWeek))
        }
    }

    val selectedIndex = (selectedDay - startEpoch).toInt()
    val selectionInMonth = selectedIndex in 0 until daysInMonth
    val targetRingX = if (selectionInMonth) {
        selectedIndex * cellWidthPx + (cellWidthPx - ringSizePx) / 2f
    } else {
        0f
    }
    val animatedRingX by animateFloatAsState(
        targetValue = targetRingX,
        animationSpec = if (calendarGlide && !reducedMotion) {
            tween(durationMillis = 320, easing = StandardCubic)
        } else {
            androidx.compose.animation.core.snap()
        },
        label = "timelineRingX"
    )
    val selectedHasDebt = selectionInMonth && selectedDay in debtDays

    LaunchedEffect(year, month) {
        val selectedDate = LocalDate.ofEpochDay(selectedDay)
        if (selectedDate.year == ym.year && selectedDate.monthValue == ym.monthValue) {
            val target = ((selectedDate.dayOfMonth - 8).coerceAtLeast(0) * cellWidthPx).toInt()
            if (calendarGlide && !reducedMotion) {
                scrollState.animateScrollTo(target, tween(durationMillis = 260, easing = FastOutSlowInEasing))
            } else {
                scrollState.scrollTo(target)
            }
        } else {
            if (calendarGlide && !reducedMotion) {
                scrollState.animateScrollTo(0, tween(durationMillis = 220, easing = FastOutSlowInEasing))
            } else {
                scrollState.scrollTo(0)
            }
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = Formatters.monthYearUpper(ym.year, ym.monthValue),
                    color = p.textPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.1.sp,
                    maxLines = 1
                )
                Spacer(Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable { onShiftMonth(-1) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Bulan sebelumnya",
                        tint = p.textMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable { onShiftMonth(1) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Bulan berikutnya",
                        tint = p.textMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            val meta = remember(daysInMonth, incomeCount, activeDebtCount, p.textMuted, p.danger) {
                buildAnnotatedString {
                    withStyle(SpanStyle(color = p.textMuted)) {
                        append("$daysInMonth hari · $incomeCount pemasukan · ")
                    }
                    withStyle(SpanStyle(color = if (activeDebtCount > 0) p.danger else p.textMuted)) {
                        append("$activeDebtCount utang")
                    }
                }
            }
            Text(
                text = meta,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = if (activeDebtCount > 0) {
                    Modifier.clickable(onClick = onOpenDebts).padding(vertical = 4.dp)
                } else {
                    Modifier.padding(vertical = 4.dp)
                }
            )
        }

        Spacer(Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
        ) {
            Column(modifier = Modifier.width(monthTotalWidth)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(22.dp)
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val cy = size.height / 2f
                        val half = cellWidthPx / 2f
                        val endX = size.width - half
                        if (endX > half) {
                            drawLine(
                                color = p.hairline,
                                start = Offset(half, cy),
                                end = Offset(endX, cy),
                                strokeWidth = 1.dp.toPx()
                            )
                        }
                        val dotRadius = 3.2.dp.toPx()
                        val maskRadius = dotRadius + 1.4.dp.toPx()
                        val strokeWidth = 1.dp.toPx()
                        for (i in 0 until daysInMonth) {
                            val epoch = dayMeta[i].second
                            val cx = half + i * cellWidthPx
                            val hasDebt = epoch in debtDays
                            val hasTx = txCountByDay.containsKey(epoch)
                            drawCircle(color = p.bgCanvas, radius = maskRadius, center = Offset(cx, cy))
                            when {
                                hasDebt -> drawCircle(color = p.dotDebt, radius = dotRadius, center = Offset(cx, cy))
                                hasTx -> drawCircle(color = p.dotActive, radius = dotRadius, center = Offset(cx, cy))
                                else -> drawCircle(
                                    color = p.dotEmpty,
                                    radius = dotRadius,
                                    center = Offset(cx, cy),
                                    style = Stroke(width = strokeWidth)
                                )
                            }
                        }
                    }

                    if (selectionInMonth) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .offset { IntOffset(animatedRingX.roundToInt(), 0) }
                                .size(ringSize)
                                .clip(CircleShape)
                                .background(p.bgCanvas)
                                .border(1.25.dp, p.focus, CircleShape)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (selectedHasDebt) p.dotDebt else p.focus)
                            )
                        }
                    }

                    Row(modifier = Modifier.matchParentSize()) {
                        dayMeta.forEach { (_, epoch, _) ->
                            val isSelected = epoch == selectedDay
                            val hasDebt = epoch in debtDays
                            val tapSource = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .width(cellWidth)
                                    .height(22.dp)
                                    .semantics {
                                        val count = txCountByDay[epoch] ?: 0
                                        contentDescription = "${Formatters.fullDate(epoch)}, $count transaksi" +
                                            if (hasDebt) ", ada utang" else ""
                                    }
                                    .selectable(
                                        selected = isSelected,
                                        interactionSource = tapSource,
                                        indication = null,
                                        role = Role.Button
                                    ) {
                                        onSelectDay(epoch)
                                    }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
                    dayMeta.forEach { (day, epoch, dow) ->
                        val isSelected = epoch == selectedDay
                        val showDayNumber = day == 1 || day % 5 == 0 || day == daysInMonth || isSelected
                        val tapSource = remember { MutableInteractionSource() }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(cellWidth)
                                .clickable(
                                    interactionSource = tapSource,
                                    indication = null
                                ) { onSelectDay(epoch) }
                        ) {
                            Box(
                                modifier = Modifier.height(16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (showDayNumber) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = day.toString(),
                                            color = if (isSelected) p.textPrimary else p.textMuted,
                                            fontSize = 10.sp,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                            style = TextStyle(fontFeatureSettings = "tnum")
                                        )
                                        if (isSelected) {
                                            Box(
                                                modifier = Modifier
                                                    .width(12.dp)
                                                    .height(1.dp)
                                                    .background(p.focus)
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = dow,
                                color = if (isSelected) p.textSecondary else p.textDim,
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }
        }
    }
}
