package com.wasimaster.wmchroma.ui.files

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.data.Palette
import com.wasimaster.wmchroma.data.Swatch
import com.wasimaster.wmchroma.formats.CodeExport
import com.wasimaster.wmchroma.formats.CodeFormat
import com.wasimaster.wmchroma.formats.Entry
import com.wasimaster.wmchroma.formats.FileFormat
import com.wasimaster.wmchroma.formats.PaletteFile
import com.wasimaster.wmchroma.formats.PaletteFiles
import com.wasimaster.wmchroma.formats.ShareCode
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.ColourStrip
import com.wasimaster.wmchroma.ui.common.ToolScaffold
import com.wasimaster.wmchroma.ui.common.rememberQuery
import com.wasimaster.wmchroma.ui.common.shareText
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.lab.ToolNote
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Image
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Brush
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.PictureAsPdf
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Tag
import com.wasimaster.wmchroma.ui.kit.Corners

/** The palette with [id] (the tray when it is the tray's id) as a file's palette. */
@Composable
fun rememberPaletteFile(id: Long): PaletteFile? {
    val host = LocalHost.current
    val pal by rememberQuery<Palette?>(null, id) { it.palette(id) }
    val tray by rememberQuery(emptyList<Swatch>(), id) { if (id == it.trayId) it.swatches(id) else emptyList() }
    val trayName = stringResource(R.string.source_tray)
    return when {
        id == host.store.trayId -> PaletteFile(trayName, tray.map { Entry(it.name, it.colour) })
        pal != null -> PaletteFile(pal!!.name, pal!!.swatches.map { Entry(it.name, it.colour) })
        else -> null
    }
}

private sealed interface Target {
    data class Code(val f: CodeFormat) : Target
    data class File(val f: FileFormat) : Target
    data object Png : Target
    data object Pdf : Target
}

private val FILE_TARGETS = listOf(FileFormat.ASE, FileFormat.ACO, FileFormat.GPL, FileFormat.PROCREATE)

/**
 * The most colours the PNG sheet draws: twelve rows of six, about 40 MB while drawn. Each row
 * is 400 pixels tall, so a long palette would need a picture too large to hold; the PDF has them all.
 */
private const val PNG_MOST = 72

/** The kinds of export, each a short list: one row of choices at a time instead of eighteen. */
private enum class Group(val label: Int) { WEB(R.string.export_group_web), APPS(R.string.export_group_apps), DATA(R.string.export_group_data), FILES(R.string.export_group_files), SHEETS(R.string.export_group_sheets) }

private fun groupOf(t: Target): Group = when (t) {
    is Target.Code -> when (t.f) {
        CodeFormat.CSS, CodeFormat.CSS_OKLCH, CodeFormat.SCSS, CodeFormat.TAILWIND3, CodeFormat.TAILWIND4 -> Group.WEB
        CodeFormat.COMPOSE, CodeFormat.ANDROID_XML, CodeFormat.SWIFTUI, CodeFormat.FLUTTER -> Group.APPS
        else -> Group.DATA
    }
    is Target.File -> Group.FILES
    Target.Png, Target.Pdf -> Group.SHEETS
}

/** A mark for each target: the tool's own where it has one, so the row reads at a glance. */
private fun iconOf(t: Target): ImageVector = when (t) {
    is Target.Code -> when (t.f) {
        CodeFormat.CSS -> BrandIcons.Css3
        CodeFormat.CSS_OKLCH -> BrandIcons.Css
        CodeFormat.SCSS -> BrandIcons.Sass
        CodeFormat.TAILWIND3, CodeFormat.TAILWIND4 -> BrandIcons.Tailwind
        CodeFormat.COMPOSE -> BrandIcons.Compose
        CodeFormat.ANDROID_XML -> BrandIcons.Android
        CodeFormat.SWIFTUI -> BrandIcons.Swift
        CodeFormat.FLUTTER -> BrandIcons.Flutter
        CodeFormat.TOKENS -> BrandIcons.Json
        CodeFormat.SVG -> BrandIcons.Svg
        CodeFormat.TEXT -> Icons.Outlined.Tag
    }
    is Target.File -> when (t.f) {
        FileFormat.ASE -> BrandIcons.Illustrator
        FileFormat.ACO -> BrandIcons.Photoshop
        FileFormat.GPL -> BrandIcons.Gimp
        else -> Icons.Outlined.Brush
    }
    Target.Png -> Icons.Outlined.Image
    Target.Pdf -> Icons.Outlined.PictureAsPdf
}

