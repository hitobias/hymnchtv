package org.cog.hymnchtv.ui.home

/** The undo of a history delete: the table replaces a row with the same key, so a newer row must not be overwritten. */
object HistoryRestore {
    fun shouldRestore(existingTimeStamp: Long?, deletedTimeStamp: Long): Boolean =
        existingTimeStamp == null || existingTimeStamp <= deletedTimeStamp
}
