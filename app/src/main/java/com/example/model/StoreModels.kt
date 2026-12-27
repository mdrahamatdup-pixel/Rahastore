package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val ADMIN_EMAIL = "mdrahamatdup@gmail.com"

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class MainTab(val label: String) {
    HOME("Home"),
    SEARCH("Explore"),
    CART("Cart"),
    ORDERS("Orders"),
    ACCOUNT("Account"),
}

sealed interface AppScreen {
    data class Tabs(val tab: MainTab = MainTab.HOME) : AppScreen
    data class ProductDetail(val productId: String) : AppScreen
    data class Checkout(val buyNowItem: CartItem? = null) : AppScreen
    data class OrderDetail(val orderId: String) : AppScreen
    data class OrderSuccess(val orderNumber: String, val orderId: String, val paymentLabel: String) : AppScreen
    data object AdminPanel : AppScreen
    data object Notifications : AppScreen
    data object Wishlist : AppScreen
}

enum class OrderStatus(val label: String, val stepIndex: Int) {
    PENDING("Pending", 0),
    CONFIRMED("Confirmed", 1),
    PACKED("Packed", 2),
    SHIPPED("Shipped", 3),
    OUT_FOR_DELIVERY("Out for Delivery", 4),
    DELIVERED("Delivered", 5),
    CANCELLED("Cancelled", -1);

    fun nextStatus(): OrderStatus? = when (this) {
        PENDING -> CONFIRMED
        CONFIRMED -> PACKED
        PACKED -> SHIPPED
        SHIPPED -> OUT_FOR_DELIVERY
        OUT_FOR_DELIVERY -> DELIVERED
        DELIVERED, CANCELLED -> null
    }

