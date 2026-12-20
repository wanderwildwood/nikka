package com.wanderwildwood.nikka.ui

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.mudita.mmd.components.buttons.ButtonMMD
import com.mudita.mmd.components.text.TextMMD
import com.mudita.mmd.components.top_app_bar.TopAppBarMMD
import com.wanderwildwood.nikka.R
import com.wanderwildwood.nikka.data.Prefs
import com.wanderwildwood.nikka.data.Stats
import com.wanderwildwood.nikka.sit.Breathing
import com.wanderwildwood.nikka.sit.Plan
import com.wanderwildwood.nikka.sit.Sitting
import kotlinx.coroutines.delay
import java.time.ZoneId
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.Role
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester

private val PRESETS = listOf(5, 10, 15, 20, 30, 45, 60)

/**
 * The sitting as it will be set going, and nothing else (mock B, "the circle", 12-20): the length
 * in a circle, which is pressed to change it, a line saying when the bells ring, and Start. The
 * warm-up, the interval bell and the exact-alarm row live in Settings.
 */
@Composable
fun SitTab(c: AppState) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    var v by remember { mutableIntStateOf(0) }
    // Read again on every return, as Settings may have changed them.
    var checks by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        checks++
        onPauseOrDispose { }
    }
    val minutes = remember(v, checks) { prefs.minutes }
    val warmup = remember(checks) { prefs.warmupSec }
    val breatheFirst = remember(checks) { prefs.breatheFirstMin }
    val breath = remember(checks) { prefs.breath }
    val interval = remember(checks) { prefs.intervalMin }
    var pickLength by remember { mutableStateOf(false) }
    var pickOther by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(1f))
        val ink = MaterialTheme.colorScheme.onSurface
        val word = pluralStringResource(R.plurals.minutes_word, minutes)
        val change = stringResource(R.string.sit_length_change, minutes.toString(), word)
        Box(
            Modifier
                .size(225.dp)
                .clip(CircleShape)
                .border(2.dp, ink, CircleShape)
                .clickable { pickLength = true }
                .semantics(mergeDescendants = true) { role = Role.Button; contentDescription = change }
                .testTag("length"),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // A figure, like a speedometer's: exempt from the type scale.
                TextMMD(text = minutes.toString(), fontSize = 78.sp, lineHeight = 78.sp, fontWeight = FontWeight.Medium, modifier = Modifier.testTag("minutes"))
                TextMMD(text = word, style = MaterialTheme.typography.titleMedium)
            }
        }
        Spacer(Modifier.height(16.dp))
        TextMMD(
            text = if (interval == 0) stringResource(R.string.sit_bells_plain)
            else pluralStringResource(R.plurals.sit_bells_interval, interval, interval.toString()),
            style = MaterialTheme.typography.labelSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("bells"),
        )
        if (breatheFirst > 0 || warmup > 0) {
            TextMMD(
                text = stringResource(R.string.sit_summary_warmup, warmupValue(warmup, breatheFirst, breath.figure())),
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.weight(1f))
        ButtonMMD(
            onClick = {
                // Breathing first: the sitting starts when the breathing ends, with no warm-up.
                if (breatheFirst > 0) Breathing.start(context, breatheFirst, thenSit = true) else Sitting.start(context)
            },
            modifier = Modifier.fillMaxWidth().height(56.dp).testTag("start"),
        ) { TextMMD(text = stringResource(R.string.sit_start), style = MaterialTheme.typography.titleMedium) }
        Spacer(Modifier.height(20.dp))
    }

    if (pickLength) {
        val options = PRESETS.map { it to pluralStringResource(R.plurals.minutes_long, it, it.toString()) } +
            (OTHER to stringResource(R.string.sit_other))
        OptionsDialog(stringResource(R.string.sit_other_title), options, if (minutes in PRESETS) minutes else OTHER,
            onPick = { if (it == OTHER) pickOther = true else { prefs.minutes = it; v++ } },
            onDismiss = { pickLength = false })
    }
    if (pickOther) OtherLengthDialog(minutes, onSet = { prefs.minutes = it; v++ }, onDismiss = { pickOther = false })
}

