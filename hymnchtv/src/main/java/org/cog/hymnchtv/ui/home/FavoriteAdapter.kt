package org.cog.hymnchtv.ui.home

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import org.cog.hymnchtv.R
import org.cog.hymnchtv.ui.page.PagePalette
import org.cog.hymnchtv.ui.picker.HymnLabels
import org.cog.hymnchtv.ui.row.HymnRow
import org.cog.hymnchtv.ui.row.HymnRowColors
import org.cog.hymnchtv.ui.row.RowCards

/** The favourites tab: tap a row to open it, the trailing filled heart removes it. No long press and no swipe, by design. */
class FavoriteAdapter(
    private val onOpen: (FavoriteRow) -> Unit,
    private val onUnfavorite: (FavoriteRow) -> Unit,
) : ListAdapter<FavoriteRow, FavoriteAdapter.Holder>(DIFF) {
    /** The page colours; set by the page, which then calls notifyDataSetChanged. */
    var palette: PagePalette? = null

    class Holder(view: View) : RecyclerView.ViewHolder(view) {
        val row = HymnRow(view)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(LayoutInflater.from(parent.context).inflate(R.layout.row_hymn, parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val row = getItem(position)
        val pal = palette ?: return
        val ctx = holder.itemView.context
        val dateText = HistoryTimeText.short(ctx, System.currentTimeMillis(), row.dateMillis)
        holder.row.bind(row.ref, row.title, dateText, HymnRowColors.from(pal))
        holder.row.setAction(R.drawable.ic_sym_favorite, ctx.getString(R.string.fav_remove), pal.accent) { onUnfavorite(row) }
        RowCards.paint(holder.itemView, pal, position == 0, position == itemCount - 1)
        holder.itemView.contentDescription = ctx.getString(R.string.c_when_desc, HymnLabels.spoken(ctx, row.ref, row.title), dateText)
        holder.itemView.setOnClickListener { onOpen(row) }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<FavoriteRow>() {
            override fun areItemsTheSame(a: FavoriteRow, b: FavoriteRow) = a.key == b.key

            override fun areContentsTheSame(a: FavoriteRow, b: FavoriteRow) = a == b
        }
    }
}
