package com.wanderwildwood.nikka.ui

import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.mudita.mmd.components.text.TextMMD
import com.mudita.mmd.components.top_app_bar.TopAppBarMMD
import com.wanderwildwood.nikka.R
import com.wanderwildwood.nikka.data.Backup
import com.wanderwildwood.nikka.data.DuraSpeed
import com.wanderwildwood.nikka.data.Prefs
import com.wanderwildwood.nikka.sit.Bell
import com.wanderwildwood.nikka.sit.Quiet
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(c: AppState, onBack: () -> Unit) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    var v by remember { mutableIntStateOf(0) }
    var about by remember { mutableStateOf(false) }
    var ringing by remember { mutableStateOf(false) }
    var showStreaks by remember { mutableStateOf(prefs.showStreaks) }
    var showMeditation by remember { mutableStateOf(prefs.showMeditation) }
    var hiddenTabs by remember { mutableStateOf(prefs.hiddenTabs) }
    var dark by remember { mutableStateOf(DarkChoice.read(context)) }
    var pickDark by remember { mutableStateOf(false) }
    var pickSize by remember { mutableStateOf(false) }
    val size = remember { TextSize.read(context) }

    // Read again on every return from the phone's settings, where these are changed.
    var checks by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        checks++
        onPauseOrDispose { }
    }
    val nm = context.getSystemService(NotificationManager::class.java)
    val policy = remember(checks) { nm.isNotificationPolicyAccessGranted }
    val dnd = remember(checks, v) { prefs.doNotDisturb && policy }
    val exactOn = remember(checks) { exactAlarmsOn(context) }
    val duraSpeedRisk = remember(checks, v) {
        DuraSpeed.newStop(context, prefs)
        DuraSpeed.atRisk(context, prefs)
    }

    fun open(intent: Intent) = runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        .onFailure { Notice.say(context, R.string.cannot_open) }

    val save = rememberLauncherForActivityResult(FilesCreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        // A file the picker has just made is empty; an existing one chosen to be replaced is not.
        val wasEmpty = runCatching {
            context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.SIZE), null, null, null)?.use {
                it.moveToFirst() && !it.isNull(0) && it.getLong(0) == 0L
            } ?: false
        }.getOrDefault(false)
        runCatching {
            val bytes = Backup.write(c.store).toByteArray()
            context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(bytes) }
        }.onSuccess { Notice.say(context, R.string.backup_saved) }
            .onFailure {
                // Do not leave behind the empty file the picker made; a file that was already there stays.
                if (wasEmpty) runCatching { android.provider.DocumentsContract.deleteDocument(context.contentResolver, uri) }
                Notice.say(context, R.string.backup_not_saved)
            }
    }
    val restore = rememberLauncherForActivityResult(FilesOpenDocument(writable = false)) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val text = context.contentResolver.openInputStream(uri)!!.use { Backup.readText(it) }
            c.store.replaceAll(Backup.read(text))
        }.onSuccess { Notice.say(context, R.string.restore_done) }
            .onFailure { Notice.say(context, R.string.restore_not_ours) }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBarMMD(
                title = { TextMMD(text = stringResource(R.string.settings_title)) },
                navigationIcon = { BarButton(Icons.Back, stringResource(R.string.cd_back), onBack) },
                actions = { BarButton(Icons.Info, stringResource(R.string.cd_about)) { about = true } },
            )
        },
    ) { padding ->
        val state = rememberLazyListState()
        PagedColumn(Modifier.padding(padding).fillMaxSize(), state = state, contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 20.dp, end = 12.dp)) {
            item { Spacer(Modifier.height(8.dp)) }
            // Only while it is still to do: a row for something already done is furniture.
            if (duraSpeedRisk) {
                item(key = "dura") {
                    SettingRow(stringResource(R.string.settings_duraspeed), stringResource(R.string.settings_duraspeed_open)) {
                        open(DuraSpeed.appInfo())
                    }
                }
                item(key = "dura_done") {
                    SettingRow(stringResource(R.string.settings_duraspeed_done), stringResource(R.string.settings_duraspeed_done_note)) {
                        prefs.duraSpeedAllowed = true
                        v++
                    }
                }
            }
            // In sections (12-21, forum review t/16213 #10): the sitting, the breathing, the habits, the look.
            item(key = "sit_heading") { Heading(stringResource(R.string.settings_sit_heading)) }
            sittingRows(prefs, exactOn, v) { v++ }
            item(key = "bell") {
                SettingRow(
                    stringResource(R.string.settings_try_bell),
                    stringResource(if (ringing) R.string.settings_bell_ringing else R.string.settings_bell_volume),
                ) {
                    if (!ringing) {
                        ringing = true
                        Bell.play(context, end = false) { ringing = false }
                    }
                }
            }
            item(key = "dnd") {
                SwitchRow(stringResource(R.string.settings_dnd), dnd, stringResource(R.string.settings_dnd_note)) { on ->
                    prefs.doNotDisturb = on
                    if (!on) Quiet(context).drop()
                    if (on && !policy) open(Intent(AndroidSettings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                    v++
                }
            }
            item(key = "breathe_heading") { Heading(stringResource(R.string.settings_breathe_heading)) }
            breatheRows(prefs, v) { v++ }
            item(key = "today_heading") { Heading(stringResource(R.string.settings_today_heading)) }
            item(key = "streaks") {
                SwitchRow(stringResource(R.string.settings_show_streaks), showStreaks, stringResource(R.string.settings_show_streaks_note)) { on ->
                    prefs.showStreaks = on
                    showStreaks = on
                }
            }
            item(key = "meditation") {
                SwitchRow(stringResource(R.string.settings_show_meditation), showMeditation, stringResource(R.string.settings_show_meditation_note)) { on ->
                    prefs.showMeditation = on
                    showMeditation = on
                }
            }
            // Forum review t/16213 #13: the parts of the app someone does not use, out of the bar.
            item(key = "tabs_heading") { Heading(stringResource(R.string.settings_tabs_heading)) }
            for (tab in TabChoice.ALL) {
                item(key = "tab_$tab") {
                    SwitchRow(tabName(tab), tab !in hiddenTabs) { on ->
                        val next = TabChoice.switched(tab, on, hiddenTabs)
                        if (next == null) {
                            Notice.say(context, R.string.settings_tabs_one_stays)
                        } else {
                            prefs.hiddenTabs = next
                            hiddenTabs = next
                        }
                    }
                }
            }
            item(key = "display_heading") { Heading(stringResource(R.string.settings_display_heading)) }
            if (DarkMode.ownSwitch(context)) item(key = "dark") {
                SettingRow(stringResource(R.string.settings_dark), darkName(dark)) { pickDark = true }
            }
            if (!DarkMode.phoneDecides(context)) item(key = "size") {
                SettingRow(stringResource(R.string.settings_text_size), sizeName(size)) { pickSize = true }
            }
            item(key = "backup") { Heading(stringResource(R.string.settings_backup_heading)) }
            item(key = "save") {
                SettingRow(stringResource(R.string.settings_save_backup), stringResource(R.string.settings_save_backup_note)) {
                    save.launch("practice-${LocalDate.now()}.json")
                }
            }
            item(key = "restore") {
                ArmedRow(stringResource(R.string.settings_restore), stringResource(R.string.settings_restore_armed)) {
                    restore.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                }
            }
        }
    }
    if (about) AboutDialog(onDismiss = { about = false })
    if (pickDark) {
        OptionsDialog(
            stringResource(R.string.settings_dark), DarkChoice.values().map { it to darkName(it) }, dark,
            onPick = { DarkChoice.choose(context, it); dark = it }, onDismiss = { pickDark = false },
        )
    }
    if (pickSize) {
        OptionsDialog(
            stringResource(R.string.settings_text_size), TextSize.values().map { it to sizeName(it) }, size,
            // The size belongs to the activity, so it starts over; Settings and its place in the list are kept.
            onPick = { if (it != size) { TextSize.choose(context, it); context.findActivity()?.recreate() } },
            onDismiss = { pickSize = false },
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun sizeName(size: TextSize): String = stringResource(
    when (size) {
        TextSize.NORMAL -> R.string.text_size_normal
        TextSize.LARGE -> R.string.text_size_large
        TextSize.LARGER -> R.string.text_size_larger
    },
)

@Composable
private fun darkName(choice: DarkChoice): String = stringResource(
    when (choice) {
        DarkChoice.FOLLOW -> R.string.dark_follow
        DarkChoice.ON -> R.string.dark_on
        DarkChoice.OFF -> R.string.dark_off
    },
)
