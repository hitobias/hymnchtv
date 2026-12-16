package org.cog.hymnchtv.ui.search

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.button.MaterialButton
import org.cog.hymnchtv.MainActivity
import org.cog.hymnchtv.R
import org.cog.hymnchtv.hymn.HymnSource
import org.cog.hymnchtv.search.SearchPage
import org.cog.hymnchtv.search.SearchResult
import org.cog.hymnchtv.search.SearchScope
import org.cog.hymnchtv.hymn.HymnRef
import org.cog.hymnchtv.ui.home.HistoryActions
import org.cog.hymnchtv.ui.page.PageCardDecoration
import org.cog.hymnchtv.ui.page.PagePalette
import org.cog.hymnchtv.ui.picker.HymnLabels
import org.cog.hymnchtv.ui.row.HymnRow
import org.cog.hymnchtv.ui.row.HymnRowColors
import org.cog.hymnchtv.ui.row.RowCards
import org.cog.hymnchtv.ui.row.RowTitles

/**
 * Full-screen search over titles and lyrics, shown over the tabs. The result is kept by [SearchViewModel]. It brings its
 * own top row (back arrow and input), so the host hides its toolbar; embedded in another page (the jump panel) that page
 * owns the system-bar insets and the back arrow only closes this page.
 */
class SearchFragment : Fragment(R.layout.fragment_search) {
    private val vm: SearchViewModel by viewModels()
    private val handler = Handler(Looper.getMainLooper())
    private var views: Views? = null
    private lateinit var adapter: SearchAdapter
    private var palette: PagePalette? = null
    private var opened: List<HymnRef> = emptyList()
    private var openedTitles: Map<HymnRef, String> = emptyMap()
    private var words: List<String> = emptyList()

    private class Views(val root: View) {
        val back: ImageButton = root.findViewById(R.id.search_back)
        val field: View = root.findViewById(R.id.search_field)
        val clear: ImageButton = root.findViewById(R.id.search_clear)
        val input: EditText = root.findViewById(R.id.search_input)
        val recent: View = root.findViewById(R.id.search_recent)
        val words: ChipGroup = root.findViewById(R.id.search_words)
        val wordsHeader: View = root.findViewById(R.id.search_words_header)
        val wordsClear: MaterialButton = root.findViewById(R.id.search_words_clear)
        val openedTitle: View = root.findViewById(R.id.search_opened_title)
        val opened: LinearLayout = root.findViewById(R.id.search_opened)
        val scope: ChipGroup = root.findViewById(R.id.search_scope)
        val current: Chip = root.findViewById(R.id.scope_current)
        val all: Chip = root.findViewById(R.id.scope_all)
        val status: TextView = root.findViewById(R.id.tv_search_status)
        val progress: ProgressBar = root.findViewById(R.id.search_progress)
        val results: RecyclerView = root.findViewById(R.id.search_results)
        val empty: View = root.findViewById(R.id.search_empty)
    }

    private val prefs: SharedPreferences
        get() = requireContext().getSharedPreferences(MainActivity.PREF_SETTINGS, Context.MODE_PRIVATE)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        vm.init(arguments?.getString(ARG_BOOK))
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val v = Views(view)
        views = v
        adapter = SearchAdapter(::open)
        v.results.layoutManager = LinearLayoutManager(requireContext())
        v.results.adapter = adapter
        v.results.addItemDecoration(PageCardDecoration())
        words = RecentSearches.load(prefs)
        installInsets(v)
        v.back.setOnClickListener { goBack() }
        v.clear.setOnClickListener { v.input.setText("") }
        v.wordsClear.setOnClickListener { setWords(emptyList()) }
        loadOpened()

