package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.core.PoishaUtils
import com.google.firebase.Timestamp
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class ReportTable(
    val title: String,
    val subtitle: String,
    val summaryLines: List<Pair<String, String>>,
    val headers: List<String>,
    val rows: List<List<String>>
)

object ReportExportManager {

    private fun loadBengaliTypeface(context: Context): Typeface {
        return try {
            Typeface.createFromAsset(context.assets, "fonts/NotoSansBengali-Regular.ttf")
        } catch (_: Exception) {
            ResourcesCompat.getFont(context, R.font.noto_sans_bengali) ?: Typeface.DEFAULT
        }
    }

    private fun loadHeadingTypeface(context: Context): Typeface {
        return ResourcesCompat.getFont(context, R.font.hind_siliguri)
            ?: loadBengaliTypeface(context)
    }

    fun generateBengaliPdf(context: Context, fileNameBase: String, report: ReportTable): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "${fileNameBase}.pdf")

        val pdf = PdfDocument()
        renderReportPages(context, report, pdf)
        FileOutputStream(file).use { out -> pdf.writeTo(out) }
        pdf.close()
        return file
    }

    fun printReport(context: Context, report: ReportTable) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val jobName = "Bondhon_${report.title}"
        printManager.print(
            jobName,
            object : PrintDocumentAdapter() {
                private var pdfDocument: PdfDocument? = null

                override fun onLayout(
                    oldAttributes: PrintAttributes?,
                    newAttributes: PrintAttributes,
                    cancellationSignal: CancellationSignal?,
                    callback: LayoutResultCallback,
                    extras: Bundle?
                ) {
                    if (cancellationSignal?.isCanceled == true) {
                        callback.onLayoutCancelled()
                        return
                    }
                    val info = PrintDocumentInfo.Builder("${report.title}.pdf")
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .build()
                    callback.onLayoutFinished(info, true)
                }

                override fun onWrite(
                    pages: Array<out PageRange>?,
                    destination: ParcelFileDescriptor,
                    cancellationSignal: CancellationSignal?,
                    callback: WriteResultCallback
                ) {
                    val doc = PdfDocument()
                    pdfDocument = doc
                    renderReportPages(context, report, doc)
                    try {
                        FileOutputStream(destination.fileDescriptor).use { out -> doc.writeTo(out) }
                        callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                    } catch (e: Exception) {
                        callback.onWriteFailed(e.message)
                    } finally {
                        doc.close()
                    }
                }
            },
            PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build()
        )
    }

    private fun renderReportPages(context: Context, report: ReportTable, pdf: PdfDocument) {
        val bodyTypeface = loadBengaliTypeface(context)
        val headingTypeface = loadHeadingTypeface(context)

        val pageWidth = 595
        val pageHeight = 842
        val margin = 32f
        val contentWidth = (pageWidth - margin * 2).toInt()

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = headingTypeface
            textSize = 17f
            color = Color.rgb(13, 110, 79)
            isFakeBoldText = true
        }
        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bodyTypeface
            textSize = 10.5f
            color = Color.rgb(75, 85, 99)
        }
        val headerTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bodyTypeface
            textSize = 9.5f
            color = Color.WHITE
            isFakeBoldText = true
        }
        val cellTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bodyTypeface
            textSize = 9f
            color = Color.rgb(20, 28, 24)
        }
        val bgHeaderPaint = Paint().apply { color = Color.rgb(13, 110, 79) }
        val bgSummaryPaint = Paint().apply { color = Color.rgb(240, 247, 243) }
        val altRowPaint = Paint().apply { color = Color.rgb(248, 250, 249) }
        val borderPaint = Paint().apply {
            color = Color.rgb(205, 218, 211)
            strokeWidth = 0.7f
            style = Paint.Style.STROKE
        }

        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas
        var y = margin

        fun drawTextBlock(text: String, paint: TextPaint, x: Float, yPos: Float, width: Int): Float {
            val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(2f, 1.05f)
                .build()
            canvas.save()
            canvas.translate(x, yPos)
            layout.draw(canvas)
            canvas.restore()
            return layout.height.toFloat()
        }

        // Organization Header
        y += drawTextBlock("বন্ধন বিজনেস গ্রুপ", titlePaint, margin, y, contentWidth) + 2f
        y += drawTextBlock("সম্মিলিত বিনিয়োগ, স্বচ্ছ হিসাব ও টেকসই সমৃদ্ধি", subtitlePaint, margin, y, contentWidth) + 6f
        canvas.drawLine(margin, y, pageWidth - margin, y, borderPaint)
        y += 8f
        y += drawTextBlock(report.title, titlePaint.apply { textSize = 14f }, margin, y, contentWidth) + 2f
        y += drawTextBlock(
            "${report.subtitle}  |  প্রস্তুতের তারিখ: ${PoishaUtils.formatDateBn(Timestamp.now())}",
            subtitlePaint,
            margin,
            y,
            contentWidth
        ) + 10f

        // Summary box
        if (report.summaryLines.isNotEmpty()) {
            val boxTop = y
            var boxY = y + 8f
            for ((label, value) in report.summaryLines) {
                val lineH = drawTextBlock("$label: $value", cellTextPaint, margin + 8f, boxY, contentWidth - 16)
                boxY += lineH + 3f
            }
            val boxBottom = boxY + 5f
            canvas.save()
            canvas.drawRect(margin, boxTop, pageWidth - margin, boxBottom, bgSummaryPaint)
            canvas.drawRect(margin, boxTop, pageWidth - margin, boxBottom, borderPaint)
            canvas.restore()
            // Redraw summary text over box
            boxY = boxTop + 8f
            for ((label, value) in report.summaryLines) {
                val lineH = drawTextBlock("$label: $value", cellTextPaint, margin + 8f, boxY, contentWidth - 16)
                boxY += lineH + 3f
            }
            y = boxBottom + 12f
        }

        val colCount = report.headers.size.coerceAtLeast(1)
        val colWidth = contentWidth / colCount

        fun drawTableHeader() {
            var maxH = 20f
            val layouts = report.headers.map { header ->
                StaticLayout.Builder.obtain(header, 0, header.length, headerTextPaint, (colWidth - 8).coerceAtLeast(24))
                    .build().also { if (it.height + 10f > maxH) maxH = it.height + 10f }
            }
            canvas.drawRect(margin, y, pageWidth - margin, y + maxH, bgHeaderPaint)
            layouts.forEachIndexed { idx, layout ->
                canvas.save()
                canvas.translate(margin + idx * colWidth + 4f, y + 5f)
                layout.draw(canvas)
                canvas.restore()
            }
            y += maxH
        }

        drawTableHeader()

        report.rows.forEachIndexed { rowIdx, row ->
            val layouts = report.headers.indices.map { idx ->
                val txt = row.getOrElse(idx) { "" }
                StaticLayout.Builder.obtain(txt, 0, txt.length, cellTextPaint, (colWidth - 8).coerceAtLeast(24))
                    .build()
            }
            val rowH = (layouts.maxOfOrNull { it.height } ?: 14) + 10f

            if (y + rowH > pageHeight - margin) {
                pdf.finishPage(page)
                pageNum++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = margin
                drawTableHeader()
            }

            if (rowIdx % 2 == 1) {
                canvas.drawRect(margin, y, pageWidth - margin, y + rowH, altRowPaint)
            }
            canvas.drawRect(margin, y, pageWidth - margin, y + rowH, borderPaint)

            layouts.forEachIndexed { idx, layout ->
                canvas.save()
                canvas.translate(margin + idx * colWidth + 4f, y + 5f)
                layout.draw(canvas)
                canvas.restore()
            }
            y += rowH
        }

        pdf.finishPage(page)
    }

    /**
     * Generates a genuine OpenXML .xlsx spreadsheet (with full UTF-8 Bengali support)
     */
    fun generateExcelXlsx(context: Context, fileNameBase: String, report: ReportTable): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "${fileNameBase}.xlsx")

        val allRows = buildList {
            add(listOf("বন্ধন বিজনেস গ্রুপ - ${report.title}"))
            add(listOf(report.subtitle))
            report.summaryLines.forEach { (k, v) -> add(listOf(k, v)) }
            add(emptyList())
            add(report.headers)
            addAll(report.rows)
        }

        val sheetXml = buildString {
            append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
            append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">")
            append("<sheetData>")
            allRows.forEachIndexed { rIdx, row ->
                val rNum = rIdx + 1
                append("<row r=\"$rNum\">")
                row.forEachIndexed { cIdx, value ->
                    val colRef = columnName(cIdx) + rNum
                    val escaped = xmlEscape(value)
                    append("<c r=\"$colRef\" t=\"inlineStr\"><is><t>$escaped</t></is></c>")
                }
                append("</row>")
            }
            append("</sheetData></worksheet>")
        }

        ZipOutputStream(FileOutputStream(file)).use { zip ->
            writeZipEntry(
                zip,
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>"""
            )
            writeZipEntry(
                zip,
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
            )
            writeZipEntry(
                zip,
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets><sheet name="BondhonReport" sheetId="1" r:id="rId1"/></sheets>
</workbook>"""
            )
            writeZipEntry(
                zip,
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
</Relationships>"""
            )
            writeZipEntry(zip, "xl/worksheets/sheet1.xml", sheetXml)
        }
        return file
    }

    fun generateCsv(context: Context, fileNameBase: String, report: ReportTable): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "${fileNameBase}.csv")
        val content = buildString {
            append('\uFEFF') // UTF-8 BOM for Bengali in Excel
            append(csvRow(listOf("বন্ধন বিজনেস গ্রুপ - ${report.title}")))
            append(csvRow(listOf(report.subtitle)))
            report.summaryLines.forEach { (k, v) -> append(csvRow(listOf(k, v))) }
            append("\n")
            append(csvRow(report.headers))
            report.rows.forEach { append(csvRow(it)) }
        }
        file.writeText(content, Charsets.UTF_8)
        return file
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    private fun writeZipEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun columnName(index: Int): String {
        var i = index
        val sb = StringBuilder()
        while (i >= 0) {
            sb.insert(0, ('A' + (i % 26)))
            i = (i / 26) - 1
        }
        return sb.toString()
    }

    private fun xmlEscape(s: String): String =
        s.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")

    private fun csvRow(cells: List<String>): String =
        cells.joinToString(",") { cell ->
            "\"${cell.replace("\"", "\"\"")}\""
        } + "\n"
}
