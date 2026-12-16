package org.cog.hymnchtv.ui.search

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class RecentSearchesTest {
    @Test fun newestFirstAndTrimmed() {
        val list = RecentSearches.add(RecentSearches.add(emptyList(), " 祂的計劃 "), "榮耀")
        assertThat(list).containsExactly("榮耀", "祂的計劃").inOrder()
    }

    @Test fun anExistingQueryMovesToTheFrontWithoutDuplicating() {
        val list = RecentSearches.add(listOf("a", "b", "c"), "c")
        assertThat(list).containsExactly("c", "a", "b").inOrder()
    }

    @Test fun keepsAtMostEight() {
        var list = emptyList<String>()
        for (i in 1..12) list = RecentSearches.add(list, "q$i")
        assertThat(list).hasSize(RecentSearches.MAX_ENTRIES)
        assertThat(list.first()).isEqualTo("q12")
        assertThat(list.last()).isEqualTo("q5")
    }

    @Test fun blankQueriesAreIgnored() {
        assertThat(RecentSearches.add(listOf("a"), "   ")).containsExactly("a")
    }

    @Test fun overlongQueriesAreCutAtFifty() {
        val list = RecentSearches.add(emptyList(), "x".repeat(80))
        assertThat(list.single()).hasLength(RecentSearches.MAX_LENGTH)
    }

    @Test fun lineBreaksInsideAQueryBecomeSpaces() {
        assertThat(RecentSearches.add(emptyList(), "a\nb").single()).isEqualTo("a b")
    }

    @Test fun encodeAndDecodeRoundTrip() {
        val list = listOf("祂的計劃", "a b", "c")
        assertThat(RecentSearches.decode(RecentSearches.encode(list))).isEqualTo(list)
    }

    @Test fun decodeToleratesNullBlanksAndTooManyLines() {
        assertThat(RecentSearches.decode(null)).isEmpty()
        assertThat(RecentSearches.decode("\n\n")).isEmpty()
        assertThat(RecentSearches.decode((1..20).joinToString("\n") { "q$it" })).hasSize(RecentSearches.MAX_ENTRIES)
    }

    @Test fun matchRangesAreCaseInsensitiveLiteral() {
        assertThat(SnippetMarks.ranges("Hello hello HELLO", "hello")).containsExactly(0..4, 6..10, 12..16).inOrder()
        assertThat(SnippetMarks.ranges("a.b", ".")).containsExactly(1..1)
    }

    @Test fun noMatchOrBlankQueryMarksNothing() {
        assertThat(SnippetMarks.ranges("abc", "x")).isEmpty()
        assertThat(SnippetMarks.ranges("abc", "  ")).isEmpty()
    }
}
