#!/usr/bin/env python3
"""
Copies the phone's theme, pickers and screens into shared/src/ported for the desktop and web apps, with
each Android call swapped for what shared/src/commonMain puts in its place.

    python3 shared/tools/port_ui.py          rewrite the copies
    python3 shared/tools/port_ui.py --check  fail if they are out of date

Every edit must match the phone's source the number of times it says, so a change there stops
the script rather than being lost. Change the phone's file or the edits here, never the copy.
"""
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
OUT = ROOT / "shared/src/ported/kotlin"
KIT = "ui/kit/src/main/java/com/wasimaster/wmchroma/ui/kit/"
PICK = "ui/pickers/src/main/java/com/wasimaster/wmchroma/ui/pickers/"
APP = "app/src/main/java/com/wasimaster/wmchroma/"
SETTINGS = "vendor/wm-suite/settings-ui/src/main/java/com/wasimaster/wmsuite/settings/"
SUITE = "vendor/wm-suite/theme/src/main/java/com/wasimaster/wmsuite/theme/"
PLATFORM = "com.wasimaster.wmchroma.engine.platform."


def swap(old, new, count=1):
    def run(s, name):
        if s.count(old) != count:
            sys.exit(f"{name}: expected {count} of this, found {s.count(old)}:\n{old}")
        return s.replace(old, new)
    return run


def drop(start, end):
    """Cuts from [start] up to [end], each found exactly once from there."""
    def run(s, name):
        if s.count(start) != 1 or end not in s[s.index(start):]:
            sys.exit(f"{name}: cannot find the part from:\n{start}\nto:\n{end}")
        i = s.index(start)
        return s[:i] + s[s.index(end, i):]
    return run


def add(name):
    """Imports [name], unless it already is."""
    def run(s, path):
        line = f"import {name}\n"
        return s if line in s else s.replace("\nimport ", "\n" + line + "import ", 1)
    return run


def only(start, end, *imports):
    """Keeps the package line and the part from [start] through the first [end] after it, under [imports]."""
    def run(s, name):
        if s.count(start) != 1 or end not in s[s.index(start):]:
            sys.exit(f"{name}: cannot find the part from:\n{start}\nto:\n{end}")
        package = next(l for l in s.split("\n") if l.startswith("package "))
        i = s.index(start)
        head = package + "\n\n" + "".join(f"import {n}\n" for n in imports) + ("\n" if imports else "")
        return head + s[i:s.index(end, i) + len(end)]
    return run


def end_at(marker):
    def run(s, name):
        if s.count(marker) != 1:
            sys.exit(f"{name}: expected one:\n{marker}")
        return s[:s.index(marker)].rstrip() + "\n"
    return run


