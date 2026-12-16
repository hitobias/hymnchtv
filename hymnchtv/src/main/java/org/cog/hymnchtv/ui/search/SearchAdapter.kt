package org.cog.hymnchtv.ui.search

import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.graphics.Typeface
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import org.cog.hymnchtv.R
import org.cog.hymnchtv.search.SearchResult
import org.cog.hymnchtv.ui.page.PagePalette
import org.cog.hymnchtv.ui.row.HymnRow
import org.cog.hymnchtv.ui.row.HymnRowColors
import org.cog.hymnchtv.ui.row.RowCards

/** One [HymnRow] per hit: full title, and the snippet (two lines) with the words that matched [query] in the accent colour. */
class SearchAdapter(private val onOpen: (SearchResult) -> Unit) : ListAdapter<SearchResult, SearchAdapter.Holder>(DIFF) {
    /** The page colours and the typed query; set by the page, which then calls notifyDataSetChanged. */
    var palette: PagePalette? = null
    var query: String = ""

    class Holder(view: View) : RecyclerView.ViewHolder(view) {
        val row = HymnRow(view).apply { setDetailLines(SNIPPET_LINES) }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(LayoutInflater.from(parent.context).inflate(R.layout.row_hymn, parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val result = getItem(position)
        val pal = palette ?: return
        holder.row.bind(result.ref, result.title, marked(result.snippet, pal), HymnRowColors.from(pal))
        RowCards.paint(holder.itemView, pal, position == 0, position == itemCount - 1)
        holder.itemView.setOnClickListener { onOpen(result) }
    }

    private fun marked(snippet: String, pal: PagePalette): CharSequence {
        val ranges = SnippetMarks.ranges(snippet, query)
        if (ranges.isEmpty()) return snippet
        return SpannableString(snippet).apply {
            for (r in ranges) {
                setSpan(ForegroundColorSpan(pal.category), r.first, r.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                setSpan(StyleSpan(Typeface.BOLD), r.first, r.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
    }

    private companion object {
        const val SNIPPET_LINES = 2

        val DIFF = object : DiffUtil.ItemCallback<SearchResult>() {
            override fun areItemsTheSame(a: SearchResult, b: SearchResult) = a.ref == b.ref

            override fun areContentsTheSame(a: SearchResult, b: SearchResult) = a == b
        }
    }
}
