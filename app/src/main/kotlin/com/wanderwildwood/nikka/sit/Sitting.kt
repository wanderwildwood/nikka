package com.wanderwildwood.nikka.sit

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.util.Log
import com.wanderwildwood.nikka.BuildConfig
import com.wanderwildwood.nikka.MainActivity
import com.wanderwildwood.nikka.data.Prefs
import com.wanderwildwood.nikka.data.Store
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Starting, ringing and ending a sitting. The timing is AlarmManager's, not a coroutine's: each
 * bell is an exact alarm allowed while the phone is idle, and the end bell is an alarm clock,
 * which Doze always lets through. So the bells come with the screen off, in Doze, and after the
 * process has been stopped. A foreground service with a quiet notification runs alongside so
 * the system keeps the app in hand for the length of the sitting.
 *
 * Only the next bell is ever set; ringing it sets the one after. Each bell carries its number,
 * and one that has already rung is not rung twice.
 */
object Sitting {

    private val _running = MutableStateFlow<Plan?>(null)
    /** The sitting under way, for the screens. */
    val running: StateFlow<Plan?> = _running

    private val _ended = MutableStateFlow(-1L)
    /** The sitting just ended, waiting for its note; -1 for none. */
    val ended: StateFlow<Long> = _ended

    /**
     * Reads the state back after the process has started again. Called from the activity, so it
     * may start the foreground service.
     */
    fun load(context: Context) {
        val prefs = Prefs(context)
        _running.value = prefs.running
        _ended.value = prefs.justEnded
        val p = prefs.running ?: return
        val now = System.currentTimeMillis()
        when {
            // Set going before the phone last started: the restart cut it off. The word that the
            // phone has started may not have come yet, or may never come to an app that had been
            // force-stopped, so it is ended here as well.
            p.beganBefore(bootedAt(now)) -> endAfterRestart(context)
            // Its end passed while nothing was running to hear it (its alarm went with a
            // force-stop): finished now, at its planned length. A paused one has no end yet.
            !p.paused && now > p.end + 60_000L -> finish(context, p.plannedSec)
            // Still under way, but a force-stop may have taken its alarms and the service with
            // them: set going again. A bell that has rung is not rung twice.
            else -> {
                seen(context)
                try {
                    context.startForegroundService(Intent(context, SitService::class.java).setAction(SitService.ACTION_START))
                } catch (e: IllegalStateException) {
                    schedule(context)
                }
            }
        }
    }

    /** When the phone last started, on the wall clock, seen at [now]. */
    private fun bootedAt(now: Long): Long = now - SystemClock.elapsedRealtime()

    /**
     * Sets a sitting going as the Sit tab has it set. [warmup] false leaves the warm-up out, for
     * a sitting that follows a breathing session: the breathing was the warm-up.
     */
    fun start(context: Context, warmup: Boolean = true) {
        val prefs = Prefs(context)
        val plan = Plan(
            start = System.currentTimeMillis(),
            warmupSec = if (warmup) prefs.warmupSec else 0,
            plannedSec = prefs.minutes * 60,
            intervalSec = prefs.intervalMin * 60,
        )
        prefs.running = plan
        prefs.justEnded = -1
        _ended.value = -1
        _running.value = plan
        quiet(context, prefs, on = true)
        context.startForegroundService(Intent(context, SitService::class.java).setAction(SitService.ACTION_START))
    }

    /**
     * Rings the bell that is due, if it has not rung, then sets the next. Called by the alarm,
     * and once as the sitting starts, which rings the first bell straight away when there is no
     * warm-up. Bells are found by the time, not by the alarm's word for which one it was: one
     * that comes late, after Doze held it, rings once for everything due by then.
     */
    fun bell(context: Context, onSound: (end: Boolean) -> Unit) {
        val prefs = Prefs(context)
        val plan = prefs.running ?: return
        // Paused: no bell is due until it goes on.
        if (plan.paused) return
        val bells = plan.bells()
        val now = System.currentTimeMillis()
        // Any bell due by now that has not rung rings once, as the latest of them.
        val due = bells.lastOrNull { it.index > prefs.rung && it.at <= now + 1_000 }
        if (due != null) {
            if (BuildConfig.DEBUG) Log.i("nikka", "bell ${due.index} ${due.kind} due ${due.at} rang ${now} late ${now - due.at} ms")
            prefs.rung = due.index
            if (due.kind == Plan.Kind.END) {
                onSound(true)
                finish(context, plan.plannedSec)
                return
            }
            onSound(false)
        }
        schedule(context)
    }

