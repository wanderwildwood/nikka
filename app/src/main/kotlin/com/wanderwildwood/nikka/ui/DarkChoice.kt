package com.wanderwildwood.nikka.ui

import android.content.Context
import android.content.res.Configuration

/**
 * Dark mode as a choice of three, over the shared [DarkMode]: follow the phone, always on, or
 * always off. [DarkMode.set] alone holds only while it differs from what the phone says, so a
 * choice of On made while the phone is dark would go light with it in the morning.
 */
enum class DarkChoice {
    FOLLOW, ON, OFF;

    companion object {
        // DarkMode's own preferences, by the names it keeps them under.
        private const val PREFS = "dark_mode"
        private const val KEY_ON = "on"
        private const val KEY_OWN = "own"
        private const val KEY_HOME = "home_dark"

        fun of(own: Boolean, on: Boolean): DarkChoice = if (!own) FOLLOW else if (on) ON else OFF

        private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        fun read(context: Context): DarkChoice = prefs(context).let { of(it.getBoolean(KEY_OWN, false), it.getBoolean(KEY_ON, false)) }

        fun choose(context: Context, choice: DarkChoice) {
            if (choice == FOLLOW) {
                val night = context.applicationContext.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                DarkMode.set(context, night == Configuration.UI_MODE_NIGHT_YES || prefs(context).getBoolean(KEY_HOME, false))
                prefs(context).edit().putBoolean(KEY_OWN, false).apply()
            } else {
                DarkMode.set(context, choice == ON)
                prefs(context).edit().putBoolean(KEY_OWN, true).apply()
            }
        }
    }
}
