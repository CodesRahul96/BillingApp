package com.snackcenter.pos.printer

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.util.Log
import com.snackcenter.pos.data.Bill
import com.snackcenter.pos.data.BillItem
import com.snackcenter.pos.data.ShopSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class BluetoothPrinterHelper(private val context: Context) {

    companion object {
        private const val TAG = "PrinterHelper"
        // Standard SPP UUID for serial bluetooth communications
        private val SPP_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

        // ESC/POS Commands
        private val ESC_ALIGN_LEFT = byteArrayOf(0x1B, 0x61, 0x00)
        private val ESC_ALIGN_CENTER = byteArrayOf(0x1B, 0x61, 0x01)
        private val ESC_ALIGN_RIGHT = byteArrayOf(0x1B, 0x61, 0x02)
        private val ESC_FONT_DOUBLE = byteArrayOf(0x1D, 0x21, 0x11)
        private val ESC_FONT_NORMAL = byteArrayOf(0x1D, 0x21, 0x00)
        private val ESC_INIT = byteArrayOf(0x1B, 0x40)
        private val ESC_FEED_AND_CUT = byteArrayOf(0x0A, 0x0A, 0x0A, 0x1D, 0x56, 0x42, 0x00)
    }

    private val bluetoothAdapter: BluetoothAdapter? by lazy {
        val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? android.bluetooth.BluetoothManager
        bluetoothManager?.adapter
    }

    /**
     * Lists paired Bluetooth devices on the host device.
     */
    @SuppressLint("MissingPermission")
    fun getPairedDevices(): List<BluetoothDevice> {
        return try {
            if (bluetoothAdapter?.isEnabled == true) {
                bluetoothAdapter?.bondedDevices?.toList() ?: emptyList()
            } else {
                emptyList()
            }
        } catch (e: SecurityException) {
            Log.e(TAG, "Bluetooth permissions not granted", e)
            emptyList()
        }
    }

    /**
     * Connects and prints a bill receipt on the paired Bluetooth printer.
     */
    @SuppressLint("MissingPermission")
    suspend fun printReceipt(
        settings: ShopSettings,
        bill: Bill,
        items: List<BillItem>
    ): Boolean = withContext(Dispatchers.IO) {
        val macAddress = settings.printerMacAddress
        if (macAddress.isEmpty()) {
            Log.w(TAG, "No printer MAC address set in settings")
            return@withContext false
        }

        val device = try {
            bluetoothAdapter?.getRemoteDevice(macAddress)
        } catch (e: IllegalArgumentException) {
            Log.e(TAG, "Invalid MAC Address: $macAddress", e)
            return@withContext false
        } ?: return@withContext false

        var socket: BluetoothSocket? = null
        return@withContext try {
            socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
            socket.connect()

            val outputStream = socket.outputStream

            // Format parameters
            val theme = settings.receiptTheme
            val charWidth = if (settings.printerPaperSize == 80) 48 else 32
            val lineSeparator = when (theme) {
                "VIBRANT" -> "*~".repeat(charWidth / 2)
                "ECO" -> ".".repeat(charWidth)
                else -> "-".repeat(charWidth) // CLASSIC
            }
            val doubleLineSeparator = when (theme) {
                "VIBRANT" -> "#=".repeat(charWidth / 2)
                "ECO" -> "-".repeat(charWidth)
                else -> "=".repeat(charWidth) // CLASSIC
            }

            val sdf = SimpleDateFormat("dd-MM-yyyy HH:mm", Locale.getDefault())
            val dateStr = sdf.format(Date(bill.timestamp))

            // 1. Initialize
            outputStream.write(ESC_INIT)

            // 2. Shop Title
            outputStream.write(ESC_ALIGN_CENTER)
            if (theme != "ECO") {
                outputStream.write(ESC_FONT_DOUBLE)
            }
            val titleText = when (theme) {
                "VIBRANT" -> "*** ${settings.shopName.uppercase(Locale.getDefault())} ***\n"
                else -> "${settings.shopName}\n"
            }
            outputStream.write(titleText.toByteArray(Charsets.US_ASCII))
            outputStream.write(ESC_FONT_NORMAL)

            // 3. Shop Details
            outputStream.write("Tel: ${settings.phoneNumber}\n".toByteArray(Charsets.US_ASCII))
            outputStream.write("$doubleLineSeparator\n".toByteArray(Charsets.US_ASCII))

            // 4. Invoice Header
            outputStream.write(ESC_ALIGN_LEFT)
            outputStream.write("Bill No: #${bill.id}\n".toByteArray(Charsets.US_ASCII))
            outputStream.write("Date   : $dateStr\n".toByteArray(Charsets.US_ASCII))
            outputStream.write("$lineSeparator\n".toByteArray(Charsets.US_ASCII))

            // 5. Column Headers
            if (charWidth == 48) {
                // 3-inch layout: Item (24 chars) | Qty (6 chars) | Price (8 chars) | Total (10 chars)
                val header = String.format("%-24s %6s %8s %10s\n", "ITEM", "QTY", "RATE", "TOTAL")
                outputStream.write(header.toByteArray(Charsets.US_ASCII))
            } else {
                // 2-inch layout: Item (14 chars) | Qty (4 chars) | Price (6 chars) | Total (8 chars)
                val header = String.format("%-14s %4s %6s %8s\n", "ITEM", "QTY", "RATE", "TOTAL")
                outputStream.write(header.toByteArray(Charsets.US_ASCII))
            }
            outputStream.write("$lineSeparator\n".toByteArray(Charsets.US_ASCII))

            // 6. Items List
            for (item in items) {
                val totalItemPrice = item.quantity * item.pricePerUnit
                val itemNameFormatted = if (item.itemName.length > (charWidth - 20)) {
                    item.itemName.substring(0, charWidth - 23) + ".."
                } else {
                    item.itemName
                }

                if (charWidth == 48) {
                    val line = String.format(
                        "%-24s %6d %8.2f %10.2f\n",
                        itemNameFormatted, item.quantity, item.pricePerUnit, totalItemPrice
                    )
                    outputStream.write(line.toByteArray(Charsets.US_ASCII))
                } else {
                    val line = String.format(
                        "%-14s %4d %6.1f %8.1f\n",
                        itemNameFormatted, item.quantity, item.pricePerUnit, totalItemPrice
                    )
                    outputStream.write(line.toByteArray(Charsets.US_ASCII))
                }
            }
            outputStream.write("$lineSeparator\n".toByteArray(Charsets.US_ASCII))

            // 7. Totals
            outputStream.write(ESC_ALIGN_RIGHT)
            val subtotalText = String.format("SUBTOTAL: Rs.%.2f\n", bill.totalAmount)
            outputStream.write(subtotalText.toByteArray(Charsets.US_ASCII))
            outputStream.write("Mode: ${bill.paymentMode}\n".toByteArray(Charsets.US_ASCII))

            if (bill.paymentMode == "CASH") {
                val cashPaidText = String.format("CASH PAID: Rs.%.2f\n", bill.amountPaid)
                val changeText = String.format("CHANGE: Rs.%.2f\n", bill.amountChange)
                outputStream.write(cashPaidText.toByteArray(Charsets.US_ASCII))
                outputStream.write(changeText.toByteArray(Charsets.US_ASCII))
            }

            outputStream.write(ESC_ALIGN_CENTER)
            outputStream.write("$doubleLineSeparator\n".toByteArray(Charsets.US_ASCII))

            when (theme) {
                "VIBRANT" -> {
                    outputStream.write(ESC_FONT_DOUBLE)
                    outputStream.write("THANK YOU!\n=== COME AGAIN ===\n".toByteArray(Charsets.US_ASCII))
                    outputStream.write(ESC_FONT_NORMAL)
                }
                "ECO" -> {
                    outputStream.write("THANKS! COME AGAIN\n".toByteArray(Charsets.US_ASCII))
                }
                else -> { // CLASSIC
                    outputStream.write(ESC_FONT_DOUBLE)
                    outputStream.write("THANK YOU!\nCOME AGAIN\n".toByteArray(Charsets.US_ASCII))
                    outputStream.write(ESC_FONT_NORMAL)
                }
            }

            // 8. Feed and Cut
            if (theme == "ECO") {
                // Eco feed: 1 line feed instead of 3 before cut to save paper
                outputStream.write(byteArrayOf(0x0A, 0x1D, 0x56, 0x42, 0x00))
            } else {
                outputStream.write(ESC_FEED_AND_CUT)
            }
            outputStream.flush()

            true
        } catch (e: IOException) {
            Log.e(TAG, "Error printing receipt", e)
            false
        } finally {
            try {
                socket?.close()
            } catch (e: IOException) {
                Log.e(TAG, "Error closing printer socket", e)
            }
        }
    }
}
