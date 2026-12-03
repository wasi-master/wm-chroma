// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/PlaygroundDemos.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.contentOn
import com.wasimaster.wmchroma.ui.kit.shown
import com.wasimaster.wmkeyboard.core.icons.symbols.automirrored.outlined.ArrowBack
import com.wasimaster.wmkeyboard.core.icons.symbols.automirrored.outlined.ArrowForward
import com.wasimaster.wmkeyboard.core.icons.symbols.automirrored.outlined.Send
import com.wasimaster.wmkeyboard.core.icons.symbols.automirrored.outlined.TrendingUp
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Add
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ArrowDownward
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ArrowUpward
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.AttachFile
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.BatteryStd
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Bolt
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Bookmark
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Call
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Check
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.DirectionsRun
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Edit
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Explore
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.FavoriteBorder
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Home
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.LocalFireDepartment
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.LocationOn
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Lock
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Mail
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Menu
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.MoreHoriz
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.MoreVert
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Notifications
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Payments
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Person
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.PlayArrow
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Repeat
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Search
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Share
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ShoppingCart
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Shuffle
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.SignalCellularAlt
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.SkipNext
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.SkipPrevious
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Speed
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Star
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.SwapHoriz
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Tune
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Videocam
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Wifi

/** A sample screen of the Playground: its name and how it draws the parts it is given. */
class Demo(val id: String, val label: Int, val draw: @Composable (Kit) -> Unit)

/** The sample screens, each laid out the way apps and sites of its kind usually are. */
val DEMOS: List<Demo> = listOf(
    Demo("store", R.string.demo_store) { StoreDemo(it) },
    Demo("music", R.string.demo_music) { MusicDemo(it) },
    Demo("bank", R.string.demo_bank) { BankDemo(it) },
    Demo("chat", R.string.demo_chat) { ChatDemo(it) },
    Demo("site", R.string.demo_site) { SiteDemo(it) },
    Demo("food", R.string.demo_food) { FoodDemo(it) },
    Demo("fitness", R.string.demo_fitness) { FitnessDemo(it) },
    Demo("mail", R.string.demo_mail) { MailDemo(it) },
    Demo("article", R.string.demo_article) { ArticleDemo(it) },
    Demo("profile", R.string.playground_profile) { ProfileDemo(it) },
)

/**
 * The colours a sample screen is drawn in: the six parts the person chooses, and the few that
 * real design systems make from them (secondary text, hairlines, a tint of the primary), so the
 * screens look made rather than filled in. Each part also knows how to mark and choose itself.
 */
class Kit(
    val raw: Map<Part, Colour>,
    val bg: Color, val surface: Color, val text: Color, val primary: Color, val onPrimary: Color, val accent: Color,
    private val ring: Color, private val selected: Part, private val select: (Part) -> Unit,
    private val names: Map<Part, String>,
) {
    /** Secondary text: the text colour most of the way to the ground, as apps write dates and hints. */
    val muted: Color get() = lerp(text, bg, 0.4f)
    /** Hairline dividers and outlines. */
    val line: Color get() = text.copy(alpha = 0.1f)
    /** The primary as a pale container, for selected tabs and soft badges. */
    val soft: Color get() = lerp(primary, surface, 0.84f)
    val onAccent: Color get() = contentOn(accent)
    operator fun get(p: Part): Colour = raw.getValue(p)

    /** Marks [p] when chosen, makes a tap choose it, and says which part a screen reader is on. */
    fun tap(p: Part, shape: androidx.compose.ui.graphics.Shape = SquircleShape(10.dp, scaled = false)): Modifier =
        (if (p == selected) Modifier.border(2.dp, ring, shape) else Modifier).clickable { select(p) }
            .semantics { contentDescription = names.getValue(p); this.selected = p == this@Kit.selected }
}

@Composable
private fun animated(c: Colour): Color {
    val v by animateColorAsState(c.shown(), LocalMotion.current.glide(), label = "demo")
    return v
}

@Composable
fun rememberKit(p: Map<Part, Colour>, selected: Part, select: (Part) -> Unit): Kit = Kit(
    p,
    animated(p.getValue(Part.BACKGROUND)), animated(p.getValue(Part.SURFACE)), animated(p.getValue(Part.TEXT)),
    animated(p.getValue(Part.PRIMARY)), animated(p.getValue(Part.ON_PRIMARY)), animated(p.getValue(Part.ACCENT)),
    androidx.compose.material3.MaterialTheme.colorScheme.primary, selected, select,
    Part.entries.associateWith { stringResource(it.label) },
)

// ---- shared pieces ----

private fun style(size: TextUnit, weight: FontWeight? = null, line: TextUnit = TextUnit.Unspecified, italic: Boolean = false, spacing: TextUnit = TextUnit.Unspecified) =
    TextStyle(fontSize = size, fontWeight = weight, lineHeight = line, fontStyle = if (italic) FontStyle.Italic else null, letterSpacing = spacing)

@Composable
private fun T(text: String, colour: Color, size: TextUnit, modifier: Modifier = Modifier, weight: FontWeight? = null, line: TextUnit = TextUnit.Unspecified, maxLines: Int = Int.MAX_VALUE, italic: Boolean = false, spacing: TextUnit = TextUnit.Unspecified, strike: Boolean = false) =
    Text(text, modifier, color = colour, style = style(size, weight, line, italic, spacing).copy(textDecoration = if (strike) TextDecoration.LineThrough else null), maxLines = maxLines, overflow = TextOverflow.Ellipsis)

@Composable
private fun I(icon: ImageVector, tint: Color, size: Dp = 22.dp, modifier: Modifier = Modifier) = Icon(icon, null, modifier.size(size), tint = tint)

/** The phone's status bar, in [ink]. */
@Composable
private fun Status(ink: Color) {
    Row(Modifier.fillMaxWidth().height(28.dp).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        T("9:41", ink, 12.sp, weight = FontWeight.SemiBold)
        Spacer(Modifier.weight(1f))
        I(Icons.Outlined.SignalCellularAlt, ink, 13.dp); I(Icons.Outlined.Wifi, ink, 13.dp, Modifier.padding(start = 3.dp)); I(Icons.Outlined.BatteryStd, ink, 13.dp, Modifier.padding(start = 3.dp))
    }
}

