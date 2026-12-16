package org.cog.hymnchtv.ui.home

import org.cog.hymnchtv.QuickTest
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.longClick
import androidx.test.espresso.action.ViewActions.scrollTo
import androidx.test.espresso.action.ViewActions.swipeLeft
import androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.cog.hymnchtv.R
import org.cog.hymnchtv.hymn.HymnRef
import org.cog.hymnchtv.hymnhistory.HistoryRecord
import org.cog.hymnchtv.notebook.model.HymnTypes
import org.cog.hymnchtv.persistance.DatabaseBackend
import org.cog.hymnchtv.ui.FragmentHost
import org.cog.hymnchtv.lyrics.LyricsScript
import org.cog.hymnchtv.ui.picker.HymnLabels
import org.cog.hymnchtv.ui.titles.AssetHymnTitles
import androidx.test.espresso.matcher.RootMatchers.isPlatformPopup
import androidx.test.espresso.matcher.ViewMatchers.hasDescendant
import androidx.test.espresso.matcher.ViewMatchers.hasSibling
import androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA
import org.cog.hymnchtv.ui.picker.PickerTestSupport
import org.cog.hymnchtv.ui.picker.PickerTestSupport.ctx
import org.hamcrest.CoreMatchers.allOf
import org.hamcrest.CoreMatchers.containsString
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The "recently opened" page and the recent chips on the home tab. */
@RunWith(AndroidJUnit4::class)
class HistoryFragmentTest {
    private companion object {
        /** The delete runs on the shared IO thread; on a loaded API 24 emulator 3 s was not always enough. */
        const val DELETE_TIMEOUT_MS = 10_000L
    }

    @Before fun setUp() = PickerTestSupport.prepare()

    @After fun tearDown() = PickerTestSupport.cleanUp()

    private fun records(n: Int) = (1..n).map { HistoryRecord(HymnTypes.DB, it, false, "標題$it", 1000L + it) }.toTypedArray()

    private fun openHistoryPage() {
        FragmentHost.eventually { onView(withId(R.id.btn_recent_more)).check(matches(withEffectiveVisibility(androidx.test.espresso.matcher.ViewMatchers.Visibility.VISIBLE))) }
        onView(withId(R.id.btn_recent_more)).perform(scrollTo(), click())
        onView(withId(R.id.history_list)).check(matches(isDisplayed()))
    }

    /** The number the home list shows for a main-book hymn; its title is the lyrics file's, whatever the record stored. */
    private fun numberOf(no: Int) = no.toString()

    private fun fullTitle(no: Int) = AssetHymnTitles.from(ctx, LyricsScript.hantVariant(ctx)).lookupFull(HymnTypes.DB, no)!!

    /** A title on the history page; the home page behind it lists the same hymns. */
    private fun onPage(no: Int) = allOf(withText(fullTitle(no)), isDescendantOfA(withId(R.id.history_list)))

    private fun rowMenu(no: Int) =
        onView(allOf(withId(R.id.row_action), hasSibling(hasDescendant(onPage(no))), isDisplayed()))

    @Test @QuickTest fun recentRowsShowAtMostFiveNewestFirst() {
        PickerTestSupport.resetHistory(*records(12))
        PickerTestSupport.launchOnTallPhone { scenario ->
            FragmentHost.eventually {
                scenario.onActivity { a ->
                    val chips = a.findViewById<android.widget.LinearLayout>(R.id.recent_chips)
                    // The page lists what fits (0 to 5); in the scrolling exception (small screens) all five show
                    val scroller = chips.rootView.findViewById<android.view.View>(R.id.home_content).parent as org.cog.hymnchtv.ui.home.HomeScrollView
                    assertThat(chips.childCount).isAtMost(5)
                    if (scroller.scrollingAllowed) assertThat(chips.childCount).isEqualTo(5)
                    assertThat(chips.childCount).isGreaterThan(0)
                    assertThat(chips.getChildAt(0).findViewById<TextView>(R.id.row_no).text.toString()).isEqualTo(numberOf(12))
                }
            }
        }
    }

    @Test @QuickTest fun emptyHistoryShowsTheEmptyStateAndKeepsTheAllHistoryEntry() {
        PickerTestSupport.resetHistory()
        PickerTestSupport.launchOnTallPhone { scenario ->
            FragmentHost.eventually {
                scenario.onActivity { a ->
                    assertThat(a.findViewById<View>(R.id.recentArea).visibility).isEqualTo(View.VISIBLE)
                    assertThat(a.findViewById<android.widget.LinearLayout>(R.id.recent_chips).childCount).isEqualTo(0)
                    assertThat(a.findViewById<View>(R.id.recent_empty).visibility).isEqualTo(View.VISIBLE)
                    assertThat(a.findViewById<TextView>(R.id.recent_empty_text).text.toString()).isEqualTo(a.getString(R.string.c_recent_empty))
                    assertThat(a.findViewById<View>(R.id.btn_recent_more).visibility).isEqualTo(View.VISIBLE)
                }
            }
        }
    }

