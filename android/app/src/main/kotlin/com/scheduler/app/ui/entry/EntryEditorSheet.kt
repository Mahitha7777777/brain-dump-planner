package com.scheduler.app.ui.entry

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scheduler.app.ui.common.ConfirmDialog
import com.scheduler.app.ui.common.Pill
import com.scheduler.app.ui.common.PrimaryButton
import com.scheduler.app.ui.common.ScopeDialog
import com.scheduler.app.ui.common.SecondaryButton
import com.scheduler.app.ui.common.SectionLabel
import com.scheduler.app.ui.common.SegmentedControl
import com.scheduler.app.ui.common.alertLabel
import com.scheduler.app.ui.common.color
import com.scheduler.app.ui.common.label
import com.scheduler.app.ui.common.narrow
import com.scheduler.app.ui.common.shortLabel
import com.scheduler.app.ui.common.showDatePicker
import com.scheduler.app.ui.common.showTimePicker
import com.scheduler.app.ui.theme.LocalPalette
import com.scheduler.domain.model.Category
import com.scheduler.domain.model.Entry
import com.scheduler.domain.model.EntryType
import com.scheduler.domain.model.Frequency
import com.scheduler.domain.model.Priority
import com.scheduler.domain.model.Recurrence
import com.scheduler.domain.usecase.CalendarMath
import com.scheduler.domain.usecase.EditScope
import com.scheduler.domain.usecase.QuickAddParser
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/** What the sheet edits: an existing [entry], or a new one on [date]. */
data class EditorRequest(val entry: Entry?, val date: LocalDate)

private enum class EndMode { NEVER, DATE, COUNT }

private data class RepeatState(
    val frequency: Frequency? = null,
    val interval: Int = 1,
    val weekdays: Set<DayOfWeek> = emptySet(),
    val endMode: EndMode = EndMode.NEVER,
    val endDate: LocalDate? = null,
    val count: Int = 5,
) {
    fun toRecurrence(startDate: LocalDate): Recurrence? {
        val f = frequency ?: return null
        return Recurrence(
            frequency = f,
            interval = interval,
            weekdays = if (f == Frequency.WEEKLY) weekdays else emptySet(),
            endDate = if (endMode == EndMode.DATE) (endDate ?: startDate.plusMonths(1)) else null,
            count = if (endMode == EndMode.COUNT) count else null,
        )
    }

    companion object {
        fun from(r: Recurrence) = RepeatState(
            frequency = r.frequency,
            interval = r.interval,
            weekdays = r.weekdays,
            endMode = when {
                r.endDate != null -> EndMode.DATE
                r.count != null -> EndMode.COUNT
                else -> EndMode.NEVER
            },
            endDate = r.endDate,
            count = r.count ?: 5,
        )
    }
}

private enum class Pending { SAVE, DELETE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntryEditorSheet(
    request: EditorRequest,
    categories: List<Category>,
    weekStart: DayOfWeek,
    defaultAlertMinutes: Int,
    loadRecurrence: suspend (Long) -> Recurrence?,
    onSave: (original: Entry?, edited: Entry, recurrence: Recurrence?, scope: EditScope?) -> Unit,
    onDelete: (entry: Entry, scope: EditScope) -> Unit,
    onDismiss: () -> Unit,
) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val original = request.entry
    val isNew = original == null
    val isSeries = original?.recurrenceId != null
    val today = LocalDate.now()

    var type by remember { mutableStateOf(original?.type ?: EntryType.TASK) }
    var text by remember { mutableStateOf(original?.title.orEmpty()) }
    var notes by remember { mutableStateOf(original?.notes.orEmpty()) }
    var date by remember { mutableStateOf(original?.date ?: request.date) }
    var time by remember { mutableStateOf(original?.time) }
    var priority by remember { mutableStateOf(original?.priority ?: Priority.NORMAL) }
    var categoryId by remember { mutableStateOf(original?.categoryId) }
    var alert by remember { mutableStateOf(original?.alertOffsetMinutes) }
    var repeat by remember { mutableStateOf(RepeatState()) }
    var dateTouched by remember { mutableStateOf(false) }
    var timeTouched by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<Pending?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(original?.recurrenceId) {
        original?.recurrenceId?.let { id -> loadRecurrence(id)?.let { repeat = RepeatState.from(it) } }
    }

