package org.cog.hymnchtv.ui.lyrics

import android.content.res.ColorStateList
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.google.android.material.button.MaterialButton
import com.google.android.material.slider.Slider
import org.cog.hymnchtv.reading.background.UiTokens

/**
 * Paints the "Aa" panel from the lyrics page's [UiTokens] so it matches the reading background, light or dark. [panel] is the
 * opaque surface the tokens sit on (the paper colour under the translucent `surface`); called again after every theme change.
 */
object ReadingPanelStyle {
    @JvmStatic
    fun panelColor(paper: Int, tokens: UiTokens): Int = UiTokens.over(paper, tokens.surface)

    fun apply(root: View, panel: Int, tokens: UiTokens) {
        val checked = intArrayOf(android.R.attr.state_checked)
        val none = intArrayOf()
        val raised = UiTokens.over(panel, tokens.surfaceRaised)
        val tone = UiTokens.over(panel, tokens.surfaceTone)
        val outline = UiTokens.over(panel, tokens.outline)
        walk(root) { v ->
            when (v) {
                is MaterialButton -> {
                    v.setTextColor(tokens.onSurface)
                    v.backgroundTintList = ColorStateList(arrayOf(checked, none), intArrayOf(raised, android.graphics.Color.TRANSPARENT))
                    v.strokeColor = ColorStateList(arrayOf(checked, none), intArrayOf(tokens.accent, outline))
                    v.rippleColor = ColorStateList.valueOf(tone)
                }
                is Slider -> {
                    val accent = ColorStateList.valueOf(tokens.accent)
                    v.thumbTintList = accent
                    v.trackActiveTintList = accent
                    v.trackInactiveTintList = ColorStateList.valueOf(tone)
                    v.haloTintList = ColorStateList.valueOf(tone)
                    v.tickTintList = ColorStateList.valueOf(tokens.onSurfaceMuted)
                }
                is TextView -> v.setTextColor(tokens.onSurface)
            }
        }
    }

    private fun walk(v: View, f: (View) -> Unit) {
        f(v)
        if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i), f)
    }
}
