package com.wasimaster.wmchroma

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.ui.AppRoot
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * What a screen reader and a finger need of every main screen, checked on this computer: each
 * thing that can be tapped says what it is, and is at least 48dp to touch in both directions.
 * It does not stand in for TalkBack on a phone; it catches the unlabelled button before one.
 *
 * Each screen is also drawn at twice the font size and mirrored for a right-to-left language, to
 * app/build/outputs/roborazzi/access, for a person to look at.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w393dp-h852dp-xxhdpi", sdk = [35])
class AccessTest(private val screen: String, private val route: String?) {
    @get:Rule val rule = createComposeRule()

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun params(): List<Array<Any?>> = listOf(
            arrayOf("pick", null), arrayOf("capture", "capture"), arrayOf("library", "library"), arrayOf("lab", "lab"),
            arrayOf("palette", "palette/SEED"), arrayOf("settings", "settings"), arrayOf("settings-library", "settings/library"),
            arrayOf("lab-generate", "lab/generate"), arrayOf("lab-harmony", "lab/harmony"), arrayOf("lab-scale", "lab/scale"), arrayOf("lab-chart", "lab/chart"),
            arrayOf("lab-contrast", "lab/contrast"), arrayOf("lab-vision", "lab/vision"), arrayOf("lab-compare", "lab/compare"), arrayOf("lab-gamut", "lab/gamut"),
            arrayOf("lab-gradient", "lab/gradient"), arrayOf("lab-mix", "lab/mix"), arrayOf("lab-mesh", "lab/mesh"),
            arrayOf("lab-theme", "lab/theme"), arrayOf("lab-playground", "lab/playground"), arrayOf("lab-game", "lab/game"),
            arrayOf("lab-code", "lab/code"), arrayOf("lab-wallpaper", "lab/wallpaper"), arrayOf("lab-recolour", "lab/recolour"),
            arrayOf("export", "export"), arrayOf("import", "library/import"),
        )

        /** Smaller than 48dp on purpose, each with its reason. Matched against a node's label. */
        private val SMALL_ON_PURPOSE = listOf<Regex>()
    }

    private val app get() = RuntimeEnvironment.getApplication()

    private fun open() {
        Wiring.prefs(app)[S.guides] = false
        Wiring.prefs(app)[S.model] = "wheel"
        val store = Wiring.store(app)
        val colours = listOf("#c96b4a", "#e3c9a0", "#7a8b4f", "#2f5d50", "#5b5f8f", "#22252b").map { com.wasimaster.wmchroma.engine.parse.Parse.colour(it)!! }
        val id = store.createPalette("Field notes", colours, names = listOf("Clay", "Sand", "Moss", "Pine", "Dusk", "Ink"))
        store.setTags(id, listOf("autumn"))
        store.setFolder(listOf(id), store.folderNamed("Work"))
        store.addSwatches(store.trayId, colours.take(4))
        store.addHistory(colours[0], com.wasimaster.wmchroma.data.Source.CAMERA)
        route?.let { Wiring.pending.value = Pending.Go(it.replace("SEED", id.toString())) }
        rule.setContent { AppRoot() }
        rule.waitForIdle()
    }

    private fun label(n: SemanticsNode): String {
        val c = n.config
        return (c.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
            c.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
            listOfNotNull(c.getOrNull(SemanticsProperties.EditableText)?.text, c.getOrNull(SemanticsProperties.StateDescription)) +
            listOfNotNull(c.getOrNull(SemanticsActions.OnClick)?.label, c.getOrNull(SemanticsActions.OnLongClick)?.label)).joinToString(" ").trim()
    }

    /** Anything a finger can act on: a tap, a hold, or a value to drag (sliders, planes). */
    private val tappable = SemanticsMatcher("can be tapped") {
        it.config.contains(SemanticsActions.OnClick) || it.config.contains(SemanticsActions.OnLongClick) || it.config.contains(SemanticsActions.SetProgress)
    }

    @Test fun everythingTappableSaysWhatItIsAndIsBigEnough() {
        open()
        val density = app.resources.displayMetrics.density
        val unnamed = ArrayList<String>()
        val small = ArrayList<String>()
        for (n in rule.onAllNodes(tappable).fetchSemanticsNodes()) {
            val name = label(n)
            val b = n.touchBoundsInRoot
            // Scrolled out of sight or clipped away: it has no size until it is shown, and is checked on the screens that show it.
            if (b.width <= 0f || b.height <= 0f) continue
            // A row that scrolls clips the item at its edge; what a finger gets once it is scrolled in is its own size.
            // A Material slider names its 44dp core, but lays out and takes touches across the 48dp it
            // reserves round it (minimumInteractiveComponentSize): for a slider that box is what counts.
            val slider = n.config.contains(SemanticsActions.SetProgress)
            val boxW = if (slider) n.layoutInfo.width.toFloat() else 0f; val boxH = if (slider) n.layoutInfo.height.toFloat() else 0f
            val w = maxOf(b.width, n.size.width.toFloat(), boxW) / density; val h = maxOf(b.height, n.size.height.toFloat(), boxH) / density
            if (name.isEmpty()) unnamed += "at (%.0f, %.0f) %.0f×%.0f dp".format(b.left / density, b.top / density, w, h)
            // The name goes in after formatting: a label can hold a % of its own.
            if ((w < 47.5f || h < 47.5f) && SMALL_ON_PURPOSE.none { it.containsMatchIn(name) }) small += "\"" + name + "\" " + "%.0f×%.0f dp".format(w, h)
        }
        assertTrue("$screen: tappable with no label: $unnamed", unnamed.isEmpty())
        assertTrue("$screen: smaller than 48dp to touch: $small", small.isEmpty())
    }

    /** A value read aloud with no name ("50 percent") says nothing: each slider names what it sets. */
    @Test fun everySliderSaysWhatItSets() {
        open()
        val unnamed = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress)).fetchSemanticsNodes()
            .filter { it.config.getOrNull(SemanticsProperties.ContentDescription).isNullOrEmpty() && it.config.getOrNull(SemanticsProperties.Text).isNullOrEmpty() }
            .map { "at (%.0f, %.0f)".format(it.boundsInRoot.left, it.boundsInRoot.top) }
        assertTrue("$screen: slider with no name: $unnamed", unnamed.isEmpty())
    }

    @Test fun atTwiceTheFontSize() {
        RuntimeEnvironment.setFontScale(2f)
        open()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/access/$screen-font2.png")
    }

    @Test fun rightToLeft() {
        RuntimeEnvironment.setQualifiers("+ldrtl")
        open()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/access/$screen-rtl.png")
    }
}
