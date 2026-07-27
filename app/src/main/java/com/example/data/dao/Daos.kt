package com.example.data.dao

import androidx.room.*
import com.example.data.entity.CartItemEntity
import com.example.data.entity.DeliveryOrderEntity
import com.example.data.entity.MenuItemEntity
import com.example.data.entity.RevenueRecordEntity
import com.example.data.entity.TableEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TableDao {
    @Query("SELECT * FROM tables ORDER BY id ASC")
    fun getAllTables(): Flow<List<TableEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTable(table: TableEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTables(tables: List<TableEntity>)

    @Query("UPDATE tables SET isOccupied = :isOccupied, guestCount = :guestCount WHERE id = :tableId")
    suspend fun updateTableOccupancy(tableId: Int, isOccupied: Boolean, guestCount: Int)

    @Query("SELECT * FROM tables WHERE id = :tableId")
    suspend fun getTableById(tableId: Int): TableEntity?
}

@Dao
interface MenuItemDao {
    @Query("SELECT * FROM menu_items ORDER BY category ASC, name ASC")
    fun getAllMenuItems(): Flow<List<MenuItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMenuItem(item: MenuItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMenuItems(items: List<MenuItemEntity>)

    @Delete
    suspend fun deleteMenuItem(item: MenuItemEntity)

    @Query("UPDATE menu_items SET price = :price, isAvailable = :isAvailable WHERE id = :id")
    suspend fun updateMenuItemDetails(id: Long, price: Double, isAvailable: Boolean)
}

@Dao
interface CartItemDao {
    @Query("SELECT * FROM cart_items")
    fun getAllCartItems(): Flow<List<CartItemEntity>>

    @Query("SELECT * FROM cart_items WHERE tableId = :tableId")
    fun getCartItemsForTable(tableId: Int): Flow<List<CartItemEntity>>

    @Query("SELECT * FROM cart_items WHERE tableId = :tableId")
    suspend fun getCartItemsForTableSync(tableId: Int): List<CartItemEntity>

    @Query("SELECT * FROM cart_items WHERE deliveryOrderId = :orderId")
    fun getCartItemsForDelivery(orderId: Long): Flow<List<CartItemEntity>>

    @Query("SELECT * FROM cart_items WHERE deliveryOrderId = :orderId")
    suspend fun getCartItemsForDeliverySync(orderId: Long): List<CartItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCartItem(item: CartItemEntity)

    @Update
    suspend fun updateCartItem(item: CartItemEntity)

    @Query("DELETE FROM cart_items WHERE id = :id")
    suspend fun deleteCartItem(id: Long)

    @Query("DELETE FROM cart_items WHERE tableId = :tableId")
    suspend fun clearCartForTable(tableId: Int)

    @Query("DELETE FROM cart_items WHERE deliveryOrderId = :orderId")
    suspend fun clearCartForDelivery(orderId: Long)
}

@Dao
interface DeliveryOrderDao {
    @Query("SELECT * FROM delivery_orders ORDER BY orderTime DESC")
    fun getAllDeliveryOrders(): Flow<List<DeliveryOrderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDeliveryOrder(order: DeliveryOrderEntity): Long

    @Update
    suspend fun updateDeliveryOrder(order: DeliveryOrderEntity)

    @Query("SELECT * FROM delivery_orders WHERE id = :orderId")
    suspend fun getDeliveryOrderById(orderId: Long): DeliveryOrderEntity?

    @Query("DELETE FROM delivery_orders WHERE id = :orderId")
    suspend fun deleteDeliveryOrder(orderId: Long)
}

@Dao
interface RevenueDao {
    @Query("SELECT * FROM revenue_records ORDER BY payTime DESC")
    fun getAllRevenueRecords(): Flow<List<RevenueRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRevenueRecord(record: RevenueRecordEntity)

    @Query("SELECT * FROM revenue_records WHERE payTime >= :startTime AND payTime <= :endTime ORDER BY payTime DESC")
    fun getRevenueRecordsForDateRange(startTime: Long, endTime: Long): Flow<List<RevenueRecordEntity>>

    @Query("DELETE FROM revenue_records")
    suspend fun clearAllRevenue()
}