    @Test fun emptyStateGoesAwayWhenAHymnIsInTheHistory() {
        PickerTestSupport.resetHistory(*records(1))
        PickerTestSupport.launch { scenario ->
            FragmentHost.eventually {
                scenario.onActivity { a -> assertThat(a.findViewById<View>(R.id.recent_empty).visibility).isEqualTo(View.GONE) }
            }
        }
    }

    @Test @QuickTest fun historyPageListsRecordsAndTheRowMenuDeletes() {
        PickerTestSupport.resetHistory(*records(2))
        PickerTestSupport.launch { scenario ->
            openHistoryPage()
            FragmentHost.eventually {
                scenario.onActivity { a -> assertThat((a.findViewById<RecyclerView>(R.id.history_list).adapter as HistoryAdapter).currentList.filterIsInstance<HistoryItem.Row>()).hasSize(2) }
            }
            FragmentHost.eventually { rowMenu(2).check(matches(isDisplayed())) }
            rowMenu(2).perform(click())
            onView(withText(R.string.delete)).inRoot(isPlatformPopup()).perform(click())
            FragmentHost.eventually(DELETE_TIMEOUT_MS) { assertThat(DatabaseBackend.getInstance(ctx).historyRecords).hasSize(1) }
        }
    }

    @Test fun undoPutsTheDeletedRecordBackWithItsOwnTime() {
        PickerTestSupport.resetHistory(*records(2))
        PickerTestSupport.launch {
            openHistoryPage()
            FragmentHost.eventually { rowMenu(2).check(matches(isDisplayed())) }
            rowMenu(2).perform(click())
            onView(withText(R.string.delete)).inRoot(isPlatformPopup()).perform(click())
            FragmentHost.eventually(DELETE_TIMEOUT_MS) { assertThat(DatabaseBackend.getInstance(ctx).historyRecords).hasSize(1) }
            onView(withText(R.string.fav_undo)).perform(click())
            FragmentHost.eventually(DELETE_TIMEOUT_MS) {
                assertThat(DatabaseBackend.getInstance(ctx).historyRecords.map { it.hymnNo to it.timeStamp }).containsExactly(1 to 1001L, 2 to 1002L)
            }
        }
    }

    @Test fun undoKeepsANewerRecordOfTheSameHymn() {
        val deleted = HistoryRecord(HymnTypes.DB, 2, false, "標題2", 1002L)
        PickerTestSupport.resetHistory(*records(2))
        val backend = DatabaseBackend.getInstance(ctx)
        backend.deleteHymnHistory(deleted)
        backend.storeHymnHistory(HistoryRecord(HymnTypes.DB, 2, false, "標題2", 9000L))
        var written: Boolean? = null
        org.cog.hymnchtv.ui.home.HistoryActions.restore(ctx, deleted) { written = it }
        FragmentHost.eventually(DELETE_TIMEOUT_MS) { assertThat(written).isEqualTo(false) }
        assertThat(backend.historyRecords.single { it.hymnNo == 2 }.timeStamp).isEqualTo(9000L)
    }

    @Test @QuickTest fun swipingARowDeletesIt() {
        PickerTestSupport.resetHistory(*records(2))
        PickerTestSupport.launch {
            openHistoryPage()
            FragmentHost.eventually { onView(onPage(2)).check(matches(isDisplayed())) }
            onView(onPage(2)).perform(swipeLeft())
            FragmentHost.eventually(DELETE_TIMEOUT_MS) { assertThat(DatabaseBackend.getInstance(ctx).historyRecords.map { r -> r.hymnNo }).containsExactly(1) }
        }
    }

    @Test fun longPressOnARowOpensTheSameMenuAsTheTrailingButton() {
        PickerTestSupport.resetHistory(*records(1))
        PickerTestSupport.launch {
            openHistoryPage()
            FragmentHost.eventually { onView(onPage(1)).check(matches(isDisplayed())) }
            onView(onPage(1)).perform(longClick())
            onView(withText(R.string.playlist_menu_add)).inRoot(isPlatformPopup()).check(matches(isDisplayed()))
            onView(withText(R.string.delete)).inRoot(isPlatformPopup()).check(matches(isDisplayed()))
            assertThat(DatabaseBackend.getInstance(ctx).historyRecords).hasSize(1)
        }
    }

