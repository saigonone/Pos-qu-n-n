package com.example

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import android.widget.Toast
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.entity.CartItemEntity
import com.example.data.entity.DeliveryOrderEntity
import com.example.data.entity.MenuItemEntity
import com.example.data.entity.RevenueRecordEntity
import com.example.data.entity.TableEntity
import com.example.ui.PosViewModel
import com.example.ui.theme.MyApplicationTheme
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.*

// Data model for printable bill / thermal receipt
data class ReceiptData(
    val billCode: String,
    val orderType: String,
    val customerPhone: String = "",
    val customerAddress: String = "",
    val items: List<CartItemEntity>,
    val subTotal: Double,
    val discount: Double,
    val finalTotal: Double,
    val timestamp: Long = System.currentTimeMillis()
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                MainAppScreen()
            }
        }
    }
}

// Format VND currency
fun formatVnd(amount: Double): String {
    return DecimalFormat("#,###").format(amount) + " đ"
}

// Default extra custom toppings
val EXTRA_ADD_ONS = listOf(
    Pair("Thêm Trứng Lòng Đào", 5000.0),
    Pair("Thêm Chả Lụa Bi", 8000.0),
    Pair("Thêm Trân Châu Đen", 6000.0),
    Pair("Thêm Thạch Nha Đam", 5000.0),
    Pair("Thêm Kem Phô Mai", 8000.0)
)

