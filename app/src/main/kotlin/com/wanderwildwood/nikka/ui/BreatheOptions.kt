package com.wanderwildwood.nikka.ui

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.wanderwildwood.nikka.R
import com.wanderwildwood.nikka.data.Prefs
import com.wanderwildwood.nikka.sit.BreathCue

// The breathing's options, taken off the Breathe tab into Settings (12-21, forum review t/16213
// #10), as the sitting's were (SitOptions.kt).

internal val BREATH_MINUTES = listOf(1, 2, 3, 5, 10, 15)

@Composable
internal fun cueName(cue: Int): String = stringResource(
    when (cue) {
        BreathCue.TONE -> R.string.cue_tone
        BreathCue.BOTH -> R.string.cue_both
        BreathCue.SCREEN -> R.string.cue_screen
        else -> R.string.cue_vibrate
    },
)

/** The breathing's rows in Settings: how long a session is, and how each change of phase is cued. */
internal fun LazyListScope.breatheRows(prefs: Prefs, v: Int, onChange: () -> Unit) {
    item(key = "breath_length") {
        var pick by remember { mutableStateOf(false) }
        val minutes = remember(v) { prefs.breathMinutes }
        val breath = remember(v) { prefs.breath }
        val rounds = breath.rounds(minutes)
        SettingRow(
            stringResource(R.string.breath_length),
            stringResource(
                R.string.breath_length_value,
                pluralStringResource(R.plurals.minutes_long, minutes, minutes.toString()),
                pluralStringResource(R.plurals.breath_done_rounds, rounds, rounds),
            ),
        ) { pick = true }
        if (pick) {
            val names = BREATH_MINUTES.map { it to pluralStringResource(R.plurals.minutes_long, it, it.toString()) }
            OptionsDialog(stringResource(R.string.breath_length), names, minutes,
                onPick = { prefs.breathMinutes = it; onChange() }, onDismiss = { pick = false })
        }
    }
    item(key = "breath_cue") {
        var pick by remember { mutableStateOf(false) }
        val cue = remember(v) { prefs.breathCue }
        SettingRow(stringResource(R.string.breath_cue), cueName(cue)) { pick = true }
        if (pick) {
            OptionsDialog(stringResource(R.string.breath_cue), BreathCue.ALL.map { it to cueName(it) }, cue,
                onPick = { prefs.breathCue = it; onChange() }, onDismiss = { pick = false })
        }
    }
}
