package com.example.data.export

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.local.AbmsJsonMapper
import com.example.data.local.InventoryEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.WorkspaceProfileEntity
import com.example.model.AbmsDateUtils
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object PdfAndCsvExporter {

    private fun exportsDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun loadCompanyLogoBitmap(context: Context, profile: WorkspaceProfileEntity): Bitmap? {
        if (profile.logoUri.isNotBlank()) {
            try {
                context.contentResolver.openInputStream(Uri.parse(profile.logoUri))?.use { stream ->
                    return BitmapFactory.decodeStream(stream)
                }
            } catch (_: Exception) {
                // fallback to ABMS locked logo
            }
        }
        return try {
            BitmapFactory.decodeResource(context.resources, R.drawable.img_abms_logo_1797145975906)
        } catch (_: Exception) {
            null
        }
    }

    private fun drawHeader(
        canvas: Canvas,
        context: Context,
        profile: WorkspaceProfileEntity,
        title: String,
        subtitle: String
    ): Float {
        val navyPaint = Paint().apply { color = Color.parseColor("#0A1428") }
        val goldPaint = Paint().apply {
            color = Color.parseColor("#D4AF37")
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subPaint = Paint().apply {
            color = Color.WHITE
            textSize = 9.5f
            isAntiAlias = true
        }
        canvas.drawRect(0f, 0f, 595f, 92f, navyPaint)

        loadCompanyLogoBitmap(context, profile)?.let { bmp ->
            canvas.drawBitmap(bmp, null, Rect(24, 14, 88, 78), null)
        }

        val name = profile.companyName.ifBlank { "ABMS" }
        canvas.drawText(name, 102f, 34f, goldPaint)
        if (profile.address.isNotBlank()) {
            canvas.drawText(profile.address.take(65), 102f, 50f, subPaint)
        }
        val contactLine = listOf(profile.phones, profile.email).filter { it.isNotBlank() }.joinToString(" | ")
        if (contactLine.isNotBlank()) {
            canvas.drawText(contactLine.take(70), 102f, 64f, subPaint)
        }

        val titlePaint = Paint().apply {
            color = Color.parseColor("#D4AF37")
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
            isAntiAlias = true
        }
        canvas.drawText(title, 571f, 34f, titlePaint)
        subPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText(subtitle, 571f, 52f, subPaint)

        return 112f
    }

    fun generateInvoicePdf(
        context: Context,
        profile: WorkspaceProfileEntity,
        tx: TransactionEntity
    ): File {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        var y = drawHeader(
            canvas, context, profile,
            title = "INVOICE #${tx.invoiceNo}",
            subtitle = "Date: ${tx.txDate}"
        )

        val textPaint = Paint().apply {
            color = Color.parseColor("#0A1428")
            textSize = 10.5f
            isAntiAlias = true
        }
        val boldPaint = Paint(textPaint).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }

        canvas.drawText("Customer: ${tx.partyName.ifBlank { "Walk-In" }}", 24f, y, boldPaint)
        canvas.drawText("Phone: ${tx.partyPhone.ifBlank { "-" }}", 320f, y, textPaint)
        y += 16f
        canvas.drawText("Payment Method: ${tx.paymentMethod}", 24f, y, textPaint)
        canvas.drawText("Status: ${if (tx.dispatched) "Dispatched" else "Not Dispatched"}", 320f, y, textPaint)
        y += 18f
        canvas.drawLine(24f, y, 571f, y, linePaint)
        y += 16f

        canvas.drawText("SKU / Item", 24f, y, boldPaint)
        canvas.drawText("Qty", 330f, y, boldPaint)
        canvas.drawText("Price", 400f, y, boldPaint)
        canvas.drawText("Total", 495f, y, boldPaint)
        y += 8f
        canvas.drawLine(24f, y, 571f, y, linePaint)
        y += 16f

        val lines = AbmsJsonMapper.parseCartLines(tx.itemsJson)
        if (lines.isEmpty()) {
            canvas.drawText(tx.remarks.ifBlank { tx.txType }, 24f, y, textPaint)
            canvas.drawText("1", 330f, y, textPaint)
            canvas.drawText(AbmsDateUtils.formatMoney(tx.totalAmount), 400f, y, textPaint)
            canvas.drawText(AbmsDateUtils.formatMoney(tx.totalAmount), 495f, y, textPaint)
            y += 18f
        } else {
            lines.forEach { line ->
                if (y > 740f) return@forEach
                canvas.drawText("${line.skuId} - ${line.skuName}".take(42), 24f, y, textPaint)
                canvas.drawText(AbmsDateUtils.formatMoney(line.qty), 330f, y, textPaint)
                canvas.drawText(AbmsDateUtils.formatMoney(line.unitPrice), 400f, y, textPaint)
                canvas.drawText(AbmsDateUtils.formatMoney(line.lineTotal), 495f, y, textPaint)
                y += 18f
            }
        }

        y += 8f
        canvas.drawLine(24f, y, 571f, y, linePaint)
        y += 20f
        canvas.drawText("Total: PKR ${AbmsDateUtils.formatMoney(tx.totalAmount)}", 380f, y, boldPaint)
        y += 16f
        canvas.drawText("Paid: PKR ${AbmsDateUtils.formatMoney(tx.paidAmount)}", 380f, y, textPaint)
        y += 16f
        canvas.drawText("Balance: PKR ${AbmsDateUtils.formatMoney(tx.balanceAmount)}", 380f, y, boldPaint)

        doc.finishPage(page)
        val outFile = File(exportsDir(context), "Invoice_${tx.invoiceNo.replace(Regex("[^a-zA-Z0-9_-]"), "_")}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    fun generateTableReportPdf(
        context: Context,
        profile: WorkspaceProfileEntity,
        title: String,
        headers: List<String>,
        rows: List<List<String>>,
        summaryLines: List<String> = emptyList()
    ): File {
        val doc = PdfDocument()
        val pageWidth = 842 // Landscape A4 for crisp multi-column tables
        val pageHeight = 595
        val textPaint = Paint().apply {
            color = Color.parseColor("#0A1428")
            textSize = 9f
            isAntiAlias = true
        }
        val boldPaint = Paint(textPaint).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 0.8f
        }

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas
        var y = drawHeader(canvas, context, profile, title, AbmsDateUtils.todayIso())

        val colWidth = if (headers.isNotEmpty()) (pageWidth - 48f) / headers.size else 100f

        fun drawRow(cells: List<String>, paint: Paint) {
            cells.forEachIndexed { idx, cell ->
                val x = 24f + idx * colWidth
                canvas.drawText(cell.take(18), x, y, paint)
            }
            y += 15f
            canvas.drawLine(24f, y - 11f, pageWidth - 24f, y - 11f, linePaint)
        }

        drawRow(headers, boldPaint)
        rows.forEach { row ->
            if (y > pageHeight - 60f) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = drawHeader(canvas, context, profile, title, "Page $pageNum")
                drawRow(headers, boldPaint)
            }
            drawRow(row, textPaint)
        }

        if (summaryLines.isNotEmpty()) {
            y += 10f
            summaryLines.forEach { line ->
                if (y <= pageHeight - 24f) {
                    canvas.drawText(line, 24f, y, boldPaint)
                    y += 15f
                }
            }
        }

        doc.finishPage(page)
        val safeTitle = title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(36)
        val outFile = File(exportsDir(context), "${safeTitle}_${System.currentTimeMillis()}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    fun generateQrStickerPdf(
        context: Context,
        profile: WorkspaceProfileEntity,
        item: InventoryEntity
    ): File {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(320, 220, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val bg = Paint().apply { color = Color.WHITE }
        canvas.drawRect(0f, 0f, 320f, 220f, bg)

        val border = Paint().apply {
            color = Color.parseColor("#0A1428")
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawRect(6f, 6f, 314f, 214f, border)

        loadCompanyLogoBitmap(context, profile)?.let { logo ->
            canvas.drawBitmap(logo, null, Rect(14, 14, 46, 46), null)
        }

        val titlePaint = Paint().apply {
            color = Color.parseColor("#0A1428")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#1E293B")
            textSize = 9.5f
            isAntiAlias = true
        }

        canvas.drawText(profile.companyName.ifBlank { "ABMS" }, 54f, 30f, titlePaint)
        canvas.drawText("SKU: ${item.skuId}", 14f, 68f, titlePaint)
        canvas.drawText(item.skuName.take(26), 14f, 84f, bodyPaint)
        canvas.drawText("${item.category} / ${item.subCategory}", 14f, 100f, bodyPaint)
        canvas.drawText("${item.size} | ${item.colour} | ${item.shape}", 14f, 116f, bodyPaint)
        canvas.drawText("1TP: ${item.oneTp} | Batch: ${item.batchNo}", 14f, 132f, bodyPaint)
        canvas.drawText("PKR ${AbmsDateUtils.formatMoney(item.pricePkr)}", 14f, 152f, titlePaint)
        canvas.drawText(item.ferigdSingleLine(), 14f, 168f, bodyPaint)

        val qrBmp = QrCodeUtils.generateQrBitmap(item.qrPayload, 140)
        canvas.drawBitmap(qrBmp, null, Rect(182, 54, 302, 174), null)

        doc.finishPage(page)
        val outFile = File(exportsDir(context), "QR_${item.skuId.replace(Regex("[^a-zA-Z0-9_-]"), "_")}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    fun printPdf(context: Context, pdfFile: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination?.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, null)
    }

    fun generateCsvFile(
        context: Context,
        fileNamePrefix: String,
        headers: List<String>,
        rows: List<List<String>>
    ): File {
        fun escapeCsv(cell: String): String {
            val cleaned = cell.replace("\"", "\"\"")
            return "\"$cleaned\""
        }
        val sb = StringBuilder()
        sb.append(headers.joinToString(",") { escapeCsv(it) }).append("\n")
        rows.forEach { row ->
            sb.append(row.joinToString(",") { escapeCsv(it) }).append("\n")
        }
        val safeName = fileNamePrefix.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val file = File(exportsDir(context), "${safeName}_${System.currentTimeMillis()}.csv")
        file.writeText(sb.toString())
        return file
    }

    fun shareFile(context: Context, file: File, mimeType: String, title: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    fun sendViaWhatsApp(context: Context, phone: String, message: String, pdfFile: File?) {
        val cleanDigits = phone.filter { it.isDigit() }
        if (pdfFile != null) {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
            val waIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                setPackage("com.whatsapp")
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, message)
                if (cleanDigits.isNotBlank()) {
                    putExtra("jid", "$cleanDigits@s.whatsapp.net")
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            try {
                context.startActivity(waIntent)
                return
            } catch (_: Exception) {
                // Fallback to wa.me URL or chooser
            }
        }
        if (cleanDigits.isNotBlank()) {
            val url = "https://wa.me/$cleanDigits?text=${Uri.encode(message)}"
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                return
            } catch (_: Exception) {
            }
        }
        if (pdfFile != null) {
            shareFile(context, pdfFile, "application/pdf", "Share via WhatsApp / Apps")
        }
    }

    fun sendViaEmail(context: Context, email: String, subject: String, body: String, pdfFile: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            if (email.isNotBlank()) putExtra(Intent.EXTRA_EMAIL, arrayOf(email))
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, subject))
    }
}
