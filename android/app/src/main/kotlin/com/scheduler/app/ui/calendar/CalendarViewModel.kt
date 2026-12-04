package com.scheduler.app.ui.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scheduler.app.AppContainer
import com.scheduler.domain.model.Category
import com.scheduler.domain.model.Entry
import com.scheduler.domain.model.Recurrence
import com.scheduler.domain.model.Settings
import com.scheduler.domain.usecase.CalendarMath
import com.scheduler.domain.usecase.EditScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

enum class CalendarMode { MONTH, WEEK, DAY }

class CalendarViewModel(private val c: AppContainer) : ViewModel() {

    val mode = MutableStateFlow(CalendarMode.MONTH)
    val selected = MutableStateFlow(LocalDate.now())

    /** The month shown in the grid. Always follows [selected]. */
    val month = MutableStateFlow(YearMonth.now())

    val settings: StateFlow<Settings> =
        c.settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())

    val categories: StateFlow<List<Category>> =
        c.categories.observeAll().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Entries for the whole 6-week grid of [month], so every view reads from one query. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val entries: StateFlow<List<Entry>> =
        combine(month, settings) { m, s -> CalendarMath.monthGrid(m, s.weekStart) }
            .flatMapLatest { days -> c.entries.observeBetween(days.first(), days.last()) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun setMode(value: CalendarMode) {
        mode.value = value
    }

    fun select(date: LocalDate) {
        selected.value = date
        month.value = YearMonth.from(date)
    }

    fun goToday() = select(LocalDate.now())

    /** Previous or next month, week or day, depending on the current view. */
    fun step(delta: Int) {
        when (mode.value) {
            CalendarMode.MONTH -> {
                val next = month.value.plusMonths(delta.toLong())
                select(if (next == YearMonth.now()) LocalDate.now() else next.atDay(1))
            }
            CalendarMode.WEEK -> select(selected.value.plusWeeks(delta.toLong()))
            CalendarMode.DAY -> select(selected.value.plusDays(delta.toLong()))
        }
    }

    suspend fun recurrenceOf(id: Long): Recurrence? = c.entries.getRecurrence(id)

    fun toggleDone(entry: Entry) = launch { c.actions.setDone(entry, entry.status != com.scheduler.domain.model.EntryStatus.DONE) }

    fun restore(entry: Entry) = launch { c.actions.restore(entry) }

    fun cancel(entry: Entry) = launch { c.actions.cancel(entry) }

    fun move(entry: Entry, to: LocalDate, scope: EditScope) = launch { c.actions.move(entry, to, scope) }

    fun delete(entry: Entry, scope: EditScope) = launch { c.actions.delete(entry, scope) }

    fun save(original: Entry?, edited: Entry, recurrence: Recurrence?, scope: EditScope?) = launch {
        if (original == null) c.actions.create(edited, recurrence)
        else c.actions.update(original, edited, recurrence, scope ?: EditScope.ALL)
    }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}
