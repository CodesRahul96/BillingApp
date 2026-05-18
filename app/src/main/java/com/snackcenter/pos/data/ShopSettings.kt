package com.snackcenter.pos.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "shop_settings")
data class ShopSettings(
    @PrimaryKey val id: Int = 1, // Restricts storage to a single active configuration row
    val shopName: String = "Shivmalhar Snack Center",
    val phoneNumber: String = "+91 70303 67063",
    val upiId: String = "pranit_faaaah@okaxis",
    val printerPaperSize: Int = 58, // Width: 58mm (2-inch) or 80mm (3-inch)
    val printerMacAddress: String = "", // Address of paired Bluetooth POS printer
    val receiptTheme: String = "VIBRANT" // Theme: "CLASSIC" (Minimal), "VIBRANT" (Detailed), "ECO" (Compact)
)
