package com.scheduler.app.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scheduler.app.ui.common.EntryRow
import com.scheduler.app.ui.common.SectionLabel
import com.scheduler.app.ui.common.longLabel
import com.scheduler.app.ui.common.short
import com.scheduler.app.ui.theme.LocalPalette
import com.scheduler.app.ui.theme.Semantic
import com.scheduler.domain.model.Category
import com.scheduler.domain.model.Entry
import com.scheduler.domain.model.EntryStatus
import java.time.LocalDate

/** Callbacks shared by every list that shows entries. */
class EntryHandlers(
    val onToggle: (Entry) -> Unit,
    val onOpen: (Entry) -> Unit,
    val onRestore: (Entry) -> Unit,
)

/** One day's plan: progress, open items, then done and cancelled sections. */
@Composable
fun DayAgenda(
    date: LocalDate,
    entries: List<Entry>,
    categories: Map<Long, Category>,
    handlers: EntryHandlers,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
) {
    val p = LocalPalette.current
    val open = entries.filter { it.status == EntryStatus.OPEN }
    val done = entries.filter { it.status == EntryStatus.DONE }
    val cancelled = entries.filter { it.status == EntryStatus.CANCELLED }
    val counted = open.size + done.size
    val progress = if (counted == 0) 0f else done.size.toFloat() / counted

    LazyColumn(modifier, contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(7.dp)) {
        item {
            Text(date.longLabel(), fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = p.text)
            Text(
                if (counted == 0) "Nothing planned yet" else "${done.size} of $counted done",
                color = p.muted,
                fontSize = 13.sp,
            )
            Box(
                Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(p.border),
            ) {
                Box(Modifier.fillMaxWidth(progress).fillMaxHeight().background(Semantic.Ok))
            }
        }
        items(open, key = { "o${it.id}-${it.date}" }) { entry ->
            EntryRow(entry, entry.categoryId?.let(categories::get), { handlers.onToggle(entry) }, { handlers.onOpen(entry) })
        }
        if (done.isNotEmpty()) {
            item { SectionLabel("Done") }
            items(done, key = { "d${it.id}-${it.date}" }) { entry ->
                EntryRow(entry, entry.categoryId?.let(categories::get), { handlers.onToggle(entry) }, { handlers.onOpen(entry) })
            }
        }
        if (cancelled.isNotEmpty()) {
            item { SectionLabel("Cancelled") }
            items(cancelled, key = { "c${it.id}-${it.date}" }) { entry ->
                EntryRow(
                    entry, entry.categoryId?.let(categories::get),
                    onToggle = {}, onClick = { handlers.onOpen(entry) },
                    onRestore = { handlers.onRestore(entry) },
                )
            }
        }
        item { Box(Modifier.height(88.dp)) } // room for the add button
    }
}

/**
 * The days of one week. On phones the days stack in a list; on wide screens they become columns.
 */
@Composable
fun WeekList(
    week: List<LocalDate>,
    today: LocalDate,
    selected: LocalDate,
    byDate: Map<LocalDate, List<Entry>>,
    categories: Map<Long, Category>,
    handlers: EntryHandlers,
    onSelect: (LocalDate) -> Unit,
    columns: Boolean,
    modifier: Modifier = Modifier,
) {
    val p = LocalPalette.current

    @Composable
    fun DayHeader(day: LocalDate) {
        val color = if (day == selected) p.accent else p.muted
        Column(Modifier.clickable { onSelect(day) }.padding(vertical = 4.dp)) {
            Text(day.dayOfWeek.short(), color = color, fontSize = 12.sp)
            Text(
                day.dayOfMonth.toString(),
                color = if (day == today || day == selected) p.accent else p.text,
                fontSize = 22.sp,
                fontWeight = if (day == today) FontWeight.Bold else FontWeight.Normal,
            )
        }
    }

    @Composable
    fun DayEntries(day: LocalDate) {
        val items = byDate[day].orEmpty()
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (items.isEmpty()) {
                Text("Nothing planned", color = p.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp))
            }
            items.forEach { entry ->
                EntryRow(
                    entry, entry.categoryId?.let(categories::get),
                    onToggle = { handlers.onToggle(entry) },
                    onClick = { handlers.onOpen(entry) },
                    onRestore = { handlers.onRestore(entry) },
                )
            }
        }
    }

    if (columns) {
        Row(modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            week.forEach { day ->
                LazyColumn(Modifier.weight(1f).fillMaxHeight(), contentPadding = PaddingValues(bottom = 88.dp)) {
                    item { DayHeader(day); DayEntries(day) }
                }
            }
        }
    } else {
        LazyColumn(modifier, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp)) {
            items(week, key = { it.toEpochDay() }) { day ->
                Row(Modifier.padding(vertical = 6.dp)) {
                    Box(Modifier.width(52.dp)) { DayHeader(day) }
                    Box(Modifier.weight(1f)) { DayEntries(day) }
                }
            }
        }
    }
}
