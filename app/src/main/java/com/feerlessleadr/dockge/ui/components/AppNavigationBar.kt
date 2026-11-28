package com.feerlessleadr.dockge.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.feerlessleadr.dockge.R

/** Top-level routes shown in the bottom bar (ALERTS is opened from Settings). */
object Tabs {
    const val INSTANCES = "list"
    const val ALERTS = "alerts"
    const val SETTINGS = "settings"
    val all = listOf(INSTANCES, SETTINGS)
}

/**
 * The bottom bar as a floating rounded bar with space around it, in the style of Downbeat. The current tab sits in a pill
 * in the theme colour and shows its name (the pill widens to hold it); the other tabs show their icon only, and their
 * names are still read out for accessibility.
 */
@Composable
fun AppNavigationBar(current: String, onNavigate: (String) -> Unit) {
    Box(Modifier.fillMaxWidth().navigationBarsPadding()) {
        Surface(
            shape = RoundedCornerShape(30.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            tonalElevation = 3.dp,
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Row(
                Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BarItem(current == Tabs.INSTANCES, "Instances", painterResource(R.drawable.ic_server)) { onNavigate(Tabs.INSTANCES) }
                BarItem(current == Tabs.SETTINGS, "Settings", rememberVectorPainter(Icons.Filled.Settings)) { onNavigate(Tabs.SETTINGS) }
            }
        }
    }
}

@Composable
private fun BarItem(selected: Boolean, label: String, icon: Painter, onClick: () -> Unit) {
    val container by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent, label = "navPill",
    )
    val content = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        Modifier.clip(RoundedCornerShape(24.dp)).background(container)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 8.dp).heightIn(min = 40.dp).animateContentSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = if (selected) null else label, tint = content, modifier = Modifier.size(24.dp))
            if (selected) {
                Text(label, style = MaterialTheme.typography.labelLarge, color = content, maxLines = 1, modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}
