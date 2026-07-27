package com.example.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tables")
data class TableEntity(
    @PrimaryKey val id: Int,
    val name: String,
    val isOccupied: Boolean = false,
    val guestCount: Int = 0
)

@Entity(tableName = "menu_items")
data class MenuItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val price: Double,
    val category: String, // "Món ăn", "Nước uống", "Tráng miệng", etc.
    val isAvailable: Boolean = true
)

@Entity(tableName = "delivery_orders")
data class DeliveryOrderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerName: String,
    val customerPhone: String,
    val customerAddress: String,
    val status: String = "Đang chuẩn bị", // "Đang chuẩn bị", "Đang giao", "Đã giao", "Đã hủy"
    val note: String = "",
    val orderTime: Long = System.currentTimeMillis(),
    val totalAmount: Double = 0.0
)

@Entity(tableName = "cart_items")
data class CartItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tableId: Int, // Refers to TableEntity.id or -1 for DeliveryOrders
    val deliveryOrderId: Long? = null, // Refers to DeliveryOrderEntity.id if tableId == -1
    val menuItemId: Long,
    val name: String,
    val price: Double,
    val quantity: Int,
    val note: String = "",
    val addOns: String = "", // Comma-separated list like "Thêm trứng (+5.000đ)"
    val addOnsPrice: Double = 0.0
) {
    val totalPrice: Double
        get() = (price + addOnsPrice) * quantity
}

@Entity(tableName = "revenue_records")
data class RevenueRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tableId: Int,
    val tableName: String,
    val payTime: Long = System.currentTimeMillis(),
    val totalAmount: Double,
    val itemsSummary: String // e.g. "2x Phở Bò, 1x Cà Phê"
)