/**
 * A picture stand-in: a soft gradient between two colours with light falling across it, so a
 * product photo or album cover reads as a picture rather than a flat block.
 */
@Composable
private fun Art(a: Color, b: Color, modifier: Modifier, turn: Float = 0.3f) {
    Box(modifier.drawBehind {
        drawRect(Brush.linearGradient(listOf(a, lerp(a, b, 0.55f), b), Offset(0f, 0f), Offset(size.width, size.height)))
        drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent), Offset(size.width * (0.2f + turn), size.height * 0.25f), size.minDimension * 0.7f), size.minDimension * 0.7f, Offset(size.width * (0.2f + turn), size.height * 0.25f))
        drawCircle(lerp(b, Color.Black, 0.15f).copy(alpha = 0.35f), size.minDimension * 0.42f, Offset(size.width * (0.85f - turn * 0.5f), size.height * 0.95f))
        drawCircle(lerp(a, Color.White, 0.25f).copy(alpha = 0.5f), size.minDimension * 0.18f, Offset(size.width * (0.75f - turn), size.height * 0.45f))
    })
}

/** A round picture with initials, as apps show people without a photo. */
@Composable
private fun Avatar(initials: String, fill: Color, size: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size).clip(CircleShape).background(fill), contentAlignment = Alignment.Center) {
        T(initials, contentOn(fill), (size.value * 0.38f).sp, weight = FontWeight.SemiBold)
    }
}

/** A bottom navigation bar: [icons] with their [labels], the [on]th chosen with the primary's pale pill. */
@Composable
private fun BottomBar(k: Kit, icons: List<ImageVector>, labels: List<Int>, on: Int) {
    Column(Modifier.fillMaxWidth().background(k.surface).k(k, Part.SURFACE)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(k.line))
        Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 10.dp)) {
            icons.forEachIndexed { i, icon ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.width(52.dp).height(28.dp).clip(RoundedCornerShape(14.dp)).background(if (i == on) k.soft else Color.Transparent), contentAlignment = Alignment.Center) {
                        I(icon, if (i == on) k.primary else k.muted, 20.dp)
                    }
                    T(stringResource(labels[i]), if (i == on) k.text else k.muted, 10.sp, Modifier.padding(top = 3.dp), weight = if (i == on) FontWeight.SemiBold else null)
                }
            }
        }
    }
}

/** A section title with a "See all" link in the primary. */
@Composable
private fun SectionTitle(k: Kit, title: Int, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        T(stringResource(title), k.text, 16.sp, Modifier.weight(1f).k(k, Part.TEXT), weight = FontWeight.Bold)
        T(stringResource(R.string.demo_see_all), k.primary, 13.sp, weight = FontWeight.SemiBold)
    }
}

private fun Modifier.k(k: Kit, p: Part, shape: androidx.compose.ui.graphics.Shape = SquircleShape(10.dp, scaled = false)): Modifier = this.then(k.tap(p, shape))

/** A pill button in the primary. */
@Composable
private fun PrimaryButton(k: Kit, label: Int, modifier: Modifier = Modifier, height: Dp = 50.dp, icon: ImageVector? = null) {
    Box(modifier) {
        Row(Modifier.height(height).clip(RoundedCornerShape(height / 2)).background(k.primary).k(k, Part.PRIMARY, RoundedCornerShape(height / 2)).padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            if (icon != null) I(icon, k.onPrimary, 18.dp, Modifier.padding(end = 8.dp))
            T(stringResource(label), k.onPrimary, 15.sp, Modifier.k(k, Part.ON_PRIMARY), weight = FontWeight.SemiBold)
        }
        Fails(k[Part.ON_PRIMARY], k[Part.PRIMARY])
    }
}

// ---- the screens ----

/** A product page: the photo, name, rating, price, sizes and the button to buy. */
@Composable
private fun StoreDemo(k: Kit) {
    Column(Modifier.fillMaxSize().background(k.bg).k(k, Part.BACKGROUND)) {
        Status(k.text)
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            I(Icons.AutoMirrored.Outlined.ArrowBack, k.text)
            Spacer(Modifier.weight(1f))
            I(Icons.Outlined.FavoriteBorder, k.text); Spacer(Modifier.width(16.dp)); I(Icons.Outlined.ShoppingCart, k.text)
        }
        Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(196.dp).clip(SquircleShape(22.dp, scaled = false)).k(k, Part.ACCENT, SquircleShape(22.dp, scaled = false))) {
            Art(lerp(k.accent, k.surface, 0.35f), k.accent, Modifier.fillMaxSize())
            T(stringResource(R.string.demo_store_new), k.onAccent, 11.sp, Modifier.padding(12.dp).clip(RoundedCornerShape(8.dp)).background(k.accent).padding(horizontal = 8.dp, vertical = 3.dp), weight = FontWeight.Bold)
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.Center) {
            for (i in 0 until 4) Box(Modifier.padding(horizontal = 3.dp).size(if (i == 0) 18.dp else 6.dp, 6.dp).clip(CircleShape).background(if (i == 0) k.primary else k.line))
        }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            T(stringResource(R.string.demo_store_brand), k.muted, 12.sp)
            Box {
                T(stringResource(R.string.demo_store_item), k.text, 21.sp, Modifier.k(k, Part.TEXT), weight = FontWeight.Bold)
                Fails(k[Part.TEXT], k[Part.BACKGROUND], large = true)
            }
            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                repeat(5) { I(Icons.Outlined.Star, if (it < 4) k.accent else k.line, 14.dp) }
                T("4.8", k.text, 12.sp, Modifier.padding(start = 6.dp), weight = FontWeight.SemiBold)
                T(stringResource(R.string.demo_store_reviews), k.muted, 12.sp, Modifier.padding(start = 4.dp))
            }
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                T("$129", k.text, 22.sp, weight = FontWeight.Bold)
                T("$159", k.muted, 14.sp, Modifier.padding(start = 8.dp), strike = true)
                T("−20%", k.onAccent, 11.sp, Modifier.padding(start = 8.dp).clip(RoundedCornerShape(6.dp)).background(k.accent).padding(horizontal = 6.dp, vertical = 2.dp), weight = FontWeight.Bold)
            }
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                I(Icons.Outlined.LocationOn, k.muted, 14.dp)
                T(stringResource(R.string.demo_store_delivery), k.muted, 12.sp, Modifier.padding(start = 4.dp).weight(1f))
                T(stringResource(R.string.demo_store_left), k.accent, 12.sp, weight = FontWeight.SemiBold)
            }
            T(stringResource(R.string.demo_store_size), k.text, 13.sp, Modifier.padding(top = 10.dp, bottom = 6.dp), weight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for ((i, s) in listOf("7", "8", "9", "10", "11").withIndex()) {
                    val on = i == 2
                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(if (on) k.text else k.surface).border(1.dp, if (on) k.text else k.line, RoundedCornerShape(12.dp)).k(k, Part.SURFACE, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                        T(s, if (on) k.bg else k.text, 13.sp, weight = FontWeight.SemiBold)
                    }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth().background(k.surface).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(50.dp).clip(CircleShape).border(1.dp, k.line, CircleShape), contentAlignment = Alignment.Center) { I(Icons.Outlined.FavoriteBorder, k.text) }
            Spacer(Modifier.width(10.dp))
            PrimaryButton(k, R.string.demo_store_add, Modifier.weight(1f), icon = Icons.Outlined.ShoppingCart)
        }
    }
}

