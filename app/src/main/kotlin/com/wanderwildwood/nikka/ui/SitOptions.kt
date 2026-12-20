package com.wanderwildwood.nikka.ui

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings as AndroidSettings
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.wanderwildwood.nikka.R
import com.wanderwildwood.nikka.data.Prefs

// The sitting's options, taken off the Sit tab into Settings (12-20, mock B): Settings holds every
// option the Sit tab does not show.

internal val WARMUPS = listOf(0, 10, 30, 60, 120)
// Breathing as the warm-up, in minutes. In the Warm-up choices these stand as their negatives,
// beside the timed warm-ups' seconds.
internal val BREATHE_FIRST = listOf(2, 5)
internal val INTERVALS = listOf(0, 5, 10, 15, 20, 30)

internal fun exactAlarmsOn(context: Context): Boolean =
    context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

/** The warm-up as a row's value says it: none, a time, or breathing in a pattern for a time. */
@Composable
internal fun warmupValue(warmupSec: Int, breatheFirstMin: Int, breathFigure: String): String =
    if (breatheFirstMin > 0) {
        stringResource(R.string.sit_warmup_breathe_row, breathFigure, pluralStringResource(R.plurals.minutes_long, breatheFirstMin, breatheFirstMin.toString()))
    } else {
        warmupName(warmupSec)
    }

@Composable
private fun warmupName(sec: Int): String = when {
    sec == 0 -> stringResource(R.string.none)
    sec < 60 -> pluralStringResource(R.plurals.seconds_long, sec, sec.toString())
    else -> pluralStringResource(R.plurals.minutes_long, sec / 60, (sec / 60).toString())
}

@Composable
private fun intervalName(min: Int): String =
    if (min == 0) stringResource(R.string.none) else pluralStringResource(R.plurals.every_minutes, min, min.toString())

/**
 * The sitting's rows at the top of Settings: exact alarms while they are off (a row for something
 * already allowed is furniture), the warm-up, and the interval bell.
 */
internal fun LazyListScope.sittingRows(prefs: Prefs, exactOn: Boolean, v: Int, onChange: () -> Unit) {
    if (!exactOn) {
        item(key = "exact") {
            val context = LocalContext.current
            SettingRow(stringResource(R.string.sit_exact), stringResource(R.string.sit_exact_allow)) {
                runCatching {
                    context.startActivity(
                        Intent(AndroidSettings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + context.packageName))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }.onFailure { Notice.say(context, R.string.cannot_open) }
            }
        }
    }
    item(key = "warmup") {
        var pick by remember { mutableStateOf(false) }
        val warmup = remember(v) { prefs.warmupSec }
        val breatheFirst = remember(v) { prefs.breatheFirstMin }
        val breath = remember(v) { prefs.breath }
        SettingRow(stringResource(R.string.sit_warmup), warmupValue(warmup, breatheFirst, breath.figure())) { pick = true }
        if (pick) {
            val options = WARMUPS.map { it to warmupName(it) } + BREATHE_FIRST.map {
                -it to stringResource(R.string.sit_warmup_breathe, pluralStringResource(R.plurals.minutes_long, it, it.toString()))
            }
            OptionsDialog(stringResource(R.string.sit_warmup), options, if (breatheFirst > 0) -breatheFirst else warmup,
                onPick = {
                    if (it < 0) {
                        prefs.breatheFirstMin = -it
                        prefs.warmupSec = 0
                    } else {
                        prefs.breatheFirstMin = 0
                        prefs.warmupSec = it
                    }
                    onChange()
                },
                onDismiss = { pick = false })
        }
    }
    item(key = "interval") {
        var pick by remember { mutableStateOf(false) }
        val interval = remember(v) { prefs.intervalMin }
        SettingRow(stringResource(R.string.sit_interval), intervalName(interval)) { pick = true }
        if (pick) {
            OptionsDialog(stringResource(R.string.sit_interval), INTERVALS.map { it to intervalName(it) }, interval,
                onPick = { prefs.intervalMin = it; onChange() }, onDismiss = { pick = false })
        }
    }
}
