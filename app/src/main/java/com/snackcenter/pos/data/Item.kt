package com.snackcenter.pos.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "items")
data class Item(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val price: Double,
    val category: String, // "Beverages", "Snacks", "Sandwiches", "Chaat", "Extras"
    val isAvailable: Boolean = true, // If false, will be hidden from main billing grid
    val colorHex: String = "#FF9800" // Default warm amber/orange
)
