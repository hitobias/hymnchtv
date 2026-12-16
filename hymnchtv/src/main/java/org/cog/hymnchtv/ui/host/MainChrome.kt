package org.cog.hymnchtv.ui.host

import android.app.Activity
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.graphics.Color
import android.view.View
import android.widget.TextView
import org.cog.hymnchtv.ui.picker.KaiText
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import android.widget.ImageView
import androidx.core.graphics.Insets
import androidx.core.widget.ImageViewCompat
import com.google.android.material.appbar.MaterialToolbar
import org.cog.hymnchtv.R
import org.cog.hymnchtv.reading.background.BackgroundPolicy
import org.cog.hymnchtv.reading.background.BackgroundPrefs
import org.cog.hymnchtv.reading.background.BackgroundSlot
import org.cog.hymnchtv.reading.background.TokenInput
import org.cog.hymnchtv.reading.background.UiTokens
import org.cog.hymnchtv.ui.theme.SystemBars

/** Colours of the frame around the pages (status bar, toolbar, gesture area) for one background. */
data class ChromeColors(
    val bar: Int,
    val onBar: Int,
    val onBarMuted: Int,
    val accent: Int,
    val indicator: Int,
    val isDark: Boolean,
)

/** Space the frame leaves for the system bars and the keyboard, in pixels. */
data class FrameInsets(val left: Int, val top: Int, val right: Int, val bottomPadding: Int, val navPadding: Int)

/**
 * The frame of the main screen follows the home background's [UiTokens] (visual redesign spec 4): the toolbar sits on the
 * card colour (`surface` over the background's base), text and icons are `onSurface`, the update dot `accent`. The window
 * draws behind the system bars, so the same colour reaches the top edge of the screen.
 */
object MainChrome {
    @JvmStatic
    fun colors(input: TokenInput, tokens: UiTokens): ChromeColors {
        val bar = UiTokens.over(opaque(input.baseColor), tokens.surface)
        return ChromeColors(
            bar = bar,
            onBar = tokens.onSurface,
            onBarMuted = tokens.onSurfaceMuted,
            accent = tokens.accent,
            indicator = UiTokens.over(bar, tokens.surfaceTone),
            isDark = input.isDark,
        )
    }

    /**
     * The home page's top bar (spec 5b): no band of its own. On a plain background the bar is transparent and the icons and
     * title take the background's reading colour (contrast-tested on every swatch); on a photo, whose pixels are unknown,
     * the bar is the translucent card surface so [UiTokens.onSurface] keeps its guaranteed contrast.
     */
    @JvmStatic
    fun homeColors(input: TokenInput, tokens: UiTokens): ChromeColors {
        val solid = colors(input, tokens)
        if (input.isPhoto) return solid.copy(bar = tokens.surface)
        return solid.copy(bar = Color.TRANSPARENT, onBar = opaque(input.textColor), onBarMuted = opaque(input.textColor))
    }

    /** The keyboard lifts the whole frame; without it the page containers pad for the gesture area. */
    @JvmStatic
    fun frameInsets(barsLeft: Int, barsTop: Int, barsRight: Int, barsBottom: Int, imeBottom: Int): FrameInsets {
        val keyboardUp = imeBottom > barsBottom
        return FrameInsets(
            left = barsLeft.coerceAtLeast(0),
            top = barsTop.coerceAtLeast(0),
            right = barsRight.coerceAtLeast(0),
            bottomPadding = if (keyboardUp) imeBottom else 0,
            navPadding = if (keyboardUp) 0 else barsBottom.coerceAtLeast(0),
        )
    }

