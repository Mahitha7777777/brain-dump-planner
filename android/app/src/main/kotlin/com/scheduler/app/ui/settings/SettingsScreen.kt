package com.scheduler.app.ui.settings

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items as lazyItems
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.scheduler.app.AppContainer
import com.scheduler.app.ui.common.ConfirmDialog
import com.scheduler.app.ui.common.PrimaryButton
import com.scheduler.app.ui.common.SecondaryButton
import com.scheduler.app.ui.common.SectionLabel
import com.scheduler.app.ui.common.SegmentedControl
import com.scheduler.app.ui.common.Pill
import com.scheduler.app.ui.common.alertLabel
import com.scheduler.app.ui.common.color
import com.scheduler.app.ui.common.label
import com.scheduler.app.ui.common.showTimePicker
import com.scheduler.app.ui.theme.LocalPalette
import com.scheduler.app.ui.theme.Palettes
import com.scheduler.app.ui.theme.Semantic
import com.scheduler.domain.model.Category
import com.scheduler.domain.model.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.DayOfWeek

class SettingsViewModel(private val c: AppContainer) : ViewModel() {
    val settings: StateFlow<Settings> =
        c.settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())

    val categories: StateFlow<List<Category>> =
        c.categories.observeAll().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** One-shot message for the screen to show after export or import. */
    val message = MutableStateFlow<String?>(null)

    fun update(transform: (Settings) -> Settings) {
        viewModelScope.launch { c.settings.update(transform) }
    }

    fun saveCategory(category: Category) {
        viewModelScope.launch { c.categories.save(category) }
    }

    fun deleteCategory(id: Long) {
        viewModelScope.launch { c.categories.delete(id) }
    }

    fun export(context: Context, uri: Uri) {
        viewModelScope.launch {
            message.value = runCatching {
                val json = c.backup.export()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(json.toByteArray()) }
                        ?: error("Could not open the file for writing")
                }
                "Backup saved."
            }.getOrElse { "Backup failed: ${it.message}" }
        }
    }

    fun import(context: Context, uri: Uri) {
        viewModelScope.launch {
            message.value = runCatching {
                val json = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
                        ?: error("Could not open the file")
                }
                c.backup.import(json)
                "Backup restored."
            }.getOrElse { "Restore failed: ${it.message}" }
        }
    }
}

enum class SettingsPage { MAIN, THEMES, CATEGORIES }

@Composable
fun SettingsScreen(vm: SettingsViewModel, page: SettingsPage, onPage: (SettingsPage) -> Unit, modifier: Modifier = Modifier) {
    when (page) {
        SettingsPage.MAIN -> MainSettings(vm, onPage, modifier)
        SettingsPage.THEMES -> ThemePicker(vm, { onPage(SettingsPage.MAIN) }, modifier)
        SettingsPage.CATEGORIES -> CategoryEditor(vm, { onPage(SettingsPage.MAIN) }, modifier)
    }
}

@Composable
private fun PageTitle(title: String, onBack: (() -> Unit)?) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            Text("‹", Modifier.clip(CircleShape).clickable(onClickLabel = "Back", onClick = onBack).padding(horizontal = 12.dp, vertical = 4.dp), color = p.accent, fontSize = 26.sp)
        }
        Text(title, color = p.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SettingRow(title: String, subtitle: String? = null, onClick: (() -> Unit)? = null, trailing: @Composable () -> Unit) {
    val p = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(12.dp)).background(p.surface)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = p.text, fontSize = 15.sp)
            if (subtitle != null) Text(subtitle, color = p.muted, fontSize = 12.sp)
        }
        trailing()
    }
}

