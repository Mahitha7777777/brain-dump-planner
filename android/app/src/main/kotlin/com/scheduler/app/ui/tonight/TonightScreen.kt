package com.scheduler.app.ui.tonight

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scheduler.app.ui.common.EntryRow
import com.scheduler.app.ui.common.PrimaryButton
import com.scheduler.app.ui.common.SecondaryButton
import com.scheduler.app.ui.common.SegmentedControl
import com.scheduler.app.ui.common.longLabel
import com.scheduler.app.ui.common.shortLabel
import com.scheduler.app.ui.common.showDatePicker
import com.scheduler.app.ui.theme.LocalPalette
import com.scheduler.app.ui.theme.Semantic
import com.scheduler.domain.model.Entry
import com.scheduler.domain.model.EntryType
import java.time.LocalDate

@Composable
fun TonightScreen(vm: TonightViewModel, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val step by vm.step.collectAsStateWithLifecycle()

    Column(modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Tonight", Modifier.weight(1f), color = p.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            if (step < 2) {
                Text(
                    "✕",
                    Modifier.clip(CircleShape).clickable(onClickLabel = "Close") { vm.reset(); onClose() }.padding(10.dp),
                    color = p.muted, fontSize = 16.sp,
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(3) { i ->
                Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(if (i <= step) p.accent else p.border))
            }
        }
        when (step) {
            0 -> ReviewStep(vm)
            1 -> BrainDumpStep(vm)
            else -> AllSetStep(vm) { vm.reset(); onClose() }
        }
    }
}

@Composable
private fun ReviewStep(vm: TonightViewModel) {
    val p = LocalPalette.current
    val candidates by vm.candidates.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val categoryById = remember(categories) { categories.associateBy { it.id } }
    val context = LocalContext.current

    Column(Modifier.fillMaxSize()) {
        Text("Wrap up today", color = p.text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Text(
            if (candidates.isEmpty()) "Nothing is left open today. Nice work."
            else "${candidates.size} task(s) are still open. Choose what happens to each. Nothing moves unless you pick it.",
            color = p.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
        )
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(candidates, key = { "${it.id}-${it.date}" }) { entry ->
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(p.surface).padding(12.dp)) {
                    Text(entry.title, color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    entry.categoryId?.let(categoryById::get)?.let { Text(it.name, color = p.muted, fontSize = 12.sp) }
                    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ActionChip("Tomorrow", Semantic.TaskGreen, Semantic.OnTask, Modifier.weight(1f)) {
                            vm.moveTo(entry, vm.tomorrow)
                        }
                        ActionChip("Pick date", p.bg, p.text, Modifier.weight(1f)) {
                            showDatePicker(context, vm.tomorrow) { vm.moveTo(entry, it) }
                        }
                        ActionChip("Cancel task", p.bg, Semantic.Danger, Modifier.weight(1f)) { vm.cancelTask(entry) }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (candidates.isNotEmpty()) SecondaryButton("Move all to tomorrow", vm::moveAllToTomorrow, Modifier.weight(1f))
            PrimaryButton("Next", vm::next, Modifier.weight(1f))
        }
    }
}

@Composable
private fun ActionChip(label: String, bg: androidx.compose.ui.graphics.Color, fg: androidx.compose.ui.graphics.Color, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(10.dp)).background(bg).clickable(onClick = onClick).padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = fg, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}

@Composable
private fun BrainDumpStep(vm: TonightViewModel) {
    val p = LocalPalette.current
    val seconds by vm.timerSeconds.collectAsStateWithLifecycle()
    val running by vm.timerRunning.collectAsStateWithLifecycle()
    val tomorrowEntries by vm.tomorrowEntries.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val categoryById = remember(categories) { categories.associateBy { it.id } }
    var text by remember { mutableStateOf("") }
    var typeIndex by remember { mutableStateOf(0) }

    fun add() {
        vm.quickAdd(text, if (typeIndex == 0) EntryType.TASK else EntryType.REMINDER)
        text = ""
    }

    Column(Modifier.fillMaxSize()) {
        Text("Empty your head", color = p.text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Text("Write down everything for ${vm.tomorrow.longLabel()}.", color = p.muted, fontSize = 13.sp)

        Row(
            Modifier.fillMaxWidth().padding(vertical = 12.dp).clip(RoundedCornerShape(16.dp)).background(p.surface).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Brain dump timer", color = p.muted, fontSize = 12.sp)
                Text("%d:%02d".format(seconds / 60, seconds % 60), color = p.text, fontSize = 36.sp, fontWeight = FontWeight.Bold)
            }
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    progress = { seconds / 300f },
                    modifier = Modifier.size(64.dp),
                    color = Semantic.Ok,
                    trackColor = p.border,
                )
            }
            Text(
                if (running) "Pause" else if (seconds in 1..299) "Resume" else "Start",
                Modifier.padding(start = 12.dp).clip(RoundedCornerShape(12.dp)).background(p.accent)
                    .clickable(onClick = vm::toggleTimer).padding(horizontal = 16.dp, vertical = 10.dp),
                color = p.onAccent, fontWeight = FontWeight.Bold,
            )
        }

        SegmentedControl(listOf("Task", "Reminder"), typeIndex, { typeIndex = it })
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(Entry.MAX_TITLE) },
                modifier = Modifier.weight(1f),
                placeholder = { Text("e.g. call mom 6pm") },
                singleLine = true,
            )
            Text(
                "＋",
                Modifier.padding(start = 8.dp).clip(RoundedCornerShape(12.dp))
                    .background(if (text.isBlank()) p.border else p.accent)
                    .clickable(enabled = text.isNotBlank(), onClickLabel = "Add", onClick = ::add)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                color = if (text.isBlank()) p.muted else p.onAccent, fontSize = 22.sp,
            )
        }

        Text("Tomorrow (${tomorrowEntries.size})", color = p.muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 4.dp))
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            items(tomorrowEntries, key = { "${it.id}-${it.date}" }) { entry ->
                EntryRow(entry, entry.categoryId?.let(categoryById::get), { vm.toggleDone(entry) }, {})
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton("Back", vm::back, Modifier.weight(1f))
            PrimaryButton("I'm done", vm::finish, Modifier.weight(2f))
        }
    }
}

@Composable
private fun AllSetStep(vm: TonightViewModel, onClose: () -> Unit) {
    val p = LocalPalette.current
    val tomorrowEntries by vm.tomorrowEntries.collectAsStateWithLifecycle()
    val nights by vm.nights.collectAsStateWithLifecycle()
    val night = vm.nightDate
    val streak = com.scheduler.domain.usecase.PlanningStreak.current(nights, night)

    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("🌙", fontSize = 72.sp)
        Text("All set", color = p.text, fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
        Text(
            "${tomorrowEntries.size} item(s) saved for tomorrow.\nYour brain can rest now. Good night.",
            color = p.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp),
        )
        Row(Modifier.padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (6 downTo 0).forEach { back ->
                val day = night.minusDays(back.toLong())
                Box(
                    Modifier.size(32.dp).clip(CircleShape).background(if (day in nights) Semantic.Ok else p.border),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(day.dayOfWeek.name.first().toString(), fontSize = 12.sp, color = if (day in nights) Semantic.OnOk else p.muted)
                }
            }
        }
        Text(
            if (streak == 1) "1-night planning streak" else "$streak-night planning streak",
            color = p.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp),
        )
        SecondaryButton("Close", onClose, Modifier.padding(top = 28.dp).fillMaxWidth())
    }
}
