package com.example.services

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Base64
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.ClosingField
import com.example.data.DailyReportData
import com.example.data.cashDifference
import com.example.data.closingFields
import com.example.data.expectedCash
import com.example.data.formatTaka
import com.example.data.parseAmount
import com.example.data.roleMeta
import com.example.data.totalCollection
import com.example.data.totalOut
import java.io.OutputStream
import kotlin.math.max
import kotlin.math.min

object ReportPdfGenerator {

    private const val PAGE_W = 595
    private const val PAGE_H = 842
    private const val MARGIN = 36f
    private const val CONTENT_W = PAGE_W - MARGIN * 2

    private data class CellSpec(
        val text: String,
        val width: Float,
        val bold: Boolean = false,
    )

    fun writeDailyReportPdf(
        context: Context,
        data: DailyReportData,
        outputStream: OutputStream,
    ) {
        val baseFont = ResourcesCompat.getFont(context, R.font.hind_siliguri) ?: Typeface.DEFAULT
        val boldFont = Typeface.create(baseFont, Typeface.BOLD)

        val document = PdfDocument()
        var pageNumber = 1
        var currentPage = document.startPage(
            PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNumber).create()
        )
        var canvas = currentPage.canvas
        canvas.drawColor(Color.WHITE)
        var y = MARGIN

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            textSize = 15.5f
            typeface = boldFont
        }
        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#374151")
            textSize = 10.5f
            typeface = baseFont
        }
        val sectionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            textSize = 12.5f
            typeface = boldFont
        }
        val redSectionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#991B1B")
            textSize = 12f
            typeface = boldFont
        }
        val redTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B91C1C")
            textSize = 10f
            typeface = boldFont
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1F2937")
            textSize = 9.5f
            typeface = baseFont
        }
        val cellRegularPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            textSize = 9.2f
            typeface = baseFont
        }
        val cellBoldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            textSize = 9.2f
            typeface = boldFont
        }
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9CA3AF")
            strokeWidth = 1f
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B7280")
            style = Paint.Style.STROKE
            strokeWidth = 0.7f
        }
        val headerBgPaint = Paint().apply {
            color = Color.parseColor("#F3F4F6")
            style = Paint.Style.FILL
        }
        val summaryBgPaint = Paint().apply {
            color = Color.parseColor("#F9FAFB")
            style = Paint.Style.FILL
        }

        fun drawHeader() {
            val titleLayout = buildLayout("ফিরোজা এন্টারপ্রাইজ — দৈনিক রিপোর্ট", titlePaint, CONTENT_W.toInt())
            drawLayoutAt(canvas, titleLayout, MARGIN, y)
            y += titleLayout.height + 4f

            val subLayout = buildLayout("${data.branchLabel} • ${data.dateLabel}", subtitlePaint, CONTENT_W.toInt())
            drawLayoutAt(canvas, subLayout, MARGIN, y)
            y += subLayout.height + 8f

            canvas.drawLine(MARGIN, y, PAGE_W - MARGIN, y, dividerPaint)
            y += 14f
        }

        fun ensureSpace(needed: Float) {
            if (y + needed > PAGE_H - MARGIN) {
                document.finishPage(currentPage)
                pageNumber++
                currentPage = document.startPage(
                    PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNumber).create()
                )
                canvas = currentPage.canvas
                canvas.drawColor(Color.WHITE)
                y = MARGIN
                drawHeader()
            }
        }

        fun drawTableRow(cells: List<CellSpec>, bgPaint: Paint? = null) {
            val padX = 6f
            val padY = 5f
            val layouts = cells.map { cell ->
                val paint = if (cell.bold) cellBoldPaint else cellRegularPaint
                val avail = max(20, (cell.width - padX * 2).toInt())
                buildLayout(cell.text, paint, avail)
            }
            val maxH = layouts.maxOfOrNull { it.height.toFloat() } ?: 12f
            val rowH = maxH + padY * 2

            ensureSpace(rowH + 2f)

            if (bgPaint != null) {
                canvas.drawRect(MARGIN, y, MARGIN + CONTENT_W, y + rowH, bgPaint)
            }

            var x = MARGIN
            cells.forEachIndexed { idx, cell ->
                canvas.drawRect(x, y, x + cell.width, y + rowH, borderPaint)
                drawLayoutAt(canvas, layouts[idx], x + padX, y + padY)
                x += cell.width
            }
            y += rowH
        }

        drawHeader()

        // Section 1: Role progress
        ensureSpace(34f)
        val s1Layout = buildLayout("ভূমিকা অনুযায়ী অগ্রগতি", sectionPaint, CONTENT_W.toInt())
        drawLayoutAt(canvas, s1Layout, MARGIN, y)
        y += s1Layout.height + 6f

        val colW1 = listOf(CONTENT_W * 0.30f, CONTENT_W * 0.34f, CONTENT_W * 0.18f, CONTENT_W * 0.18f)
        drawTableRow(
            listOf(
                CellSpec("ভূমিকা", colW1[0], bold = true),
                CellSpec("নাম", colW1[1], bold = true),
                CellSpec("অগ্রগতি", colW1[2], bold = true),
                CellSpec("সই", colW1[3], bold = true),
            ),
            bgPaint = headerBgPaint,
        )
        for (r in data.roles) {
            drawTableRow(
                listOf(
                    CellSpec(roleMeta[r.role]?.title ?: r.role.id, colW1[0]),
                    CellSpec(r.name.trim().ifEmpty { "—" }, colW1[1]),
                    CellSpec("${r.done}/${r.total}", colW1[2]),
                    CellSpec(if (r.signed) "হ্যাঁ" else "না", colW1[3]),
                )
            )
        }

        y += 14f

        // Section 2: Daily Closing
        ensureSpace(34f)
        val s2Layout = buildLayout("দৈনিক ক্লোজিং", sectionPaint, CONTENT_W.toInt())
        drawLayoutAt(canvas, s2Layout, MARGIN, y)
        y += s2Layout.height + 6f

        val colW2 = listOf(CONTENT_W * 0.60f, CONTENT_W * 0.40f)
        for (field in closingFields) {
            drawTableRow(
                listOf(
                    CellSpec(field.label, colW2[0]),
                    CellSpec(closingDisplayValue(data.closing, field), colW2[1]),
                )
            )
        }

        val difference = cashDifference(data.closing)
        val diffReason = (data.closing["cash-diff-reason"] ?: "").trim()
        val summaryRows = listOf(
            "মোট আদায়" to formatTaka(totalCollection(data.closing)),
            "মোট খরচ" to formatTaka(totalOut(data.closing)),
            "প্রত্যাশিত হাতে ক্যাশ" to formatTaka(expectedCash(data.closing)),
            "ক্যাশ অমিল" to formatTaka(difference),
        )
        for ((label, value) in summaryRows) {
            drawTableRow(
                listOf(
                    CellSpec(label, colW2[0], bold = true),
                    CellSpec(value, colW2[1], bold = true),
                ),
                bgPaint = summaryBgPaint,
            )
        }

        if (difference != 0.0 && diffReason.isNotEmpty()) {
            y += 8f
            val reasonLayout = buildLayout("অমিলের কারণ: $diffReason", redTextPaint, CONTENT_W.toInt())
            ensureSpace(reasonLayout.height + 6f)
            drawLayoutAt(canvas, reasonLayout, MARGIN, y)
            y += reasonLayout.height + 4f
        }

        if (data.closingNote.trim().isNotEmpty()) {
            y += 10f
            val headerNote = buildLayout("ব্যতিক্রম ও আগামীকালের কাজ:", cellBoldPaint, CONTENT_W.toInt())
            val noteBody = buildLayout(data.closingNote.trim(), bodyPaint, CONTENT_W.toInt())
            ensureSpace(headerNote.height + 20f)
            drawLayoutAt(canvas, headerNote, MARGIN, y)
            y += headerNote.height + 4f
            ensureSpace(noteBody.height + 6f)
            drawLayoutAt(canvas, noteBody, MARGIN, y)
            y += noteBody.height + 4f
        }

        if (data.flags.isNotEmpty()) {
            y += 12f
            val flagsTitle = buildLayout(
                "জানানো লাল সংকেত (${data.flags.size}টি)",
                redSectionPaint,
                CONTENT_W.toInt(),
            )
            ensureSpace(flagsTitle.height + 16f)
            drawLayoutAt(canvas, flagsTitle, MARGIN, y)
            y += flagsTitle.height + 6f

            for (flag in data.flags) {
                val fLayout = buildLayout("• $flag", bodyPaint, (CONTENT_W - 8f).toInt())
                ensureSpace(fLayout.height + 4f)
                drawLayoutAt(canvas, fLayout, MARGIN + 4f, y)
                y += fLayout.height + 3f
            }
        }

        // Section 3: Signatures
        y += 14f
        val sigTitle = buildLayout("সই", sectionPaint, CONTENT_W.toInt())
        ensureSpace(sigTitle.height + 44f)
        drawLayoutAt(canvas, sigTitle, MARGIN, y)
        y += sigTitle.height + 8f

        for (r in data.roles) {
            ensureSpace(46f)
            val name = r.name.trim().ifEmpty { "(নাম নেই)" }
            val roleLabel = roleMeta[r.role]?.title ?: r.role.id
            val labelLayout = buildLayout("$roleLabel: $name", subtitlePaint, (CONTENT_W * 0.62f).toInt())
            drawLayoutAt(canvas, labelLayout, MARGIN, y + 10f)

            val bitmap = r.signaturePng?.let { decodeBase64Bitmap(it) }
            if (bitmap != null) {
                val boxW = 92f
                val boxH = 36f
                val scale = min(boxW / bitmap.width.toFloat(), boxH / bitmap.height.toFloat())
                val drawW = (bitmap.width * scale).toInt().coerceAtLeast(1)
                val drawH = (bitmap.height * scale).toInt().coerceAtLeast(1)
                val left = (PAGE_W - MARGIN - drawW).toInt()
                val top = y.toInt()
                canvas.drawBitmap(
                    bitmap,
                    null,
                    Rect(left, top, left + drawW, top + drawH),
                    null,
                )
            } else {
                val statusText = if (r.signed) "(সই হয়েছে)" else "(সই হয়নি)"
                val statusLayout = buildLayout(statusText, subtitlePaint, 110)
                drawLayoutAt(canvas, statusLayout, PAGE_W - MARGIN - 90f, y + 10f)
            }
            y += 42f
        }

        document.finishPage(currentPage)
        try {
            document.writeTo(outputStream)
        } finally {
            document.close()
        }
    }

    fun writePdfToCacheAndCreateShareIntent(
        context: Context,
        data: DailyReportData,
        fileName: String,
    ): android.content.Intent {
        val reportsDir = java.io.File(context.cacheDir, "reports").apply { mkdirs() }
        val file = java.io.File(reportsDir, fileName)
        file.outputStream().use { stream ->
            writeDailyReportPdf(context, data, stream)
        }
        val uri = androidx.core.content.FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val sendIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(android.content.Intent.EXTRA_STREAM, uri)
            putExtra(android.content.Intent.EXTRA_SUBJECT, "${data.branchLabel} • ${data.dateLabel}")
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return android.content.Intent.createChooser(sendIntent, "PDF শেয়ার করুন")
    }

    private fun closingDisplayValue(closing: Map<String, String>, field: ClosingField): String {
        val raw = (closing[field.id] ?: "").trim()
        if (raw.isEmpty()) return "—"
        return if (field.isMoney) formatTaka(parseAmount(raw)) else raw
    }

    private fun decodeBase64Bitmap(base64Png: String): android.graphics.Bitmap? {
        return try {
            val clean = base64Png.removePrefix("data:image/png;base64,")
            val bytes = Base64.decode(clean, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    private fun buildLayout(text: String, paint: TextPaint, width: Int): StaticLayout {
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, max(1, width))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.15f)
            .setIncludePad(false)
            .build()
    }

    private fun drawLayoutAt(canvas: Canvas, layout: StaticLayout, x: Float, y: Float) {
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }
}