@Composable
private fun MainSettings(vm: SettingsViewModel, onPage: (SettingsPage) -> Unit, modifier: Modifier) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val s by vm.settings.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    var confirmImport by remember { mutableStateOf<Uri?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.export(context, uri)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) confirmImport = uri
    }

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        PageTitle("Settings", null)

        SectionLabel("General")
        SettingRow("Week starts on") {
            SegmentedControl(
                listOf("Sun", "Mon"),
                if (s.weekStart == DayOfWeek.SUNDAY) 0 else 1,
                { i -> vm.update { it.copy(weekStart = if (i == 0) DayOfWeek.SUNDAY else DayOfWeek.MONDAY) } },
                Modifier.width(140.dp),
            )
        }
        SettingRow("Theme", com.scheduler.app.ui.theme.paletteFor(s.themeId).name, { onPage(SettingsPage.THEMES) }) {
            Text("›", color = p.muted, fontSize = 20.sp)
        }

        SectionLabel("Notifications")
        SettingRow("Nightly \"Plan tomorrow\"", if (s.nightlyEnabled) "Every night at ${s.nightlyTime.label()}" else "Off") {
            Switch(checked = s.nightlyEnabled, onCheckedChange = { v -> vm.update { it.copy(nightlyEnabled = v) } }, colors = switchColors())
        }
        SettingRow("Reminder time", s.nightlyTime.label(), { showTimePicker(context, s.nightlyTime) { t -> vm.update { it.copy(nightlyTime = t) } } }) {
            Text("›", color = p.muted, fontSize = 20.sp)
        }
        SettingRow("Task due-time alerts", "Alert for tasks that have a time") {
            Switch(checked = s.taskTimeAlerts, onCheckedChange = { v -> vm.update { it.copy(taskTimeAlerts = v) } }, colors = switchColors())
        }
        Column(Modifier.padding(bottom = 8.dp)) {
            Text("Default alert", color = p.text, fontSize = 15.sp)
            Text("When an entry has no alert of its own", color = p.muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0, 5, 10, 15, 30, 60).forEach { m ->
                    Pill(m.alertLabel(), s.defaultAlertOffsetMinutes == m, { vm.update { it.copy(defaultAlertOffsetMinutes = m) } })
                }
            }
        }

        SectionLabel("Organise")
        SettingRow("Categories", categories.joinToString { it.name }.ifBlank { "None yet" }, { onPage(SettingsPage.CATEGORIES) }) {
            Text("›", color = p.muted, fontSize = 20.sp)
        }

        SectionLabel("Data")
        SettingRow("Export backup", "Save a copy of all your data to a file", { exportLauncher.launch("scheduler-backup.json") }) {
            Text("›", color = p.muted, fontSize = 20.sp)
        }
        SettingRow("Restore from backup", "Replaces everything currently in the app", { importLauncher.launch(arrayOf("application/json", "*/*")) }) {
            Text("›", color = p.muted, fontSize = 20.sp)
        }
        message?.let { Text(it, color = p.accent, fontSize = 13.sp, modifier = Modifier.padding(vertical = 4.dp)) }
        Box(Modifier.height(24.dp))
    }

    confirmImport?.let { uri ->
        ConfirmDialog(
            "Replace all data?",
            "Everything currently in the app will be replaced by the backup. Export a backup first if you might need the current data.",
            "Replace",
            onConfirm = { confirmImport = null; vm.import(context, uri) },
            onDismiss = { confirmImport = null },
        )
    }
}

@Composable
private fun switchColors() = SwitchDefaults.colors(checkedTrackColor = Semantic.Ok, checkedThumbColor = Color.White)

