package org.cog.hymnchtv.ui.row

import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.ImageButton
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.core.widget.ImageViewCompat
import org.cog.hymnchtv.R
import org.cog.hymnchtv.hymn.HymnRef
import org.cog.hymnchtv.hymn.HymnSource
import org.cog.hymnchtv.reading.background.Wcag
import org.cog.hymnchtv.ui.page.PagePalette
import org.cog.hymnchtv.ui.picker.HymnLabels
import org.cog.hymnchtv.ui.picker.KaiText

/** Colours of a [HymnRow], all opaque; derived from the page so every list of the app looks the same. */
data class HymnRowColors(val title: Int, val sub: Int, val tag: Int, val onTag: Int, val action: Int) {
    companion object {
        private const val TAG_TINT = 0.14f
        private const val MIN_TEXT_CONTRAST = 4.5

        /** The tag is the card washed with the accent; its text is the accent where that is readable, else the card's text. */
        fun from(palette: PagePalette): HymnRowColors {
            val tag = Wcag.blend(palette.card, palette.accent, TAG_TINT)
            val onTag = listOf(palette.accent, palette.onCard).firstOrNull { Wcag.contrast(it, tag) >= MIN_TEXT_CONTRAST }
                ?: listOf(BLACK, WHITE).maxBy { Wcag.contrast(it, tag) }
            return HymnRowColors(palette.onCard, palette.muted, tag, onTag, palette.muted)
        }

        private const val BLACK = 0xFF shl 24
        private const val WHITE = -1
    }
}

/** Binds `row_hymn.xml`, the one hymn row shared by home, search, history, favourites and playlists (1.7.0). */
class HymnRow(val root: View) {
    private val tag: View = root.findViewById(R.id.row_tag)
    private val book: TextView = root.findViewById(R.id.row_book)
    private val number: TextView = root.findViewById(R.id.row_no)
    private val title: TextView = root.findViewById(R.id.row_title)
    private val sub: TextView = root.findViewById(R.id.row_sub)
    private val action: ImageButton = root.findViewById(R.id.row_action)

    /** @param fullTitle the lyrics page title (AssetHymnTitles.lookupFull); null falls back to "book, number" */
    fun bind(ref: HymnRef, fullTitle: String?, detail: CharSequence?, colors: HymnRowColors) {
        val ctx = root.context
        book.text = HymnSource.ofBook(ref.book)?.let { HymnLabels.sourceName(ctx, it) }.orEmpty()
        number.text = HymnLabels.numberText(ctx, ref)
        title.text = fullTitle?.takeIf { it.isNotBlank() } ?: HymnLabels.headline(ctx, ref)
        KaiText.apply(title, KaiText.isTraditionalUi(ctx.resources.configuration.locales[0]), bold = true)
        sub.text = detail
        sub.visibility = if (detail.isNullOrBlank()) View.GONE else View.VISIBLE
        root.contentDescription = listOfNotNull(HymnLabels.spoken(ctx, ref, fullTitle), detail?.takeIf { it.isNotBlank() }).joinToString("，")
        paint(colors)
    }

    private fun paint(colors: HymnRowColors) {
        tag.background = GradientDrawable().apply {
            setColor(colors.tag)
            cornerRadius = root.resources.getDimension(R.dimen.shape_radius_small)
        }
        book.setTextColor(colors.onTag)
        number.setTextColor(colors.onTag)
        title.setTextColor(colors.title)
        sub.setTextColor(colors.sub)
        ImageViewCompat.setImageTintList(action, ColorStateList.valueOf(colors.action))
    }

    /** Lets the detail line run to [lines] lines (search snippets use two). */
    fun setDetailLines(lines: Int) {
        sub.maxLines = lines
    }

    /** The 48dp row of the home page, where every dp counts. */
    fun compact() {
        root.minimumHeight = (COMPACT_DP * root.resources.displayMetrics.density).toInt()
        tag.setPadding(tag.paddingLeft, 0, tag.paddingRight, 0)
        root.setPadding(root.paddingLeft, 0, root.paddingRight, 0)
    }

    /** Shows the trailing button; call after [bind]. The listener gets the button, to anchor a menu on. */
    fun setAction(@DrawableRes icon: Int, description: CharSequence, tint: Int? = null, onClick: (View) -> Unit) {
        action.setImageResource(icon)
        action.contentDescription = description
        if (tint != null) ImageViewCompat.setImageTintList(action, ColorStateList.valueOf(tint))
        action.visibility = View.VISIBLE
        action.setOnClickListener(onClick)
    }

    private companion object {
        const val COMPACT_DP = 48
    }
}
