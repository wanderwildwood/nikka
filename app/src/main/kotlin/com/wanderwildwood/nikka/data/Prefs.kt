package com.wanderwildwood.nikka.data

import android.content.Context
import com.wanderwildwood.nikka.sit.Breath
import com.wanderwildwood.nikka.sit.BreathCue
import com.wanderwildwood.nikka.sit.Plan

/**
 * The small things kept between visits: how the next sitting is set, the sitting under way if
 * there is one, and two switches. One private preferences file.
 */
class Prefs(context: Context) {
    private val p = context.getSharedPreferences("nikka", Context.MODE_PRIVATE)

    /** The length of the next sitting, in minutes. */
    var minutes: Int
        get() = p.getInt("minutes", 20)
        set(v) = p.edit().putInt("minutes", v).apply()

    var warmupSec: Int
        get() = p.getInt("warmup", 0)
        set(v) = p.edit().putInt("warmup", v).apply()

    /** Minutes between bells inside a sitting; 0 for none. */
    var intervalMin: Int
        get() = p.getInt("interval", 0)
        set(v) = p.edit().putInt("interval", v).apply()

    /** The Sit tab set for breathing rather than sitting. */
    var breathe: Boolean
        get() = p.getBoolean("breathe", false)
        set(v) = p.edit().putBoolean("breathe", v).apply()

    var breath: Breath
        get() = Breath(p.getInt("breath_in", 4), p.getInt("breath_hold", 7), p.getInt("breath_out", 8), p.getInt("breath_rest", 0))
            .takeIf { it.valid() } ?: Breath.FOUR_SEVEN_EIGHT
        set(v) = p.edit().putInt("breath_in", v.inSec).putInt("breath_hold", v.holdSec)
            .putInt("breath_out", v.outSec).putInt("breath_rest", v.restSec).apply()

    /** Minutes of breathing, rounded up to whole rounds. */
    var breathMinutes: Int
        get() = p.getInt("breath_minutes", 5)
        set(v) = p.edit().putInt("breath_minutes", v).apply()

    /** How each change of breath is marked: see BreathCue. */
    var breathCue: Int
        get() = p.getInt("breath_cue", BreathCue.VIBRATE)
        set(v) = p.edit().putInt("breath_cue", v).apply()

    /** Streaks shown beside each habit; off shows only the days done in the last 30. */
    var showStreaks: Boolean
        get() = p.getBoolean("show_streaks", true)
        set(v) = p.edit().putBoolean("show_streaks", v).apply()

    /** Meditation on Today. Off hides its row there only: the timer, the log and its page stay. */
    var showMeditation: Boolean
        get() = p.getBoolean("show_meditation", true)
        set(v) = p.edit().putBoolean("show_meditation", v).apply()

    /** The tabs hidden from the bar, by number (see TabChoice); none to begin with. */
    var hiddenTabs: Set<Int>
        get() = p.getStringSet("hidden_tabs", emptySet()).orEmpty().mapNotNull { it.toIntOrNull() }.toSet()
        set(v) = p.edit().putStringSet("hidden_tabs", v.map { it.toString() }.toSet()).apply()

    /** How much of a habit's history its page shows: 0 a week, 1 a month, 2 a year (see Span). */
    var habitSpan: Int
        get() = p.getInt("habit_span", 1)
        set(v) = p.edit().putInt("habit_span", v).apply()

    /** Minutes of breathing before a sitting, as its warm-up; 0 for none. */
    var breatheFirstMin: Int
        get() = p.getInt("breathe_first", 0)
        set(v) = p.edit().putInt("breathe_first", v).apply()

    var doNotDisturb: Boolean
        get() = p.getBoolean("dnd", false)
        set(v) = p.edit().putBoolean("dnd", v).apply()

    /** Said to be switched on in DuraSpeed's list, which no app can read; see DuraSpeed. */
    var duraSpeedAllowed: Boolean
        get() = p.getBoolean("duraspeed_allowed", false)
        set(v) = p.edit().putBoolean("duraspeed_allowed", v).apply()

    var duraSpeedStopSeen: Long
        get() = p.getLong("duraspeed_stop_seen", 0)
        set(v) = p.edit().putLong("duraspeed_stop_seen", v).apply()

    // ---- the sitting under way. commit, not apply: the next thing may be the process dying.

    var running: Plan?
        get() = if (!p.contains("run_start")) null else Plan(
            p.getLong("run_start", 0), p.getInt("run_warmup", 0), p.getInt("run_planned", 0), p.getInt("run_interval", 0),
            p.getLong("run_paused", -1L),
        )
        set(v) {
            val e = p.edit()
            if (v == null) {
                e.remove("run_start").remove("run_warmup").remove("run_planned").remove("run_interval").remove("run_rung")
                    .remove("run_shutdown").remove("run_paused")
            } else {
                e.remove("run_shutdown")
                e.putLong("run_start", v.start).putInt("run_warmup", v.warmupSec)
                    .putInt("run_planned", v.plannedSec).putInt("run_interval", v.intervalSec).putInt("run_rung", -1)
                    .putLong("run_paused", v.pausedAt)
            }
            e.commit()
        }

    /** The sitting under way paused or set going again: its start and pause, the bells rung kept. */
    fun pauseChanged(v: Plan) {
        p.edit().putLong("run_start", v.start).putLong("run_paused", v.pausedAt).commit()
    }

    /** The last bell rung in the sitting under way, -1 before the first. */
    var rung: Int
        get() = p.getInt("run_rung", -1)
        set(v) { p.edit().putInt("run_rung", v).commit() }

    /**
     * The last time the sitting under way was seen running, besides its bells: when the phone
     * said it was shutting down, or when the app was last opened or left; -1 for never.
     */
    var aliveAt: Long
        get() = p.getLong("run_shutdown", -1L)
        set(v) { p.edit().putLong("run_shutdown", v).commit() }

    /** The id Android gave the app's own Do Not Disturb rule (see Quiet); null when it has none. */
    var quietRule: String?
        get() = p.getString("quiet_rule", null)
        set(v) { p.edit().putString("quiet_rule", v).commit() }

    /**
     * The interruption filter 0.2.19 and earlier saved before setting Do Not Disturb, handed over
     * once and then forgotten; -1 for none.
     */
    fun takeOldFilter(): Int {
        if (!p.contains("filter_before")) return -1
        val held = p.getInt("filter_before", -1)
        p.edit().remove("filter_before").commit()
        return held
    }

    /** The sitting just ended, shown once with a place for a note; -1 for none. */
    var justEnded: Long
        get() = p.getLong("just_ended", -1)
        set(v) { p.edit().putLong("just_ended", v).commit() }
}
