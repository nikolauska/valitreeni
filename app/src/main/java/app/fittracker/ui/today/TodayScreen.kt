package app.fittracker.ui.today

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.fittracker.FitApp
import app.fittracker.R
import app.fittracker.data.ExerciseProgress
import app.fittracker.ui.currentLocale
import app.fittracker.ui.exerciseName
import app.fittracker.ui.formatDayLabel
import app.fittracker.ui.formatTime
import app.fittracker.ui.rememberUpdater
import app.fittracker.ui.setAmount
import app.fittracker.ui.showOnToday
import app.fittracker.ui.theme.brand
import app.fittracker.ui.totalAmount
import app.fittracker.ui.updateAction
import app.fittracker.ui.updateStatusText

@Composable
fun TodayScreen(
    onSingle: () -> Unit,
    onStartRound: () -> Unit,
    onOpenTutorial: (exerciseId: Long) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as FitApp
    val vm: TodayViewModel = viewModel { TodayViewModel(app) }
    val state by vm.state.collectAsStateWithLifecycle()
    var expanded by rememberSaveable { mutableStateOf<Long?>(null) }

    Scaffold { padding ->
        val s = state ?: return@Scaffold
        val open = s.day.focus.filter { !it.goalMet }
        val finished = s.day.focus.filter { it.goalMet }
        BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
            val viewport = constraints.maxHeight
            Layout(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState(), overscrollEffect = null),
                content = {
                    Column {
                        if (s.day.focus.isEmpty()) EmptyFocus(onOpenSettings)
                        else TodayHeader(s, onStartRound, onSingle)
                        Box(Modifier.padding(horizontal = 20.dp)) {
                            Nudges(s, onDismissMissed = vm::dismissMissedReminder)
                        }
                        if (s.day.focus.isNotEmpty()) {
                            Row(Modifier.padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(R.string.focus_title), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                                Text(stringResource(R.string.cd_goals_met, finished.size, s.day.focus.size),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    Column(Modifier.verticalScroll(rememberScrollState(), overscrollEffect = null)) {
                        (open + finished).forEach { p ->
                            key(p.exercise.id) {
                                val id = p.exercise.id
                                MoveRow(
                                    progress = p,
                                    isNew = !p.goalMet && id in s.newMoves,
                                    expanded = expanded == id,
                                    onToggle = { expanded = if (expanded == id) null else id },
                                    onAdd = { vm.addSet(id, p.exercise.amountPerSet) },
                                    onUndo = { vm.undo(id, s.day.date) },
                                    onSwap = if (p.goalMet) null else ({ vm.swap(id, s.day.date) }),
                                    onOpen = { onOpenTutorial(id) },
                                )
                            }
                        }
                    }
                    Reminder(s)
                },
            ) { (header, moves, reminder), bounds ->
                val top = header.measure(bounds)
                val bottom = reminder.measure(bounds)
                val space = viewport - top.height - bottom.height
                // With large text or a short landscape window, let the whole page scroll
                // instead of trapping the controls in a strip smaller than an expanded move.
                val listHeight = if (space >= 168.dp.roundToPx()) space else viewport
                val list = moves.measure(bounds.copy(maxHeight = listHeight))
                layout(bounds.maxWidth, top.height + list.height + bottom.height) {
                    top.placeRelative(0, 0)
                    list.placeRelative(0, top.height)
                    bottom.placeRelative(0, top.height + list.height)
                }
            }
        }
    }
}

@Composable
private fun TodayHeader(state: TodayUiState, onStartRound: () -> Unit, onSingle: () -> Unit) {
    val brand = MaterialTheme.brand
    val round = state.day.round
    val next = round.items.firstOrNull()
    val move = state.day.focus.firstOrNull { it.exercise.id == next?.exerciseId }
    val lastSet = next != null && round.items.size == 1 && move != null && move.done + next.amount >= move.goal
    Surface(color = brand.hero, contentColor = brand.onHero) {
        Column {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.today_title), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    Text(formatDayLabel(state.day.date, currentLocale()), style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    if (move == null || next == null) stringResource(R.string.hero_well_done)
                    else stringResource(R.string.next_exercise, setAmount(move.exercise, next.amount), exerciseName(move.exercise)),
                    style = MaterialTheme.typography.headlineLarge,
                )
                Text(
                    when {
                        round.isEmpty -> stringResource(R.string.hero_all_done)
                        lastSet -> stringResource(R.string.last_set)
                        else -> pluralStringResource(R.plurals.round_moves, round.items.size, round.items.size)
                    },
                    style = MaterialTheme.typography.bodyMedium, color = brand.onHero.copy(alpha = 0.85f),
                )
                if (state.streak > 0) StreakPill(state.streak, Modifier.padding(top = 8.dp))
                if (!round.isEmpty) {
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = onStartRound, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = brand.accent, contentColor = brand.onAccent),
                    ) {
                        Text(stringResource(R.string.start_numbered_round, round.roundNumber) + " · " +
                            stringResource(R.string.about_minutes, round.estimatedMinutes), style = MaterialTheme.typography.titleMedium)
                    }
                    if (!lastSet) TextButton(onClick = onSingle, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.single_set), color = brand.onHero)
                    }
                }
            }
            ForestView(state.sets, showCaption = false)
        }
    }
    Box(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) { ForestCaption(state.sets) }
}