val POPULAR_NOTES = listOf(
    "Ít đá", "Nhiều đá", "Không đường", "Ít ngọt", "Không hành", "Nhiều cay", "Mang về"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppScreen() {
    val context = LocalContext.current
    val viewModel: PosViewModel = viewModel(
        factory = PosViewModel.Factory(context.applicationContext as Application)
    )

    // Repository state collectors
    val tables by viewModel.tables.collectAsStateWithLifecycle()
    val menuItems by viewModel.menuItems.collectAsStateWithLifecycle()
    val allCartItems by viewModel.allCartItems.collectAsStateWithLifecycle()
    val revenueRecords by viewModel.revenueRecords.collectAsStateWithLifecycle()
    val deliveryOrders by viewModel.deliveryOrders.collectAsStateWithLifecycle()

    val selectedTableId by viewModel.selectedTableId.collectAsStateWithLifecycle()
    val selectedTableCartItems by viewModel.selectedTableCartItems.collectAsStateWithLifecycle()
    val selectedTable by viewModel.selectedTable.collectAsStateWithLifecycle()

    val selectedDeliveryOrderId by viewModel.selectedDeliveryOrderId.collectAsStateWithLifecycle()
    val selectedDeliveryOrder by viewModel.selectedDeliveryOrder.collectAsStateWithLifecycle()
    val selectedDeliveryOrderCartItems by viewModel.selectedDeliveryOrderCartItems.collectAsStateWithLifecycle()

    // Screen navigation state
    var activeTab by remember { mutableStateOf(0) } // 0: Bàn ăn, 1: Đơn ship, 2: Thực đơn, 3: Báo cáo

    // Dynamic state for popular quick notes & extra add-ons (toppings)
    val popularNotes = remember {
        mutableStateListOf(
            "Ít đá", "Nhiều đá", "Không đường", "Ít ngọt", "Không hành", "Nhiều cay", "Mang về"
        )
    }

    val extraAddOns = remember {
        mutableStateListOf(
            Pair("Thêm Trứng Lòng Đào", 5000.0),
            Pair("Thêm Chả Lụa Bi", 8000.0),
            Pair("Thêm Trân Châu Đen", 6000.0),
            Pair("Thêm Thạch Nha Đam", 5000.0),
            Pair("Thêm Kem Phô Mai", 8000.0)
        )
    }

    // Dialog flags
    var showCheckoutTableDialog by remember { mutableStateOf<TableEntity?>(null) }
    var showCheckoutShipDialog by remember { mutableStateOf<DeliveryOrderEntity?>(null) }
    var checkoutDiscountInput by remember { mutableStateOf("") }
    var receiptToPrint by remember { mutableStateOf<ReceiptData?>(null) }

    // Floating add-on selectors
    var showTableItemSelectorId by remember { mutableStateOf<Int?>(null) }
    var showDeliveryItemSelectorId by remember { mutableStateOf<Long?>(null) }
    var customizeOnTargetMenu by remember { mutableStateOf<MenuItemEntity?>(null) }
    var editingCartItemTarget by remember { mutableStateOf<CartItemEntity?>(null) }

    // Dialog for new item
    var showAddMenuDialog by remember { mutableStateOf(false) }
    var showCreateDeliveryDialog by remember { mutableStateOf(false) }

    val isDark = false // Force light theme styling for maximum brightness and glass effect
    val ambientGradient = remember(isDark) {
        if (isDark) {
            Brush.linearGradient(
                colors = listOf(
                    Color(0xFF0F172A), // Deep Slate Navy
                    Color(0xFF1E1B4B), // Indigo Dark Night
                    Color(0xFF0B0F19)  // Shadow Navy
                )
            )
        } else {
            Brush.linearGradient(
                colors = listOf(
                    Color(0xFFEEF2F6), // Frost white-blue
                    Color(0xFFF3F4F9), // Ice gray-blue
                    Color(0xFFE0E7FF)  // Soft Indigo lavender shimmer
                )
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ambientGradient)
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.RestaurantMenu,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Food & Drink",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium,
                                    letterSpacing = 0.5.sp
                                )
                                Text(
                                    text = "Hệ thống POS Quản lý Chuyên Nghiệp",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = if (isDark) Color(0x33000000) else Color(0x44FFFFFF)
                    ),
                    modifier = Modifier.border(
                        width = 1.dp,
                        color = if (isDark) Color.White.copy(alpha = 0.05f) else Color.White.copy(alpha = 0.3f),
                        shape = RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp)
                    ),
                    actions = {
                        // Quick state totals
                        val activeDineIn = tables.count { it.isOccupied }
                        val activeShip = deliveryOrders.count { it.status == "Đang chuẩn bị" || it.status == "Đang giao" }
                        Row(modifier = Modifier.padding(end = 12.dp)) {
                            Badge(
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                                modifier = Modifier.padding(end = 4.dp)
                            ) {
                                Text("Bàn ăn: $activeDineIn", modifier = Modifier.padding(4.dp), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                            }
                            Badge(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f)) {
                                Text("Ship: $activeShip", modifier = Modifier.padding(4.dp), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                )
            },
            bottomBar = {
                NavigationBar(
                    containerColor = if (isDark) Color(0x331E293B) else Color(0x55FFFFFF),
                    modifier = Modifier.border(
                        width = 1.dp,
                        color = if (isDark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                    ).clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)),
                    windowInsets = WindowInsets.navigationBars
                ) {
                    NavigationBarItem(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        icon = { Icon(Icons.Default.Home, contentDescription = "Sơ đồ bàn") },
                        label = { Text("Bàn ăn") },
                        modifier = Modifier.testTag("nav_tables_tab")
                    )
                    NavigationBarItem(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        icon = { Icon(Icons.Default.LocalShipping, contentDescription = "Đơn giao hàng") },
                        label = { Text("Giao hàng") },
                        modifier = Modifier.testTag("nav_shipping_tab")
                    )
                    NavigationBarItem(
                        selected = activeTab == 2,
                        onClick = { activeTab = 2 },
                        icon = { Icon(Icons.Default.Restaurant, contentDescription = "Thực đơn") },
                        label = { Text("Thực đơn") },
                        modifier = Modifier.testTag("nav_menu_tab")
                    )
                    NavigationBarItem(
                        selected = activeTab == 3,
                        onClick = { activeTab = 3 },
                        icon = { Icon(Icons.Default.Analytics, contentDescription = "Doanh thu") },
                        label = { Text("Thống kê") },
                        modifier = Modifier.testTag("nav_reports_tab")
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(Color.Transparent)
            ) {
            when (activeTab) {
                0 -> {
                    // TAB 1: BÀN ĂN DINE-IN
                    if (selectedTableId == null) {
                        TablesGridScreen(
                            tables = tables,
                            allCartItems = allCartItems,
                            onTableClick = { id -> viewModel.selectTable(id) }
                        )
                    } else {
                        selectedTable?.let { table ->
                            TableOrderDetailsScreen(
                                table = table,
                                cartItems = selectedTableCartItems,
                                onClose = { viewModel.selectTable(null) },
                                onAddClick = { showTableItemSelectorId = table.id },
                                onQtyChange = { item, q -> viewModel.updateCartItemQty(item, q) },
                                onEditItemClick = { item -> editingCartItemTarget = item },
                                onCheckoutClick = {
                                    checkoutDiscountInput = "0"
                                    showCheckoutTableDialog = table
                                },
                                onClearTable = { viewModel.clearTable(table.id) }
                            )
                        }
                    }
                }
                1 -> {
                    // TAB 2: ĐƠN HÀNG GIAO SHIP
                    if (selectedDeliveryOrderId == null) {
                        DeliveryOrdersScreen(
                            deliveryOrders = deliveryOrders,
                            allCartItems = allCartItems,
                            onCreateNewDelivery = { showCreateDeliveryDialog = true },
                            onSelectDelivery = { id -> viewModel.selectDeliveryOrder(id) }
                        )
                    } else {
                        selectedDeliveryOrder?.let { order ->
                            DeliveryOrderDetailsScreen(
                                order = order,
                                cartItems = selectedDeliveryOrderCartItems,
                                onClose = { viewModel.selectDeliveryOrder(null) },
                                onAddClick = { showDeliveryItemSelectorId = order.id },
                                onQtyChange = { item, q -> viewModel.updateCartItemQty(item, q) },
                                onEditItemClick = { item -> editingCartItemTarget = item },
                                onStatusChange = { stat -> viewModel.updateDeliveryOrderStatus(order, stat) },
                                onCheckoutClick = {
                                    checkoutDiscountInput = "0"
                                    showCheckoutShipDialog = order
                                },
                                onDeleteClick = { viewModel.deleteDelivery(order.id) }
                            )
                        }
                    }
                }
                2 -> {
                    // TAB 3: THỰC ĐƠN
                    MenuCatalogScreen(
                        menuItems = menuItems,
                        popularNotes = popularNotes,
                        extraAddOns = extraAddOns,
                        onAddNewItem = { showAddMenuDialog = true },
                        onToggleAvailability = { item ->
                            viewModel.updateMenuCatalogItem(item.id, item.price, !item.isAvailable)
                        },
                        onDeleteMenuItem = { item -> viewModel.removeMenuCatalogItem(item) },
                        onAddPopularNote = { note -> if (note.isNotBlank() && !popularNotes.contains(note)) popularNotes.add(note) },
                        onRemovePopularNote = { note -> popularNotes.remove(note) },
                        onAddExtraAddOn = { name, price -> if (name.isNotBlank()) extraAddOns.add(Pair(name, price)) },
                        onRemoveExtraAddOn = { item -> extraAddOns.remove(item) }
                    )
                }
                3 -> {
                    // TAB 4: THỐNG KÊ DOANH THU
                    ReportsScreen(
                        revenueRecords = revenueRecords,
                        tables = tables,
                        deliveryOrders = deliveryOrders,
                        onResetDb = { viewModel.resetRevenue() }
                    )
                }
            }

            // ADD ITEM SELECTIONS FOR TABLE
            showTableItemSelectorId?.let { tId ->
                FoodSelectionSheet(
                    onClose = { showTableItemSelectorId = null },
                    menuItems = menuItems,
                    onItemSelect = { item ->
                        customizeOnTargetMenu = item
                    }
                )
            }

            // ADD ITEM SELECTIONS FOR DELIVERY ORDER
            showDeliveryItemSelectorId?.let { oId ->
                FoodSelectionSheet(
                    onClose = { showDeliveryItemSelectorId = null },
                    menuItems = menuItems,
                    onItemSelect = { item ->
                        customizeOnTargetMenu = item
                    }
                )
            }

            // DIALOG: CUSTOMIZE ITEM TO ADD
            customizeOnTargetMenu?.let { menuItem ->
                CustomizeItemDialog(
                    menuItem = menuItem,
                    popularNotes = popularNotes,
                    extraAddOns = extraAddOns,
                    onAddQuickNote = { note -> if (note.isNotBlank() && !popularNotes.contains(note)) popularNotes.add(note) },
                    onAddExtraAddOn = { name, price -> if (name.isNotBlank()) extraAddOns.add(Pair(name, price)) },
                    onDismiss = { customizeOnTargetMenu = null },
                    onConfirm = { qty, note, addOns, addOnsPrice ->
                        if (selectedTableId != null) {
                            viewModel.addMenuItemToTable(selectedTableId!!, menuItem, qty, note, addOns, addOnsPrice)
                        } else if (selectedDeliveryOrderId != null) {
                            viewModel.addMenuItemToDelivery(selectedDeliveryOrderId!!, menuItem, qty, note, addOns, addOnsPrice)
                        }
                        customizeOnTargetMenu = null
                    }
                )
            }

            // DIALOG: EDIT EXISTING CART ITEM
            editingCartItemTarget?.let { cartItem ->
                EditCartItemDialog(
                    cartItem = cartItem,
                    popularNotes = popularNotes,
                    extraAddOns = extraAddOns,
                    onAddQuickNote = { note -> if (note.isNotBlank() && !popularNotes.contains(note)) popularNotes.add(note) },
                    onAddExtraAddOn = { name, price -> if (name.isNotBlank()) extraAddOns.add(Pair(name, price)) },
                    onDismiss = { editingCartItemTarget = null },
                    onConfirm = { note, addOns, addOnsPrice ->
                        viewModel.updateCartItemCustomDetails(cartItem, note, addOns, addOnsPrice)
                        editingCartItemTarget = null
                    }
                )
            }

            // DIALOG: BILL IN-HOUSE CHECKOUT
            showCheckoutTableDialog?.let { table ->
                val disc = checkoutDiscountInput.toDoubleOrNull() ?: 0.0
                val sub = selectedTableCartItems.sumOf { it.totalPrice }
                val finalCost = (sub - disc).coerceAtLeast(0.0)

                Dialog(
                    onDismissRequest = { showCheckoutTableDialog = null },
                    properties = DialogProperties(usePlatformDefaultWidth = false)
                ) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp)
                            .border(1.dp, Color.Black.copy(alpha = 0.1f), RoundedCornerShape(20.dp)),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            Text("THANH TOÁN HÓA ĐƠN", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Bàn ăn phục vụ: ${table.name}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium, modifier = Modifier.align(Alignment.CenterHorizontally))
                            Spacer(modifier = Modifier.height(12.dp))

                            selectedTableCartItems.forEach { item ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                        if (item.addOns.isNotEmpty()) {
                                            Text("+ ${item.addOns}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        }
                                        if (item.note.isNotEmpty()) {
                                            Text("Ghi chú: ${item.note}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                    Text("${item.quantity} x ${formatVnd(item.price + item.addOnsPrice)}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 8.dp))
                                    Text(formatVnd(item.totalPrice), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                }
                            }

                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Tạm tính:")
                                Text(formatVnd(sub), fontWeight = FontWeight.SemiBold)
                            }
                            Spacer(modifier = Modifier.height(8.dp))

                            OutlinedTextField(
                                value = checkoutDiscountInput,
                                onValueChange = { checkoutDiscountInput = it },
                                label = { Text("Khấu trừ giảm giá (đ)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                leadingIcon = { Icon(Icons.Default.LocalActivity, contentDescription = null) },
                                modifier = Modifier.fillMaxWidth().testTag("checkout_discount_field")
                            )

                            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("TỔNG TIỀN:", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                Text(formatVnd(finalCost), fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleLarge)
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = { showCheckoutTableDialog = null }) {
                                    Text("Bỏ qua")
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        val receiptData = ReceiptData(
                                            billCode = "${System.currentTimeMillis() % 100000}",
                                            orderType = "Phục vụ ${table.name}",
                                            items = selectedTableCartItems.toList(),
                                            subTotal = sub,
                                            discount = disc,
                                            finalTotal = finalCost
                                        )
                                        viewModel.checkout(table.id, disc)
                                        showCheckoutTableDialog = null
                                        receiptToPrint = receiptData
                                    }
                                ) {
                                    Icon(Icons.Default.Print, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Thanh toán & Xuất Bill")
                                }
                            }
                        }
                    }
                }
            }

            // DIALOG: BILL SHIPPING CHECKOUT
            showCheckoutShipDialog?.let { order ->
                val disc = checkoutDiscountInput.toDoubleOrNull() ?: 0.0
                val sub = selectedDeliveryOrderCartItems.sumOf { it.totalPrice }
                val finalCost = (sub - disc).coerceAtLeast(0.0)

                Dialog(
                    onDismissRequest = { showCheckoutShipDialog = null },
                    properties = DialogProperties(usePlatformDefaultWidth = false)
                ) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp)
                            .border(1.dp, Color.Black.copy(alpha = 0.1f), RoundedCornerShape(20.dp)),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            Text("THANH TOÁN ĐƠN SHIP", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Khách: ${order.customerName}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.titleMedium)
                            Text("SĐT: ${order.customerPhone}", style = MaterialTheme.typography.bodyMedium)
                            Text("Địa chỉ: ${order.customerAddress}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(12.dp))

                            selectedDeliveryOrderCartItems.forEach { item ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                        if (item.addOns.isNotEmpty()) {
                                            Text("+ ${item.addOns}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        }
                                        if (item.note.isNotEmpty()) {
                                            Text("Ghi chú: ${item.note}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                    Text("${item.quantity} x ${formatVnd(item.price + item.addOnsPrice)}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 8.dp))
                                    Text(formatVnd(item.totalPrice), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                }
                            }

                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Tạm tính:")
                                Text(formatVnd(sub), fontWeight = FontWeight.SemiBold)
                            }
                            Spacer(modifier = Modifier.height(8.dp))

                            OutlinedTextField(
                                value = checkoutDiscountInput,
                                onValueChange = { checkoutDiscountInput = it },
                                label = { Text("Giảm giá ship (đ)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                leadingIcon = { Icon(Icons.Default.LocalActivity, contentDescription = null) },
                                modifier = Modifier.fillMaxWidth()
                            )

                            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("TỔNG CẦN THU:", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                Text(formatVnd(finalCost), fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleLarge)
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = { showCheckoutShipDialog = null }) {
                                    Text("Bỏ qua")
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        val receiptData = ReceiptData(
                                            billCode = "${System.currentTimeMillis() % 100000}",
                                            orderType = "Giao hàng - ${order.customerName}",
                                            customerPhone = order.customerPhone,
                                            customerAddress = order.customerAddress,
                                            items = selectedDeliveryOrderCartItems.toList(),
                                            subTotal = sub,
                                            discount = disc,
                                            finalTotal = finalCost
                                        )
                                        viewModel.checkoutDelivery(order.id, disc)
                                        showCheckoutShipDialog = null
                                        receiptToPrint = receiptData
                                    }
                                ) {
                                    Icon(Icons.Default.Print, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Thanh toán Giao Hàng")
                                }
                            }
                        }
                    }
                }
            }

            // DIALOG: CREATE NEW SHIP ORDER
            if (showCreateDeliveryDialog) {
                var custName by remember { mutableStateOf("") }
                var custPhone by remember { mutableStateOf("") }
                var custAddress by remember { mutableStateOf("") }
                var shipNote by remember { mutableStateOf("") }

                Dialog(
                    onDismissRequest = { showCreateDeliveryDialog = false },
                    properties = DialogProperties(usePlatformDefaultWidth = false)
                ) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp)
                            .border(1.dp, Color.Black.copy(alpha = 0.1f), RoundedCornerShape(20.dp)),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                            Text("ĐƠN HÀNG SHIP MỚI", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 12.dp))

                            OutlinedTextField(
                                value = custName,
                                onValueChange = { custName = it },
                                label = { Text("Họ tên khách hàng *") },
                                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).testTag("customer_name_field")
                            )

                            OutlinedTextField(
                                value = custPhone,
                                onValueChange = { custPhone = it },
                                label = { Text("Số điện thoại *") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).testTag("customer_phone_field")
                            )

                            OutlinedTextField(
                                value = custAddress,
                                onValueChange = { custAddress = it },
                                label = { Text("Địa chỉ nhận hàng *") },
                                leadingIcon = { Icon(Icons.Default.PinDrop, contentDescription = null) },
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).testTag("customer_address_field")
                            )

                            OutlinedTextField(
                                value = shipNote,
                                onValueChange = { shipNote = it },
                                label = { Text("Ghi chú nội bộ / chỉ dẫn giao") },
                                leadingIcon = { Icon(Icons.Default.EditNote, contentDescription = null) },
                                placeholder = { Text("Ví dụ: Giao trước 12h...") },
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).testTag("customer_note_field")
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { showCreateDeliveryDialog = false }) {
                                    Text("Hủy bỏ")
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        if (custName.isNotBlank() && custPhone.isNotBlank() && custAddress.isNotBlank()) {
                                            viewModel.createDeliveryOrder(custName, custPhone, custAddress, shipNote)
                                            showCreateDeliveryDialog = false
                                        }
                                    }
                                ) {
                                    Text("Tạo Đơn")
                                }
                            }
                        }
                    }
                }
            }

            // DIALOG: ADD BOOK MENU DISH
            if (showAddMenuDialog) {
                var menuName by remember { mutableStateOf("") }
                var menuPrice by remember { mutableStateOf("") }
                var menuCategory by remember { mutableStateOf("Món ăn") }

                Dialog(
                    onDismissRequest = { showAddMenuDialog = false },
                    properties = DialogProperties(usePlatformDefaultWidth = false)
                ) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp)
                            .border(1.dp, Color.Black.copy(alpha = 0.1f), RoundedCornerShape(20.dp)),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                            Text("Thêm Sản Phẩm Mới", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 12.dp))

                            OutlinedTextField(
                                value = menuName,
                                onValueChange = { menuName = it },
                                label = { Text("Tên sản phẩm") },
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).testTag("add_menu_name")
                            )

                            OutlinedTextField(
                                value = menuPrice,
                                onValueChange = { menuPrice = it },
                                label = { Text("Đơn giá niêm yết (đ)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp).testTag("add_menu_price")
                            )

                            Text("Danh mục", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(bottom = 4.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                listOf("Món ăn", "Nước uống", "Tráng miệng").forEach { cat ->
                                    val sl = cat == menuCategory
                                    FilterChip(
                                        selected = sl,
                                        onClick = { menuCategory = cat },
                                        label = { Text(cat) },
                                        modifier = Modifier.weight(1f).padding(horizontal = 2.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { showAddMenuDialog = false }) {
                                    Text("Bỏ qua")
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        val parsedPrice = menuPrice.toDoubleOrNull() ?: 0.0
                                        if (menuName.isNotBlank() && parsedPrice > 0.0) {
                                            viewModel.addNewMenuItem(menuName, parsedPrice, menuCategory)
                                            showAddMenuDialog = false
                                        }
                                    }
                                ) {
                                    Text("Lưu món")
                                }
                            }
                        }
                    }
                }
            }

            // DIALOG: PRINTABLE BILL RECEIPT
            receiptToPrint?.let { receipt ->
                PrintReceiptDialog(
                    receipt = receipt,
                    onDismiss = { receiptToPrint = null }
                )
            }
        }
    }
}
}