    /** New entries: "call dentist tomorrow 10am" fills date and time until the user sets them by hand. */
    fun onTextChange(value: String) {
        if (value.length > Entry.MAX_TITLE) return
        text = value
        if (isNew) {
            val parsed = QuickAddParser.parse(value, today)
            if (!dateTouched) date = parsed.date ?: request.date
            if (!timeTouched) time = parsed.time
        }
    }

    val parsed = if (isNew) QuickAddParser.parse(text, today) else null
    val finalTitle = when {
        parsed != null && (parsed.date != null || parsed.time != null) && parsed.title.isNotBlank() -> parsed.title
        else -> text.trim()
    }

    fun buildEntry(): Entry = (original ?: Entry(type = type, title = finalTitle, date = date)).copy(
        type = type,
        title = finalTitle,
        notes = notes.trim(),
        date = date,
        time = time,
        priority = priority,
        categoryId = categoryId,
        alertOffsetMinutes = if (time != null) alert else null,
    )

    fun save(scope: EditScope?) {
        onSave(original, buildEntry(), repeat.toRecurrence(date), scope)
        onDismiss()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = p.surface,
    ) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(if (isNew) "Add" else "Edit entry", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = p.text)

            SegmentedControl(
                listOf("Task", "Reminder"),
                if (type == EntryType.TASK) 0 else 1,
                { type = if (it == 0) EntryType.TASK else EntryType.REMINDER },
            )

