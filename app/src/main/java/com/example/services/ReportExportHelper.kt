package com.example.services

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import com.example.data.Business
import com.example.data.DailyClose
import com.example.data.ExpenseRecord
import com.example.data.FinancialSummary
import com.example.data.PosOrder
import java.io.FileOutputStream
import java.util.Locale

object ReportExportHelper {

    fun shareFinancialCsv(
        context: Context,
        business: Business,
        summary: FinancialSummary,
        orders: List<PosOrder>,
        expenses: List<ExpenseRecord>,
        closes: List<DailyClose>
    ) {
        val cur = business.currencyCode
        val csv = buildString {
            appendLine("INNKEEPER FINANCIAL & OPERATIONS EXPORT")
            appendLine("Property,${business.name}")
            appendLine("Type,${business.businessType}")
            appendLine("Operating Day,${business.operatingDay}")
            appendLine("Currency,$cur")
            appendLine()
            appendLine("PROFIT & LOSS SUMMARY")
            appendLine("Metric,Amount ($cur),Formula / Note")
            appendLine("Revenue,${fmt(summary.revenue)},Completed non-reversed POS orders")
            appendLine("Opening Inventory,${fmt(summary.openingInventoryValue)},Current + Consumption - Receipts")
            appendLine("Stock Purchases,${fmt(summary.stockPurchases)},Separated from COGS until consumed")
            appendLine("Closing Inventory,${fmt(summary.closingInventoryValue)},Current stock valuation")
            appendLine("COGS,${fmt(summary.cogs)},Opening + Purchases - Closing")
            appendLine("Gross Profit,${fmt(summary.grossProfit)},Revenue - COGS")
            appendLine("Operating Expenses,${fmt(summary.operatingExpenses)},Payroll/Rent/Utilities/Maintenance/Taxes/Other")
            appendLine("Net Profit,${fmt(summary.netProfit)},Gross Profit - Operating Expenses")
            appendLine("Cash Flow,${fmt(summary.cashFlow)},Money Received - Money Paid")
            appendLine()
            appendLine("DAILY CLOSING SNAPSHOTS")
            appendLine("Operating Day,Total Sales,Recorded Cash,Physical Cash,Cash Variance,M-Pesa Manual,M-Pesa Verified,M-Pesa Variance,Closed By,Active Role")
            closes.forEach { c ->
                appendLine("${c.operatingDay},${fmt(c.totalSales)},${fmt(c.recordedCash)},${fmt(c.physicalCash)},${fmt(c.cashVariance)},${fmt(c.recordedMpesaManual)},${fmt(c.recordedMpesaVerified)},${fmt(c.mpesaVariance)},${c.closedByName},${c.activeRole}")
            }
            appendLine()
            appendLine("RECENT ORDERS")
            appendLine("Order No,Receipt No,Day,Table/Room,Status,Total,Paid,Waiter,Role")
            orders.take(50).forEach { o ->
                appendLine("${o.orderNumber},${o.receiptNumber},${o.operatingDay},${o.tableOrRoom},${o.status},${fmt(o.totalAmount)},${fmt(o.paidAmount)},${o.waiterName},${o.activeRole}")
            }
            appendLine()
            appendLine("EXPENSES")
            appendLine("Day,Category,Description,Amount,Method,Actor,Role")
            expenses.take(50).forEach { e ->
                appendLine("${e.operatingDay},${e.category},\"${e.description.replace("\"", "'")}\",${fmt(e.amount)},${e.paymentMethod},${e.actorName},${e.activeRole}")
            }
        }

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_SUBJECT, "Innkeeper Report - ${business.name} (${business.operatingDay})")
            putExtra(Intent.EXTRA_TEXT, csv)
        }
        val chooser = Intent.createChooser(sendIntent, "Export Innkeeper Spreadsheet (CSV)")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    fun printFinancialPdf(
        context: Context,
        business: Business,
        summary: FinancialSummary,
        closes: List<DailyClose>
    ) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val jobName = "Innkeeper_${business.name}_${business.operatingDay}"
        printManager.print(
            jobName,
            object : PrintDocumentAdapter() {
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
                    val info = PrintDocumentInfo.Builder("$jobName.pdf")
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .setPageCount(1)
                        .build()
                    callback.onLayoutFinished(info, true)
                }

                override fun onWrite(
                    pages: Array<out PageRange>?,
                    destination: ParcelFileDescriptor,
                    cancellationSignal: CancellationSignal?,
                    callback: WriteResultCallback
                ) {
                    val pdf = PdfDocument()
                    val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
                    val page = pdf.startPage(pageInfo)
                    drawPdfReport(page.canvas, business, summary, closes)
                    pdf.finishPage(page)

                    try {
                        FileOutputStream(destination.fileDescriptor).use { out ->
                            pdf.writeTo(out)
                        }
                        callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                    } catch (e: Exception) {
                        callback.onWriteFailed(e.message)
                    } finally {
                        pdf.close()
                    }
                }
            },
            null
        )
    }

    private fun drawPdfReport(
        canvas: Canvas,
        business: Business,
        summary: FinancialSummary,
        closes: List<DailyClose>
    ) {
        val cur = business.currencyCode
        val titlePaint = Paint().apply {
            color = Color.parseColor("#183A32")
            textSize = 22f
            isFakeBoldText = true
        }
        val subPaint = Paint().apply {
            color = Color.parseColor("#53635E")
            textSize = 12f
        }
        val sectionPaint = Paint().apply {
            color = Color.parseColor("#183A32")
            textSize = 14f
            isFakeBoldText = true
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#26332F")
            textSize = 12f
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#D5B77A")
            strokeWidth = 2f
        }

        var y = 52f
        canvas.drawText("innkeeper — Financial & Operations Report", 40f, y, titlePaint)
        y += 20f
        canvas.drawText("Property: ${business.name} (${business.businessType}) | Day: ${business.operatingDay}", 40f, y, subPaint)
        y += 14f
        canvas.drawLine(40f, y, 555f, y, linePaint)
        y += 28f

        canvas.drawText("Profit & Loss and Cash Flow Summary ($cur)", 40f, y, sectionPaint)
        y += 22f
        val rows = listOf(
            "Revenue" to fmt(summary.revenue),
            "Stock Purchases (Excluded from COGS until consumed)" to fmt(summary.stockPurchases),
            "COGS (Opening + Purchases - Closing)" to fmt(summary.cogs),
            "Gross Profit (Revenue - COGS)" to fmt(summary.grossProfit),
            "Operating Expenses" to fmt(summary.operatingExpenses),
            "Net Profit (Gross Profit - Operating Expenses)" to fmt(summary.netProfit),
            "Cash Flow (Money Received - Money Paid)" to fmt(summary.cashFlow),
            "Current Closing Stock Value" to fmt(summary.closingInventoryValue),
            "Recorded Wastage Value" to fmt(summary.wastageValue)
        )
        rows.forEach { (label, valStr) ->
            canvas.drawText(label, 40f, y, bodyPaint)
            canvas.drawText("$cur $valStr", 430f, y, bodyPaint)
            y += 20f
        }

        y += 20f
        canvas.drawText("Recent Daily Closing Snapshots", 40f, y, sectionPaint)
        y += 20f
        closes.take(10).forEach { c ->
            canvas.drawText(
                "${c.operatingDay}  |  Sales: $cur ${fmt(c.totalSales)}  |  Cash Var: ${fmt(c.cashVariance)}  |  M-Pesa Var: ${fmt(c.mpesaVariance)}  |  By ${c.closedByName}",
                40f,
                y,
                bodyPaint
            )
            y += 18f
        }
    }

    private fun fmt(v: Double): String = String.format(Locale.US, "%.2f", v)
}