    /** Paints the frame from the MAIN slot's background; call again whenever that background or the theme may have changed. */
    @JvmStatic
    fun apply(activity: Activity, prefs: SharedPreferences) {
        val input = BackgroundPolicy.tokenInput(BackgroundPrefs.resolve(prefs, BackgroundSlot.MAIN))
        val tokens = UiTokens.from(input)
        val solid = colors(input, tokens)
        // Over a search or history page the bar sits on the page's own surface, so it keeps its solid colour there
        val overlayShown = activity.findViewById<View>(R.id.overlay_container)?.visibility == View.VISIBLE
        val c = if (overlayShown) solid else homeColors(input, tokens)
        activity.findViewById<MaterialToolbar>(R.id.toolbar)?.apply {
            setBackgroundColor(c.bar)
            setTitleTextColor(c.onBar)
            navigationIcon?.setTint(c.onBar)
            styleTitle(this)
        }
        activity.findViewById<ImageView>(R.id.btn_home_settings)?.let { ImageViewCompat.setImageTintList(it, ColorStateList.valueOf(c.onBar)) }
        activity.findViewById<View>(R.id.home_settings_badge)?.let { ViewCompat.setBackgroundTintList(it, ColorStateList.valueOf(c.accent)) }
        SystemBars.styleIcons(activity, c.isDark, SystemBars.legacyNavColor(c.isDark, solid.bar, solid.onBar))
    }

    /**
     * The toolbar reaches behind the status bar and pads by its size; the overlay container pads for the navigation bar
     * (the home page pads its own bottom, so its background reaches the screen edge). A full page or an overlay brings its own top row and
     * pads itself ([org.cog.hymnchtv.ui.page.PageInsets]), so while one is shown the window insets pass through untouched
     * (see [setFullPageShown]). Installs once per activity.
     */
    @JvmStatic
    fun installInsets(root: View) {
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, windowInsets ->
            if (isFullPageShown(root)) {
                root.setPadding(0, 0, 0, 0)
                root.findViewById<View>(R.id.overlay_container)?.let { it.setPadding(it.paddingLeft, it.paddingTop, it.paddingRight, 0) }
                return@setOnApplyWindowInsetsListener windowInsets
            }
            val bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val ime = windowInsets.getInsets(WindowInsetsCompat.Type.ime())
            val insets = frameInsets(bars.left, bars.top, bars.right, bars.bottom, ime.bottom)
            applyInsets(root, insets)
            // The home page pads for the navigation bar itself; the rest is used up here
            WindowInsetsCompat.Builder(windowInsets)
                .setInsets(WindowInsetsCompat.Type.systemBars(), Insets.of(0, 0, 0, insets.navPadding))
                .build()
        }
        ViewCompat.requestApplyInsets(root)
    }

    /** Tells the frame whether a full page (contents, settings) or an overlay (search, history) is shown, which then takes the insets itself. */
    @JvmStatic
    fun setFullPageShown(root: View, shown: Boolean) {
        val container = root.findViewById<View>(R.id.fragment_container) ?: return
        if (isFullPageShown(root) == shown) return
        container.setTag(R.id.chrome_full_page, shown)
        ViewCompat.requestApplyInsets(root)
    }

    private fun isFullPageShown(root: View): Boolean =
        root.findViewById<View>(R.id.fragment_container)?.getTag(R.id.chrome_full_page) as? Boolean ?: false

    private fun applyInsets(root: View, insets: FrameInsets) {
        root.setPadding(insets.left, 0, insets.right, insets.bottomPadding)
        root.findViewById<View>(R.id.toolbar)?.let { toolbar ->
            val height = toolbar.resources.getDimensionPixelSize(R.dimen.home_top_bar_height) + insets.top
            toolbar.setPadding(toolbar.paddingLeft, insets.top, toolbar.paddingRight, 0)
            if (toolbar.layoutParams.height != height) {
                toolbar.layoutParams = (toolbar.layoutParams as ViewGroup.LayoutParams).apply { this.height = height }
            }
        }
        root.findViewById<View>(R.id.overlay_container)?.let { it.setPadding(it.paddingLeft, it.paddingTop, it.paddingRight, insets.navPadding) }
    }

    /** The app name is a Title in HymnalKai (Kai in a Chinese interface only), like every other page name. */
    private fun styleTitle(toolbar: MaterialToolbar) {
        for (i in 0 until toolbar.childCount) {
            (toolbar.getChildAt(i) as? TextView)?.let { KaiText.applyForUi(it, toolbar.context, bold = false) }
        }
    }

    private fun opaque(rgb: Int): Int = (0xFF shl 24) or (rgb and 0xFFFFFF)
}
