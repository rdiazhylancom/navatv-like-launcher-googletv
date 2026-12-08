package com.halotv.home.ui

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import kotlin.math.abs

/**
 * Focus scrolling tuned for a remote: a short eased glide (no spring wobble) that brings the
 * focused item fully into view with a margin, so the next item peeks in.
 */
@OptIn(ExperimentalFoundationApi::class)
object TvScrollSpec : BringIntoViewSpec {
    @Suppress("OVERRIDE_DEPRECATION")
    override val scrollAnimationSpec: AnimationSpec<Float> = tween(240, easing = FastOutSlowInEasing)

    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        val margin = minOf(containerSize * 0.12f, 160f)
        val lead = offset - margin
        val trail = offset + size + margin - containerSize
        return when {
            offset >= margin && offset + size <= containerSize - margin -> 0f
            size + 2 * margin > containerSize -> offset - margin
            abs(lead) < abs(trail) && lead < 0 -> lead
            trail > 0 -> trail
            else -> lead.coerceAtMost(0f)
        }
    }
}

/**
 * Row behaviour like a TV launcher: once you move past the first few tiles, the row glides so the
 * focused tile stays at a fixed spot, giving one continuous, evenly paced motion per press.
 */
@OptIn(ExperimentalFoundationApi::class)
object RowPivotSpec : BringIntoViewSpec {
    @Suppress("OVERRIDE_DEPRECATION")
    override val scrollAnimationSpec: AnimationSpec<Float> = tween(320, easing = FastOutSlowInEasing)

    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float =
        offset - containerSize * 0.30f
}
