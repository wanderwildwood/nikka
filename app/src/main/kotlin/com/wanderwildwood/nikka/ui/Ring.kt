package com.wanderwildwood.nikka.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** How wide the circle is, on every screen that shows one. */
internal val RING_SIZE = 225.dp

/**
 * The circle the app's screens share (12-21, from the forum review t/16213 #10): the Sit tab's
 * length, the Breathe tab's pattern, and the sitting and the breathing under way, so each looks
 * like the others. Pressed to change what it holds when [onClick] is given, said as [said].
 */
@Composable
internal fun Ring(
    modifier: Modifier = Modifier,
    said: String? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val ink = MaterialTheme.colorScheme.onSurface
    Box(
        modifier
            .size(RING_SIZE)
            .clip(CircleShape)
            .border(2.dp, ink, CircleShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .then(
                if (said != null) Modifier.semantics(mergeDescendants = true) {
                    if (onClick != null) role = Role.Button
                    contentDescription = said
                } else Modifier,
            ),
        contentAlignment = Alignment.Center,
        content = content,
    )
}
