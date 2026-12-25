package com.example.core

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.Order
import com.example.data.Product
import java.io.File
import java.io.FileOutputStream

object ExportManager {

    private fun fileUri(context: Context, file: File) =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun shareOrderOnWhatsApp(context: Context, order: Order) {
        val sb = StringBuilder()
        sb.appendLine("*GSPET — Order Confirmation*")
        sb.appendLine("Order ID: ${order.orderNumber}")
        sb.appendLine("Date: ${Formatters.shortDate(order.orderDateMillis)}")
        sb.appendLine("Customer: ${order.customerName}")
        if (order.customerMobile.isNotBlank()) sb.appendLine("Mobile: ${order.customerMobile}")
        if (order.customerGst.isNotBlank()) sb.appendLine("GSTIN: ${order.customerGst}")
        sb.appendLine("Salesman: ${order.salesmanName}")
        sb.appendLine("-------------------------")
        order.items.forEachIndexed { idx, item ->
            sb.appendLine("${idx + 1}. ${item.productName} (${item.brand})")
            sb.appendLine("   Qty: ${item.quantity} × ${Formatters.rupee(item.sellingPrice)} = ${Formatters.rupee(item.lineTotal)}")
        }
        sb.appendLine("-------------------------")
        sb.appendLine("Subtotal: ${Formatters.rupee(order.totalAmount)}")
        if (order.discountAmount > 0) sb.appendLine("Discount: -${Formatters.rupee(order.discountAmount)}")
        sb.appendLine("*Final Amount: ${Formatters.rupee(order.finalAmount)}*")
        sb.appendLine("Payment: ${order.paymentStatus} (Paid: ${Formatters.rupee(order.amountPaid)})")
        sb.appendLine("Order Status: ${order.orderStatus}")
        sb.appendLine("\nThank you for doing business with GSPET!")

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, sb.toString())
            setPackage("com.whatsapp")
        }
        try {
            context.startActivity(sendIntent)
        } catch (_: Exception) {
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, sb.toString())
            }
            context.startActivity(Intent.createChooser(fallback, "Share Order via"))
        }
    }

    fun generateAndShareOrderInvoicePdf(context: Context, order: Order): Result<Unit> {
        return try {
            val doc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0B4F4A")
                textSize = 24f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#4B5E5A")
                textSize = 11f
            }
            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#11211F")
                textSize = 12f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#11211F")
                textSize = 11f
            }
            val bandPaint = Paint().apply { color = Color.parseColor("#0B4F4A") }
            val tintPaint = Paint().apply { color = Color.parseColor("#F0F2EE") }
            val linePaint = Paint().apply { color = Color.parseColor("#C6CCC3"); strokeWidth = 1f }

            // Header bar
            canvas.drawRect(0f, 0f, 595f, 12f, bandPaint)
            canvas.drawText("GSPET", 36f, 52f, titlePaint)
            canvas.drawText("Pet Products Distribution Business · India", 36f, 70f, subPaint)

            headerPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText("TAX INVOICE / ORDER BILL", 559f, 48f, headerPaint)
            subPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText("Order ID: ${order.orderNumber}", 559f, 66f, subPaint)
            canvas.drawText("Date: ${Formatters.shortDate(order.orderDateMillis)}", 559f, 82f, subPaint)
            headerPaint.textAlign = Paint.Align.LEFT
            subPaint.textAlign = Paint.Align.LEFT

            canvas.drawLine(36f, 98f, 559f, 98f, linePaint)

            // Bill To & Order Meta
            var y = 120f
            canvas.drawRect(36f, y - 14f, 559f, y + 62f, tintPaint)
            canvas.drawText("BILL TO", 48f, y, headerPaint)
            canvas.drawText(order.customerName, 48f, y + 18f, bodyPaint)
            if (order.customerMobile.isNotBlank()) canvas.drawText("Mobile: ${order.customerMobile}", 48f, y + 34f, subPaint)
            if (order.customerAddress.isNotBlank()) canvas.drawText(order.customerAddress.take(48), 48f, y + 50f, subPaint)

            canvas.drawText("ORDER DETAILS", 340f, y, headerPaint)
            canvas.drawText("Salesman: ${order.salesmanName}", 340f, y + 18f, bodyPaint)
            canvas.drawText("Status: ${order.orderStatus} · Pay: ${order.paymentStatus}", 340f, y + 34f, subPaint)
            if (order.customerGst.isNotBlank()) canvas.drawText("GSTIN: ${order.customerGst}", 340f, y + 50f, subPaint)

            // Table header
            y = 216f
            canvas.drawRect(36f, y - 16f, 559f, y + 10f, bandPaint)
            val whiteBold = Paint(headerPaint).apply { color = Color.WHITE; textSize = 10.5f }
            canvas.drawText("#", 44f, y, whiteBold)
            canvas.drawText("PRODUCT / BRAND", 70f, y, whiteBold)
            canvas.drawText("QTY", 315f, y, whiteBold)
            canvas.drawText("MRP", 365f, y, whiteBold)
            canvas.drawText("RATE", 428f, y, whiteBold)
            whiteBold.textAlign = Paint.Align.RIGHT
            canvas.drawText("AMOUNT", 551f, y, whiteBold)

            // Items
            y += 26f
            order.items.forEachIndexed { idx, item ->
                if (y > 720f) return@forEachIndexed
                if (idx % 2 == 1) {
                    canvas.drawRect(36f, y - 13f, 559f, y + 11f, tintPaint)
                }
                canvas.drawText("${idx + 1}", 44f, y, bodyPaint)
                canvas.drawText("${item.productName.take(30)} (${item.brand.take(12)})", 70f, y, bodyPaint)
                canvas.drawText("${item.quantity}", 320f, y, bodyPaint)
                canvas.drawText(Formatters.rupee(item.mrp), 365f, y, subPaint)
                canvas.drawText(Formatters.rupee(item.sellingPrice), 428f, y, bodyPaint)
                bodyPaint.textAlign = Paint.Align.RIGHT
                canvas.drawText(Formatters.rupee(item.lineTotal), 551f, y, bodyPaint)
                bodyPaint.textAlign = Paint.Align.LEFT
                y += 26f
            }

            canvas.drawLine(36f, y + 4f, 559f, y + 4f, linePaint)
            y += 28f

            // Totals
            drawTotalRow(canvas, "Subtotal", Formatters.rupee(order.totalAmount), y, bodyPaint)
            y += 20f
            drawTotalRow(canvas, "Discount", "-${Formatters.rupee(order.discountAmount)}", y, subPaint)
            y += 24f
            canvas.drawRect(330f, y - 16f, 559f, y + 12f, tintPaint)
            drawTotalRow(canvas, "FINAL AMOUNT", Formatters.rupee(order.finalAmount), y, headerPaint)
            y += 28f
            drawTotalRow(canvas, "Amount Paid", Formatters.rupee(order.amountPaid), y, bodyPaint)
            y += 20f
            val due = (order.finalAmount - order.amountPaid).coerceAtLeast(0.0)
            drawTotalRow(canvas, "Balance Due", Formatters.rupee(due), y, headerPaint)

            if (order.notes.isNotBlank()) {
                canvas.drawText("Notes: ${order.notes.take(80)}", 36f, 760f, subPaint)
            }
            canvas.drawLine(36f, 790f, 559f, 790f, linePaint)
            canvas.drawText("This is a computer-generated invoice from GSPET Business App.", 36f, 812f, subPaint)

            doc.finishPage(page)

            val dir = File(context.cacheDir, "invoices").apply { mkdirs() }
            val file = File(dir, "GSPET_Invoice_${order.orderNumber}.pdf")
            FileOutputStream(file).use { doc.writeTo(it) }
            doc.close()

            shareFile(context, file, "application/pdf", "Share GSPET Invoice")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun generateAndShareSalesReportPdf(
        context: Context,
        periodLabel: String,
        orders: List<Order>,
        products: List<Product>
    ): Result<Unit> {
        return try {
            val doc = PdfDocument()
            val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
            val canvas = page.canvas

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0B4F4A")
                textSize = 20f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val headPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#11211F")
                textSize = 11.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#11211F")
                textSize = 10f
            }
            val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#4B5E5A")
                textSize = 10f
            }

            val totalSales = orders.filter { it.orderStatus != "REJECTED" }.sumOf { it.finalAmount }
            val pendingPayments = orders.filter { it.orderStatus != "REJECTED" }.sumOf { (it.finalAmount - it.amountPaid).coerceAtLeast(0.0) }
            val lowStockCount = products.count { it.stockQty <= it.lowStockThreshold }

            canvas.drawText("GSPET — $periodLabel Sales Report", 36f, 48f, titlePaint)
            canvas.drawText("Generated: ${Formatters.dateTime(System.currentTimeMillis())}", 36f, 66f, mutedPaint)

            canvas.drawText("Total Orders: ${orders.size}   |   Sales: ${Formatters.rupee(totalSales)}", 36f, 96f, headPaint)
            canvas.drawText("Pending Payments: ${Formatters.rupee(pendingPayments)}   |   Low Stock SKUs: $lowStockCount", 36f, 114f, headPaint)

            var y = 148f
            canvas.drawText("ORDER ID", 36f, y, headPaint)
            canvas.drawText("CUSTOMER", 145f, y, headPaint)
            canvas.drawText("SALESMAN", 290f, y, headPaint)
            canvas.drawText("STATUS", 400f, y, headPaint)
            headPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText("AMOUNT", 559f, y, headPaint)
            headPaint.textAlign = Paint.Align.LEFT
            y += 20f

            orders.take(28).forEach { o ->
                canvas.drawText(o.orderNumber, 36f, y, bodyPaint)
                canvas.drawText(o.customerName.take(20), 145f, y, bodyPaint)
                canvas.drawText(o.salesmanName.take(15), 290f, y, mutedPaint)
                canvas.drawText(o.orderStatus, 400f, y, mutedPaint)
                bodyPaint.textAlign = Paint.Align.RIGHT
                canvas.drawText(Formatters.rupee(o.finalAmount), 559f, y, bodyPaint)
                bodyPaint.textAlign = Paint.Align.LEFT
                y += 21f
            }

            doc.finishPage(page)
            val dir = File(context.cacheDir, "reports").apply { mkdirs() }
            val file = File(dir, "GSPET_Sales_${periodLabel.replace(" ", "_")}.pdf")
            FileOutputStream(file).use { doc.writeTo(it) }
            doc.close()

            shareFile(context, file, "application/pdf", "Export Sales PDF")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun exportOrdersCsv(context: Context, periodLabel: String, orders: List<Order>): Result<Unit> {
        return try {
            val sb = StringBuilder()
            sb.append('\uFEFF') // UTF-8 BOM for proper Excel ₹ rendering
            sb.appendLine("Order ID,Date,Salesman,Customer,Mobile,GSTIN,Product,Brand,Qty,MRP Total,Subtotal,Discount,Final Amount,Amount Paid,Balance Due,Payment Status,Order Status")
            orders.forEach { o ->
                val due = (o.finalAmount - o.amountPaid).coerceAtLeast(0.0)
                sb.appendLine(
                    listOf(
                        o.orderNumber,
                        Formatters.shortDate(o.orderDateMillis),
                        o.salesmanName,
                        o.customerName,
                        o.customerMobile,
                        o.customerGst,
                        o.primaryProductName,
                        o.primaryBrand,
                        o.totalQuantity.toString(),
                        o.totalMrp.toString(),
                        o.totalAmount.toString(),
                        o.discountAmount.toString(),
                        o.finalAmount.toString(),
                        o.amountPaid.toString(),
                        due.toString(),
                        o.paymentStatus,
                        o.orderStatus
                    ).joinToString(",") { csvEscape(it) }
                )
            }
            val dir = File(context.cacheDir, "reports").apply { mkdirs() }
            val file = File(dir, "GSPET_Orders_${periodLabel.replace(" ", "_")}.csv")
            file.writeText(sb.toString(), Charsets.UTF_8)
            shareFile(context, file, "text/csv", "Export Orders Excel (CSV)")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun exportInventoryCsv(context: Context, products: List<Product>): Result<Unit> {
        return try {
            val sb = StringBuilder()
            sb.append('\uFEFF')
            sb.appendLine("SKU,Product Name,Brand,Category,Unit,MRP,Purchase Price,Selling Price,Stock Qty,Low Stock Limit,Status")
            products.forEach { p ->
                sb.appendLine(
                    listOf(
                        p.sku,
                        p.name,
                        p.brand,
                        p.category,
                        p.unit,
                        p.mrp.toString(),
                        p.purchasePrice.toString(),
                        p.sellingPrice.toString(),
                        p.stockQty.toString(),
                        p.lowStockThreshold.toString(),
                        p.status
                    ).joinToString(",") { csvEscape(it) }
                )
            }
            val dir = File(context.cacheDir, "reports").apply { mkdirs() }
            val file = File(dir, "GSPET_Inventory.csv")
            file.writeText(sb.toString(), Charsets.UTF_8)
            shareFile(context, file, "text/csv", "Export Inventory CSV")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun drawTotalRow(canvas: Canvas, label: String, value: String, y: Float, paint: Paint) {
        canvas.drawText(label, 340f, y, paint)
        paint.textAlign = Paint.Align.RIGHT
        canvas.drawText(value, 551f, y, paint)
        paint.textAlign = Paint.Align.LEFT
    }

    private fun csvEscape(value: String): String {
        val cleaned = value.replace("\"", "\"\"")
        return "\"$cleaned\""
    }

    private fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = fileUri(context, file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }
}