    /** Sets the alarm for the next bell still to ring. */
    fun schedule(context: Context) {
        val prefs = Prefs(context)
        val plan = prefs.running ?: return
        if (plan.paused) return
        val next = plan.next(prefs.rung) ?: return
        val am = context.getSystemService(AlarmManager::class.java)
        val pi = alarmIntent(context, next.index)
        if (!am.canScheduleExactAlarms()) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.at, pi)
        } else if (next.kind == Plan.Kind.END) {
            am.setAlarmClock(AlarmManager.AlarmClockInfo(next.at, openApp(context)), pi)
        } else {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.at, pi)
        }
    }

    /**
     * After a restart: a sitting set going before it is ended, for the time it is known to have
     * run (see [Plan.aliveUntil]). One set going since, in the time before the word of the
     * restart came, is left alone.
     */
    fun endAfterRestart(context: Context) {
        val prefs = Prefs(context)
        val plan = prefs.running ?: return
        val bootAt = bootedAt(System.currentTimeMillis())
        if (!plan.beganBefore(bootAt)) return
        finish(context, plan.satAfterRestart(prefs.rung, prefs.aliveAt, bootAt))
    }

    /**
     * The sitting under way is known to be running now: called as the phone shuts down (heard by
     * [SitService], the only place that word reaches) and as the app is opened or left, so a
     * restart that cuts it off logs it up to here and not only up to its last bell.
     */
    fun seen(context: Context) {
        val prefs = Prefs(context)
        val plan = prefs.running ?: return
        // Not after a restart that has yet to end it: that time was the phone off.
        if (plan.beganBefore(bootedAt(System.currentTimeMillis()))) return
        prefs.aliveAt = System.currentTimeMillis()
    }

    /**
     * Pauses the sitting, by a long press: the bells wait, and the clock stops. Do Not Disturb
     * stays as the sitting set it. Ending is then a choice of its own on the paused screen, so a
     * long press can no longer end a sitting by accident (forum review, 12-20).
     */
    fun pause(context: Context) {
        val prefs = Prefs(context)
        val plan = prefs.running ?: return
        if (plan.paused) return
        val now = System.currentTimeMillis()
        val p = plan.pause(now)
        prefs.pauseChanged(p)
        // Running up to here: a restart while paused logs the time sat before the pause.
        prefs.aliveAt = now
        context.getSystemService(AlarmManager::class.java).cancel(alarmIntent(context, 0))
        _running.value = p
        refresh(context)
    }

    /** Goes on after a pause: the bells still to come move on by the time paused. */
    fun resume(context: Context) {
        val prefs = Prefs(context)
        val plan = prefs.running ?: return
        if (!plan.paused) return
        val p = plan.resume(System.currentTimeMillis())
        prefs.pauseChanged(p)
        _running.value = p
        schedule(context)
        refresh(context)
    }

    /** The service's notification says the sitting's state again. */
    private fun refresh(context: Context) {
        try {
            context.startForegroundService(Intent(context, SitService::class.java).setAction(SitService.ACTION_REFRESH))
        } catch (e: IllegalStateException) {
            // Only from the open app, where a foreground service may always be started.
        }
    }

    /** Ends the sitting early, from the paused screen: logged for the time actually sat. */
    fun endEarly(context: Context) {
        val plan = Prefs(context).running ?: return
        finish(context, plan.satBy(System.currentTimeMillis()))
    }

    private fun finish(context: Context, satSec: Int) {
        val prefs = Prefs(context)
        val plan = prefs.running ?: return
        context.getSystemService(AlarmManager::class.java).cancel(alarmIntent(context, 0))
        // A warm-up left before the first bell is not a sitting.
        val id = if (satSec > 0) Store.get(context).addSession(plan.sitStart, plan.plannedSec, satSec) else -1L
        prefs.running = null
        prefs.justEnded = id
        quiet(context, prefs, on = false)
        _running.value = null
        _ended.value = id
        try {
            context.startService(Intent(context, SitService::class.java).setAction(SitService.ACTION_STOP))
        } catch (e: IllegalStateException) {
            // From the background after a restart, with no service running there is none to stop.
        }
    }

    fun noteDone(context: Context) {
        Prefs(context).justEnded = -1
        _ended.value = -1
    }

    /**
     * Do Not Disturb for the length of a sitting, alarms only, so the bells still ring and
     * nothing else does. Put back afterwards as it was, unless the person changed it meanwhile.
     */
    private fun quiet(context: Context, prefs: Prefs, on: Boolean) {
        val nm = context.getSystemService(NotificationManager::class.java)
        if (!nm.isNotificationPolicyAccessGranted) return
        if (on && prefs.doNotDisturb) {
            prefs.filterBefore = nm.currentInterruptionFilter
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALARMS)
        } else if (!on && prefs.filterBefore >= 0) {
            if (nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALARMS) {
                nm.setInterruptionFilter(prefs.filterBefore)
            }
            prefs.filterBefore = -1
        }
    }

    // One PendingIntent for every bell, so setting the next replaces the last and a cancel
    // catches whichever is pending. The bell's number rides as an extra.
    private fun alarmIntent(context: Context, index: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context, 0,
            Intent(context, BellReceiver::class.java).putExtra(BellReceiver.EXTRA_INDEX, index),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
        context, 1,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
