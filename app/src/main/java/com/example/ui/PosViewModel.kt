package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.database.AppDatabase
import com.example.data.entity.CartItemEntity
import com.example.data.entity.DeliveryOrderEntity
import com.example.data.entity.MenuItemEntity
import com.example.data.entity.RevenueRecordEntity
import com.example.data.entity.TableEntity
import com.example.data.repository.PosRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class PosViewModel(
    application: Application,
    private val repository: PosRepository
) : AndroidViewModel(application) {

    // Main states
    val tables: StateFlow<List<TableEntity>> = repository.allTables
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val menuItems: StateFlow<List<MenuItemEntity>> = repository.allMenuItems
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val allCartItems: StateFlow<List<CartItemEntity>> = repository.allCartItems
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val revenueRecords: StateFlow<List<RevenueRecordEntity>> = repository.allRevenue
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val deliveryOrders: StateFlow<List<DeliveryOrderEntity>> = repository.allDeliveryOrders
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Table selection tracking
    private val _selectedTableId = MutableStateFlow<Int?>(null)
    val selectedTableId: StateFlow<Int?> = _selectedTableId.asStateFlow()

    val selectedTable: StateFlow<TableEntity?> = _selectedTableId
        .map { id -> if (id != null) repository.getTableById(id) else null }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val selectedTableCartItems: StateFlow<List<CartItemEntity>> = _selectedTableId
        .flatMapLatest { id ->
            if (id != null) {
                repository.getCartItemsForTable(id)
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Delivery selection tracking
    private val _selectedDeliveryOrderId = MutableStateFlow<Long?>(null)
    val selectedDeliveryOrderId: StateFlow<Long?> = _selectedDeliveryOrderId.asStateFlow()

    val selectedDeliveryOrder: StateFlow<DeliveryOrderEntity?> = _selectedDeliveryOrderId
        .map { id -> if (id != null) repository.getDeliveryOrderById(id) else null }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val selectedDeliveryOrderCartItems: StateFlow<List<CartItemEntity>> = _selectedDeliveryOrderId
        .flatMapLatest { id ->
            if (id != null) {
                repository.getCartItemsForDelivery(id)
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    init {
        viewModelScope.launch {
            // Populate defaults on first launch
            repository.prepaidCheckAndSeedData()
        }
    }

    // Interactive selections
    fun selectTable(tableId: Int?) {
        _selectedTableId.value = tableId
        _selectedDeliveryOrderId.value = null // reset delivery
    }

    fun selectDeliveryOrder(orderId: Long?) {
        _selectedDeliveryOrderId.value = orderId
        _selectedTableId.value = null // reset table
    }

    // Occupy table
    fun occupyTable(tableId: Int, guestCount: Int) {
        viewModelScope.launch {
            repository.updateTableOccupancy(tableId, isOccupied = true, guestCount = guestCount)
        }
    }

    // Regular Order operations
    fun addMenuItemToTable(
        tableId: Int,
        menuItem: MenuItemEntity,
        quantity: Int,
        note: String,
        addOns: String,
        addOnsPrice: Double
    ) {
        viewModelScope.launch {
            val currentCart = repository.getCartItemsForTable(tableId).first()
            val existingItem = currentCart.find {
                it.menuItemId == menuItem.id &&
                it.note.trim().lowercase() == note.trim().lowercase() &&
                it.addOns.trim().lowercase() == addOns.trim().lowercase()
            }

            if (existingItem != null) {
                repository.addOrUpdateCartItem(
                    existingItem.copy(quantity = existingItem.quantity + quantity)
                )
            } else {
                val newCartItem = CartItemEntity(
                    tableId = tableId,
                    menuItemId = menuItem.id,
                    name = menuItem.name,
                    price = menuItem.price,
                    quantity = quantity,
                    note = note,
                    addOns = addOns,
                    addOnsPrice = addOnsPrice
                )
                repository.addOrUpdateCartItem(newCartItem)
            }

            val table = repository.getTableById(tableId)
            if (table != null && !table.isOccupied) {
                repository.updateTableOccupancy(tableId, isOccupied = true, guestCount = table.guestCount.coerceAtLeast(1))
            }
        }
    }

    // Delivery Order operations
    fun createDeliveryOrder(
        customerName: String,
        customerPhone: String,
        customerAddress: String,
        note: String
    ) {
        viewModelScope.launch {
            val order = DeliveryOrderEntity(
                customerName = customerName,
                customerPhone = customerPhone,
                customerAddress = customerAddress,
                note = note,
                status = "Đang chuẩn bị"
            )
            val newId = repository.addDeliveryOrder(order)
            _selectedDeliveryOrderId.value = newId // automatically focus this delivery or tableId
        }
    }

    fun updateDeliveryOrderStatus(order: DeliveryOrderEntity, status: String) {
        viewModelScope.launch {
            repository.updateDeliveryOrder(order.copy(status = status))
        }
    }

    fun modifyDeliveryOrderDetails(
        order: DeliveryOrderEntity,
        customerName: String,
        customerPhone: String,
        customerAddress: String,
        note: String,
        status: String
    ) {
        viewModelScope.launch {
            repository.updateDeliveryOrder(
                order.copy(
                    customerName = customerName,
                    customerPhone = customerPhone,
                    customerAddress = customerAddress,
                    note = note,
                    status = status
                )
            )
        }
    }

    fun deleteDelivery(orderId: Long) {
        viewModelScope.launch {
            repository.deleteDeliveryOrder(orderId)
            if (_selectedDeliveryOrderId.value == orderId) {
                _selectedDeliveryOrderId.value = null
            }
        }
    }

    fun addMenuItemToDelivery(
        orderId: Long,
        menuItem: MenuItemEntity,
        quantity: Int,
        note: String,
        addOns: String,
        addOnsPrice: Double
    ) {
        viewModelScope.launch {
            val currentCart = repository.getCartItemsForDelivery(orderId).first()
            val existingItem = currentCart.find {
                it.menuItemId == menuItem.id &&
                it.note.trim().lowercase() == note.trim().lowercase() &&
                it.addOns.trim().lowercase() == addOns.trim().lowercase()
            }

            if (existingItem != null) {
                repository.addOrUpdateCartItem(
                    existingItem.copy(quantity = existingItem.quantity + quantity)
                )
            } else {
                val newCartItem = CartItemEntity(
                    tableId = -1, // -1 signals delivery
                    deliveryOrderId = orderId,
                    menuItemId = menuItem.id,
                    name = menuItem.name,
                    price = menuItem.price,
                    quantity = quantity,
                    note = note,
                    addOns = addOns,
                    addOnsPrice = addOnsPrice
                )
                repository.addOrUpdateCartItem(newCartItem)
            }
        }
    }

    fun removeCartItem(cartItemId: Long) {
        viewModelScope.launch {
            repository.deleteCartItem(cartItemId)
        }
    }

    fun updateCartItemQty(cartItem: CartItemEntity, newQuantity: Int) {
        viewModelScope.launch {
            if (newQuantity <= 0) {
                repository.deleteCartItem(cartItem.id)
            } else {
                repository.updateCartItem(cartItem.copy(quantity = newQuantity))
            }
        }
    }

    fun updateCartItemCustomDetails(cartItem: CartItemEntity, newNote: String, newAddOns: String, newAddOnsPrice: Double) {
        viewModelScope.launch {
            repository.updateCartItem(
                cartItem.copy(
                    note = newNote,
                    addOns = newAddOns,
                    addOnsPrice = newAddOnsPrice
                )
            )
        }
    }

    // Checkout
    fun checkout(tableId: Int, discount: Double = 0.0) {
        viewModelScope.launch {
            val table = tables.value.find { it.id == tableId }
            if (table != null) {
                repository.checkoutTable(tableId, table.name, discount)
                _selectedTableId.value = null
            }
        }
    }

    fun checkoutDelivery(orderId: Long, discount: Double = 0.0) {
        viewModelScope.launch {
            repository.checkoutDeliveryOrder(orderId, discount)
            _selectedDeliveryOrderId.value = null
        }
    }

    fun clearTable(tableId: Int) {
        viewModelScope.launch {
            repository.clearCartForTable(tableId)
            repository.updateTableOccupancy(tableId, isOccupied = false, guestCount = 0)
        }
    }

    // Menu Management
    fun addNewMenuItem(name: String, price: Double, category: String) {
        viewModelScope.launch {
            repository.addMenuItem(MenuItemEntity(name = name, price = price, category = category))
        }
    }

    fun removeMenuCatalogItem(item: MenuItemEntity) {
        viewModelScope.launch {
            repository.deleteMenuItem(item)
        }
    }

    fun updateMenuCatalogItem(id: Long, price: Double, isAvailable: Boolean) {
        viewModelScope.launch {
            repository.updateMenuItem(id, price, isAvailable)
        }
    }

    // Clear revenue records
    fun resetRevenue() {
        viewModelScope.launch {
            repository.clearRevenue()
        }
    }

    // Factory Class
    class Factory(private val application: Application) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(PosViewModel::class.java)) {
                val db = AppDatabase.getDatabase(application)
                val repo = PosRepository(
                    db.tableDao(),
                    db.menuItemDao(),
                    db.cartItemDao(),
                    db.revenueDao(),
                    db.deliveryOrderDao()
                )
                @Suppress("UNCHECKED_CAST")
                return PosViewModel(application, repo) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}