/** A music player: the cover, the track, the time line and the controls, over a glow taken from the cover. */
@Composable
private fun MusicDemo(k: Kit) {
    Column(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(lerp(k.accent, k.bg, 0.55f), k.bg, k.bg))).k(k, Part.BACKGROUND),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Status(k.text)
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            I(Icons.Outlined.ArrowDownward, k.text)
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                T(stringResource(R.string.demo_music_from), k.muted, 10.sp, spacing = 0.8.sp)
                T(stringResource(R.string.demo_music_list), k.text, 13.sp, weight = FontWeight.SemiBold)
            }
            I(Icons.Outlined.MoreVert, k.text)
        }
        Box(Modifier.padding(top = 14.dp).size(232.dp).clip(SquircleShape(18.dp, scaled = false)).k(k, Part.ACCENT, SquircleShape(18.dp, scaled = false))) {
            Art(k.accent, lerp(k.primary, k.bg, 0.2f), Modifier.fillMaxSize(), turn = 0.15f)
        }
        Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 22.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Box {
                    T(stringResource(R.string.demo_music_track), k.text, 21.sp, Modifier.k(k, Part.TEXT), weight = FontWeight.Bold)
                    Fails(k[Part.TEXT], k[Part.BACKGROUND], large = true)
                }
                T(stringResource(R.string.demo_music_artist), k.muted, 14.sp)
            }
            I(Icons.Outlined.FavoriteBorder, k.primary, 26.dp)
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 14.dp)) {
            Box(Modifier.fillMaxWidth().height(14.dp), contentAlignment = Alignment.CenterStart) {
                Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(k.text.copy(alpha = 0.18f)))
                Box(Modifier.fillMaxWidth(0.38f).height(4.dp).clip(CircleShape).background(k.text))
                Box(Modifier.fillMaxWidth(0.38f), contentAlignment = Alignment.CenterEnd) { Box(Modifier.size(12.dp).clip(CircleShape).background(k.text)) }
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                T("1:24", k.muted, 11.sp); Spacer(Modifier.weight(1f)); T("−2:28", k.muted, 11.sp)
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                I(Icons.Outlined.Shuffle, k.primary, 22.dp)
                Box(Modifier.padding(top = 3.dp).size(4.dp).clip(CircleShape).background(k.primary))
            }
            I(Icons.Outlined.SkipPrevious, k.text, 34.dp)
            Box {
                Box(Modifier.size(64.dp).clip(CircleShape).background(k.primary).k(k, Part.PRIMARY, CircleShape), contentAlignment = Alignment.Center) {
                    I(Icons.Outlined.PlayArrow, k.onPrimary, 34.dp, Modifier.k(k, Part.ON_PRIMARY))
                }
                Fails(k[Part.ON_PRIMARY], k[Part.PRIMARY], large = true)
            }
            I(Icons.Outlined.SkipNext, k.text, 34.dp)
            I(Icons.Outlined.Repeat, k.muted, 22.dp)
        }
        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            I(Icons.Outlined.Speed, k.primary, 16.dp)
            T(stringResource(R.string.demo_music_device), k.primary, 12.sp, Modifier.padding(start = 6.dp).weight(1f), weight = FontWeight.SemiBold)
            I(Icons.Outlined.Share, k.text, 18.dp)
        }
    }
}