CANVAS = "drawContext.canvas.nativeCanvas"
FILES = {
    KIT + "DragLayer.kt": [],
    KIT + "Squircle.kt": [],
    KIT + "Swatch.kt": [
        # take() is given nowMillis(). A press's own time may be on another clock here, so it only
        # says which press a spot belongs to, and how long ago that was is counted from here.
        swap("        at = uptime\n", "        at = nowMillis()\n"),
    ],
    # Reading the system's own setting is commonMain's SystemMotion.kt.
    KIT + "Motion.kt": [end_at("fun Context.systemAnimationsOff()")],
    KIT + "ChromaTheme.kt": [
        swap("    val view = LocalView.current\n", ""),
        # Status and navigation bar icons: there are none.
        drop("    if (applyToWindow && !view.isInEditMode) {", "    val density = LocalDensity.current\n"),
        swap("fun ChromaTheme(look: LookSpec, applyToWindow: Boolean = true, content", "fun ChromaTheme(look: LookSpec, content"),
        # The system's wallpaper colours are Android's; the seed stands in for them.
        swap("    val dynamic = look.look == Look.WALLPAPER && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S\n", ""),
        swap("dynamicColor = dynamic, ", ""),
    ],
    PICK + "AreaHandoff.kt": [],
    PICK + "Bubble.kt": [],
    PICK + "GridPicker.kt": [],
    PICK + "WheelView.kt": [],
    PICK + "ChannelSlider.kt": [
        # Escape already closes the field, and there is no on-screen keyboard to watch.
        swap("    BackHandler { end(keep = false) }\n", ""),
        swap("    val keyboard = WindowInsets.ime\n    val density = LocalDensity.current\n    LaunchedEffect(Unit) {\n        focus.requestFocus()\n"
             "        // The first Back only hides the keyboard and never reaches the app, so its going is the sign.\n"
             "        var up = false\n        snapshotFlow { keyboard.getBottom(density) > 0 }.collect { if (it) up = true else if (up) end(keep = false) }\n    }\n",
             "    LaunchedEffect(Unit) { focus.requestFocus() }\n"),
    ],
    PICK + "PlaneView.kt": [
        swap("if (android.os.Build.VERSION.SDK_INT >= 33) PlaneShader.make() else null", "PlaneShader.make()"),
        swap("g: PlaneShader): android.graphics.Paint {", "g: PlaneShader): Paint {"),
        swap(CANVAS + ".drawRect(0f, 0f, size.width", "drawContext.canvas.drawRect(0f, 0f, size.width"),
        swap(CANVAS + ".drawPath(clip.asAndroidPath(), gpuPaint(now, gpu))", "drawContext.canvas.drawPath(clip, gpuPaint(now, gpu))"),
        swap("    val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG).apply { this.alpha = (alpha * 255).roundToInt().coerceIn(0, 255) }\n", ""),
        swap(CANVAS + ".drawBitmapMesh(im.bitmap.asAndroidBitmap(), 1, MESH_ROWS, mesh, 0, null, 0, paint)", "drawMesh(im.bitmap, 1, MESH_ROWS, mesh, alpha)"),
        swap('"%.1f×".format(window.zoom)', 'fixed(window.zoom.toDouble(), 1) + "×"'),
        swap("words.zoomed.format(window.zoom)", "com.wasimaster.wmchroma.res.fill(words.zoomed, arrayOf(fixed(window.zoom.toDouble(), 1)))"),
    ],
    PICK + "SliceView.kt": [
        swap("if (android.os.Build.VERSION.SDK_INT >= 33) SliceShader.make() else null", "SliceShader.make()"),
        swap("g: SliceShader): android.graphics.Paint {", "g: SliceShader): Paint {"),
        swap(CANVAS + ".drawRect(0f, 0f, w, h", "drawContext.canvas.drawRect(0f, 0f, w, h"),
        swap(CANVAS + ".drawPath(clip.asAndroidPath(), gpuPaint(now, gpu))", "drawContext.canvas.drawPath(clip, gpuPaint(now, gpu))"),
    ],
    PICK + "GamutModel.kt": [
        swap("java.lang.Float.floatToIntBits(d + 64f)", "(d + 64f).toBits()"),
        drop("                val native = " + CANVAS, "                // The cuts, in two passes"),
        swap("                m.project(camera)\n", "                m.project(camera)\n                drawTriangles(m.xy, m.colours, m.indices)\n"),
        # The half-size picture stood in for triangles before Android 10.
        drop("/** A picture to draw the hills into where", "/**\n * The three graphs' cuts"),
        drop("    val paint = remember { android.graphics.Paint(", "    val pinFill = "),
        swap('"%.1f×".format(zoom)', 'fixed(zoom.toDouble(), 1) + "×"'),
    ],
    "prefs/src/main/java/com/wasimaster/wmchroma/prefs/Settings.kt": [
        swap('class PrefStore(context: Context, val registry: SettingsRegistry, name: String = "prefs") {\n'
             "    private val sp: SharedPreferences = context.getSharedPreferences(name, Context.MODE_PRIVATE)\n",
             "class PrefStore(store: KeyValueStore, val registry: SettingsRegistry) {\n"
             "    private val sp = SharedPreferences(store)\n"),
    ],
    APP + "settings/S.kt": [
        # Two significant digits: from 0.5 to 2, that is two decimals below 1 and one from there up.
        swap('"%.2g×".format(it)', 'fixed(it.toDouble(), if (it < 1f) 2 else 1) + "×"'),
    ],
    APP + "settings/Looks.kt": [],
    APP + "state/Session.kt": [],
    APP + "state/Steps.kt": [],
    APP + "ui/files/BrandIcons.kt": [],
    APP + "ui/lab/LabColours.kt": [],
    **{APP + f"ui/lab/{n}.kt": [] for n in (
        "BlendTools", "ChartSamples", "ChartScreen", "ChartSheets", "ChartStage", "CodeThemeScreen", "ContrastPartners", "ContrastScreen",
        "DailyScreen", "FixClashes", "GameScreen", "GamutScreen", "GradientSheets", "GradientStage", "Guides", "HarmonyScreen",
        "LabReplace", "LabScreen", "LabTours", "MixScreen", "MoreGames", "PinnedResult", "PlaygroundDemos", "PlaygroundScreen", "PlaygroundShuffle",
        "ScaleScreen", "ToolParts", "TrySheet", "VisionAll", "VisionClashes", "VisionScreen",
        "WallpaperSize",
    )},
    APP + "ui/lab/ColourChooser.kt": [
        # A photo and the screen; there is no live camera here.
        swap("private enum class Live { CAMERA, PHOTO }", "private enum class Live { PHOTO }"),
        swap("    // Swiped to another tab, the camera stops; a photo stays for when the tab is back.\n"
             "    LaunchedEffect(active) { if (!active && live == Live.CAMERA) live = null }\n", ""),
        drop("        live == Live.CAMERA -> InlineCamera(", "        live == Live.PHOTO && shot != null"),
        swap('                CaptureButton(Icons.Outlined.PhotoCamera, R.string.capture_camera) { live = Live.CAMERA }\n', ""),
        drop("    fun go(route: String?) {", "    val shot = photo\n"),
        swap("    val shot = photo\n",
             "    fun fromScreen() {\n        host.scope.launch {\n"
             "            com.wasimaster.wmchroma.ui.capture.captureScreen(host, { route -> host.collecting = Collect(key, title); onLeave(); open(route) }) { c -> choose(c); caught(c, Source.SCREEN) }\n"
             "        }\n    }\n    val shot = photo\n"),
        swap("if (Build.VERSION.SDK_INT >= 26) CaptureButton(Icons.Outlined.Colorize, R.string.capture_screen) { go(null) }",
             "if (com.wasimaster.wmchroma.Wiring.platform.capturesScreen) CaptureButton(Icons.Outlined.Colorize, R.string.capture_screen) { fromScreen() }"),
    ],
    APP + "ui/lab/CompareScreen.kt": [
        swap("Math.round(dh).toInt()", "dh.roundToInt()"),
        add("kotlin.math.roundToInt"),
    ],
    APP + "ui/lab/ContrastSystemView.kt": [
        swap("title.format(if (row.hue == null) grey else Formats.Hex.write(ask.colours[row.from]), ground) to steps",
             "com.wasimaster.wmchroma.res.fill(title, arrayOf(if (row.hue == null) grey else Formats.Hex.write(ask.colours[row.from]), ground)) to steps"),
    ],
    APP + "ui/lab/DailyHexGame.kt": [
        # The lock keeps two threads' writes in order, and common code has none to take: whichever
        # ends last here may write the log one guess old, until the next guess writes it again.
        swap("synchronized(this) {\n        log ?:", "run {\n        log ?:"),
        swap("host.write { synchronized(this) { log?.let { host.store.sessionPut(KEY, it.text()) } } }", "host.write { log?.let { host.store.sessionPut(KEY, it.text()) } }"),
    ],
    APP + "ui/lab/EyeGames.kt": [
        swap('SurveyNames.parse(context.assets.open("xkcdnames.txt").use { it.readBytes() }.decodeToString())',
             'SurveyNames.parse(com.wasimaster.wmchroma.Wiring.platform.asset("xkcdnames.txt")!!.decodeToString())'),
    ],
    APP + "ui/lab/Games.kt": [
        drop("    val context = LocalContext.current\n    val manager = remember(context) { context.getSystemService(android.view.accessibility.AccessibilityManager::class.java) }",
             "    return on\n}"),
        swap("    return on\n}", "    return false\n}"),
    ],
    APP + "ui/lab/WheelGame.kt": [
        drop("    val context = LocalContext.current\n    val manager = remember(context)", "}\n\n/** A switch kept in the store"),
        swap("private fun rememberTouchExploration(): Boolean {\n", "private fun rememberTouchExploration(): Boolean {\n    return false\n"),
        swap("Math.floorMod(latest + step, 360)", "(latest + step).mod(360)"),
        swap("Math.floorMod((hueAt(p) + beside).roundToInt(), 360)", "(hueAt(p) + beside).roundToInt().mod(360)"),
    ],
    APP + "ui/lab/GeneratorModes.kt": [],
    APP + "ui/lab/GeneratorScreen.kt": [
        # Nothing to shake.
        swap("    val shakeOn = p[S.shake]\n    val latestRoll by rememberUpdatedState({ roll(); haptics.shake() })\n    ShakeListener(shakeOn) { latestRoll() }\n", ""),
        swap("stringResource(if (shakeOn) R.string.generate_or_shake else R.string.generate)", "stringResource(R.string.generate)"),
        drop("/** Calls [onShake] on a firm shake", "/**\n * The palette, which pulls down"),
    ],
    APP + "ui/lab/GradientScreen.kt": [
        swap('"    %.5ff to Color(0x%08X)".format(Locale.ROOT, it.at, it.colour.toArgb())', '"    " + fixed(it.at, 5) + "f to Color(0x" + hexDigits(it.colour.toArgb(), 8, upper = true) + ")"'),
        swap('"    %.3ff to Color(0x%08X)".format(Locale.ROOT, i / (n - 1.0), c.toArgb())', '"    " + fixed(i / (n - 1.0), 3) + "f to Color(0x" + hexDigits(c.toArgb(), 8, upper = true) + ")"'),
    ],
    # The photo's half of the sheet's capture tab; the camera's is the phone's.
    APP + "ui/lab/InlineCapture.kt": [
        drop("/**\n * The camera inside the colour chooser", "/**\n * A photo inside the colour chooser"),
    ],
    APP + "ui/lab/LabFrame.kt": [
        swap("androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp", "com.wasimaster.wmchroma.ui.common.LocalRoom.current.width"),
        drop("                    MenuEntry.Item(stringResource(R.string.lab_load_wallpaper)", "                    MenuEntry.Item(stringResource(R.string.lab_load_captured)"),
    ],
    APP + "ui/lab/MeshScreen.kt": [
        drop("/** Draws [t] into an Android canvas", "/** The mesh as a square PNG"),
        drop("    val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)", "/**\n * A mesh gradient: a grid"),
        swap("/**\n * A mesh gradient: a grid",
             "    return com.wasimaster.wmchroma.ui.files.drawPng(size, size) {\n"
             "        // Points dragged inward leave the edges uncovered; the nearest corner colour fills behind.\n"
             "        drawRect(Color(m.colours[0].toArgb()))\n        drawMesh(m.tessellate(32), size.toFloat(), size.toFloat())\n    }\n}\n\n"
             "private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawMesh(t: Tessellation, w: Float, h: Float) =\n"
             "    drawTriangles(FloatArray(t.xs.size * 2) { if (it % 2 == 0) t.xs[it / 2] * w else t.ys[it / 2] * h }, t.argb, t.indices)\n\n"
             "/**\n * A mesh gradient: a grid"),
        drop("                drawIntoCanvas { c ->\n", "                for (i in 0 until m.size) {\n                    val at = Offset("),
        swap("                for (i in 0 until m.size) {\n                    val at = Offset(",
             "                translate(inset, inset) {\n                    clipRect(0f, 0f, w, h) {\n"
             "                        drawRect(Color(m.colours[0].toArgb()), size = androidx.compose.ui.geometry.Size(w, h))\n                        drawMesh(tess, w, h)\n"
             "                    }\n                }\n                for (i in 0 until m.size) {\n                    val at = Offset("),
        add("androidx.compose.ui.graphics.drawscope.clipRect"),
        add("com.wasimaster.wmchroma.ui.pickers.drawTriangles"),
        add("androidx.compose.ui.graphics.drawscope.translate"),
        # A wallpaper is set on a phone.
        swap("                OutlinedButton(onClick = { asking = true }, shape = Corners.pill) { Text(stringResource(R.string.wall_set)) }\n", ""),
        swap("    var asking by remember { mutableStateOf(false) }\n", ""),
        drop("    if (asking) {\n        val done = ", "    val which = choosing\n"),
    ],
    APP + "ui/lab/PhonePreview.kt": [
        # No phone to read the apps of: the usual ones, by glyph.
        drop("/** An app as the home screen shows it", "/** The average colour of a part of [img]"),
        swap("/** The average colour of a part of [img]",
             "/** An app as the home screen shows it. */\n"
             "private class LauncherApp(val label: String, val glyph: androidx.compose.ui.graphics.vector.ImageVector, val tile: Color)\n\n"
             "private val DOCK = listOf(\n"
             "    LauncherApp(\"Phone\", Icons.Outlined.Smartphone, Color(0xFF2E7D32)), LauncherApp(\"Messages\", Icons.Outlined.Notifications, Color(0xFF1565C0)),\n"
             "    LauncherApp(\"Browser\", Icons.Outlined.Search, Color(0xFFEF6C00)), LauncherApp(\"Camera\", Icons.Outlined.PhotoCamera, Color(0xFF455A64)),\n)\n"
             "private val GRID = listOf(\n"
             "    LauncherApp(\"Gallery\", Icons.Outlined.PhotoLibrary, Color(0xFFAD1457)), LauncherApp(\"Chroma\", Icons.Outlined.Palette, Color(0xFFA4452C)),\n"
             "    LauncherApp(\"Notes\", Icons.Outlined.Edit, Color(0xFFF9A825)), LauncherApp(\"Settings\", Icons.Outlined.Settings, Color(0xFF546E7A)),\n"
             "    LauncherApp(\"Games\", Icons.Outlined.SportsEsports, Color(0xFF6A1B9A)), LauncherApp(\"Code\", Icons.Outlined.Code, Color(0xFF37474F)),\n"
             "    LauncherApp(\"Science\", Icons.Outlined.Science, Color(0xFF00838F)), LauncherApp(\"Wallpaper\", Icons.Outlined.Wallpaper, Color(0xFF558B2F)),\n)\n\n"
             "/** The average colour of a part of [img]"),
        swap("    val b = img?.asAndroidBitmap() ?: return Color.DarkGray\n", "    val b = img ?: return Color.DarkGray\n    val one = IntArray(1)\n"),
        swap("val p = b.getPixel(x, y)", "b.readPixels(one, x, y, 1, 1)\n        val p = one[0]"),
        drop("private fun timeText(context: Context): String =", "/** The status bar: the time"),
        swap("/** The status bar: the time", "private fun timeText(): String = com.wasimaster.wmchroma.compat.timeOfDay().substringBefore(' ')\n\n/** The status bar: the time"),
        swap("    val context = LocalContext.current\n", "", 2),
        swap("timeText(context)", "timeText()", 2),
        swap("    val battery = remember { batteryLevel(context) }\n", "    val battery = 80\n"),
        drop("    // An icon without a one-colour layer", "private fun shadowed(ink: Color)"),
        swap("private fun shadowed(ink: Color)",
             "    Box(Modifier.size(size).clip(CircleShape).background(themed?.tile ?: app.tile), contentAlignment = Alignment.Center) {\n"
             "        Icon(app.glyph, null, Modifier.size(size / 2), tint = themed?.mark ?: Color.White)\n    }\n}\n\nprivate fun shadowed(ink: Color)"),
        swap("    val apps = rememberHomeApps(columns * 2)\n", ""),
        swap("apps?.grid?.chunked(columns)?.forEach", "GRID.take(columns * 2).chunked(columns).forEach"),
        swap("apps?.dock?.forEach", "DOCK.forEach"),
        swap("repeat(columns - (apps?.dock?.size ?: 0))", "repeat(columns - DOCK.size)"),
        swap('java.text.SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEMMMd"), Locale.getDefault()).format(Date())',
             "LocalDate.now().format(com.wasimaster.wmchroma.compat.DateTimeFormatter.MEDIUM)"),
        swap('java.text.SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEEMMMMd"), Locale.getDefault()).format(Date())',
             "LocalDate.now().format(com.wasimaster.wmchroma.compat.DateTimeFormatter.MEDIUM)"),
        add("com.wasimaster.wmchroma.compat.LocalDate"),
        *(add(f"com.wasimaster.wmkeyboard.core.icons.symbols.outlined.{n}") for n in (
            "Code", "Edit", "Palette", "PhotoLibrary", "Science", "Settings", "Smartphone", "SportsEsports", "Wallpaper",
        )),
    ],
    APP + "ui/lab/RecolourScreen.kt": [
        # A wallpaper is set on a phone.
        swap("    var asking by remember { mutableStateOf(false) }\n", ""),
        swap("                OutlinedButton(onClick = { asking = true }, enabled = !busy, shape = Corners.pill) { Text(stringResource(R.string.wall_set)) }\n", ""),
        drop("    if (asking) WallpaperTargetDialog(", "\n}\n"),
    ],
    APP + "ui/lab/ScaleSheets.kt": [
        swap('"‎%+d".format(Locale.ROOT, turn)', '"‎" + (if (turn < 0) "" else "+") + turn'),
    ],
    APP + "ui/lab/ThemeScreen.kt": [
        # The phone's own colours are set on a phone.
        swap("    val wallpaper = remember { wallpaperSeed(context) }\n", ""),
        swap('        wallpaper?.let { Triple("wallpaper", R.string.theme_from_wallpaper, Colour.fromArgb(it)) },\n', ""),
        swap("            if (SystemColours.supported) PhoneColours(if (fromSet) trio[0].toArgb() else seed, variant, fromSet)\n", ""),
        drop("/**\n * Hands the seed and style to the phone itself", "/** Common components drawn in [cs]"),
    ],
    APP + "ui/lab/VisionOutside.kt": [
        # Only the app's own preview; the system's filter is the phone's.
        swap("    var busy by mutableStateOf(false)\n    var refused by mutableStateOf(false)\n", ""),
        drop("    val showing by PhoneFilter.showing.collectAsState()", "    val app = Kind.of(host.prefs[S.vision])"),
        drop("    val phone = showing?.let {", "    val on = listOfNotNull("),
        swap("        phone?.let { stringResource(R.string.vis_out_phone, visionShort(it)) },\n", ""),
        swap("(phone ?: app)?.let(onKind)\n        state.refused = false\n", "app?.let(onKind)\n"),
        drop("        val ready = rememberShellReady() || SecureSettings.direct(context)", "        ToolNote(stringResource(R.string.vis_out_full))"),
    ],
    APP + "ui/lab/WallpaperScreen.kt": [
        swap("import com.wasimaster.wmchroma.ui.common.png\n", ""),
        swap("if (sw / context.resources.displayMetrics.density >= 400) 5 else 4", "4"),
        swap("                Button(onClick = { asking = true }, enabled = !setting, shape = Corners.pill) { Text(stringResource(if (setting) R.string.wall_setting else R.string.wall_set)) }\n", ""),
        swap("    var asking by remember { mutableStateOf(false) }\n    var setting by remember { mutableStateOf(false) }\n", ""),
        drop("            // The button's \"Setting…\" said aloud", "        }\n        if (LocalRoom.current.split) {"),
        drop("    if (asking) WallpaperTargetDialog(", "}\n\n/** A slider from 0 to 1"),
        swap("usePlatformDefaultWidth = false, decorFitsSystemWindows = false", "usePlatformDefaultWidth = false, usePlatformInsets = false"),
    ],
    APP + "ui/library/LibraryScreen.kt": [
        swap("DateUtils.formatDateTime(context, it.ts, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_ABBREV_ALL)",
             "com.wasimaster.wmchroma.compat.LocalDate.at(it.ts).format(com.wasimaster.wmchroma.compat.DateTimeFormatter.MEDIUM)"),
        swap("DateFormat.getTimeFormat(context).format(java.util.Date(h.ts))", "com.wasimaster.wmchroma.compat.timeOfDay(h.ts)"),
    ],
    APP + "ui/library/NearFilter.kt": [],
    APP + "ui/library/PaletteScreen.kt": [
        # Only read and written as the screens are drawn, which is on one thread.
        swap("java.util.concurrent.ConcurrentHashMap<Long, Palette>()", "HashMap<Long, Palette>()"),
    ],
    APP + "ui/files/ExportScreen.kt": [
        swap("            runCatching {\n                if (!pdf) pngSheet(p).let { b -> listOf(android.graphics.BitmapFactory.decodeByteArray(b, 0, b.size).asImageBitmap()) }\n"
             "                else renderPdf(context, pdfSheet(p))\n            }.getOrNull()",
             "            runCatching { if (pdf) pdfPages(p) else listOf(sheetPicture(p)) }.getOrNull()"),
        swap("    val context = LocalContext.current\n    val pages by", "    val pages by"),
        # commonMain has both.
        drop("/** Every page of a PDF as a picture", "/** A palette as a code and a QR image"),
    ],
    APP + "ui/files/ImportScreen.kt": [
        swap("String(bytes, 0, minOf(bytes.size, 200), Charsets.UTF_8)", "bytes.decodeToString(0, minOf(bytes.size, 200))"),
        swap("String(bytes, Charsets.UTF_8)", "bytes.decodeToString()", 2),
        drop("    val picker = rememberLauncherForActivityResult(", "    val pastedName = "),
        swap("onClick = { picker.launch(arrayOf(\"*/*\")) }",
             "onClick = { scope.launch { com.wasimaster.wmchroma.Wiring.platform.openFiles(emptyList()).firstOrNull()?.let { take(it.name, it.bytes) } } }"),
        swap("onClick = { picker.launch(arrayOf(\"application/json\", \"*/*\")) }",
             "onClick = { scope.launch { com.wasimaster.wmchroma.Wiring.platform.openFiles(listOf(\"json\")).firstOrNull()?.let { take(it.name, it.bytes) } } }"),
        # Scanning a code needs a live camera.
        swap('                    FilledTonalButton(onClick = { open("capture/scan") }, shape = Corners.pill) { Text(stringResource(R.string.import_scan)) }\n', ""),
        swap("java.time.LocalDate.now()", "com.wasimaster.wmchroma.compat.LocalDate.now()"),
    ],
    APP + "ui/capture/Probe.kt": [
        swap('LocalContext.current.let { remember { it.getSharedPreferences("loupe", android.content.Context.MODE_PRIVATE) } }',
             "remember { com.wasimaster.wmchroma.prefs.SharedPreferences(com.wasimaster.wmchroma.Wiring.platform.settings) }"),
        swap("kept.edit().putFloat(KEY_PIN_ZOOM, zoom).apply()", "kept.edit().apply { putFloat(KEY_PIN_ZOOM, zoom) }.apply()"),
    ],
    APP + "ui/capture/ProbeScreen.kt": [
        # commonMain reads the pictures, and no copy is kept.
        drop("/** Reads a picture at no more than", "/** Places pins on the picture's main colours"),
        swap('            if (host.prefs[S.keepPhotos]) keepPhoto(context, bitmap, id)?.let { path -> host.store.setExtra(id, "{\\"photo\\":\\"$path\\"}") }\n', ""),
        end_at("/** Keeps a small copy of the picture"),
    ],
    APP + "ui/capture/CaptureScreen.kt": [
        # Photos everywhere, and the screen where the platform can.
        swap("    val tileAdded = PickTileState.added(context)\n", ""),
        drop('            item { Way(Icons.Outlined.PhotoCamera, R.string.capture_camera', "            item { Way(Icons.Outlined.PhotoLibrary, R.string.capture_photo"),
        drop("            item {\n                Way(Icons.Outlined.Colorize, R.string.capture_screen", "            if (recent.isNotEmpty()) {"),
        swap("            if (recent.isNotEmpty()) {",
             "            if (Wiring.platform.capturesScreen) item {\n"
             "                Way(Icons.Outlined.Colorize, R.string.capture_screen, com.wasimaster.wmchroma.res.OwnText.captureScreen) {\n"
             "                    host.scope.launch {\n"
             "                        captureScreen(host, open) { c -> host.session.commit(c); Wiring.pending.value = com.wasimaster.wmchroma.Pending.Go(\"pick\") }\n"
             "                    }\n                }\n            }\n            if (recent.isNotEmpty()) {"),
        swap("R.string.capture_photo_sum)", "stringResource(R.string.capture_photo_sum))"),
        swap("@StringRes summary: Int, onClick", "summary: String, onClick"),
        swap("Text(stringResource(summary), style", "Text(summary, style"),
        add("kotlinx.coroutines.launch"),
    ],
    **{APP + f"ui/common/{n}.kt": [] for n in (
        "ChipRow", "Coach", "CodeBlock", "CopyRow", "Grids", "Menus", "Query", "Room", "SearchBar", "TabScaffold", "TrayPut", "Values",
    )},
    APP + "ui/common/Folds.kt": [
        # A computer's window has no hinge, so nothing parts it.
        swap("fun rememberHinge(): Hinge? {\n", "fun rememberHinge(): Hinge? = null\n\n"),
        drop("    val activity = LocalActivity.current ?: return null\n", "/** The [Room] for the Lab's tools"),
        *(swap(f"import {n}\n", "") for n in (
            "androidx.compose.runtime.collectAsState", "androidx.compose.runtime.getValue", "androidx.compose.runtime.remember",
            "kotlinx.coroutines.flow.distinctUntilChanged", "kotlinx.coroutines.flow.map",
        )),
    ],
    # Shell.kt, for what the phone's shell access can do, is commonMain's.
    APP + "ui/common/Dialogs.kt": [
        # With no share sheet, the text goes to the clipboard, which says so.
        drop("    val send = Intent(Intent.ACTION_SEND)", "}\n\n/** A strip of colours"),
        swap("}\n\n/** A strip of colours", "    com.wasimaster.wmchroma.ui.lastHost?.copy(text)\n}\n\n/** A strip of colours"),
        swap("saved.format(n)", "com.wasimaster.wmchroma.res.fill(saved, arrayOf(n))"),
        swap("saved.format(p.name)", "com.wasimaster.wmchroma.res.fill(saved, arrayOf(p.name))"),
    ],
    APP + "ui/pick/ContrastChip.kt": [],
    APP + "ui/pick/PickerArea.kt": [
        swap("    val paint = remember { android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG) }\n", ""),
        swap("            val canvas = drawContext.canvas.nativeCanvas\n            paint.alpha = 255\n", ""),
        swap("canvas.drawBitmapMesh(wheel.asAndroidBitmap(), ROLL_COLS, ROLL_ROWS, mesh, 0, null, 0, paint)", "drawMesh(wheel, ROLL_COLS, ROLL_ROWS, mesh, 1f)"),
        swap("                paint.alpha = (blend * 255).roundToInt()\n", ""),
        swap("canvas.drawBitmapMesh(strip.asAndroidBitmap(), ROLL_COLS, ROLL_ROWS, mesh, 0, null, 0, paint)", "drawMesh(strip, ROLL_COLS, ROLL_ROWS, mesh, blend)"),
        add("com.wasimaster.wmchroma.ui.pickers.drawMesh"),
    ],
    APP + "ui/pick/PickScreen.kt": [
        # A browser may ask before the clipboard is read, so that waits for the press.
        swap("remember { mutableStateOf(false) }\n    LaunchedEffect(Unit) {\n        val cm = context.getSystemService(ClipboardManager::class.java)\n"
             "        clipHasText.value = cm?.primaryClipDescription?.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN) == true\n    }\n",
             "remember { mutableStateOf(true) }\n"),
        swap("            val cm = context.getSystemService(ClipboardManager::class.java)\n"
             "            val text = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()\n",
             "            host.scope.launch {\n            val text = com.wasimaster.wmchroma.Wiring.platform.pasteText().orEmpty()\n"),
        swap("        }) { Icon(Icons.Outlined.ContentPaste,", "            }\n        }) { Icon(Icons.Outlined.ContentPaste,"),
        add("kotlinx.coroutines.launch"),
    ],
    APP + "ui/pick/HoldCards.kt": [
        # The card draws its own scrim, so the dialog's is clear; its window is not ours to set up.
        swap("usePlatformDefaultWidth = false, decorFitsSystemWindows = false", "usePlatformDefaultWidth = false, usePlatformInsets = false, scrimColor = Color.Transparent"),
        drop("        // The window's own dim and fade would run apart", "        var origin by remember { mutableStateOf(Offset.Zero) }"),
        # No way to ask here; the window's own gamut, below, is what counts.
        swap("LocalConfiguration.current.isScreenWideColorGamut", "false"),
        swap('"#%02x%02x%02x".format(Locale.ROOT, r, g, b)', '"#" + hexDigits(r, 2) + hexDigits(g, 2) + hexDigits(b, 2)'),
        swap('"#%02x%02x%02x".format(Locale.ROOT, sr, sg, sb)', '"#" + hexDigits(sr, 2) + hexDigits(sg, 2) + hexDigits(sb, 2)'),
        swap('Normalizer.normalize(word, Normalizer.Form.NFD).replace(Regex("\\\\p{M}+"), "")', "com.wasimaster.wmchroma.compat.withoutMarks(word)"),
    ],
    APP + "ui/tray/Tray.kt": [],
    APP + "ui/detail/DetailSheet.kt": [],
    APP + "ui/files/BackupIo.kt": [
        swap(".toByteArray(Charsets.UTF_8)", ".encodeToByteArray()"),
    ],
    APP + "ui/settings/ChipGrid.kt": [],
    APP + "ui/settings/SettingsScreens.kt": [
        # commonMain's rows have no depth, and no long press that sets one setting back.
        drop("    // One set of settings for everyone", "        content()\n    }\n}"),
        swap("        content()\n    }\n}", "    content()\n}"),
        swap(", highlightKey = s.title, default = t.default", "", 4),
        swap("for (page in Page.entries) item", "for (page in pagesHere) item"),
        swap("val settings = remember(page) { S.onPage(page.route) }", "val settings = remember(page) { S.onPage(page.route).filter { it.isHere } }"),
        swap("        // The System page draws its own rows around its two settings: most of it is live state.\n"
             "        if (page == Page.SYSTEM) { SystemRows(); return@WmScreen }\n", ""),
        # What it tests is a phone's wide-colour drawing.
        drop("        if (page == Page.LOOK) SettingsGroup(", "        if (page == Page.ABOUT) AboutRows()"),
        swap("options = c.labels.map { it.first to stringResource(it.second) }, selected = p[t]", "options = optionsHere(s, c.labels).map { it.first to stringResource(it.second) }, selected = p[t]"),
        swap("Math.round((v - c.range.start) / step)", "((v - c.range.start) / step).roundToInt()"),
        add("kotlin.math.roundToInt"),
        swap("import com.wasimaster.wmchroma.settings.S\n", "import com.wasimaster.wmchroma.settings.S\nimport com.wasimaster.wmchroma.settings.isHere\n"
             "import com.wasimaster.wmchroma.settings.optionsHere\nimport com.wasimaster.wmchroma.settings.pagesHere\n"),
        swap("S.all.filter { it.control !is Control.Custom", "S.all.filter { it.isHere && (it.control !is Control.Custom"),
        swap("|| it.key in customRows }.map { s ->", "|| it.key in customRows) }.map { s ->"),
        swap("is Control.Choice -> c.labels.forEach", "is Control.Choice -> optionsHere(s, c.labels).forEach"),
        drop("    val pick = rememberLauncherForActivityResult(", "    SettingsGroup(stringResource(R.string.g_print))"),
        swap("onClick = { pick.launch(arrayOf(\"application/vnd.iccprofile\", \"application/octet-stream\", \"*/*\")) },",
             "onClick = {\n                    host.scope.launch {\n"
             "                        val file = Wiring.platform.openFiles(listOf(\"icc\", \"icm\")).firstOrNull() ?: return@launch\n"
             "                        val r = com.wasimaster.wmchroma.system.PrinterProfile.adopt(file)\n"
             "                        host.say(r.fold({ context.getString(R.string.printer_adopted, it) }, { context.getString(R.string.printer_refused, it.message ?: \"\") }))\n"
             "                    }\n                },"),
        swap("                com.wasimaster.wmchroma.system.PrinterProfile.remove(context)\n"
             "                host.say(context.getString(R.string.printer_removed))\n",
             "                host.scope.launch {\n                    com.wasimaster.wmchroma.system.PrinterProfile.remove()\n"
             "                    host.say(context.getString(R.string.printer_removed))\n                }\n"),
        drop("    val export = rememberLauncherForActivityResult(", "    SettingsGroup(stringResource(R.string.g_settings))"),
        swap("    SettingsGroup(stringResource(R.string.g_settings))",
             "    val export = com.wasimaster.wmchroma.ui.files.rememberSaver { saved -> if (!saved) host.say(context.getString(R.string.save_failed)) }\n"
             "    SettingsGroup(stringResource(R.string.g_settings))"),
        swap('export.launch("wmchroma-settings.json")', 'export(com.wasimaster.wmchroma.ui.files.OutFile("wmchroma-settings.json", "application/json", p.exportJson().toString().encodeToByteArray()))'),
        swap('{ import.launch(arrayOf("application/json", "text/plain", "*/*")) }',
             "{\n            host.scope.launch {\n"
             "                val file = Wiring.platform.openFiles(listOf(\"json\")).firstOrNull() ?: return@launch\n"
             "                host.say(runCatching { p.importJson(file.bytes.decodeToString()) }.fold({ context.getString(R.string.imported_n, it) }, { it.message ?: \"\" }))\n"
             "            }\n        }"),
        swap("BuildConfig.VERSION_NAME", "Wiring.platform.version"),
        swap("import com.wasimaster.wmchroma.BuildConfig\n", "import com.wasimaster.wmchroma.Wiring\n"),
        *(swap(f"import com.wasimaster.wmsuite.settings.{n}\n", "") for n in ("DepthControl", "LocalSettingsDepth", "SettingsDepth")),
    ],
    APP + "ui/AppHost.kt": [
        # Compose's own clipboard is Android's; the platform has ours, and nothing else says it was copied.
        drop("        val cm = context.getSystemService(ClipboardManager::class.java) ?: return\n        cm.setPrimaryClip", "        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) say("),
        swap("        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) say(", "        Wiring.platform.copyText(text)\n        say("),
        # "Time to take action" is an Android setting.
        drop("        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return ms\n", "    /** Runs a store change off"),
        swap("    private fun undoMillis(ms: Long): Long {\n", "    private fun undoMillis(ms: Long): Long = ms\n\n"),
        swap("AppHost(context.applicationContext, Wiring.prefs(context), Wiring.store(context), Wiring.session(context), scope)", "AppHost(context, Wiring.prefs, Wiring.store, Wiring.session, scope)"),
    ],
    APP + "ui/AppRoot.kt": [
        swap("fun AppRoot() {", "fun AppRoot(onNav: suspend (NavHostController) -> Unit = {}) {"),
        swap("                                    Shell()\n", "                                    Shell(onNav)\n"),
        swap("private fun Shell() {\n    val nav = rememberNavController()\n",
             "private fun Shell(onNav: suspend (NavHostController) -> Unit) {\n    val nav = rememberNavController()\n"),
        # Once the graph is in place, which is after this first composition.
        swap("    LaunchedEffect(route) { if (onTab", "    LaunchedEffect(nav) { onNav(nav) }\n    LaunchedEffect(route) { if (onTab"),
        # There is no wallpaper to take colours from.
        swap('    val wallpaper = remember(p[S.look]) { if (p[S.look] == "WALLPAPER") com.wasimaster.wmchroma.ui.common.wallpaperSeed(context) else null }\n', ""),
        swap("wallpaper ?: com.wasimaster.wmchroma.ui.kit.Accent", "com.wasimaster.wmchroma.ui.kit.Accent"),
        swap("    val context = LocalContext.current\n    // Prism", "    // Prism"),
        # The window is sRGB: neither Compose's desktop window nor its page canvas says otherwise.
        drop("    val activity = remember(context)", "    val vision = Kind.of(p[S.vision])"),
        swap("LocalGamut provides (if (wide) Gamut.DISPLAY_P3 else Gamut.SRGB)", "LocalGamut provides Gamut.SRGB"),
        swap("LocalDeepColour provides wide,", "LocalDeepColour provides false,"),
        swap("    PhoneColoursMessage()\n", ""),
        end_at("/**\n * Confirms a change to the phone's colours."),
        # The phone's own colour filter.
        swap("    val context = androidx.compose.ui.platform.LocalContext.current\n    val scope = androidx.compose.runtime.rememberCoroutineScope()\n"
             "    val phone by com.wasimaster.wmchroma.shell.PhoneFilter.showing.collectAsState()\n", ""),
        swap("    // The whole phone's filter colours this app too, so it is named here as well.\n    val kind = phone?.let { Kind.of(it) } ?: Kind.of(host.prefs[S.vision])\n",
             "    val kind = Kind.of(host.prefs[S.vision])\n"),
        swap("stringResource(if (phone != null) com.wasimaster.wmchroma.R.string.vision_banner_phone else com.wasimaster.wmchroma.R.string.vision_banner,", "stringResource(com.wasimaster.wmchroma.R.string.vision_banner,"),
        drop("                    if (phone != null) scope.launch {", "                }) { Text(stringResource(com.wasimaster.wmchroma.R.string.vision_banner_off))"),
        # Escape plays the pop transitions; there is no back gesture to follow.
        drop("            // A back gesture plays the same slide, following the finger", "        ) {\n            dest(Tab.PICK.route)"),
        *(swap(f'e.arguments?.getString("{n}")', f'e.argument("{n}")', c) for n, c in (("id", 1), ("palette", 2), ("fresh", 1), ("from", 1), ("daily", 1), ("colours", 1), ("rule", 1))),
        add("com.wasimaster.wmchroma.compat.argument"),
        swap('            dest("settings/diagnostics") { DiagnosticsScreen(onBack = back) }\n', ""),
        swap('            dest("capture/scan") { com.wasimaster.wmchroma.ui.files.ScanScreen(open, back) }\n', ""),
        swap('            dest("capture/camera") { com.wasimaster.wmchroma.ui.capture.CameraScreen(back, openPick = { nav.goTab(Tab.PICK.route) }) }\n', ""),
        swap("import com.wasimaster.wmchroma.ui.settings.DiagnosticsScreen\n", ""),
        swap("import com.wasimaster.wmchroma.ui.settings.applyWindowGamut\n", ""),
    ],
    # Only which settings show at which depth; the rows themselves are commonMain's.
    SETTINGS + "SettingsDepth.kt": [only("public enum class SettingLevel {", "\n}\n")],
    SETTINGS + "SettingsGroupMotion.kt": [],
    SETTINGS + "ReorderableColumn.kt": [
        # There are no rows to swipe; the bin is at each row's end. The strings are the library's own.
        swap("    val removeDesc = stringResource(R.string.rows_reorder_remove_desc, label)\n", ""),
        swap("    // The bin, a swipe away as well as at the row's end. Enabled on what the\n"
             "    // row is rather than on whether it is being dragged: flipping it mid-drag\n"
             "    // would rebuild the row and drop the grip's gesture under the finger.\n"
             "    SwipeActionsRow(\n"
             "        actions = actions + if (onDelete != null && deletable) listOf(deleteSwipeAction(removeDesc, onDelete)) else emptyList(),\n"
             "        enabled = deletable || actions.isNotEmpty(),\n", "    Column(\n"),
        # Nor buttons behind a swipe, so no rows take them.
        swap("    actions: ((T) -> List<SwipeAction>)? = null,\n", ""),
        swap("                    actions = actions?.invoke(item).orEmpty(),\n", ""),
        swap("    actions: List<SwipeAction>,\n", ""),
        swap("stringResource(R.string.rows_reorder_remove_desc, label)", '"Remove $label"'),
        swap("stringResource(R.string.rows_reorder_position_label, position)", '"$position."'),
        swap("stringResource(R.string.rows_reorder_handle_desc, label)", '"Reorder $label"'),
    ],
    SUITE + "SettingsColors.kt": [],
    SUITE + "SettingsTypography.kt": [
        # Inter and Manrope are Android resources. Until they are bundled here, the default font.
        swap("import androidx.compose.ui.text.font.Font\n", ""),
        swap("import com.wasimaster.wmsuite.theme.R\n", ""),
        drop("private val Inter = FontFamily(", "/** Headings and section titles"),
        swap("/** Headings and section titles", "private val Inter = FontFamily.Default\n\n/** Headings and section titles"),
        drop("private val Manrope = FontFamily(", "/**\n * Tracking is negative"),
        swap("/**\n * Tracking is negative", "private val Manrope = FontFamily.Default\n\n/**\n * Tracking is negative"),
    ],
}

