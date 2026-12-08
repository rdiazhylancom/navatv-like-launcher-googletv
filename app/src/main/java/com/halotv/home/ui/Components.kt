package com.halotv.home.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import com.halotv.home.data.TvApp

val Bouncy = spring<Float>(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow)


@Composable
fun Modifier.glassSurface(shape: Shape, strong: Boolean = false): Modifier {
    val c = LocalHalo.current
    return this
        .clip(shape)
        .background(if (strong) c.glassStrong else c.glass, shape)
        .border(1.dp, c.glassBorder, shape)
}

/** A focusable wrapper that reports focus and handles OK/Enter as click. */
@Composable
fun rememberFocusSource(): MutableInteractionSource = remember { MutableInteractionSource() }

@Composable
fun AppTile(
    app: TvApp,
    size: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onFocused: () -> Unit = {},
    showLabel: Boolean = true,
    checked: Boolean = false,
) {
    val c = LocalHalo.current
    val src = rememberFocusSource()
    val focused by src.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (focused) 1.12f else 1f, Bouncy, label = "scale")
    val ring by animateDpAsState(if (focused) 3.dp else 0.dp, label = "ring")
    val shape = RoundedCornerShape(size * 0.24f)
    Column(
        modifier
            .onFocusChanged { if (it.isFocused) onFocused() }
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .size(size + 10.dp)
                .border(ring, c.accent.copy(alpha = if (focused) 0.95f else 0f), RoundedCornerShape(size * 0.3f))
                .padding(5.dp),
        ) {
            Image(
                app.icon, app.label,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(size)
                    .shadow(if (focused) 22.dp else 6.dp, shape, ambientColor = if (focused) c.accent else Color.Black, spotColor = if (focused) c.accent else Color.Black)
                    .clip(shape),
            )
            if (checked) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(3.dp).size(16.dp)
                        .background(Color.White, CircleShape).border(1.dp, Color(0x22000000), CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.Check, null, tint = Ink, modifier = Modifier.size(11.dp)) }
            }
        }
        if (showLabel) {
            Spacer(Modifier.height(if (focused) 9.dp else 5.dp))
            Text(
                app.label, color = c.text, fontSize = 11.sp, maxLines = 1,
                fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Medium,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.width(size + 16.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    primary: Boolean = false,
    selected: Boolean = false,
    compact: Boolean = false,
) {
    val c = LocalHalo.current
    val src = rememberFocusSource()
    val focused by src.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (focused) 1.06f else 1f, Bouncy, label = "pill")
    val bg by animateColorAsState(
        when {
            focused -> c.accent
            primary -> c.primaryBtn
            selected -> c.chip
            compact -> Color.Transparent
            else -> c.glass
        }, label = "pillbg",
    )
    val fg = when {
        focused -> Color.White
        primary -> c.primaryBtnText
        else -> c.text
    }
    val shape = RoundedCornerShape(50)
    Row(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(if (focused) 14.dp else 0.dp, shape, ambientColor = c.accent, spotColor = c.accent)
            .clip(shape)
            .background(bg, shape)
            .then(if (!primary && !compact && !focused) Modifier.border(1.dp, c.glassBorder, shape) else Modifier)
            .clickable(interactionSource = src, indication = null, onClick = onClick)
            .padding(horizontal = if (compact) 12.dp else 16.dp, vertical = if (compact) 6.dp else 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(if (compact) 12.dp else 13.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, color = fg, fontSize = if (compact) 11.sp else 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun SectionLabel(title: String, meta: String, modifier: Modifier = Modifier) {
    val c = LocalHalo.current
    Row(modifier, verticalAlignment = Alignment.Bottom) {
        Text(title, color = c.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.width(7.dp))
        Text(meta, color = c.faintText, fontSize = 10.sp, modifier = Modifier.padding(bottom = 2.dp))
    }
}

@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier) {
    val c = LocalHalo.current
    Text(text.uppercase(), color = c.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp, modifier = modifier)
}
