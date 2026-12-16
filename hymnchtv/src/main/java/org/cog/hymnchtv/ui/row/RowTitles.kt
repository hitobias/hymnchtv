package org.cog.hymnchtv.ui.row

import android.content.Context
import org.cog.hymnchtv.concurrent.AppExecutors
import org.cog.hymnchtv.hymn.HymnRef
import org.cog.hymnchtv.lyrics.LyricsScript
import org.cog.hymnchtv.ui.titles.AssetHymnTitles

/** Full hymn titles for list rows, read off the main thread (one small asset each). */
object RowTitles {
    /** [onDone] runs on the main thread with the lyrics page title of each ref; a hymn without lyrics is absent. */
    fun load(context: Context, refs: Collection<HymnRef>, onDone: (Map<HymnRef, String>) -> Unit) {
        val appContext = context.applicationContext
        val wanted = refs.toSet()
        AppExecutors.io("row-titles") {
            val titles = AssetHymnTitles.from(appContext, LyricsScript.hantVariant(appContext))
            val found = wanted.mapNotNull { ref -> titles.lookupFull(ref.book, ref.storedNo)?.let { ref to it } }.toMap()
            AppExecutors.MAIN.post { onDone(found) }
        }
    }
}
