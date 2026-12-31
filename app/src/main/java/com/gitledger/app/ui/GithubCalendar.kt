package com.gitledger.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gitledger.app.domain.DebtSummary
import com.gitledger.app.domain.Formatters
import com.gitledger.app.domain.Transaction
import com.gitledger.app.domain.TransactionKind
import java.time.LocalDate
import java.time.YearMonth

private enum class TimelineDotKind {
    EMPTY,
    ACTIVITY,
    DEBT
}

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
    modifier: Modifier = Modifier
) {
    val p = LocalGitHubPalette.current
    val ym = remember(year, month) { YearMonth.of(year.coerceIn(2000, 2100), month.coerceIn(1, 12)) }
    val daysInMonth = ym.lengthOfMonth()
    val startEpoch = ym.atDay(1).toEpochDay()
    val endEpoch = ym.atEndOfMonth().toEpochDay()

    val txByDay = remember(transactions, startEpoch, endEpoch) {
        transactions.filter { it.dateEpochDay in startEpoch..endEpoch }.groupBy { it.dateEpochDay }
    }
    val debtDays = remember(debtSummaries, startEpoch, endEpoch) {
        buildSet {
            debtSummaries.forEach { s ->
                if (!s.isSettled) {
                    if (s.debt.createdEpochDay in startEpoch..endEpoch) add(s.debt.createdEpochDay)
                    s.debt.dueEpochDay?.let { due -> if (due in startEpoch..endEpoch) add(due) }
                }
            }
        }
    }

    val incomeCount = remember(txByDay) {
        txByDay.values.flatten().count { it.kind == TransactionKind.INCOME }
    }
    val activeDebtCount = remember(debtSummaries) {
        debtSummaries.count { !it.isSettled }
    }

    val scrollState = rememberScrollState()
    val cellWidth = 22.dp
    val density = LocalDensity.current
    val cellWidthPx = with(density) { cellWidth.toPx() }

    LaunchedEffect(year, month, selectedDay) {
        val selectedDate = LocalDate.ofEpochDay(selectedDay)
        if (selectedDate.year == ym.year && selectedDate.monthValue == ym.monthValue) {
            val target = ((selectedDate.dayOfMonth - 8).coerceAtLeast(0) * cellWidthPx).toInt()
            scrollState.scrollTo(target)
        } else {
            scrollState.scrollTo(0)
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

            val meta = buildAnnotatedString {
                withStyle(SpanStyle(color = p.textMuted)) {
                    append("$daysInMonth hari · $incomeCount pemasukan · ")
                }
                withStyle(SpanStyle(color = if (activeDebtCount > 0) p.danger else p.textMuted)) {
                    append("$activeDebtCount utang")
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
            Row(verticalAlignment = Alignment.Top) {
                for (day in 1..daysInMonth) {
                    val date = ym.atDay(day)
                    val epoch = date.toEpochDay()
                    val isSelected = epoch == selectedDay
                    val hasDebt = epoch in debtDays
                    val hasTx = txByDay.containsKey(epoch)
                    val dotKind = when {
                        hasDebt -> TimelineDotKind.DEBT
                        hasTx -> TimelineDotKind.ACTIVITY
                        else -> TimelineDotKind.EMPTY
                    }
                    val showDayNumber = day == 1 || day % 5 == 0 || day == daysInMonth || isSelected
                    val isFirst = day == 1
                    val isLast = day == daysInMonth

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(cellWidth)
                            .semantics {
                                val txCount = txByDay[epoch]?.size ?: 0
                                contentDescription = "${Formatters.fullDate(epoch)}, $txCount transaksi" +
                                    if (hasDebt) ", ada utang" else ""
                            }
                            .selectable(selected = isSelected, role = Role.Button) {
                                onSelectDay(epoch)
                            }
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(22.dp)
                        ) {
                            val cy = size.height / 2f
                            val cx = size.width / 2f
                            if (!isFirst) {
                                drawLine(
                                    color = p.hairline,
                                    start = Offset(0f, cy),
                                    end = Offset(cx, cy),
                                    strokeWidth = 1.dp.toPx()
                                )
                            }
                            if (!isLast) {
                                drawLine(
                                    color = p.hairline,
                                    start = Offset(cx, cy),
                                    end = Offset(size.width, cy),
                                    strokeWidth = 1.dp.toPx()
                                )
                            }

                            val dotRadius = 3.2.dp.toPx()
                            when {
                                isSelected -> {
                                    drawCircle(
                                        color = p.bgCanvas,
                                        radius = 9.dp.toPx(),
                                        center = Offset(cx, cy)
                                    )
                                    drawCircle(
                                        color = p.focus,
                                        radius = 8.dp.toPx(),
                                        center = Offset(cx, cy),
                                        style = Stroke(width = 1.25.dp.toPx())
                                    )
                                    drawCircle(
                                        color = if (hasDebt) p.dotDebt else p.focus,
                                        radius = 3.dp.toPx(),
                                        center = Offset(cx, cy)
                                    )
                                }
                                dotKind == TimelineDotKind.DEBT -> {
                                    drawCircle(
                                        color = p.bgCanvas,
                                        radius = dotRadius + 1.5.dp.toPx(),
                                        center = Offset(cx, cy)
                                    )
                                    drawCircle(
                                        color = p.dotDebt,
                                        radius = dotRadius,
                                        center = Offset(cx, cy)
                                    )
                                }
                                dotKind == TimelineDotKind.ACTIVITY -> {
                                    drawCircle(
                                        color = p.bgCanvas,
                                        radius = dotRadius + 1.5.dp.toPx(),
                                        center = Offset(cx, cy)
                                    )
                                    drawCircle(
                                        color = p.dotActive,
                                        radius = dotRadius,
                                        center = Offset(cx, cy)
                                    )
                                }
                                else -> {
                                    drawCircle(
                                        color = p.bgCanvas,
                                        radius = dotRadius + 0.5.dp.toPx(),
                                        center = Offset(cx, cy)
                                    )
                                    drawCircle(
                                        color = p.dotEmpty,
                                        radius = dotRadius,
                                        center = Offset(cx, cy),
                                        style = Stroke(width = 1.dp.toPx())
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(6.dp))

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
                            text = Formatters.weekdayInitialId(date.dayOfWeek),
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