/** Code to paste and files to hand over, with what they will contain shown before they go. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun ExportScreen(paletteId: Long?, onBack: () -> Unit) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val context = LocalContext.current
    val motion = com.wasimaster.wmchroma.ui.kit.LocalMotion.current
    val id = paletteId ?: host.store.trayId
    val p = rememberPaletteFile(id)
    var targetId by rememberSaveable { mutableStateOf("css") }
    val targets: List<Pair<String, Target>> = CodeFormat.entries.map { it.id to Target.Code(it) } + FILE_TARGETS.map { "file-" + it.id to Target.File(it) } + listOf("png" to Target.Png, "pdf" to Target.Pdf)
    val target = targets.firstOrNull { it.first == targetId }?.second ?: Target.Code(CodeFormat.CSS)
    val group = groupOf(target)
    // The last choice in each group, so going back to a group finds what was chosen there.
    val lastIn = remember { mutableStateMapOf<String, String>() }
    val saved = stringResource(R.string.file_saved)
    val failed = stringResource(R.string.save_failed)
    val copied = stringResource(R.string.copied)
    val saver = rememberSaver { ok -> host.say(if (ok) saved else failed) }
    val notMade = stringResource(R.string.export_not_made)
    val pngCut = stringResource(R.string.export_png_first_n, PNG_MOST)
    val procreateCut = stringResource(R.string.export_procreate_first_n, PaletteFiles.PROCREATE_MOST)
    ToolScaffold(stringResource(R.string.export_title), onBack) {
        if (p == null) return@ToolScaffold
        val code = (target as? Target.Code)?.let { remember(p, it.f) { CodeExport.write(it.f, p) } }
        val cut = target == Target.Png && p.entries.size > PNG_MOST
        val sheet = if (cut) p.copy(entries = p.entries.take(PNG_MOST)) else p
        // What will be left out, if anything, said before the file goes.
        val leftOut = when {
            cut -> pngCut
            (target as? Target.File)?.f == FileFormat.PROCREATE && p.entries.size > PaletteFiles.PROCREATE_MOST -> procreateCut
            else -> null
        }
        fun file(): OutFile {
            val base = CodeExport.kebab(p.name).ifEmpty { "palette" }
            return when (val t = target) {
                is Target.Code -> OutFile("$base.${t.f.extension}", if (t.f == CodeFormat.SVG) "image/svg+xml" else "text/plain", code!!.toByteArray())
                is Target.File -> OutFile(
                    "$base.${t.f.extension}", t.f.mime,
                    when (t.f) {
                        FileFormat.ASE -> PaletteFiles.writeAse(listOf(p))
                        FileFormat.ACO -> PaletteFiles.writeAco(p)
                        FileFormat.GPL -> PaletteFiles.writeGpl(p)
                        else -> PaletteFiles.writeProcreate(p)
                    },
                )
                Target.Png -> OutFile("$base.png", "image/png", pngSheet(sheet))
                Target.Pdf -> OutFile("$base.pdf", "application/pdf", pdfSheet(p))
            }
        }
        // The file is made off the main thread: a long PDF takes a while, and a picture too large
        // to allocate fails here, said so, instead of taking the app down.
        fun handOver(to: (OutFile) -> Unit) {
            leftOut?.let { host.say(it) }
            host.scope.launch {
                val f = withContext(Dispatchers.Default) { runCatching { file() }.getOrNull() }
                if (f == null) host.say(notMade) else to(f)
            }
        }
        Column(Modifier.fillMaxSize()) {
            ColourStrip(p.colours, Modifier.padding(16.dp).fillMaxWidth().height(40.dp).clip(SquircleShape(12.dp)))
            val groups = Group.entries
            // At large text sizes one line no longer fits five across: the labels wrap instead of being cut.
            val bigText = androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.3f
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                groups.forEachIndexed { i, g ->
                    SegmentedButton(
                        g == group,
                        {
                            haptics.tick()
                            lastIn[group.name] = targetId
                            targetId = lastIn[g.name] ?: targets.first { groupOf(it.second) == g }.first
                        },
                        SegmentedButtonDefaults.itemShape(i, groups.size),
                        icon = {},
                        // Five across a phone: the smaller label keeps "Sheets" whole.
                        label = { Text(stringResource(g.label), maxLines = if (bigText) 2 else 1, softWrap = bigText, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium) },
                    )
                }
            }
            AnimatedContent(group, transitionSpec = { fadeIn(motion.fadeIn()) togetherWith fadeOut(motion.fadeOut()) using SizeTransform(clip = false) }, label = "formats") { g ->
                FlowRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((tid, t) in targets.filter { groupOf(it.second) == g }) {
                        val label = when (t) { is Target.Code -> t.f.label; is Target.File -> t.f.label; Target.Png -> stringResource(R.string.export_png); Target.Pdf -> stringResource(R.string.export_pdf) }
                        FilterChip(
                            targetId == tid, { haptics.tick(); targetId = tid }, label = { Text(label) },
                            leadingIcon = { Icon(iconOf(t), null, Modifier.size(FilterChipDefaults.IconSize)) },
                        )
                    }
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).clip(SquircleShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
                when {
                    code != null -> SelectionContainer {
                        val colours = com.wasimaster.wmchroma.ui.common.codeColours()
                        Text(
                            remember(code, colours) { com.wasimaster.wmchroma.ui.common.highlight(code, colours) },
                            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState()).padding(16.dp),
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        )
                    }
                    target == Target.Png || target == Target.Pdf -> SheetPreview(sheet, pdf = target == Target.Pdf)
                    else -> Text(
                        listOfNotNull(stringResource(R.string.export_file_sum), leftOut).joinToString("\n\n"),
                        Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (code != null) Button(onClick = { haptics.confirm(); host.copy(code, p.name); host.say(copied) }, shape = Corners.pill) { Text(stringResource(R.string.copy)) }
                FilledTonalButton(onClick = { handOver { shareFile(context, it, p.name) } }, shape = Corners.pill) { Text(stringResource(R.string.share)) }
                OutlinedButton(onClick = { handOver(saver) }, shape = Corners.pill) { Text(stringResource(R.string.save_file)) }
            }
        }
    }
}

/**
 * The swatch sheet as it will be sent: the PNG itself, or every page of the PDF drawn by the
 * phone's own PDF renderer, one under the other on a grey desk.
 */
