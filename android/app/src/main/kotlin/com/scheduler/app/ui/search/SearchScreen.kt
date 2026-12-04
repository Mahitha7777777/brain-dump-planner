package com.scheduler.app.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.scheduler.app.AppContainer
import com.scheduler.app.ui.calendar.CalendarViewModel
import com.scheduler.app.ui.common.EntryRow
import com.scheduler.app.ui.common.Pill
import com.scheduler.app.ui.common.color
import com.scheduler.app.ui.common.shortLabel
import com.scheduler.app.ui.entry.EditorRequest
import com.scheduler.app.ui.entry.EntryEditorSheet
import com.scheduler.app.ui.theme.LocalPalette
import com.scheduler.domain.model.Category
import com.scheduler.domain.model.Entry
import com.scheduler.domain.model.EntryStatus
import com.scheduler.domain.model.EntryType
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

enum class StatusFilter { ANY, OPEN, DONE }

class SearchViewModel(c: AppContainer) : ViewModel() {
    val query = MutableStateFlow("")
    val type = MutableStateFlow<EntryType?>(null)
    val category = MutableStateFlow<Long?>(null)
    val status = MutableStateFlow(StatusFilter.ANY)

    val categories: StateFlow<List<Category>> =
        c.categories.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
    private val raw = query.debounce(200).distinctUntilChanged()
        .flatMapLatest { if (it.isBlank()) flowOf(emptyList()) else c.entries.search(it) }

    val results: StateFlow<List<Entry>> =
        combine(raw, type, category, status) { list, t, cat, s ->
            list.filter { e ->
                (t == null || e.type == t) &&
                    (cat == null || e.categoryId == cat) &&
                    when (s) {
                        StatusFilter.ANY -> true
                        StatusFilter.OPEN -> e.status == EntryStatus.OPEN
                        StatusFilter.DONE -> e.status == EntryStatus.DONE
                    }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

@Composable
fun SearchScreen(vm: SearchViewModel, calendar: CalendarViewModel, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val query by vm.query.collectAsStateWithLifecycle()
    val type by vm.type.collectAsStateWithLifecycle()
    val category by vm.category.collectAsStateWithLifecycle()
    val status by vm.status.collectAsStateWithLifecycle()
    val results by vm.results.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val settings by calendar.settings.collectAsStateWithLifecycle()
    val categoryById = remember(categories) { categories.associateBy { it.id } }
    var editor by remember { mutableStateOf<EditorRequest?>(null) }

    Column(modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Text("Search", color = p.text, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp, bottom = 8.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { vm.query.value = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search titles and notes") },
            singleLine = true,
        )
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Pill("All", type == null, { vm.type.value = null })
            Pill("Tasks", type == EntryType.TASK, { vm.type.value = EntryType.TASK })
            Pill("Reminders", type == EntryType.REMINDER, { vm.type.value = EntryType.REMINDER })
            Pill("Any status", status == StatusFilter.ANY, { vm.status.value = StatusFilter.ANY })
            Pill("Open", status == StatusFilter.OPEN, { vm.status.value = StatusFilter.OPEN })
            Pill("Done", status == StatusFilter.DONE, { vm.status.value = StatusFilter.DONE })
        }
        if (categories.isNotEmpty()) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Pill("Any category", category == null, { vm.category.value = null })
                categories.forEach { Pill(it.name, category == it.id, { vm.category.value = it.id }, dot = it.color()) }
            }
        }

        if (query.isBlank()) {
            Text("Type to search across all days.", color = p.muted, fontSize = 13.sp)
        } else if (results.isEmpty()) {
            Text("No matches.", color = p.muted, fontSize = 13.sp)
        } else {
            Text("${results.size} result(s)", color = p.muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 4.dp))
            LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(results, key = { it.id }) { entry ->
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text(entry.date.shortLabel(), Modifier.width(78.dp), color = p.muted, fontSize = 12.sp)
                        EntryRow(
                            entry, entry.categoryId?.let(categoryById::get),
                            onToggle = { calendar.toggleDone(entry) },
                            onClick = { editor = EditorRequest(entry, entry.date) },
                            onRestore = { calendar.restore(entry) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }

    editor?.let { request ->
        EntryEditorSheet(
            request = request,
            categories = categories,
            weekStart = settings.weekStart,
            defaultAlertMinutes = settings.defaultAlertOffsetMinutes,
            loadRecurrence = calendar::recurrenceOf,
            onSave = calendar::save,
            onDelete = calendar::delete,
            onDismiss = { editor = null },
        )
    }
}