@Composable
fun StreakPill(streak: Int, modifier: Modifier = Modifier) {
    val brand = MaterialTheme.brand
    Row(
        modifier.background(brand.onHero.copy(alpha = 0.12f), CircleShape).padding(start = 6.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_streak), contentDescription = null, tint = brand.accent, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(pluralStringResource(R.plurals.streak_days, streak, streak), style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun EmptyFocus(onOpenSettings: () -> Unit) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.empty_focus_title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.empty_focus_text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = onOpenSettings) { Text(stringResource(R.string.empty_focus_button)) }
    }
}

@SuppressLint("BatteryLife") // Personal app, not on Play: asking directly is the clearest way to stop OnePlus killing alarms.
@Composable
private fun Nudges(state: TodayUiState, onDismissMissed: () -> Unit) {
    val context = LocalContext.current
    val status = rememberSystemStatus()
    val locale = currentLocale()
    var askedOnce by rememberSaveable { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val updater = rememberUpdater()
    val update by updater.state.collectAsStateWithLifecycle()

    // Ask once per app start; Android itself stops showing the dialog after the user declines twice.
    // Before Android 13 there is no notification permission to ask for; the banner below opens settings instead.
    LaunchedEffect(status.notificationsEnabled) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !status.notificationsEnabled && !askedOnce) {
            askedOnce = true
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // A missed reminder is the one real problem, so only it gets error red.
        state.missedReminderAt?.let { at ->
            Nudge(
                stringResource(R.string.banner_missed_reminder, formatTime(at, locale)),
                stringResource(R.string.banner_dismiss),
                container = MaterialTheme.colorScheme.errorContainer,
                content = MaterialTheme.colorScheme.onErrorContainer,
                onAction = onDismissMissed,
            )
        }
        // Setup steps are calm amber hints, not errors: nothing has gone wrong yet.
        if (!status.notificationsEnabled) {
            Nudge(stringResource(R.string.banner_notifications_off), stringResource(R.string.banner_turn_on)) {
                context.startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                )
            }
        }
        // Only reachable before Android 13: USE_EXACT_ALARM can't be revoked, but Android 12's
        // SCHEDULE_EXACT_ALARM can be, under "Alarms & reminders".
        if (!status.exactAlarmsAllowed) {
            Nudge(stringResource(R.string.banner_exact_alarms), stringResource(R.string.banner_turn_on)) {
                context.startActivity(
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, "package:${context.packageName}".toUri()),
                )
            }
        }
        if (!status.batteryUnrestricted) {
            Nudge(stringResource(R.string.banner_battery), stringResource(R.string.banner_fix)) {
                context.startActivity(
                    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, "package:${context.packageName}".toUri()),
                )
            }
        }
        if (update.showOnToday()) {
            val action = updateAction(update, updater)
            // Good news, not a problem: calm green instead of the amber setup hints.
            Nudge(
                updateStatusText(update).orEmpty(),
                action?.label,
                container = MaterialTheme.brand.doneContainer,
                content = MaterialTheme.colorScheme.onSurface,
                icon = R.drawable.ic_download,
                onAction = { action?.run?.invoke() },
            )
        }
    }
}

