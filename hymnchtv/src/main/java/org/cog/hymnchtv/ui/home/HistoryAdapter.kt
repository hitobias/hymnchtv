package org.cog.hymnchtv.ui.home

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import org.cog.hymnchtv.R
import org.cog.hymnchtv.hymn.HymnRef
import org.cog.hymnchtv.hymnhistory.HistoryRecord
import org.cog.hymnchtv.ui.page.PagePalette
import org.cog.hymnchtv.ui.picker.HymnLabels
import org.cog.hymnchtv.ui.row.HymnRow
import org.cog.hymnchtv.ui.row.HymnRowColors
import org.cog.hymnchtv.ui.row.RowCards
import java.util.TimeZone

/** One line of the history page: a day heading or a record. */
sealed interface HistoryItem {
    data class Header(val key: Long, val text: String) : HistoryItem

    data class Row(val record: HistoryRecord, val time: String, val spoken: String) : HistoryItem
}

/**
 * The history page: records grouped under day headings in cards, each a [HymnRow] with the lyrics page title. Tap opens; the
 * trailing ⋮ or a long press asks [onMenu] for the row's menu (add to a playlist, delete); a swipe deletes.
 */
class HistoryAdapter(
    private val onOpen: (HistoryRecord) -> Unit,
    private val onMenu: (HistoryRecord, View) -> Unit,
) : ListAdapter<HistoryItem, RecyclerView.ViewHolder>(DIFF) {
    /** The page colours and the full titles; set by the page, which then calls notifyDataSetChanged. */
    var palette: PagePalette? = null
    var titles: Map<HymnRef, String> = emptyMap()

    class RowHolder(view: View) : RecyclerView.ViewHolder(view) {
        val row = HymnRow(view)
    }

    class HeaderHolder(view: View) : RecyclerView.ViewHolder(view) {
        val text: TextView = view.findViewById(R.id.tv_history_header)
    }

    /** The record at [position], or null for a heading (headings cannot be swiped away). */
    fun recordAt(position: Int): HistoryRecord? = (getItem(position) as? HistoryItem.Row)?.record

    override fun getItemViewType(position: Int) = if (getItem(position) is HistoryItem.Header) TYPE_HEADER else TYPE_ROW

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == TYPE_HEADER) {
            HeaderHolder(inflater.inflate(R.layout.row_history_header, parent, false))
        } else {
            RowHolder(inflater.inflate(R.layout.row_hymn, parent, false))
        }
    }

    /** Whether the row at [position] closes its day's card (the next item is a heading or there is none). */
    fun isLastInCard(position: Int): Boolean =
        getItem(position) is HistoryItem.Row && (position == itemCount - 1 || getItem(position + 1) is HistoryItem.Header)

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val pal = palette ?: return
        when (val item = getItem(position)) {
            is HistoryItem.Header -> (holder as HeaderHolder).text.apply {
                text = item.text
                setTextColor(pal.category)
            }
            is HistoryItem.Row -> {
                holder as RowHolder
                val ctx = holder.itemView.context
                val ref = HistoryActions.refOf(item.record)
                val title = titles[ref]
                holder.row.bind(ref, title, item.time, HymnRowColors.from(pal))
                holder.row.setAction(R.drawable.ic_sym_more_vert, ctx.getString(R.string.c_lyrics_more)) { onMenu(item.record, it) }
                RowCards.paint(holder.itemView, pal, position == 0 || getItem(position - 1) is HistoryItem.Header, isLastInCard(position))
                holder.itemView.contentDescription =
                    ctx.getString(R.string.c_when_desc, HymnLabels.spoken(ctx, ref, title ?: item.record.hymnTitle), item.spoken)
                holder.itemView.setOnClickListener { onOpen(item.record) }
                holder.itemView.setOnLongClickListener { onMenu(item.record, holder.itemView.findViewById(R.id.row_action)); true }
            }
        }
    }

    companion object {
        private const val TYPE_HEADER = 0
        private const val TYPE_ROW = 1

        /** Newest-first [records] under one heading per calendar day. */
        fun group(ctx: android.content.Context, records: List<HistoryRecord>, now: Long, zone: TimeZone = TimeZone.getDefault()): List<HistoryItem> {
            val out = ArrayList<HistoryItem>()
            var lastDay: Long? = null
            for (r in records) {
                val day = HistoryTime.dayKey(r.timeStamp, zone)
                if (day != lastDay) {
                    out += HistoryItem.Header(day, HistoryTimeText.dayHeader(ctx, now, r.timeStamp))
                    lastDay = day
                }
                out += HistoryItem.Row(r, HistoryTimeText.clock(ctx, r.timeStamp), HistoryTimeText.spoken(ctx, r.timeStamp))
            }
            return out
        }

        private val DIFF = object : DiffUtil.ItemCallback<HistoryItem>() {
            override fun areItemsTheSame(a: HistoryItem, b: HistoryItem) = when {
                a is HistoryItem.Header && b is HistoryItem.Header -> a.key == b.key
                a is HistoryItem.Row && b is HistoryItem.Row -> a.record.hymnType == b.record.hymnType && a.record.hymnNo == b.record.hymnNo
                else -> false
            }

            override fun areContentsTheSame(a: HistoryItem, b: HistoryItem) = a == b ||
                (a is HistoryItem.Row && b is HistoryItem.Row && a.record.timeStamp == b.record.timeStamp && a.time == b.time && a.record.hymnTitle == b.record.hymnTitle)
        }
    }
}
