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
        val pageWidth = 420
        val estimatedHeight = (460 + transaction.parts.size * 22).coerceAtLeast(595)
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, estimatedHeight, 1).create()
        val page = pdfDocument.startPage(pageInfo)
        drawCustomerReceiptPage(
            canvas = page.canvas,
            width = pageWidth.toFloat(),
            height = estimatedHeight.toFloat(),
            transaction = transaction,
            profile = profile
        )
        pdfDocument.finishPage(page)

        context.contentResolver.openOutputStream(uri)?.use { out ->
            pdfDocument.writeTo(out)
        } ?: error("Tidak dapat membuka lokasi penyimpanan PDF.")
        pdfDocument.close()
    }

    /**
     * Pure BLACK & WHITE detailed customer-only receipt.
     * Displays:
     * - Workshop identity
     * - Date & receipt number, payment method (Cash / QRIS)
     * - Vehicle plate / customer & service description
     * - Itemized spareparts with customer price (NO Stok Ada / Beli Baru or buyPrice!)
     * - Service fee (Biaya Jasa)
     * - Total bayar (LUNAS)
     *
     * STRICTLY EXCLUDES:
     * - Stock / Buy New status, internal buy cost, kiosk fee, worker wage, partner split/settlement.
     */
    internal fun drawCustomerReceiptPage(
        canvas: Canvas,
        width: Float,
        height: Float,
        transaction: WorkshopTransaction,
        profile: WorkshopProfile
    ) {
        canvas.drawColor(Color.WHITE)
        val margin = 28f
        val contentWidth = width - margin * 2f
        var y = 38f

        val black = Color.BLACK
        val darkInk = Color.parseColor("#1F1F1F")
        val mutedInk = Color.parseColor("#444444")

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = black
            textSize = 16.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val subHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedInk
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = black
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.08f
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedInk
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textAlign = Paint.Align.LEFT
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = black
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val itemLeftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkInk
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textAlign = Paint.Align.LEFT
        }
        val itemRightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = black
            textSize = 10f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val totalLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = black
            textSize = 12.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }
        val totalValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = black
            textSize = 16f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = black
            strokeWidth = 0.9f
            style = Paint.Style.STROKE
            pathEffect = DashPathEffect(floatArrayOf(5f, 3f), 0f)
        }
        val solidLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = black
            strokeWidth = 1.2f
            style = Paint.Style.STROKE
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = black
            strokeWidth = 1f
            style = Paint.Style.STROKE
        }

        // Pure B&W outer border
        canvas.drawRect(margin - 10f, 18f, width - margin + 10f, height - 20f, borderPaint)

        val centerX = width / 2f

        // 1. Identitas Bengkel
        val workshopTitle = profile.workshopName.ifBlank { "Bengkel Kaki-Kaki KasKaki" }
        canvas.drawText(workshopTitle, centerX, y, brandPaint)
        y += 15f

        if (profile.workshopAddress.isNotBlank()) {
            y = drawCenteredWrappedText(canvas, profile.workshopAddress, centerX, y, contentWidth, subHeaderPaint, 12f)
        }
        if (profile.workshopPhone.isNotBlank()) {
            canvas.drawText("Telp / WA: ${profile.workshopPhone}", centerX, y, subHeaderPaint)
            y += 13f
        }

        y += 3f
        canvas.drawText("RESI PEMBAYARAN SERVIS", centerX, y, tagPaint)
        y += 12f

        canvas.drawLine(margin, y, width - margin, y, solidLinePaint)
        y += 16f

        // 2. Nomor Transaksi, Tanggal, Metode Bayar
        canvas.drawText("No. Transaksi", margin, y, labelPaint)
        canvas.drawText(transaction.receiptNumber, width - margin, y, valuePaint)
        y += 15f

        canvas.drawText("Tanggal", margin, y, labelPaint)
        val dateMillis = if (transaction.transactionDateMillis > 0L) transaction.transactionDateMillis
        else transaction.createdAt?.toDate()?.time ?: System.currentTimeMillis()
        canvas.drawText(formatDateTimeId(dateMillis), width - margin, y, valuePaint)
        y += 15f

        canvas.drawText("Metode Bayar", margin, y, labelPaint)
        canvas.drawText(transaction.paymentMethodEnum().label, width - margin, y, valuePaint)
        y += 13f

        canvas.drawLine(margin, y, width - margin, y, dashPaint)
        y += 16f

        // 3. Plat Mobil / Customer & Detail Servis
        canvas.drawText("Plat Mobil / Customer", margin, y, labelPaint)
        y += 14f
        val platePaint = Paint(valuePaint).apply {
            textAlign = Paint.Align.LEFT
            textSize = 11.5f
        }
        y = drawLeftWrappedText(canvas, transaction.customerOrPlate, margin, y, contentWidth, platePaint, 14f)
        y += 6f

        canvas.drawText("Pekerjaan / Servis", margin, y, labelPaint)
        y += 14f
        y = drawLeftWrappedText(canvas, transaction.serviceDescription, margin, y, contentWidth, itemLeftPaint, 13.5f)
        y += 8f

        canvas.drawLine(margin, y, width - margin, y, dashPaint)
        y += 15f

        // 4. Rincian Sparepart & Biaya Jasa
        val tableHeaderPaint = Paint(labelPaint).apply {
            color = black
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("RINCIAN BIAYA", margin, y, tableHeaderPaint)
        canvas.drawText("HARGA", width - margin, y, Paint(tableHeaderPaint).apply { textAlign = Paint.Align.RIGHT })
        y += 14f

        if (transaction.parts.isNotEmpty()) {
            transaction.parts.forEachIndexed { idx, part ->
                val partLabel = part.name.ifBlank { "Sparepart #${idx + 1}" }
                val priceText = formatRupiah(part.customerPrice)
                val priceW = itemRightPaint.measureText(priceText) + 12f
                val maxNameW = (contentWidth - priceW).coerceAtLeast(80f)
                val nextY = drawLeftWrappedText(canvas, "• $partLabel", margin, y, maxNameW, itemLeftPaint, 13f)
                canvas.drawText(priceText, width - margin, y, itemRightPaint)
                y = maxOf(nextY, y + 14f) + 2f
            }
        }

        // Biaya Jasa Row
        canvas.drawText("• Biaya Jasa Servis", margin, y, itemLeftPaint)
        canvas.drawText(formatRupiah(transaction.serviceFee), width - margin, y, itemRightPaint)
        y += 16f

        // Penyesuaian / Diskon if grossAmount differs from itemized total
        val itemizedTotal = transaction.parts.sumOf { it.customerPrice } + transaction.serviceFee
        val adjustment = transaction.grossAmount - itemizedTotal
        if (itemizedTotal > 0L && adjustment != 0L) {
            val adjLabel = if (adjustment < 0L) "• Diskon / Potongan" else "• Biaya Tambahan / Pembulatan"
            canvas.drawText(adjLabel, margin, y, itemLeftPaint)
            canvas.drawText(formatRupiah(adjustment), width - margin, y, itemRightPaint)
            y += 16f
        }

        canvas.drawLine(margin, y, width - margin, y, solidLinePaint)
        y += 14f

        // 5. Total Bayar Box (Pure B&W border, white fill)
        val boxTop = y
        val boxBottom = boxTop + 48f
        canvas.drawRect(margin, boxTop, width - margin, boxBottom, borderPaint)

        canvas.drawText("TOTAL BAYAR", margin + 10f, boxTop + 21f, totalLabelPaint)
        val paidPaint = Paint(labelPaint).apply {
            color = black
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 9.5f
        }
        canvas.drawText("STATUS: LUNAS (${transaction.paymentMethodEnum().label})", margin + 10f, boxTop + 37f, paidPaint)
        canvas.drawText(formatRupiah(transaction.grossAmount), width - margin - 10f, boxTop + 30f, totalValuePaint)

        y = boxBottom + 22f
        canvas.drawLine(margin, y, width - margin, y, dashPaint)
        y += 16f

        // 6. Footer
        canvas.drawText("Terima kasih atas kepercayaan Anda.", centerX, y, subHeaderPaint)
        y += 13f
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