        bindScope(v)
        paint(v)
        v.input.setText(vm.query)
        v.clear.visibility = if (vm.query.isEmpty()) View.GONE else View.VISIBLE
        v.input.doAfterTextChanged { text ->
            handler.removeCallbacksAndMessages(null)
            val typed = text?.toString().orEmpty()
            v.clear.visibility = if (typed.isEmpty()) View.GONE else View.VISIBLE
            if (typed != vm.query) handler.postDelayed({ startSearch(typed) }, DEBOUNCE_MS)
        }
        v.input.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                handler.removeCallbacksAndMessages(null)
                val typed = v.input.text?.toString().orEmpty()
                remember(typed)
                startSearch(typed)
                true
            } else {
                false
            }
        }
        vm.onChanged = { render() }
        render()
        if (vm.query.isEmpty()) showKeyboard(v.input)
    }

    override fun onResume() {
        super.onResume()
        // Settings may have changed the background since this page was last shown
        views?.let { paint(it) }
    }

    override fun onDestroyView() {
        handler.removeCallbacksAndMessages(null)
        // the ViewModel outlives a rotation and keeps the result; it stops a running search itself when the page is closed
        vm.onChanged = null
        views = null
        super.onDestroyView()
    }

    private fun bindScope(v: Views) {
        val book = vm.currentBook
        val source = book?.let { HymnSource.ofBook(it) }
        v.current.visibility = if (source == null) View.GONE else View.VISIBLE
        if (source != null) v.current.text = getString(R.string.c_scope_current, HymnLabels.longName(requireContext(), source))
        v.scope.check(if (vm.scope is SearchScope.All) R.id.scope_all else R.id.scope_current)
        v.scope.setOnCheckedStateChangeListener { _, ids ->
            val next = if (ids.firstOrNull() == R.id.scope_current && book != null) SearchScope.Book(book) else SearchScope.All
            vm.setScope(next, requireContext(), prefs)
        }
    }

    private fun startSearch(text: String) {
        if (views == null) return
        vm.search(text.trim(), requireContext(), prefs)
    }

    private fun render() {
        val v = views ?: return
        val state = vm.state
        v.progress.visibility = if (state is SearchUiState.Loading) View.VISIBLE else View.GONE
        v.empty.visibility = if (state is SearchUiState.Done && state.page.results.isEmpty() && !state.page.hasMore) View.VISIBLE else View.GONE
        when (state) {
            SearchUiState.Idle -> {
                adapter.submitList(emptyList())
                v.status.setText(R.string.c_search_empty_hint)
            }
            SearchUiState.Loading -> v.status.setText(R.string.c_search_loading)
            is SearchUiState.Done -> showPage(v, state.page)
        }
        showRecent(v)
    }

    private fun showPage(v: Views, page: SearchPage) {
        adapter.query = vm.query
        adapter.submitList(page.results) { adapter.notifyItemRangeChanged(0, adapter.itemCount) }
        v.status.text = when {
            page.hasMore -> getString(R.string.c_search_status_more)
            page.results.isEmpty() -> getString(R.string.c_search_status_none)
            else -> getString(R.string.c_search_status_count, page.results.size)
        }
    }

    private fun open(result: SearchResult) {
        remember(vm.query)
        open(result.ref)
    }

    private fun open(ref: HymnRef) {
        val host = (parentFragment as? SearchHost) ?: (activity as? SearchHost)
        if (host != null) {
            host.onSearchResult(ref)
            return
        }
        MainActivity.setHymnTypeNo(ref.book, ref.storedNo)
        MainActivity.showContent(requireContext(), ref.book, ref.storedNo, false)
    }

    // ---- page colours, insets, back ----

    private fun paint(v: Views) {
        val pal = PagePalette.fromPrefs(prefs)
        if (pal == palette) return
        palette = pal
        v.root.setBackgroundColor(pal.page)
        v.field.background = GradientDrawable().apply {
            setColor(pal.card)
            cornerRadius = resources.getDimension(R.dimen.shape_radius_medium)
        }
        v.input.setTextColor(pal.onCard)
        v.input.setHintTextColor(pal.muted)
        v.back.imageTintList = ColorStateList.valueOf(pal.onCard)
        v.clear.imageTintList = ColorStateList.valueOf(pal.muted)
        v.status.setTextColor(pal.muted)
        v.root.findViewById<ImageView>(R.id.search_empty_icon).imageTintList = ColorStateList.valueOf(pal.muted)
        v.root.findViewById<TextView>(R.id.search_empty_text).setTextColor(pal.muted)
        v.wordsClear.setTextColor(pal.category)
        listOf<TextView>(v.root.findViewById(R.id.search_words_title), v.openedTitle as TextView).forEach { it.setTextColor(pal.category) }
        val checked = intArrayOf(android.R.attr.state_checked)
        val fill = ColorStateList(arrayOf(checked, intArrayOf()), intArrayOf(pal.accent, pal.card))
        val text = ColorStateList(arrayOf(checked, intArrayOf()), intArrayOf(pal.onAccent, pal.onCard))
        listOf(v.current, v.all).forEach {
            it.chipBackgroundColor = fill
            it.setTextColor(text)
            it.checkedIconTint = text
        }
        adapter.palette = pal
        adapter.notifyDataSetChanged()
        showRecent(v)
    }

    /** Embedded in the jump panel the dialog window handles the insets; on the main host this page does (the host passes them on). */
    private fun installInsets(v: Views) {
        if (parentFragment != null) return
        ViewCompat.setOnApplyWindowInsetsListener(v.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            view.setPadding(bars.left, bars.top, bars.right, maxOf(bars.bottom, ime.bottom))
            insets
        }
        ViewCompat.requestApplyInsets(v.root)
    }

    private fun goBack() {
        if (parentFragment != null) parentFragmentManager.popBackStack() else requireActivity().onBackPressedDispatcher.onBackPressed()
    }

    // ---- recent searches and recently opened hymns ----

    private fun remember(query: String) = setWords(RecentSearches.add(words, query))

    private fun setWords(next: List<String>) {
        if (next == words) return
        words = next
        RecentSearches.save(prefs, next)
        views?.let { showRecent(it) }
    }

    private fun loadOpened() {
        HistoryActions.load(requireContext()) { records ->
            val v = views ?: return@load
            opened = records.map(HistoryActions::refOf).take(RECENT_OPENED)
            showRecent(v)
            RowTitles.load(requireContext(), opened) { titles ->
                if (views == null) return@load
                openedTitles = titles
                showRecent(v)
            }
        }
    }

    /** Before anything is typed: the words searched for and the hymns opened last; with neither, the plain hint. */
    private fun showRecent(v: Views) {
        val pal = palette ?: return
        val idle = vm.state is SearchUiState.Idle
        val any = words.isNotEmpty() || opened.isNotEmpty()
        v.recent.visibility = if (idle && any) View.VISIBLE else View.GONE
        v.status.visibility = if (idle && any) View.GONE else View.VISIBLE
        val showWords = words.isNotEmpty()
        v.wordsHeader.visibility = if (showWords) View.VISIBLE else View.GONE
        v.words.visibility = if (showWords) View.VISIBLE else View.GONE
        v.words.removeAllViews()
        words.forEach { word ->
            v.words.addView(Chip(requireContext(), null, com.google.android.material.R.attr.chipStyle).apply {
                text = word
                minHeight = (MIN_TOUCH_DP * resources.displayMetrics.density).toInt()
                chipBackgroundColor = ColorStateList.valueOf(pal.card)
                setTextColor(pal.onCard)
                chipStrokeWidth = 0f
                setOnClickListener { searchFor(word) }
            })
        }
        v.openedTitle.visibility = if (opened.isEmpty()) View.GONE else View.VISIBLE
        v.opened.removeAllViews()
        val colors = HymnRowColors.from(pal)
        opened.forEachIndexed { index, ref ->
            val item = layoutInflater.inflate(R.layout.row_hymn, v.opened, false)
            HymnRow(item).bind(ref, openedTitles[ref], null, colors)
            RowCards.paint(item, pal, index == 0, index == opened.lastIndex)
            item.setOnClickListener { open(ref) }
            v.opened.addView(item)
        }
    }

    private fun searchFor(word: String) {
        val v = views ?: return
        v.input.setText(word)
        v.input.setSelection(v.input.length())
        handler.removeCallbacksAndMessages(null)
        remember(word)
        startSearch(word)
    }

    private fun showKeyboard(input: View) {
        input.requestFocus()
        input.post {
            (input.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)
                ?.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    companion object {
        private const val ARG_BOOK = "search_book"
        private const val DEBOUNCE_MS = 300L
        private const val RECENT_OPENED = 5
        private const val MIN_TOUCH_DP = 48

        /** [book] is the source chosen on the home tab; null (English) searches all books. */
        fun newInstance(book: String?): SearchFragment = SearchFragment().apply {
            arguments = Bundle().apply { putString(ARG_BOOK, book) }
        }
    }
}
