package com.alinawaz.pixeldoc.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Bracketed monospace button: [ LABEL ] */
@Composable
fun BracketButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    enabled: Boolean = true
) {
    val retro = LocalRetro.current
    val scheme = MaterialTheme.colorScheme
    val bg = when {
        active -> retro.accentFill
        else -> scheme.surface
    }
    val fg = when {
        !enabled -> scheme.onSurfaceVariant
        active -> retro.onAccentFill
        else -> scheme.onSurface
    }
    val borderColor = if (active) retro.borderActive else retro.border
    Box(
        modifier = modifier
            .border(1.dp, borderColor, RoundedCornerShape(4.dp))
            .background(bg, RoundedCornerShape(4.dp))
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "[ $label ]",
            color = fg,
            fontFamily = JetBrainsMono,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp
        )
    }
}

/** Sharp card with stepped offset border (depth without shadows). */
@Composable
fun SteppedCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    content: @Composable () -> Unit
) {
    val retro = LocalRetro.current
    val scheme = MaterialTheme.colorScheme
    Box(modifier = modifier.padding(end = 4.dp, bottom = 4.dp)) {
        Box(
            Modifier
                .matchParentSize()
                .offset(x = 4.dp, y = 4.dp)
                .background(retro.offsetShadow, RectangleShape)
        )
        Box(
            Modifier
                .background(scheme.surface, RectangleShape)
                .border(
                    1.dp,
                    if (highlighted) retro.borderActive else retro.border,
                    RectangleShape
                )
        ) { content() }
    }
}

/** Classic window title bar with right-aligned [X] close box. */
@Composable
fun WindowTitleBar(
    title: String,
    onClose: (() -> Unit)? = null,
    alertStyle: Boolean = false
) {
    val retro = LocalRetro.current
    val scheme = MaterialTheme.colorScheme
    val bg = if (alertStyle) retro.alert else scheme.surface
    val fg = if (alertStyle) InkDark else scheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bg)
            .border(1.dp, if (alertStyle) InkDark else retro.border)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title.uppercase(),
            color = fg,
            fontFamily = Vt323,
            fontSize = 20.sp,
            modifier = Modifier.weight(1f)
        )
        if (onClose != null) {
            Text(
                text = "[X]",
                color = fg,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                modifier = Modifier
                    .border(1.dp, fg)
                    .clickable { onClose() }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

/** Retro system-alert box used for the privacy badge. */
@Composable
fun SystemAlertBox(title: String, body: String, onClose: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    SteppedCard(highlighted = true) {
        Column {
            WindowTitleBar(title = title, onClose = onClose, alertStyle = true)
            Text(
                text = body,
                color = scheme.onSurface,
                fontFamily = JetBrainsMono,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}

/** Dotted / tick-ruler edge framing for empty states and headers. */
@Composable
fun TickRuler(modifier: Modifier = Modifier, vertical: Boolean = false) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(modifier = modifier) {
        val step = 16.dp.toPx()
        if (vertical) {
            var y = 0f
            var i = 0
            while (y < size.height) {
                val len = if (i % 4 == 0) size.width else size.width * 0.5f
                drawLine(color, Offset(0f, y), Offset(len, y), strokeWidth = 1.dp.toPx())
                y += step
                i++
            }
        } else {
            var x = 0f
            var i = 0
            while (x < size.width) {
                val len = if (i % 4 == 0) size.height else size.height * 0.5f
                drawLine(color, Offset(x, 0f), Offset(x, len), strokeWidth = 1.dp.toPx())
                x += step
                i++
            }
        }
    }
}

/** Browser-style document tab: [ name x ] */
@Composable
fun DocTab(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    onClose: () -> Unit
) {
    val retro = LocalRetro.current
    val scheme = MaterialTheme.colorScheme
    val bg = if (active) retro.accentFill else scheme.surface
    val fg = if (active) retro.onAccentFill else scheme.onSurface
    Row(
        modifier = Modifier
            .border(1.dp, if (active) retro.borderActive else retro.border)
            .background(bg)
            .clickable { onClick() }
            .padding(start = 8.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "[ ${label.take(18)}",
            color = fg,
            fontFamily = JetBrainsMono,
            fontSize = 12.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = "x ]",
            color = fg,
            fontFamily = JetBrainsMono,
            fontSize = 12.sp,
            modifier = Modifier
                .clickable { onClose() }
                .padding(horizontal = 4.dp)
        )
    }
    Spacer(Modifier.width(4.dp))
}

@Composable
fun RetroDivider() {
    val retro = LocalRetro.current
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(retro.border)
    )
}