/** A bank's home: the balance card, quick actions, recent spending and the tab bar. */
@Composable
private fun BankDemo(k: Kit) {
    Column(Modifier.fillMaxSize().background(k.bg).k(k, Part.BACKGROUND)) {
        Status(k.text)
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar("AK", k.accent, 36.dp, Modifier.k(k, Part.ACCENT, CircleShape))
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                T(stringResource(R.string.demo_bank_hello), k.muted, 12.sp)
                T(stringResource(R.string.demo_bank_name), k.text, 15.sp, weight = FontWeight.Bold)
            }
            I(Icons.Outlined.Search, k.text); Spacer(Modifier.width(14.dp)); I(Icons.Outlined.Notifications, k.text)
        }
        Box(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            Column(
                Modifier.fillMaxWidth().clip(SquircleShape(24.dp, scaled = false)).background(Brush.linearGradient(listOf(k.primary, lerp(k.primary, k.accent, 0.35f)))).k(k, Part.PRIMARY, SquircleShape(24.dp, scaled = false)).padding(18.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    T(stringResource(R.string.demo_bank_total), k.onPrimary.copy(alpha = 0.8f), 12.sp, Modifier.weight(1f))
                    T("•• 4021", k.onPrimary.copy(alpha = 0.8f), 12.sp)
                }
                T("$12,480.36", k.onPrimary, 28.sp, Modifier.padding(top = 4.dp).k(k, Part.ON_PRIMARY), weight = FontWeight.Bold)
                Row(Modifier.padding(top = 10.dp).clip(RoundedCornerShape(10.dp)).background(k.onPrimary.copy(alpha = 0.14f)).padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    I(Icons.AutoMirrored.Outlined.TrendingUp, k.onPrimary, 14.dp)
                    T(stringResource(R.string.demo_bank_up), k.onPrimary, 11.sp, Modifier.padding(start = 4.dp), weight = FontWeight.SemiBold)
                }
            }
            Fails(k[Part.ON_PRIMARY], k[Part.PRIMARY], large = true)
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            for ((icon, label) in listOf(Icons.Outlined.ArrowUpward to R.string.demo_bank_send, Icons.Outlined.ArrowDownward to R.string.demo_bank_request, Icons.Outlined.SwapHoriz to R.string.demo_bank_exchange, Icons.Outlined.MoreHoriz to R.string.demo_bank_more)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(50.dp).clip(CircleShape).background(k.surface).border(1.dp, k.line, CircleShape).k(k, Part.SURFACE, CircleShape), contentAlignment = Alignment.Center) { I(icon, k.primary) }
                    T(stringResource(label), k.muted, 11.sp, Modifier.padding(top = 4.dp))
                }
            }
        }
        SectionTitle(k, R.string.demo_bank_recent, Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            Column(Modifier.fillMaxWidth().clip(SquircleShape(18.dp, scaled = false)).background(k.surface).k(k, Part.SURFACE, SquircleShape(18.dp, scaled = false))) {
                val rows = listOf(
                    Triple(R.string.demo_bank_t1, R.string.demo_bank_t1_sub, "−$4.80"), Triple(R.string.demo_bank_t2, R.string.demo_bank_t2_sub, "+$3,200.00"),
                    Triple(R.string.demo_bank_t3, R.string.demo_bank_t3_sub, "−$62.15"),
                )
                rows.forEachIndexed { i, (name, sub, amount) ->
                    if (i > 0) Box(Modifier.padding(start = 64.dp).fillMaxWidth().height(1.dp).background(k.line))
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(40.dp).clip(SquircleShape(12.dp, scaled = false)).background(if (i == 1) k.soft else lerp(k.accent, k.surface, 0.8f)), contentAlignment = Alignment.Center) {
                            I(if (i == 1) Icons.Outlined.ArrowDownward else Icons.Outlined.Payments, if (i == 1) k.primary else k.accent, 20.dp)
                        }
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            T(stringResource(name), k.text, 14.sp, weight = FontWeight.SemiBold)
                            T(stringResource(sub), k.muted, 12.sp)
                        }
                        T(amount, if (i == 1) k.primary else k.text, 14.sp, weight = FontWeight.SemiBold)
                    }
                }
            }
            Fails(k[Part.TEXT], k[Part.SURFACE])
        }
        Spacer(Modifier.weight(1f))
        BottomBar(k, listOf(Icons.Outlined.Home, Icons.Outlined.Payments, Icons.Outlined.Explore, Icons.Outlined.Person), listOf(R.string.demo_tab_home, R.string.demo_tab_pay, R.string.demo_tab_explore, R.string.demo_tab_me), 0)
    }
}

/** A conversation: the person's bar, bubbles both ways, a photo, someone typing and the box to write in. */
@Composable
private fun ChatDemo(k: Kit) {
    Column(Modifier.fillMaxSize().background(k.bg).k(k, Part.BACKGROUND)) {
        Column(Modifier.background(k.surface)) {
            Status(k.text)
            Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 14.dp, top = 2.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                I(Icons.AutoMirrored.Outlined.ArrowBack, k.text)
                Box(Modifier.padding(start = 8.dp)) {
                    Avatar("ML", k.accent, 36.dp)
                    Box(Modifier.align(Alignment.BottomEnd).size(11.dp).clip(CircleShape).background(k.surface).padding(2.dp).clip(CircleShape).background(k.primary))
                }
                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                    T(stringResource(R.string.demo_chat_name), k.text, 15.sp, weight = FontWeight.SemiBold)
                    T(stringResource(R.string.demo_chat_online), k.primary, 11.sp)
                }
                I(Icons.Outlined.Videocam, k.text); Spacer(Modifier.width(16.dp)); I(Icons.Outlined.Call, k.text)
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(k.line))
        }
        Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            T(stringResource(R.string.demo_chat_today), k.muted, 11.sp, Modifier.align(Alignment.CenterHorizontally).clip(RoundedCornerShape(10.dp)).background(k.surface).padding(horizontal = 10.dp, vertical = 3.dp))
            Bubble(k, R.string.demo_chat_m1, mine = false, time = "10:02")
            Box(Modifier.size(170.dp, 104.dp).clip(RoundedCornerShape(18.dp, 18.dp, 18.dp, 6.dp)).k(k, Part.ACCENT)) { Art(k.accent, k.primary, Modifier.fillMaxSize(), 0.5f) }
            Bubble(k, R.string.demo_chat_m2, mine = true, time = "10:04")
            Bubble(k, R.string.demo_chat_m3, mine = true, time = "10:04")
            Row(Modifier.clip(RoundedCornerShape(18.dp)).background(k.surface).padding(horizontal = 14.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (a in listOf(1f, 0.7f, 0.4f)) Box(Modifier.size(7.dp).clip(CircleShape).background(k.muted.copy(alpha = a)))
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(22.dp)).background(k.surface).k(k, Part.SURFACE, RoundedCornerShape(22.dp)).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                I(Icons.Outlined.Add, k.muted)
                T(stringResource(R.string.demo_chat_hint), k.muted, 14.sp, Modifier.weight(1f).padding(start = 8.dp))
                I(Icons.Outlined.AttachFile, k.muted, 20.dp)
            }
            Box(Modifier.padding(start = 8.dp).size(44.dp).clip(CircleShape).background(k.primary).k(k, Part.PRIMARY, CircleShape), contentAlignment = Alignment.Center) {
                I(Icons.AutoMirrored.Outlined.Send, k.onPrimary, 20.dp)
            }
        }
    }
}

