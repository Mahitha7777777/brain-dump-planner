package com.scheduler.app.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scheduler.app.ui.common.ScopeDialog
import com.scheduler.app.ui.common.SegmentedControl
import com.scheduler.app.ui.common.label
import com.scheduler.app.ui.common.longLabel
import com.scheduler.app.ui.common.weekRangeLabel
import com.scheduler.app.ui.entry.EditorRequest
import com.scheduler.app.ui.entry.EntryEditorSheet
import com.scheduler.app.ui.theme.LocalPalette
import com.scheduler.domain.model.Entry
import com.scheduler.domain.usecase.CalendarMath
import com.scheduler.domain.usecase.EditScope
import java.time.LocalDate

@Composable
fun CalendarScreen(vm: CalendarViewModel, wide: Boolean, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val mode by vm.mode.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()
    val month by vm.month.collectAsStateWithLifecycle()
    val entries by vm.entries.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()

    val today = LocalDate.now()
    val days = remember(month, settings.weekStart) { CalendarMath.monthGrid(month, settings.weekStart) }
    val week = remember(selected, settings.weekStart) { CalendarMath.weekOf(selected, settings.weekStart) }
    val byDate = remember(entries) { entries.groupBy { it.date } }
    val categoryById = remember(categories) { categories.associateBy { it.id } }

    var editor by remember { mutableStateOf<EditorRequest?>(null) }
    var pendingMove by remember { mutableStateOf<Pair<Entry, LocalDate>?>(null) }

    val handlers = remember(vm) {
        EntryHandlers(
            onToggle = vm::toggleDone,
            onOpen = { editor = EditorRequest(it, it.date) },
            onRestore = vm::restore,
        )
    }

    fun requestMove(entry: Entry, to: LocalDate) {
        if (entry.recurrenceId != null) pendingMove = entry to to else vm.move(entry, to, EditScope.ALL)
    }

    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            // Title row
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    when (mode) {
                        CalendarMode.MONTH -> month.label()
                        CalendarMode.WEEK -> weekRangeLabel(week)
                        CalendarMode.DAY -> selected.longLabel()
                    },
                    Modifier.weight(1f),
                    color = p.text, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                )
                BarButton("‹", "Previous") { vm.step(-1) }
                BarButton("›", "Next") { vm.step(1) }
                BarButton(today.dayOfMonth.toString(), "Go to today") { vm.goToday() }
            }
            SegmentedControl(
                listOf("Month", "Week", "Day"),
                mode.ordinal,
                { vm.setMode(CalendarMode.entries[it]) },
                Modifier.padding(horizontal = 16.dp, vertical = 8.dp).then(if (wide) Modifier.width(320.dp) else Modifier.fillMaxWidth()),
            )

            val monthGrid: @Composable (Modifier) -> Unit = { m ->
                MonthGrid(
                    days = days, month = month, weekStart = settings.weekStart, today = today, selected = selected,
                    byDate = byDate, maxChips = if (wide) 4 else 3,
                    onTapDay = { day ->
                        vm.select(day)
                        // On a phone the grid has no room for details, so a tap opens the day.
                        if (!wide) vm.setMode(CalendarMode.DAY)
                    },
                    onMove = ::requestMove,
                    modifier = m,
                )
            }
            val compact: @Composable () -> Unit = {
                CompactMonth(days, month, settings.weekStart, today, selected, byDate, vm::select)
            }
            val agenda: @Composable (Modifier) -> Unit = { m ->
                DayAgenda(selected, byDate[selected].orEmpty(), categoryById, handlers, m)
            }

            when {
                mode == CalendarMode.MONTH && wide -> Row(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
                    monthGrid(Modifier.weight(1f))
                    Box(Modifier.width(380.dp).fillMaxHeight().clip(RoundedCornerShape(16.dp)).background(p.surface)) {
                        agenda(Modifier.fillMaxSize())
                    }
                }
                mode == CalendarMode.MONTH -> monthGrid(Modifier.fillMaxSize().padding(horizontal = 4.dp))

                mode == CalendarMode.WEEK && wide -> WeekList(
                    week, today, selected, byDate, categoryById, handlers, vm::select, columns = true, modifier = Modifier.fillMaxSize(),
                )
                mode == CalendarMode.WEEK -> Column(Modifier.fillMaxSize()) {
                    Box(Modifier.clip(RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp)).background(p.surface).padding(horizontal = 8.dp, vertical = 4.dp)) {
                        DayStrip(week, null, today, selected, byDate, vm::select)
                    }
                    WeekList(week, today, selected, byDate, categoryById, handlers, vm::select, columns = false, modifier = Modifier.fillMaxSize())
                }

                wide -> Row(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
                    Box(Modifier.width(380.dp)) { compact() }
                    agenda(Modifier.weight(1f).fillMaxHeight())
                }
                else -> Column(Modifier.fillMaxSize()) {
                    compact()
                    agenda(Modifier.fillMaxSize())
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = { editor = EditorRequest(null, selected) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            containerColor = p.accent,
            contentColor = p.onAccent,
        ) {
            Text("＋  Add", fontWeight = FontWeight.Bold)
        }
    }

    editor?.let { request ->
        EntryEditorSheet(
            request = request,
            categories = categories,
            weekStart = settings.weekStart,
            defaultAlertMinutes = settings.defaultAlertOffsetMinutes,
            loadRecurrence = vm::recurrenceOf,
            onSave = vm::save,
            onDelete = vm::delete,
            onDismiss = { editor = null },
        )
    }

    pendingMove?.let { (entry, target) ->
        ScopeDialog(
            title = "Move a repeating entry",
            message = "Move \"${entry.title}\" to ${target.longLabel()}. Which entries should move?",
            onPick = { scope -> pendingMove = null; vm.move(entry, target, scope) },
            onDismiss = { pendingMove = null },
        )
    }
}

@Composable
private fun BarButton(text: String, description: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        Modifier
            .padding(start = 6.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(p.surface)
            .clickable(onClickLabel = description, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = p.accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}
