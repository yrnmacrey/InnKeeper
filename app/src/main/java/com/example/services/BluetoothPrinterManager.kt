package com.example.services

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.data.Business
import com.example.data.OrderLineItem
import com.example.data.PaymentRecord
import com.example.data.PosOrder
import com.example.data.PrepStation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class PairedPrinterDevice(
    val name: String,
    val address: String
)

class BluetoothPrinterManager(private val context: Context) {

    private val sppUuid: UUID = UUID.fromString("00001101-0000-1000-8080-00805F9B34FD")
    private val stdSppUuid: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FD")

    fun hasBluetoothPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun isBluetoothSupported(): Boolean {
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return manager?.adapter != null
    }

    fun isBluetoothEnabled(): Boolean {
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return manager?.adapter?.isEnabled == true
    }

    @SuppressLint("MissingPermission")
    fun getPairedPrinters(): List<PairedPrinterDevice> {
        if (!hasBluetoothPermission()) return emptyList()
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter: BluetoothAdapter = manager?.adapter ?: return emptyList()
        return try {
            adapter.bondedDevices
                ?.map { device ->
                    PairedPrinterDevice(
                        name = device.name ?: "Thermal Printer",
                        address = device.address
                    )
                }
                ?.sortedBy { it.name }
                ?: emptyList()
        } catch (_: SecurityException) {
            emptyList()
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun printTextOverBluetooth(
        deviceAddress: String,
        formattedTicketText: String
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!hasBluetoothPermission()) {
            return@withContext Result.failure(
                SecurityException("Bluetooth permission is required to connect to thermal printers.")
            )
        }
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = manager?.adapter
            ?: return@withContext Result.failure(
                IllegalStateException("Bluetooth adapter is unavailable on this device.")
            )
        if (!adapter.isEnabled) {
            return@withContext Result.failure(
                IllegalStateException("Bluetooth is turned off. Enable Bluetooth to print.")
            )
        }
        if (deviceAddress.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("No printer assigned to this station.")
            )
        }

        return@withContext try {
            val device: BluetoothDevice = adapter.getRemoteDevice(deviceAddress)
            val socket = device.createRfcommSocketToServiceRecord(stdSppUuid)
            adapter.cancelDiscovery()
            socket.connect()
            socket.outputStream.use { out ->
                // ESC/POS init + text + feed + partial cut
                out.write(byteArrayOf(0x1B, 0x40))
                out.write(formattedTicketText.toByteArray(Charsets.UTF_8))
                out.write("\n\n\n".toByteArray(Charsets.UTF_8))
                out.write(byteArrayOf(0x1D, 0x56, 0x41, 0x10))
                out.flush()
            }
            socket.close()
            Result.success("Printed to ${device.name ?: deviceAddress}")
        } catch (e: IOException) {
            Result.failure(IOException("Could not reach Bluetooth printer ($deviceAddress): ${e.message}", e))
        } catch (e: SecurityException) {
            Result.failure(e)
        }
    }