@Composable
private fun ColumnScope.Bubble(k: Kit, text: Int, mine: Boolean, time: String) {
    val shape = if (mine) RoundedCornerShape(18.dp, 18.dp, 6.dp, 18.dp) else RoundedCornerShape(18.dp, 18.dp, 18.dp, 6.dp)
    val fill = if (mine) k.primary else k.surface
    val ink = if (mine) k.onPrimary else k.text
    Box(Modifier.align(if (mine) Alignment.End else Alignment.Start).widthIn(max = 230.dp)) {
        Column(Modifier.clip(shape).background(fill).k(k, if (mine) Part.PRIMARY else Part.SURFACE, shape).padding(start = 12.dp, end = 10.dp, top = 8.dp, bottom = 6.dp)) {
            T(stringResource(text), ink, 14.sp, Modifier.k(k, if (mine) Part.ON_PRIMARY else Part.TEXT), line = 19.sp)
            Row(Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                T(time, ink.copy(alpha = 0.65f), 10.sp)
                if (mine) I(Icons.Outlined.Check, ink.copy(alpha = 0.75f), 12.dp, Modifier.padding(start = 2.dp))
            }
        }
        if (mine) Fails(k[Part.ON_PRIMARY], k[Part.PRIMARY]) else Fails(k[Part.TEXT], k[Part.SURFACE])
    }
}

/** A product's website on a phone: the browser's bar, the site's nav, the big promise, buttons, proof and a feature. */
@Composable
private fun SiteDemo(k: Kit) {
    Column(Modifier.fillMaxSize().background(k.bg).k(k, Part.BACKGROUND)) {
        // The browser around the site, in its own quiet greys.
        Column(Modifier.background(lerp(k.surface, k.text, 0.04f))) {
            Status(k.text)
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).height(34.dp).clip(RoundedCornerShape(17.dp)).background(k.text.copy(alpha = 0.07f)).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    I(Icons.Outlined.Lock, k.muted, 13.dp)
                    T("northwind.app", k.text, 13.sp, Modifier.padding(start = 6.dp))
                }
                Box(Modifier.padding(start = 10.dp).size(22.dp).border(1.5.dp, k.text, RoundedCornerShape(5.dp)), contentAlignment = Alignment.Center) { T("3", k.text, 11.sp, weight = FontWeight.Bold) }
                I(Icons.Outlined.MoreVert, k.text, 20.dp, Modifier.padding(start = 6.dp))
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(22.dp).clip(SquircleShape(7.dp, scaled = false)).background(k.accent).k(k, Part.ACCENT)) {
                Box(Modifier.align(Alignment.Center).size(9.dp).clip(CircleShape).background(k.onAccent))
            }
            T(stringResource(R.string.demo_site_brand), k.text, 16.sp, Modifier.padding(start = 8.dp).weight(1f), weight = FontWeight.Bold)
            I(Icons.Outlined.Menu, k.text)
        }
        Column(Modifier.padding(horizontal = 20.dp)) {
            Row(Modifier.padding(top = 10.dp).clip(RoundedCornerShape(14.dp)).background(k.soft).padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                T(stringResource(R.string.demo_site_badge), k.primary, 11.sp, weight = FontWeight.SemiBold)
                I(Icons.AutoMirrored.Outlined.ArrowForward, k.primary, 12.dp, Modifier.padding(start = 4.dp))
            }
            Box(Modifier.padding(top = 14.dp)) {
                Text(
                    androidx.compose.ui.text.buildAnnotatedString {
                        append(stringResource(R.string.demo_site_head1))
                        withStyle(androidx.compose.ui.text.SpanStyle(color = k.accent)) { append(stringResource(R.string.demo_site_head2)) }
                        append(stringResource(R.string.demo_site_head3))
                    },
                    Modifier.k(k, Part.TEXT), color = k.text, style = style(31.sp, FontWeight.ExtraBold, 35.sp, spacing = (-0.6).sp),
                )
                Fails(k[Part.TEXT], k[Part.BACKGROUND], large = true)
            }
            T(stringResource(R.string.demo_site_sub), k.muted, 14.sp, Modifier.padding(top = 10.dp), line = 20.sp)
            Row(Modifier.padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton(k, R.string.demo_site_start, height = 44.dp)
                Box(Modifier.height(44.dp).clip(RoundedCornerShape(22.dp)).border(1.dp, k.text.copy(alpha = 0.2f), RoundedCornerShape(22.dp)).padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
                    T(stringResource(R.string.demo_site_demo), k.text, 14.sp, weight = FontWeight.SemiBold)
                }
            }
            T(stringResource(R.string.demo_site_nocard), k.muted, 11.sp, Modifier.padding(top = 8.dp))
            T(stringResource(R.string.demo_site_proof), k.muted, 11.sp, Modifier.padding(top = 16.dp), spacing = 0.5.sp)
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                for (w in listOf(52, 40, 58, 46)) Box(Modifier.size(w.dp, 12.dp).clip(RoundedCornerShape(3.dp)).background(k.text.copy(alpha = 0.22f)))
            }
            Box(Modifier.padding(top = 18.dp)) {
                Row(Modifier.fillMaxWidth().clip(SquircleShape(18.dp, scaled = false)).background(k.surface).border(1.dp, k.line, SquircleShape(18.dp, scaled = false)).k(k, Part.SURFACE, SquircleShape(18.dp, scaled = false)).padding(14.dp)) {
                    Box(Modifier.size(36.dp).clip(SquircleShape(10.dp, scaled = false)).background(lerp(k.accent, k.surface, 0.8f)), contentAlignment = Alignment.Center) { I(Icons.Outlined.Bolt, k.accent, 20.dp) }
                    Column(Modifier.padding(start = 12.dp)) {
                        T(stringResource(R.string.demo_site_feature), k.text, 14.sp, weight = FontWeight.Bold)
                        T(stringResource(R.string.demo_site_feature_sum), k.muted, 12.sp, line = 17.sp)
                    }
                }
                Fails(k[Part.TEXT], k[Part.SURFACE])
            }
        }
    }
}

