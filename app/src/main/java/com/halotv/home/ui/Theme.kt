package com.halotv.home.ui

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class HaloColors(
    val dark: Boolean,
    val text: Color,
    val subText: Color,
    val faintText: Color,
    val glass: Color,
    val glassStrong: Color,
    val glassBorder: Color,
    val chip: Color,
    val accent: Color,
    val accentSoft: Color,
    val primaryBtn: Color,
    val primaryBtnText: Color,
    val base: Color,
)

val Accent = Color(0xFF5B5EE6)
val AccentDark = Color(0xFF7471FF)
val Ink = Color(0xFF14151E)

val LightHalo = HaloColors(
    dark = false,
    text = Ink,
    subText = Color(0xFF5D5F70),
    faintText = Color(0xFF8C8EA0),
    glass = Color.White.copy(alpha = 0.48f),
    glassStrong = Color.White.copy(alpha = 0.78f),
    glassBorder = Color.White.copy(alpha = 0.75f),
    chip = Color.White.copy(alpha = 0.92f),
    accent = Accent,
    accentSoft = Color(0xFFE5E6FF),
    primaryBtn = Color(0xFF181922),
    primaryBtnText = Color.White,
    base = Color(0xFFEFEDFA),
)

val DarkHalo = HaloColors(
    dark = true,
    text = Color.White,
    subText = Color(0xFFB8B8BC),
    faintText = Color(0xFF8A8A90),
    glass = Color.White.copy(alpha = 0.08f),
    glassStrong = Color(0xFF1E1E21).copy(alpha = 0.92f),
    glassBorder = Color.White.copy(alpha = 0.14f),
    chip = Color.White.copy(alpha = 0.16f),
    accent = AccentDark,
    accentSoft = Color(0xFF2C2C30),
    primaryBtn = Color.White,
    primaryBtnText = Ink,
    base = Color(0xFF000000),
)

val LocalHalo = staticCompositionLocalOf { LightHalo }

/** Gradient pairs for Live TV cards, echoing the pastel channel tiles. */
val ChannelGradients = listOf(
    Color(0xFF8FC6E8) to Color(0xFFC9E4F4),
    Color(0xFFE79BB8) to Color(0xFFF5CDDB),
    Color(0xFF7FB8C9) to Color(0xFFBFDDE6),
    Color(0xFFE9A27C) to Color(0xFFF6D2BC),
    Color(0xFF8C86E0) to Color(0xFFC9C5F4),
    Color(0xFFE2A090) to Color(0xFFF2CEC4),
    Color(0xFF86C9A8) to Color(0xFFC6E8D7),
    Color(0xFFD7A6E6) to Color(0xFFEBD3F3),
)
