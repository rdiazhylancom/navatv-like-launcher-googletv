package com.halotv.home.home

import android.content.Context
import android.graphics.Rect
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

/**
 * Horizontal TV row: the focused tile glides to a fixed spot (30% in), like a launcher row,
 * and focus entering the row from above/below lands on the tile you last used.
 */
class PivotRow(context: Context) : RecyclerView(context) {
    private var lastFocusedPos = 0
    private val glide = android.view.animation.PathInterpolator(0.25f, 0.1f, 0.25f, 1f)

    init {
        layoutManager = object : LinearLayoutManager(context, HORIZONTAL, false) {
            override fun requestChildRectangleOnScreen(
                parent: RecyclerView, child: View, rect: Rect, immediate: Boolean, focusedChildVisible: Boolean,
            ): Boolean {
                val target = (parent.width * 0.30f).toInt()
                val dx = child.left - target
                if (dx != 0) parent.smoothScrollBy(dx, 0, glide, 300)
                return true
            }
        }
        itemAnimator = null
        setHasFixedSize(true)
        setItemViewCacheSize(24)
        clipChildren = false
        clipToPadding = false
        overScrollMode = OVER_SCROLL_NEVER
        isFocusable = false
        descendantFocusability = FOCUS_AFTER_DESCENDANTS
    }

    override fun requestChildFocus(child: View?, focused: View?) {
        super.requestChildFocus(child, focused)
        child?.let { lastFocusedPos = getChildAdapterPosition(it).coerceAtLeast(0) }
    }

    /** When focus comes from outside the row, offer only the last-used tile. */
    override fun addFocusables(views: ArrayList<View>, direction: Int, focusableMode: Int) {
        if (!hasFocus()) {
            val v = layoutManager?.findViewByPosition(lastFocusedPos)
            if (v != null && v.isFocusable) { views.add(v); return }
        }
        super.addFocusables(views, direction, focusableMode)
    }

    fun focusPosition(pos: Int) {
        lastFocusedPos = pos
        val v = layoutManager?.findViewByPosition(pos)
        if (v != null) v.requestFocus() else { scrollToPosition(pos); post { layoutManager?.findViewByPosition(pos)?.requestFocus() } }
    }

    fun lastPosition() = lastFocusedPos

    companion object {
        fun lp() = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    }
}
