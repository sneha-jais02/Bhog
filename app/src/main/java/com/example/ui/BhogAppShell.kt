package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.BhogOpsRepository
import com.example.data.BhogRepository
import com.example.data.Order
import com.example.data.OrderStatus
import com.example.data.UiState
import com.example.data.UserRole
import com.example.ui.auth.signOutFromBhog
import com.example.ui.screens.AccountScreen
import com.example.ui.screens.CartCheckoutScreen
import com.example.ui.screens.CreateTicketDialog
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OrderTrackingDetailScreen
import com.example.ui.screens.OrdersListScreen
import com.example.ui.screens.ProductDetailScreen
import com.example.ui.screens.RoleWorkspaceScreen
import com.example.ui.screens.SubscriptionsWalletScreen
import com.example.ui.theme.BhogTheme
import com.google.firebase.firestore.FirebaseFirestore

@Composable
fun BhogAuthenticatedShell(
    currentUserId: String,
    userEmail: String,
    userDisplayName: String,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: BhogViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                BhogViewModel(
                    repository = BhogRepository(db),
                    opsRepository = BhogOpsRepository(db),
                    currentUserId = currentUserId,
                    userEmail = userEmail,
                    userDisplayName = userDisplayName,
                )
            }
        },
    )

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val screen by viewModel.screen.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val allProducts by viewModel.products.collectAsStateWithLifecycle()
    val filteredProducts by viewModel.filteredProducts.collectAsStateWithLifecycle()
    val selectedCategoryId by viewModel.selectedCategoryId.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val currentRole by viewModel.currentRole.collectAsStateWithLifecycle()
    val addresses by viewModel.addresses.collectAsStateWithLifecycle()
    val activeAddress by viewModel.activeAddress.collectAsStateWithLifecycle()
    val selectedSlot by viewModel.selectedSlot.collectAsStateWithLifecycle()
    val cart by viewModel.cart.collectAsStateWithLifecycle()
    val cartCount by viewModel.cartCount.collectAsStateWithLifecycle()
    val cartSubtotal by viewModel.cartSubtotalPaise.collectAsStateWithLifecycle()
    val ordersState by viewModel.customerOrders.collectAsStateWithLifecycle()
    val trackingEvents by viewModel.trackingEvents.collectAsStateWithLifecycle()
    val subscriptions by viewModel.subscriptions.collectAsStateWithLifecycle()
    val walletTransactions by viewModel.walletTransactions.collectAsStateWithLifecycle()
    val customerTickets by viewModel.customerTickets.collectAsStateWithLifecycle()
    val opsOrders by viewModel.opsOrders.collectAsStateWithLifecycle()
    val opsSubscriptions by viewModel.opsSubscriptions.collectAsStateWithLifecycle()
    val opsTickets by viewModel.opsTickets.collectAsStateWithLifecycle()
    val opsUsers by viewModel.opsUsers.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var ticketForOrder by remember { mutableStateOf<Order?>(null) }
    var hasAutoRoutedStaff by remember(currentUserId) { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(currentRole) {
        if (!hasAutoRoutedStaff && currentRole in listOf(UserRole.DELIVERY, UserRole.VENDOR, UserRole.SUPPORT)) {
            hasAutoRoutedStaff = true
            viewModel.openRoleWorkspace(currentRole)
        }
    }

    val activeOrder = remember(ordersState) {
        (ordersState as? UiState.Success)?.data?.firstOrNull {
            it.parsedStatus !in listOf(OrderStatus.DELIVERED, OrderStatus.CANCELLED, OrderStatus.FAILED)
        }
    }

    BhogTheme(themePreset = settings.parsedTheme) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp
            val isTabScreen = screen is BhogScreen.Tab
            val currentTab = (screen as? BhogScreen.Tab)?.tab

            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = if (isTabScreen) WindowInsets.navigationBars else WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    if (isTabScreen && !useRail) {
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                            BhogTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                val icon = when (tab) {
                                    BhogTab.HOME -> if (selected) Icons.Rounded.Home else Icons.Outlined.Home
                                    BhogTab.SUBSCRIPTIONS -> if (selected) Icons.Rounded.AutoAwesome else Icons.Outlined.AutoAwesome
                                    BhogTab.ORDERS -> if (selected) Icons.Rounded.LocalShipping else Icons.Outlined.LocalShipping
                                    BhogTab.ACCOUNT -> if (selected) Icons.Rounded.Person else Icons.Outlined.Person
                                }
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(tab) },
                                    icon = { Icon(icon, contentDescription = tab.label) },
                                    label = { Text(tab.label) },
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (isTabScreen && useRail) {
                        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                            BhogTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                val icon = when (tab) {
                                    BhogTab.HOME -> if (selected) Icons.Rounded.Home else Icons.Outlined.Home
                                    BhogTab.SUBSCRIPTIONS -> if (selected) Icons.Rounded.AutoAwesome else Icons.Outlined.AutoAwesome
                                    BhogTab.ORDERS -> if (selected) Icons.Rounded.LocalShipping else Icons.Outlined.LocalShipping
                                    BhogTab.ACCOUNT -> if (selected) Icons.Rounded.Person else Icons.Outlined.Person
                                }
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(tab) },
                                    icon = { Icon(icon, contentDescription = tab.label) },
                                    label = { Text(tab.label) },
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        when (val current = screen) {
                            is BhogScreen.Tab -> when (current.tab) {
                                BhogTab.HOME -> HomeScreen(
                                    settings = settings,
                                    categories = categories,
                                    products = filteredProducts,
                                    selectedCategoryId = selectedCategoryId,
                                    searchQuery = searchQuery,
                                    activeAddress = activeAddress,
                                    selectedSlot = selectedSlot,
                                    cart = cart,
                                    cartCount = cartCount,
                                    activeOrder = activeOrder,
                                    onSearchChange = viewModel::onSearchQueryChange,
                                    onCategoryClick = viewModel::selectCategory,
                                    onProductClick = { viewModel.openProduct(it.id) },
                                    onAddToCart = { viewModel.addToCart(it, 1) },
                                    onUpdateCartQty = viewModel::updateCartQuantity,
                                    onCartClick = viewModel::openCart,
                                    onAddressClick = { viewModel.selectTab(BhogTab.ACCOUNT) },
                                    onSubscribeBannerClick = { viewModel.selectTab(BhogTab.SUBSCRIPTIONS) },
                                    onTrackOrderClick = viewModel::openOrderTracking,
                                )
                                BhogTab.SUBSCRIPTIONS -> SubscriptionsWalletScreen(
                                    subscriptions = subscriptions,
                                    walletBalancePaise = userProfile?.walletBalancePaise ?: 0L,
                                    transactions = walletTransactions,
                                    deliverySlots = settings.deliverySlots,
                                    addresses = addresses,
                                    isLiveKeyConfigured = viewModel.isLivePaymentKeyConfigured,
                                    isBusy = isBusy,
                                    onTogglePause = viewModel::toggleSubscriptionPause,
                                    onSkipTomorrow = viewModel::skipTomorrow,
                                    onCancelSubscription = viewModel::cancelSubscription,
                                    onSlotChange = viewModel::updateSubscriptionSlot,
                                    onEditSubscription = viewModel::updateSubscriptionDetails,
                                    onTopUpWallet = viewModel::topUpWallet,
                                    onBrowseProducts = { viewModel.selectTab(BhogTab.HOME) },
                                )
                                BhogTab.ORDERS -> OrdersListScreen(
                                    ordersState = ordersState,
                                    onOrderClick = { viewModel.openOrderTracking(it.id) },
                                    onBrowseClick = { viewModel.selectTab(BhogTab.HOME) },
                                )
                                BhogTab.ACCOUNT -> AccountScreen(
                                    profile = userProfile,
                                    currentRole = currentRole,
                                    settings = settings,
                                    addresses = addresses,
                                    subscriptions = subscriptions,
                                    tickets = customerTickets,
                                    onUpdateProfile = viewModel::updateProfile,
                                    onSaveAddress = viewModel::saveAddress,
                                    onDeleteAddress = viewModel::deleteAddress,
                                    onTogglePauseSubscription = viewModel::toggleSubscriptionPause,
                                    onCancelSubscription = viewModel::cancelSubscription,
                                    onManageSubscriptions = { viewModel.selectTab(BhogTab.SUBSCRIPTIONS) },
                                    onCreateTicket = viewModel::createTicket,
                                    onOpenWorkspace = viewModel::openRoleWorkspace,
                                    onSignOut = {
                                        signOutFromBhog(credentialManager, scope)
                                    },
                                )
                            }
                            is BhogScreen.ProductDetail -> {
                                val product = allProducts.firstOrNull { it.id == current.productId }
                                if (product != null) {
                                    ProductDetailScreen(
                                        product = product,
                                        relatedProducts = allProducts.filter { it.id != product.id && it.categoryId == product.categoryId }.ifEmpty {
                                            allProducts.filter { it.id != product.id }.take(4)
                                        },
                                        deliverySlots = settings.deliverySlots,
                                        addresses = addresses,
                                        activeAddress = activeAddress,
                                        walletBalancePaise = userProfile?.walletBalancePaise ?: 0L,
                                        servicePincodes = settings.servicePincodes,
                                        isLiveKeyConfigured = viewModel.isLivePaymentKeyConfigured,
                                        isBusy = isBusy,
                                        onBack = { viewModel.navigateBackToTab(BhogTab.HOME) },
                                        onAddToCart = { p, q ->
                                            viewModel.addToCart(p, q)
                                            viewModel.openCart()
                                        },
                                        onSaveAddress = viewModel::saveAddress,
                                        onStartSubscription = viewModel::startSubscription,
                                        onRelatedClick = { viewModel.openProduct(it.id) },
                                    )
                                } else {
                                    LaunchedEffect(current.productId) {
                                        viewModel.navigateBackToTab(BhogTab.HOME)
                                    }
                                }
                            }
                            BhogScreen.CartCheckout -> CartCheckoutScreen(
                                cart = cart,
                                subtotalPaise = cartSubtotal,
                                walletBalancePaise = userProfile?.walletBalancePaise ?: 0L,
                                addresses = addresses,
                                activeAddress = activeAddress,
                                settings = settings,
                                selectedSlot = selectedSlot,
                                isLiveKeyConfigured = viewModel.isLivePaymentKeyConfigured,
                                isBusy = isBusy,
                                onBack = { viewModel.navigateBackToTab(BhogTab.HOME) },
                                onSlotSelected = viewModel::selectSlot,
                                onUpdateQty = viewModel::updateCartQuantity,
                                onSaveAddress = viewModel::saveAddress,
                                onJoinWaitlist = viewModel::joinWaitlist,
                                onPlaceOrder = viewModel::placeOrder,
                            )
                            is BhogScreen.OrderTracking -> {
                                val allCustOrders = (ordersState as? UiState.Success)?.data.orEmpty()
                                val order = allCustOrders.firstOrNull { it.id == current.orderId }
                                    ?: opsOrders.firstOrNull { it.id == current.orderId }
                                if (order != null) {
                                    OrderTrackingDetailScreen(
                                        order = order,
                                        events = trackingEvents,
                                        onBack = { viewModel.navigateBackToTab(BhogTab.ORDERS) },
                                        onCancelOrder = viewModel::cancelOrder,
                                        onRateOrder = viewModel::rateOrder,
                                        onRaiseTicket = { ticketForOrder = it },
                                    )
                                } else {
                                    OrdersListScreen(
                                        ordersState = ordersState,
                                        onOrderClick = { viewModel.openOrderTracking(it.id) },
                                        onBrowseClick = { viewModel.selectTab(BhogTab.HOME) },
                                    )
                                }
                            }
                            is BhogScreen.RoleWorkspace -> {
                                val authorized = currentRole == UserRole.ADMIN || currentRole == current.role
                                if (authorized) {
                                    RoleWorkspaceScreen(
                                        role = current.role,
                                        currentUserId = currentUserId,
                                        currentUserRole = currentRole,
                                        userProfile = userProfile,
                                        settings = settings,
                                        categories = categories,
                                        products = allProducts,
                                        orders = opsOrders,
                                        subscriptions = opsSubscriptions,
                                        tickets = opsTickets,
                                        users = opsUsers,
                                        isBusy = isBusy,
                                        onBack = { viewModel.navigateBackToTab(BhogTab.ACCOUNT) },
                                        onThemeSelect = viewModel::updateThemePreset,
                                        onSaveSettings = viewModel::saveSiteSettings,
                                        onSaveCategory = viewModel::saveCategory,
                                        onDeleteCategory = viewModel::deleteCategory,
                                        onSaveProduct = viewModel::saveVendorProduct,
                                        onDeleteProduct = viewModel::deleteProduct,
                                        onAdvanceOrder = viewModel::advanceOrderStatus,
                                        onRescheduleOrder = viewModel::rescheduleOrder,
                                        onCreditWallet = viewModel::creditCustomerWallet,
                                        onResolveTicket = viewModel::resolveTicket,
                                        onUpdateUserRole = viewModel::updateUserRole,
                                        onRunNightlyCycle = viewModel::runNightlyCycle,
                                        onSwitchWorkspace = viewModel::openRoleWorkspace,
                                        onOpenCustomerStore = { viewModel.navigateBackToTab(BhogTab.HOME) },
                                    )
                                } else {
                                    LaunchedEffect(current.role, currentRole) {
                                        viewModel.navigateBackToTab(BhogTab.ACCOUNT)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        ticketForOrder?.let { ord ->
            CreateTicketDialog(
                initialOrderId = ord.id,
                onDismiss = { ticketForOrder = null },
                onSubmit = { orderId, cat, subj, desc ->
                    viewModel.createTicket(orderId, cat, subj, desc) {
                        ticketForOrder = null
                    }
                },
            )
        }
    }
}
