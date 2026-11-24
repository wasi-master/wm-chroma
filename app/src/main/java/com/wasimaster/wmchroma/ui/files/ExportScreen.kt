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

private val COMMENT = Regex("""(?<!:)//[^\n]*|/\*[\s\S]*?\*/|<!--[\s\S]*?-->|#[^\n0-9a-fA-F][^\n]*""")
private val LITERAL = Regex("""#[0-9a-fA-F]{3,8}\b|0x[0-9a-fA-F]{8}\b|\b(?:oklch|oklab|rgb|rgba|hsl|hsla|lab|lch|color)\([^)]*\)""")

/** Code with its colour values in the accent and comments quieter, so the values are easy to find. */
private fun highlight(code: String, ink: androidx.compose.ui.graphics.Color, quiet: androidx.compose.ui.graphics.Color) =
    androidx.compose.ui.text.buildAnnotatedString {
        append(code)
        for (m in COMMENT.findAll(code)) addStyle(androidx.compose.ui.text.SpanStyle(color = quiet), m.range.first, m.range.last + 1)
        for (m in LITERAL.findAll(code)) addStyle(androidx.compose.ui.text.SpanStyle(color = ink, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), m.range.first, m.range.last + 1)
    }

private sealed interface Target {
    data class Code(val f: CodeFormat) : Target
    data class File(val f: FileFormat) : Target
    data object Png : Target
    data object Pdf : Target
}

private val FILE_TARGETS = listOf(FileFormat.ASE, FileFormat.ACO, FileFormat.GPL, FileFormat.PROCREATE)

/** Code to paste and files to hand over, with what they will contain shown before they go. */
@Composable
fun ExportScreen(paletteId: Long?, onBack: () -> Unit) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val context = LocalContext.current
    val id = paletteId ?: host.store.trayId
    val p = rememberPaletteFile(id)
    var targetId by rememberSaveable { mutableStateOf("css") }
    val targets: List<Pair<String, Target>> = CodeFormat.entries.map { it.id to Target.Code(it) } + FILE_TARGETS.map { "file-" + it.id to Target.File(it) } + listOf("png" to Target.Png, "pdf" to Target.Pdf)
    val target = targets.firstOrNull { it.first == targetId }?.second ?: Target.Code(CodeFormat.CSS)
    val saved = stringResource(R.string.file_saved)
    val failed = stringResource(R.string.save_failed)
    val copied = stringResource(R.string.copied)
    val saver = rememberSaver { ok -> host.say(if (ok) saved else failed) }
    ToolScaffold(stringResource(R.string.export_title), onBack) {
        if (p == null) return@ToolScaffold
        val code = (target as? Target.Code)?.let { remember(p, it.f) { CodeExport.write(it.f, p) } }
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
                Target.Png -> OutFile("$base.png", "image/png", pngSheet(p))
                Target.Pdf -> OutFile("$base.pdf", "application/pdf", pdfSheet(p))
            }
        }
        Column(Modifier.fillMaxSize()) {
            ColourStrip(p.colours, Modifier.padding(16.dp).fillMaxWidth().height(40.dp).clip(SquircleShape(12.dp)))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((tid, t) in targets) {
                    val label = when (t) { is Target.Code -> t.f.label; is Target.File -> t.f.label; Target.Png -> stringResource(R.string.export_png); Target.Pdf -> stringResource(R.string.export_pdf) }
                    FilterChip(targetId == tid, { haptics.tick(); targetId = tid }, label = { Text(label) })
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth().padding(16.dp).clip(SquircleShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
                if (code != null) {
                    SelectionContainer {
                        val ink = MaterialTheme.colorScheme.primary
                        val quiet = MaterialTheme.colorScheme.onSurfaceVariant
                        Text(
                            remember(code, ink, quiet) { highlight(code, ink, quiet) },
                            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState()).padding(16.dp),
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        )
                    }
                } else {
                    Text(
                        stringResource(
                            when (target) {
                                is Target.Png -> R.string.export_png_sum
                                is Target.Pdf -> R.string.export_pdf_sum
                                else -> R.string.export_file_sum
                            },
                        ),
                        Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (code != null) Button(onClick = { haptics.confirm(); host.copy(code, p.name); host.say(copied) }) { Text(stringResource(R.string.copy)) }
                FilledTonalButton(onClick = { shareFile(context, file(), p.name) }) { Text(stringResource(R.string.share)) }
                OutlinedButton(onClick = { saver(file()) }) { Text(stringResource(R.string.save_file)) }
            }
        }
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
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                Button(onClick = { haptics.confirm(); host.copy(code, p.name); host.say(copied) }) { Text(stringResource(R.string.copy)) }
                FilledTonalButton(onClick = { shareText(context, code, p.name) }) { Text(stringResource(R.string.share)) }
                if (qr != null) OutlinedButton(onClick = {
                    val bytes = java.io.ByteArrayOutputStream().also { qr.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
                    shareFile(context, OutFile(CodeExport.kebab(p.name).ifEmpty { "palette" } + "-qr.png", "image/png", bytes), p.name)
                }) { Text(stringResource(R.string.share_qr_image)) }
            }
        }
    }
}