/** A food delivery home: the address, search, an offer, kinds of food and a restaurant. */
@Composable
private fun FoodDemo(k: Kit) {
    Column(Modifier.fillMaxSize().background(k.bg).k(k, Part.BACKGROUND)) {
        Status(k.text)
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                T(stringResource(R.string.demo_food_to), k.muted, 11.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    I(Icons.Outlined.LocationOn, k.primary, 16.dp)
                    T(stringResource(R.string.demo_food_home), k.text, 15.sp, Modifier.padding(start = 2.dp), weight = FontWeight.Bold)
                }
            }
            Avatar("JD", k.soft, 34.dp)
        }
        Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().height(44.dp).clip(RoundedCornerShape(22.dp)).background(k.surface).border(1.dp, k.line, RoundedCornerShape(22.dp)).k(k, Part.SURFACE, RoundedCornerShape(22.dp)).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            I(Icons.Outlined.Search, k.muted, 20.dp)
            T(stringResource(R.string.demo_food_search), k.muted, 13.sp, Modifier.weight(1f).padding(start = 8.dp))
            I(Icons.Outlined.Tune, k.text, 20.dp)
        }
        Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().height(108.dp).clip(SquircleShape(20.dp, scaled = false)).background(k.accent).k(k, Part.ACCENT, SquircleShape(20.dp, scaled = false))) {
            Art(lerp(k.accent, Color.White, 0.2f), lerp(k.primary, k.accent, 0.4f), Modifier.align(Alignment.CenterEnd).offset(x = 30.dp).size(130.dp).clip(CircleShape))
            Column(Modifier.padding(16.dp).fillMaxWidth(0.62f)) {
                T(stringResource(R.string.demo_food_offer), k.onAccent, 18.sp, weight = FontWeight.ExtraBold, line = 21.sp)
                T(stringResource(R.string.demo_food_order), k.accent, 11.sp, Modifier.padding(top = 8.dp).clip(RoundedCornerShape(12.dp)).background(k.onAccent).padding(horizontal = 10.dp, vertical = 4.dp), weight = FontWeight.Bold)
            }
        }
        Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((i, label) in listOf(R.string.demo_food_all, R.string.demo_food_pizza, R.string.demo_food_sushi, R.string.demo_food_vegan).withIndex()) {
                val on = i == 0
                T(stringResource(label), if (on) k.onPrimary else k.text, 13.sp, Modifier.clip(RoundedCornerShape(16.dp)).background(if (on) k.primary else k.surface).border(1.dp, if (on) k.primary else k.line, RoundedCornerShape(16.dp)).k(k, if (on) Part.PRIMARY else Part.SURFACE, RoundedCornerShape(16.dp)).padding(horizontal = 14.dp, vertical = 7.dp), weight = FontWeight.SemiBold)
            }
        }
        SectionTitle(k, R.string.demo_food_popular, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        Box(Modifier.padding(horizontal = 16.dp)) {
            Column(Modifier.fillMaxWidth().clip(SquircleShape(18.dp, scaled = false)).background(k.surface).k(k, Part.SURFACE, SquircleShape(18.dp, scaled = false))) {
                Box(Modifier.fillMaxWidth().height(92.dp)) {
                    Art(lerp(k.accent, k.bg, 0.3f), lerp(k.primary, k.text, 0.2f), Modifier.fillMaxSize(), 0.4f)
                    Box(Modifier.align(Alignment.TopEnd).padding(8.dp).size(30.dp).clip(CircleShape).background(k.surface), contentAlignment = Alignment.Center) { I(Icons.Outlined.FavoriteBorder, k.text, 16.dp) }
                    T(stringResource(R.string.demo_food_free), k.onPrimary, 10.sp, Modifier.align(Alignment.BottomStart).padding(8.dp).clip(RoundedCornerShape(6.dp)).background(k.primary).padding(horizontal = 6.dp, vertical = 2.dp), weight = FontWeight.Bold)
                }
                Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                    T(stringResource(R.string.demo_food_place), k.text, 15.sp, weight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        I(Icons.Outlined.Star, k.accent, 14.dp)
                        T("4.7", k.text, 12.sp, Modifier.padding(start = 3.dp), weight = FontWeight.SemiBold)
                        T(stringResource(R.string.demo_food_meta), k.muted, 12.sp, Modifier.padding(start = 4.dp), maxLines = 1)
                    }
                }
            }
            Fails(k[Part.TEXT], k[Part.SURFACE])
        }
        Spacer(Modifier.weight(1f))
        BottomBar(k, listOf(Icons.Outlined.Home, Icons.Outlined.Search, Icons.Outlined.ShoppingCart, Icons.Outlined.Person), listOf(R.string.demo_tab_home, R.string.demo_tab_search, R.string.demo_tab_orders, R.string.demo_tab_me), 0)
    }
}