@Composable
private fun SheetPreview(p: PaletteFile, pdf: Boolean) {
    val context = LocalContext.current
    val pages by androidx.compose.runtime.produceState<List<androidx.compose.ui.graphics.ImageBitmap>?>(null, p, pdf) {
        value = withContext(Dispatchers.Default) {
            runCatching {
                if (!pdf) pngSheet(p).let { b -> listOf(android.graphics.BitmapFactory.decodeByteArray(b, 0, b.size).asImageBitmap()) }
                else renderPdf(context, pdfSheet(p))
            }.getOrNull()
        }
    }
    val list = pages
    if (list == null) {
        val working = stringResource(R.string.working)
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { androidx.compose.material3.CircularProgressIndicator(Modifier.semantics { contentDescription = working }) }
        return
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (pdf) Text(
            LocalContext.current.resources.getQuantityString(R.plurals.pages_n, list.size, list.size),
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        for ((i, img) in list.withIndex()) Image(
            img, if (pdf) stringResource(R.string.export_page_n, i + 1, list.size) else stringResource(R.string.export_sheet_preview),
            Modifier.widthIn(max = 520.dp).fillMaxWidth().aspectRatio(img.width.toFloat() / img.height)
                .shadow(2.dp, SquircleShape(if (pdf) 4.dp else 12.dp)).background(Color.White),
            contentScale = ContentScale.Fit,
        )
    }
}

/** Every page of a PDF as a picture about a phone's width across. */
private fun renderPdf(context: android.content.Context, bytes: ByteArray): List<androidx.compose.ui.graphics.ImageBitmap> {
    val f = java.io.File(context.cacheDir, "sheet-preview.pdf").apply { writeBytes(bytes) }
    try {
        android.os.ParcelFileDescriptor.open(f, android.os.ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
            android.graphics.pdf.PdfRenderer(fd).use { r ->
                return (0 until minOf(r.pageCount, 12)).map { i ->
                    r.openPage(i).use { pg ->
                        val scale = 1080f / pg.width
                        val bmp = Bitmap.createBitmap(1080, (pg.height * scale).toInt(), Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(android.graphics.Color.WHITE)
                        pg.render(bmp, null, null, android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp.asImageBitmap()
                    }
                }
            }
        }
    } finally {
        f.delete()
    }
}

/** A QR image of [text], black on white, with a quiet zone, for scanning from another phone. */
fun qrBitmap(text: String, size: Int = 768): Bitmap? = runCatching {
    val m = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M, EncodeHintType.MARGIN to 2))
    val px = IntArray(m.width * m.height) { i -> if (m.get(i % m.width, i / m.width)) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
    Bitmap.createBitmap(px, m.width, m.height, Bitmap.Config.ARGB_8888)
}.getOrNull()

/** A palette as a code and a QR image: scan it with WM Chroma on another phone, or send the code. */
@Composable
fun ShareScreen(paletteId: Long?, onBack: () -> Unit) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val context = LocalContext.current
    val p = rememberPaletteFile(paletteId ?: host.store.trayId)
    val copied = stringResource(R.string.copied)
    ToolScaffold(stringResource(R.string.share_title), onBack) {
        if (p == null) return@ToolScaffold
        val code = remember(p) { ShareCode.encode(p.name, p.colours) }
        val qr = remember(code) { qrBitmap(code) }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            ColourStrip(p.colours, Modifier.padding(16.dp).fillMaxWidth().height(40.dp).clip(SquircleShape(12.dp)))
            if (qr != null) {
                Image(
                    qr.asImageBitmap(), stringResource(R.string.share_qr),
                    Modifier.padding(16.dp).widthIn(max = 320.dp).fillMaxWidth().aspectRatio(1f).clip(SquircleShape(20.dp)).background(Color.White).padding(8.dp),
                    filterQuality = FilterQuality.None,
                )
            }
            if (p.colours.size > 64) ToolNote(stringResource(R.string.share_first_64))
            ToolNote(stringResource(R.string.share_note))
            SelectionContainer {
                Text(code, Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace))
            }
            androidx.compose.material3.TextButton(onClick = { haptics.confirm(); host.copy(ShareCode.encodeCode(p.name, p.colours), p.name); host.say(copied) }) {
                Text(stringResource(R.string.share_copy_code))
            }
            androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                Button(onClick = { haptics.confirm(); host.copy(code, p.name); host.say(copied) }, shape = Corners.pill) { Text(stringResource(R.string.copy)) }
                FilledTonalButton(onClick = { shareText(context, code, p.name) }, shape = Corners.pill) { Text(stringResource(R.string.share)) }
                if (qr != null) OutlinedButton(onClick = {
                    val bytes = java.io.ByteArrayOutputStream().also { qr.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
                    shareFile(context, OutFile(CodeExport.kebab(p.name).ifEmpty { "palette" } + "-qr.png", "image/png", bytes), p.name)
                }, shape = Corners.pill) { Text(stringResource(R.string.share_qr_image)) }
            }
        }
    }
}
