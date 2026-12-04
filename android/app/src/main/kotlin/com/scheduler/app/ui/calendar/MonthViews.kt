package com.scheduler.app.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scheduler.app.ui.common.narrow
import com.scheduler.app.ui.theme.LocalPalette
import com.scheduler.app.ui.theme.Semantic
import com.scheduler.domain.model.Entry
import com.scheduler.domain.model.EntryStatus
import com.scheduler.domain.model.EntryType
import com.scheduler.domain.usecase.CalendarMath
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt

private class DragState {
    var entry by mutableStateOf<Entry?>(null)
    var pointer by mutableStateOf(Offset.Zero)
    var hover by mutableStateOf<LocalDate?>(null)
}

@Composable
private fun WeekdayHeader(weekStart: DayOfWeek, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        CalendarMath.orderedWeekdays(weekStart).forEach {
            Text(
                it.narrow(),
                Modifier.weight(1f),
                color = LocalPalette.current.muted,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * Full month with each day's entries as chips. Long-press a chip and drag it onto another
 * day to move it. Tapping a day reports it through [onTapDay].
 */
@Composable
fun MonthGrid(
    days: List<LocalDate>,
    month: YearMonth,
    weekStart: DayOfWeek,
    today: LocalDate,
    selected: LocalDate,
    byDate: Map<LocalDate, List<Entry>>,
    maxChips: Int,
    onTapDay: (LocalDate) -> Unit,
    onMove: (Entry, LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalPalette.current
    val drag = remember { DragState() }
    val cellBounds = remember { HashMap<LocalDate, Rect>() }
    var containerOrigin by remember { mutableStateOf(Offset.Zero) }
    val onMoveState = rememberUpdatedState(onMove)

    fun dayAt(point: Offset): LocalDate? = cellBounds.entries.firstOrNull { it.value.contains(point) }?.key

    Column(
        modifier
            .fillMaxSize()
            .onGloballyPositioned { containerOrigin = it.positionInRoot() },
    ) {
        WeekdayHeader(weekStart)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Column(Modifier.fillMaxSize()) {
                days.chunked(7).forEach { week ->
                    Row(Modifier.weight(1f).fillMaxWidth()) {
                        week.forEach { day ->
                            val items = byDate[day].orEmpty()
                            val isDropTarget = drag.entry != null && drag.hover == day
                            Column(
                                Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                                    .border(0.5.dp, p.border)
                                    .background(
                                        when {
                                            isDropTarget -> Semantic.Ok.copy(alpha = .22f)
                                            day == selected -> p.surface
                                            else -> Color.Transparent
                                        },
                                    )
                                    .onGloballyPositioned { cellBounds[day] = it.boundsInRoot() }
                                    .semantics { contentDescription = "$day, ${items.size} entries" }
                                    .clickable { onTapDay(day) }
                                    .padding(2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                DayNumber(day, month, today)
                                items.take(maxChips).forEach { entry ->
                                    ChipItem(
                                        entry = entry,
                                        dragging = drag.entry?.let { it.id == entry.id && it.date == entry.date } == true,
                                        onDragStart = { origin ->
                                            drag.entry = entry
                                            drag.pointer = origin
                                            drag.hover = dayAt(origin)
                                        },
                                        onDragBy = { delta ->
                                            drag.pointer += delta
                                            drag.hover = dayAt(drag.pointer)
                                        },
                                        onDragEnd = {
                                            val dragged = drag.entry
                                            val target = drag.hover
                                            drag.entry = null
                                            drag.hover = null
                                            if (dragged != null && target != null && target != dragged.date) {
                                                onMoveState.value(dragged, target)
                                            }
                                        },
                                    )
                                }
                                if (items.size > maxChips) {
                                    Text("+${items.size - maxChips}", color = p.muted, fontSize = 10.sp)
                                }
                            }
                        }
                    }
                }
            }
            drag.entry?.let { dragged ->
                Text(
                    dragged.title,
                    Modifier
                        .offset {
                            IntOffset(
                                (drag.pointer.x - containerOrigin.x - 60.dp.toPx()).roundToInt(),
                                (drag.pointer.y - containerOrigin.y - 40.dp.toPx()).roundToInt(),
                            )
                        }
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (dragged.type == EntryType.REMINDER) Semantic.ReminderBlue else Semantic.TaskGreen)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    color = if (dragged.type == EntryType.REMINDER) Semantic.OnReminder else Semantic.OnTask,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun DayNumber(day: LocalDate, month: YearMonth, today: LocalDate) {
    val p = LocalPalette.current
    val isToday = day == today
    val outside = YearMonth.from(day) != month
    Box(
        Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(if (isToday) p.accent else Color.Transparent),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            day.dayOfMonth.toString(),
            fontSize = 11.sp,
            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
            color = when {
                isToday -> p.onAccent
                outside -> p.muted.copy(alpha = .45f)
                else -> p.muted
            },
        )
    }
}

@Composable
private fun ChipItem(
    entry: Entry,
    dragging: Boolean,
    onDragStart: (Offset) -> Unit,
    onDragBy: (Offset) -> Unit,
    onDragEnd: () -> Unit,
) {
    val p = LocalPalette.current
    var origin by remember { mutableStateOf(Offset.Zero) }
    val start = rememberUpdatedState(onDragStart)
    val by = rememberUpdatedState(onDragBy)
    val end = rememberUpdatedState(onDragEnd)
    val done = entry.status == EntryStatus.DONE
    val cancelled = entry.status == EntryStatus.CANCELLED
    val bg = when {
        done || cancelled -> p.border
        entry.type == EntryType.REMINDER -> Semantic.ReminderBlue
        else -> Semantic.TaskGreen
    }
    val fg = when {
        done || cancelled -> p.muted
        entry.type == EntryType.REMINDER -> Semantic.OnReminder
        else -> Semantic.OnTask
    }
    Text(
        (if (entry.recurrenceId != null) "↻ " else "") + entry.title,
        Modifier
            .fillMaxWidth()
            .padding(top = 2.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(if (dragging) bg.copy(alpha = .35f) else bg)
            .onGloballyPositioned { origin = it.positionInRoot() }
            .pointerInput(entry.id, entry.date) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { offset -> start.value(origin + offset) },
                    onDrag = { change, amount ->
                        change.consume()
                        by.value(amount)
                    },
                    onDragEnd = { end.value() },
                    onDragCancel = { end.value() },
                )
            }
            .padding(horizontal = 4.dp),
        color = fg,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textDecoration = if (done || cancelled) TextDecoration.LineThrough else null,
    )
}

/** Compact month: day numbers with a green dot for tasks and a blue dot for reminders. */
@Composable
fun CompactMonth(
    days: List<LocalDate>,
    month: YearMonth,
    weekStart: DayOfWeek,
    today: LocalDate,
    selected: LocalDate,
    byDate: Map<LocalDate, List<Entry>>,
    onSelect: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalPalette.current
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp))
            .background(p.surface)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        WeekdayHeader(weekStart)
        days.chunked(7).forEach { week ->
            DayStrip(week, month, today, selected, byDate, onSelect)
        }
    }
}

/** One row of day cells, shared by the compact month and the week view. */
@Composable
fun DayStrip(
    week: List<LocalDate>,
    month: YearMonth?,
    today: LocalDate,
    selected: LocalDate,
    byDate: Map<LocalDate, List<Entry>>,
    onSelect: (LocalDate) -> Unit,
) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth()) {
        week.forEach { day ->
            val items = byDate[day].orEmpty()
            val isSelected = day == selected
            val outside = month != null && YearMonth.from(day) != month
            Column(
                Modifier
                    .weight(1f)
                    .height(46.dp)
                    .clickable { onSelect(day) }
                    .semantics { contentDescription = "$day, ${items.size} entries" },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) p.accent else Color.Transparent)
                        .then(if (day == today && !isSelected) Modifier.border(1.5.dp, p.accent, CircleShape) else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        day.dayOfMonth.toString(),
                        fontSize = 14.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = when {
                            isSelected -> p.onAccent
                            outside -> p.muted.copy(alpha = .45f)
                            else -> p.text
                        },
                    )
                }
                Row(Modifier.padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    if (items.any { it.type == EntryType.TASK }) Dot(Semantic.TaskGreen)
                    if (items.any { it.type == EntryType.REMINDER }) Dot(Semantic.ReminderBlue)
                    if (items.isEmpty()) Box(Modifier.size(5.dp))
                }
            }
        }
    }
}

@Composable
private fun Dot(color: Color) = Box(Modifier.size(5.dp).clip(CircleShape).background(color))
