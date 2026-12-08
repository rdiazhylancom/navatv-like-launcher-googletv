package com.halotv.home.data

import android.content.Intent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap

@androidx.compose.runtime.Immutable
data class TvApp(
    val pkg: String,
    val label: String,
    val icon: ImageBitmap,
    val color: Color,
    val category: String,
    val description: String,
    val rank: Int,
    val launchIntent: Intent,
)