private const val OTHER = -1

@Composable
private fun OtherLengthDialog(minutes: Int, onSet: (Int) -> Unit, onDismiss: () -> Unit) {
    // Empty, with the length now as its hint: typing replaces it rather than adding to it.
    var text by remember { mutableStateOf("") }
    var tried by remember { mutableStateOf(false) }
    val value = (text.trim().toIntOrNull() ?: minutes).takeIf { it in 1..MAX_MINUTES }
    val field = remember { FocusRequester() }
    val set: () -> Unit = { if (value != null) { onSet(value); onDismiss() } else tried = true }
    EInkDialog(onDismiss = onDismiss) {
        // The field is what the dialog is for: it takes the focus as it opens and the keyboard
        // comes up. Asked from inside the dialog, a frame after it is drawn: the field lives in
        // the dialog's own window, which a request from the screen beneath does not reach.
        val keyboardNow = LocalSoftwareKeyboardController.current
        LaunchedEffect(Unit) {
            withFrameNanos { }
            runCatching { field.requestFocus() }
            keyboardNow?.show()
        }
        TextMMD(text = stringResource(R.string.sit_other_title), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        Field(stringResource(R.string.sit_other_minutes), text, { text = it.filter(Char::isDigit).take(3) }, hint = minutes.toString(), number = true, modifier = Modifier.focusRequester(field), onDone = set)
        if (tried && value == null) {
            TextMMD(text = stringResource(R.string.sit_other_range, MAX_MINUTES), style = MaterialTheme.typography.labelSmall)
        }
        Spacer(Modifier.height(8.dp))
        DialogButton(stringResource(R.string.set), filled = true) { set() }
        DialogButton(stringResource(R.string.cancel), onClick = onDismiss)
    }
}

private const val MAX_MINUTES = 600

/** The sitting under way: dark while it runs, the paused screen while it waits. */
@Composable
fun SessionScreen(plan: Plan) {
    if (plan.paused) PausedScreen(plan) else SittingScreen(plan)
}

/**
 * While you sit: the screen dark, its light down, and nothing on it that changes, so the panel is
 * not redrawn until the warm-up gives way to the sitting or the sitting ends. It turns itself off
 * as it always would. A long press anywhere pauses the sitting; Back leaves it running.
 */
@Composable
private fun SittingScreen(plan: Plan) {
    val context = LocalContext.current
    val activity = context as? Activity
    BackHandler { activity?.moveTaskToBack(true) }
    DisposableEffect(Unit) {
        val window = activity?.window
        val before = window?.attributes?.screenBrightness
        val bar = window?.statusBarColor
        window?.attributes = window?.attributes?.apply { screenBrightness = 0f }
        // The status bar goes dark with the rest, its icons light.
        window?.statusBarColor = android.graphics.Color.BLACK
        window?.let { androidx.core.view.WindowCompat.getInsetsController(it, it.decorView).isAppearanceLightStatusBars = false }
        onDispose {
            if (bar != null) window.statusBarColor = bar
            window?.let { androidx.core.view.WindowCompat.getInsetsController(it, it.decorView).isAppearanceLightStatusBars = true }
            window?.attributes = window?.attributes?.apply {
                screenBrightness = before ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            }
        }
    }
    var warming by remember(plan) { mutableStateOf(plan.warmingUp(System.currentTimeMillis())) }
    LaunchedEffect(plan, warming) {
        if (warming) {
            delay((plan.sitStart - System.currentTimeMillis()).coerceAtLeast(0))
            warming = false
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("session")
            .pointerInput(plan) { detectTapGestures(onLongPress = { Sitting.pause(context) }) },
    ) {
        Column(Modifier.align(Alignment.Center).padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            TextMMD(
                text = stringResource(if (warming) R.string.session_warming else R.string.session_sitting),
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
            )
            Spacer(Modifier.height(8.dp))
            TextMMD(
                text = if (warming) stringResource(R.string.session_first_bell, Words.time(context, plan.sitStart))
                else stringResource(R.string.session_until, Words.time(context, plan.end)),
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White,
            )
        }
        TextMMD(
            text = stringResource(R.string.session_hold),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 32.dp),
        )
    }
}

/**
 * A paused sitting: the time sat so far, Go on, and End. In the app's own colours and light, as
 * any screen: it is a moment to choose, not to sit. Back leaves it paused.
 */
@Composable
private fun PausedScreen(plan: Plan) {
    val context = LocalContext.current
    val activity = context as? Activity
    BackHandler { activity?.moveTaskToBack(true) }
    val sat = plan.satBy(System.currentTimeMillis())
    val warming = plan.warmingUp(plan.pausedAt)
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).padding(horizontal = 20.dp).testTag("paused"),
    ) {
        Spacer(Modifier.weight(1f))
        TextMMD(
            text = stringResource(R.string.paused_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        TextMMD(
            text = if (warming) stringResource(R.string.paused_before_bell)
            else if (sat < 60) stringResource(R.string.paused_sat_under_minute)
            else stringResource(R.string.paused_sat, pluralStringResource(R.plurals.minutes_long, sat / 60, (sat / 60).toString())),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.weight(1f))
        ButtonMMD(
            onClick = { Sitting.resume(context) },
            modifier = Modifier.fillMaxWidth().height(56.dp).testTag("go_on"),
        ) { TextMMD(text = stringResource(R.string.paused_go_on), style = MaterialTheme.typography.titleMedium) }
        Spacer(Modifier.height(12.dp))
        HouseButton(
            stringResource(R.string.paused_end),
            { Sitting.endEarly(context) },
            Modifier.fillMaxWidth().height(56.dp).testTag("end_early"),
        )
        Spacer(Modifier.height(20.dp))
    }
}

/** The sitting just ended: how long it was, the streak it keeps, and a line about it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EndScreen(c: AppState, id: Long) {
    val context = LocalContext.current
    val session = remember(id, c.version) { c.store.session(id) }
    var note by remember(id) { mutableStateOf(session?.note.orEmpty()) }
    val done = {
        if (session != null && note.trim() != session.note) c.store.updateSession(id, session.satSec, note.trim())
        Sitting.noteDone(context)
    }
    BackHandler { done() }
    if (session == null) {
        LaunchedEffect(Unit) { Sitting.noteDone(context) }
        return
    }
    // Meditation's rest days keep its streak, as they do on its history page.
    val streak = remember(c.version, c.today) {
        val rests = c.store.habits().firstOrNull { it.builtin }?.let { c.store.rests(it.id) }.orEmpty()
        Stats.dailyStreak(Stats.sittingDays(c.store.sessions(), ZoneId.systemDefault()), c.today, rests)
    }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = { TopAppBarMMD(title = { TextMMD(text = stringResource(R.string.app_name)) }) },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(24.dp))
            TextMMD(
                text = Words.sat(context, session),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.testTag("end_sat"),
            )
            TextMMD(
                text = stringResource(R.string.end_span, Words.time(context, session.start), Words.time(context, session.start + (session.satSec * 1000L))),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (streak > 1) {
                Spacer(Modifier.height(4.dp))
                TextMMD(text = Words.streak(context, streak, weeks = false), style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(20.dp))
            Field(stringResource(R.string.end_note), note, { note = it.replace('\n', ' ').take(200) }, hint = stringResource(R.string.end_note_hint))
            Spacer(Modifier.weight(1f))
            ButtonMMD(onClick = done, modifier = Modifier.fillMaxWidth().height(56.dp).testTag("end_done")) {
                TextMMD(text = stringResource(R.string.done), style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
