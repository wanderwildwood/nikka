package com.wanderwildwood.nikka.ui

import android.content.Context
import android.content.res.Configuration

/**
 * The size of the words, as a choice of three on top of the phone's own font size. MuditaOS has
 * no font size setting, so there this is the only one; where the phone has one, Normal is
 * whatever it says.
 *
 * It is set on the activity's own configuration rather than inside the theme, so dialogs and the
 * selection menu, which read their sizes from the activity, grow with the rest.
 */
enum class TextSize(internal val times: Float) {
    NORMAL(1f), LARGE(1.15f), LARGER(1.3f);

    companion object {
        private const val PREFS = "text_size"
        private const val KEY = "size"

        /** Past this the tabs and the countdown run out of room on the Kompakt's 480 pixels. */
        internal const val MOST = 1.6f

        fun named(name: String?): TextSize = values().firstOrNull { it.name == name } ?: NORMAL

        /** Normal on KompaktOS, where the phone sets the size for every app; the choice kept here waits. */
        fun read(context: Context): TextSize = if (DarkMode.phoneDecides(context)) NORMAL else named(prefs(context).getString(KEY, null))

        fun choose(context: Context, size: TextSize) = prefs(context).edit().putString(KEY, size.name).apply()

        /** The scale to draw at, from the phone's own: never past [MOST], and never below the phone's. */
        fun scale(phone: Float, size: TextSize): Float = (phone * size.times).coerceAtMost(MOST).coerceAtLeast(phone)

        /** What an activity lays over its configuration, or null when there is nothing to change. */
        fun over(base: Context): Configuration? {
            val size = read(base)
            if (size == NORMAL) return null
            return Configuration().apply { fontScale = scale(base.resources.configuration.fontScale, size) }
        }

        // Read before the activity is attached, when it has no application context yet.
        private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    }
}