# Imports answered by a stand-in.
MOVED = {
    "android.content.Context": "com.wasimaster.wmchroma.compat.Context",
    "androidx.compose.ui.platform.LocalContext": "com.wasimaster.wmchroma.compat.LocalContext",
    "androidx.activity.compose.BackHandler": "com.wasimaster.wmchroma.compat.BackHandler",
    "android.graphics.Bitmap": "com.wasimaster.wmchroma.compat.Bitmap",
    "androidx.compose.ui.graphics.asImageBitmap": "com.wasimaster.wmchroma.compat.asImageBitmap",
    "android.net.Uri": "com.wasimaster.wmchroma.compat.Uri",
    "androidx.activity.compose.rememberLauncherForActivityResult": "com.wasimaster.wmchroma.compat.rememberLauncherForActivityResult",
    "androidx.activity.result.contract.ActivityResultContracts": "com.wasimaster.wmchroma.compat.ActivityResultContracts",
    "androidx.activity.result.PickVisualMediaRequest": "com.wasimaster.wmchroma.compat.PickVisualMediaRequest",
    "java.time.LocalDate": "com.wasimaster.wmchroma.compat.LocalDate",
    "java.time.format.DateTimeFormatter": "com.wasimaster.wmchroma.compat.DateTimeFormatter",
    "java.time.format.FormatStyle": "com.wasimaster.wmchroma.compat.FormatStyle",
    "androidx.compose.ui.res.stringResource": "com.wasimaster.wmchroma.res.stringResource",
    "androidx.compose.ui.res.pluralStringResource": "com.wasimaster.wmchroma.res.pluralStringResource",
}
# Imports with nothing to import here, whatever file they are in.
GONE = re.compile(
    r"^import (android\.|androidx\.activity\.|androidx\.camera\.|androidx\.core\.|androidx\.annotation\.|androidx\.window\.|com\.google\.zxing\."
    r"|androidx\.compose\.ui\.graphics\.(asAndroid\w+|nativeCanvas)$"
    r"|androidx\.compose\.ui\.window\.DialogWindowProvider$|androidx\.compose\.ui\.viewinterop\.AndroidView$"
    r"|androidx\.compose\.ui\.platform\.(LocalView|LocalConfiguration)$)"
)
# What no copy may still hold.
LEFT = re.compile(r"\bandroidx\.annotation\.|\bandroidx\.window\.|\bWindowInfoTracker\b|\bFoldingFeature\b|\bjavaClass\b|::class\.java\b|\bandroid\.|\bjava\.|\bMath\.|(?<!date)(?<!now\(\))\.format\((?!com\.wasimaster)|nativeCanvas|asAndroid|\bBuild\.|LocalView\b|LocalConfiguration|\bR\.font|@RequiresApi|\bSystem\.|synchronized\(")


