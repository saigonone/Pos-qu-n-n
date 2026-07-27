package com.example.data.repository

import com.example.data.dao.CartItemDao
import com.example.data.dao.DeliveryOrderDao
import com.example.data.dao.MenuItemDao
import com.example.data.dao.RevenueDao
import com.example.data.dao.TableDao
import com.example.data.entity.CartItemEntity
import com.example.data.entity.DeliveryOrderEntity
import com.example.data.entity.MenuItemEntity
import com.example.data.entity.RevenueRecordEntity
import com.example.data.entity.TableEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class PosRepository(
    private val tableDao: TableDao,
    private val menuItemDao: MenuItemDao,
    private val cartItemDao: CartItemDao,
    private val revenueDao: RevenueDao,
    private val deliveryOrderDao: DeliveryOrderDao
) {
    val allTables: Flow<List<TableEntity>> = tableDao.getAllTables()
    val allMenuItems: Flow<List<MenuItemEntity>> = menuItemDao.getAllMenuItems()
    val allRevenue: Flow<List<RevenueRecordEntity>> = revenueDao.getAllRevenueRecords()
    val allCartItems: Flow<List<CartItemEntity>> = cartItemDao.getAllCartItems()
    val allDeliveryOrders: Flow<List<DeliveryOrderEntity>> = deliveryOrderDao.getAllDeliveryOrders()

    suspend fun prepaidCheckAndSeedData() {
        // Seeding tables if empty
        val tables = allTables.first()
        if (tables.isEmpty()) {
            val defaultTables = (1..10).map { id ->
                TableEntity(id = id, name = "Bàn $id", isOccupied = false)
            }
            tableDao.insertTables(defaultTables)
        }

        // Seeding menu items if empty
        val menuItems = allMenuItems.first()
        if (menuItems.isEmpty()) {
            val defaultMenuItems = listOf(
                // Món ăn
                MenuItemEntity(name = "Phở Bò Đặc Biệt", price = 45000.0, category = "Món ăn"),
                MenuItemEntity(name = "Phở Gà Ta", price = 40000.0, category = "Món ăn"),
                MenuItemEntity(name = "Bún Chả Hà Nội", price = 50000.0, category = "Món ăn"),
                MenuItemEntity(name = "Cơm Chiên Dương Châu", price = 45000.0, category = "Món ăn"),
                MenuItemEntity(name = "Bánh Mì Kẹp Thịt", price = 25000.0, category = "Món ăn"),
                MenuItemEntity(name = "Bún Bò Huế", price = 50000.0, category = "Món ăn"),

                // Nước uống
                MenuItemEntity(name = "Cà Phê Đá", price = 15000.0, category = "Nước uống"),
                MenuItemEntity(name = "Cà Phê Sữa Đá", price = 20000.0, category = "Nước uống"),
                MenuItemEntity(name = "Bạc Sỉu Nóng/Đá", price = 25000.0, category = "Nước uống"),
                MenuItemEntity(name = "Trà Đào Sả Vải", price = 30000.0, category = "Nước uống"),
                MenuItemEntity(name = "Nước Cam Vắt", price = 25000.0, category = "Nước uống"),
                MenuItemEntity(name = "Trà Chanh", price = 15000.0, category = "Nước uống"),
                MenuItemEntity(name = "Trà Đá", price = 3000.0, category = "Nước uống"),

                // Tráng miệng
                MenuItemEntity(name = "Bánh Flan Caramen", price = 15000.0, category = "Tráng miệng"),
                MenuItemEntity(name = "Chè Thái Sầu Riêng", price = 25000.0, category = "Tráng miệng"),
                MenuItemEntity(name = "Yogurt Trái Cây", price = 20000.0, category = "Tráng miệng")
            )
            menuItemDao.insertMenuItems(defaultMenuItems)
        }
    }

    // Tables
    suspend fun updateTableOccupancy(tableId: Int, isOccupied: Boolean, guestCount: Int) {
        tableDao.updateTableOccupancy(tableId, isOccupied, guestCount)
    }

    suspend fun getTableById(tableId: Int): TableEntity? {
        return tableDao.getTableById(tableId)
    }

    // Menu Items
    suspend fun addMenuItem(item: MenuItemEntity) {
        menuItemDao.insertMenuItem(item)
    }

    suspend fun deleteMenuItem(item: MenuItemEntity) {
        menuItemDao.deleteMenuItem(item)
    }

    suspend fun updateMenuItem(id: Long, price: Double, isAvailable: Boolean) {
        menuItemDao.updateMenuItemDetails(id, price, isAvailable)
    }

    // Cart / active orders
    fun getCartItemsForTable(tableId: Int): Flow<List<CartItemEntity>> {
        return cartItemDao.getCartItemsForTable(tableId)
    }

    suspend fun addOrUpdateCartItem(item: CartItemEntity) {
        cartItemDao.insertCartItem(item)
    }

    suspend fun updateCartItem(item: CartItemEntity) {
        cartItemDao.updateCartItem(item)
    }

    suspend fun deleteCartItem(id: Long) {
        cartItemDao.deleteCartItem(id)
    }

    suspend fun clearCartForTable(tableId: Int) {
        cartItemDao.clearCartForTable(tableId)
    }

    // Revenue completed checkouts for tables
    suspend fun checkoutTable(tableId: Int, tableName: String, discount: Double = 0.0) {
        val cartItems = cartItemDao.getCartItemsForTableSync(tableId)
        if (cartItems.isEmpty()) return

        val totalAmount = cartItems.sumOf { it.totalPrice } - discount
        val summary = cartItems.joinToString(", ") { "${it.quantity}x ${it.name}" }

        // 1. Insert revenue
        val record = RevenueRecordEntity(
            tableId = tableId,
            tableName = tableName,
            totalAmount = if (totalAmount < 0.0) 0.0 else totalAmount,
            itemsSummary = summary
        )
        revenueDao.insertRevenueRecord(record)

        // 2. Clear table cart
        cartItemDao.clearCartForTable(tableId)

        // 3. Set table to unoccupied
        tableDao.updateTableOccupancy(tableId, isOccupied = false, guestCount = 0)
    }

    // Shipping / Delivery Orders
    suspend fun addDeliveryOrder(order: DeliveryOrderEntity): Long {
        return deliveryOrderDao.insertDeliveryOrder(order)
    }

    suspend fun updateDeliveryOrder(order: DeliveryOrderEntity) {
        deliveryOrderDao.updateDeliveryOrder(order)
    }

    suspend fun getDeliveryOrderById(orderId: Long): DeliveryOrderEntity? {
        return deliveryOrderDao.getDeliveryOrderById(orderId)
    }

    suspend fun deleteDeliveryOrder(orderId: Long) {
        deliveryOrderDao.deleteDeliveryOrder(orderId)
        cartItemDao.clearCartForDelivery(orderId)
    }

    fun getCartItemsForDelivery(orderId: Long): Flow<List<CartItemEntity>> {
        return cartItemDao.getCartItemsForDelivery(orderId)
    }

    suspend fun clearCartForDelivery(orderId: Long) {
        cartItemDao.clearCartForDelivery(orderId)
    }

    suspend fun checkoutDeliveryOrder(orderId: Long, discount: Double = 0.0) {
        val order = deliveryOrderDao.getDeliveryOrderById(orderId) ?: return
        val cartItems = cartItemDao.getCartItemsForDeliverySync(orderId)
        if (cartItems.isEmpty()) return

        val subtotal = cartItems.sumOf { it.totalPrice }
        val grandTotal = (subtotal - discount).coerceAtLeast(0.0)
        val summary = cartItems.joinToString(", ") { "${it.quantity}x ${it.name}" }

        // 1. Write revenue
        val record = RevenueRecordEntity(
            tableId = -1, // -1 means delivery/ship
            tableName = "Giao hàng: ${order.customerName} - ${order.customerPhone}",
            totalAmount = grandTotal,
            itemsSummary = summary
        )
        revenueDao.insertRevenueRecord(record)

        // 2. Clear items from active cart
        cartItemDao.clearCartForDelivery(orderId)

        // 3. Set order status as completed (Đã giao)
        deliveryOrderDao.updateDeliveryOrder(
            order.copy(
                status = "Đã giao",
                totalAmount = grandTotal
            )
        )
    }

    fun getRevenueForDateRange(startTime: Long, endTime: Long): Flow<List<RevenueRecordEntity>> {
        return revenueDao.getRevenueRecordsForDateRange(startTime, endTime)
    }

    suspend fun clearRevenue() {
        revenueDao.clearAllRevenue()
    }
}
