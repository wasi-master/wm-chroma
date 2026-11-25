package com.wasimaster.wmchroma

import android.appwidget.AppWidgetManager
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.core.content.ContextCompat
import com.github.takahirom.roborazzi.captureRoboImage
import com.wasimaster.wmchroma.ui.lab.makeOdd
import com.wasimaster.wmchroma.widget.GeneratorProvider
import com.wasimaster.wmchroma.widget.LastColourProvider
import com.wasimaster.wmchroma.widget.OddOneOutProvider
import com.wasimaster.wmchroma.widget.PaletteProvider
import com.wasimaster.wmchroma.widget.TodayProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import android.app.Activity
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Each home-screen widget as placed, beside what the widget picker shows for it: the preview
 * layout (Android 12 and up) and the vector preview image (older launchers). Written to
 * app/build/outputs/roborazzi/widget-*.png, for checking the previews still look like the widgets.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w393dp-h852dp-xxhdpi", sdk = [33])
class WidgetPreviewShots {
    private val app get() = RuntimeEnvironment.getApplication()

    private fun dp(v: Int) = (v * app.resources.displayMetrics.density).toInt()

    /** Lays [view] out at [w]×[h] dp on a grey wallpaper and saves it. */
    private fun save(name: String, view: View, w: Int, h: Int) {
        val frame = FrameLayout(app).apply {
            setBackgroundColor(0xFF6B7280.toInt())
            setPadding(dp(8), dp(8), dp(8), dp(8))
            addView(view, FrameLayout.LayoutParams(dp(w), dp(h)))
        }
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        activity.setContentView(frame, FrameLayout.LayoutParams(dp(w + 16), dp(h + 16)))
        shadowOf(android.os.Looper.getMainLooper()).idle()
        frame.captureRoboImage("build/outputs/roborazzi/widget-$name.png")
    }

    private fun placed(name: String, provider: Class<*>, layout: Int, draw: (AppWidgetManager, IntArray) -> Unit, w: Int, h: Int): Int {
        val manager = AppWidgetManager.getInstance(app)
        val shadow = shadowOf(manager)
        // createWidget runs onUpdate, which may hand the drawing to a coroutine; let that land, then draw again here, in step.
        @Suppress("UNCHECKED_CAST")
        val id = shadow.createWidget(provider as Class<android.appwidget.AppWidgetProvider>, layout)
        Thread.sleep(500)
        shadowOf(android.os.Looper.getMainLooper()).idle()
        draw(manager, intArrayOf(id))
        save("$name-placed", shadow.getViewFor(id), w, h)
        return id
    }

    private fun preview(name: String, layout: Int, image: Int, w: Int, h: Int) {
        save("$name-preview-layout", LayoutInflater.from(app).inflate(layout, FrameLayout(app), false), w, h)
        val img = ImageView(app).apply { setImageDrawable(ContextCompat.getDrawable(app, image)); scaleType = ImageView.ScaleType.FIT_CENTER }
        save("$name-preview-image", img, w, h)
    }

    @Test fun last() {
        placed("last", LastColourProvider::class.java, R.layout.widget_last, { m, ids -> LastColourProvider.draw(app, m, ids) }, 110, 110)
        preview("last", R.layout.widget_last_preview, R.drawable.widget_last_preview_image, 110, 110)
    }

    @Test fun palette() {
        placed("palette", PaletteProvider::class.java, R.layout.widget_palette, { m, ids -> PaletteProvider.draw(app, m, ids) }, 250, 110)
        preview("palette", R.layout.widget_palette_preview, R.drawable.widget_palette_preview_image, 250, 110)
    }

    @Test fun today() {
        placed("today", TodayProvider::class.java, R.layout.widget_today, { m, ids -> TodayProvider.draw(app, m, ids) }, 250, 110)
        preview("today", R.layout.widget_today_preview, R.drawable.widget_today_preview_image, 250, 110)
    }

    @Test fun generate() {
        placed("generate", GeneratorProvider::class.java, R.layout.widget_generate, { m, ids -> GeneratorProvider.draw(app, m, ids) }, 250, 110)
        preview("generate", R.layout.widget_generate_preview, R.drawable.widget_generate_preview_image, 250, 110)
    }

    @Test fun odd() {
        fun shot(name: String) = placed(name, OddOneOutProvider::class.java, R.layout.widget_odd, { m, ids -> OddOneOutProvider.draw(app, m, ids) }, 180, 180)
        shot("odd")
        preview("odd", R.layout.widget_odd_preview, R.drawable.widget_odd_preview_image, 180, 180)
        val sp = app.getSharedPreferences("widgets", android.content.Context.MODE_PRIVATE)
        fun round() = sp.getInt("odd_level", 0).let { makeOdd(sp.getLong("odd_seed", 0) + it, it) }
        // Six right taps: the grid grows to 5 by 5.
        repeat(6) { OddOneOutProvider.tap(app, round().index) }
        assertEquals(6, sp.getInt("odd_level", 0))
        shot("odd-level7")
        // A wrong tap ends the run and shows the odd square; the Play again label starts over.
        OddOneOutProvider.tap(app, (round().index + 1) % (round().size * round().size))
        assertTrue(sp.getBoolean("odd_over", false))
        shot("odd-over")
        OddOneOutProvider.tap(app, -1)
        assertEquals(0, sp.getInt("odd_level", -1))
        assertEquals(false, sp.getBoolean("odd_over", true))
    }
}