// ======================= VIEW COMPONENTS =======================

// 1. DINE-IN TABLES LISTING
@Composable
fun TablesGridScreen(
    tables: List<TableEntity>,
    allCartItems: List<CartItemEntity>,
    onTableClick: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Column(modifier = Modifier.padding(bottom = 16.dp)) {
            Text(
                text = "Sơ Đồ 10 Bàn Phục Vụ",
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground,
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = "Chọn bàn để thêm nước, đồ ăn hoặc ghi chú và trả hóa đơn.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(tables) { table ->
                val tableCart = allCartItems.filter { it.tableId == table.id }
                val tableTotalSum = tableCart.sumOf { it.totalPrice }

                val isOccupied = table.isOccupied
                val bgBrush = if (isOccupied) {
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF80D8FF), // Beautiful Light Ocean Cyan
                            Color(0xFF0288D1)  // Smooth rich medium sky-blue
                        )
                    )
                } else {
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFFF0F7FF), // Bright and beautiful ice sky-white
                            Color(0xFFD0E1FD)  // Super soft pastel baby blue
                        )
                    )
                }

                Card(
                    onClick = { onTableClick(table.id) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp)
                        .border(
                            width = if (isOccupied) 2.dp else 1.dp,
                            color = if (isOccupied) Color(0xFF4FC3F7) else Color(0x330D47A1),
                            shape = RoundedCornerShape(20.dp)
                        )
                        .testTag("table_card_${table.id}"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    elevation = CardDefaults.cardElevation(defaultElevation = if (isOccupied) 6.dp else 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(brush = bgBrush)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (isOccupied) Icons.Default.Restaurant else Icons.Default.DinnerDining,
                                    contentDescription = null,
                                    tint = if (isOccupied) Color.White else Color(0xFF0288D1),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = table.name,
                                    fontWeight = FontWeight.ExtraBold,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isOccupied) Color.White else Color(0xFF0D47A1)
                                )
                            }

                            // Indicator point
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(if (isOccupied) Color.White else Color(0xFF29B6F6))
                            )
                        }

                        if (isOccupied) {
                            Column {
                                Text(
                                    text = formatVnd(tableTotalSum),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(top = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ShoppingCart,
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.85f),
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Đang ăn: ${tableCart.sumOf { it.quantity }} món",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.9f),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = Color(0xFF0288D1),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Sẵn sàng (Trống)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF0288D1),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// 2. SHIPPING/DELIVERY TAB COMPONENT
@Composable
fun DeliveryOrdersScreen(
    deliveryOrders: List<DeliveryOrderEntity>,
    allCartItems: List<CartItemEntity>,
    onCreateNewDelivery: () -> Unit,
    onSelectDelivery: (Long) -> Unit
) {
    var activeFilterStatus by remember { mutableStateOf("Tất cả") }
    val filters = listOf("Tất cả", "Đang chuẩn bị", "Đang giao", "Đã giao")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = "Đơn Hàng Giao Ship",
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "Điền thông tin khách hàng",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Button(
                onClick = onCreateNewDelivery,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Tạo Đơn",
                    maxLines = 1,
                    softWrap = false,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Horizontal filter bar
        ScrollableTabRow(
            selectedTabIndex = filters.indexOf(activeFilterStatus),
            edgePadding = 0.dp,
            indicator = { positions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(positions[filters.indexOf(activeFilterStatus)]),
                    color = MaterialTheme.colorScheme.secondary
                )
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            filters.forEach { statusText ->
                Tab(
                    selected = statusText == activeFilterStatus,
                    onClick = { activeFilterStatus = statusText },
                    text = { Text(statusText, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        val displayedOrders = if (activeFilterStatus == "Tất cả") {
            deliveryOrders
        } else {
            deliveryOrders.filter { it.status == activeFilterStatus }
        }

        if (displayedOrders.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.LocalShipping,
                    contentDescription = null,
                    modifier = Modifier.size(54.dp),
                    tint = Color.LightGray
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text("Không có đơn hàng nào khớp bộ lọc!", color = Color.Gray, style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(displayedOrders) { order ->
                    val orderCart = allCartItems.filter { it.deliveryOrderId == order.id }
                    val orderTotal = orderCart.sumOf { it.totalPrice }

                    val badgeColor = when (order.status) {
                        "Đang chuẩn bị" -> Color(0xFFFF9800)
                        "Đang giao" -> Color(0xFF2196F3)
                        "Đã giao" -> Color(0xFF4CAF50)
                        else -> Color.Gray
                    }

                    val isDark = isSystemInDarkTheme()
                    Card(
                        onClick = { onSelectDelivery(order.id) },
                        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = if (isDark) 0.08f else 0.65f)),
                        shape = RoundedCornerShape(20.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Color.White.copy(alpha = if (isDark) 0.15f else 0.5f), RoundedCornerShape(20.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = order.customerName,
                                        fontWeight = FontWeight.ExtraBold,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(badgeColor.copy(alpha = 0.15f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = order.status,
                                            color = badgeColor,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                Text(
                                    text = "SĐT Khách: ${order.customerPhone}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(top = 4.dp)
                                )

                                Row(modifier = Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.PinDrop, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = order.customerAddress,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (order.note.isNotEmpty()) {
                                    Text(
                                        text = "Chỉ dẫn: ${order.note}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                            }

                            // Price and goods sum
                            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(start = 12.dp)) {
                                Text(
                                    text = if (order.status == "Đã giao") formatVnd(order.totalAmount) else formatVnd(orderTotal),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "${orderCart.sumOf { it.quantity }} món ăn",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.Gray
                                )
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = "Chi tiết",
                                    tint = Color.Gray,
                                    modifier = Modifier.padding(top = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// 3. TABLE ORDER DETAIL CONTROLLER
@Composable
fun TableOrderDetailsScreen(
    table: TableEntity,
    cartItems: List<CartItemEntity>,
    onClose: () -> Unit,
    onAddClick: () -> Unit,
    onQtyChange: (CartItemEntity, Int) -> Unit,
    onEditItemClick: (CartItemEntity) -> Unit,
    onCheckoutClick: () -> Unit,
    onClearTable: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Trở lại")
            }
            Text(
                text = "${table.name} - ORDER MÓN",
                fontWeight = FontWeight.Black,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            IconButton(
                onClick = onClearTable,
                colors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) {
                Icon(Icons.Default.DeleteSweep, contentDescription = "Dọn bàn trống")
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Order bill checklist
        val isDark = isSystemInDarkTheme()
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .border(1.dp, Color.White.copy(alpha = if (isDark) 0.15f else 0.5f), RoundedCornerShape(24.dp)),
            colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = if (isDark) 0.08f else 0.65f)),
            shape = RoundedCornerShape(24.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            if (cartItems.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.ShoppingCart,
                        contentDescription = null,
                        modifier = Modifier.size(54.dp),
                        tint = Color.LightGray
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Bàn ăn này chưa gọi món!", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Text("Bấm 'Thêm món & Nước' để chọn đồ.", style = MaterialTheme.typography.bodySmall, color = Color.Gray, modifier = Modifier.padding(top = 4.dp))
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(cartItems) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White.copy(alpha = if (isDark) 0.05f else 0.45f))
                                .border(1.dp, Color.White.copy(alpha = if (isDark) 0.08f else 0.35f), RoundedCornerShape(16.dp))
                                .clickable { onEditItemClick(item) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
                                if (item.addOns.isNotEmpty()) {
                                    Text("+ ${item.addOns}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                                }
                                if (item.note.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 4.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(Color.Red.copy(alpha = 0.1f))
                                            .padding(6.dp, 2.dp)
                                    ) {
                                        Text("(*) ${item.note}", style = MaterialTheme.typography.bodySmall, color = Color.Red, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Text("Đơn giá: ${formatVnd(item.price + item.addOnsPrice)}", style = MaterialTheme.typography.bodySmall, color = Color.Gray, modifier = Modifier.padding(top = 2.dp))
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(formatVnd(item.totalPrice), fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(top = 6.dp)
                                ) {
                                    IconButton(
                                        onClick = { onQtyChange(item, item.quantity - 1) },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(Icons.Default.Remove, contentDescription = "Giảm", modifier = Modifier.size(16.dp))
                                    }
                                    Text("${item.quantity}", fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp))
                                    IconButton(
                                        onClick = { onQtyChange(item, item.quantity + 1) },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = "Tăng", modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Actions panel
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color.White.copy(alpha = if (isDark) 0.15f else 0.5f), RoundedCornerShape(24.dp)),
            colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = if (isDark) 0.12f else 0.85f)),
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Tổng số lượng:")
                    Text("${cartItems.sumOf { it.quantity }} phần ăn", fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("TẠM TÍNH BILL:", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Text(formatVnd(cartItems.sumOf { it.totalPrice }), fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleLarge)
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = onAddClick,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("table_order_add_item"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.AddShoppingCart, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Gọi Món", fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = onCheckoutClick,
                        enabled = cartItems.isNotEmpty(),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("table_order_checkout"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Payment, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tính Tiền", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// 4. DELIVERY ORDER DETAIL CONTROLLER
@Composable
fun DeliveryOrderDetailsScreen(
    order: DeliveryOrderEntity,
    cartItems: List<CartItemEntity>,
    onClose: () -> Unit,
    onAddClick: () -> Unit,
    onQtyChange: (CartItemEntity, Int) -> Unit,
    onEditItemClick: (CartItemEntity) -> Unit,
    onStatusChange: (String) -> Unit,
    onCheckoutClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Trở lại")
            }
            Text(
                text = "CHI TIẾT ĐƠN SHIP",
                fontWeight = FontWeight.Black,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.secondary
            )
            IconButton(
                onClick = onDeleteClick,
                colors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) {
                Icon(Icons.Default.Delete, contentDescription = "Xóa đơn ship")
            }
        }

        // Customer Info Brief Card
        val isDark = isSystemInDarkTheme()
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .border(1.dp, Color.White.copy(alpha = if (isDark) 0.12f else 0.45f), RoundedCornerShape(16.dp)),
            colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = if (isDark) 0.05f else 0.55f)),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Khách hàng: ${order.customerName}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("SĐT liên hệ: ${order.customerPhone}", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Default.PinDrop, contentDescription = null, modifier = Modifier.size(18.dp).padding(top = 2.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Địa chỉ giao: ${order.customerAddress}", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Order bill checklist
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .border(1.dp, Color.White.copy(alpha = if (isDark) 0.15f else 0.5f), RoundedCornerShape(24.dp)),
            colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = if (isDark) 0.08f else 0.65f)),
            shape = RoundedCornerShape(24.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            if (cartItems.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.ShoppingCart,
                        contentDescription = null,
                        modifier = Modifier.size(54.dp),
                        tint = Color.LightGray
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Đơn ship chưa chọn món nào!", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Text("Bấm 'Thêm món & Nước' để lên bill cho khách ship.", style = MaterialTheme.typography.bodySmall, color = Color.Gray, modifier = Modifier.padding(top = 4.dp))
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(cartItems) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White.copy(alpha = if (isDark) 0.05f else 0.45f))
                                .border(1.dp, Color.White.copy(alpha = if (isDark) 0.08f else 0.35f), RoundedCornerShape(16.dp))
                                .clickable { onEditItemClick(item) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
                                if (item.addOns.isNotEmpty()) {
                                    Text("+ ${item.addOns}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                                }
                                if (item.note.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 4.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(Color.Red.copy(alpha = 0.1f))
                                            .padding(6.dp, 2.dp)
                                    ) {
                                        Text("(*) ${item.note}", style = MaterialTheme.typography.bodySmall, color = Color.Red, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Text("Đơn giá: ${formatVnd(item.price + item.addOnsPrice)}", style = MaterialTheme.typography.bodySmall, color = Color.Gray, modifier = Modifier.padding(top = 2.dp))
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(formatVnd(item.totalPrice), fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(top = 6.dp)
                                ) {
                                    IconButton(
                                        onClick = { onQtyChange(item, item.quantity - 1) },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(Icons.Default.Remove, contentDescription = "Giảm", modifier = Modifier.size(16.dp))
                                    }
                                    Text("${item.quantity}", fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp))
                                    IconButton(
                                        onClick = { onQtyChange(item, item.quantity + 1) },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = "Tăng", modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Progress Actions and payment
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color.White.copy(alpha = if (isDark) 0.15f else 0.5f), RoundedCornerShape(24.dp)),
            colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = if (isDark) 0.12f else 0.85f)),
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Status modifier
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Trạng thái:", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("Đang chuẩn bị", "Đang giao").forEach { step ->
                            val active = order.status == step
                            ElevatedFilterChip(
                                selected = active,
                                onClick = { onStatusChange(step) },
                                label = { Text(step) }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Tổng Ship COD:")
                    Text(formatVnd(cartItems.sumOf { it.totalPrice }), fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onAddClick,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.AddShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Lên món", fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, softWrap = false)
                    }

                    Button(
                        onClick = onCheckoutClick,
                        enabled = cartItems.isNotEmpty() && order.status != "Đã giao",
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Inventory2, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Giao thành công", fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

// 5. FOOD/BEVERAGE SELECT DIALOG GRID
@Composable
fun FoodSelectionSheet(
    onClose: () -> Unit,
    menuItems: List<MenuItemEntity>,
    onItemSelect: (MenuItemEntity) -> Unit
) {
    val isDark = isSystemInDarkTheme()
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp)
                .fillMaxHeight(0.88f)
                .border(
                    width = 1.dp,
                    color = Color.Black.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(24.dp)
                ),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("CHỌN MÓN ĂN & ĐỒ UỐNG", fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium)
                    IconButton(onClick = onClose) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                HorizontalDivider()

                var activeCatTab by remember { mutableStateOf("Tất cả") }
                val categories = listOf("Tất cả", "Món ăn", "Nước uống", "Tráng miệng")

                ScrollableTabRow(
                    selectedTabIndex = categories.indexOf(activeCatTab),
                    edgePadding = 12.dp,
                    indicator = { tabPositions ->
                        TabRowDefaults.SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[categories.indexOf(activeCatTab)]),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                ) {
                    categories.forEach { cat ->
                        Tab(
                            selected = cat == activeCatTab,
                            onClick = { activeCatTab = cat },
                            text = { Text(cat, fontWeight = FontWeight.Bold) }
                        )
                    }
                }

                val listToShow = if (activeCatTab == "Tất cả") menuItems else menuItems.filter { it.category == activeCatTab }

                if (listToShow.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize().weight(1f), contentAlignment = Alignment.Center) {
                        Text("Chưa có đồ ăn nào trong danh mục này", color = Color.Gray)
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.fillMaxSize().weight(1f).padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(listToShow) { item ->
                            Card(
                                onClick = { if (item.isAvailable) onItemSelect(item) },
                                colors = CardDefaults.cardColors(
                                    containerColor = if (item.isAvailable) MaterialTheme.colorScheme.background else Color.LightGray.copy(alpha = 0.3f)
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(110.dp)
                                    .border(1.dp, Color.LightGray.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                    .testTag("selection_food_${item.id}"),
                                enabled = item.isAvailable
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(10.dp),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text(item.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(item.category, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(formatVnd(item.price), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
                                        if (!item.isAvailable) {
                                            Text("Hết món", style = MaterialTheme.typography.bodySmall, color = Color.Red, fontWeight = FontWeight.Bold)
                                        } else {
                                            Icon(Icons.Default.AddCircle, contentDescription = "Add", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// 6. DIALOG: CUSTOMIZE NOTE & TOPPINGS ADDON (MÓN ĂN THÊM) ON SESSIONS
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomizeItemDialog(
    menuItem: MenuItemEntity,
    popularNotes: List<String>,
    extraAddOns: List<Pair<String, Double>>,
    onAddQuickNote: (String) -> Unit,
    onAddExtraAddOn: (String, Double) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (Int, String, String, Double) -> Unit
) {
    val isDark = isSystemInDarkTheme()
    var quantity by remember { mutableStateOf(1) }
    var selectedNote by remember { mutableStateOf("") }
    var userCustomNote by remember { mutableStateOf("") }
    val chosenToppings = remember { mutableStateListOf<Pair<String, Double>>() }

    var showAddNoteField by remember { mutableStateOf(false) }
    var newNoteInput by remember { mutableStateOf("") }

    var showAddAddonField by remember { mutableStateOf(false) }
    var newAddonName by remember { mutableStateOf("") }
    var newAddonPrice by remember { mutableStateOf("") }

    val computedSingleAddonCost = chosenToppings.sumOf { it.second }
    val computedTotal = (menuItem.price + computedSingleAddonCost) * quantity

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp)
                .fillMaxHeight(0.90f)
                .border(
                    width = 1.dp,
                    color = Color.Black.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(20.dp)
                ),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                Text(
                    text = "TÙY CHỈNH MÓN",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )

                Text(
                    text = menuItem.name,
                    fontWeight = FontWeight.Black,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(bottom = 12.dp)
                        .align(Alignment.CenterHorizontally)
                )

                HorizontalDivider()

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                ) {
                    // Qty selectors
                    Text("Số lượng phần ăn:", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { if (quantity > 1) quantity-- }) {
                            Icon(Icons.Default.RemoveCircle, contentDescription = null, modifier = Modifier.size(32.dp))
                        }
                        Text("$quantity", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 24.dp))
                        IconButton(onClick = { quantity++ }) {
                            Icon(Icons.Default.AddCircle, contentDescription = null, modifier = Modifier.size(32.dp))
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Popular notes
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Ghi chú nhanh có sẵn:", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = { showAddNoteField = !showAddNoteField }) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(2.dp))
                            Text("Tạo ghi chú mới", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (showAddNoteField) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = newNoteInput,
                                onValueChange = { newNoteInput = it },
                                placeholder = { Text("Tên ghi chú (VD: Không hành)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    if (newNoteInput.isNotBlank()) {
                                        onAddQuickNote(newNoteInput.trim())
                                        selectedNote = newNoteInput.trim()
                                        newNoteInput = ""
                                        showAddNoteField = false
                                    }
                                },
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("Thêm")
                            }
                        }
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        popularNotes.forEach { note ->
                            val selected = selectedNote == note
                            SuggestionChip(
                                onClick = { selectedNote = if (selected) "" else note },
                                label = { Text(note) },
                                border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = userCustomNote,
                        onValueChange = { userCustomNote = it },
                        label = { Text("Món thêm tự chỉnh / Ghi chú khác") },
                        placeholder = { Text("Ví dụ: Nhiều gia vị, tráng ly trước...") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Toppings Addons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Món kèm thêm", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                        TextButton(
                            onClick = { showAddAddonField = !showAddAddonField },
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(2.dp))
                            Text("Thêm món kèm", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (showAddAddonField) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFFF1F5F9), RoundedCornerShape(12.dp))
                                .padding(10.dp)
                        ) {
                            OutlinedTextField(
                                value = newAddonName,
                                onValueChange = { newAddonName = it },
                                placeholder = { Text("Tên món kèm (VD: Thêm bơ)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = newAddonPrice,
                                    onValueChange = { newAddonPrice = it },
                                    placeholder = { Text("Giá (VD: 5000)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        val priceVal = newAddonPrice.toDoubleOrNull() ?: 0.0
                                        if (newAddonName.isNotBlank()) {
                                            val newItem = Pair(newAddonName.trim(), priceVal)
                                            onAddExtraAddOn(newItem.first, newItem.second)
                                            if (!chosenToppings.contains(newItem)) {
                                                chosenToppings.add(newItem)
                                            }
                                            newAddonName = ""
                                            newAddonPrice = ""
                                            showAddAddonField = false
                                        }
                                    },
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text("Tạo")
                                }
                            }
                        }
                    }

                    extraAddOns.forEach { topping ->
                        val isChosen = chosenToppings.contains(topping)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (isChosen) chosenToppings.remove(topping) else chosenToppings.add(topping)
                                }
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = isChosen,
                                    onCheckedChange = {
                                        if (isChosen) chosenToppings.remove(topping) else chosenToppings.add(topping)
                                    }
                                )
                                Text(topping.first, style = MaterialTheme.typography.bodyMedium)
                            }
                            Text("+${formatVnd(topping.second)}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                // Confirm math action
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("TỔNG CHI PHÍ:", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                        Text(formatVnd(computedTotal), fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
                    }

                    Button(
                        onClick = {
                            val finalNote = if (userCustomNote.isNotBlank()) userCustomNote else selectedNote
                            val addOnText = chosenToppings.joinToString(", ") { it.first }
                            onConfirm(quantity, finalNote, addOnText, computedSingleAddonCost)
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Lên Món Này")
                    }
                }
            }
        }
    }
}

// 7. DIALOG: EDIT EXISTING CART ITEM NOTES AND ADDONS
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditCartItemDialog(
    cartItem: CartItemEntity,
    popularNotes: List<String>,
    extraAddOns: List<Pair<String, Double>>,
    onAddQuickNote: (String) -> Unit,
    onAddExtraAddOn: (String, Double) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (String, String, Double) -> Unit
) {
    val isDark = isSystemInDarkTheme()
    var noteInput by remember { mutableStateOf(cartItem.note) }
    var selectedNoteChip by remember { mutableStateOf("") }
    val chosenToppings = remember {
        mutableStateListOf<Pair<String, Double>>().apply {
            extraAddOns.forEach { topping ->
                if (cartItem.addOns.contains(topping.first)) {
                    add(topping)
                }
            }
        }
    }

    var showAddNoteField by remember { mutableStateOf(false) }
    var newNoteInput by remember { mutableStateOf("") }

    var showAddAddonField by remember { mutableStateOf(false) }
    var newAddonName by remember { mutableStateOf("") }
    var newAddonPrice by remember { mutableStateOf("") }

    val computedSingleAddonCost = chosenToppings.sumOf { it.second }
    val computedTotal = (cartItem.price + computedSingleAddonCost) * cartItem.quantity

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp)
                .fillMaxHeight(0.90f)
                .border(
                    width = 1.dp,
                    color = Color.Black.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(20.dp)
                ),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                Text(
                    text = "SỬA GHI CHÚ / MÓN THÊM",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )

                Text(
                    text = cartItem.name,
                    fontWeight = FontWeight.Black,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(bottom = 12.dp)
                        .align(Alignment.CenterHorizontally)
                )

                HorizontalDivider()

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                ) {
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Ghi chú nhanh có sẵn:", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = { showAddNoteField = !showAddNoteField }) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(2.dp))
                            Text("Tạo ghi chú mới", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (showAddNoteField) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = newNoteInput,
                                onValueChange = { newNoteInput = it },
                                placeholder = { Text("Tên ghi chú (VD: Nhiều cay)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    if (newNoteInput.isNotBlank()) {
                                        onAddQuickNote(newNoteInput.trim())
                                        noteInput = newNoteInput.trim()
                                        newNoteInput = ""
                                        showAddNoteField = false
                                    }
                                },
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("Thêm")
                            }
                        }
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        popularNotes.forEach { note ->
                            val selected = noteInput == note || selectedNoteChip == note
                            SuggestionChip(
                                onClick = {
                                    if (selected) {
                                        selectedNoteChip = ""
                                        noteInput = ""
                                    } else {
                                        selectedNoteChip = note
                                        noteInput = note
                                    }
                                },
                                label = { Text(note) },
                                border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text("Ghi chú & Yêu cầu chỉnh món:", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = { noteInput = it },
                        placeholder = { Text("Ví dụ: Trà sữa ít đường, nhiều bơ béo...") },
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Món kèm thêm", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                        TextButton(
                            onClick = { showAddAddonField = !showAddAddonField },
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(2.dp))
                            Text("Thêm món kèm", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (showAddAddonField) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFFF1F5F9), RoundedCornerShape(12.dp))
                                .padding(10.dp)
                        ) {
                            OutlinedTextField(
                                value = newAddonName,
                                onValueChange = { newAddonName = it },
                                placeholder = { Text("Tên món kèm (VD: Thêm phô mai)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = newAddonPrice,
                                    onValueChange = { newAddonPrice = it },
                                    placeholder = { Text("Giá (VD: 8000)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        val priceVal = newAddonPrice.toDoubleOrNull() ?: 0.0
                                        if (newAddonName.isNotBlank()) {
                                            val newItem = Pair(newAddonName.trim(), priceVal)
                                            onAddExtraAddOn(newItem.first, newItem.second)
                                            if (!chosenToppings.contains(newItem)) {
                                                chosenToppings.add(newItem)
                                            }
                                            newAddonName = ""
                                            newAddonPrice = ""
                                            showAddAddonField = false
                                        }
                                    },
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text("Tạo")
                                }
                            }
                        }
                    }

                    extraAddOns.forEach { topping ->
                        val isChosen = chosenToppings.contains(topping)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (isChosen) chosenToppings.remove(topping) else chosenToppings.add(topping)
                                }
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = isChosen,
                                    onCheckedChange = {
                                        if (isChosen) chosenToppings.remove(topping) else chosenToppings.add(topping)
                                    }
                                )
                                Text(topping.first, style = MaterialTheme.typography.bodyMedium)
                            }
                            Text("+${formatVnd(topping.second)}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("MỚI TỔNG CHI PHÍ:", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                        Text(formatVnd(computedTotal), fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
                    }

                    Button(
                        onClick = {
                            val addOnText = chosenToppings.joinToString(", ") { it.first }
                            onConfirm(noteInput, addOnText, computedSingleAddonCost)
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Xác Nhận Sửa")
                    }
                }
            }
        }
    }
}

// 8. MENU DIRECTORY CATALOG EXCLUSIVES
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MenuCatalogScreen(
    menuItems: List<MenuItemEntity>,
    popularNotes: List<String>,
    extraAddOns: List<Pair<String, Double>>,
    onAddNewItem: () -> Unit,
    onToggleAvailability: (MenuItemEntity) -> Unit,
    onDeleteMenuItem: (MenuItemEntity) -> Unit,
    onAddPopularNote: (String) -> Unit,
    onRemovePopularNote: (String) -> Unit,
    onAddExtraAddOn: (String, Double) -> Unit,
    onRemoveExtraAddOn: (Pair<String, Double>) -> Unit
) {
    val isDark = isSystemInDarkTheme()
    var activeSubTab by remember { mutableStateOf(0) } // 0: Món Ăn, 1: Ghi Chú & Món Kèm

    var editSearchQuery by remember { mutableStateOf("") }
    var selectedCatFilter by remember { mutableStateOf("Tất cả") }

    val categories = listOf("Tất cả", "Món ăn", "Nước uống", "Tráng miệng")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Q Lý Thực Đơn & Ghi Chú",
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "Quản lý danh mục món, ghi chú nhanh & món kèm",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (activeSubTab == 0) {
                Button(
                    onClick = onAddNewItem,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Món Mới")
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Sub-tabs
        TabRow(
            selectedTabIndex = activeSubTab,
            containerColor = Color.Transparent,
            modifier = Modifier.clip(RoundedCornerShape(12.dp))
        ) {
            Tab(
                selected = activeSubTab == 0,
                onClick = { activeSubTab = 0 },
                text = { Text("Danh Sách Món (${menuItems.size})", fontWeight = FontWeight.Bold) }
            )
            Tab(
                selected = activeSubTab == 1,
                onClick = { activeSubTab = 1 },
                text = { Text("Ghi Chú & Món Kèm", fontWeight = FontWeight.Bold) }
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (activeSubTab == 0) {
            // Search Input
            OutlinedTextField(
                value = editSearchQuery,
                onValueChange = { editSearchQuery = it },
                placeholder = { Text("Tìm tên món ăn, cà phê sữa, bánh...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Category Select
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                categories.forEach { cat ->
                    val active = cat == selectedCatFilter
                    ElevatedFilterChip(
                        selected = active,
                        onClick = { selectedCatFilter = cat },
                        label = { Text(cat) },
                        modifier = Modifier.weight(1f).padding(horizontal = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Filter outcomes
            val itemsMatched = menuItems.filter { item ->
                val matchText = item.name.contains(editSearchQuery, ignoreCase = true)
                val matchCat = selectedCatFilter == "Tất cả" || item.category == selectedCatFilter
                matchText && matchCat
            }

            if (itemsMatched.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().weight(1f), contentAlignment = Alignment.Center) {
                    Text("Không có món nào thỏa mãn từ khóa kiếm", color = Color.Gray)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(itemsMatched) { item ->
                        ListItem(
                            headlineContent = {
                                Text(item.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
                            },
                            supportingContent = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(item.category, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(if (item.isAvailable) Color.Green else Color.Red)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (item.isAvailable) "Còn bán" else "Đã ngưng",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (item.isAvailable) Color.Green else Color.Red
                                    )
                                }
                            },
                            trailingContent = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = formatVnd(item.price),
                                        fontWeight = FontWeight.Black,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(end = 12.dp)
                                    )

                                    // Check Switch toggle
                                    Switch(
                                        checked = item.isAvailable,
                                        onCheckedChange = { onToggleAvailability(item) }
                                    )

                                    IconButton(onClick = { onDeleteMenuItem(item) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Xóa món", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.White.copy(alpha = if (isDark) 0.08f else 0.65f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .border(1.dp, Color.White.copy(alpha = if (isDark) 0.15f else 0.5f), RoundedCornerShape(16.dp))
                        )
                    }
                }
            }
        } else {
            // Sub-Tab 1: Ghi Chú Nhanh & Món Kèm Management
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Card 1: Ghi Chú Nhanh Có Sẵn
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Ghi Chú Nhanh Có Sẵn", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        Text("Quản lý các câu ghi chú chọn nhanh khi order", style = MaterialTheme.typography.bodySmall, color = Color.Gray)

                        Spacer(modifier = Modifier.height(12.dp))

                        var newNoteTxt by remember { mutableStateOf("") }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = newNoteTxt,
                                onValueChange = { newNoteTxt = it },
                                placeholder = { Text("Tên ghi chú mới (VD: Không hành)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    if (newNoteTxt.isNotBlank()) {
                                        onAddPopularNote(newNoteTxt.trim())
                                        newNoteTxt = ""
                                    }
                                },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Thêm")
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            popularNotes.forEach { note ->
                                InputChip(
                                    selected = false,
                                    onClick = { },
                                    label = { Text(note) },
                                    trailingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Xóa",
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clickable { onRemovePopularNote(note) }
                                        )
                                    }
                                )
                            }
                        }
                    }
                }

                // Card 2: Tùy Chọn Món Kèm (Add-ons / Toppings)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Món Kèm Thêm (Toppings / Add-ons)", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        Text("Quản lý tùy chọn kèm thêm có tính phí khi order", style = MaterialTheme.typography.bodySmall, color = Color.Gray)

                        Spacer(modifier = Modifier.height(12.dp))

                        var newAddonNameTxt by remember { mutableStateOf("") }
                        var newAddonPriceTxt by remember { mutableStateOf("") }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFFF8FAFC), RoundedCornerShape(12.dp))
                                .padding(12.dp)
                        ) {
                            OutlinedTextField(
                                value = newAddonNameTxt,
                                onValueChange = { newAddonNameTxt = it },
                                placeholder = { Text("Tên món kèm (Ví dụ: Thêm Bơ Béo)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = newAddonPriceTxt,
                                    onValueChange = { newAddonPriceTxt = it },
                                    placeholder = { Text("Giá tiền (Ví dụ: 10000)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        val priceVal = newAddonPriceTxt.toDoubleOrNull() ?: 0.0
                                        if (newAddonNameTxt.isNotBlank()) {
                                            onAddExtraAddOn(newAddonNameTxt.trim(), priceVal)
                                            newAddonNameTxt = ""
                                            newAddonPriceTxt = ""
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Tạo Món Kèm")
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        extraAddOns.forEach { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.AddCircleOutline, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(item.first, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "+${formatVnd(item.second)}",
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.secondary,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(end = 8.dp)
                                    )
                                    IconButton(onClick = { onRemoveExtraAddOn(item) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Xóa", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                            HorizontalDivider(color = Color.LightGray.copy(alpha = 0.3f))
                        }
                    }
                }
            }
        }
    }
}

// 9. REVENUE STATEMENT CHART & LOGS
@Composable
fun ReportsScreen(
    revenueRecords: List<RevenueRecordEntity>,
    tables: List<TableEntity>,
    deliveryOrders: List<DeliveryOrderEntity>,
    onResetDb: () -> Unit
) {
    val totalRevenueCollected = revenueRecords.sumOf { it.totalAmount }
    val recordCount = revenueRecords.size

    val tablePurchases = revenueRecords.filter { it.tableId != -1 }
    val deliveryPurchases = revenueRecords.filter { it.tableId == -1 }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Báo Cáo Doanh Thu Ngày",
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "Thống kê thời gian thực tất cả hóa đơn thanh toán",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(
                onClick = onResetDb,
                colors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = "Reset Doanh Thu")
            }
        }

        // Broad stats banner summary widget
        val isDark = isSystemInDarkTheme()
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, Color.White.copy(alpha = if (isDark) 0.25f else 0.7f), RoundedCornerShape(24.dp)),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.55f else 0.85f)),
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("TỔNG DOANH THU THU VỀ", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Text(
                    text = formatVnd(totalRevenueCollected),
                    fontWeight = FontWeight.Black,
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(vertical = 4.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Số đơn", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text("$recordCount bộ", fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Tại bàn", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(formatVnd(tablePurchases.sumOf { it.totalAmount }), fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Giao hàng", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(formatVnd(deliveryPurchases.sumOf { it.totalAmount }), fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Visual distribution ratio chart (using standard compose Canvas)
        Text("Tỷ Lệ Đóng Góp Doanh Thu:", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 6.dp))
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color.White.copy(alpha = if (isDark) 0.15f else 0.5f), RoundedCornerShape(24.dp)),
            colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = if (isDark) 0.08f else 0.65f)),
            shape = RoundedCornerShape(24.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                val tableAmt = tablePurchases.sumOf { it.totalAmount }
                val shipAmt = deliveryPurchases.sumOf { it.totalAmount }
                val totalSum = (tableAmt + shipAmt).coerceAtLeast(1.0)

                val tableWeight = (tableAmt / totalSum).toFloat()
                val shipWeight = (shipAmt / totalSum).toFloat()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp)
                        .clip(RoundedCornerShape(12.dp))
                ) {
                    if (tableAmt == 0.0 && shipAmt == 0.0) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.LightGray)
                        )
                    } else {
                        if (tableWeight > 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .weight(tableWeight)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("${(tableWeight * 100).toInt()}%", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (shipWeight > 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .weight(shipWeight)
                                    .background(MaterialTheme.colorScheme.secondary),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("${(shipWeight * 100).toInt()}%", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(10.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp)))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Phục vụ tại bàn", style = MaterialTheme.typography.bodySmall)
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(10.dp).background(MaterialTheme.colorScheme.secondary, RoundedCornerShape(2.dp)))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Phần ship giao hàng", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Sales history listing
        Text("Nhật Ký Giao Dịch Đã Thanh Toán:", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 6.dp))
        if (revenueRecords.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Hôm nay chưa phát sinh giao dịch nào", color = Color.Gray, style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            revenueRecords.forEach { record ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = if (isDark) 0.08f else 0.65f)),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = if (isDark) 0.15f else 0.5f)),
                    shape = RoundedCornerShape(16.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (record.tableId == -1) Icons.Default.LocalShipping else Icons.Default.Restaurant,
                                    contentDescription = null,
                                    tint = if (record.tableId == -1) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = record.tableName,
                                    fontWeight = FontWeight.ExtraBold,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }

                            Text(
                                text = formatVnd(record.totalAmount),
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }

                        Text(
                            text = "Chi tiết: ${record.itemsSummary}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )

                        Text(
                            text = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(record.payTime)),
                            fontSize = 11.sp,
                            color = Color.Gray,
                            textAlign = TextAlign.End,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

// FlowRow helper element for custom alignment
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FlowRow(
    modifier: Modifier = Modifier,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    content: @Composable () -> Unit
) {
    androidx.compose.foundation.layout.FlowRow(
        modifier = modifier,
        horizontalArrangement = horizontalArrangement,
        content = { content() }
    )
}

// 10. PRINTABLE RECEIPT BILL DIALOG
@Composable
fun PrintReceiptDialog(
    receipt: ReceiptData,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val dateStr = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(receipt.timestamp))

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp)
                .fillMaxHeight(0.92f)
                .border(1.dp, Color.Gray.copy(alpha = 0.3f), RoundedCornerShape(16.dp)),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFFAFAFA))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp)
            ) {
                // Receipt Thermal Paper
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .border(1.dp, Color.LightGray, RoundedCornerShape(8.dp)),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("NHÀ HÀNG & QUÁN CÀ PHÊ", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = Color.Black)
                        Text("123 Đường Lớn, Q.1, TP.HCM", fontSize = 11.sp, color = Color.DarkGray)
                        Text("Hotline: 0909.123.456", fontSize = 11.sp, color = Color.DarkGray)

                        Spacer(modifier = Modifier.height(6.dp))
                        Text("--------------------------------------------------", color = Color.Gray, fontSize = 11.sp)
                        Text("HÓA ĐƠN THANH TOÁN", fontWeight = FontWeight.Black, fontSize = 15.sp, color = Color.Black)
                        Text("Mã HD: #HD-${receipt.billCode}", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.Black)
                        Text("Ngày: $dateStr", fontSize = 11.sp, color = Color.DarkGray)
                        Text(receipt.orderType, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)

                        if (receipt.customerPhone.isNotEmpty()) {
                            Text("SĐT: ${receipt.customerPhone}", fontSize = 11.sp, color = Color.Black)
                        }
                        if (receipt.customerAddress.isNotEmpty()) {
                            Text("ĐC: ${receipt.customerAddress}", fontSize = 11.sp, color = Color.Black, textAlign = TextAlign.Center)
                        }

                        Text("--------------------------------------------------", color = Color.Gray, fontSize = 11.sp)

                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Tên món", fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.weight(1.5f))
                            Text("SL", fontWeight = FontWeight.Bold, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(0.4f))
                            Text("Đ.Giá", fontWeight = FontWeight.Bold, fontSize = 11.sp, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                            Text("T.Tiền", fontWeight = FontWeight.Bold, fontSize = 11.sp, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                        }

                        Text("....................................................................", color = Color.LightGray, fontSize = 11.sp)

                        receipt.items.forEach { item ->
                            val unitPrice = item.price + item.addOnsPrice
                            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Text(item.name, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.weight(1.5f))
                                    Text("${item.quantity}", fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(0.4f))
                                    Text(formatVnd(unitPrice), fontSize = 11.sp, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                                    Text(formatVnd(item.totalPrice), fontWeight = FontWeight.Bold, fontSize = 12.sp, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                                }
                                if (item.addOns.isNotEmpty()) {
                                    Text(" + Kèm: ${item.addOns}", fontSize = 10.sp, color = Color.DarkGray, modifier = Modifier.padding(start = 4.dp))
                                }
                                if (item.note.isNotEmpty()) {
                                    Text(" * Note: ${item.note}", fontSize = 10.sp, color = Color.Red, modifier = Modifier.padding(start = 4.dp))
                                }
                            }
                        }

                        Text("--------------------------------------------------", color = Color.Gray, fontSize = 11.sp)

                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Tạm tính:", fontSize = 12.sp)
                            Text(formatVnd(receipt.subTotal), fontSize = 12.sp)
                        }

                        if (receipt.discount > 0) {
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Giảm giá:", fontSize = 12.sp, color = Color.Red)
                                Text("-${formatVnd(receipt.discount)}", fontSize = 12.sp, color = Color.Red)
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFFF1F5F9), RoundedCornerShape(6.dp))
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("TỔNG TIỀN:", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                            Text(formatVnd(receipt.finalTotal), fontWeight = FontWeight.Black, fontSize = 16.sp, color = MaterialTheme.colorScheme.primary)
                        }

                        Text("--------------------------------------------------", color = Color.Gray, fontSize = 11.sp)

                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Cảm ơn Quý Khách & Hẹn Gặp Lại!", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.Black)
                        Text("Wifi: CaPhe_Free | Mật khẩu: 88888888", fontSize = 10.sp, color = Color.Gray)
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).height(46.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Đóng Bill", fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            Toast.makeText(context, "Đang gửi lệnh in hóa đơn tới máy in POS...", Toast.LENGTH_LONG).show()
                        },
                        modifier = Modifier.weight(1.2f).height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("In Hóa Đơn", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
