package com.example.ui.print

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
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
import android.print.pdf.PrintedPdfDocument
import com.example.data.model.WorkshopProfile
import com.example.data.model.WorkshopTransaction
import com.example.data.util.formatDateTimeId
import com.example.data.util.formatRupiah
import java.io.FileOutputStream

object ReceiptPdfPrinter {

    fun printReceipt(
        context: Context,
        transaction: WorkshopTransaction,
        profile: WorkshopProfile
    ) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val jobName = "Resi_${transaction.receiptNumber}"
        val adapter = CustomerReceiptPrintAdapter(context, transaction, profile)
        val attributes = PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A5)
            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
            .build()
        printManager.print(jobName, adapter, attributes)
    }

    fun writeReceiptPdfToUri(
        context: Context,
        uri: Uri,
        transaction: WorkshopTransaction,
        profile: WorkshopProfile
    ): Result<Unit> = runCatching {
        val pdfDocument = PdfDocument()
        // A5 page size in PostScript points (1/72 inch): 420 x 595 pt — clean, crisp, never clipped
        val pageWidth = 420
        val pageHeight = 595
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = pdfDocument.startPage(pageInfo)
        drawCustomerReceiptPage(page.canvas, pageWidth.toFloat(), pageHeight.toFloat(), transaction, profile)
        pdfDocument.finishPage(page)

        context.contentResolver.openOutputStream(uri)?.use { out ->
            pdfDocument.writeTo(out)
        } ?: error("Tidak dapat membuka lokasi penyimpanan PDF.")
        pdfDocument.close()
    }

    /**
     * Draws a clean customer-only receipt.
     * STRICTLY EXCLUDES all internal accounting:
     * - No sparepart buy/stock status or part cost
     * - No kiosk fee
     * - No worker wage share
     * - No partner profit split or settlement status
     */
    internal fun drawCustomerReceiptPage(
        canvas: Canvas,
        width: Float,
        height: Float,
        transaction: WorkshopTransaction,
        profile: WorkshopProfile
    ) {
        canvas.drawColor(Color.WHITE)
        val margin = 32f
        val contentWidth = width - margin * 2f
        var y = 42f

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#131E24")
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val subHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D95306")
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.08f
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textAlign = Paint.Align.LEFT
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textAlign = Paint.Align.LEFT
        }
        val totalLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }
        val totalValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D95306")
            textSize = 18f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1.2f
            style = Paint.Style.STROKE
            pathEffect = DashPathEffect(floatArrayOf(6f, 4f), 0f)
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E2E8F0")
            strokeWidth = 1f
            style = Paint.Style.STROKE
        }
        val boxFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F8FAFC")
            style = Paint.Style.FILL
        }

        // Outer subtle receipt card border
        canvas.drawRoundRect(
            margin - 12f,
            20f,
            width - margin + 12f,
            height - 24f,
            10f,
            10f,
            borderPaint
        )

        val centerX = width / 2f

        // 1. Identitas Bengkel
        val workshopTitle = profile.workshopName.ifBlank { "Bengkel Kaki-Kaki KasKaki" }
        canvas.drawText(workshopTitle, centerX, y, brandPaint)
        y += 16f

        if (profile.workshopAddress.isNotBlank()) {
            y = drawCenteredWrappedText(canvas, profile.workshopAddress, centerX, y, contentWidth, subHeaderPaint, 13f)
        }
        if (profile.workshopPhone.isNotBlank()) {
            canvas.drawText("Telp / WA: ${profile.workshopPhone}", centerX, y, subHeaderPaint)
            y += 14f
        }

        y += 4f
        canvas.drawText("RESI PEMBAYARAN SERVIS", centerX, y, tagPaint)
        y += 16f

        canvas.drawLine(margin, y, width - margin, y, dashPaint)
        y += 20f

        // 2. Nomor Transaksi & Tanggal
        canvas.drawText("No. Transaksi", margin, y, labelPaint)
        canvas.drawText(transaction.receiptNumber, width - margin, y, valuePaint)
        y += 18f

        canvas.drawText("Tanggal", margin, y, labelPaint)
        val dateMillis = if (transaction.transactionDateMillis > 0L) transaction.transactionDateMillis
        else transaction.createdAt?.toDate()?.time ?: System.currentTimeMillis()
        canvas.drawText(formatDateTimeId(dateMillis), width - margin, y, valuePaint)
        y += 18f

        canvas.drawText("Metode Bayar", margin, y, labelPaint)
        canvas.drawText(transaction.paymentMethodEnum().label, width - margin, y, valuePaint)
        y += 16f

        canvas.drawLine(margin, y, width - margin, y, dashPaint)
        y += 20f

        // 3. Plat Mobil / Customer & Detail Pekerjaan Servis
        canvas.drawText("Plat Mobil / Customer", margin, y, labelPaint)
        y += 16f
        val platePaint = Paint(valuePaint).apply {
            textAlign = Paint.Align.LEFT
            textSize = 13f
        }
        y = drawLeftWrappedText(canvas, transaction.customerOrPlate, margin, y, contentWidth, platePaint, 16f)
        y += 8f

        canvas.drawText("Detail Pekerjaan Servis", margin, y, labelPaint)
        y += 16f
        y = drawLeftWrappedText(canvas, transaction.serviceDescription, margin, y, contentWidth, bodyPaint, 16f)
        y += 12f

        // 4. Total Bayar Box
        val boxTop = y
        val boxBottom = boxTop + 56f
        canvas.drawRoundRect(margin, boxTop, width - margin, boxBottom, 8f, 8f, boxFillPaint)
        canvas.drawRoundRect(margin, boxTop, width - margin, boxBottom, 8f, 8f, borderPaint)

        canvas.drawText("TOTAL BAYAR", margin + 14f, boxTop + 25f, totalLabelPaint)
        val paidBadgePaint = Paint(subHeaderPaint).apply {
            textAlign = Paint.Align.LEFT
            color = Color.parseColor("#15803D")
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 10f
        }
        canvas.drawText("STATUS: LUNAS (${transaction.paymentMethodEnum().label})", margin + 14f, boxTop + 42f, paidBadgePaint)
        canvas.drawText(formatRupiah(transaction.grossAmount), width - margin - 14f, boxTop + 34f, totalValuePaint)

        y = boxBottom + 28f
        canvas.drawLine(margin, y, width - margin, y, dashPaint)
        y += 20f

        // 5. Footer
        canvas.drawText("Terima kasih atas kepercayaan Anda.", centerX, y, subHeaderPaint)
        y += 14f
        canvas.drawText("Simpan resi ini sebagai bukti pembayaran servis yang sah.", centerX, y, subHeaderPaint)
    }

    private fun drawLeftWrappedText(
        canvas: Canvas,
        text: String,
        x: Float,
        startY: Float,
        maxWidth: Float,
        paint: Paint,
        lineHeight: Float
    ): Float {
        val words = text.split(" ")
        var line = ""
        var y = startY
        for (word in words) {
            val candidate = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(candidate) <= maxWidth) {
                line = candidate
            } else {
                if (line.isNotEmpty()) {
                    canvas.drawText(line, x, y, paint)
                    y += lineHeight
                }
                line = word
            }
        }
        if (line.isNotEmpty()) {
            canvas.drawText(line, x, y, paint)
            y += lineHeight
        }
        return y
    }

    private fun drawCenteredWrappedText(
        canvas: Canvas,
        text: String,
        centerX: Float,
        startY: Float,
        maxWidth: Float,
        paint: Paint,
        lineHeight: Float
    ): Float {
        val words = text.split(" ")
        var line = ""
        var y = startY
        for (word in words) {
            val candidate = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(candidate) <= maxWidth) {
                line = candidate
            } else {
                if (line.isNotEmpty()) {
                    canvas.drawText(line, centerX, y, paint)
                    y += lineHeight
                }
                line = word
            }
        }
        if (line.isNotEmpty()) {
            canvas.drawText(line, centerX, y, paint)
            y += lineHeight
        }
        return y
    }

    private class CustomerReceiptPrintAdapter(
        private val context: Context,
        private val transaction: WorkshopTransaction,
        private val profile: WorkshopProfile
    ) : PrintDocumentAdapter() {

        private var pdfDocument: PrintedPdfDocument? = null

        override fun onLayout(
            oldAttributes: PrintAttributes?,
            newAttributes: PrintAttributes,
            cancellationSignal: CancellationSignal?,
            callback: LayoutResultCallback,
            extras: Bundle?
        ) {
            pdfDocument = PrintedPdfDocument(context, newAttributes)
            if (cancellationSignal?.isCanceled == true) {
                callback.onLayoutCancelled()
                return
            }
            val info = PrintDocumentInfo.Builder("Resi_${transaction.receiptNumber}.pdf")
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(1)
                .build()
            callback.onLayoutFinished(info, true)
        }

        override fun onWrite(
            pages: Array<out PageRange>,
            destination: ParcelFileDescriptor,
            cancellationSignal: CancellationSignal?,
            callback: WriteResultCallback
        ) {
            val doc = pdfDocument ?: run {
                callback.onWriteFailed("Dokumen PDF tidak tersedia.")
                return
            }
            try {
                val page = doc.startPage(0)
                if (cancellationSignal?.isCanceled == true) {
                    callback.onWriteCancelled()
                    doc.close()
                    pdfDocument = null
                    return
                }
                drawCustomerReceiptPage(
                    canvas = page.canvas,
                    width = page.info.pageWidth.toFloat(),
                    height = page.info.pageHeight.toFloat(),
                    transaction = transaction,
                    profile = profile
                )
                doc.finishPage(page)
                FileOutputStream(destination.fileDescriptor).use { out ->
                    doc.writeTo(out)
                }
                callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } catch (e: Exception) {
                callback.onWriteFailed(e.localizedMessage ?: "Gagal menulis PDF resi.")
            } finally {
                doc.close()
                pdfDocument = null
            }
        }
    }
}
