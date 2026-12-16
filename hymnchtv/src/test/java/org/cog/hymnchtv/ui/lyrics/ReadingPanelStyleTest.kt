package org.cog.hymnchtv.ui.lyrics

import com.google.common.truth.Truth.assertWithMessage
import org.cog.hymnchtv.reading.background.BackgroundChoice
import org.cog.hymnchtv.reading.background.BackgroundPolicy
import org.cog.hymnchtv.reading.background.BackgroundPreset
import org.cog.hymnchtv.reading.background.UiTokens
import org.cog.hymnchtv.reading.background.Wcag
import org.junit.Test

/** The Aa panel on every lyrics background: its texts are readable, the chosen segment too. */
class ReadingPanelStyleTest {
    @Test
    fun textIsReadableOnThePanelAndOnTheChosenSegment() {
        val choices = BackgroundPreset.entries.map { it.id to BackgroundChoice.Preset(it) } + ("photo" to BackgroundChoice.Photo)
        for ((name, choice) in choices) {
            val input = BackgroundPolicy.tokenInput(choice)
            val tokens = UiTokens.from(input)
            val panel = ReadingPanelStyle.panelColor((0xFF shl 24) or input.baseColor, tokens)
            assertWithMessage("$name panel").that(Wcag.contrast(tokens.onSurface, panel)).isAtLeast(4.5)
            val chosen = Wcag.blend(panel, tokens.accent, ReadingPanelStyle.SELECTED_TINT)
            assertWithMessage("$name chosen").that(Wcag.contrast(tokens.onSurface, chosen)).isAtLeast(4.5)
        }
    }
}
