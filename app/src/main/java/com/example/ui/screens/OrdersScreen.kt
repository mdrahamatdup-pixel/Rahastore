package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AppScreen
import com.example.model.MainTab
import com.example.model.Order
import com.example.model.OrderStatus
import com.example.model.UiState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.StoreProductImage
import com.example.ui.components.formatUsd
import com.example.ui.theme.BrandOrange
import com.example.ui.theme.DealCrimson
import com.example.ui.theme.FlashAmber
import com.example.ui.theme.StripeIndigo
import com.example.ui.theme.TrustTeal
import com.example.viewmodel.StoreViewModel
import java.text.SimpleDateFormat
import java.util.Locale

fun statusColor(status: OrderStatus): Color = when (status) {
    OrderStatus.PENDING -> FlashAmber
    OrderStatus.CONFIRMED -> StripeIndigo
    OrderStatus.PACKED -> Color(0xFF0EA5E9)
    OrderStatus.SHIPPED -> BrandOrange
    OrderStatus.OUT_FOR_DELIVERY -> Color(0xFFF97316)
    OrderStatus.DELIVERED -> TrustTeal
    OrderStatus.CANCELLED -> DealCrimson
}

@Composable
fun OrdersScreen(
    viewModel: StoreViewModel,
    contentPadding: PaddingValues,
) {
    val ordersState by viewModel.ordersState.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val myOrders = remember(ordersState, viewModel.currentUserId, isAdmin) {
        when (val s = ordersState) {
            is UiState.Success -> s.data.filter { it.userId == viewModel.currentUserId || isAdmin }
            else -> emptyList()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(
                    top = contentPadding.calculateTopPadding() + 10.dp,
                    bottom = 12.dp,
                    start = 16.dp,
                    end = 16.dp
                )
            ) {
                Text(
                    text = "My Orders",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = if (isAdmin) "Showing your orders & store fulfillment feed" else "Track every parcel from checkout to doorstep",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        when (ordersState) {
            is UiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = BrandOrange)
                }
            }
            is UiState.Error -> {
                val msg = (ordersState as UiState.Error).message
                EmptyStateView(Icons.Filled.ReceiptLong, "Couldn't load orders", msg)
            }
            is UiState.Success -> {
                if (myOrders.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(bottom = contentPadding.calculateBottomPadding()),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyStateView(
                            icon = Icons.Filled.Inventory2,
                            title = "No orders yet",
                            subtitle = "Your placed orders and live delivery timeline will appear here.",
                            actionLabel = "Browse Deals",
                            onAction = { viewModel.selectTab(MainTab.HOME) }
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(
                            top = 12.dp,
                            start = 14.dp,
                            end = 14.dp,
                            bottom = contentPadding.calculateBottomPadding() + 24.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(myOrders, key = { it.id }) { order ->
                            OrderSummaryCard(
                                order = order,
                                onClick = { viewModel.navigateTo(AppScreen.OrderDetail(order.id)) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OrderSummaryCard(order: Order, onClick: () -> Unit) {
    val dateFmt = remember { SimpleDateFormat("MMM dd, yyyy • hh:mm a", Locale.US) }
    val status = order.parsedStatus
    val badgeColor = statusColor(status)

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("order_card_${order.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(order.orderNumber, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                    order.createdAt?.let {
                        Text(dateFmt.format(it.toDate()), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Surface(color = badgeColor.copy(alpha = 0.14f), shape = RoundedCornerShape(10.dp)) {
                    Text(
                        text = status.label,
                        color = badgeColor,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            val firstItem = order.items.firstOrNull()
            if (firstItem != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StoreProductImage(
                        imageKey = firstItem.imageKey,
                        imageUrl = firstItem.imageUrl,
                        contentDescription = firstItem.title,
                        modifier = Modifier.size(56.dp).clip(RoundedCornerShape(10.dp))
                    )
                    Column(Modifier.weight(1f)) {
                        Text(firstItem.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = if (order.items.size > 1) "+${order.items.size - 1} more item(s) • ${order.parsedPaymentMethod.label}"
                            else "${firstItem.variant} • Qty ${firstItem.quantity}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            HorizontalDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${order.itemCount} item(s) • ${order.parsedPaymentStatus.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formatUsd(order.totalAmount), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = BrandOrange)
            }
        }
    }
}

@Composable
fun OrderDetailScreen(
    orderId: String,
    viewModel: StoreViewModel,
) {
    BackHandler { viewModel.navigateBack() }
    val ordersState by viewModel.ordersState.collectAsStateWithLifecycle()
    val order = remember(ordersState, orderId) { viewModel.findOrder(orderId) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
            Row(
                modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { viewModel.navigateBack() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                }
                Text(order?.orderNumber ?: "Order Details", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
        }

        if (order == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                EmptyStateView(Icons.Filled.ReceiptLong, "Order not found", "Unable to locate this order right now.")
            }
            return
        }

        val status = order.parsedStatus
        val timelineSteps = listOf(
            OrderStatus.PENDING,
            OrderStatus.CONFIRMED,
            OrderStatus.PACKED,
            OrderStatus.SHIPPED,
            OrderStatus.OUT_FOR_DELIVERY,
            OrderStatus.DELIVERED
        )

        LazyColumn(
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Animated Tracking Timeline
            item(key = "timeline") {
                Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(if (status == OrderStatus.CANCELLED) Icons.Filled.Cancel else Icons.Filled.LocalShipping, null, tint = statusColor(status))
                            Text(
                                text = if (status == OrderStatus.CANCELLED) "Order Cancelled" else "Live Tracking • ${status.label}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (status != OrderStatus.CANCELLED) {
                            timelineSteps.forEachIndexed { idx, step ->
                                val reached = status.stepIndex >= idx
                                val dotColor by animateColorAsState(
                                    if (reached) TrustTeal else MaterialTheme.colorScheme.outline,
                                    label = "step_dot"
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Box(
                                            modifier = Modifier.size(24.dp).clip(CircleShape).background(dotColor),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (reached) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(14.dp))
                                        }
                                        if (idx < timelineSteps.lastIndex) {
                                            Box(
                                                modifier = Modifier
                                                    .width(2.dp)
                                                    .height(22.dp)
                                                    .background(if (status.stepIndex > idx) TrustTeal else MaterialTheme.colorScheme.outlineVariant)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = step.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (reached) FontWeight.Bold else FontWeight.Normal,
                                        color = if (reached) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Delivery Address
            item(key = "address") {
                Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Shipping To", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("${order.customerName}  •  ${order.phone}", style = MaterialTheme.typography.bodyMedium)
                        Text("${order.shippingAddress}, ${order.city}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            // Items
            items(order.items, key = { "${it.productId}_${it.variant}" }) { item ->
                Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StoreProductImage(item.imageKey, item.imageUrl, item.title, Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)))
                        Column(Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${item.variant} • Qty ${item.quantity}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(formatUsd(item.price * item.quantity), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = BrandOrange)
                    }
                }
            }

            // Payment Breakdown
            item(key = "payment_summary") {
                Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SummaryRow("Payment Method", order.parsedPaymentMethod.label)
                        SummaryRow("Payment Status", order.parsedPaymentStatus.label, if (order.parsedPaymentStatus.name.startsWith("PAID")) TrustTeal else BrandOrange)
                        if (order.paymentReference.isNotBlank()) {
                            SummaryRow("Reference", order.paymentReference.take(22))
                        }
                        HorizontalDivider(Modifier.padding(vertical = 4.dp))
                        SummaryRow("Subtotal", formatUsd(order.subtotal))
                        SummaryRow("Delivery Fee", if (order.deliveryFee == 0.0) "FREE" else formatUsd(order.deliveryFee))
                        if (order.discount > 0) SummaryRow("Discount", "-${formatUsd(order.discount)}", TrustTeal)
                        HorizontalDivider(Modifier.padding(vertical = 4.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Total Paid", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(formatUsd(order.totalAmount), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = BrandOrange)
                        }
                    }
                }
            }

            if (status == OrderStatus.PENDING && order.userId == viewModel.currentUserId) {
                item(key = "cancel_action") {
                    OutlinedButton(
                        onClick = { viewModel.cancelOrder(order.id) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = DealCrimson),
                        modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) {
                        Text("Cancel Order", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
