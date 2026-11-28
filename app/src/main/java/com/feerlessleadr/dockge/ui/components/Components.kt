package com.feerlessleadr.dockge.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.feerlessleadr.dockge.ui.theme.DockgeColors

/** The meaning of a tile or chip; it decides the tonal container and content color. */
enum class Tone { Ok, Warn, Error, Info, Neutral }

@Composable
fun Tone.container(): Color = when (this) {
    Tone.Ok -> DockgeColors.status.okContainer
    Tone.Warn -> DockgeColors.status.warnContainer
    Tone.Error -> MaterialTheme.colorScheme.errorContainer
    Tone.Info -> MaterialTheme.colorScheme.primaryContainer
    Tone.Neutral -> MaterialTheme.colorScheme.surfaceContainerHighest
}

@Composable
fun Tone.content(): Color = when (this) {
    Tone.Ok -> DockgeColors.status.ok
    Tone.Warn -> DockgeColors.status.warn
    Tone.Error -> MaterialTheme.colorScheme.onErrorContainer
    Tone.Info -> MaterialTheme.colorScheme.onPrimaryContainer
    Tone.Neutral -> MaterialTheme.colorScheme.onSurfaceVariant
}

/** A rounded square with an icon, tinted by tone. */
@Composable
fun StatusTile(painter: Painter, tone: Tone, modifier: Modifier = Modifier) {
    Box(
        modifier.size(40.dp).background(tone.container(), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painter, contentDescription = null, tint = tone.content(), modifier = Modifier.size(22.dp))
    }
}

@Composable
fun StatusTile(icon: ImageVector, tone: Tone, modifier: Modifier = Modifier) = StatusTile(rememberVectorPainter(icon), tone, modifier)

@Composable
fun StatusTile(@DrawableRes icon: Int, tone: Tone, modifier: Modifier = Modifier) = StatusTile(painterResource(icon), tone, modifier)

@Composable
fun StatusChip(text: String, tone: Tone, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(8.dp), color = tone.container()) {
        Text(
            text,
            Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelMedium,
            color = tone.content(),
            maxLines = 1,
        )
    }
}

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier.padding(start = 4.dp, top = 12.dp, bottom = 2.dp),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
    )
}

/** The list card used everywhere: a tonal container, optionally clickable. Content is laid out in a row. */
@Composable
fun ListCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    container: Color = MaterialTheme.colorScheme.surfaceContainer,
    content: @Composable RowScope.() -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    val colors = CardDefaults.cardColors(containerColor = container)
    val inner: @Composable () -> Unit = {
        Row(
            Modifier.fillMaxWidth().padding(PaddingValues(horizontal = 14.dp, vertical = 12.dp)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
    if (onClick != null) Card(onClick, modifier.fillMaxWidth(), enabled = enabled, shape = shape, colors = colors) { inner() }
    else Card(modifier.fillMaxWidth(), shape = shape, colors = colors) { inner() }
}

/**
 * The screen title as a rounded card in the theme colour, in the style of Downbeat: the title, a line of live counts under
 * it, and an optional big round icon. A back arrow (and [actions]) sit in a row above the card when [onBack] is given.
 */
@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    icon: Painter? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    androidx.compose.foundation.layout.Column(modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp)) {
        if (onBack != null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.IconButton(onClick = onBack) {
                    Icon(androidx.compose.material.icons.Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                actions()
            }
        }
        val onCard = MaterialTheme.colorScheme.onPrimaryContainer
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.primaryContainer)
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = onCard,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
                subtitle?.let {
                    // Always one line tall, so the card does not jump when the counts arrive.
                    Text(it.ifBlank { " " }, style = MaterialTheme.typography.bodyMedium, maxLines = 2, color = onCard.copy(alpha = 0.75f))
                }
            }
            if (icon != null) {
                Box(
                    Modifier.padding(start = 12.dp).size(52.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(26.dp))
                }
            }
        }
    }
}

/** A text field with the app's rounded shape and a soft filled look, used by the add-instance and sign-in forms. */
@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    keyboardOptions: androidx.compose.foundation.text.KeyboardOptions = androidx.compose.foundation.text.KeyboardOptions.Default,
    visualTransformation: androidx.compose.ui.text.input.VisualTransformation = androidx.compose.ui.text.input.VisualTransformation.None,
) {
    androidx.compose.material3.OutlinedTextField(
        value, onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        supportingText = supportingText?.let { { Text(it) } },
        keyboardOptions = keyboardOptions,
        visualTransformation = visualTransformation,
        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
        ),
    )
}

/** Progress of a short multi-step form: [total] bars, the first [step] of them filled. */
@Composable
fun StepBar(step: Int, total: Int, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(total) { i ->
            Box(
                Modifier.weight(1f).height(5.dp).clip(RoundedCornerShape(3.dp))
                    .background(if (i < step) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant),
            )
        }
    }
}

/**
 * The app's dialog: a large rounded surface whose title sits in a rounded theme-colour band, like the screen headers.
 * Same slots as AlertDialog, so call sites only change the name.
 */
@Composable
fun AppDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        dismissButton = dismissButton,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.material3.LocalContentColor provides MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    androidx.compose.material3.ProvideTextStyle(
                        MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), title,
                    )
                }
            }
        },
        text = text,
    )
}
