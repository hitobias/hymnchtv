package org.cog.hymnchtv.ui.page

import android.graphics.Rect
import android.view.View
import androidx.recyclerview.widget.RecyclerView

/**
 * Spacing of the card layout (spec 5a): 16dp at both sides, 12dp between a card and the next heading. [lastInCard] tells
 * whether the item at a position ends its card; by default that is asked of the preference adapter.
 */
class PageCardDecoration(
    private val lastInCard: (RecyclerView, Int) -> Boolean = ::lastInPreferenceCard,
) : RecyclerView.ItemDecoration() {
    override fun getItemOffsets(outRect: Rect, view: View, parent: RecyclerView, state: RecyclerView.State) {
        val density = view.resources.displayMetrics.density
        val side = (SIDE_DP * density).toInt()
        outRect.left = side
        outRect.right = side
        val position = parent.getChildAdapterPosition(view)
        if (position == RecyclerView.NO_POSITION) return
        if (lastInCard(parent, position)) outRect.bottom = (GAP_DP * density).toInt()
    }

    private companion object {
        const val SIDE_DP = 16
        const val GAP_DP = 12

        fun lastInPreferenceCard(parent: RecyclerView, position: Int): Boolean {
            val adapter = parent.adapter as? PagePreferenceAdapter ?: return false
            return !adapter.isCategory(position) && adapter.isLastInCard(position)
        }
    }
}
