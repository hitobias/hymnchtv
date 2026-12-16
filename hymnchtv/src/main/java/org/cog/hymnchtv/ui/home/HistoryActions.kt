package org.cog.hymnchtv.ui.home

import android.content.Context
import org.cog.hymnchtv.concurrent.AppExecutors
import org.cog.hymnchtv.hymn.HymnRef
import org.cog.hymnchtv.hymnhistory.HistoryRecord
import org.cog.hymnchtv.lyrics.LyricsScript
import org.cog.hymnchtv.persistance.DatabaseBackend

/** History reads and writes; the database is never touched on the main thread, results come back on it. */
object HistoryActions {
    /** [onResult] runs on the main thread with the newest-first records. */
    fun load(context: Context, onResult: (List<HistoryRecord>) -> Unit) {
        val appContext = context.applicationContext
        AppExecutors.io("history-load") {
            // Stored titles are Simplified; show them in the script the reader chose for lyrics
            val variant = LyricsScript.hantVariant(appContext)
            val records = DatabaseBackend.getInstance(appContext).historyRecords.map { it.inScript(variant) }
            AppExecutors.MAIN.post { onResult(records) }
        }
    }

    /** [onDone] runs on the main thread with whether a row was removed. */
    fun delete(context: Context, record: HistoryRecord, onDone: (Boolean) -> Unit) {
        val appContext = context.applicationContext
        AppExecutors.io("history-delete") {
            val deleted = DatabaseBackend.getInstance(appContext).deleteHymnHistory(record) == 1
            AppExecutors.MAIN.post { onDone(deleted) }
        }
    }

    /**
     * Puts a deleted [record] back with its original time. A row for the same hymn that was opened meanwhile is newer and
     * stays ([HistoryRestore]); [onDone] runs on the main thread with whether the record was written.
     */
    fun restore(context: Context, record: HistoryRecord, onDone: (Boolean) -> Unit) {
        val appContext = context.applicationContext
        AppExecutors.io("history-restore") {
            val backend = DatabaseBackend.getInstance(appContext)
            val existing = backend.historyRecords.firstOrNull {
                it.hymnType == record.hymnType && it.hymnNo == record.hymnNo && it.isFu == record.isFu
            }
            val write = HistoryRestore.shouldRestore(existing?.timeStamp, record.timeStamp)
            // An empty title makes the record read the stored (Simplified) title again; the display copy may be Traditional
            if (write) backend.storeHymnHistory(HistoryRecord(record.hymnType, record.hymnNo, record.isFu, "", record.timeStamp))
            AppExecutors.MAIN.post { onDone(write) }
        }
    }

    /** The record as a [HymnRef]: the media layer stores isFu = 0 for the youth appendix, [HymnRef] derives it from the number. */
    fun refOf(record: HistoryRecord): HymnRef = HymnRef(record.hymnType, record.hymnNo)
}
