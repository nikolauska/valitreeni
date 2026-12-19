@file:OptIn(ExperimentalMaterial3Api::class)

package app.fittracker.ui.settings

import android.content.Intent
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.fittracker.BuildConfig
import app.fittracker.FitApp
import app.fittracker.R
import app.fittracker.data.Exercise
import app.fittracker.domain.StartLevel
import app.fittracker.ui.BackButton
import app.fittracker.ui.currentLocale
import app.fittracker.ui.exerciseName
import app.fittracker.ui.figure.MoveFigure
import app.fittracker.ui.figure.Poses
import app.fittracker.ui.rememberUpdater
import app.fittracker.ui.setAmount
import app.fittracker.ui.start.startLevelLabel
import app.fittracker.ui.theme.brand
import app.fittracker.ui.today.rememberSystemStatus
import app.fittracker.ui.totalAmount
import app.fittracker.ui.updateAction
import app.fittracker.ui.updateStatusText
import app.fittracker.update.UpdateState
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.launch

/** Which time the picker is for: a new one, or replacing an existing one. Saved as minutes of day; -1 = new. */
private const val PICK_NEW = -1

@Composable
fun SettingsScreen(onEditExercise: (Long) -> Unit, onAddExercise: () -> Unit) {
    val app = LocalContext.current.applicationContext as FitApp
    val vm: SettingsViewModel = viewModel { SettingsViewModel(app) }
    val state by vm.state.collectAsStateWithLifecycle()
    var picking by rememberSaveable { mutableStateOf<Int?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val timeFormat = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(currentLocale())
    val removedText = stringResource(R.string.settings_time_removed)
    val undoText = stringResource(R.string.settings_undo)

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        val s = state ?: return@Scaffold
        var page by rememberSaveable { mutableStateOf(SettingsPage.Overview) }
        BackHandler(page != SettingsPage.Overview) { page = SettingsPage.Overview }
        key(page) {
            LazyColumn(
                Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            ) {
                item {
                    if (page != SettingsPage.Overview) BackButton { page = SettingsPage.Overview }
                    Text(stringResource(page.title), style = MaterialTheme.typography.headlineLarge)
                }
                when (page) {
                    SettingsPage.Overview -> item {
                        SectionTitle(stringResource(R.string.settings_reminders))
                        SwitchRow(stringResource(R.string.settings_paused), s.settings.paused, vm::setPaused)
                        SettingsLink(R.string.schedule, s.settings.reminderTimes.joinToString(", ") { timeFormat.format(it) }) {
                            page = SettingsPage.Schedule
                        }
                        SwitchRow(stringResource(R.string.settings_weekends), s.settings.weekends, vm::setWeekends)
                        if (!rememberSystemStatus().batteryUnrestricted) BatteryChip()
                        SectionTitle(stringResource(R.string.training))
                        SettingsLink(R.string.manage_moves) { page = SettingsPage.Moves }
                        DifficultySettings(s.settings.avoidFloor, s.settings.startLevel, vm::setAvoidFloor, vm::setStartLevel)
                        SectionTitle(stringResource(R.string.app_section))
                        if (vm.languageSupported) SettingsLink(R.string.settings_language) { page = SettingsPage.Language }
                        SettingsLink(R.string.settings_updates, BuildConfig.VERSION_NAME) { page = SettingsPage.Updates }
                    }
                    SettingsPage.Schedule -> item {
                        s.settings.reminderTimes.forEach { time ->
                            TimeRow(
                                label = timeFormat.format(time),
                                onEdit = { picking = time.toSecondOfDay() / 60 },
                                onRemove = {
                                    vm.removeTime(time)
                                    // Undo instead of a confirm dialog: removing is quick to reverse and rarely a mistake.
                                    scope.launch {
                                        snackbar.currentSnackbarData?.dismiss()
                                        val result = snackbar.showSnackbar(removedText.format(timeFormat.format(time)), undoText, duration = SnackbarDuration.Short)
                                        if (result == SnackbarResult.ActionPerformed) vm.addTime(time)
                                    }
                                },
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                        TextButton(onClick = { picking = PICK_NEW }, contentPadding = PaddingValues(0.dp)) {
                            Text(stringResource(R.string.settings_add_time), style = MaterialTheme.typography.titleSmall)
                        }
                        Text(stringResource(R.string.settings_times_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        BatteryChip()
                    }
                    SettingsPage.Moves -> item {
                        Text(stringResource(R.string.settings_difficulty_hint), Modifier.padding(vertical = 10.dp),
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        // One row per ladder, showing the version in use, so the list doesn't grow with every easier version.
                        s.moves.ladders.forEach { ladder ->
                            val (exercise, goal) = ladder.current ?: ladder.rungs.last()
                            val version = if (ladder.rungs.size > 1 && ladder.current != null) {
                                stringResource(R.string.settings_move_version, ladder.rungs.indexOf(ladder.current) + 1, ladder.rungs.size)
                            } else {
                                null
                            }
                            MoveRow(exercise, goal, version, off = ladder.current == null, onClick = { onEditExercise(exercise.id) })
                        }
                        s.moves.custom.forEach { (exercise, goal) ->
                            MoveRow(exercise, goal, null, off = !exercise.enabled, onClick = { onEditExercise(exercise.id) })
                        }
                        OutlinedButton(onClick = onAddExercise, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text(stringResource(R.string.settings_add_move)) }
                    }
                    SettingsPage.Language -> item { LanguagePicker(vm) }
                    SettingsPage.Updates -> item { UpdateSettings(s.settings.autoUpdateCheck, vm::setAutoUpdateCheck) }
                }
            }
        }

        picking?.let { minutes ->
            val existing = if (minutes == PICK_NEW) null else LocalTime.ofSecondOfDay(minutes * 60L)
            val initial = existing ?: nextFreeHour(s.settings.reminderTimes)
            val picker = rememberTimePickerState(initialHour = initial.hour, initialMinute = initial.minute)
            AlertDialog(
                onDismissRequest = { picking = null },
                confirmButton = {
                    TextButton(onClick = {
                        val chosen = LocalTime.of(picker.hour, picker.minute)
                        if (existing == null) vm.addTime(chosen) else vm.replaceTime(existing, chosen)
                        picking = null
                    }) { Text(stringResource(android.R.string.ok)) }
                },
                dismissButton = { TextButton(onClick = { picking = null }) { Text(stringResource(android.R.string.cancel)) } },
                text = { TimePicker(picker) },
            )
        }
    }
}

@Composable
private fun MoveRow(exercise: Exercise, goal: Int, version: String?, off: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MoveFigure(
            Poses.forKey(exercise.builtIn?.key),
            contentDescription = null,
            animate = false,
            modifier = Modifier.width(48.dp),
            color = if (off) MaterialTheme.colorScheme.outline else MaterialTheme.brand.figure,
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(exerciseName(exercise), style = MaterialTheme.typography.bodyLarge)
            val summary = stringResource(R.string.settings_move_summary, setAmount(exercise), totalAmount(exercise.unit, goal))
            Text(
                if (version != null) "$summary · $version" else summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (off) {
            Chip(stringResource(R.string.settings_move_off), MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DifficultySettings(avoidFloor: Boolean, level: StartLevel?, onAvoidFloor: (Boolean) -> Unit, onLevel: (StartLevel) -> Unit) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.padding(vertical = 6.dp)) {
        SwitchRow(stringResource(R.string.settings_avoid_floor), avoidFloor, onAvoidFloor)
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button) { choosing = true }.padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.settings_start_level), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text(
                level?.let { stringResource(startLevelLabel(it)) } ?: stringResource(R.string.settings_start_level_none),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
    if (choosing) {
        var picked by rememberSaveable { mutableStateOf(level ?: StartLevel.MIDDLE) }
        AlertDialog(
            onDismissRequest = { choosing = false },
            title = { Text(stringResource(R.string.settings_start_level)) },
            text = {
                Column {
                    Text(stringResource(R.string.settings_start_level_reset), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 8.dp))
                    StartLevel.entries.forEach { option ->
                        Row(
                            Modifier.fillMaxWidth().selectable(picked == option, role = Role.RadioButton) { picked = option }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = picked == option, onClick = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(startLevelLabel(option)))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    choosing = false
                    onLevel(picked)
                }) { Text(stringResource(R.string.settings_start_level_apply)) }
            },
            dismissButton = { TextButton(onClick = { choosing = false }) { Text(stringResource(android.R.string.cancel)) } },
        )
    }
}

@Composable
private fun UpdateSettings(autoCheck: Boolean, onAutoCheck: (Boolean) -> Unit) {
    val updater = rememberUpdater()
    val update by updater.state.collectAsStateWithLifecycle()
    val action = updateAction(update, updater)
    Column(Modifier.padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.settings_updates), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(stringResource(R.string.settings_version, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        updateStatusText(update)?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        if (action != null) {
            Button(onClick = action.run, modifier = Modifier.fillMaxWidth()) { Text(action.label) }
        } else {
            val idle = update is UpdateState.Idle || update is UpdateState.UpToDate
            OutlinedButton(onClick = updater::checkNow, enabled = idle, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.settings_update_check))
            }
        }
        SwitchRow(stringResource(R.string.settings_update_auto), autoCheck, onAutoCheck)
        Text(stringResource(R.string.settings_update_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Starts the picker on the next whole hour that has no reminder yet, instead of always at noon. */
private fun nextFreeHour(times: List<LocalTime>): LocalTime {
    val taken = times.map { it.hour }.toSet()
    val start = LocalTime.now().plusHours(1).withMinute(0).withSecond(0).withNano(0)
    return (0L until 24L).map { start.plusHours(it) }.firstOrNull { it.hour !in taken } ?: start
}

@Composable
private fun TimeRow(label: String, onEdit: () -> Unit, onRemove: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.weight(1f).clickable(role = Role.Button, onClick = onEdit).padding(vertical = 10.dp),
        )
        IconButton(onClick = onRemove) {
            Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.cd_remove_time, label), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Battery status sits with the reminders it affects; tapping opens the app's system page, where OnePlus keeps its own battery switch. */
@Composable
private fun BatteryChip() {
    val context = LocalContext.current
    val status = rememberSystemStatus()
    val brand = MaterialTheme.brand
    val open = {
        context.startActivity(Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", context.packageName, null)))
    }
    if (status.batteryUnrestricted) {
        Chip(stringResource(R.string.settings_battery_chip_ok), brand.doneContainer, MaterialTheme.colorScheme.onSurface, R.drawable.ic_check, open)
    } else {
        Chip(stringResource(R.string.settings_battery_chip_restricted), brand.warnContainer, brand.onWarn, R.drawable.ic_bolt, open)
    }
}

@Composable
private fun Chip(text: String, container: Color, content: Color, icon: Int? = null, onClick: (() -> Unit)? = null) {
    Surface(
        color = container,
        contentColor = content,
        shape = CircleShape,
        modifier = if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier,
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
            }
            Text(text, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange).padding(vertical = 6.dp),
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun LanguagePicker(vm: SettingsViewModel) {
    var current by remember { mutableStateOf(vm.language()) }
    val labels = mapOf(
        AppLanguage.SYSTEM to stringResource(R.string.settings_language_system),
        AppLanguage.ENGLISH to "English",
        AppLanguage.FINNISH to "Suomi",
    )
    Column {
        AppLanguage.entries.forEach { lang ->
            Row(
                Modifier.fillMaxWidth().selectable(current == lang, role = Role.RadioButton) {
                    current = lang
                    vm.setLanguage(lang)
                }.padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = current == lang, onClick = null)
                Spacer(Modifier.width(8.dp))
                Text(labels.getValue(lang))
            }
        }
    }
}


private enum class SettingsPage(val title: Int) {
    Overview(R.string.settings_title),
    Schedule(R.string.schedule),
    Moves(R.string.manage_moves),
    Language(R.string.settings_language),
    Updates(R.string.settings_updates),
}

@Composable
private fun SectionTitle(label: String) {
    Text(label, Modifier.padding(top = 22.dp, bottom = 6.dp),
        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun SettingsLink(title: Int, detail: String = "", onClick: () -> Unit) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
            if (detail.isNotEmpty()) Text(detail, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(painterResource(R.drawable.ic_chevron_right), null)
    }
}