            OutlinedTextField(
                value = text,
                onValueChange = ::onTextChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(if (isNew) "What needs to be done? (try: call dentist tomorrow 10am)" else "Title") },
                singleLine = true,
            )

            if (parsed != null && (parsed.date != null || parsed.time != null)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    parsed.date?.let { Text("📅 ${it.shortLabel()}", color = p.accent, fontSize = 13.sp) }
                    parsed.time?.let { Text("⏰ ${it.label()}", color = p.accent, fontSize = 13.sp) }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FieldButton("📅 ${date.shortLabel()}", Modifier.weight(1f)) {
                    showDatePicker(context, date) { date = it; dateTouched = true }
                }
                FieldButton(time?.let { "⏰ ${it.label()}" } ?: "⏰ Add time", Modifier.weight(1f)) {
                    showTimePicker(context, time ?: LocalTime.of(9, 0)) { time = it; timeTouched = true }
                }
                if (time != null) {
                    TextButton(onClick = { time = null; timeTouched = true }) { Text("Clear", color = p.muted) }
                }
            }

            if (time != null) {
                SectionLabel("Alert")
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Pill("Default (${defaultAlertMinutes.alertLabel()})", alert == null, { alert = null })
                    listOf(0, 5, 10, 15, 30, 60).forEach { Pill(it.alertLabel(), alert == it, { alert = it }) }
                }
            }

            SectionLabel("Repeat")
            val repeatOptions = listOf("None", "Daily", "Weekly", "Monthly")
            SegmentedControl(
                repeatOptions,
                when (repeat.frequency) { null -> 0; Frequency.DAILY -> 1; Frequency.WEEKLY -> 2; Frequency.MONTHLY -> 3 },
                {
                    repeat = repeat.copy(
                        frequency = listOf(null, Frequency.DAILY, Frequency.WEEKLY, Frequency.MONTHLY)[it],
                        weekdays = if (it == 2 && repeat.weekdays.isEmpty()) setOf(date.dayOfWeek) else repeat.weekdays,
                    )
                },
            )
            repeat.frequency?.let { freq ->
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Every", color = p.text)
                    Stepper(repeat.interval, 1..60) { repeat = repeat.copy(interval = it) }
                    Text(
                        when (freq) { Frequency.DAILY -> "day(s)"; Frequency.WEEKLY -> "week(s)"; Frequency.MONTHLY -> "month(s)" },
                        color = p.text,
                    )
                }
                if (freq == Frequency.WEEKLY) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CalendarMath.orderedWeekdays(weekStart).forEach { d ->
                            Pill(d.narrow(), d in repeat.weekdays, {
                                val next = if (d in repeat.weekdays) repeat.weekdays - d else repeat.weekdays + d
                                if (next.isNotEmpty()) repeat = repeat.copy(weekdays = next)
                            })
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Pill("Never ends", repeat.endMode == EndMode.NEVER, { repeat = repeat.copy(endMode = EndMode.NEVER) })
                    Pill("Until date", repeat.endMode == EndMode.DATE, {
                        repeat = repeat.copy(endMode = EndMode.DATE, endDate = repeat.endDate ?: date.plusMonths(1))
                    })
                    Pill("After N times", repeat.endMode == EndMode.COUNT, { repeat = repeat.copy(endMode = EndMode.COUNT) })
                }
                when (repeat.endMode) {
                    EndMode.DATE -> FieldButton("Ends ${(repeat.endDate ?: date).shortLabel()}", Modifier.fillMaxWidth()) {
                        showDatePicker(context, repeat.endDate ?: date) { repeat = repeat.copy(endDate = it) }
                    }
                    EndMode.COUNT -> Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Total", color = p.text)
                        Stepper(repeat.count, 1..999) { repeat = repeat.copy(count = it) }
                        Text("times", color = p.text)
                    }
                    EndMode.NEVER -> Unit
                }
            }

            SectionLabel("Category")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Pill("None", categoryId == null, { categoryId = null })
                categories.forEach { Pill(it.name, categoryId == it.id, { categoryId = it.id }, dot = it.color()) }
            }

            SectionLabel("Priority")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Priority.entries.sortedBy { it != Priority.NORMAL }.forEach {
                    Pill(it.name.lowercase().replaceFirstChar { c -> c.uppercase() }, priority == it, { priority = it })
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Notes (optional)") },
                minLines = 2,
                maxLines = 6,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!isNew) {
                    SecondaryButton("Delete", { if (isSeries) pending = Pending.DELETE else confirmDelete = true }, Modifier.weight(1f), danger = true)
                }
                PrimaryButton(
                    "Save",
                    { if (isSeries) pending = Pending.SAVE else save(null) },
                    Modifier.weight(2f),
                    enabled = finalTitle.isNotBlank(),
                )
            }
        }
    }

    when (pending) {
        Pending.SAVE -> ScopeDialog(
            "Change a repeating entry",
            "Which entries should this change apply to?",
            onPick = { pending = null; save(it) },
            onDismiss = { pending = null },
        )
        Pending.DELETE -> ScopeDialog(
            "Delete a repeating entry",
            "Which entries should be deleted?",
            onPick = { scope -> pending = null; original?.let { onDelete(it, scope) }; onDismiss() },
            onDismiss = { pending = null },
        )
        null -> Unit
    }
    if (confirmDelete) {
        ConfirmDialog(
            "Delete this entry?", "This cannot be undone. To keep it in your history, cancel it instead.", "Delete",
            onConfirm = { confirmDelete = false; original?.let { onDelete(it, EditScope.ALL) }; onDismiss() },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun FieldButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalPalette.current
    Text(
        label,
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(p.bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        color = p.text,
        fontSize = 14.sp,
    )
}

@Composable
private fun Stepper(value: Int, range: IntRange, onChange: (Int) -> Unit) {
    val p = LocalPalette.current
    Row(
        Modifier.clip(RoundedCornerShape(10.dp)).background(p.bg),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        TextButton(onClick = { if (value > range.first) onChange(value - 1) }) { Text("−", color = p.text, fontSize = 18.sp) }
        Text(value.toString(), color = p.text, fontWeight = FontWeight.SemiBold)
        TextButton(onClick = { if (value < range.last) onChange(value + 1) }) { Text("+", color = p.text, fontSize = 18.sp) }
    }
}
