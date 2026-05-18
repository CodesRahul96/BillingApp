package com.snackcenter.pos.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

// 1. Data Access Objects (DAOs)

@Dao
interface ItemDao {
    @Query("SELECT * FROM items ORDER BY id ASC")
    fun getAllItems(): Flow<List<Item>>

    @Query("SELECT * FROM items WHERE isAvailable = 1 ORDER BY id ASC")
    fun getAvailableItems(): Flow<List<Item>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: Item): Long

    @Update
    suspend fun updateItem(item: Item)

    @Delete
    suspend fun deleteItem(item: Item)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<Item>)

    @Query("SELECT COUNT(*) FROM items")
    suspend fun getItemCount(): Int
}

@Dao
interface BillDao {
    @Query("SELECT * FROM bills ORDER BY timestamp DESC")
    fun getAllBills(): Flow<List<Bill>>

    @Query("SELECT * FROM bills WHERE timestamp >= :start AND timestamp <= :end ORDER BY timestamp DESC")
    fun getBillsInRange(start: Long, end: Long): Flow<List<Bill>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBill(bill: Bill): Long

    @Query("DELETE FROM bills")
    suspend fun clearAllBills()
}

@Dao
interface BillItemDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBillItems(items: List<BillItem>)

    @Query("SELECT * FROM bill_items WHERE billId = :billId")
    fun getItemsForBill(billId: Long): Flow<List<BillItem>>

    @Query("SELECT * FROM bill_items ORDER BY id DESC")
    fun getAllBillItems(): Flow<List<BillItem>>

    @Query("SELECT * FROM bill_items WHERE billId IN (SELECT id FROM bills WHERE timestamp >= :start AND timestamp <= :end)")
    fun getBillItemsInRange(start: Long, end: Long): Flow<List<BillItem>>
}

@Dao
interface ShopSettingsDao {
    @Query("SELECT * FROM shop_settings WHERE id = 1 LIMIT 1")
    fun getSettings(): Flow<ShopSettings?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateSettings(settings: ShopSettings)

    @Query("SELECT COUNT(*) FROM shop_settings")
    suspend fun getSettingsCount(): Int
}

// 2. Room Database Definition

@Database(
    entities = [Item::class, Bill::class, BillItem::class, ShopSettings::class],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun itemDao(): ItemDao
    abstract fun billDao(): BillDao
    abstract fun billItemDao(): BillItemDao
    abstract fun shopSettingsDao(): ShopSettingsDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context, scope: CoroutineScope): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "snack_fast_database"
                )
                .fallbackToDestructiveMigration()
                .addCallback(AppDatabaseCallback(scope))
                .build()
                INSTANCE = instance
                instance
            }
        }
    }

    private class AppDatabaseCallback(
        private val scope: CoroutineScope
    ) : RoomDatabase.Callback() {
        override fun onOpen(db: SupportSQLiteDatabase) {
            super.onOpen(db)
            INSTANCE?.let { database ->
                scope.launch(Dispatchers.IO) {
                    val count = database.itemDao().getItemCount()
                    if (count == 0) {
                        populateDefaultMenu(database.itemDao())
                    }
                    val settingsCount = database.shopSettingsDao().getSettingsCount()
                    if (settingsCount == 0) {
                        populateDefaultSettings(database.shopSettingsDao())
                    }
                }
            }
        }

        private suspend fun populateDefaultMenu(itemDao: ItemDao) {
            val defaults = listOf(
                // ☕ Beverages
                Item(name = "Chai (Cutting)", price = 10.0, category = "Beverages", colorHex = "#FF8F00"),
                Item(name = "Special Coffee", price = 20.0, category = "Beverages", colorHex = "#8D6E63"),
                Item(name = "Cold Coffee", price = 40.0, category = "Beverages", colorHex = "#29B6F6"),
                Item(name = "Lemon Soda", price = 25.0, category = "Beverages", colorHex = "#0288D1"),

                // 🍔 Hot Snacks
                Item(name = "Vada Pav", price = 15.0, category = "Snacks", colorHex = "#4CAF50"),
                Item(name = "Samosa", price = 15.0, category = "Snacks", colorHex = "#66BB6A"),
                Item(name = "Bread Pakoda", price = 20.0, category = "Snacks", colorHex = "#81C784"),
                Item(name = "Sabudana Vada", price = 20.0, category = "Snacks", colorHex = "#388E3C"),

                // 🥪 Sandwiches
                Item(name = "Veg Grill Sandwich", price = 50.0, category = "Sandwiches", colorHex = "#E64A19"),
                Item(name = "Cheese Chutney Sand.", price = 40.0, category = "Sandwiches", colorHex = "#FF5722"),
                Item(name = "Bombay Masala Sand.", price = 60.0, category = "Sandwiches", colorHex = "#FF7043"),

                // 🥗 Chaat
                Item(name = "Bhel Puri", price = 30.0, category = "Chaat", colorHex = "#8E24AA"),
                Item(name = "Pani Puri", price = 35.0, category = "Chaat", colorHex = "#9C27B0"),
                Item(name = "Sev Puri", price = 35.0, category = "Chaat", colorHex = "#BA68C8"),

                // 🥨 Packed/Extras
                Item(name = "Potato Chips", price = 10.0, category = "Extras", colorHex = "#78909C"),
                Item(name = "Mineral Water", price = 20.0, category = "Extras", colorHex = "#607D8B"),
                Item(name = "Extra Pav (Single)", price = 5.0, category = "Extras", colorHex = "#90A4AE"),
                Item(name = "Extra Cheese Slice", price = 15.0, category = "Extras", colorHex = "#B0BEC5")
            )
            itemDao.insertAll(defaults)
        }

        private suspend fun populateDefaultSettings(settingsDao: ShopSettingsDao) {
            settingsDao.insertOrUpdateSettings(
                ShopSettings(
                    shopName = "Shivmalhar Snack Center",
                    phoneNumber = "+91 70303 67063",
                    upiId = "pranit_faaaah@okaxis"
                )
            )
        }
    }
}
