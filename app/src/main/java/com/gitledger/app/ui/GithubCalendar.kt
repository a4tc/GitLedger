package com.gitledger.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gitledger.app.domain.CalendarMode
import com.gitledger.app.domain.CellTone
import com.gitledger.app.domain.DayCell
import com.gitledger.app.domain.Formatters
import java.time.LocalDate
import java.time.Month
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale

private fun toneColor(tone: CellTone, p: GitHubPalette): Color = when (tone) {
    CellTone.EMPTY -> p.cellEmpty
    CellTone.POS_1 -> p.pos1
    CellTone.POS_2 -> p.pos2
    CellTone.POS_3 -> p.pos3
    CellTone.POS_4 -> p.pos4
    CellTone.NEG_1 -> p.neg1
    CellTone.NEG_2 -> p.neg2
    CellTone.NEG_3 -> p.neg3
    CellTone.NEG_4 -> p.neg4
}

@Composable
fun GithubCalendarCard(
    weeks: List<List<DayCell>>,
    year: Int,
    mode: CalendarMode,
    selectedDay: Long,
    onSelectDay: (Long) -> Unit,
    onModeChange: (CalendarMode) -> Unit,
    onYearChange: (Int) -> Unit
) {
    val p = LocalGitHubPalette.current
    val listState = rememberLazyListState()
    val cellSize = 15.dp
    // Hit area larger than visual cell; pitch stays compact, gap is padding.
    val hitSize = 20.dp
    val cellGap = 0.dp
    val shape = RoundedCornerShape(16.dp)
    val selectedCell = remember(weeks, selectedDay) {
        weeks.asSequence().flatten().firstOrNull { it.dateEpochDay == selectedDay }
    }

    LaunchedEffect(year, weeks.size) {
        if (weeks.isNotEmpty()) {
            listState.scrollToItem((weeks.size - 1).coerceAtLeast(0))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(p.glassElevated, p.glassSurface)
                )
            )
            .border(1.dp, p.glassBorder, shape)
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                CalendarMode.entries.forEach { m ->
                    val active = m == mode
                    val label = when (m) {
                        CalendarMode.NET -> "Net"
                        CalendarMode.EXPENSE -> "Keluar"
                        CalendarMode.INCOME -> "Masuk"
                    }
                    Text(
                        text = label,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (active) p.textPrimary else p.textMuted,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) p.bgSubtle else Color.Transparent)
                            .border(
                                1.dp,
                                if (active) p.glassBorder else Color.Transparent,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { onModeChange(m) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "<",
                    color = p.textMuted,
                    fontSize = 16.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onYearChange(year - 1) }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
                Text(
                    text = year.toString(),
                    color = p.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
                Text(
                    text = ">",
                    color = p.textMuted,
                    fontSize = 16.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onYearChange(year + 1) }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(verticalAlignment = Alignment.Top) {
            Column(
                modifier = Modifier.padding(top = 18.dp, end = 6.dp),
                verticalArrangement = Arrangement.spacedBy(cellGap)
            ) {
                for (r in 0 until 7) {
                    val label = when (r) {
                        1 -> "Mon"
                        3 -> "Wed"
                        5 -> "Fri"
                        else -> ""
                    }
                    Box(modifier = Modifier.height(hitSize), contentAlignment = Alignment.CenterStart) {
                        Text(text = label, color = p.textMuted, fontSize = 9.sp)
                    }
                }
            }

            LazyRow(
                state = listState,
                horizontalArrangement = Arrangement.spacedBy(cellGap),
                modifier = Modifier.weight(1f)
            ) {
                itemsIndexed(weeks, key = { _, column -> column.first().dateEpochDay }, contentType = { _, _ -> "week" }) { index, column ->
                    val firstInYear = column.firstOrNull { it.isInYear }
                    val monthLabel = if (firstInYear != null) {
                        val date = LocalDate.ofEpochDay(firstInYear.dateEpochDay)
                        val prevCol = weeks.getOrNull(index - 1)
                        val prevFirst = prevCol?.firstOrNull { it.isInYear }
                        val prevMonth = prevFirst?.let { LocalDate.ofEpochDay(it.dateEpochDay).month }
                        if (index == 0 || prevMonth != date.month) {
                            Month.of(date.monthValue).getDisplayName(JavaTextStyle.SHORT, Locale.ENGLISH)
                        } else {
                            ""
                        }
                    } else {
                        ""
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(cellGap)) {
                        Box(modifier = Modifier.height(15.dp), contentAlignment = Alignment.CenterStart) {
                            if (monthLabel.isNotEmpty()) {
                                Text(text = monthLabel, color = p.textMuted, fontSize = 9.sp, maxLines = 1)
                            }
                        }
                        column.forEach { cell ->
                            val isSelected = cell.dateEpochDay == selectedDay && cell.isInYear
                            val bg = if (cell.isInYear) toneColor(cell.tone, p) else Color.Transparent
                            val borderColor = when {
                                isSelected -> p.textPrimary
                                !cell.isInYear -> Color.Transparent
                                else -> p.cellBorder
                            }
                            Box(
                                modifier = Modifier
                                    .size(hitSize)
                                    .then(
                                        if (cell.isInYear) Modifier
                                            .semantics {
                                                contentDescription = "${Formatters.fullDate(cell.dateEpochDay)}, " +
                                                    "net ${Formatters.rupiah(cell.net, showSign = true)}, " +
                                                    "${cell.txCount} transaksi" +
                                                    if (cell.hasNote) ", ada catatan" else ""
                                            }
                                            .selectable(selected = isSelected, role = Role.Button) {
                                                onSelectDay(cell.dateEpochDay)
                                            }
                                        else Modifier
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(cellSize * 0.62f)
                                        .clip(CircleShape)
                                        .background(bg)
                                        .border(if (isSelected) 1.5.dp else 0.75.dp, borderColor, CircleShape)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val summaryText = if (selectedCell != null) {
                val metric = when (mode) {
                    CalendarMode.NET -> Formatters.rupiah(selectedCell.net, showSign = true)
                    CalendarMode.INCOME -> Formatters.rupiah(selectedCell.income)
                    CalendarMode.EXPENSE -> Formatters.rupiah(selectedCell.expense)
                }
                "${Formatters.shortDate(selectedDay)} · $metric · ${selectedCell.txCount} tx"
            } else {
                Formatters.shortDate(selectedDay)
            }
            Text(
                text = summaryText,
                color = p.textPrimary,
                fontSize = 11.sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = "Less", color = p.textMuted, fontSize = 10.sp)
                Spacer(Modifier.width(4.dp))
                val legend = when (mode) {
                    CalendarMode.EXPENSE -> listOf(CellTone.EMPTY, CellTone.NEG_1, CellTone.NEG_2, CellTone.NEG_3, CellTone.NEG_4)
                    else -> listOf(CellTone.EMPTY, CellTone.POS_1, CellTone.POS_2, CellTone.POS_3, CellTone.POS_4)
                }
                legend.forEach { tone ->
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 1.5.dp)
                            .size(10.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(toneColor(tone, p))
                            .border(0.5.dp, p.cellBorder, RoundedCornerShape(2.dp))
                    )
                }
                Spacer(Modifier.width(4.dp))
                Text(text = "More", color = p.textMuted, fontSize = 10.sp)
            }
        }
    }
}
