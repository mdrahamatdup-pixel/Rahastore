package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AppScreen
import com.example.model.MainTab
import com.example.model.Product
import com.example.model.StoreCategories
import com.example.model.StoreVouchers
import com.example.model.UiState
import com.example.ui.components.CountBadgeDot
import com.example.ui.components.FlashSaleCountdown
import com.example.ui.components.ProductCard
import com.example.ui.components.ShimmerProductSkeleton
import com.example.ui.components.StoreProductImage
import com.example.ui.theme.BrandOrange
import com.example.ui.theme.BrandOrangeDark
import com.example.ui.theme.FlashAmber
import com.example.ui.theme.TrustTeal
import com.example.viewmodel.StoreViewModel
import kotlinx.coroutines.delay

private data class HeroSlide(
    val tag: String,
    val title: String,
    val subtitle: String,
    val cta: String,
    val imageKey: String,
    val categoryTarget: String,
    val flashOnly: Boolean = false,
)

private val heroSlides = listOf(
    HeroSlide("MEGA SALE", "Up to 50% OFF", "Tech, fashion & home picks delivered fast", "Shop Flash", "hero_sale", "All", true),
    HeroSlide("TECH DROPS", "Smart Audio & Gear", "Flagship phones, ANC earbuds & watches", "Explore Tech", "cat_electronics", "Electronics"),
    HeroSlide("NEW SEASON", "Streetwear & Style", "Court sneakers, bags & polarized shades", "Shop Style", "cat_fashion", "Fashion"),
    HeroSlide("HOME & GLOW", "Elevated Living", "Specialty coffee gear & daily skincare", "View Picks", "cat_home", "Home"),
)

