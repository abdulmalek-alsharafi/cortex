package org.cortex.terminal.view

import org.cortex.terminal.emulator.TerminalColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The colors of the interface around the terminal, which follow the terminal's color scheme. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ChromeTest {

    @Test
    fun mixGoesFromOneColorToTheOther() {
        val a = Chrome.rgb(0x11, 0x22, 0x33)
        assertEquals(a, Chrome.mix(a, Chrome.WHITE, 0f))
        assertEquals(Chrome.WHITE, Chrome.mix(a, Chrome.WHITE, 1f))
        assertEquals(Chrome.rgb(0x80, 0x80, 0x80), Chrome.mix(Chrome.BLACK, Chrome.WHITE, 0.5f))
    }

    @Test
    fun glassColorsAreTranslucentAndLighterAtTheTop() {
        val color = Chrome.rgb(0x30, 0x30, 0x40)
        val dark = Chrome.glassColors(color, dark = true)
        assertEquals(228, dark[0] ushr 24)
        assertEquals(188, dark[1] ushr 24)
        assertTrue("the top of the glass is lighter than the bottom", Chrome.luminance(dark[0]) > Chrome.luminance(dark[1]))
        assertTrue("the top of the glass is lighter than the color itself", Chrome.luminance(dark[0]) > Chrome.luminance(color))
        assertTrue("the bottom of dark glass is darker than the color itself", Chrome.luminance(dark[1]) < Chrome.luminance(color))

        val light = Chrome.glassColors(Chrome.rgb(0xcc, 0xcc, 0xd4), dark = false)
        assertEquals(228, light[0] ushr 24)
        assertEquals(188, light[1] ushr 24)
        assertTrue("light glass too is lighter at the top", Chrome.luminance(light[0]) > Chrome.luminance(light[1]))
    }

    @Test
    fun glassEdgeAndSheenFadeTheWayGlassDoes() {
        assertEquals(175, Chrome.glassEdge(Chrome.rgb(0x30, 0x30, 0x40), dark = true) ushr 24)
        val sheenDark = Chrome.glassSheen(dark = true)
        assertEquals(64, sheenDark[0] ushr 24)
        assertEquals(0, sheenDark[1] ushr 24)
        val sheenLight = Chrome.glassSheen(dark = false)
        assertEquals(88, sheenLight[0] ushr 24)
        assertEquals(0, sheenLight[1] ushr 24)
    }

    @Test
    fun glassDrawableIsTheBodyAndItsSheen() {
        val glass = Chrome.glass(Chrome.rgb(0x30, 0x30, 0x40), 12f, Chrome.rgb(0x50, 0x50, 0x60), 2, dark = true)
        assertTrue(glass is android.graphics.drawable.LayerDrawable)
        assertEquals(2, (glass as android.graphics.drawable.LayerDrawable).numberOfLayers)
    }

    @Test
    fun luminanceAndContrastFollowWcag() {
        assertEquals(0f, Chrome.luminance(Chrome.BLACK), 0.0001f)
        assertEquals(1f, Chrome.luminance(Chrome.WHITE), 0.0001f)
        assertEquals(21f, Chrome.contrast(Chrome.BLACK, Chrome.WHITE), 0.01f)
        assertEquals(1f, Chrome.contrast(Chrome.WHITE, Chrome.WHITE), 0.0001f)
    }

    @Test
    fun textOnAColorIsBlackOrWhiteWhicheverReadsBetter() {
        assertEquals(Chrome.BLACK, Chrome.onColor(Chrome.rgb(0x89, 0xb4, 0xfa)))
        assertEquals(Chrome.WHITE, Chrome.onColor(Chrome.rgb(0x1e, 0x1e, 0x2e)))
    }

    @Test
    fun readableMovesAColorOnlyAsFarAsItNeeds() {
        val dark = Chrome.rgb(0x10, 0x10, 0x10)
        val already = Chrome.rgb(0xe0, 0xe0, 0xe0)
        assertEquals(already, Chrome.readable(already, dark, 4.5f, Chrome.WHITE))
        val dim = Chrome.rgb(0x30, 0x30, 0x30)
        val moved = Chrome.readable(dim, dark, 4.5f, Chrome.WHITE)
        assertTrue(Chrome.contrast(moved, dark) >= 4.5f)
        assertTrue("it is not pushed all the way to white", moved != Chrome.WHITE)
    }

    @Test
    fun barsAreDarkerThanTheTerminalAndButtonsLighterThanBars() {
        val ansi = IntArray(16) { Chrome.rgb(0x80, 0x80, 0x80) }
        val p = Chrome.from(Chrome.rgb(0x18, 0x18, 0x25), Chrome.rgb(0xcd, 0xd6, 0xf4), ansi)
        assertTrue(p.dark)
        assertTrue(Chrome.luminance(p.bar) < Chrome.luminance(p.bg))
        assertTrue(Chrome.luminance(p.raised) > Chrome.luminance(p.bar))
        assertTrue(Chrome.luminance(p.raisedHigh) > Chrome.luminance(p.raised))
    }

    @Test
    fun aLightSchemeGetsLightIconsOffAndBarsJustBelowTheTerminal() {
        val ansi = IntArray(16) { Chrome.rgb(0x40, 0x40, 0x40) }
        val p = Chrome.from(Chrome.rgb(0xfa, 0xfa, 0xfa), Chrome.rgb(0x20, 0x20, 0x20), ansi)
        assertTrue(!p.dark)
        assertTrue(Chrome.luminance(p.bar) < Chrome.luminance(p.bg))
    }

    /** Whatever the scheme, the text of the interface can be read on its bars and tabs. */
    @Test
    fun everySchemeIsReadableOnItsOwnBars() {
        for (scheme in TerminalColor.SCHEMES.values) {
            val p = Chrome.from(scheme)
            val name = scheme.displayName
            assertTrue("$name: text on the bar", Chrome.contrast(p.text, p.bar) >= 4.5f)
            assertTrue("$name: dim text on the bar", Chrome.contrast(p.textDim, p.bar) >= 4.5f)
            assertTrue("$name: faint text on the bar", Chrome.contrast(p.textFaint, p.bar) >= 3f)
            assertTrue("$name: the accent on the bar", Chrome.contrast(p.accent, p.bar) >= 3f)
            assertTrue("$name: the danger color on the bar", Chrome.contrast(p.danger, p.bar) >= 3f)
            assertTrue("$name: text on the key of the bar", Chrome.contrast(p.text, p.raised) >= 4.5f)
            assertTrue("$name: text on the selected tab", Chrome.contrast(p.text, p.accentSoft) >= 4.5f)
            assertTrue("$name: text on the accent", Chrome.contrast(p.onAccent, p.accent) >= 4.5f)
        }
    }

    @Test
    fun theLightSchemeIsWhiteAndItsInterfaceIsALightOne() {
        val scheme = TerminalColor.SCHEMES.getValue("light")
        assertEquals(Chrome.WHITE, scheme.bg)
        val p = Chrome.from(scheme)
        assertTrue("a light scheme", !p.dark)
        assertTrue("the bars are a little darker than the terminal", Chrome.luminance(p.bar) < Chrome.luminance(p.bg))
        assertTrue("dark text on it", Chrome.contrast(p.text, p.bg) >= 7f)
        assertTrue("the terminal's own text too", Chrome.contrast(scheme.fg, scheme.bg) >= 7f)
        // Every one of the 16 colors can be seen on the white, as the program that prints it meant
        for (i in 0 until 16) {
            assertTrue("ANSI color $i on white", Chrome.contrast(scheme.ansi[i], scheme.bg) >= 3f)
        }
    }

    @Test
    fun selectedTextCanBeSeenOnEveryScheme() {
        // Selected text is drawn in black, on white (dark schemes) or on the accent faintly (light ones)
        for (scheme in TerminalColor.SCHEMES.values) {
            val p = Chrome.from(scheme)
            val behind = selectionBackground(p.dark, scheme.bg, p.accent)
            assertTrue("${scheme.displayName}: black on the selection", Chrome.contrast(Chrome.BLACK, behind) >= 7f)
            assertTrue("${scheme.displayName}: the selection against the background", Chrome.contrast(behind, scheme.bg) >= 1.2f)
        }
    }

    @Test
    fun everySchemeIsListedInTheSettings() {
        // res/values/arrays.xml has one entry and one value for each scheme (this test reads the file)
        val candidates = listOf(
            java.io.File("src/main/res/values/arrays.xml"),
            java.io.File("app/src/main/res/values/arrays.xml")
        )
        val text = candidates.first { it.exists() }.readText()
        val values = Regex("""<string-array name="terminal_theme_values"[^>]*>(.*?)</string-array>""", RegexOption.DOT_MATCHES_ALL)
            .find(text)!!.groupValues[1]
        val listed = Regex("<item>([^<]+)</item>").findAll(values).map { it.groupValues[1] }.toList()
        assertEquals(TerminalColor.SCHEMES.keys.toList(), listed)
    }
}
