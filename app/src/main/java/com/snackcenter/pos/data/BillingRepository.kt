package com.snackcenter.pos.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Calendar

class BillingRepository(private val database: AppDatabase) {

    private val itemDao = database.itemDao()
    private val billDao = database.billDao()
    private val billItemDao = database.billItemDao()
    private val shopSettingsDao = database.shopSettingsDao()

    // 1. Menu Items Queries
    val allItems: Flow<List<Item>> = itemDao.getAllItems()
    val availableItems: Flow<List<Item>> = itemDao.getAvailableItems()

    suspend fun saveItem(item: Item) {
        if (item.id == 0L) {
            itemDao.insertItem(item)
        } else {
            itemDao.updateItem(item)
        }
    }

    suspend fun deleteItem(item: Item) {
        itemDao.deleteItem(item)
    }

    // 2. Billing & Sales Operations
    val allBills: Flow<List<Bill>> = billDao.getAllBills()

    suspend fun saveBill(bill: Bill, items: List<BillItem>): Long {
        return database.withTransaction {
            val billId = billDao.insertBill(bill)
            val itemsWithCorrectId = items.map { it.copy(billId = billId) }
            billItemDao.insertBillItems(itemsWithCorrectId)
            billId
        }
    }

    fun getItemsForBill(billId: Long): Flow<List<BillItem>> {
        return billItemDao.getItemsForBill(billId)
    }

    // 3. Analytics & End of Day Summaries (filtered to current calendar day)
    fun getTodayBills(): Flow<List<Bill>> {
        val start = getStartOfToday()
        val end = getEndOfToday()
        return billDao.getBillsInRange(start, end)
    }

    fun getTodayBillItems(): Flow<List<BillItem>> {
        val start = getStartOfToday()
        val end = getEndOfToday()
        return billItemDao.getBillItemsInRange(start, end)
    }

    suspend fun resetAllData() {
        database.withTransaction {
            billDao.clearAllBills()
            // Cascading deletes will automatically wipe bill_items as well.
        }
    }

    // 4. Shop Configuration Settings
    val shopSettings: Flow<ShopSettings> = shopSettingsDao.getSettings().map {
        it ?: ShopSettings() // Provide default settings if row doesn't exist
    }

    suspend fun saveShopSettings(settings: ShopSettings) {
        shopSettingsDao.insertOrUpdateSettings(settings.copy(id = 1)) // Enforce single row
    }

    // Time calculations
    private fun getStartOfToday(): Long {
        val calendar = Calendar.getInstance()
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        return calendar.timeInMillis
    }

    private fun getEndOfToday(): Long {
        val calendar = Calendar.getInstance()
        calendar.set(Calendar.HOUR_OF_DAY, 23)
        calendar.set(Calendar.MINUTE, 59)
        calendar.set(Calendar.SECOND, 59)
        calendar.set(Calendar.MILLISECOND, 999)
        return calendar.timeInMillis
    }
}