private fun categoryIcon(name: String): ImageVector = when (name) {
    "Electronics" -> Icons.Filled.Devices
    "Audio" -> Icons.Filled.Headphones
    "Watches" -> Icons.Filled.Watch
    "Fashion" -> Icons.Filled.Checkroom
    "Footwear" -> Icons.Filled.DirectionsRun
    "Beauty" -> Icons.Filled.Spa
    "Home" -> Icons.Filled.Home
    else -> Icons.Filled.GridView
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    viewModel: StoreViewModel,
    contentPadding: PaddingValues,
) {
    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val filteredProducts by viewModel.filteredProducts.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val wishlist by viewModel.wishlistItems.collectAsStateWithLifecycle()
    val unreadCount by viewModel.unreadNotificationCount.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val wishlistIds = remember(wishlist) { wishlist.map { it.productId }.toSet() }

    val allProducts = when (val s = productsState) {
        is UiState.Success -> s.data.filter { it.active }
        else -> emptyList()
    }
    val flashSaleProducts = remember(allProducts) { allProducts.filter { it.flashSale } }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val gridColumns = when {
            maxWidth >= 900.dp -> 4
            maxWidth >= 600.dp -> 3
            else -> 2
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Sticky Daraz-style Orange Search Header
            Surface(
                color = BrandOrange,
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            top = contentPadding.calculateTopPadding() + 8.dp,
                            bottom = 12.dp,
                            start = 14.dp,
                            end = 8.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("home_search_bar")
                            .clickable { viewModel.selectTab(MainTab.SEARCH) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = "Search products",
                                tint = BrandOrange,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Search rahastore deals, brands...",
                                color = Color(0xFF6B6B78),
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                color = BrandOrange,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "Search",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    if (isAdmin) {
                        IconButton(
                            onClick = { viewModel.navigateTo(AppScreen.AdminPanel) },
                            modifier = Modifier.testTag("home_admin_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AdminPanelSettings,
                                contentDescription = "Admin panel",
                                tint = Color.White,
                            )
                        }
                    }

                    Box {
                        IconButton(
                            onClick = { viewModel.navigateTo(AppScreen.Notifications) },
                            modifier = Modifier.testTag("home_notifications_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Notifications,
                                contentDescription = "Notifications",
                                tint = Color.White,
                            )
                        }
                        if (unreadCount > 0) {
                            CountBadgeDot(
                                count = unreadCount,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 6.dp, end = 6.dp)
                            )
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    bottom = contentPadding.calculateBottomPadding() + 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Hero Auto-Scrolling Carousel
                item(key = "hero_carousel") {
                    val pagerState = rememberPagerState(pageCount = { heroSlides.size })
                    LaunchedEffect(pagerState) {
                        while (true) {
                            delay(4200L)
                            val next = (pagerState.currentPage + 1) % heroSlides.size
                            pagerState.animateScrollToPage(next)
                        }
                    }
                    Column(
                        modifier = Modifier.padding(top = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        HorizontalPager(
                            state = pagerState,
                            contentPadding = PaddingValues(horizontal = 14.dp),
                            pageSpacing = 10.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) { page ->
                            val slide = heroSlides[page]
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                shadowElevation = 4.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(176.dp)
                                    .clickable {
                                        viewModel.updateFilter {
                                            it.copy(
                                                selectedCategory = slide.categoryTarget,
                                                flashSaleOnly = slide.flashOnly
                                            )
                                        }
                                        viewModel.selectTab(MainTab.SEARCH)
                                    }
                            ) {
                                Box(Modifier.fillMaxSize()) {
                                    StoreProductImage(
                                        imageKey = slide.imageKey,
                                        contentDescription = slide.title,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.horizontalGradient(
                                                    listOf(
                                                        Color(0xE0250900),
                                                        Color(0x88351100),
                                                        Color.Transparent,
                                                    )
                                                )
                                            )
                                    )
                                    Column(
                                        modifier = Modifier
                                            .align(Alignment.CenterStart)
                                            .padding(18.dp)
                                            .fillMaxWidth(0.64f),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(
                                            color = FlashAmber,
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = slide.tag,
                                                color = Color(0xFF3A1D00),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        Text(
                                            text = slide.title,
                                            style = MaterialTheme.typography.headlineMedium,
                                            color = Color.White,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                        Text(
                                            text = slide.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.9f),
                                            maxLines = 2
                                        )
                                        Surface(
                                            color = BrandOrange,
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = slide.cta,
                                                    color = Color.White,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            repeat(heroSlides.size) { index ->
                                val active = pagerState.currentPage == index
                                Box(
                                    modifier = Modifier
                                        .height(6.dp)
                                        .width(if (active) 20.dp else 6.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (active) BrandOrange
                                            else MaterialTheme.colorScheme.outline
                                        )
                                )
                            }
                        }
                    }
                }

                // Voucher / Quick Promo Strip
                item(key = "voucher_strip") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(StoreVouchers.available, key = { it.code }) { voucher ->
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.clickable { viewModel.applyVoucher(voucher.code) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.LocalOffer,
                                        contentDescription = null,
                                        tint = BrandOrange,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(
                                            text = voucher.code,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Text(
                                            text = voucher.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.clickable { viewModel.navigateTo(AppScreen.Wishlist) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Favorite,
                                        contentDescription = null,
                                        tint = TrustTeal,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "Wishlist",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer
                                        )
                                        Text(
                                            text = "${wishlist.size} saved item(s)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Category Icon Strip
                item(key = "categories") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Categories",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(StoreCategories.all) { category ->
                                val selected = filter.selectedCategory == category
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .width(68.dp)
                                        .clickable { viewModel.selectCategory(category) }
                                ) {
                                    Surface(
                                        color = if (selected) BrandOrange else MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(16.dp),
                                        shadowElevation = if (selected) 4.dp else 1.dp,
                                        modifier = Modifier.size(52.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = categoryIcon(category),
                                                contentDescription = category,
                                                tint = if (selected) Color.White else BrandOrange,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = category,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) BrandOrange else MaterialTheme.colorScheme.onSurface,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Flash Sale Section
                if (flashSaleProducts.isNotEmpty()) {
                    item(key = "flash_sale_section") {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(20.dp),
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Bolt,
                                            contentDescription = null,
                                            tint = BrandOrange,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Text(
                                            text = "Flash Sale",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = BrandOrange,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                    FlashSaleCountdown()
                                }

                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(flashSaleProducts, key = { "flash_${it.id}" }) { product ->
                                        ProductCard(
                                            product = product,
                                            isWishlisted = product.id in wishlistIds,
                                            onClick = { viewModel.navigateTo(AppScreen.ProductDetail(product.id)) },
                                            onToggleWishlist = { viewModel.toggleWishlist(product) },
                                            showStockBar = true,
                                            modifier = Modifier.width(164.dp)
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(onClick = {
                                        viewModel.updateFilter { it.copy(flashSaleOnly = true, selectedCategory = "All") }
                                        viewModel.selectTab(MainTab.SEARCH)
                                    }) {
                                        Text("See all flash deals", color = BrandOrangeDark)
                                        Spacer(Modifier.width(4.dp))
                                        Icon(Icons.AutoMirrored.Filled.ArrowForward, null, modifier = Modifier.size(16.dp), tint = BrandOrangeDark)
                                    }
                                }
                            }
                        }
                    }
                }

                // Just For You Header + Quick Filters
                item(key = "just_for_you_header") {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (filter.selectedCategory == "All") "Just For You" else filter.selectedCategory,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "${filteredProducts.size} items",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = filter.freeDeliveryOnly,
                                    onClick = { viewModel.updateFilter { it.copy(freeDeliveryOnly = !it.freeDeliveryOnly) } },
                                    label = { Text("Free Delivery") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                    )
                                )
                            }
                            item {
                                FilterChip(
                                    selected = filter.mallOnly,
                                    onClick = { viewModel.updateFilter { it.copy(mallOnly = !it.mallOnly) } },
                                    label = { Text("Mall Verified") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                )
                            }
                            item {
                                FilterChip(
                                    selected = filter.flashSaleOnly,
                                    onClick = { viewModel.updateFilter { it.copy(flashSaleOnly = !it.flashSaleOnly) } },
                                    label = { Text("Flash Deals") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                )
                            }
                        }
                    }
                }

                // Adaptive Multi-Column Product Grid
                if (productsState is UiState.Loading) {
                    val placeholders = List(4) { it }.chunked(gridColumns)
                    items(placeholders.size) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            repeat(gridColumns) {
                                ShimmerProductSkeleton(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                } else {
                    val rows = filteredProducts.chunked(gridColumns)
                    itemsIndexed(rows, key = { idx, row -> "row_${idx}_${row.firstOrNull()?.id}" }) { _, rowItems ->
                        AnimatedVisibility(
                            visible = true,
                            enter = fadeIn() + slideInVertically { it / 5 }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowItems.forEach { product ->
                                    ProductCard(
                                        product = product,
                                        isWishlisted = product.id in wishlistIds,
                                        onClick = { viewModel.navigateTo(AppScreen.ProductDetail(product.id)) },
                                        onToggleWishlist = { viewModel.toggleWishlist(product) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(gridColumns - rowItems.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
