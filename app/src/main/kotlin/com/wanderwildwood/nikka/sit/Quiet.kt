package com.wanderwildwood.nikka.sit

import android.app.AutomaticZenRule
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Build
import android.service.notification.Condition
import com.wanderwildwood.nikka.R
import com.wanderwildwood.nikka.data.Prefs

/**
 * Do Not Disturb for the length of a sitting: alarms only, so the bells still ring and nothing
 * else does.
 *
 * It is done with a Do Not Disturb rule of the app's own (an automatic rule, listed in the
 * phone's Do Not Disturb settings), whose condition is true during a sitting and false
 * otherwise. 0.2.19 and earlier set the phone's one interruption filter and put back what it had
 * been: with one of the owner's schedules on, that switched Do Not Disturb on by hand, and it
 * stayed on after the schedule had ended. A rule of our own ends only itself; the owner's switch
 * and schedules are never written. Where they are stricter than alarms only, they hold.
 */
class Quiet(context: Context) {
    private val app = context.applicationContext
    private val prefs = Prefs(app)
    private val nm: NotificationManager = app.getSystemService(NotificationManager::class.java)

    /** condition://com.wanderwildwood.nikka/sitting, the same id for every install. */
    private val conditionId: Uri = Condition.newId(app).appendPath("sitting").build()

    /** Whether the owner allows the app to change Do Not Disturb at all. */
    private fun granted(): Boolean = runCatching { nm.isNotificationPolicyAccessGranted }.getOrDefault(false)

    /** A sitting begins: quiet, if it is wanted and allowed. */
    fun begin() {
        putBackOld()
        if (!prefs.doNotDisturb || !granted()) return
        val id = rule(make = true) ?: return
        state(id, Condition.STATE_TRUE)
    }

    /** The sitting is over, or the app is crashing: the app's own quiet ends, and only that. */
    fun end() {
        putBackOld()
        // Without the owner's leave Android has already taken the app's rules away.
        if (!granted()) return
        val id = rule(make = false) ?: return
        state(id, Condition.STATE_FALSE)
    }

    /**
     * The switch in Settings went off: the quiet ends and the rule is taken out of the phone's
     * list too, so nothing of the app's is left in the owner's Do Not Disturb settings.
     */
    fun drop() {
        end()
        if (!granted()) return
        val id = rule(make = false) ?: return
        runCatching { nm.removeAutomaticZenRule(id) }
        prefs.quietRule = null
    }

    private fun state(id: String, state: Int) {
        val summary = app.getString(R.string.quiet_rule_when)
        // SOURCE_CONTEXT on 15 and later: the app's own reading of its situation, not a
        // person's tap, so the system goes on treating a tap in Settings as the owner's word.
        val condition = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            Condition(conditionId, summary, state, Condition.SOURCE_CONTEXT)
        } else {
            Condition(conditionId, summary, state)
        }
        runCatching { nm.setAutomaticZenRuleState(id, condition) }
    }

    /**
     * The id of the app's one rule, found again if the saved id was lost or the rule was taken
     * away (Android removes an app's rules when its leave is withdrawn), and made if [make] and
     * there is none. Copies of it are removed, since Android allows an app only so many rules.
     */
    private fun rule(make: Boolean): String? {
        val stored = prefs.quietRule
        val ours = runCatching { nm.automaticZenRules }.getOrNull() ?: return null
        val pick = QuietRules.pick(stored, ours.mapValues { it.value?.conditionId?.toString() }, conditionId.toString())
        for (extra in pick.drop) runCatching { nm.removeAutomaticZenRule(extra) }
        if (pick.keep != null) {
            if (pick.keep != stored) prefs.quietRule = pick.keep
            return pick.keep
        }
        if (stored != null) prefs.quietRule = null
        if (!make) return null
        val made = runCatching { nm.addAutomaticZenRule(newRule()) }.getOrNull() ?: return null
        prefs.quietRule = made
        return made
    }

    private fun newRule(): AutomaticZenRule {
        val name = app.getString(R.string.quiet_rule_name)
        // No condition provider service: the app sets the rule's state itself, which Android
        // allows when the rule names one of the app's activities instead. Settings opens that
        // activity when the rule is tapped there.
        val opener = ComponentName(app, QuietRuleActivity::class.java)
        val filter = NotificationManager.INTERRUPTION_FILTER_ALARMS
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            AutomaticZenRule.Builder(name, conditionId)
                .setConfigurationActivity(opener)
                .setType(AutomaticZenRule.TYPE_OTHER)
                .setInterruptionFilter(filter)
                .setTriggerDescription(app.getString(R.string.quiet_rule_when))
                .setManualInvocationAllowed(false)
                .setEnabled(true)
                .build()
        } else {
            AutomaticZenRule(name, null, opener, conditionId, null, filter, true)
        }
    }

    /**
     * A sitting that was under way in 0.2.19 or earlier left the phone's own filter changed, and
     * what it had been saved. It is put back once, by the rule it was set under, and the saved
     * filter is cleared for good.
     */
    private fun putBackOld() {
        val held = prefs.takeOldFilter()
        if (held <= 0) return
        val now = runCatching { nm.currentInterruptionFilter }.getOrDefault(0)
        QuietRules.putBack(held, granted(), now)?.let { runCatching { nm.setInterruptionFilter(it) } }
    }

    companion object {
        @Volatile private var ready = false

        /**
         * Once per process, before anything else is done with a sitting. A quiet that a kill or a
         * restart left behind ends here, and one a crash ended goes on if its sitting does
         * ([sitting]). From here on a crash ends the quiet as the process's last word: the bells'
         * alarms outlive it, but the phone must not stay silenced on the hope that they are heard.
         */
        fun ready(context: Context, sitting: Boolean) {
            if (ready) return
            ready = true
            val app = context.applicationContext
            runCatching { Quiet(app).run { if (sitting) begin() else end() } }
            val before = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, error ->
                runCatching { Quiet(app).end() }
                before?.uncaughtException(thread, error)
            }
        }
    }
}

/** The parts of [Quiet] that need no phone, kept apart for the tests. */
object QuietRules {

    class Pick(val keep: String?, val drop: List<String>)

    /**
     * [ours] is every rule the app has, by id, with its condition id. The rule kept is the saved
     * one if it is still there under [mine], else the first under [mine]; any other under [mine]
     * is a copy and dropped. A rule under another condition is not ours to touch.
     */
    fun pick(stored: String?, ours: Map<String, String?>, mine: String): Pick {
        val matching = ours.filterValues { it == mine }.keys.sorted()
        val keep = if (stored != null && stored in matching) stored else matching.firstOrNull()
        return Pick(keep, matching.filter { it != keep })
    }

    /** NotificationManager.INTERRUPTION_FILTER_ALARMS, which 0.2.19 set for a sitting. */
    const val ALARMS = 4

    /**
     * [held] is the filter the phone was on before 0.2.19 changed it, 0 or less for none. Returns
     * the one to put back, or null when the owner has changed it since, no longer allows the app
     * to, or had alarms only on already.
     */
    fun putBack(held: Int, granted: Boolean, now: Int): Int? =
        if (held > 0 && held != ALARMS && granted && now == ALARMS) held else null
}