# A call's argument up to its closing bracket, and what follows.
def argument(s, at):
    depth, i, quoted = 1, at, False
    while depth:
        c = s[i]
        if c == "\\" and quoted:
            i += 1
        elif c == '"':
            quoted = not quoted
        elif not quoted:
            depth += {"(": 1, ")": -1}.get(c, 0)
        i += 1
    return s[at:i - 1], i


ROOT_LOCALE = r"(?:java\.util\.)?Locale\.ROOT,\s*"
FORMATS = [
    # "%.2f".format(Locale.ROOT, v)
    (re.compile(r'"%\.(\d|\$\{\w+\})f"\.format\(' + ROOT_LOCALE), lambda m, a: f"fixed({a}, {m.group(1).strip('${}')})"),
    # "%02x".format(Locale.ROOT, v)
    (re.compile(r'"%0(\d)([xX])"\.format\(' + ROOT_LOCALE), lambda m, a: f"hexDigits({a}, {m.group(1)}{', upper = true' if m.group(2) == 'X' else ''})"),
]


def common_calls(s):
    """The JVM calls many screens make, each with one meaning, as the engine's own."""
    for pattern, write in FORMATS:
        while m := pattern.search(s):
            value, end = argument(s, m.end())
            call = write(m, value)
            # In a file with a function of that name, the short name would be that one, and
            # inside it would call itself for ever.
            if re.search(rf"\bfun {call.split('(')[0]}\(", s):
                call = PLATFORM + call
            s = s[:m.start()] + call + s[end:]
    s = re.sub(r"(?:java\.io\.)?ByteArrayOutputStream\(\)\.also \{ (\w+)\.compress\(Bitmap\.CompressFormat\.PNG, 100, it\) \}\.toByteArray\(\)", r"\1.png()", s)
    s = re.sub(r"(?:java\.io\.)?ByteArrayOutputStream\(\)\.also \{ (\w+)\.compress\(Bitmap\.CompressFormat\.JPEG, (\d+), it\) \}\.toByteArray\(\)", r"\1.jpeg(\2)", s)
    s = s.replace(".toByteArray()", ".encodeToByteArray()")
    # A value's class, compared or named: the same on every target.
    s = re.sub(r"\b(\w+)\.javaClass\b", r"\1::class", s)
    s = re.sub(r"\b(lower|upper)case\((?:java\.util\.)?Locale\.ROOT\)", r"\1case()", s)
    s = s.replace("Math.toRadians(", "toRadians(").replace("Math.toDegrees(", "toDegrees(")
    s = s.replace("System.currentTimeMillis()", "nowMillis()").replace("android.os.SystemClock.uptimeMillis()", "nowMillis()")
    # Only ever the seed of a game or a shuffle, which wants a new number and not a time.
    return s.replace("System.nanoTime()", "kotlin.random.Random.nextLong()")