/** An activity dashboard: rings for the day's goals, two numbers, the week as bars and a workout. */
@Composable
private fun FitnessDemo(k: Kit) {
    val third = lerp(k.primary, k.accent, 0.5f)
    Column(Modifier.fillMaxSize().background(k.bg).k(k, Part.BACKGROUND)) {
        Status(k.text)
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                T(stringResource(R.string.demo_fit_date), k.muted, 12.sp)
                Box {
                    T(stringResource(R.string.demo_fit_title), k.text, 24.sp, Modifier.k(k, Part.TEXT), weight = FontWeight.Bold)
                    Fails(k[Part.TEXT], k[Part.BACKGROUND], large = true)
                }
            }
            Row(Modifier.clip(RoundedCornerShape(14.dp)).background(lerp(k.accent, k.bg, 0.82f)).padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                I(Icons.Outlined.LocalFireDepartment, k.accent, 14.dp)
                T(stringResource(R.string.demo_fit_streak), k.text, 11.sp, Modifier.padding(start = 3.dp), weight = FontWeight.SemiBold)
            }
            Avatar("RS", k.accent, 36.dp, Modifier.padding(start = 8.dp))
        }
        Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth().clip(SquircleShape(22.dp, scaled = false)).background(k.surface).k(k, Part.SURFACE, SquircleShape(22.dp, scaled = false)).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(112.dp).k(k, Part.PRIMARY, CircleShape)) {
                val w = 11.dp.toPx()
                for ((i, pair) in listOf(k.primary to 0.72f, k.accent to 0.55f, third to 0.88f).withIndex()) {
                    val inset = w / 2 + i * (w + 3.dp.toPx())
                    val sz = Size(size.width - inset * 2, size.height - inset * 2)
                    drawArc(pair.first.copy(alpha = 0.18f), 0f, 360f, false, Offset(inset, inset), sz, style = Stroke(w))
                    drawArc(pair.first, -90f, 360f * pair.second, false, Offset(inset, inset), sz, style = Stroke(w, cap = StrokeCap.Round))
                }
            }
            Column(Modifier.padding(start = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((colour, label, value) in listOf(Triple(k.primary, R.string.demo_fit_move, "420/600"), Triple(k.accent, R.string.demo_fit_exercise, "22/40"), Triple(third, R.string.demo_fit_stand, "8/9"))) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(colour))
                            T(stringResource(label), k.muted, 11.sp, Modifier.padding(start = 6.dp))
                        }
                        T(value, k.text, 15.sp, weight = FontWeight.Bold)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((icon, label, value) in listOf(Triple(Icons.Outlined.DirectionsRun, R.string.demo_fit_steps, "8,432"), Triple(Icons.Outlined.LocalFireDepartment, R.string.demo_fit_burn, "1,860"))) {
                Column(Modifier.weight(1f).clip(SquircleShape(18.dp, scaled = false)).background(k.surface).padding(12.dp)) {
                    I(icon, k.primary, 20.dp)
                    T(value, k.text, 20.sp, Modifier.padding(top = 6.dp), weight = FontWeight.Bold)
                    T(stringResource(label), k.muted, 11.sp)
                }
            }
        }
        Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(SquircleShape(18.dp, scaled = false)).background(k.surface).padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                T(stringResource(R.string.demo_fit_week), k.text, 13.sp, Modifier.weight(1f), weight = FontWeight.SemiBold)
                T(stringResource(R.string.demo_fit_delta), k.primary, 11.sp, Modifier.clip(RoundedCornerShape(8.dp)).background(k.soft).padding(horizontal = 6.dp, vertical = 2.dp), weight = FontWeight.SemiBold)
            }
            Row(Modifier.fillMaxWidth().height(70.dp).padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                for ((i, h) in listOf(0.5f, 0.8f, 0.35f, 0.95f, 0.6f, 0.75f, 0.42f).withIndex()) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.width(18.dp).height(52.dp).clip(RoundedCornerShape(6.dp)).background(k.text.copy(alpha = 0.07f)), contentAlignment = Alignment.BottomCenter) {
                            Box(Modifier.fillMaxWidth().fillMaxHeight(h).clip(RoundedCornerShape(6.dp)).background(if (i == 6) k.accent else k.primary))
                        }
                        T(listOf("M", "T", "W", "T", "F", "S", "S")[i], if (i == 6) k.text else k.muted, 10.sp, Modifier.padding(top = 3.dp), weight = if (i == 6) FontWeight.Bold else null)
                    }
                }
            }
        }
        Row(Modifier.padding(16.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(k.soft), contentAlignment = Alignment.Center) { I(Icons.Outlined.DirectionsRun, k.primary, 20.dp) }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                T(stringResource(R.string.demo_fit_run), k.text, 14.sp, weight = FontWeight.SemiBold)
                T(stringResource(R.string.demo_fit_run_sub), k.muted, 12.sp)
            }
            T("32:10", k.text, 14.sp, weight = FontWeight.SemiBold)
        }
    }
}

/** An inbox: search, the list with unread mail in bold, and the button to write. */
@Composable
private fun MailDemo(k: Kit) {
    Box(Modifier.fillMaxSize().background(k.bg).k(k, Part.BACKGROUND)) {
        Column(Modifier.fillMaxSize()) {
            Status(k.text)
            Row(Modifier.padding(horizontal = 14.dp, vertical = 6.dp).fillMaxWidth().height(46.dp).clip(RoundedCornerShape(23.dp)).background(k.surface).k(k, Part.SURFACE, RoundedCornerShape(23.dp)).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                I(Icons.Outlined.Menu, k.text, 20.dp)
                T(stringResource(R.string.demo_mail_search), k.muted, 14.sp, Modifier.weight(1f).padding(start = 12.dp))
                Avatar("A", k.accent, 28.dp)
            }
            T(stringResource(R.string.demo_mail_inbox), k.muted, 11.sp, Modifier.padding(start = 18.dp, top = 10.dp, bottom = 4.dp), weight = FontWeight.SemiBold, spacing = 0.6.sp)
            val mail = listOf(
                Triple(R.string.demo_mail_f1, R.string.demo_mail_s1, "9:12"), Triple(R.string.demo_mail_f2, R.string.demo_mail_s2, "8:40"),
                Triple(R.string.demo_mail_f3, R.string.demo_mail_s3, "Yesterday"), Triple(R.string.demo_mail_f4, R.string.demo_mail_s4, "Mon"),
                Triple(R.string.demo_mail_f5, R.string.demo_mail_s5, "Nov 21"),
            )
            mail.forEachIndexed { i, (from, subject, time) ->
                val unread = i < 2
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)) {
                    val name = stringResource(from)
                    Avatar(name.take(1), listOf(k.primary, k.accent, k.soft, lerp(k.accent, k.bg, 0.5f), k.text.copy(alpha = 0.25f))[i], 38.dp)
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            T(name, k.text, 14.sp, Modifier.weight(1f), weight = if (unread) FontWeight.Bold else null, maxLines = 1)
                            T(time, if (unread) k.primary else k.muted, 11.sp, weight = if (unread) FontWeight.Bold else null)
                        }
                        Box {
                            T(stringResource(subject), if (unread) k.text else k.muted, 13.sp, Modifier.k(k, Part.TEXT), weight = if (unread) FontWeight.SemiBold else null, maxLines = 1)
                            if (i == 0) Fails(k[Part.TEXT], k[Part.BACKGROUND])
                        }
                        T(stringResource(R.string.demo_mail_snippet), k.muted, 12.sp, maxLines = 1)
                        if (i == 0) Row(Modifier.padding(top = 4.dp).clip(RoundedCornerShape(8.dp)).border(1.dp, k.line, RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            I(Icons.Outlined.AttachFile, k.muted, 12.dp)
                            T("invoice.pdf", k.text, 11.sp, Modifier.padding(start = 4.dp))
                        }
                    }
                }
            }
        }
        Box(Modifier.align(Alignment.BottomEnd).padding(16.dp)) {
            Row(Modifier.height(52.dp).clip(SquircleShape(16.dp, scaled = false)).background(k.primary).k(k, Part.PRIMARY, SquircleShape(16.dp, scaled = false)).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                I(Icons.Outlined.Edit, k.onPrimary, 20.dp)
                T(stringResource(R.string.demo_mail_compose), k.onPrimary, 14.sp, Modifier.padding(start = 10.dp).k(k, Part.ON_PRIMARY), weight = FontWeight.SemiBold)
            }
            Fails(k[Part.ON_PRIMARY], k[Part.PRIMARY])
        }
    }
}

