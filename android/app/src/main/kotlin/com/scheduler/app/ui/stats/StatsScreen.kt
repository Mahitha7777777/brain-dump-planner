package com.scheduler.app.ui.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.scheduler.app.AppContainer
import com.scheduler.app.ui.common.Pill
import com.scheduler.app.ui.common.SectionLabel
import com.scheduler.app.ui.common.SegmentedControl
import com.scheduler.app.ui.common.color
import com.scheduler.app.ui.theme.LocalPalette
import com.scheduler.app.ui.theme.Semantic
import com.scheduler.domain.model.Category
import com.scheduler.domain.usecase.PlanningStreak
import com.scheduler.domain.usecase.Stats
import com.scheduler.domain.usecase.StatsCalculator
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.YearMonth

enum class StatsRange(val label: String) { WEEK("Week"), MONTH("Month"), YEAR("Year") }

data class StatsState(
    val stats: Stats,
    val streak: Int,
    val nights: Set<LocalDate>,
    val today: LocalDate,
)

class StatsViewModel(c: AppContainer) : ViewModel() {
    val range = MutableStateFlow(StatsRange.MONTH)

    val categories: StateFlow<List<Category>> =
        c.categories.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<StatsState?> =
        combine(range, c.settings.settings) { r, s -> r to s }
            .flatMapLatest { (r, s) ->
                val today = LocalDate.now()
                val (from, to) = when (r) {
                    StatsRange.WEEK -> today.minusDays(((today.dayOfWeek.value - s.weekStart.value + 7) % 7).toLong())
                        .let { it to it.plusDays(6) }
                    StatsRange.MONTH -> YearMonth.from(today).let { it.atDay(1) to it.atEndOfMonth() }
                    StatsRange.YEAR -> LocalDate.of(today.year, 1, 1) to LocalDate.of(today.year, 12, 31)
                }
                combine(c.entries.observeBetween(from, to), c.planning.observeNights()) { entries, nights ->
                    StatsState(
                        stats = StatsCalculator.compute(entries, from, to, today, s.weekStart),
                        streak = PlanningStreak.current(nights, PlanningStreak.nightOf(java.time.LocalDateTime.now())),
                        nights = nights,
                        today = today,
                    )
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

@Composable
fun StatsScreen(vm: StatsViewModel, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val range by vm.range.collectAsStateWithLifecycle()
    val state by vm.state.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        Text("History", color = p.text, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp, bottom = 8.dp))
        SegmentedControl(StatsRange.entries.map { it.label }, range.ordinal, { vm.range.value = StatsRange.entries[it] })

        val s = state ?: return@Column
        val stats = s.stats

        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("${stats.completionPercent}%", "Completion rate", Modifier.weight(1f))
            StatCard("${s.streak} 🔥", "Night streak", Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard(stats.done.toString(), "Tasks done", Modifier.weight(1f))
            StatCard(stats.cancelled.toString(), "Cancelled", Modifier.weight(1f))
        }

        SectionLabel("Tasks done per week")
        val weeks = stats.perWeek.takeLast(12)
        val peak = (weeks.maxOfOrNull { it.done } ?: 0).coerceAtLeast(1)
        Row(Modifier.fillMaxWidth().height(150.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
            weeks.forEach { w ->
                Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                    Text(w.done.toString(), color = p.muted, fontSize = 11.sp)
                    Box(
                        Modifier.fillMaxWidth().fillMaxHeight(0.75f * w.done / peak)
                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)).background(Semantic.TaskGreen),
                    )
                    Text("${w.weekStart.dayOfMonth}/${w.weekStart.monthValue}", color = p.muted, fontSize = 10.sp, textAlign = TextAlign.Center)
                }
            }
        }

        SectionLabel("Nights planned (last 14)")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (13 downTo 0).forEach { back ->
                val day = s.today.minusDays(back.toLong())
                Box(
                    Modifier.size(30.dp).clip(CircleShape).background(if (day in s.nights) Semantic.Ok else p.surface),
                    contentAlignment = Alignment.Center,
                ) { Text(day.dayOfMonth.toString(), fontSize = 11.sp, color = if (day in s.nights) Semantic.OnOk else p.muted) }
            }
        }

        if (stats.doneByCategory.isNotEmpty()) {
            SectionLabel("Done by category")
            val byId = categories.associateBy { it.id }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                stats.doneByCategory.entries.sortedByDescending { it.value }.forEach { (id, count) ->
                    val cat = id?.let(byId::get)
                    Pill("${cat?.name ?: "No category"} $count", false, {}, dot = cat?.color())
                }
            }
        }
        Box(Modifier.height(24.dp))
    }
}

@Composable
private fun StatCard(value: String, label: String, modifier: Modifier) {
    val p = LocalPalette.current
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(p.surface).padding(14.dp)) {
        Text(value, color = p.text, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text(label, color = p.muted, fontSize = 12.sp)
    }
}
