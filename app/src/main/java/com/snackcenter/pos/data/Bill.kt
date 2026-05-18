package com.snackcenter.pos.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "bills")
data class Bill(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val totalAmount: Double,
    val paymentMode: String, // "CASH", "ONLINE"
    val amountPaid: Double,  // The physical cash handed over (or total for online)
    val amountChange: Double  // The physical change returned (0 for online)
)
