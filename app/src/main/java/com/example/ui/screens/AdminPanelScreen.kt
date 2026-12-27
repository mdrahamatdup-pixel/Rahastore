package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.Order
import com.example.model.OrderStatus
import com.example.model.Product
import com.example.model.StoreCategories
import com.example.model.UiState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.StoreProductImage
import com.example.ui.components.formatUsd
import com.example.ui.theme.BrandOrange
import com.example.ui.theme.DealCrimson
import com.example.ui.theme.FlashAmber
import com.example.ui.theme.TrustTeal
import com.example.viewmodel.StoreViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPanelScreen(viewModel: StoreViewModel) {
    BackHandler { viewModel.navigateBack() }
    val context = LocalContext.current
    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val ordersState by viewModel.ordersState.collectAsStateWithLifecycle()
    val usingFallback by viewModel.usingFallbackCatalog.collectAsStateWithLifecycle()

    val products = remember(productsState) {
        if (productsState is UiState.Success) (productsState as UiState.Success<List<Product>>).data else emptyList()
    }
    val orders = remember(ordersState) {
        if (ordersState is UiState.Success) (ordersState as UiState.Success<List<Order>>).data else emptyList()
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var showEditorSheet by remember { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<Product?>(null) }
    var orderFilterStatus by remember { mutableStateOf<OrderStatus?>(null) }

    val totalRevenue = remember(orders) {
        orders.filter { it.parsedStatus != OrderStatus.CANCELLED }.sumOf { it.totalAmount }
    }
    val pendingOrdersCount = remember(orders) {
        orders.count { it.parsedStatus == OrderStatus.PENDING || it.parsedStatus == OrderStatus.CONFIRMED }
    }

    Scaffold(
        topBar = {
            Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 3.dp) {
                Column(Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { viewModel.navigateBack() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                        }
                        Text(
                            text = "Admin Console",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { viewModel.seedCatalogAdmin() }) {
                            Icon(Icons.Filled.AutoAwesome, null, modifier = Modifier.size(16.dp), tint = BrandOrange)
                            Spacer(Modifier.width(4.dp))
                            Text("Seed 12", color = BrandOrange, fontWeight = FontWeight.Bold)
                        }
                    }

                    // KPI Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        KpiTile("Revenue", formatUsd(totalRevenue), TrustTeal, Modifier.weight(1f))
                        KpiTile("Orders", "${orders.size}", BrandOrange, Modifier.weight(1f))
                        KpiTile("Pending", "$pendingOrdersCount", FlashAmber, Modifier.weight(1f))
                        KpiTile("Catalog", "${products.size}", MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                    }

                    TabRow(selectedTabIndex = selectedTab) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            text = { Text("Products (${products.size})") },
                            modifier = Modifier.testTag("admin_products_tab")
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            text = { Text("Orders (${orders.size})") },
                            modifier = Modifier.testTag("admin_orders_tab")
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (selectedTab == 0) {
                FloatingActionButton(
                    onClick = {
                        editingProduct = Product(
                            id = "",
                            title = "",
                            description = "",
                            category = "Electronics",
                            brand = "Rahastore",
                            price = 29.99,
                            originalPrice = 49.99,
                            stock = 25,
                            imageKey = "earbuds",
                            active = true,
                            flashSale = false,
                            freeDelivery = true,
                            mallVerified = true,
                            variants = listOf("Standard")
                        )
                        showEditorSheet = true
                    },
                    containerColor = BrandOrange,
                    contentColor = Color.White,
                    modifier = Modifier.navigationBarsPadding().testTag("admin_add_product_fab")
                ) {
                    Icon(Icons.Filled.Add, "Add product")
                }
            }
        }
    ) { innerPadding ->
        if (selectedTab == 0) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentPadding = PaddingValues(
                    top = innerPadding.calculateTopPadding() + 12.dp,
                    bottom = innerPadding.calculateBottomPadding() + 92.dp,
                    start = 14.dp,
                    end = 14.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (usingFallback) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Starter catalog preview active. Tap Seed 12 to publish live to Firestore.",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { viewModel.seedCatalogAdmin() }) {
                                    Text("Seed Now", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
                items(products, key = { it.id }) { product ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StoreProductImage(
                                imageKey = product.imageKey,
                                imageUrl = product.imageUrl,
                                contentDescription = product.title,
                                modifier = Modifier.size(64.dp).clip(RoundedCornerShape(12.dp))
                            )
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(product.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = "${formatUsd(product.price)} • Stock ${product.stock} • ${product.category}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (product.flashSale) {
                                        Surface(color = FlashAmber.copy(alpha = 0.25f), shape = RoundedCornerShape(6.dp)) {
                                            Row(Modifier.padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Filled.Bolt, null, modifier = Modifier.size(11.dp), tint = BrandOrange)
                                                Text("Flash", style = MaterialTheme.typography.labelSmall, color = BrandOrange)
                                            }
                                        }
                                    }
                                    if (!product.active) {
                                        Surface(color = DealCrimson.copy(alpha = 0.14f), shape = RoundedCornerShape(6.dp)) {
                                            Text("Hidden", style = MaterialTheme.typography.labelSmall, color = DealCrimson, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                        }
                                    }
                                }
                            }
                            IconButton(onClick = {
                                editingProduct = product
                                showEditorSheet = true
                            }) {
                                Icon(Icons.Filled.Edit, "Edit product", tint = BrandOrange)
                            }
                            IconButton(onClick = { deleteCandidate = product }) {
                                Icon(Icons.Filled.Delete, "Delete product", tint = DealCrimson)
                            }
                        }
                    }
                }
            }
        } else {
            val filteredOrders = remember(orders, orderFilterStatus) {
                if (orderFilterStatus == null) orders else orders.filter { it.parsedStatus == orderFilterStatus }
            }
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentPadding = PaddingValues(
                    top = innerPadding.calculateTopPadding() + 10.dp,
                    bottom = innerPadding.calculateBottomPadding() + 28.dp,
                    start = 14.dp,
                    end = 14.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = orderFilterStatus == null,
                                onClick = { orderFilterStatus = null },
                                label = { Text("All") }
                            )
                        }
                        items(OrderStatus.entries) { status ->
                            FilterChip(
                                selected = orderFilterStatus == status,
                                onClick = { orderFilterStatus = status },
                                label = { Text(status.label) }
                            )
                        }
                    }
                }

                if (filteredOrders.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.Filled.Inventory2,
                            title = "No matching orders",
                            subtitle = "New customer orders will appear here in real time."
                        )
                    }
                } else {
                    items(filteredOrders, key = { it.id }) { order ->
                        AdminOrderCard(
                            order = order,
                            onUpdateStatus = { newStatus ->
                                viewModel.updateOrderStatusAdmin(context, order, newStatus)
                            }
                        )
                    }
                }
            }
        }
    }

    if (showEditorSheet && editingProduct != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showEditorSheet = false },
            sheetState = sheetState
        ) {
            ProductEditorContent(
                initial = editingProduct!!,
                onSave = { updated ->
                    viewModel.saveProductAdmin(updated) {
                        showEditorSheet = false
                    }
                },
                onCancel = { showEditorSheet = false }
            )
        }
    }

    deleteCandidate?.let { product ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Delete Product?") },
            text = { Text("Remove \"${product.title}\" from Rahastore?") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteProductAdmin(product.id)
                        deleteCandidate = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DealCrimson)
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteCandidate = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun KpiTile(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.background,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = color, maxLines = 1)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun AdminOrderCard(
    order: Order,
    onUpdateStatus: (OrderStatus) -> Unit,
) {
    val currentStatus = order.parsedStatus
    val nextStatus = currentStatus.nextStatus()
    var showMenu by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(order.orderNumber, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                    Text("${order.customerName} • ${order.city}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(formatUsd(order.totalAmount), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = BrandOrange)
            }
            Text(
                text = "${order.itemCount} item(s) • ${order.parsedPaymentMethod.label} (${order.parsedPaymentStatus.label})",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    OutlinedButton(onClick = { showMenu = true }, shape = RoundedCornerShape(10.dp)) {
                        Text(currentStatus.label, color = statusColor(currentStatus), fontWeight = FontWeight.Bold)
                    }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        OrderStatus.entries.forEach { st ->
                            DropdownMenuItem(
                                text = { Text(st.label) },
                                onClick = {
                                    showMenu = false
                                    onUpdateStatus(st)
                                }
                            )
                        }
                    }
                }
                if (nextStatus != null) {
                    Button(
                        onClick = { onUpdateStatus(nextStatus) },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = TrustTeal),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.LocalShipping, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Mark ${nextStatus.label}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProductEditorContent(
    initial: Product,
    onSave: (Product) -> Unit,
    onCancel: () -> Unit,
) {
    var title by remember { mutableStateOf(initial.title) }
    var brand by remember { mutableStateOf(initial.brand) }
    var description by remember { mutableStateOf(initial.description) }
    var category by remember { mutableStateOf(initial.category) }
    var priceText by remember { mutableStateOf(initial.price.toString()) }
    var origPriceText by remember { mutableStateOf(initial.originalPrice.toString()) }
    var stockText by remember { mutableStateOf(initial.stock.toString()) }
    var imageKey by remember { mutableStateOf(initial.imageKey) }
    var imageUrl by remember { mutableStateOf(initial.imageUrl) }
    var variantsText by remember { mutableStateOf(initial.variants.joinToString(", ")) }
    var flashSale by remember { mutableStateOf(initial.flashSale) }
    var freeDelivery by remember { mutableStateOf(initial.freeDelivery) }
    var active by remember { mutableStateOf(initial.active) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = if (initial.id.isBlank()) "Add New Product" else "Edit Product",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold
        )
        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Product Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = brand, onValueChange = { brand = it }, label = { Text("Brand") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, minLines = 2, modifier = Modifier.fillMaxWidth())

        Text("Category", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StoreCategories.editable.forEach { cat ->
                FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = priceText,
                onValueChange = { priceText = it },
                label = { Text("Price ($)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = origPriceText,
                onValueChange = { origPriceText = it },
                label = { Text("Original ($)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = stockText,
                onValueChange = { stockText = it.filter(Char::isDigit) },
                label = { Text("Stock") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(0.9f)
            )
        }

        Text("Choose Studio Image", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(StoreCategories.imageKeys) { (key, label) ->
                val selected = imageKey == key
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.clickable { imageKey = key }
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(6.dp)) {
                        StoreProductImage(key, "", label, Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)))
                        Text(label.substringBefore(" "), style = MaterialTheme.typography.labelSmall, color = if (selected) BrandOrange else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }

        OutlinedTextField(value = imageUrl, onValueChange = { imageUrl = it }, label = { Text("Optional HTTPS Image URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = variantsText, onValueChange = { variantsText = it }, label = { Text("Variants (comma separated)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Flash Sale")
            Switch(checked = flashSale, onCheckedChange = { flashSale = it })
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Free Delivery")
            Switch(checked = freeDelivery, onCheckedChange = { freeDelivery = it })
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Active in Store")
            Switch(checked = active, onCheckedChange = { active = it })
        }

        if (errorMsg != null) {
            Text(errorMsg.orEmpty(), color = DealCrimson, style = MaterialTheme.typography.bodySmall)
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f).height(50.dp)) {
                Text("Cancel")
            }
            Button(
                onClick = {
                    val price = priceText.toDoubleOrNull()
                    val orig = origPriceText.toDoubleOrNull() ?: price
                    val stock = stockText.toLongOrNull() ?: 0L
                    when {
                        title.trim().length < 2 -> errorMsg = "Enter a product title (min 2 chars)."
                        description.trim().length < 2 -> errorMsg = "Enter a short description."
                        price == null || price <= 0.0 -> errorMsg = "Enter a valid price."
                        else -> onSave(
                            initial.copy(
                                title = title.trim(),
                                brand = brand.trim().ifBlank { "Rahastore" },
                                description = description.trim(),
                                category = category,
                                price = price,
                                originalPrice = maxOf(orig ?: price, price),
                                stock = stock,
                                imageKey = imageKey,
                                imageUrl = imageUrl.trim(),
                                variants = variantsText.split(",").map { it.trim() }.filter { it.isNotBlank() }.ifEmpty { listOf("Standard") },
                                flashSale = flashSale,
                                freeDelivery = freeDelivery,
                                active = active,
                            )
                        )
                    }
                },
                modifier = Modifier.weight(1f).height(50.dp)
            ) {
                Text("Save Product", fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}