@Composable
private fun ThemePicker(vm: SettingsViewModel, onBack: () -> Unit, modifier: Modifier) {
    val p = LocalPalette.current
    val s by vm.settings.collectAsStateWithLifecycle()
    Column(modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        PageTitle("Theme", onBack)
        LazyVerticalGrid(
            columns = GridCells.Adaptive(150.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(Palettes, key = { it.id }) { theme ->
                val selected = theme.id == s.themeId
                Column(
                    Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(theme.bg)
                        .border(2.dp, if (selected) p.accent else Color.Transparent, RoundedCornerShape(14.dp))
                        .clickable(onClickLabel = "Use ${theme.name}") { vm.update { it.copy(themeId = theme.id) } }
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(theme.name, color = theme.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Box(Modifier.fillMaxWidth().height(22.dp).clip(RoundedCornerShape(6.dp)).background(theme.surface))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.size(width = 36.dp, height = 8.dp).clip(RoundedCornerShape(4.dp)).background(theme.accent))
                        Box(Modifier.size(width = 18.dp, height = 8.dp).clip(RoundedCornerShape(4.dp)).background(Semantic.TaskGreen))
                        Box(Modifier.size(width = 18.dp, height = 8.dp).clip(RoundedCornerShape(4.dp)).background(Semantic.ReminderBlue))
                    }
                }
            }
        }
    }
}

private val CategoryColors = listOf(
    0xFFF28B82, 0xFFFDD663, 0xFFC58AF9, 0xFFFF8BCB, 0xFF8AB4F8, 0xFFF6A35C, 0xFFA8DAB5, 0xFF78D9EC,
)

private data class CategoryDraft(val id: Long, val name: String, val colorArgb: Long)

@Composable
private fun CategoryEditor(vm: SettingsViewModel, onBack: () -> Unit, modifier: Modifier) {
    val p = LocalPalette.current
    val categories by vm.categories.collectAsStateWithLifecycle()
    var draft by remember { mutableStateOf<CategoryDraft?>(null) }
    var deleting by remember { mutableStateOf<Category?>(null) }

    Column(modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        PageTitle("Categories", onBack)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            lazyItems(categories, key = { it.id }) { cat ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(p.surface)
                        .clickable { draft = CategoryDraft(cat.id, cat.name, cat.colorArgb) }.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(Modifier.size(22.dp).clip(CircleShape).background(cat.color()))
                    Text(cat.name, Modifier.weight(1f), color = p.text, fontSize = 15.sp)
                    Text("Edit", color = p.muted, fontSize = 13.sp)
                }
            }
            item {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).border(1.dp, p.border, RoundedCornerShape(12.dp))
                        .clickable { draft = CategoryDraft(0, "", CategoryColors.first()) }.padding(16.dp),
                ) { Text("＋ New category", color = p.muted, fontSize = 15.sp) }
            }
        }
    }

    draft?.let { d ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { draft = null },
            title = { Text(if (d.id == 0L) "New category" else "Edit category") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = d.name,
                        onValueChange = { draft = d.copy(name = it.take(30)) },
                        label = { Text("Name") },
                        singleLine = true,
                    )
                    Text("Color", color = p.muted, fontSize = 12.sp)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CategoryColors.forEach { argb ->
                            Box(
                                Modifier.size(30.dp).clip(CircleShape).background(Color(argb.toInt()))
                                    .then(if (argb == d.colorArgb) Modifier.border(2.dp, p.accent, CircleShape) else Modifier)
                                    .clickable(onClickLabel = "Choose color") { draft = d.copy(colorArgb = argb) },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = d.name.isNotBlank(),
                    onClick = { vm.saveCategory(Category(d.id, d.name.trim(), d.colorArgb)); draft = null },
                ) { Text("Save") }
            },
            dismissButton = {
                Row {
                    if (d.id != 0L) {
                        TextButton(onClick = { deleting = categories.firstOrNull { it.id == d.id }; draft = null }) {
                            Text("Delete", color = Semantic.Danger)
                        }
                    }
                    TextButton(onClick = { draft = null }) { Text("Cancel") }
                }
            },
        )
    }

    deleting?.let { cat ->
        ConfirmDialog(
            "Delete \"${cat.name}\"?",
            "Entries in this category stay, but lose their category.",
            "Delete",
            onConfirm = { vm.deleteCategory(cat.id); deleting = null },
            onDismiss = { deleting = null },
        )
    }
}
