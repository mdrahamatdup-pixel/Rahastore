package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AppScreen
import com.example.model.MainTab
import com.example.model.StoreVouchers
import com.example.ui.components.EmptyStateView
import com.example.ui.components.StoreProductImage
import com.example.ui.components.formatUsd
import com.example.ui.theme.BrandOrange
import com.example.ui.theme.TrustTeal
import com.example.viewmodel.StoreViewModel

@Composable
fun CartScreen(
    viewModel: StoreViewModel,
    contentPadding: PaddingValues,
) {
    val cartItems by viewModel.cartItems.collectAsStateWithLifecycle()
    val appliedVoucher by viewModel.appliedVoucher.collectAsStateWithLifecycle()
    var voucherInput by remember(appliedVoucher) { mutableStateOf(appliedVoucher) }

    val selectedItems = remember(cartItems) { cartItems.filter { it.selected } }
    val allSelected = cartItems.isNotEmpty() && cartItems.all { it.selected }
    val subtotal = remember(selectedItems) { selectedItems.sumOf { it.price * it.quantity } }
    val baseDelivery = if (subtotal == 0.0 || subtotal >= 60.0) 0.0 else 4.99
    val (discount, deliveryFee) = remember(appliedVoucher, subtotal, baseDelivery) {
        StoreVouchers.calculate(appliedVoucher, subtotal, baseDelivery)
    }
    val total = (subtotal - discount + deliveryFee).coerceAtLeast(0.0)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Header
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        top = contentPadding.calculateTopPadding() + 10.dp,
                        bottom = 12.dp,
                        start = 16.dp,
                        end = 16.dp
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "My Cart (${cartItems.sumOf { it.quantity }})",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold
                )
                if (cartItems.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = allSelected,
                            onCheckedChange = { viewModel.toggleSelectAllCart(it) },
                            colors = CheckboxDefaults.colors(checkedColor = BrandOrange)
                        )
                        Text("All", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        if (cartItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(bottom = contentPadding.calculateBottomPadding()),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateView(
                    icon = Icons.Filled.ShoppingCart,
                    title = "Your cart is empty",
                    subtitle = "Explore flash deals and add items to enjoy fast checkout.",
                    actionLabel = "Start Shopping",
                    onAction = { viewModel.selectTab(MainTab.HOME) }
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(cartItems, key = { it.id }) { item ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.fillMaxWidth().animateContentSize()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Checkbox(
                                checked = item.selected,
                                onCheckedChange = { checked ->
                                    viewModel.updateCartItem(item, item.quantity, checked)
                                },
                                colors = CheckboxDefaults.colors(checkedColor = BrandOrange)
                            )

                            StoreProductImage(
                                imageKey = item.imageKey,
                                imageUrl = item.imageUrl,
                                contentDescription = item.title,
                                modifier = Modifier
                                    .size(82.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { viewModel.navigateTo(AppScreen.ProductDetail(item.productId)) }
                            )

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = item.variant,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = formatUsd(item.price),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = BrandOrange
                                    )
                                    if (item.originalPrice > item.price) {
                                        Text(
                                            text = formatUsd(item.originalPrice),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textDecoration = TextDecoration.LineThrough
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = {
                                                if (item.quantity > 1) {
                                                    viewModel.updateCartItem(item, item.quantity - 1, item.selected)
                                                }
                                            },
                                            enabled = item.quantity > 1
                                        ) {
                                            Icon(Icons.Filled.Remove, "Decrease", modifier = Modifier.size(18.dp))
                                        }
                                        Text(
                                            text = "${item.quantity}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        IconButton(
                                            onClick = {
                                                viewModel.updateCartItem(item, item.quantity + 1, item.selected)
                                            }
                                        ) {
                                            Icon(Icons.Filled.Add, "Increase", modifier = Modifier.size(18.dp))
                                        }
                                    }

                                    IconButton(
                                        onClick = { viewModel.removeCartItem(item) },
                                        modifier = Modifier.testTag("cart_delete_${item.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.DeleteOutline,
                                            contentDescription = "Remove item",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Voucher Card
                item(key = "voucher_card") {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Filled.LocalOffer, null, tint = BrandOrange, modifier = Modifier.size(18.dp))
                                Text("Rahastore Voucher", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = voucherInput,
                                    onValueChange = { voucherInput = it.uppercase() },
                                    placeholder = { Text("RAHA10 / MEGA15 / FREESHIP") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = { viewModel.applyVoucher(voucherInput) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.height(52.dp)
                                ) {
                                    Text("Apply")
                                }
                            }
                            if (appliedVoucher.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Applied: $appliedVoucher", color = TrustTeal, style = MaterialTheme.typography.labelMedium)
                                    TextButton(onClick = {
                                        voucherInput = ""
                                        viewModel.applyVoucher("")
                                    }) { Text("Remove") }
                                }
                            }
                        }
                    }
                }
            }

            // Sticky Checkout Summary
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = contentPadding.calculateBottomPadding())
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SummaryRow("Subtotal (${selectedItems.sumOf { it.quantity }} items)", formatUsd(subtotal))
                    SummaryRow(
                        "Delivery",
                        if (deliveryFee == 0.0) "FREE" else formatUsd(deliveryFee),
                        valueColor = if (deliveryFee == 0.0) TrustTeal else MaterialTheme.colorScheme.onSurface
                    )
                    if (discount > 0) {
                        SummaryRow("Voucher Discount", "-${formatUsd(discount)}", valueColor = TrustTeal)
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Total", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            AnimatedContent(targetState = total, label = "cart_total") { amount ->
                                Text(
                                    text = formatUsd(amount),
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = BrandOrange
                                )
                            }
                        }

                        Button(
                            onClick = { viewModel.navigateTo(AppScreen.Checkout(buyNowItem = null)) },
                            enabled = selectedItems.isNotEmpty(),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BrandOrange, contentColor = Color.White),
                            modifier = Modifier
                                .height(52.dp)
                                .testTag("cart_checkout_button")
                        ) {
                            Text(
                                text = "Check Out (${selectedItems.size})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SummaryRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = valueColor)
    }
}