@Composable
private fun Nudge(
    text: String,
    action: String?,
    container: androidx.compose.ui.graphics.Color = MaterialTheme.brand.warnContainer,
    content: androidx.compose.ui.graphics.Color = MaterialTheme.brand.onWarn,
    icon: Int = R.drawable.ic_bolt,
    onAction: () -> Unit,
) {
    Surface(color = container, contentColor = content, shape = RoundedCornerShape(14.dp)) {
        // Fixed height so the strip doesn't jump when a download finishes and its button disappears.
        Row(Modifier.heightIn(min = 52.dp).padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(text, Modifier.weight(1f).padding(end = 8.dp), style = MaterialTheme.typography.bodyMedium)
            if (action != null) TextButton(onClick = onAction) { Text(action, color = content, style = MaterialTheme.typography.labelLarge) }
        }
    }
}

@Composable
private fun Reminder(state: TodayUiState) {
    val locale = currentLocale()
    val reminder = when {
        state.paused -> stringResource(R.string.reminders_paused)
        state.nextReminderAt != null -> stringResource(R.string.next_reminder, formatTime(state.nextReminderAt, locale))
        else -> stringResource(R.string.no_reminders)
    }
    Text(
        reminder,
        Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun MoveRow(
    progress: ExerciseProgress,
    isNew: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    onAdd: () -> Unit,
    onUndo: () -> Unit,
    onSwap: (() -> Unit)?,
    onOpen: () -> Unit,
) {
    val e = progress.exercise
    val name = exerciseName(e)
    val openLabel = stringResource(R.string.cd_open_tutorial, name)
    Column(Modifier.padding(horizontal = 20.dp).animateContentSize()) {
        Row(Modifier.fillMaxWidth().clickable(onClick = onToggle).heightIn(min = 56.dp),
            verticalAlignment = Alignment.CenterVertically) {
            if (progress.goalMet) {
                Icon(painterResource(R.drawable.ic_check), stringResource(R.string.cd_done), Modifier.size(20.dp), tint = MaterialTheme.brand.done)
            } else {
                Box(Modifier.size(20.dp).padding(3.dp).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape))
            }
            Column(Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 6.dp)) {
                Text(name, style = MaterialTheme.typography.titleMedium)
                if (isNew) Text(stringResource(R.string.new_move), style = MaterialTheme.typography.labelSmall)
            }
            Text(stringResource(R.string.progress_of, totalAmount(e.unit, progress.done), totalAmount(e.unit, progress.goal)),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Icon(painterResource(R.drawable.ic_chevron_right), null, Modifier.size(20.dp).rotate(if (expanded) 90f else 0f))
        }
        if (expanded) {
            TextButton(onClick = onOpen) { Text(openLabel) }
            Row(Modifier.padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                val undoLabel = stringResource(R.string.cd_undo_set, name)
                OutlinedIconButton(
                    onClick = onUndo,
                    enabled = progress.done > 0,
                    modifier = Modifier.size(48.dp).semantics { contentDescription = undoLabel },
                ) { Icon(painterResource(R.drawable.ic_undo), contentDescription = null) }
                val amount = setAmount(e)
                val addLabel = stringResource(R.string.cd_add_set, amount, name)
                Button(onClick = onAdd, modifier = Modifier.weight(1f).height(48.dp).semantics { contentDescription = addLabel }) {
                    Text("+ $amount", style = MaterialTheme.typography.titleMedium)
                }
                if (onSwap != null) TextButton(onClick = onSwap) { Text(stringResource(R.string.swap)) }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}
