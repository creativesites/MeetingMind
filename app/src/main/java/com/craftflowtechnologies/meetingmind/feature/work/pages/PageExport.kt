package com.craftflowtechnologies.meetingmind.feature.work.pages

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.craftflowtechnologies.meetingmind.core.work.pages.ChartKind
import com.craftflowtechnologies.meetingmind.core.work.pages.ComponentType
import com.craftflowtechnologies.meetingmind.core.work.pages.PageComponent
import com.craftflowtechnologies.meetingmind.core.work.pages.ProjectPage
import com.craftflowtechnologies.meetingmind.core.work.pages.BoundData
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

/**
 * PDF and image export of a page. Both are drawn from one list of blocks, so they match. The figures
 * are the bound data the screen already shows; export computes nothing. Files go to cacheDir/exports,
 * which the FileProvider already shares.
 */
object PageExport {
    private const val WIDTH = 595
    private const val MARGIN = 40f
    private const val GAP = 14f

    /** One vertical block: its height and how to draw it at [top]. */
    internal class Block(val height: Float, val draw: (Canvas, Float) -> Unit)

    fun writePdf(context: Context, page: ProjectPage, data: Map<String, BoundData>): File {
        val blocks = layout(page, data)
        val height = (blocks.sumOf { it.height.toDouble() } + 2 * MARGIN + GAP).toInt().coerceAtLeast(200)
        val doc = PdfDocument()
        val info = PdfDocument.PageInfo.Builder(WIDTH, height, 1).create()
        val pdfPage = doc.startPage(info)
        draw(pdfPage.canvas, blocks)
        doc.finishPage(pdfPage)
        val file = exportFile(context, safeName(page.title) + ".pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun writeImage(context: Context, page: ProjectPage, data: Map<String, BoundData>): File {
        val blocks = layout(page, data)
        val height = (blocks.sumOf { it.height.toDouble() } + 2 * MARGIN + GAP).toInt().coerceAtLeast(200)
        val bitmap = Bitmap.createBitmap(WIDTH, height, Bitmap.Config.ARGB_8888)
        draw(Canvas(bitmap), blocks)
        val file = exportFile(context, safeName(page.title) + ".png")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        return file
    }

    fun shareIntent(context: Context, file: File, mime: String): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    private fun draw(canvas: Canvas, blocks: List<Block>) {
        canvas.drawColor(Color.WHITE)
        var top = MARGIN
        blocks.forEach { b ->
            b.draw(canvas, top)
            top += b.height
        }
    }

    /** The page as blocks: title, purpose, then each part. Shared by PDF and image. */
    internal fun layout(page: ProjectPage, data: Map<String, BoundData>): List<Block> {
        val out = mutableListOf<Block>()
        out += text(page.title, 20f, bold = true, lineHeight = 28f)
        out += text("For ${page.purpose.label.lowercase()}", 11f, color = Color.DKGRAY, lineHeight = 18f)
        page.components.forEach { c -> out += component(c, data[c.id]) }
        return out
    }

    private fun component(c: PageComponent, data: BoundData?): List<Block> {
        val blocks = mutableListOf<Block>()
        if (c.title.isNotBlank() && c.type != ComponentType.STATUS_HEADER) blocks += text(c.title, 13f, bold = true, lineHeight = 20f)
        when (c.type) {
            ComponentType.STATUS_HEADER -> (data as? BoundData.Health)?.let { h ->
                blocks += text("${h.label} · ${h.percent}% done", 13f, bold = true, lineHeight = 20f)
                blocks += text(h.reason, 11f, lineHeight = 16f)
                blocks += text("${h.done} of ${h.scope} tasks" + (h.nextDeadline?.let { " · next: $it" } ?: ""), 10f, color = Color.DKGRAY, lineHeight = 15f)
            }
            ComponentType.METRIC_TILES -> (data as? BoundData.Tiles)?.tiles?.let { tiles ->
                blocks += text(tiles.joinToString("     ") { "${it.value} ${it.label.lowercase()}" }, 12f, lineHeight = 18f)
            }
            ComponentType.WHERE_IT_STANDS, ComponentType.CALLOUT, ComponentType.QUOTE -> {
                blocks += text(c.text, 11f, lineHeight = 16f)
            }
            ComponentType.CHART -> (data as? BoundData.Series)?.let { s ->
                blocks += if (c.chart == ChartKind.DONUT) text(s.labels.zip(s.values).joinToString(" · ") { "${it.first} ${it.second}" }, 11f, lineHeight = 16f)
                else barsBlock(s.labels, s.values)
            }
            else -> data?.asRows()?.rows?.forEach { row ->
                blocks += text(row.joinToString("  ·  "), 11f, lineHeight = 16f)
            }
        }
        return blocks + spacer()
    }

    private fun barsBlock(labels: List<String>, values: List<Int>): Block {
        val h = 110f
        return Block(h + 22f) { canvas, top ->
            val top0 = max(values.maxOrNull() ?: 0, 1).toFloat()
            val slot = (WIDTH - 2 * MARGIN) / values.size.coerceAtLeast(1)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(79, 70, 229) }
            val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 9f; color = Color.DKGRAY; textAlign = Paint.Align.CENTER }
            values.forEachIndexed { i, v ->
                val bh = v / top0 * h
                val left = MARGIN + i * slot + slot * 0.2f
                canvas.drawRect(left, top + h - bh, left + slot * 0.6f, top + h, paint)
                canvas.drawText(v.toString(), left + slot * 0.3f, top + h - bh - 4f, label)
                canvas.drawText(labels.getOrElse(i) { "" }, MARGIN + i * slot + slot / 2, top + h + 14f, label)
            }
        }
    }

    private fun text(s: String, size: Float, bold: Boolean = false, color: Int = Color.BLACK, lineHeight: Float): Block {
        val lines = wrap(s, size, bold)
        return Block(lines.size * lineHeight) { canvas, top ->
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = size
                this.color = color
                typeface = if (bold) android.graphics.Typeface.DEFAULT_BOLD else android.graphics.Typeface.DEFAULT
            }
            lines.forEachIndexed { i, line -> canvas.drawText(line, MARGIN, top + lineHeight * (i + 1) - (lineHeight - size) / 2 - 3f, paint) }
        }
    }

    private fun spacer(): Block = Block(GAP) { _, _ -> }

    /** Greedy word wrap at the page width, so long prose never runs off the page. */
    private fun wrap(s: String, size: Float, bold: Boolean): List<String> {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            typeface = if (bold) android.graphics.Typeface.DEFAULT_BOLD else android.graphics.Typeface.DEFAULT
        }
        val maxWidth = WIDTH - 2 * MARGIN
        val out = mutableListOf<String>()
        s.split("\n").forEach { paragraph ->
            var line = ""
            paragraph.split(" ").forEach { word ->
                val candidate = if (line.isEmpty()) word else "$line $word"
                if (paint.measureText(candidate) <= maxWidth) line = candidate
                else {
                    if (line.isNotEmpty()) out += line
                    line = word
                }
            }
            out += line
        }
        return out.ifEmpty { listOf("") }
    }

    private fun exportFile(context: Context, name: String): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        return File(dir, name)
    }

    private fun safeName(title: String): String =
        title.replace(Regex("[^A-Za-z0-9 _-]"), "").trim().replace(' ', '-').take(60).ifBlank { "page" }
}
