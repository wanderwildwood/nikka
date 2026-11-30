package com.wanderwildwood.nikka.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mudita.mmd.components.text.TextMMD
import com.mudita.mmd.components.top_app_bar.TopAppBarMMD
import com.wanderwildwood.nikka.R
import com.wanderwildwood.nikka.data.HabitOrder

/**
 * The habits in the order Today shows them, each with an arrow up and an arrow down, and under
 * them the archived ones, each with a way back. A press on a name opens that habit's page, which
 * is where one is archived.
 *
 * The rows are not keyed by habit: a keyed list follows its first row when that row moves, and
 * the page would slide after every press. Unkeyed, the names change places and the page stays.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArrangeScreen(c: AppState, onBack: () -> Unit, onHabit: (Long) -> Unit) {
    BackHandler { onBack() }
    val all = remember(c.version) { c.store.habits() }
    val active = remember(all) { HabitOrder.active(all) }
    val archived = remember(all) { HabitOrder.archived(all) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBarMMD(
                title = { TextMMD(text = stringResource(R.string.arrange_title)) },
                navigationIcon = { BarButton(Icons.Back, stringResource(R.string.cd_back), onBack) },
            )
        },
    ) { padding ->
        val state = rememberLazyListState()
        PagedColumn(Modifier.padding(padding).fillMaxSize(), state = state, showCutRow = true) {
            active.forEachIndexed { place, h ->
                item {
                    val name = habitName(h)
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("arrange_$place"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextMMD(
                            text = name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onHabit(h.id) }
                                .padding(start = 20.dp, top = 14.dp, bottom = 14.dp, end = 8.dp),
                        )
                        // The left and right arrows the app already has, turned a quarter to point up and down.
                        MoveButton(Icons.ChevronLeft, stringResource(R.string.cd_move_up, name), place > 0, "up_$place") {
                            c.store.moveHabit(h.id, up = true)
                        }
                        MoveButton(Icons.ChevronRight, stringResource(R.string.cd_move_down, name), place < active.lastIndex, "down_$place") {
                            c.store.moveHabit(h.id, up = false)
                        }
                        Spacer(Modifier.width(8.dp))
                    }
                    DottedRule(start = 20.dp, end = 20.dp)
                }
            }
            if (active.any { !it.builtin }) {
                item {
                    TextMMD(
                        text = stringResource(R.string.arrange_archive_hint),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    )
                }
            }
            if (archived.isNotEmpty()) {
                item { Heading(stringResource(R.string.arrange_archived), Modifier.padding(horizontal = 20.dp)) }
                archived.forEachIndexed { place, h ->
                    item {
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("archived_$place"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextMMD(
                                text = habitName(h),
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onHabit(h.id) }
                                    .padding(start = 20.dp, top = 14.dp, bottom = 14.dp, end = 8.dp),
                            )
                            TextMMD(
                                text = stringResource(R.string.arrange_bring_back),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clickable { c.store.setArchived(h.id, false) }
                                    .testTag("bring_back_$place")
                                    .padding(start = 12.dp, top = 14.dp, bottom = 14.dp, end = 20.dp),
                            )
                        }
                        DottedRule(start = 20.dp, end = 20.dp)
                    }
                }
            }
        }
    }
}

/** An arrow up or down beside a habit. At the end of the list it is not drawn, and keeps its place. */
@Composable
private fun MoveButton(arrow: ImageVector, description: String, enabled: Boolean, tag: String, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).let { if (enabled) it.clickable(onClick = onClick).testTag(tag) else it },
        contentAlignment = Alignment.Center,
    ) {
        if (enabled) {
            Icon(
                imageVector = arrow,
                contentDescription = description,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(22.dp).rotate(90f),
            )
        }
    }
}
