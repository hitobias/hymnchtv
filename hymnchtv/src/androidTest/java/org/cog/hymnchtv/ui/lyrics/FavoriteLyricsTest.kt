package org.cog.hymnchtv.ui.lyrics

import org.cog.hymnchtv.QuickTest
import android.view.View
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.viewpager2.widget.ViewPager2
import com.google.common.truth.Truth.assertThat
import org.cog.hymnchtv.ContentHandler
import org.cog.hymnchtv.MainActivity
import org.cog.hymnchtv.R
import org.cog.hymnchtv.notebook.FavoriteTestSupport
import org.cog.hymnchtv.notebook.model.HymnKey
import org.cog.hymnchtv.notebook.model.HymnTypes
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Favourites on the lyrics page: the heart on the top bar, paging, relaunch. */
@RunWith(AndroidJUnit4::class)
class FavoriteLyricsTest : LyricsTestBase() {
    private val db5 = HymnKey.of(HymnTypes.DB, 5)

    @Before
    fun resetFavorites() {
        FavoriteTestSupport.reset()
    }

    /** The heart is filled while the hymn is a favourite: its name then offers to remove it. */
    private fun marked(a: ContentHandler) =
        page(a)!!.findViewById<View>(R.id.btn_favorite).contentDescription == a.getString(R.string.fav_remove)

    private fun tapHeart(s: ActivityScenario<ContentHandler>) {
        s.await("heart enabled") { page(it)!!.findViewById<View>(R.id.btn_favorite).isEnabled }
        s.revealChrome()
        onView(withId(R.id.btn_favorite)).perform(click())
    }

    @Test
    @QuickTest
    fun heartFillsAndTheNameFlips() {
        launch(MainActivity.HYMN_DB, 5).use { s ->
            s.await("heart enabled") { page(it)!!.findViewById<View>(R.id.btn_favorite).isEnabled }
            assertThat(s.read { marked(it) }).isFalse()
            tapHeart(s)
            s.await("heart filled") { marked(it) }
            assertThat(FavoriteTestSupport.isFavorite(db5)).isTrue()
            tapHeart(s)
            s.await("heart empty") { !marked(it) }
            assertThat(FavoriteTestSupport.isFavorite(db5)).isFalse()
        }
    }

    @Test
    @QuickTest
    fun pagingToAnotherHymnEmptiesTheHeartAndBackFillsIt() {
        FavoriteTestSupport.add(db5)
        launch(MainActivity.HYMN_DB, 5).use { s ->
            s.await("heart filled") { marked(it) }
            val start = s.item()
            s.onActivity { it.findViewById<ViewPager2>(R.id.viewPager).setCurrentItem(start + 1, false) }
            s.await("on the next hymn") { it.findViewById<ViewPager2>(R.id.viewPager).currentItem == start + 1 }
            s.awaitPage()
            s.await("heart empty on hymn 6") { !marked(it) && page(it)!!.findViewById<View>(R.id.btn_favorite).isEnabled }
            s.onActivity { it.findViewById<ViewPager2>(R.id.viewPager).setCurrentItem(start, false) }
            s.await("back on hymn 5") { it.findViewById<ViewPager2>(R.id.viewPager).currentItem == start }
            s.awaitPage()
            s.await("heart filled again") { marked(it) }
        }
    }

    @Test
    fun aFavouriteWithoutKeyOrNotesLeavesTheInfoRowHidden() {
        FavoriteTestSupport.add(HymnKey.of(HymnTypes.XB, 1))
        launch(MainActivity.HYMN_XB, 1).use { s ->
            s.await("heart filled") { marked(it) }
            assertThat(s.pageView(R.id.lyrics_info_row).visibility).isEqualTo(View.GONE)
        }
    }

    @Test
    fun favouriteSurvivesActivityRelaunch() {
        launch(MainActivity.HYMN_DB, 5).use { s ->
            tapHeart(s)
            s.await("marked") { marked(it) }
        }
        launch(MainActivity.HYMN_DB, 5).use { s ->
            s.await("heart after relaunch") { marked(it) }
        }
    }
}