    companion object {
        fun fromRaw(raw: String): OrderStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class PaymentMethod(val label: String) {
    STRIPE_CARD("Stripe Card"),
    COD("Cash on Delivery");

    companion object {
        fun fromRaw(raw: String): PaymentMethod =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: COD
    }
}

enum class PaymentStatus(val label: String) {
    PAID("Paid"),
    PAID_TEST("Paid (Stripe Test)"),
    COD_PENDING("Pay on Delivery");

    companion object {
        fun fromRaw(raw: String): PaymentStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: COD_PENDING
    }
}

enum class NotificationType {
    ORDER_PLACED,
    ORDER_STATUS,
    PROMO;

    companion object {
        fun fromRaw(raw: String): NotificationType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ORDER_STATUS
    }
}

enum class SortOption(val label: String) {
    FEATURED("Featured"),
    PRICE_LOW("Price: Low to High"),
    PRICE_HIGH("Price: High to Low"),
    TOP_RATED("Top Rated"),
    BEST_SELLING("Best Selling"),
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val phone: String = "",
    val defaultAddress: String = "",
    val defaultCity: String = "",
    val photoUrl: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = "Electronics",
    val brand: String = "Rahastore",
    val price: Double = 0.0,
    val originalPrice: Double = 0.0,
    val rating: Double = 4.6,
    val reviewCount: Long = 0L,
    val soldCount: Long = 0L,
    val stock: Long = 0L,
    val imageKey: String = "earbuds",
    val imageUrl: String = "",
    val sellerName: String = "Rahastore Mall",
    val active: Boolean = true,
    val flashSale: Boolean = false,
    val freeDelivery: Boolean = false,
    val mallVerified: Boolean = true,
    val variants: List<String> = emptyList(),
    val highlights: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val discountPercent: Int
        get() = if (originalPrice > price && originalPrice > 0) {
            (((originalPrice - price) / originalPrice) * 100.0).toInt().coerceIn(0, 99)
        } else 0
}

@Keep
@IgnoreExtraProperties
data class Review(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val rating: Long = 5L,
    val comment: String = "",
    val variant: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CartItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productId: String = "",
    val title: String = "",
    val brand: String = "",
    val price: Double = 0.0,
    val originalPrice: Double = 0.0,
    val quantity: Long = 1L,
    val variant: String = "Default",
    val imageKey: String = "earbuds",
    val imageUrl: String = "",
    val selected: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class WishlistItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productId: String = "",
    val title: String = "",
    val price: Double = 0.0,
    val originalPrice: Double = 0.0,
    val imageKey: String = "earbuds",
    val imageUrl: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class OrderItemSnapshot(
    val productId: String = "",
    val title: String = "",
    val price: Double = 0.0,
    val quantity: Long = 1L,
    val variant: String = "Default",
    val imageKey: String = "earbuds",
    val imageUrl: String = "",
)

@Keep
@IgnoreExtraProperties
data class Order(
    @DocumentId val id: String = "",
    val orderNumber: String = "",
    val userId: String = "",
    val customerName: String = "",
    val customerEmail: String = "",
    val phone: String = "",
    val shippingAddress: String = "",
    val city: String = "",
    val paymentMethod: String = PaymentMethod.COD.name,
    val paymentStatus: String = PaymentStatus.COD_PENDING.name,
    val paymentReference: String = "",
    val status: String = OrderStatus.PENDING.name,
    val subtotal: Double = 0.0,
    val deliveryFee: Double = 0.0,
    val discount: Double = 0.0,
    val totalAmount: Double = 0.0,
    val voucherCode: String = "",
    val itemCount: Long = 1L,
    val items: List<OrderItemSnapshot> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedStatus: OrderStatus get() = OrderStatus.fromRaw(status)
    val parsedPaymentMethod: PaymentMethod get() = PaymentMethod.fromRaw(paymentMethod)
    val parsedPaymentStatus: PaymentStatus get() = PaymentStatus.fromRaw(paymentStatus)
}

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val message: String = "",
    val orderId: String = "",
    val type: String = NotificationType.ORDER_STATUS.name,
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedType: NotificationType get() = NotificationType.fromRaw(type)
}

object StoreCategories {
    val all = listOf(
        "All",
        "Electronics",
        "Audio",
        "Watches",
        "Fashion",
        "Footwear",
        "Beauty",
        "Home",
    )

    val editable = all.drop(1)

    val imageKeys = listOf(
        "earbuds" to "Wireless Earbuds",
        "smartwatch" to "Rose Smartwatch",
        "smartphone" to "Flagship Smartphone",
        "headphones" to "Studio Headphones",
        "watch_coral" to "Coral Smartwatch",
        "sneakers" to "Court Sneakers",
        "runner" to "Coral Runner",
        "bag" to "Leather Bag",
        "sunglasses" to "Sunglasses",
        "serum" to "Skincare Serum",
        "kettle" to "Pour-Over Kettle",
        "mug" to "Ceramic Tumbler",
    )
}

object StoreVouchers {
    data class Voucher(val code: String, val label: String, val minSpend: Double, val percentOff: Double, val freeDelivery: Boolean = false)

    val available = listOf(
        Voucher("RAHA10", "10% OFF orders $25+", 25.0, 0.10),
        Voucher("MEGA15", "15% OFF orders $75+", 75.0, 0.15),
        Voucher("FREESHIP", "Free Express Delivery", 0.0, 0.0, freeDelivery = true),
    )

    fun calculate(code: String, subtotal: Double, baseDelivery: Double): Pair<Double, Double> {
        val voucher = available.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) }
            ?: return 0.0 to baseDelivery
        if (subtotal < voucher.minSpend) return 0.0 to baseDelivery
        val discount = if (voucher.percentOff > 0) ((subtotal * voucher.percentOff) * 100).toLong() / 100.0 else 0.0
        val delivery = if (voucher.freeDelivery) 0.0 else baseDelivery
        return discount to delivery
    }
}

