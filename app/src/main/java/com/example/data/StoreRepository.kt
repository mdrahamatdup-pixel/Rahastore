package com.example.data

import android.content.Context
import com.example.R
import com.example.model.ADMIN_EMAIL
import com.example.model.AppNotification
import com.example.model.CartItem
import com.example.model.CatalogSeedData
import com.example.model.NotificationType
import com.example.model.Order
import com.example.model.OrderStatus
import com.example.model.PaymentMethod
import com.example.model.PaymentStatus
import com.example.model.Product
import com.example.model.Review
import com.example.model.UserProfile
import com.example.model.WishlistItem
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class StoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")

    fun isAdminUser(): Boolean {
        val user = auth.currentUser ?: return false
        return user.email.equals(ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified
    }

    suspend fun checkAdminAccess(): Boolean {
        if (isAdminUser()) return true
        val uid = auth.currentUser?.uid ?: return false
        val path = "admins/$uid"
        return try {
            db.collection("admins").document(uid).get().await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            false
        }
    }

    // --- Real-time Streams ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else null
            }
            .catch { error ->
                logIfFirestoreFailure(error, OperationType.GET, "users/$userId", userId)
                throw error
            }

    fun observeProducts(isAdmin: Boolean): Flow<List<Product>> = flow {
        val uid = requireUserId()
        val query = if (isAdmin) {
            db.collection("products")
        } else {
            db.collection("products").whereEqualTo("active", true)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(Product::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareByDescending<Product> { it.flashSale }.thenByDescending { it.soldCount })
                }
                .catch { error ->
                    logIfFirestoreFailure(error, OperationType.LIST, "products", uid)
                    throw error
                }
        )
    }

    fun observeReviews(productId: String): Flow<List<Review>> = flow {
        val uid = requireUserId()
        val path = "products/$productId/reviews"
        emitAll(
            db.collection("products").document(productId).collection("reviews")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Review::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logIfFirestoreFailure(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeCart(userId: String): Flow<List<CartItem>> =
        db.collection("users").document(userId).collection("cart")
            .snapshots()
            .map { snap ->
                snap.toObjects(CartItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                logIfFirestoreFailure(error, OperationType.LIST, "users/$userId/cart", userId)
                throw error
            }

    fun observeWishlist(userId: String): Flow<List<WishlistItem>> =
        db.collection("users").document(userId).collection("wishlist")
            .snapshots()
            .map { snap ->
                snap.toObjects(WishlistItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                logIfFirestoreFailure(error, OperationType.LIST, "users/$userId/wishlist", userId)
                throw error
            }

    fun observeOrders(userId: String, isAdmin: Boolean): Flow<List<Order>> = flow {
        val query = if (isAdmin) {
            db.collection("orders")
        } else {
            db.collection("orders").whereEqualTo("userId", userId)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(Order::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logIfFirestoreFailure(error, OperationType.LIST, "orders", userId)
                    throw error
                }
        )
    }

    fun observeNotifications(userId: String): Flow<List<AppNotification>> =
        db.collection("users").document(userId).collection("notifications")
            .snapshots()
            .map { snap ->
                snap.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                logIfFirestoreFailure(error, OperationType.LIST, "users/$userId/notifications", userId)
                throw error
            }

    // --- Profile Mutations ---

    suspend fun upsertUserProfile(
        displayName: String,
        email: String,
        phone: String,
        defaultAddress: String,
        defaultCity: String,
        photoUrl: String,
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            val cleanName = displayName.trim().take(100).ifBlank { "Rahastore Shopper" }

            if (existing.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "displayName" to cleanName,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (email.isNotBlank()) updates["email"] = email.trim().take(160)
                if (phone.isNotBlank()) updates["phone"] = phone.trim().take(30)
                if (defaultAddress.isNotBlank()) updates["defaultAddress"] = defaultAddress.trim().take(300)
                if (defaultCity.isNotBlank()) updates["defaultCity"] = defaultCity.trim().take(80)
                if (photoUrl.isNotBlank()) updates["photoUrl"] = photoUrl.trim().take(500)
                docRef.update(updates).await()
            } else {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (email.isNotBlank()) payload["email"] = email.trim().take(160)
                if (phone.isNotBlank()) payload["phone"] = phone.trim().take(30)
                if (defaultAddress.isNotBlank()) payload["defaultAddress"] = defaultAddress.trim().take(300)
                if (defaultCity.isNotBlank()) payload["defaultCity"] = defaultCity.trim().take(80)
                if (photoUrl.isNotBlank()) payload["photoUrl"] = photoUrl.trim().take(500)
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Cart Mutations ---

    suspend fun addToCart(product: Product, variant: String, quantity: Long): Result<Unit> {
        var path = "cart"
        return try {
            val uid = requireUserId()
            val safeProductId = sanitizeId(product.id.ifBlank { "item_${UUID.randomUUID().toString().take(8)}" })
            val safeVariant = variant.trim().ifBlank { "Default" }.take(80)
            val cartDocId = sanitizeId("${safeProductId}_${safeVariant.lowercase().replace(Regex("[^a-z0-9]"), "_")}")
            path = "users/$uid/cart/$cartDocId"
            val docRef = db.collection("users").document(uid).collection("cart").document(cartDocId)
            val existing = docRef.get().await()
            val safeOriginal = maxOf(product.originalPrice, product.price)
            if (existing.exists()) {
                val currentQty = (existing.getLong("quantity") ?: 1L)
                val newQty = (currentQty + quantity).coerceIn(1L, 99L)
                docRef.update(
                    mapOf(
                        "quantity" to newQty,
                        "selected" to true,
                        "price" to product.price,
                        "originalPrice" to safeOriginal,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "productId" to safeProductId,
                    "title" to product.title.trim().take(140).ifBlank { "Product" },
                    "brand" to product.brand.trim().take(80),
                    "price" to product.price.coerceAtLeast(0.01),
                    "originalPrice" to safeOriginal.coerceAtLeast(0.01),
                    "quantity" to quantity.coerceIn(1L, 99L),
                    "variant" to safeVariant,
                    "imageKey" to product.imageKey.trim().take(80).ifBlank { "earbuds" },
                    "selected" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (product.imageUrl.isNotBlank()) {
                    payload["imageUrl"] = product.imageUrl.trim().take(600)
                }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCartItem(cartItemId: String, quantity: Long, selected: Boolean): Result<Unit> {
        var path = "cart/$cartItemId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/cart/$cartItemId"
            db.collection("users").document(uid).collection("cart").document(cartItemId)
                .update(
                    mapOf(
                        "quantity" to quantity.coerceIn(1L, 99L),
                        "selected" to selected,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeCartItem(cartItemId: String): Result<Unit> {
        var path = "cart/$cartItemId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/cart/$cartItemId"
            db.collection("users").document(uid).collection("cart").document(cartItemId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun setAllCartSelection(items: List<CartItem>, selected: Boolean): Result<Unit> {
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            items.forEach { item ->
                if (item.id.isNotBlank()) {
                    val ref = db.collection("users").document(uid).collection("cart").document(item.id)
                    batch.update(ref, mapOf("selected" to selected, "updatedAt" to FieldValue.serverTimestamp()))
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/cart/batch")
            Result.failure(e)
        }
    }

    // --- Wishlist ---

    suspend fun toggleWishlist(product: Product, currentlySaved: Boolean): Result<Boolean> {
        var path = "wishlist"
        return try {
            val uid = requireUserId()
            val safeId = sanitizeId(product.id)
            path = "users/$uid/wishlist/$safeId"
            val docRef = db.collection("users").document(uid).collection("wishlist").document(safeId)
            if (currentlySaved) {
                docRef.delete().await()
                Result.success(false)
            } else {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "productId" to safeId,
                    "title" to product.title.trim().take(140).ifBlank { "Product" },
                    "price" to product.price.coerceAtLeast(0.01),
                    "originalPrice" to maxOf(product.originalPrice, product.price),
                    "imageKey" to product.imageKey.trim().take(80).ifBlank { "earbuds" },
                    "createdAt" to FieldValue.serverTimestamp(),
                )
                if (product.imageUrl.isNotBlank()) {
                    payload["imageUrl"] = product.imageUrl.trim().take(600)
                }
                docRef.set(payload).await()
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Reviews ---

    suspend fun submitReview(productId: String, rating: Int, comment: String, variant: String): Result<Unit> {
        var path = "products/$productId/reviews"
        return try {
            val uid = requireUserId()
            val reviewId = "rev_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            path = "products/$productId/reviews/$reviewId"
            val userName = auth.currentUser?.displayName?.trim().takeUnless { it.isNullOrBlank() } ?: "Verified Buyer"
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "userName" to userName.take(100),
                "rating" to rating.coerceIn(1, 5).toLong(),
                "comment" to comment.trim().take(600),
                "createdAt" to FieldValue.serverTimestamp(),
            )
            if (variant.isNotBlank()) payload["variant"] = variant.trim().take(80)
            db.collection("products").document(productId).collection("reviews").document(reviewId)
                .set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Orders & Checkout ---

    suspend fun placeOrder(
        customerName: String,
        phone: String,
        shippingAddress: String,
        city: String,
        paymentMethod: PaymentMethod,
        paymentStatus: PaymentStatus,
        paymentReference: String,
        subtotal: Double,
        deliveryFee: Double,
        discount: Double,
        totalAmount: Double,
        voucherCode: String,
        items: List<CartItem>,
        clearCartIds: List<String>,
    ): Result<Pair<String, String>> {
        var path = "orders"
        return try {
            val uid = requireUserId()
            val orderId = "ord_${UUID.randomUUID().toString().replace("-", "").take(18)}"
            val orderNumber = "RH-${(100000..999999).random()}"
            path = "orders/$orderId"

            val itemMaps = items.take(20).map { item ->
                mutableMapOf<String, Any>(
                    "productId" to item.productId,
                    "title" to item.title.take(140),
                    "price" to item.price,
                    "quantity" to item.quantity.coerceIn(1L, 99L),
                    "variant" to item.variant.take(80),
                    "imageKey" to item.imageKey.take(80),
                ).apply {
                    if (item.imageUrl.isNotBlank()) put("imageUrl", item.imageUrl.take(600))
                }
            }
            val totalItemCount = items.sumOf { it.quantity }.coerceIn(1L, 500L)

            val orderPayload = mutableMapOf<String, Any>(
                "orderNumber" to orderNumber,
                "userId" to uid,
                "customerName" to customerName.trim().take(100),
                "phone" to phone.trim().take(30),
                "shippingAddress" to shippingAddress.trim().take(300),
                "city" to city.trim().take(80),
                "paymentMethod" to paymentMethod.name,
                "paymentStatus" to paymentStatus.name,
                "status" to OrderStatus.PENDING.name,
                "subtotal" to roundMoney(subtotal),
                "deliveryFee" to roundMoney(deliveryFee),
                "discount" to roundMoney(discount),
                "totalAmount" to roundMoney(totalAmount),
                "itemCount" to totalItemCount,
                "items" to itemMaps,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            auth.currentUser?.email?.takeIf { it.isNotBlank() }?.let {
                orderPayload["customerEmail"] = it.take(160)
            }
            if (paymentReference.isNotBlank()) orderPayload["paymentReference"] = paymentReference.take(128)
            if (voucherCode.isNotBlank()) orderPayload["voucherCode"] = voucherCode.trim().take(40)

            val batch = db.batch()
            batch.set(db.collection("orders").document(orderId), orderPayload)

            val notifId = "ntf_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            batch.set(
                db.collection("users").document(uid).collection("notifications").document(notifId),
                mapOf(
                    "userId" to uid,
                    "title" to "Order Placed • $orderNumber",
                    "message" to "We received your order of $totalItemCount item(s) totaling $${formatMoney(totalAmount)}.",
                    "orderId" to orderId,
                    "type" to NotificationType.ORDER_PLACED.name,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            clearCartIds.filter { it.isNotBlank() }.forEach { cartId ->
                batch.delete(db.collection("users").document(uid).collection("cart").document(cartId))
            }

            batch.commit().await()
            Result.success(orderId to orderNumber)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelOrder(orderId: String): Result<Unit> {
        var path = "orders/$orderId"
        return try {
            requireUserId()
            db.collection("orders").document(orderId)
                .update(
                    mapOf(
                        "status" to OrderStatus.CANCELLED.name,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        var path = "notifications/$notificationId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/notifications/$notificationId"
            db.collection("users").document(uid).collection("notifications").document(notificationId)
                .update(
                    mapOf(
                        "read" to true,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Admin Actions ---

    suspend fun updateOrderStatusAdmin(order: Order, newStatus: OrderStatus): Result<Unit> {
        var path = "orders/${order.id}"
        return try {
            requireUserId()
            val batch = db.batch()
            val updates = mutableMapOf<String, Any>(
                "status" to newStatus.name,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (newStatus == OrderStatus.DELIVERED && order.parsedPaymentStatus == PaymentStatus.COD_PENDING) {
                updates["paymentStatus"] = PaymentStatus.PAID.name
            }
            batch.update(db.collection("orders").document(order.id), updates)

            val notifId = "ntf_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val statusMessage = when (newStatus) {
                OrderStatus.CONFIRMED -> "Your order ${order.orderNumber} is confirmed and being prepared."
                OrderStatus.PACKED -> "Great news! Your order ${order.orderNumber} is packed and ready to ship."
                OrderStatus.SHIPPED -> "Your order ${order.orderNumber} has shipped and is on the way."
                OrderStatus.OUT_FOR_DELIVERY -> "Rider is out for delivery with order ${order.orderNumber}!"
                OrderStatus.DELIVERED -> "Order ${order.orderNumber} delivered. Enjoy your purchase!"
                OrderStatus.CANCELLED -> "Your order ${order.orderNumber} has been cancelled."
                OrderStatus.PENDING -> "Order ${order.orderNumber} is awaiting confirmation."
            }
            batch.set(
                db.collection("users").document(order.userId).collection("notifications").document(notifId),
                mapOf(
                    "userId" to order.userId,
                    "title" to "Order ${newStatus.label} • ${order.orderNumber}",
                    "message" to statusMessage,
                    "orderId" to order.id,
                    "type" to NotificationType.ORDER_STATUS.name,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveProductAdmin(product: Product): Result<String> {
        var path = "products"
        return try {
            requireUserId()
            val isNew = product.id.isBlank()
            val docId = if (isNew) {
                "prod_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            } else sanitizeId(product.id)
            path = "products/$docId"
            val docRef = db.collection("products").document(docId)
            val safePrice = product.price.coerceAtLeast(0.5)
            val safeOriginal = maxOf(product.originalPrice, safePrice)
            val payload = mutableMapOf<String, Any>(
                "title" to product.title.trim().take(140),
                "description" to product.description.trim().take(2000),
                "category" to product.category.trim().take(60).ifBlank { "Electronics" },
                "brand" to product.brand.trim().take(80).ifBlank { "Rahastore" },
                "price" to roundMoney(safePrice),
                "originalPrice" to roundMoney(safeOriginal),
                "rating" to product.rating.coerceIn(0.0, 5.0),
                "reviewCount" to product.reviewCount.coerceAtLeast(0L),
                "soldCount" to product.soldCount.coerceAtLeast(0L),
                "stock" to product.stock.coerceIn(0L, 1_000_000L),
                "imageKey" to product.imageKey.trim().take(80).ifBlank { "earbuds" },
                "sellerName" to product.sellerName.trim().take(100).ifBlank { "Rahastore Mall" },
                "active" to product.active,
                "flashSale" to product.flashSale,
                "freeDelivery" to product.freeDelivery,
                "mallVerified" to product.mallVerified,
                "variants" to product.variants.map { it.trim() }.filter { it.isNotBlank() }.take(10),
                "highlights" to product.highlights.map { it.trim() }.filter { it.isNotBlank() }.take(10),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (product.imageUrl.isNotBlank()) {
                payload["imageUrl"] = product.imageUrl.trim().take(600)
            }
            if (isNew) {
                payload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(payload).await()
            } else {
                docRef.update(payload).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProductAdmin(productId: String): Result<Unit> {
        val path = "products/$productId"
        return try {
            requireUserId()
            db.collection("products").document(productId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun seedStarterCatalog(): Result<Int> {
        return try {
            requireUserId()
            val batch = db.batch()
            CatalogSeedData.initialProducts.forEach { product ->
                val docRef = db.collection("products").document(sanitizeId(product.id))
                val payload = mutableMapOf<String, Any>(
                    "title" to product.title,
                    "description" to product.description,
                    "category" to product.category,
                    "brand" to product.brand,
                    "price" to product.price,
                    "originalPrice" to product.originalPrice,
                    "rating" to product.rating,
                    "reviewCount" to product.reviewCount,
                    "soldCount" to product.soldCount,
                    "stock" to product.stock,
                    "imageKey" to product.imageKey,
                    "sellerName" to product.sellerName,
                    "active" to product.active,
                    "flashSale" to product.flashSale,
                    "freeDelivery" to product.freeDelivery,
                    "mallVerified" to product.mallVerified,
                    "variants" to product.variants,
                    "highlights" to product.highlights,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                batch.set(docRef, payload)
            }
            batch.commit().await()
            Result.success(CatalogSeedData.initialProducts.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "products/seed")
            Result.failure(e)
        }
    }

    private fun logIfFirestoreFailure(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String,
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val target = firestoreError ?: (error as? Exception)
        if (target != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(target, operationType, path)
        }
    }

    private fun sanitizeId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120).ifBlank { "id_${UUID.randomUUID().toString().take(8)}" }

    private fun roundMoney(value: Double): Double = kotlin.math.round(value * 100.0) / 100.0

    private fun formatMoney(value: Double): String = String.format(java.util.Locale.US, "%.2f", value)
}
