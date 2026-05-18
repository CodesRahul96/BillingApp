package com.snackcenter.pos.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.snackcenter.pos.data.AppDatabase
import com.snackcenter.pos.data.Bill
import com.snackcenter.pos.data.BillItem
import com.snackcenter.pos.data.BillingRepository
import com.snackcenter.pos.data.Item
import com.snackcenter.pos.data.ShopSettings
import com.snackcenter.pos.printer.BluetoothPrinterHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CartItem(
    val item: Item,
    val quantity: Int,
    val notes: String = ""
) {
    val totalPrice: Double get() = item.price * quantity
}

class BillingViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: BillingRepository
    private val printerHelper: BluetoothPrinterHelper
    private var tts: TextToSpeech? = null

    // User Theme Setting State (Dynamic Light/Dark/System Theme Selection)
    private val _themeMode = MutableStateFlow<String>("SYSTEM") // "SYSTEM", "LIGHT", "DARK"
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    init {
        val database = AppDatabase.getDatabase(application, viewModelScope)
        repository = BillingRepository(database)
        printerHelper = BluetoothPrinterHelper(application)
        
        val sharedPrefs = application.getSharedPreferences("shivmalhar_prefs", Context.MODE_PRIVATE)
        _themeMode.value = sharedPrefs.getString("app_theme", "SYSTEM") ?: "SYSTEM"

        // Initialize TextToSpeech engine with standard Indian English locale
        tts = TextToSpeech(application) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale("en", "IN")
            }
        }
    }

    // 1. Database Flows
    val allItems: StateFlow<List<Item>> = repository.allItems.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val availableItems: StateFlow<List<Item>> = repository.availableItems.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val shopSettings: StateFlow<ShopSettings> = repository.shopSettings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ShopSettings()
    )

    val todayBills: StateFlow<List<Bill>> = repository.getTodayBills().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val todayBillItems: StateFlow<List<BillItem>> = repository.getTodayBillItems().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // 2. Local Cart States
    private val _cart = MutableStateFlow<List<CartItem>>(emptyList())
    val cart: StateFlow<List<CartItem>> = _cart.asStateFlow()

    val cartTotal: StateFlow<Double> = _cart.combine(_cart) { list, _ ->
        list.sumOf { it.totalPrice }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = 0.0
    )

    // 3. Bluetooth Printer States
    private val _pairedDevices = MutableStateFlow<List<android.bluetooth.BluetoothDevice>>(emptyList())
    val pairedDevices: StateFlow<List<android.bluetooth.BluetoothDevice>> = _pairedDevices.asStateFlow()

    private val _printState = MutableStateFlow<String>("IDLE") // "IDLE", "PRINTING", "SUCCESS", "ERROR"
    val printState: StateFlow<String> = _printState.asStateFlow()

    init {
        refreshBluetoothDevices()
    }

    // 4. Cart Operations (Optimized for lightning speed)
    fun addToCart(item: Item) {
        val currentList = _cart.value.toMutableList()
        val index = currentList.indexOfFirst { it.item.id == item.id }
        if (index != -1) {
            currentList[index] = currentList[index].copy(quantity = currentList[index].quantity + 1)
        } else {
            currentList.add(CartItem(item, 1))
        }
        _cart.value = currentList
    }

    fun removeFromCart(item: Item) {
        val currentList = _cart.value.toMutableList()
        val index = currentList.indexOfFirst { it.item.id == item.id }
        if (index != -1) {
            val currentQty = currentList[index].quantity
            if (currentQty > 1) {
                currentList[index] = currentList[index].copy(quantity = currentQty - 1)
            } else {
                currentList.removeAt(index)
            }
            _cart.value = currentList
        }
    }

    fun clearCart() {
        _cart.value = emptyList()
    }

    fun updateCartItemNotes(item: Item, notes: String) {
        val currentList = _cart.value.toMutableList()
        val index = currentList.indexOfFirst { it.item.id == item.id }
        if (index != -1) {
            currentList[index] = currentList[index].copy(notes = notes)
            _cart.value = currentList
        }
    }

    fun speak(text: String) {
        try {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, null)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // 5. Checkout Transaction Process
    fun checkout(
        paymentMode: String, // "CASH", "ONLINE"
        amountPaid: Double,
        amountChange: Double,
        onComplete: (Long, Bill, List<BillItem>) -> Unit
    ) {
        val itemsInCart = _cart.value
        val total = cartTotal.value
        if (itemsInCart.isEmpty() || total <= 0.0) return

        viewModelScope.launch {
            val newBill = Bill(
                totalAmount = total,
                paymentMode = paymentMode,
                amountPaid = if (paymentMode == "ONLINE") total else amountPaid,
                amountChange = if (paymentMode == "ONLINE") 0.0 else amountChange
            )
            
            val billItems = itemsInCart.map { cartItem ->
                val finalName = if (cartItem.notes.isNotEmpty()) {
                    "${cartItem.item.name} (${cartItem.notes})"
                } else {
                    cartItem.item.name
                }
                BillItem(
                    billId = 0L, // Will be set in repo transaction
                    itemName = finalName,
                    quantity = cartItem.quantity,
                    pricePerUnit = cartItem.item.price
                )
            }

            val billId = repository.saveBill(newBill, billItems)
            val finalizedBill = newBill.copy(id = billId)
            
            // Soundbox payment voice alert trigger
            if (paymentMode == "ONLINE") {
                speak("Payment of ${total.toInt()} Rupees received successfully via U P I online!")
            } else {
                speak("Order completed with Cash of ${total.toInt()} Rupees!")
            }

            // Execute onComplete logic
            onComplete(billId, finalizedBill, billItems)
            
            // Auto-clear cart for next transaction
            clearCart()
        }
    }

    // 6. Admin Actions (Settings & Inventory updates)
    fun saveMenuItem(item: Item) {
        viewModelScope.launch {
            repository.saveItem(item)
        }
    }

    fun deleteMenuItem(item: Item) {
        viewModelScope.launch {
            repository.deleteItem(item)
        }
    }

    fun updateShopSettings(settings: ShopSettings) {
        viewModelScope.launch {
            repository.saveShopSettings(settings)
            refreshBluetoothDevices()
        }
    }

    fun clearAllSalesData() {
        viewModelScope.launch {
            repository.resetAllData()
        }
    }

    // 7. Bluetooth Printing & Discovery
    fun refreshBluetoothDevices() {
        _pairedDevices.value = printerHelper.getPairedDevices()
    }

    fun triggerPrint(bill: Bill, items: List<BillItem>) {
        val currentSettings = shopSettings.value
        if (currentSettings.printerMacAddress.isEmpty()) {
            _printState.value = "ERROR"
            Toast.makeText(getApplication(), "Setup a Bluetooth Printer in Settings first!", Toast.LENGTH_LONG).show()
            return
        }

        viewModelScope.launch {
            _printState.value = "PRINTING"
            val success = printerHelper.printReceipt(currentSettings, bill, items)
            _printState.value = if (success) "SUCCESS" else "ERROR"
            
            if (!success) {
                Toast.makeText(getApplication(), "Printing failed. Check printer connection!", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // 8. Receipt Generation and Management
    fun buildReceiptText(bill: Bill, items: List<BillItem>): String {
        val settings = shopSettings.value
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

        val builder = java.lang.StringBuilder()
        
        // Shop Name
        builder.append(centerText(settings.shopName.uppercase(Locale.getDefault()), charWidth)).append("\n")
        
        // Shop Details
        builder.append(centerText("Tel: ${settings.phoneNumber}", charWidth)).append("\n")
        builder.append(doubleLineSeparator).append("\n")

        // Bill Header
        builder.append("Bill No: #${bill.id}\n")
        builder.append("Date   : $dateStr\n")
        builder.append(lineSeparator).append("\n")

        // Columns Header
        if (charWidth == 48) {
            builder.append(String.format("%-24s %6s %8s %10s\n", "ITEM", "QTY", "RATE", "TOTAL"))
        } else {
            builder.append(String.format("%-14s %4s %6s %8s\n", "ITEM", "QTY", "RATE", "TOTAL"))
        }
        builder.append(lineSeparator).append("\n")

        // Items
        for (item in items) {
            val totalItemPrice = item.quantity * item.pricePerUnit
            val itemNameFormatted = if (item.itemName.length > (charWidth - 20)) {
                item.itemName.substring(0, charWidth - 23) + ".."
            } else {
                item.itemName
            }

            if (charWidth == 48) {
                builder.append(String.format(
                    "%-24s %6d %8.2f %10.2f\n",
                    itemNameFormatted, item.quantity, item.pricePerUnit, totalItemPrice
                ))
            } else {
                builder.append(String.format(
                    "%-14s %4d %6.1f %8.1f\n",
                    itemNameFormatted, item.quantity, item.pricePerUnit, totalItemPrice
                ))
            }
        }
        builder.append(lineSeparator).append("\n")

        // Subtotal & totals
        builder.append(String.format("SUBTOTAL: Rs.%.2f\n", bill.totalAmount))
        builder.append("Mode: ${bill.paymentMode}\n")

        if (bill.paymentMode == "CASH") {
            builder.append(String.format("CASH PAID: Rs.%.2f\n", bill.amountPaid))
            builder.append(String.format("CHANGE: Rs.%.2f\n", bill.amountChange))
        }

        builder.append(doubleLineSeparator).append("\n")

        // Footer
        when (theme) {
            "VIBRANT" -> {
                builder.append(centerText("THANK YOU!", charWidth)).append("\n")
                builder.append(centerText("=== COME AGAIN ===", charWidth)).append("\n")
            }
            "ECO" -> {
                builder.append(centerText("THANKS! COME AGAIN", charWidth)).append("\n")
            }
            else -> {
                builder.append(centerText("THANK YOU!", charWidth)).append("\n")
                builder.append(centerText("COME AGAIN", charWidth)).append("\n")
            }
        }

        return builder.toString()
    }

    private fun centerText(text: String, width: Int): String {
        if (text.length >= width) return text
        val padding = (width - text.length) / 2
        return " ".repeat(padding) + text
    }

    fun downloadReceiptFile(context: Context, bill: Bill, items: List<BillItem>) {
        val receiptText = buildReceiptText(bill, items)
        val fileName = "Shivmalhar_POS_Bill_${bill.id}.txt"
        
        try {
            val contentResolver = context.contentResolver
            val contentValues = android.content.ContentValues().apply {
                put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "text/plain")
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                    put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS)
                }
            }
            
            val uri = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                contentResolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
            } else {
                val downloadsDir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)
                val file = java.io.File(downloadsDir, fileName)
                java.io.FileOutputStream(file).use { out ->
                    out.write(receiptText.toByteArray())
                }
                Toast.makeText(context, "Saved to Downloads: ${file.absolutePath}", Toast.LENGTH_LONG).show()
                return
            }

            if (uri != null) {
                contentResolver.openOutputStream(uri).use { outputStream ->
                    outputStream?.write(receiptText.toByteArray())
                }
                Toast.makeText(context, "Saved to Downloads: $fileName", Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(context, "Error saving file", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(context, "Failed to download: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
        }
    }

    fun shareReceiptIntent(context: Context, bill: Bill, items: List<BillItem>) {
        val receiptText = buildReceiptText(bill, items)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, receiptText)
        }
        
        try {
            val whatsappIntent = Intent(Intent.ACTION_SEND).apply {
                `package` = "com.whatsapp"
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, receiptText)
            }
            context.startActivity(whatsappIntent)
        } catch (e: Exception) {
            val chooser = Intent.createChooser(shareIntent, "Share Receipt")
            context.startActivity(chooser)
        }
    }

    // 6. User Theme Setting State (Dynamic Light/Dark/System Theme Selection)
    fun setThemeMode(mode: String) {
        _themeMode.value = mode
        val sharedPrefs = getApplication<Application>().getSharedPreferences("shivmalhar_prefs", Context.MODE_PRIVATE)
        sharedPrefs.edit().putString("app_theme", mode).apply()
    }

    override fun onCleared() {
        super.onCleared()
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // CSV Sales Report Exporter for Business Intelligence sharing
    fun exportSalesReportToCsv(context: Context) {
        viewModelScope.launch {
            try {
                val bills = todayBills.value
                val allItems = todayBillItems.value
                
                if (bills.isEmpty()) {
                    Toast.makeText(context, "No sales recorded today to export!", Toast.LENGTH_SHORT).show()
                    return@launch
                }

                val csvBuilder = java.lang.StringBuilder()
                csvBuilder.append("Bill ID,Timestamp,Total Amount,Payment Mode,Amount Paid,Amount Change,Items Ordered\n")

                for (bill in bills) {
                    val sdf = SimpleDateFormat("dd-MM-yyyy HH:mm:ss", Locale.getDefault())
                    val dateStr = sdf.format(Date(bill.timestamp))
                    
                    val itemsForBill = allItems.filter { it.billId == bill.id }
                    val itemsText = itemsForBill.joinToString("; ") { "${it.itemName} (x${it.quantity})" }

                    csvBuilder.append("${bill.id},")
                    csvBuilder.append("$dateStr,")
                    csvBuilder.append("${bill.totalAmount},")
                    csvBuilder.append("${bill.paymentMode},")
                    csvBuilder.append("${bill.amountPaid},")
                    csvBuilder.append("${bill.amountChange},")
                    csvBuilder.append("\"$itemsText\"\n")
                }

                val dateFileNameSuffix = SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(Date())
                val fileName = "POS_Sales_Report_$dateFileNameSuffix.csv"
                
                val contentResolver = context.contentResolver
                val contentValues = android.content.ContentValues().apply {
                    put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "text/csv")
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                        put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS)
                    }
                }

                val uri = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                    contentResolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
                } else {
                    val downloadsDir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)
                    val file = java.io.File(downloadsDir, fileName)
                    java.io.FileOutputStream(file).use { out ->
                        out.write(csvBuilder.toString().toByteArray())
                    }
                    Toast.makeText(context, "Saved to Downloads: ${file.absolutePath}", Toast.LENGTH_LONG).show()
                    return@launch
                }

                if (uri != null) {
                    contentResolver.openOutputStream(uri).use { outputStream ->
                        outputStream?.write(csvBuilder.toString().toByteArray())
                    }
                    Toast.makeText(context, "Sales Report saved to Downloads: $fileName", Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(context, "Error creating CSV file stream", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                e.printStackTrace()
                Toast.makeText(context, "Export failed: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Factory to construct AndroidViewModel with application parameters
    class Factory(private val application: Application) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(BillingViewModel::class.java)) {
                @Suppress("UNCHECKED_CAST")
                return BillingViewModel(application) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}