def port(path, edits):
    s = (ROOT / path).read_text(encoding="utf-8")
    for edit in edits:
        s = edit(s, path)
    s = common_calls(s)
    # Only the JVM has a pool for waiting on disk; a browser has one thread for everything.
    s = s.replace("Dispatchers.IO", "Dispatchers.Default")
    # Hints to Android's lint, with the package or without. @RequiresApi guards real calls, so it is not one.
    s = re.sub(r"@(?:androidx\.annotation\.)?(?:StringRes|PluralsRes|DrawableRes|ColorInt)\s+", "", s)
    # Every place the name is written, so one used in full without an import moves too.
    for old, new in MOVED.items():
        s = re.sub(rf"(?<![\w.]){re.escape(old)}\b", new, s)
    lines = [l for l in s.split("\n") if not GONE.match(l)]
    body = "\n".join(l for l in lines if not l.startswith("import "))
    # What the edits left with no use may have nothing here to import.
    unused = re.compile(r"import (?:java|com\.wasimaster\.wmchroma)\.[\w.]*\b(\w+)$")
    lines = [l for l in lines if not (m := unused.match(l)) or re.search(rf"\b{m.group(1)}\b", body)]
    need = [f"import {PLATFORM}{n}" for n in ("fixed", "hexDigits", "nowMillis", "toDegrees", "toRadians") if re.search(rf"(?<![\w.]){n}\(", body) and not re.search(rf"\bfun {n}\(", body)]
    # The JVM imports this one by itself; common code does not.
    if "@Volatile" in body:
        need.append("import kotlin.concurrent.Volatile")
    at = next((i for i, l in enumerate(lines) if l.startswith("import ")), next(i for i, l in enumerate(lines) if l.startswith("package ")) + 1)
    lines[at:at] = [n for n in need if n not in lines]
    left = [f"  {l.strip()}" for l in lines if LEFT.search(re.sub(r"//.*|^\s*\*.*", "", l))]
    note = f"// Copied from {path} by shared/tools/port_ui.py. Do not edit.\n"
    return note + "\n".join(lines), left


if __name__ == "__main__":
    made, problems = {}, []
    for path, edits in FILES.items():
        text, left = port(path, edits)
        made[OUT / path.split("/java/")[1]] = text
        if left:
            problems.append(path + "\n" + "\n".join(left))
    if problems:
        sys.exit("Still Android or JVM only:\n" + "\n".join(problems))
    if "--check" in sys.argv[1:]:
        stale = [str(p.relative_to(ROOT)) for p, s in made.items() if not p.exists() or p.read_text(encoding="utf-8") != s]
        if stale:
            sys.exit("Out of date, run python3 shared/tools/port_ui.py: " + ", ".join(stale))
        print("Up to date.")
    else:
        for p, s in made.items():
            p.parent.mkdir(parents=True, exist_ok=True)
            p.write_text(s, encoding="utf-8")
        print(f"{len(made)} files copied.")
