package org.cog.hymnchtv.ui.row

import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import org.cog.hymnchtv.R
import org.cog.hymnchtv.ui.page.PagePalette

/** The card look of a list of rows (1.7.0): the first row carries the top corners, the last the bottom ones, a hairline between. */
object RowCards {
    private const val RIPPLE_ALPHA = 0x1F
    private const val DIVIDER_INSET_DP = 12

    /** Paints [row] as one row of a card; [first] and [last] say where it sits among its neighbours. */
    fun paint(row: View, palette: PagePalette, first: Boolean, last: Boolean) {
        val res = row.resources
        val radius = res.getDimension(R.dimen.shape_radius_medium)
        val top = if (first) radius else 0f
        val bottom = if (last) radius else 0f
        val radii = floatArrayOf(top, top, top, top, bottom, bottom, bottom, bottom)
        fun shape(color: Int) = GradientDrawable().apply {
            setColor(color)
            cornerRadii = radii
        }
        val body = LayerDrawable(arrayOf(shape(palette.card), GradientDrawable().apply { setColor(palette.divider) })).apply {
            val inset = (DIVIDER_INSET_DP * res.displayMetrics.density).toInt()
            setLayerGravity(1, Gravity.BOTTOM)
            setLayerHeight(1, if (last) 0 else 1)
            setLayerInsetLeft(1, inset)
            setLayerInsetRight(1, inset)
        }
        val ripple = ColorStateList.valueOf((palette.onCard and 0xFFFFFF) or (RIPPLE_ALPHA shl 24))
        row.background = RippleDrawable(ripple, body, shape(palette.card))
    }
}
