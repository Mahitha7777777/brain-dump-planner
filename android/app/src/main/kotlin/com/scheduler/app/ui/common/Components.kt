package com.scheduler.app.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scheduler.app.ui.theme.LocalPalette
import com.scheduler.app.ui.theme.Semantic
import com.scheduler.domain.model.Category
import com.scheduler.domain.model.Entry
import com.scheduler.domain.model.EntryStatus
import com.scheduler.domain.model.EntryType
import com.scheduler.domain.model.Priority
import com.scheduler.domain.usecase.EditScope

fun Category.color(): Color = Color(colorArgb.toInt())

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        modifier = modifier.padding(top = 14.dp, bottom = 6.dp),
        color = LocalPalette.current.muted,
        fontSize = 12.sp,
        letterSpacing = 1.sp,
    )
}

@Composable
fun SegmentedControl(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Row(modifier.clip(RoundedCornerShape(12.dp)).background(p.surface).padding(4.dp)) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (on) p.accent else Color.Transparent)
                    .selectable(selected = on, role = Role.RadioButton, onClick = { onSelect(i) })
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    color = if (on) p.onAccent else p.muted,
                    fontSize = 13.sp,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
    }
}

@Composable
fun Pill(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, dot: Color? = null) {
    val p = LocalPalette.current
    Row(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) p.border else p.surface)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (dot != null) Box(Modifier.size(9.dp).clip(CircleShape).background(dot))
        Text(text, color = if (selected) p.accent else p.muted, fontSize = 13.sp)
    }
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val p = LocalPalette.current
    Box(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (enabled) p.accent else p.border)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (enabled) p.onAccent else p.muted, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, danger: Boolean = false) {
    val p = LocalPalette.current
    Box(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .then(if (danger) Modifier.border(1.dp, Semantic.Danger, RoundedCornerShape(14.dp)) else Modifier.background(p.surface))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (danger) Semantic.Danger else p.text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
    }
}

/** The round done/undone control. The touch target is larger than the drawn circle. */
@Composable
fun CheckCircle(done: Boolean, tint: Color, onToggle: () -> Unit, label: String) {
    Box(
        Modifier
            .size(44.dp)
            .toggleable(value = done, role = Role.Checkbox, onValueChange = { onToggle() }),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(26.dp)
                .clip(CircleShape)
                .then(
                    if (done) Modifier.background(Semantic.Ok)
                    else Modifier.border(BorderStroke(2.dp, tint), CircleShape),
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (done) Text("✓", color = Semantic.OnOk, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
    }
}

/** One task or reminder. Green for tasks, light blue for reminders; done and cancelled items go quiet. */
@Composable
fun EntryRow(
    entry: Entry,
    category: Category?,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onRestore: (() -> Unit)? = null,
) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(10.dp)
    val cancelled = entry.status == EntryStatus.CANCELLED
    val done = entry.status == EntryStatus.DONE
    val reminder = entry.type == EntryType.REMINDER
    val bg = when {
        cancelled -> Color.Transparent
        done -> p.surface
        reminder -> Semantic.ReminderBlue
        else -> Semantic.TaskGreen
    }
    val fg = when {
        cancelled || done -> p.muted
        reminder -> Semantic.OnReminder
        else -> Semantic.OnTask
    }
    val meta = buildList {
        entry.time?.let { add(if (reminder) "⏰ ${it.label()}" else it.label()) }
        if (entry.recurrenceId != null) add("↻ repeats")
        if (entry.priority == Priority.HIGH) add("High priority")
    }.joinToString(" · ")

    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg)
            .then(if (cancelled) Modifier.border(1.dp, p.border, shape) else Modifier)
            .clickable(onClick = onClick)
            .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
            Text(
                entry.title,
                color = fg,
                fontSize = 15.sp,
                fontWeight = if (done || cancelled) FontWeight.Normal else FontWeight.SemiBold,
                textDecoration = if (done || cancelled) TextDecoration.LineThrough else null,
            )
            if (meta.isNotEmpty() || category != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (category != null) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(category.color()).border(1.dp, fg.copy(alpha = .4f), CircleShape))
                        Text(category.name, color = fg, fontSize = 12.sp)
                    }
                    if (meta.isNotEmpty()) Text(meta, color = fg.copy(alpha = .85f), fontSize = 12.sp)
                }
            }
            if (entry.notes.isNotBlank()) {
                Text(
                    entry.notes,
                    color = fg.copy(alpha = .8f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (cancelled) {
            if (onRestore != null) TextButton(onClick = onRestore) { Text("Restore", color = p.accent) }
        } else {
            CheckCircle(
                done = done,
                tint = fg,
                onToggle = onToggle,
                label = if (done) "Mark ${entry.title} not done" else "Mark ${entry.title} done",
            )
        }
    }
}

@Composable
fun ScopeDialog(title: String, message: String, onPick: (EditScope) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(message)
                TextButton(onClick = { onPick(EditScope.THIS) }) { Text("This one only") }
                TextButton(onClick = { onPick(EditScope.THIS_AND_FOLLOWING) }) { Text("This and following") }
                TextButton(onClick = { onPick(EditScope.ALL) }) { Text("All entries") }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirmLabel, color = Semantic.Danger) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
