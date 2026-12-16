package org.cog.hymnchtv.ui.home

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class HistoryRestoreTest {
    @Test fun restoresWhenTheKeyIsGone() {
        assertThat(HistoryRestore.shouldRestore(existingTimeStamp = null, deletedTimeStamp = 100L)).isTrue()
    }

    @Test fun keepsANewerRecordCreatedWhileTheSnackbarWasShowing() {
        assertThat(HistoryRestore.shouldRestore(existingTimeStamp = 200L, deletedTimeStamp = 100L)).isFalse()
    }

    @Test fun restoresOverAnOlderOrEqualRecord() {
        assertThat(HistoryRestore.shouldRestore(existingTimeStamp = 50L, deletedTimeStamp = 100L)).isTrue()
        assertThat(HistoryRestore.shouldRestore(existingTimeStamp = 100L, deletedTimeStamp = 100L)).isTrue()
    }
}
