package com.halotv.home.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val letters = listOf(
    "1234567890".map { it.toString() },
    "qwertyuiop".map { it.toString() },
    listOf("a", "s", "d", "f", "g", "h", "j", "k", "l", "@"),
    listOf("z", "x", "c", "v", "b", "n", "m", "-", "_", "."),
)
private val symbols = listOf(
    "1234567890".map { it.toString() },
    listOf("!", "?", "#", "$", "%", "&", "*", "(", ")", "/"),
    listOf(":", ";", "'", "\"", "+", "=", "[", "]", "{", "}"),
    listOf("<", ">", ",", "~", "^", "|", "\\", "`", ".com", "://"),
)

@Composable
fun OnScreenKeyboard(
    onKey: (String) -> Unit,
    onBackspace: () -> Unit,
    onDone: () -> Unit,
    firstKey: FocusRequester,
    modifier: Modifier = Modifier,
) {
    var shift by remember { mutableStateOf(false) }
    var sym by remember { mutableStateOf(false) }
    val rows = if (sym) symbols else letters
    Column(
        modifier.glassSurface(RoundedCornerShape(18.dp), strong = true).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        rows.forEachIndexed { ri, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                row.forEachIndexed { ki, k ->
                    val label = if (shift && !sym) k.uppercase() else k
                    Key(label, { onKey(label); if (shift) shift = false },
                        if (ri == 1 && ki == 0) Modifier.focusRequester(firstKey) else Modifier)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Key("", { shift = !shift }, weight = 1.3f, icon = Icons.Outlined.ArrowUpward, active = shift)
            Key(if (sym) "abc" else "#+=", { sym = !sym }, weight = 1.3f)
            Key("Space", { onKey(" ") }, weight = 2.2f)
            Key("", onBackspace, weight = 1.3f, icon = Icons.AutoMirrored.Outlined.Backspace)
            Key("Done", onDone, weight = 1.9f, dark = true)
        }
    }
}

@Composable
private fun RowScope.Key(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    weight: Float = 1f,
    icon: ImageVector? = null,
    dark: Boolean = false,
    active: Boolean = false,
) {
    val c = LocalHalo.current
    val src = rememberFocusSource()
    val focused by src.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (focused) 1.08f else 1f, Bouncy, label = "key")
    val bg by animateColorAsState(
        when {
            focused -> c.accent
            dark -> if (c.dark) Color.White else Ink
            active -> c.accentSoft
            else -> if (c.dark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.9f)
        }, label = "keybg",
    )
    val fg = when {
        focused -> Color.White
        dark -> if (c.dark) Ink else Color.White
        else -> c.text
    }
    val shape = RoundedCornerShape(9.dp)
    Box(
        modifier
            .weight(weight)
            .height(30.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(if (focused) 12.dp else 1.dp, shape, ambientColor = c.accent, spotColor = c.accent)
            .background(bg, shape)
            .then(if (focused) Modifier.border(2.dp, Color.White.copy(alpha = 0.85f), shape) else Modifier)
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) Icon(icon, null, tint = fg, modifier = Modifier.padding(7.dp))
        else Text(label, color = fg, fontSize = 13.sp, fontWeight = if (dark) FontWeight.Bold else FontWeight.Medium)
    }
}
