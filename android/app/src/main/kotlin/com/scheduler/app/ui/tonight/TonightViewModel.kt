package com.scheduler.app.ui.tonight

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scheduler.app.AppContainer
import com.scheduler.domain.model.Category
import com.scheduler.domain.model.Entry
import com.scheduler.domain.model.EntryType
import com.scheduler.domain.usecase.CarryOver
import com.scheduler.domain.usecase.EditScope
import com.scheduler.domain.usecase.PlanningStreak
import com.scheduler.domain.usecase.QuickAddParser
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.ceil
import kotlin.math.max

class TonightViewModel(private val c: AppContainer) : ViewModel() {

    /** The evening being planned. Before 5 AM this is still "yesterday". */
    private val nightFlow = MutableStateFlow(PlanningStreak.nightOf(LocalDateTime.now()))
    private val night: LocalDate get() = nightFlow.value
    val tomorrow: LocalDate get() = night.plusDays(1)

    /** 0 = review today, 1 = brain dump, 2 = all set. */
    val step = MutableStateFlow(0)

    val categories: StateFlow<List<Category>> =
        c.categories.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Open tasks for tonight's day. A task disappears from here once it is moved or cancelled. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val candidates: StateFlow<List<Entry>> =
        nightFlow
            .flatMapLatest { n -> c.entries.observeBetween(n, n).map { CarryOver.candidates(it, n) } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val tomorrowEntries: StateFlow<List<Entry>> =
        nightFlow
            .flatMapLatest { n -> c.entries.observeBetween(n.plusDays(1), n.plusDays(1)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val nights: StateFlow<Set<LocalDate>> =
        c.planning.observeNights().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val streak: Int get() = PlanningStreak.current(nights.value, night)

    val nightDate: LocalDate get() = night

    // ---- carry over (always an explicit choice by the user) ----

    fun moveTo(entry: Entry, date: LocalDate) {
        viewModelScope.launch { c.actions.move(entry, date, EditScope.THIS) }
    }

    fun moveAllToTomorrow() {
        val list = candidates.value
        viewModelScope.launch { list.forEach { c.actions.move(it, tomorrow, EditScope.THIS) } }
    }

    fun cancelTask(entry: Entry) {
        viewModelScope.launch { c.actions.cancel(entry) }
    }

    // ---- brain dump ----

    fun quickAdd(text: String, type: EntryType) {
        val parsed = QuickAddParser.parse(text, night)
        val title = parsed.title.ifBlank { text.trim() }
        if (title.isBlank()) return
        viewModelScope.launch {
            c.actions.create(
                Entry(type = type, title = title.take(Entry.MAX_TITLE), date = parsed.date ?: tomorrow, time = parsed.time),
                recurrence = null,
            )
        }
    }

    fun toggleDone(entry: Entry) {
        viewModelScope.launch { c.actions.setDone(entry, !entry.isDone()) }
    }

    private fun Entry.isDone() = status == com.scheduler.domain.model.EntryStatus.DONE

    // ---- timer ----

    val timerSeconds = MutableStateFlow(TIMER_SECONDS)
    val timerRunning = MutableStateFlow(false)
    private var timerJob: Job? = null

    fun toggleTimer() {
        if (timerRunning.value) {
            timerJob?.cancel()
            timerRunning.value = false
            return
        }
        if (timerSeconds.value <= 0) timerSeconds.value = TIMER_SECONDS
        val endAt = SystemClock.elapsedRealtime() + timerSeconds.value * 1000L
        timerRunning.value = true
        timerJob = viewModelScope.launch {
            // Derive the time left from the clock each tick, so the timer does not drift.
            while (isActive) {
                val left = max(0, ceil((endAt - SystemClock.elapsedRealtime()) / 1000.0).toInt())
                timerSeconds.value = left
                if (left == 0) break
                delay(250)
            }
            timerRunning.value = false
        }
    }

    // ---- flow control ----

    fun next() {
        step.value = (step.value + 1).coerceAtMost(2)
    }

    fun back() {
        step.value = (step.value - 1).coerceAtLeast(0)
    }

    /** Counts tonight toward the planning streak and shows the "all set" screen. */
    fun finish() {
        timerJob?.cancel()
        timerRunning.value = false
        viewModelScope.launch {
            c.planning.markPlanned(night)
            step.value = 2
        }
    }

    /** Called when the flow is closed, so the next visit starts fresh. */
    fun reset() {
        timerJob?.cancel()
        timerRunning.value = false
        timerSeconds.value = TIMER_SECONDS
        step.value = 0
        nightFlow.value = PlanningStreak.nightOf(LocalDateTime.now())
    }

    private companion object {
        const val TIMER_SECONDS = 300
    }
}