/** A reading view: progress, the kind of story, a headline, the byline, a picture and the text with a pull quote. */
@Composable
private fun ArticleDemo(k: Kit) {
    Column(Modifier.fillMaxSize().background(k.bg).k(k, Part.BACKGROUND)) {
        Status(k.text)
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            I(Icons.AutoMirrored.Outlined.ArrowBack, k.text)
            Spacer(Modifier.weight(1f))
            I(Icons.Outlined.Bookmark, k.text); Spacer(Modifier.width(16.dp)); I(Icons.Outlined.Share, k.text); Spacer(Modifier.width(16.dp)); I(Icons.Outlined.MoreVert, k.text)
        }
        Box(Modifier.fillMaxWidth().height(3.dp).background(k.line)) { Box(Modifier.fillMaxWidth(0.3f).fillMaxHeight().background(k.primary).k(k, Part.PRIMARY)) }
        Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            T(stringResource(R.string.demo_article_kind), k.accent, 11.sp, Modifier.k(k, Part.ACCENT), weight = FontWeight.Bold, spacing = 1.2.sp)
            Box(Modifier.padding(top = 6.dp)) {
                T(stringResource(R.string.demo_article_title), k.text, 25.sp, Modifier.k(k, Part.TEXT), weight = FontWeight.Bold, line = 30.sp)
                Fails(k[Part.TEXT], k[Part.BACKGROUND], large = true)
            }
            Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar("SR", k.accent, 32.dp)
                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                    T(stringResource(R.string.demo_article_author), k.text, 13.sp, weight = FontWeight.SemiBold)
                    T(stringResource(R.string.demo_article_meta), k.muted, 11.sp)
                }
                T(stringResource(R.string.demo_article_follow), k.primary, 12.sp, Modifier.clip(RoundedCornerShape(14.dp)).border(1.dp, k.primary, RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 5.dp), weight = FontWeight.SemiBold)
            }
            Box(Modifier.padding(top = 14.dp).fillMaxWidth().height(124.dp).clip(SquircleShape(16.dp, scaled = false)).k(k, Part.SURFACE)) { Art(k.surface, lerp(k.accent, k.surface, 0.3f), Modifier.fillMaxSize(), 0.6f) }
            T(stringResource(R.string.demo_article_caption), k.muted, 11.sp, Modifier.padding(top = 6.dp), italic = true)
            Box(Modifier.padding(top = 12.dp)) {
                T(stringResource(R.string.demo_article_body), k.text, 15.sp, line = 23.sp, maxLines = 3)
                Fails(k[Part.TEXT], k[Part.BACKGROUND])
            }
            Row(Modifier.padding(top = 12.dp).height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
                Box(Modifier.width(3.dp).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(k.accent))
                T(stringResource(R.string.demo_article_quote), k.text, 16.sp, Modifier.padding(start = 12.dp), italic = true, line = 22.sp, weight = FontWeight.Medium)
            }
        }
    }
}

/** A profile: a banner in the primary, the person, their numbers and settings rows. */
@Composable
private fun ProfileDemo(k: Kit) {
    Column(Modifier.fillMaxSize().background(k.bg).k(k, Part.BACKGROUND)) {
        Box(Modifier.fillMaxWidth().height(150.dp)) {
            Box(Modifier.fillMaxWidth().height(112.dp).background(Brush.linearGradient(listOf(k.primary, lerp(k.primary, k.accent, 0.5f)))).k(k, Part.PRIMARY, RoundedCornerShape(0.dp))) {
                Column { Status(k.onPrimary) }
                Row(Modifier.align(Alignment.TopEnd).padding(top = 34.dp, end = 14.dp)) { I(Icons.Outlined.MoreVert, k.onPrimary) }
            }
            Box(Modifier.align(Alignment.BottomStart).padding(start = 18.dp).size(80.dp).clip(CircleShape).background(k.bg).padding(4.dp)) {
                Avatar("RA", k.accent, 72.dp, Modifier.k(k, Part.ACCENT, CircleShape))
            }
        }
        Column(Modifier.padding(horizontal = 18.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Box {
                        T(stringResource(R.string.pg_profile_name), k.text, 20.sp, Modifier.k(k, Part.TEXT), weight = FontWeight.Bold)
                        Fails(k[Part.TEXT], k[Part.BACKGROUND], large = true)
                    }
                    T(stringResource(R.string.demo_profile_handle), k.muted, 13.sp)
                }
                PrimaryButton(k, R.string.demo_article_follow, height = 38.dp)
            }
            T(stringResource(R.string.demo_profile_bio), k.text, 13.sp, Modifier.padding(top = 8.dp), line = 18.sp)
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                for ((n, label) in listOf("248" to R.string.demo_profile_posts, "12.4k" to R.string.demo_profile_followers, "310" to R.string.demo_profile_following)) {
                    Column { T(n, k.text, 16.sp, weight = FontWeight.Bold); T(stringResource(label), k.muted, 11.sp) }
                }
            }
        }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp).clip(SquircleShape(18.dp, scaled = false)).background(k.surface).k(k, Part.SURFACE, SquircleShape(18.dp, scaled = false))) {
            for ((i, pair) in listOf(Icons.Outlined.Notifications to R.string.pg_profile_row1, Icons.Outlined.Lock to R.string.pg_profile_row2, Icons.Outlined.Payments to R.string.pg_profile_row3).withIndex()) {
                if (i > 0) Box(Modifier.padding(start = 52.dp).fillMaxWidth().height(1.dp).background(k.line))
                Row(Modifier.padding(horizontal = 14.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                    I(pair.first, k.primary, 20.dp)
                    Box(Modifier.weight(1f).padding(start = 16.dp)) {
                        T(stringResource(pair.second), k.text, 14.sp)
                        if (i == 0) Fails(k[Part.TEXT], k[Part.SURFACE])
                    }
                    if (i == 0) Box(Modifier.width(36.dp).height(20.dp).clip(CircleShape).background(k.primary)) { Box(Modifier.align(Alignment.CenterEnd).padding(3.dp).size(14.dp).clip(CircleShape).background(k.onPrimary)) }
                    else I(Icons.AutoMirrored.Outlined.ArrowForward, k.muted, 16.dp)
                }
            }
        }
    }
}
