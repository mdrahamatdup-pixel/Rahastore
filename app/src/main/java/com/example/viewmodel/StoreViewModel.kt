package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CardPaymentDetails
import com.example.data.OrderNotificationHelper
import com.example.data.StoreRepository
import com.example.data.StripePaymentResult
import com.example.data.StripePaymentService
import com.example.model.AppNotification
import com.example.model.AppScreen
import com.example.model.CartItem
import com.example.model.CatalogSeedData
import com.example.model.MainTab
import com.example.model.Order
import com.example.model.OrderStatus
import com.example.model.PaymentMethod
import com.example.model.PaymentStatus
import com.example.model.Product
import com.example.model.Review
import com.example.model.SortOption
import com.example.model.StoreVouchers
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.WishlistItem
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class StoreFilterState(
    val searchQuery: String = "",
    val selectedCategory: String = "All",
    val sortOption: SortOption = SortOption.FEATURED,
    val flashSaleOnly: Boolean = false,
    val freeDeliveryOnly: Boolean = false,
    val mallOnly: Boolean = false,
    val maxPrice: Double = 600.0,
)

data class CheckoutUiState(
    val isProcessing: Boolean = false,
    val errorMessage: String? = null,
)

class StoreViewModel(
    private val repository: StoreRepository,
    val currentUserId: String,
    val userDisplayName: String,
    val userEmail: String,
    val userPhotoUrl: String,
    val stripeService: StripePaymentService = StripePaymentService(),
) : ViewModel() {

    private val _isAdmin = MutableStateFlow(repository.isAdminUser())
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _backStack = MutableStateFlow<List<AppScreen>>(listOf(AppScreen.Tabs(MainTab.HOME)))
    val backStack: StateFlow<List<AppScreen>> = _backStack.asStateFlow()

    private val _filter = MutableStateFlow(StoreFilterState())
    val filter: StateFlow<StoreFilterState> = _filter.asStateFlow()

    private val _appliedVoucher = MutableStateFlow("")
    val appliedVoucher: StateFlow<String> = _appliedVoucher.asStateFlow()

    private val _recentSearches = MutableStateFlow(listOf("Earbuds", "Smartwatch", "Sneakers", "Serum", "Kettle"))
    val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()

    private val _checkoutState = MutableStateFlow(CheckoutUiState())
    val checkoutState: StateFlow<CheckoutUiState> = _checkoutState.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private val _notificationEvents = MutableSharedFlow<Pair<String, String>>(extraBufferCapacity = 8)
    val notificationEvents: SharedFlow<Pair<String, String>> = _notificationEvents.asSharedFlow()

    private val _productsState = MutableStateFlow<UiState<List<Product>>>(UiState.Loading)
    val productsState: StateFlow<UiState<List<Product>>> = _productsState.asStateFlow()

    private val _usingFallbackCatalog = MutableStateFlow(false)
    val usingFallbackCatalog: StateFlow<Boolean> = _usingFallbackCatalog.asStateFlow()

    private val _ordersState = MutableStateFlow<UiState<List<Order>>>(UiState.Loading)
    val ordersState: StateFlow<UiState<List<Order>>> = _ordersState.asStateFlow()

    private val _activeReviews = MutableStateFlow<List<Review>>(emptyList())
    val activeReviews: StateFlow<List<Review>> = _activeReviews.asStateFlow()

    private var productsJob: Job? = null
    private var ordersJob: Job? = null
    private var reviewsJob: Job? = null
    private val knownOrderStatuses = mutableMapOf<String, String>()
    private var initialOrdersLoaded = false
    private var autoSeedAttempted = false

    val userProfile: StateFlow<UserProfile?> = repository.observeUserProfile(currentUserId)
        .catch { error ->
            if (shouldRethrowCancellation(error)) throw error
            Log.w(TAG, "Profile stream error", rootError(error))
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val cartItems: StateFlow<List<CartItem>> = repository.observeCart(currentUserId)
        .catch { error ->
            if (shouldRethrowCancellation(error)) throw error
            Log.w(TAG, "Cart stream error", rootError(error))
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val wishlistItems: StateFlow<List<WishlistItem>> = repository.observeWishlist(currentUserId)
        .catch { error ->
            if (shouldRethrowCancellation(error)) throw error
            Log.w(TAG, "Wishlist stream error", rootError(error))
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val notifications: StateFlow<List<AppNotification>> = repository.observeNotifications(currentUserId)
        .catch { error ->
            if (shouldRethrowCancellation(error)) throw error
            Log.w(TAG, "Notifications stream error", rootError(error))
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val unreadNotificationCount: StateFlow<Int> = notifications
        .map { list -> list.count { !it.read } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0)

    val cartBadgeCount: StateFlow<Int> = cartItems
        .map { list -> list.sumOf { it.quantity }.toInt() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0)

    val filteredProducts: StateFlow<List<Product>> = combine(productsState, filter) { state, f ->
        val source = when (state) {
            is UiState.Success -> state.data.filter { it.active }
            else -> emptyList()
        }
        val query = f.searchQuery.trim().lowercase()
        source.filter { product ->
            val matchesQuery = query.isEmpty() ||
                product.title.lowercase().contains(query) ||
                product.brand.lowercase().contains(query) ||
                product.category.lowercase().contains(query) ||
                product.description.lowercase().contains(query)
            val matchesCat = f.selectedCategory == "All" ||
                product.category.equals(f.selectedCategory, ignoreCase = true)
            val matchesFlash = !f.flashSaleOnly || product.flashSale
            val matchesFree = !f.freeDeliveryOnly || product.freeDelivery
            val matchesMall = !f.mallOnly || product.mallVerified
            val matchesPrice = product.price <= f.maxPrice
            matchesQuery && matchesCat && matchesFlash && matchesFree && matchesMall && matchesPrice
        }.let { list ->
            when (f.sortOption) {
                SortOption.FEATURED -> list.sortedWith(
                    compareByDescending<Product> { it.flashSale }.thenByDescending { it.rating }
                )
                SortOption.PRICE_LOW -> list.sortedBy { it.price }
                SortOption.PRICE_HIGH -> list.sortedByDescending { it.price }
                SortOption.TOP_RATED -> list.sortedByDescending { it.rating }
                SortOption.BEST_SELLING -> list.sortedByDescending { it.soldCount }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    init {
        viewModelScope.launch {
            // Ensure profile exists for the signed-in shopper
            repository.upsertUserProfile(
                displayName = userDisplayName.ifBlank { "Rahastore Shopper" },
                email = userEmail,
                phone = "",
                defaultAddress = "",
                defaultCity = "",
                photoUrl = userPhotoUrl,
            )
            val admin = repository.checkAdminAccess()
            _isAdmin.value = admin
            startProductStream(admin)
            startOrderStream(admin)
        }
    }

    private fun startProductStream(isAdmin: Boolean) {
        productsJob?.cancel()
        productsJob = viewModelScope.launch {
            repository.observeProducts(isAdmin)
                .catch { error ->
                    if (shouldRethrowCancellation(error)) throw error
                    Log.w(TAG, "Product stream failed, falling back to starter catalog", rootError(error))
                    _usingFallbackCatalog.value = true
                    _productsState.value = UiState.Success(CatalogSeedData.initialProducts)
                }
                .collect { products ->
                    if (products.isEmpty()) {
                        if (isAdmin && !autoSeedAttempted) {
                            autoSeedAttempted = true
                            repository.seedStarterCatalog()
                        }
                        _usingFallbackCatalog.value = true
                        _productsState.value = UiState.Success(CatalogSeedData.initialProducts)
                    } else {
                        _usingFallbackCatalog.value = false
                        _productsState.value = UiState.Success(products)
                    }
                }
        }
    }

    private fun startOrderStream(isAdmin: Boolean) {
        ordersJob?.cancel()
        ordersJob = viewModelScope.launch {
            repository.observeOrders(currentUserId, isAdmin)
                .map<List<Order>, UiState<List<Order>>> { UiState.Success(it) }
                .catch { error ->
                    if (shouldRethrowCancellation(error)) throw error
                    val root = rootError(error)
                    Log.w(TAG, "Order stream failed", root)
                    emit(UiState.Error(root.message ?: "Unable to load orders."))
                }
                .collect { state ->
                    if (state is UiState.Success) {
                        val orders = state.data
                        if (initialOrdersLoaded) {
                            orders.forEach { order ->
                                val prevStatus = knownOrderStatuses[order.id]
                                if (order.userId == currentUserId && prevStatus != null && prevStatus != order.status) {
                                    _notificationEvents.tryEmit(
                                        "Order ${order.parsedStatus.label}" to
                                            "Order ${order.orderNumber} is now ${order.parsedStatus.label}."
                                    )
                                }
                            }
                        }
                        orders.forEach { knownOrderStatuses[it.id] = it.status }
                        initialOrdersLoaded = true
                    }
                    _ordersState.value = state
                }
        }
    }

    // --- Navigation ---

    fun selectTab(tab: MainTab) {
        _backStack.value = listOf(AppScreen.Tabs(tab))
    }

    fun navigateTo(screen: AppScreen) {
        val current = _backStack.value
        if (current.lastOrNull() == screen) return
        _backStack.value = current + screen
        if (screen is AppScreen.ProductDetail) {
            observeProductReviews(screen.productId)
        }
    }

    fun navigateBack(): Boolean {
        val current = _backStack.value
        return if (current.size > 1) {
            _backStack.value = current.dropLast(1)
            true
        } else {
            val top = current.firstOrNull()
            if (top is AppScreen.Tabs && top.tab != MainTab.HOME) {
                _backStack.value = listOf(AppScreen.Tabs(MainTab.HOME))
                true
            } else false
        }
    }

    fun resetToOrders(orderId: String? = null) {
        _backStack.value = buildList {
            add(AppScreen.Tabs(MainTab.ORDERS))
            if (!orderId.isNullOrBlank()) add(AppScreen.OrderDetail(orderId))
        }
    }

    private fun observeProductReviews(productId: String) {
        reviewsJob?.cancel()
        _activeReviews.value = emptyList()
        if (_usingFallbackCatalog.value) return
        reviewsJob = viewModelScope.launch {
            repository.observeReviews(productId)
                .catch { error ->
                    if (shouldRethrowCancellation(error)) throw error
                    Log.w(TAG, "Reviews stream error", rootError(error))
                    emit(emptyList())
                }
                .collect { _activeReviews.value = it }
        }
    }

    // --- Filter & Search ---

    fun updateSearchQuery(query: String) {
        _filter.value = _filter.value.copy(searchQuery = query)
    }

    fun submitSearch(query: String) {
        val trimmed = query.trim()
        _filter.value = _filter.value.copy(searchQuery = trimmed)
        if (trimmed.isNotEmpty()) {
            _recentSearches.value = (listOf(trimmed) + _recentSearches.value.filterNot {
                it.equals(trimmed, ignoreCase = true)
            }).take(6)
        }
    }

    fun selectCategory(category: String) {
        _filter.value = _filter.value.copy(selectedCategory = category)
    }

    fun updateFilter(transform: (StoreFilterState) -> StoreFilterState) {
        _filter.value = transform(_filter.value)
    }

    fun resetFilters() {
        _filter.value = StoreFilterState(searchQuery = _filter.value.searchQuery)
    }

    fun applyVoucher(code: String) {
        val trimmed = code.trim().uppercase()
        if (trimmed.isEmpty()) {
            _appliedVoucher.value = ""
            return
        }
        val exists = StoreVouchers.available.any { it.code == trimmed }
        if (exists) {
            _appliedVoucher.value = trimmed
            _snackbarEvents.tryEmit("Voucher $trimmed applied!")
        } else {
            _snackbarEvents.tryEmit("Invalid code. Try RAHA10, MEGA15, or FREESHIP")
        }
    }

    // --- Cart & Wishlist Actions ---

    fun addToCart(product: Product, variant: String, quantity: Long = 1L) {
        viewModelScope.launch {
            repository.addToCart(product, variant, quantity)
                .onSuccess { _snackbarEvents.tryEmit("Added to cart • ${product.title.take(28)}") }
                .onFailure { _snackbarEvents.tryEmit(it.localizedMessage ?: "Couldn't add to cart") }
        }
    }

    fun updateCartItem(item: CartItem, quantity: Long, selected: Boolean) {
        viewModelScope.launch {
            repository.updateCartItem(item.id, quantity, selected)
                .onFailure { _snackbarEvents.tryEmit("Couldn't update cart item") }
        }
    }

    fun removeCartItem(item: CartItem) {
        viewModelScope.launch {
            repository.removeCartItem(item.id)
                .onSuccess { _snackbarEvents.tryEmit("Removed from cart") }
                .onFailure { _snackbarEvents.tryEmit("Couldn't remove item") }
        }
    }

    fun toggleSelectAllCart(selectAll: Boolean) {
        viewModelScope.launch {
            repository.setAllCartSelection(cartItems.value, selectAll)
        }
    }

    fun toggleWishlist(product: Product) {
        val isSaved = wishlistItems.value.any { it.productId == product.id }
        viewModelScope.launch {
            repository.toggleWishlist(product, isSaved)
                .onSuccess { saved ->
                    _snackbarEvents.tryEmit(if (saved) "Saved to wishlist" else "Removed from wishlist")
                }
                .onFailure { _snackbarEvents.tryEmit("Couldn't update wishlist") }
        }
    }

    fun submitReview(productId: String, rating: Int, comment: String, variant: String) {
        if (comment.trim().length < 2) {
            _snackbarEvents.tryEmit("Please write a short review")
            return
        }
        viewModelScope.launch {
            repository.submitReview(productId, rating, comment, variant)
                .onSuccess { _snackbarEvents.tryEmit("Thanks! Review posted.") }
                .onFailure {
                    _snackbarEvents.tryEmit(
                        if (_usingFallbackCatalog.value) "Ask admin to seed products first to post live reviews."
                        else (it.localizedMessage ?: "Could not post review")
                    )
                }
        }
    }

    // --- Checkout & Stripe Payment ---

    fun placeOrder(
        context: Context,
        customerName: String,
        phone: String,
        address: String,
        city: String,
        paymentMethod: PaymentMethod,
        cardDetails: CardPaymentDetails?,
        checkoutItems: List<CartItem>,
        clearCartAfter: Boolean,
        voucherCode: String,
    ) {
        if (checkoutItems.isEmpty()) {
            _checkoutState.value = CheckoutUiState(errorMessage = "No items selected for checkout.")
            return
        }
        if (customerName.trim().length < 2) {
            _checkoutState.value = CheckoutUiState(errorMessage = "Enter recipient full name.")
            return
        }
        if (phone.trim().length < 6) {
            _checkoutState.value = CheckoutUiState(errorMessage = "Enter a valid phone number.")
            return
        }
        if (address.trim().length < 5 || city.trim().length < 2) {
            _checkoutState.value = CheckoutUiState(errorMessage = "Enter complete delivery address and city.")
            return
        }

        _checkoutState.value = CheckoutUiState(isProcessing = true, errorMessage = null)

        val subtotal = checkoutItems.sumOf { it.price * it.quantity }
        val baseDelivery = if (subtotal >= 60.0) 0.0 else 4.99
        val (discount, deliveryFee) = StoreVouchers.calculate(voucherCode, subtotal, baseDelivery)
        val totalAmount = (subtotal - discount + deliveryFee).coerceAtLeast(0.0)

        viewModelScope.launch {
            // Save shipping info into user profile for next checkout
            repository.upsertUserProfile(
                displayName = customerName,
                email = userEmail,
                phone = phone,
                defaultAddress = address,
                defaultCity = city,
                photoUrl = userPhotoUrl,
            )

            val tempOrderRef = "RH-${(100000..999999).random()}"
            val (paymentStatus, paymentReference) = when (paymentMethod) {
                PaymentMethod.COD -> PaymentStatus.COD_PENDING to "COD_$tempOrderRef"
                PaymentMethod.STRIPE_CARD -> {
                    val card = cardDetails ?: run {
                        _checkoutState.value = CheckoutUiState(errorMessage = "Enter card details for Stripe payment.")
                        return@launch
                    }
                    when (val result = stripeService.processPayment(
                        amountUsd = totalAmount,
                        customerEmail = userEmail,
                        orderNumber = tempOrderRef,
                        card = card,
                    )) {
                        is StripePaymentResult.Failure -> {
                            _checkoutState.value = CheckoutUiState(errorMessage = result.message)
                            return@launch
                        }
                        is StripePaymentResult.Success -> {
                            val status = if (result.isTestMode) PaymentStatus.PAID_TEST else PaymentStatus.PAID
                            status to result.reference
                        }
                    }
                }
            }

            val clearIds = if (clearCartAfter) checkoutItems.map { it.id } else emptyList()
            repository.placeOrder(
                customerName = customerName,
                phone = phone,
                shippingAddress = address,
                city = city,
                paymentMethod = paymentMethod,
                paymentStatus = paymentStatus,
                paymentReference = paymentReference,
                subtotal = subtotal,
                deliveryFee = deliveryFee,
                discount = discount,
                totalAmount = totalAmount,
                voucherCode = if (discount > 0 || (voucherCode.equals("FREESHIP", true) && baseDelivery > 0)) voucherCode else "",
                items = checkoutItems,
                clearCartIds = clearIds,
            ).onSuccess { (orderId, orderNumber) ->
                _checkoutState.value = CheckoutUiState(isProcessing = false)
                _appliedVoucher.value = ""
                val title = "Order Confirmed • $orderNumber"
                val message = "Your order of ${checkoutItems.sumOf { it.quantity }} item(s) is placed (${paymentStatus.label})."
                OrderNotificationHelper.showOrderNotification(context, title, message)
                _backStack.value = listOf(
                    AppScreen.Tabs(MainTab.ORDERS),
                    AppScreen.OrderSuccess(orderNumber, orderId, paymentStatus.label)
                )
            }.onFailure { error ->
                _checkoutState.value = CheckoutUiState(
                    isProcessing = false,
                    errorMessage = error.localizedMessage ?: "Failed to place order."
                )
            }
        }
    }

    fun clearCheckoutError() {
        _checkoutState.value = _checkoutState.value.copy(errorMessage = null)
    }

    fun cancelOrder(orderId: String) {
        viewModelScope.launch {
            repository.cancelOrder(orderId)
                .onSuccess { _snackbarEvents.tryEmit("Order cancelled") }
                .onFailure { _snackbarEvents.tryEmit(it.localizedMessage ?: "Unable to cancel order") }
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch { repository.markNotificationRead(notificationId) }
    }

    fun saveProfile(name: String, phone: String, address: String, city: String) {
        viewModelScope.launch {
            repository.upsertUserProfile(name, userEmail, phone, address, city, userPhotoUrl)
                .onSuccess { _snackbarEvents.tryEmit("Profile saved") }
                .onFailure { _snackbarEvents.tryEmit(it.localizedMessage ?: "Could not save profile") }
        }
    }

    // --- Admin Actions ---

    fun seedCatalogAdmin() {
        viewModelScope.launch {
            repository.seedStarterCatalog()
                .onSuccess { count -> _snackbarEvents.tryEmit("Seeded $count products to Rahastore!") }
                .onFailure { _snackbarEvents.tryEmit(it.localizedMessage ?: "Seed failed") }
        }
    }

    fun saveProductAdmin(product: Product, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveProductAdmin(product)
                .onSuccess {
                    _snackbarEvents.tryEmit(if (product.id.isBlank()) "Product created!" else "Product updated!")
                    onComplete()
                }
                .onFailure { _snackbarEvents.tryEmit(it.localizedMessage ?: "Could not save product") }
        }
    }

    fun deleteProductAdmin(productId: String) {
        viewModelScope.launch {
            repository.deleteProductAdmin(productId)
                .onSuccess { _snackbarEvents.tryEmit("Product deleted") }
                .onFailure { _snackbarEvents.tryEmit(it.localizedMessage ?: "Could not delete product") }
        }
    }

    fun updateOrderStatusAdmin(context: Context, order: Order, status: OrderStatus) {
        viewModelScope.launch {
            repository.updateOrderStatusAdmin(order, status)
                .onSuccess {
                    _snackbarEvents.tryEmit("Order ${order.orderNumber} → ${status.label}")
                    OrderNotificationHelper.showOrderNotification(
                        context,
                        "Order ${status.label} • ${order.orderNumber}",
                        "Order status updated to ${status.label}."
                    )
                }
                .onFailure { _snackbarEvents.tryEmit(it.localizedMessage ?: "Could not update order") }
        }
    }

    fun findProduct(productId: String): Product? {
        val state = productsState.value
        val list = if (state is UiState.Success) state.data else CatalogSeedData.initialProducts
        return list.firstOrNull { it.id == productId }
            ?: CatalogSeedData.initialProducts.firstOrNull { it.id == productId }
    }

    fun findOrder(orderId: String): Order? {
        val state = ordersState.value
        return if (state is UiState.Success) state.data.firstOrNull { it.id == orderId } else null
    }

    private fun rootError(error: Throwable): Throwable =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull() ?: error

    private fun shouldRethrowCancellation(error: Throwable): Boolean {
        val hasFirestoreCause = generateSequence(error) { it.cause }
            .any { it is FirebaseFirestoreException }
        return !hasFirestoreCause && error is CancellationException
    }

    private companion object {
        const val TAG = "StoreViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
