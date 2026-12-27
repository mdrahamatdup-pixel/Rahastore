package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.OrderNotificationHelper
import com.example.model.AppScreen
import com.example.model.MainTab
import com.example.ui.components.CountBadgeDot
import com.example.ui.screens.AccountScreen
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.CartScreen
import com.example.ui.screens.CheckoutScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.OrderDetailScreen
import com.example.ui.screens.OrderSuccessScreen
import com.example.ui.screens.OrdersScreen
import com.example.ui.screens.ProductDetailScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.WishlistScreen
import com.example.ui.theme.BrandOrange
import com.example.viewmodel.StoreViewModel

private data class NavDestination(
    val tab: MainTab,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val navDestinations = listOf(
    NavDestination(MainTab.HOME, Icons.Filled.Home, Icons.Outlined.Home),
    NavDestination(MainTab.SEARCH, Icons.Filled.Search, Icons.Outlined.Search),
    NavDestination(MainTab.CART, Icons.Filled.ShoppingCart, Icons.Outlined.ShoppingCart),
    NavDestination(MainTab.ORDERS, Icons.Filled.ReceiptLong, Icons.Outlined.ReceiptLong),
    NavDestination(MainTab.ACCOUNT, Icons.Filled.Person, Icons.Outlined.Person),
)

@Composable
fun RahastoreApp(
    viewModel: StoreViewModel,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    val backStack by viewModel.backStack.collectAsStateWithLifecycle()
    val cartCount by viewModel.cartBadgeCount.collectAsStateWithLifecycle()
    val currentScreen = backStack.lastOrNull() ?: AppScreen.Tabs(MainTab.HOME)
    val snackbarHostState = remember { SnackbarHostState() }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            OrderNotificationHelper.createChannel(context)
        }
    }

    LaunchedEffect(Unit) {
        OrderNotificationHelper.createChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !OrderNotificationHelper.hasPermission(context)) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.notificationEvents.collect { (title, message) ->
            OrderNotificationHelper.showOrderNotification(context, title, message)
        }
    }

    val requestNotifications: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp
        val isTabScreen = currentScreen is AppScreen.Tabs
        val activeTab = (currentScreen as? AppScreen.Tabs)?.tab ?: MainTab.HOME

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (isTabScreen && !useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        navDestinations.forEach { dest ->
                            val selected = activeTab == dest.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (dest.tab == MainTab.CART && cartCount > 0) {
                                                CountBadgeDot(cartCount)
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.tab.label
                                        )
                                    }
                                },
                                label = { Text(dest.tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = BrandOrange,
                                    selectedTextColor = BrandOrange,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag("nav_tab_${dest.tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize()) {
                if (isTabScreen && useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)
                    ) {
                        navDestinations.forEach { dest ->
                            val selected = activeTab == dest.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (dest.tab == MainTab.CART && cartCount > 0) {
                                                CountBadgeDot(cartCount)
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.tab.label
                                        )
                                    }
                                },
                                label = { Text(dest.tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = BrandOrange,
                                    selectedTextColor = BrandOrange,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    AnimatedContent(
                        targetState = currentScreen,
                        transitionSpec = {
                            if (targetState !is AppScreen.Tabs) {
                                (slideInHorizontally(tween(260)) { it / 3 } + fadeIn(tween(220))) togetherWith
                                    (fadeOut(tween(180)))
                            } else {
                                fadeIn(tween(200)) togetherWith
                                    (slideOutHorizontally(tween(220)) { it / 4 } + fadeOut(tween(160)))
                            }
                        },
                        label = "screen_transition"
                    ) { screen ->
                        val topStatusPadding = WindowInsets.statusBars
                        val tabContentPadding = PaddingValues(
                            top = androidx.compose.ui.platform.LocalDensity.current.run {
                                topStatusPadding.getTop(this).toDp()
                            },
                            bottom = if (useNavRail) 12.dp else innerPadding.calculateBottomPadding()
                        )
                        when (screen) {
                            is AppScreen.Tabs -> when (screen.tab) {
                                MainTab.HOME -> HomeScreen(viewModel, tabContentPadding)
                                MainTab.SEARCH -> SearchScreen(viewModel, tabContentPadding)
                                MainTab.CART -> CartScreen(viewModel, tabContentPadding)
                                MainTab.ORDERS -> OrdersScreen(viewModel, tabContentPadding)
                                MainTab.ACCOUNT -> AccountScreen(
                                    viewModel = viewModel,
                                    contentPadding = tabContentPadding,
                                    onRequestNotificationPermission = requestNotifications,
                                    onSignOut = onSignOut
                                )
                            }
                            is AppScreen.ProductDetail -> ProductDetailScreen(screen.productId, viewModel)
                            is AppScreen.Checkout -> CheckoutScreen(screen.buyNowItem, viewModel)
                            is AppScreen.OrderDetail -> OrderDetailScreen(screen.orderId, viewModel)
                            is AppScreen.OrderSuccess -> OrderSuccessScreen(
                                orderNumber = screen.orderNumber,
                                orderId = screen.orderId,
                                paymentLabel = screen.paymentLabel,
                                viewModel = viewModel
                            )
                            AppScreen.AdminPanel -> AdminPanelScreen(viewModel)
                            AppScreen.Notifications -> NotificationsScreen(viewModel)
                            AppScreen.Wishlist -> WishlistScreen(viewModel)
                        }
                    }
                }
            }
        }
    }
}