object CatalogSeedData {
    val initialProducts: List<Product> = listOf(
        Product(
            id = "prod_earbuds_pro",
            title = "AeroPulse ANC Wireless Earbuds Pro",
            description = "Deep hybrid active noise cancellation with dual-driver clarity, spatial audio, IPX5 sweat resistance, and up to 36 hours of battery life with USB-C fast charging.",
            category = "Audio",
            brand = "AeroPulse",
            price = 34.99,
            originalPrice = 69.99,
            rating = 4.9,
            reviewCount = 412,
            soldCount = 2840,
            stock = 64,
            imageKey = "earbuds",
            sellerName = "AeroPulse Official",
            flashSale = true,
            freeDelivery = true,
            mallVerified = true,
            variants = listOf("Matte Black", "Obsidian Gray", "Pearl White"),
            highlights = listOf("45dB Hybrid Active Noise Cancellation", "36H Total Battery + Fast Charge", "Bluetooth 5.4 Low Latency Gaming Mode", "1 Year Official Brand Warranty"),
        ),
        Product(
            id = "prod_watch_rose",
            title = "LumaFit Pro Rose-Gold Smartwatch",
            description = "Always-on AMOLED display wrapped in brushed rose-gold aluminum with a breathable Milanese mesh strap. Tracks heart rate, SpO2, sleep stages, and 100+ workouts.",
            category = "Watches",
            brand = "LumaFit",
            price = 59.00,
            originalPrice = 119.00,
            rating = 4.8,
            reviewCount = 298,
            soldCount = 1920,
            stock = 42,
            imageKey = "smartwatch",
            sellerName = "LumaFit Store",
            flashSale = true,
            freeDelivery = true,
            mallVerified = true,
            variants = listOf("Rose Gold Mesh", "Champagne Milanese", "Midnight Band"),
            highlights = listOf("1.96\" Curved AMOLED 60Hz Display", "Bluetooth Calling & Instant Alerts", "7-Day Typical Battery Life", "5ATM Water Resistant"),
        ),
        Product(
            id = "prod_phone_apex",
            title = "Apex X12 5G Smartphone 256GB",
            description = "Flagship speed with a 120Hz OLED display, 50MP OIS triple camera system, titanium-inspired matte frame, and blazing 67W fast charging for all-day performance.",
            category = "Electronics",
            brand = "Apex Mobile",
            price = 389.00,
            originalPrice = 499.00,
            rating = 4.9,
            reviewCount = 186,
            soldCount = 630,
            stock = 18,
            imageKey = "smartphone",
            sellerName = "Rahastore Mall",
            flashSale = false,
            freeDelivery = true,
            mallVerified = true,
            variants = listOf("Graphite 256GB", "Graphite 512GB", "Titanium 256GB"),
            highlights = listOf("6.7\" 120Hz LTPO OLED Display", "50MP OIS Flagship Camera System", "5000mAh Battery with 67W Charge", "Dual SIM 5G Unlocked"),
        ),
        Product(
            id = "prod_sneakers_court",
            title = "Veloce Classic Court Sneakers",
            description = "Everyday minimalist sneakers crafted with breathable mesh panels, terracotta suede accents, and cushioned natural gum outsoles for effortless all-day comfort.",
            category = "Footwear",
            brand = "Veloce",
            price = 44.50,
            originalPrice = 78.00,
            rating = 4.7,
            reviewCount = 344,
            soldCount = 2150,
            stock = 55,
            imageKey = "sneakers",
            sellerName = "Veloce Footwear",
            flashSale = true,
            freeDelivery = true,
            mallVerified = true,
            variants = listOf("EU 40", "EU 41", "EU 42", "EU 43", "EU 44"),
            highlights = listOf("Breathable Recycled Mesh Upper", "Memory-Foam Insole Cushioning", "Anti-Slip Gum Rubber Sole", "14-Day Free Size Exchange"),
        ),
        Product(
            id = "prod_bag_cognac",
            title = "Siena Structured Leather Crossbody Bag",
            description = "Timeless saddle-inspired silhouette in supple cognac vegan leather with brushed brass buckle hardware, magnetic flap closure, and organized interior pockets.",
            category = "Fashion",
            brand = "Siena Atelier",
            price = 39.99,
            originalPrice = 68.00,
            rating = 4.8,
            reviewCount = 221,
            soldCount = 1380,
            stock = 37,
            imageKey = "bag",
            sellerName = "Siena Official",
            flashSale = false,
            freeDelivery = true,
            mallVerified = true,
            variants = listOf("Cognac", "Espresso", "Warm Sand"),
            highlights = listOf("Water-Resistant Full-Grain Vegan Leather", "Adjustable Crossbody Strap", "Fits Phone, Wallet & Sunglasses", "Brushed Brass Hardware"),
        ),
        Product(
            id = "prod_sunglasses_tortoise",
            title = "Solara Polarized Tortoise Sunglasses",
            description = "UV400 polarized lenses housed in lightweight handcrafted acetate frames that cut harsh glare while delivering crisp, warm visual clarity outdoors.",
            category = "Fashion",
            brand = "Solara",
            price = 21.50,
            originalPrice = 42.00,
            rating = 4.6,
            reviewCount = 164,
            soldCount = 990,
            stock = 82,
            imageKey = "sunglasses",
            sellerName = "Solara Optics",
            flashSale = true,
            freeDelivery = false,
            mallVerified = true,
            variants = listOf("Dark Tortoise", "Classic Black", "Amber Fade"),
            highlights = listOf("UV400 Polarized Scratch-Proof Lenses", "Featherlight Acetate Frame", "Includes Hardshell Case & Cloth"),
        ),
        Product(
            id = "prod_serum_glow",
            title = "Botanica Vitamin C Glow Serum 30ml",
            description = "Brightening botanical serum formulated with 15% stabilized Vitamin C, hyaluronic acid, and niacinamide in UV-protective amber glass for radiant hydrated skin.",
            category = "Beauty",
            brand = "Botanica Lab",
            price = 18.99,
            originalPrice = 32.00,
            rating = 4.9,
            reviewCount = 528,
            soldCount = 4210,
            stock = 120,
            imageKey = "serum",
            sellerName = "Botanica Official",
            flashSale = true,
            freeDelivery = false,
            mallVerified = true,
            variants = listOf("30ml Standard", "50ml Value Bottle"),
            highlights = listOf("15% Vitamin C + Hyaluronic Acid", "Dermatologist Tested & Fragrance Free", "Visible Glow in 14 Days", "UV-Protective Amber Glass Dropper"),
        ),
        Product(
            id = "prod_kettle_pourover",
            title = "NordBrew Gooseneck Pour-Over Kettle",
            description = "Precision-balanced stainless steel kettle with matte cream powder coat and ergonomic walnut handle for slow, steady specialty coffee and tea pours.",
            category = "Home",
            brand = "NordBrew",
            price = 32.00,
            originalPrice = 54.00,
            rating = 4.8,
            reviewCount = 149,
            soldCount = 870,
            stock = 46,
            imageKey = "kettle",
            sellerName = "NordBrew Home",
            flashSale = false,
            freeDelivery = true,
            mallVerified = true,
            variants = listOf("Matte Cream 600ml", "Matte Black 600ml", "Matte Cream 900ml"),
            highlights = listOf("304 Food-Grade Stainless Steel", "Natural Walnut Stay-Cool Handle", "Gas, Electric & Induction Ready"),
        ),
        Product(
            id = "prod_mug_ceramic",
            title = "Kaya Speckled Artisan Ceramic Tumbler",
            description = "Hand-glazed stoneware mug featuring organic mineral speckles and a velvety unglazed foot. Dishwasher safe and keeps espresso or matcha warm longer.",
            category = "Home",
            brand = "Kaya Studio",
            price = 12.50,
            originalPrice = 22.00,
            rating = 4.7,
            reviewCount = 93,
            soldCount = 740,
            stock = 95,
            imageKey = "mug",
            sellerName = "Kaya Studio",
            flashSale = false,
            freeDelivery = false,
            mallVerified = false,
            variants = listOf("Oatmeal Speckle", "Set of 2"),
            highlights = listOf("Hand-Finished Matte Stoneware", "280ml Ideal Latte / Tea Size", "Microwave & Dishwasher Safe"),
        ),
        Product(
            id = "prod_headphones_studio",
            title = "SonicWave Over-Ear Studio Headphones",
            description = "Cloud-soft memory foam earcups with balanced studio tuning, crisp vocal separation, foldable travel hinge, and a marathon 50-hour wireless battery.",
            category = "Audio",
            brand = "SonicWave",
            price = 49.00,
            originalPrice = 89.99,
            rating = 4.8,
            reviewCount = 311,
            soldCount = 1755,
            stock = 33,
            imageKey = "headphones",
            sellerName = "SonicWave Flagship",
            flashSale = true,
            freeDelivery = true,
            mallVerified = true,
            variants = listOf("Matte White", "Warm Taupe", "Carbon Black"),
            highlights = listOf("40mm High-Resolution Dynamic Drivers", "50H Wireless Playback Time", "Dual-Device Multipoint Connection", "Foldable Hard Travel Pouch"),
        ),
        Product(
            id = "prod_runner_coral",
            title = "StridePulse Aero Knit Running Shoes",
            description = "High-energy running trainer engineered with breathable coral knit mesh, responsive foam midsole rebound, and locked-in heel stability for road runs.",
            category = "Footwear",
            brand = "StridePulse",
            price = 52.00,
            originalPrice = 95.00,
            rating = 4.8,
            reviewCount = 267,
            soldCount = 1520,
            stock = 41,
            imageKey = "runner",
            sellerName = "StridePulse Sports",
            flashSale = true,
            freeDelivery = true,
            mallVerified = true,
            variants = listOf("EU 40", "EU 41", "EU 42", "EU 43"),
            highlights = listOf("Ultra-Light 225g Knit Construction", "Dual-Density Bounce Midsole", "Reflective Heel Safety Trim"),
        ),
        Product(
            id = "prod_watch_coral",
            title = "PulseGo Sport Smartwatch Coral",
            description = "Vibrant lightweight fitness watch built for daily movement with GPS route tracking, continuous heart rate zones, swim-proof casing, and 10-day standby.",
            category = "Watches",
            brand = "PulseGo",
            price = 38.00,
            originalPrice = 72.00,
            rating = 4.7,
            reviewCount = 198,
            soldCount = 1290,
            stock = 58,
            imageKey = "watch_coral",
            sellerName = "PulseGo Official",
            flashSale = false,
            freeDelivery = true,
            mallVerified = true,
            variants = listOf("Sunset Coral", "Graphite", "Mint"),
            highlights = listOf("Built-In Multi-System GPS", "10-Day Battery on Single Charge", "Waterproof Swimming Mode"),
        ),
    )
}
