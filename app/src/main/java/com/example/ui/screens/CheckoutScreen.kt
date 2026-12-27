package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.CardPaymentDetails
import com.example.model.CartItem
import com.example.model.MainTab
import com.example.model.PaymentMethod
import com.example.model.StoreVouchers
import com.example.ui.components.StoreProductImage
import com.example.ui.components.formatUsd
import com.example.ui.theme.BrandOrange
import com.example.ui.theme.StripeIndigo
import com.example.ui.theme.StripeIndigoDark
import com.example.ui.theme.TrustTeal
import com.example.viewmodel.StoreViewModel

@Composable
fun CheckoutScreen(
    buyNowItem: CartItem?,
    viewModel: StoreViewModel,
) {
    BackHandler { viewModel.navigateBack() }

    val context = LocalContext.current
    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val cartItems by viewModel.cartItems.collectAsStateWithLifecycle()
    val appliedVoucher by viewModel.appliedVoucher.collectAsStateWithLifecycle()
    val checkoutState by viewModel.checkoutState.collectAsStateWithLifecycle()

    val checkoutItems = remember(buyNowItem, cartItems) {
        if (buyNowItem != null) listOf(buyNowItem) else cartItems.filter { it.selected }
    }
    val subtotal = remember(checkoutItems) { checkoutItems.sumOf { it.price * it.quantity } }
    val baseDelivery = if (subtotal >= 60.0 || subtotal == 0.0) 0.0 else 4.99
    val (discount, deliveryFee) = remember(appliedVoucher, subtotal, baseDelivery) {
        StoreVouchers.calculate(appliedVoucher, subtotal, baseDelivery)
    }
    val total = (subtotal - discount + deliveryFee).coerceAtLeast(0.0)

    var name by remember { mutableStateOf(viewModel.userDisplayName) }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf(PaymentMethod.STRIPE_CARD) }

    var cardHolder by remember { mutableStateOf(viewModel.userDisplayName) }
    var cardNumber by remember { mutableStateOf("") }
    var expiryMonth by remember { mutableStateOf("") }
    var expiryYear by remember { mutableStateOf("") }
    var cvc by remember { mutableStateOf("") }
    var postalCode by remember { mutableStateOf("") }

    LaunchedEffect(profile) {
        profile?.let {
            if (name.isBlank() && it.displayName.isNotBlank()) name = it.displayName
            if (phone.isBlank() && it.phone.isNotBlank()) phone = it.phone
            if (address.isBlank() && it.defaultAddress.isNotBlank()) address = it.defaultAddress
            if (city.isBlank() && it.defaultCity.isNotBlank()) city = it.defaultCity
        }
    }

    val isStripeLive = viewModel.stripeService.isLiveConfigured

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top App Bar
        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { viewModel.navigateBack() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                }
                Text(
                    text = "Secure Checkout",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Icon(Icons.Filled.Lock, "Encrypted checkout", tint = TrustTeal, modifier = Modifier.padding(end = 12.dp))
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Shipping Details
            item(key = "shipping") {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.LocalShipping, null, tint = BrandOrange)
                            Text("Delivery Address", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it; viewModel.clearCheckoutError() },
                            label = { Text("Recipient Full Name") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("checkout_name_input")
                        )
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it; viewModel.clearCheckoutError() },
                            label = { Text("Phone Number") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("checkout_phone_input")
                        )
                        OutlinedTextField(
                            value = address,
                            onValueChange = { address = it; viewModel.clearCheckoutError() },
                            label = { Text("House / Road / Area Address") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("checkout_address_input")
                        )
                        OutlinedTextField(
                            value = city,
                            onValueChange = { city = it; viewModel.clearCheckoutError() },
                            label = { Text("City") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("checkout_city_input")
                        )
                    }
                }
            }

            // Order Items Preview
            item(key = "items_header") {
                Text(
                    text = "Order Items (${checkoutItems.sumOf { it.quantity }})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
            items(checkoutItems, key = { "chk_${it.productId}_${it.variant}" }) { item ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StoreProductImage(
                            imageKey = item.imageKey,
                            imageUrl = item.imageUrl,
                            contentDescription = item.title,
                            modifier = Modifier.size(56.dp).clip(RoundedCornerShape(10.dp))
                        )
                        Column(Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${item.variant}  •  Qty ${item.quantity}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(formatUsd(item.price * item.quantity), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = BrandOrange)
                    }
                }
            }

            // Payment Method Selection
            item(key = "payment") {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Payment Method", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                        PaymentOptionRow(
                            title = "Credit / Debit Card (Stripe)",
                            subtitle = if (isStripeLive) "Secured by Stripe Live Checkout" else "Stripe Test / Sandbox Mode",
                            icon = Icons.Filled.CreditCard,
                            selected = paymentMethod == PaymentMethod.STRIPE_CARD,
                            accent = StripeIndigo,
                            onClick = { paymentMethod = PaymentMethod.STRIPE_CARD }
                        )

                        AnimatedVisibility(visible = paymentMethod == PaymentMethod.STRIPE_CARD) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                // Animated Stripe Virtual Card Preview
                                StripeCardPreview(
                                    holder = cardHolder.ifBlank { "CARD HOLDER" },
                                    number = cardNumber,
                                    expiry = if (expiryMonth.isNotBlank() || expiryYear.isNotBlank()) "$expiryMonth/$expiryYear" else "MM/YY",
                                    isTestMode = !isStripeLive
                                )

                                if (!isStripeLive) {
                                    Surface(
                                        color = Color(0xFFEEEBFF),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Icon(Icons.Filled.Info, null, tint = StripeIndigo, modifier = Modifier.size(18.dp))
                                            Text(
                                                text = "Sandbox Mode: Add STRIPE_PUBLISHABLE_KEY & STRIPE_BACKEND_URL in Secrets to charge live cards. Use any valid Luhn card (e.g. 4242424242424242) to test.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color(0xFF2B246E)
                                            )
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = cardHolder,
                                    onValueChange = { cardHolder = it },
                                    label = { Text("Name on Card") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = cardNumber,
                                    onValueChange = { input ->
                                        cardNumber = input.filter(Char::isDigit).take(19)
                                    },
                                    label = { Text("Card Number (e.g. 4242424242424242)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("stripe_card_number_input")
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = expiryMonth,
                                        onValueChange = { expiryMonth = it.filter(Char::isDigit).take(2) },
                                        label = { Text("MM") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = expiryYear,
                                        onValueChange = { expiryYear = it.filter(Char::isDigit).take(2) },
                                        label = { Text("YY") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = cvc,
                                        onValueChange = { cvc = it.filter(Char::isDigit).take(4) },
                                        label = { Text("CVC") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                OutlinedTextField(
                                    value = postalCode,
                                    onValueChange = { postalCode = it.take(12) },
                                    label = { Text("ZIP / Postal Code (optional)") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        PaymentOptionRow(
                            title = "Cash on Delivery",
                            subtitle = "Pay when your parcel arrives at your doorstep",
                            icon = Icons.Filled.Payments,
                            selected = paymentMethod == PaymentMethod.COD,
                            accent = TrustTeal,
                            onClick = { paymentMethod = PaymentMethod.COD }
                        )
                    }
                }
            }

            // Summary Card
            item(key = "summary") {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SummaryRow("Merchandise Subtotal", formatUsd(subtotal))
                        SummaryRow("Delivery Fee", if (deliveryFee == 0.0) "FREE" else formatUsd(deliveryFee), if (deliveryFee == 0.0) TrustTeal else MaterialTheme.colorScheme.onSurface)
                        if (discount > 0) SummaryRow("Voucher ($appliedVoucher)", "-${formatUsd(discount)}", TrustTeal)
                        HorizontalDivider(Modifier.padding(vertical = 4.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Total Payment", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(formatUsd(total), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = BrandOrange)
                        }
                    }
                }
            }

            if (checkoutState.errorMessage != null) {
                item(key = "error") {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = checkoutState.errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }

        // Place Order Footer
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 12.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Total", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(formatUsd(total), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = BrandOrange)
                }

                Button(
                    onClick = {
                        val card = if (paymentMethod == PaymentMethod.STRIPE_CARD) {
                            CardPaymentDetails(
                                cardHolder = cardHolder,
                                cardNumber = cardNumber,
                                expiryMonth = expiryMonth,
                                expiryYear = expiryYear,
                                cvc = cvc,
                                postalCode = postalCode
                            )
                        } else null
                        viewModel.placeOrder(
                            context = context,
                            customerName = name,
                            phone = phone,
                            address = address,
                            city = city,
                            paymentMethod = paymentMethod,
                            cardDetails = card,
                            checkoutItems = checkoutItems,
                            clearCartAfter = buyNowItem == null,
                            voucherCode = appliedVoucher,
                        )
                    },
                    enabled = !checkoutState.isProcessing && checkoutItems.isNotEmpty(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (paymentMethod == PaymentMethod.STRIPE_CARD) StripeIndigo else BrandOrange,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.height(52.dp).testTag("place_order_button")
                ) {
                    if (checkoutState.isProcessing) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Processing...")
                    } else {
                        Text(
                            text = if (paymentMethod == PaymentMethod.STRIPE_CARD) "Pay & Place Order" else "Place Order",
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PaymentOptionRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) accent else MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(icon, null, tint = accent)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(selectedColor = accent)
        )
    }
}

@Composable
private fun StripeCardPreview(
    holder: String,
    number: String,
    expiry: String,
    isTestMode: Boolean,
) {
    val grouped = number.padEnd(16, '•').chunked(4).joinToString("  ").take(26)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(150.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(StripeIndigo, StripeIndigoDark, Color(0xFF1E1B4B))))
            .padding(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().align(Alignment.TopStart),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("stripe", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
            if (isTestMode) {
                Surface(color = Color.White.copy(alpha = 0.2f), shape = RoundedCornerShape(6.dp)) {
                    Text("TEST MODE", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                }
            }
        }
        Text(
            text = grouped,
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            letterSpacing = 1.5.sp,
            modifier = Modifier.align(Alignment.CenterStart)
        )
        Row(
            modifier = Modifier.fillMaxWidth().align(Alignment.BottomStart),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(holder.uppercase().take(22), color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.labelMedium)
            Text(expiry, color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
fun OrderSuccessScreen(
    orderNumber: String,
    orderId: String,
    paymentLabel: String,
    viewModel: StoreViewModel,
) {
    BackHandler { viewModel.resetToOrders() }
    var animateIn by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { animateIn = true }
    val scale by animateFloatAsState(
        targetValue = if (animateIn) 1f else 0.3f,
        animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow),
        label = "success_bounce"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            color = MaterialTheme.colorScheme.tertiaryContainer,
            shape = CircleShape,
            modifier = Modifier.size(110.dp).scale(scale)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.CheckCircle, null, tint = TrustTeal, modifier = Modifier.size(64.dp))
            }
        }
        Spacer(Modifier.height(22.dp))
        Text(
            text = "Order Placed!",
            style = MaterialTheme.typography.displayLarge,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Order $orderNumber is confirmed.\nPayment: $paymentLabel",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "We sent an update notification and you can track every step live in My Orders.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(28.dp))
        Button(
            onClick = { viewModel.resetToOrders(orderId) },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth().height(52.dp)
        ) {
            Text("Track Order", fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = { viewModel.selectTab(MainTab.HOME) },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth().height(52.dp)
        ) {
            Text("Continue Shopping")
        }
    }
}