    fun formatCustomerReceipt(
        business: Business,
        order: PosOrder,
        payments: List<PaymentRecord>,
        paperWidthMm: Int,
        duplicateReprint: Boolean
    ): String {
        val cols = if (paperWidthMm >= 80) 44 else 32
        val divider = "-".repeat(cols)
        val currency = business.currencyCode
        val timeStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(
            order.createdAt?.toDate() ?: Date()
        )
        return buildString {
            appendLine(centerText(business.name.uppercase(), cols))
            if (business.receiptHeader.isNotBlank()) {
                appendLine(centerText(business.receiptHeader, cols))
            }
            if (business.address.isNotBlank()) appendLine(centerText(business.address, cols))
            if (business.phone.isNotBlank()) appendLine(centerText("Tel: ${business.phone}", cols))
            if (duplicateReprint) {
                appendLine(divider)
                appendLine(centerText("*** DUPLICATE REPRINT ***", cols))
                appendLine(centerText("Reprint #${order.reprintCount + 1}", cols))
            }
            appendLine(divider)
            appendLine("Receipt: ${order.receiptNumber}")
            appendLine("Order:   ${order.orderNumber}")
            appendLine("Date:    $timeStr")
            appendLine("Table:   ${order.tableOrRoom.ifBlank { "Counter" }}")
            appendLine("Waiter:  ${order.waiterName} (${order.activeRole})")
            appendLine(divider)
            order.items.forEach { item ->
                appendLine(item.name.take(cols))
                appendLine(
                    twoCol(
                        "  ${item.quantity} x ${fmtNum(item.unitPrice)}",
                        "$currency ${fmtNum(item.lineTotal)}",
                        cols
                    )
                )
            }
            appendLine(divider)
            appendLine(twoCol("Subtotal", "$currency ${fmtNum(order.subtotal)}", cols))
            if (order.discountAmount > 0.0) {
                appendLine(twoCol("Discount", "-$currency ${fmtNum(order.discountAmount)}", cols))
            }
            if (order.taxAmount > 0.0) {
                appendLine(twoCol("Tax (${business.taxRatePercent.toInt()}%)", "$currency ${fmtNum(order.taxAmount)}", cols))
            }
            appendLine(twoCol("TOTAL", "$currency ${fmtNum(order.totalAmount)}", cols))
            appendLine(twoCol("PAID", "$currency ${fmtNum(order.paidAmount)}", cols))
            if (order.balanceDue > 0.0) {
                appendLine(twoCol("BALANCE DUE", "$currency ${fmtNum(order.balanceDue)}", cols))
            }
            appendLine("Status: ${order.status}")
            if (payments.isNotEmpty()) {
                appendLine(divider)
                appendLine("TENDERS:")
                payments.forEach { p ->
                    val refPart = if (p.referenceCode.isNotBlank()) " [${p.referenceCode}]" else ""
                    appendLine(twoCol("${p.method}$refPart", "$currency ${fmtNum(p.amount)}", cols))
                }
            }
            appendLine(divider)
            if (business.receiptFooter.isNotBlank()) {
                appendLine(centerText(business.receiptFooter, cols))
            }
        }
    }

    fun formatPrepTicket(
        business: Business,
        order: PosOrder,
        station: PrepStation,
        paperWidthMm: Int
    ): String {
        val cols = if (paperWidthMm >= 80) 44 else 32
        val divider = "=".repeat(cols)
        val stationItems: List<OrderLineItem> = order.items.filter {
            it.prepStation == station.name
        }
        val timeStr = SimpleDateFormat("HH:mm:ss", Locale.US).format(
            order.createdAt?.toDate() ?: Date()
        )
        return buildString {
            appendLine(centerText("${station.displayName.uppercase()} PREP TICKET", cols))
            appendLine(centerText(business.name, cols))
            appendLine(divider)
            appendLine("Order:  ${order.orderNumber}")
            appendLine("Table:  ${order.tableOrRoom.ifBlank { "Counter" }}")
            appendLine("Waiter: ${order.waiterName}")
            appendLine("Time:   $timeStr")
            appendLine(divider)
            stationItems.forEach { item ->
                appendLine("${item.quantity}x  ${item.name}")
                if (item.modifierNote.isNotBlank()) {
                    appendLine("    Note: ${item.modifierNote}")
                }
            }
            if (order.notes.isNotBlank()) {
                appendLine(divider)
                appendLine("Order Note: ${order.notes}")
            }
            appendLine(divider)
        }
    }

    fun formatTestPrint(businessName: String, station: String, paperWidthMm: Int): String {
        val cols = if (paperWidthMm >= 80) 44 else 32
        val divider = "-".repeat(cols)
        return buildString {
            appendLine(centerText("INNKEEPER PRINTER TEST", cols))
            appendLine(divider)
            appendLine("Property: $businessName")
            appendLine("Station:  $station")
            appendLine("Width:    ${paperWidthMm}mm ($cols cols)")
            appendLine("Time:     ${SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())}")
            appendLine(divider)
            appendLine(centerText("Every detail. Under control.", cols))
        }
    }

    private fun centerText(text: String, width: Int): String {
        if (text.length >= width) return text.take(width)
        val left = (width - text.length) / 2
        return " ".repeat(left) + text
    }

    private fun twoCol(left: String, right: String, width: Int): String {
        val space = (width - left.length - right.length).coerceAtLeast(1)
        return left + " ".repeat(space) + right
    }

    private fun fmtNum(v: Double): String = String.format(Locale.US, "%,.2f", v)
}
