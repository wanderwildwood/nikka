package com.wanderwildwood.nikka.sit

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import com.wanderwildwood.nikka.MainActivity

/**
 * What the phone's Do Not Disturb settings open when the app's rule is tapped there. It shows
 * nothing: it brings the app to the front, asked for as the launcher asks for it, and goes.
 */
class QuietRuleActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val open = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setClass(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { startActivity(open) }
        finish()
    }
}