    @Test fun chipLongPressRemovesTheRecordAfterConfirmation() {
        PickerTestSupport.resetHistory(*records(1))
        PickerTestSupport.launchOnTallPhone {
            val row = allOf(withId(R.id.row_no), withText(numberOf(1)))
            FragmentHost.eventually { onView(row).check(matches(withEffectiveVisibility(androidx.test.espresso.matcher.ViewMatchers.Visibility.VISIBLE))) }
            onView(row).perform(scrollTo(), longClick())
            onView(allOf(withText(R.string.delete), isAssignableFrom(Button::class.java))).inRoot(isDialog()).perform(click())
            FragmentHost.eventually { assertThat(DatabaseBackend.getInstance(ctx).historyRecords).isEmpty() }
        }
    }

    private fun at(daysAgo: Int, hour: Int, minute: Int): Long = java.util.Calendar.getInstance().apply {
        add(java.util.Calendar.DAY_OF_YEAR, -daysAgo)
        set(java.util.Calendar.HOUR_OF_DAY, hour); set(java.util.Calendar.MINUTE, minute); set(java.util.Calendar.SECOND, 0)
    }.timeInMillis

    private fun dated(no: Int, whenMillis: Long) = HistoryRecord(HymnTypes.DB, no, false, "標題$no", whenMillis)

    /** The newest row of the home list for a history of one record (how many rows fit depends on the screen). */
    private fun firstRowTimeAndDescription(record: HistoryRecord): Pair<String, String> {
        var out: Pair<String, String>? = null
        PickerTestSupport.resetHistory(record)
        PickerTestSupport.launchOnTallPhone { scenario ->
            FragmentHost.eventually {
                scenario.onActivity { a ->
                    val first = a.findViewById<android.widget.LinearLayout>(R.id.recent_chips).getChildAt(0)
                    assertThat(first).isNotNull()
                    out = first.findViewById<TextView>(R.id.row_sub).text.toString() to first.contentDescription.toString()
                }
            }
        }
        return out!!
    }

    @Test fun chipsShowTimeYesterdayWeekdayAndDate() {
        val now = System.currentTimeMillis()
        val today = java.util.Calendar.getInstance().apply { timeInMillis = now; set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 1) }.timeInMillis
        val (todayText, description) = firstRowTimeAndDescription(dated(1, today))
        assertThat(todayText).isEqualTo(org.cog.hymnchtv.ui.home.HistoryTimeText.clock(ctx, today))
        assertThat(description).contains(HymnLabels.headline(ctx, HymnRef(HymnTypes.DB, 1)).substringBefore(' '))
        assertThat(firstRowTimeAndDescription(dated(2, at(1, 12, 0))).first).isEqualTo(ctx.getString(R.string.c_date_yesterday))
        assertThat(firstRowTimeAndDescription(dated(3, at(3, 12, 0))).first).isEqualTo(
            android.text.format.DateUtils.formatDateTime(ctx, at(3, 12, 0), android.text.format.DateUtils.FORMAT_SHOW_WEEKDAY or android.text.format.DateUtils.FORMAT_ABBREV_WEEKDAY),
        )
        val older = firstRowTimeAndDescription(dated(4, at(30, 12, 0))).first
        assertThat(older).isNotEmpty()
        assertThat(older).doesNotContain(":")
    }

    @Test fun historyPageGroupsByDayWithHeadingsAndShowsTimes() {
        val todayTime = at(0, 0, 1)
        PickerTestSupport.resetHistory(dated(1, maxOf(todayTime, System.currentTimeMillis() - 1000)), dated(2, at(1, 12, 0)), dated(3, at(1, 9, 5)))
        PickerTestSupport.launch { scenario ->
            openHistoryPage()
            FragmentHost.eventually {
                scenario.onActivity { a ->
                    val items = (a.findViewById<RecyclerView>(R.id.history_list).adapter as HistoryAdapter).currentList
                    val headers = items.filterIsInstance<HistoryItem.Header>().map { it.text }
                    assertThat(headers).containsExactly(a.getString(R.string.c_date_today), a.getString(R.string.c_date_yesterday)).inOrder()
                    val rows = items.filterIsInstance<HistoryItem.Row>()
                    assertThat(rows.map { it.record.hymnNo }).containsExactly(1, 2, 3).inOrder()
                    assertThat(rows[1].time).isEqualTo(HistoryTimeText.clock(a, at(1, 12, 0)))
                }
            }
            onView(allOf(withId(R.id.tv_history_header), withText(R.string.c_date_yesterday))).check(matches(isDisplayed()))
        }
    }
}
