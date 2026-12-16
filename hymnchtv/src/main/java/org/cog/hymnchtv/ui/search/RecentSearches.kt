package org.cog.hymnchtv.ui.search

import android.content.SharedPreferences

/** The words the reader searched for, newest first (spec 1.7.0 A2). Pure list rules, plus the one preference they live in. */
object RecentSearches {
    const val MAX_ENTRIES = 8
    const val MAX_LENGTH = 50
    const val PREF_KEY = "recent_searches"

    private const val SEPARATOR = "\n"

    /** [query] trimmed, cut and put first; an equal earlier entry moves instead of repeating. Blank queries change nothing. */
    fun add(list: List<String>, query: String): List<String> {
        val clean = query.replace(Regex("\\s+"), " ").trim().take(MAX_LENGTH).trim()
        if (clean.isEmpty()) return list
        return (listOf(clean) + list.filter { it != clean }).take(MAX_ENTRIES)
    }

    fun encode(list: List<String>): String = list.joinToString(SEPARATOR)

    fun decode(stored: String?): List<String> =
        stored.orEmpty().split(SEPARATOR).filter { it.isNotBlank() }.take(MAX_ENTRIES)

    fun load(prefs: SharedPreferences): List<String> = decode(runCatching { prefs.getString(PREF_KEY, null) }.getOrNull())

    fun save(prefs: SharedPreferences, list: List<String>) {
        prefs.edit().putString(PREF_KEY, encode(list)).apply()
    }
}

/** Where a query appears in a snippet, for the accent colour: a literal, case-insensitive match (no Traditional/Simplified folding). */
object SnippetMarks {
    fun ranges(text: String, query: String): List<IntRange> {
        val needle = query.trim()
        if (needle.isEmpty()) return emptyList()
        val out = ArrayList<IntRange>()
        var from = 0
        while (true) {
            val at = text.indexOf(needle, from, ignoreCase = true)
            if (at < 0) return out
            out += at until at + needle.length
            from = at + needle.length
        }
    }
}
