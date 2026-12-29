package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Address
import com.example.data.BhogOpsRepository
import com.example.data.BhogRepository
import com.example.data.BOOTSTRAPPED_ADMIN_EMAIL
import com.example.data.BrandThemePreset
import com.example.data.CartItem
import com.example.data.Category
import com.example.data.Order
import com.example.data.OrderEvent
import com.example.data.OrderStatus
import com.example.data.PaymentMethod
import com.example.data.PaymentRequest
import com.example.data.Product
import com.example.data.SeedData
import com.example.data.SiteSettings
import com.example.data.ALL_WEEKDAYS
import com.example.data.SmartSearchEngine
import com.example.data.Subscription
import com.example.data.SubscriptionFrequency
import com.example.data.SubscriptionStatus
import com.example.data.SupportTicket
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.UserRole
import com.example.data.WalletTransaction
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class BhogTab(val label: String) {
    HOME("Home"),
    SUBSCRIPTIONS("Subscribe"),
    ORDERS("Track"),
    ACCOUNT("Account"),
}

sealed interface BhogScreen {
    data class Tab(val tab: BhogTab) : BhogScreen
    data class ProductDetail(val productId: String) : BhogScreen
    data object CartCheckout : BhogScreen
    data class OrderTracking(val orderId: String) : BhogScreen
    data class RoleWorkspace(val role: UserRole) : BhogScreen
}

@OptIn(ExperimentalCoroutinesApi::class)
class BhogViewModel(
    private val repository: BhogRepository,
    private val opsRepository: BhogOpsRepository,
    val currentUserId: String,
    private val userEmail: String,
    private val userDisplayName: String,
) : ViewModel() {

    private val _screen = MutableStateFlow<BhogScreen>(BhogScreen.Tab(BhogTab.HOME))
    val screen: StateFlow<BhogScreen> = _screen.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategoryId = MutableStateFlow<String?>(null)
    val selectedCategoryId: StateFlow<String?> = _selectedCategoryId.asStateFlow()

    private val _selectedSlot = MutableStateFlow("6–7 AM")
    val selectedSlot: StateFlow<String> = _selectedSlot.asStateFlow()

    private val _cart = MutableStateFlow<List<CartItem>>(emptyList())
    val cart: StateFlow<List<CartItem>> = _cart.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    private val _trackingOrderId = MutableStateFlow<String?>(null)

    val isLivePaymentKeyConfigured: Boolean
        get() = repository.paymentGateway.isLiveKeyConfigured

    private fun <T> Flow<T>.toSafeState(initial: T, tag: String): StateFlow<T> =
        catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            Log.w("BhogVM", "Stream fallback for $tag", fsError ?: error)
            emit(initial)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), initial)

    private fun <T> Flow<T>.toUiState(tag: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val root = fsError ?: error
                Log.w("BhogVM", "Stream error for $tag", root)
                emit(UiState.Error(root.message ?: "Unable to sync $tag"))
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val settings: StateFlow<SiteSettings> =
        repository.observeSettings(currentUserId).toSafeState(SeedData.defaultSettings, "settings")

    val categories: StateFlow<List<Category>> =
        repository.observeCategories(currentUserId).toSafeState(SeedData.defaultCategories, "categories")

    val products: StateFlow<List<Product>> =
        repository.observeProducts(currentUserId).toSafeState(SeedData.defaultProducts("bhog_sanctuary"), "products")

    val userProfile: StateFlow<UserProfile?> =
        repository.observeUserProfile(currentUserId).toSafeState(null, "profile")

    val addresses: StateFlow<List<Address>> =
        repository.observeAddresses(currentUserId).toSafeState(emptyList(), "addresses")

    val walletTransactions: StateFlow<List<WalletTransaction>> =
        repository.observeWalletTransactions(currentUserId).toSafeState(emptyList(), "wallet_tx")

    val customerOrders: StateFlow<UiState<List<Order>>> =
        repository.observeCustomerOrders(currentUserId).toUiState("orders")

    val subscriptions: StateFlow<List<Subscription>> =
        repository.observeCustomerSubscriptions(currentUserId).toSafeState(emptyList(), "subscriptions")

    val customerTickets: StateFlow<List<SupportTicket>> =
        repository.observeCustomerTickets(currentUserId).toSafeState(emptyList(), "tickets")

    val trackingEvents: StateFlow<List<OrderEvent>> =
        _trackingOrderId.flatMapLatest { orderId ->
            if (orderId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeOrderEvents(currentUserId, orderId)
        }.toSafeState(emptyList(), "order_events")

    private val effectiveRole: Flow<UserRole> = userProfile.map { profile ->
        if (userEmail.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)) {
            UserRole.ADMIN
        } else {
            profile?.parsedRole ?: UserRole.CUSTOMER
        }
    }.distinctUntilChanged()

    val currentRole: StateFlow<UserRole> = effectiveRole
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UserRole.CUSTOMER)

    val opsOrders: StateFlow<List<Order>> = effectiveRole.flatMapLatest { role ->
        if (role != UserRole.CUSTOMER) opsRepository.observeAllOrders(currentUserId)
        else flowOf(emptyList())
    }.toSafeState(emptyList(), "ops_orders")

    val opsSubscriptions: StateFlow<List<Subscription>> = effectiveRole.flatMapLatest { role ->
        if (role == UserRole.ADMIN || role == UserRole.SUPPORT || role == UserRole.DELIVERY) {
            opsRepository.observeAllSubscriptions(currentUserId)
        } else flowOf(emptyList())
    }.toSafeState(emptyList(), "ops_subs")

    val opsTickets: StateFlow<List<SupportTicket>> = effectiveRole.flatMapLatest { role ->
        if (role == UserRole.ADMIN || role == UserRole.SUPPORT) opsRepository.observeAllTickets(currentUserId)
        else flowOf(emptyList())
    }.toSafeState(emptyList(), "ops_tickets")

    val opsUsers: StateFlow<List<UserProfile>> = effectiveRole.flatMapLatest { role ->
        if (role == UserRole.ADMIN || role == UserRole.SUPPORT) opsRepository.observeAllUsers(currentUserId)
        else flowOf(emptyList())
    }.toSafeState(emptyList(), "ops_users")

    val filteredProducts: StateFlow<List<Product>> = combine(
        products,
        _selectedCategoryId,
        _searchQuery,
    ) { allProducts, catId, query ->
        val byCat = if (catId == null) allProducts else allProducts.filter { it.categoryId == catId }
        SmartSearchEngine.search(byCat, query)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), SeedData.defaultProducts("bhog_sanctuary"))

    val activeAddress: StateFlow<Address?> = combine(addresses, userProfile) { list, profile ->
        list.firstOrNull { it.id == profile?.activeAddressId } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val cartCount: StateFlow<Int> = _cart
        .map { list -> list.sumOf { it.quantity } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0)

    val cartSubtotalPaise: StateFlow<Long> = _cart
        .map { list -> list.sumOf { it.lineTotalPaise } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0L)

    init {
        viewModelScope.launch {
            val profileResult = repository.ensureUserProfile(userDisplayName, userEmail)
            profileResult.onSuccess { profile ->
                if (profile.parsedRole == UserRole.ADMIN || userEmail.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)) {
                    opsRepository.seedInitialCatalogIfNeeded(currentUserId)
                }
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Could not initialize profile")
            }
        }
    }

    // --- Navigation ---

    fun selectTab(tab: BhogTab) {
        _screen.value = BhogScreen.Tab(tab)
    }

    fun openProduct(productId: String) {
        _screen.value = BhogScreen.ProductDetail(productId)
    }

    fun openCart() {
        _screen.value = BhogScreen.CartCheckout
    }

    fun openOrderTracking(orderId: String) {
        _trackingOrderId.value = orderId
        _screen.value = BhogScreen.OrderTracking(orderId)
    }

    fun openRoleWorkspace(role: UserRole) {
        _screen.value = BhogScreen.RoleWorkspace(role)
    }

    fun navigateBackToTab(defaultTab: BhogTab = BhogTab.HOME) {
        _screen.value = BhogScreen.Tab(defaultTab)
    }

    // --- Storefront Controls ---

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun selectCategory(categoryId: String?) {
        _selectedCategoryId.value = if (_selectedCategoryId.value == categoryId) null else categoryId
    }

    fun selectSlot(slot: String) {
        _selectedSlot.value = slot
    }

    fun addToCart(product: Product, quantity: Int = 1) {
        val current = _cart.value.toMutableList()
        val idx = current.indexOfFirst { it.product.id == product.id }
        if (idx >= 0) {
            val existing = current[idx]
            current[idx] = existing.copy(quantity = (existing.quantity + quantity).coerceAtMost(20))
        } else {
            current.add(CartItem(product = product, quantity = quantity.coerceIn(1, 20)))
        }
        _cart.value = current
        _messages.tryEmit("Added ${product.name} to cart")
    }

    fun updateCartQuantity(productId: String, newQty: Int) {
        val current = _cart.value.toMutableList()
        if (newQty <= 0) {
            current.removeAll { it.product.id == productId }
        } else {
            val idx = current.indexOfFirst { it.product.id == productId }
            if (idx >= 0) current[idx] = current[idx].copy(quantity = newQty.coerceAtMost(20))
        }
        _cart.value = current
    }

    // --- Customer Mutations ---

    fun saveAddress(
        label: String,
        flatLine: String,
        landmark: String,
        area: String,
        pincode: String,
        deliveryNote: String,
        onDone: (Boolean) -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveAddress(label, flatLine, landmark, area, pincode, deliveryNote)
            _isBusy.value = false
            result.onSuccess {
                _messages.tryEmit("Delivery address saved")
                onDone(true)
            }.onFailure {
                _messages.tryEmit(it.message ?: "Failed to save address")
                onDone(false)
            }
        }
    }

    fun deleteAddress(addressId: String) {
        viewModelScope.launch {
            repository.deleteAddress(addressId)
                .onSuccess { _messages.tryEmit("Address removed") }
                .onFailure { _messages.tryEmit(it.message ?: "Failed to remove address") }
        }
    }

    fun joinWaitlist(pincode: String, area: String, phone: String) {
        viewModelScope.launch {
            repository.joinWaitlist(pincode, area, phone)
                .onSuccess { _messages.tryEmit("Added! We will notify you when Bhog reaches $pincode.") }
                .onFailure { _messages.tryEmit(it.message ?: "Could not save waitlist request") }
        }
    }

    fun updateProfile(name: String, phone: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateProfile(name, phone)
            _isBusy.value = false
            res.onSuccess {
                _messages.tryEmit("Profile updated")
                onDone()
            }.onFailure { _messages.tryEmit(it.message ?: "Could not update profile") }
        }
    }

    fun topUpWallet(
        amountPaise: Long,
        method: PaymentMethod,
        upiId: String?,
        cardLast4: String?,
        bankName: String?,
        onDone: (Boolean) -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.topUpWallet(
                amountPaise = amountPaise,
                paymentRequest = PaymentRequest(
                    amountPaise = amountPaise,
                    method = method,
                    purposeLabel = "Bhog Wallet top-up",
                    upiId = upiId,
                    cardLast4 = cardLast4,
                    bankName = bankName,
                ),
            )
            _isBusy.value = false
            res.onSuccess { receipt ->
                _messages.tryEmit("Wallet topped up · Ref ${receipt.paymentRef}")
                onDone(true)
            }.onFailure {
                _messages.tryEmit(it.message ?: "Top-up failed")
                onDone(false)
            }
        }
    }

    fun placeOrder(
        address: Address,
        slot: String,
        method: PaymentMethod,
        upiId: String?,
        cardLast4: String?,
        bankName: String?,
    ) {
        val profile = userProfile.value ?: UserProfile(
            userId = currentUserId,
            displayName = userDisplayName,
            email = userEmail,
        )
        val cartSnapshot = _cart.value
        val total = cartSnapshot.sumOf { it.lineTotalPaise }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.placeOrder(
                profile = profile,
                cart = cartSnapshot,
                address = address,
                slot = slot,
                paymentRequest = PaymentRequest(
                    amountPaise = total,
                    method = method,
                    purposeLabel = "Bhog Morning Order",
                    upiId = upiId,
                    cardLast4 = cardLast4,
                    bankName = bankName,
                ),
                deliveryFeePaise = 0L,
            )
            _isBusy.value = false
            res.onSuccess { order ->
                _cart.value = emptyList()
                _messages.tryEmit("Order confirmed! Tracking live updates.")
                openOrderTracking(order.id)
            }.onFailure {
                _messages.tryEmit(it.message ?: "Checkout failed")
            }
        }
    }

    fun cancelOrder(order: Order) {
        viewModelScope.launch {
            val actor = userProfile.value?.displayName ?: userDisplayName
            repository.cancelOrder(order, actor)
                .onSuccess { _messages.tryEmit("Order cancelled") }
                .onFailure { _messages.tryEmit(it.message ?: "Could not cancel order") }
        }
    }

    fun rateOrder(orderId: String, stars: Int) {
        viewModelScope.launch {
            repository.rateOrder(orderId, stars)
                .onSuccess { _messages.tryEmit("Thank you for rating your morning delivery!") }
                .onFailure { _messages.tryEmit(it.message ?: "Could not save rating") }
        }
    }

    fun startSubscription(
        product: Product,
        quantity: Int,
        slot: String,
        address: Address,
        frequency: SubscriptionFrequency = SubscriptionFrequency.DAILY,
        deliveryDays: List<String> = ALL_WEEKDAYS,
        paymentMethod: PaymentMethod = PaymentMethod.WALLET,
        upiId: String? = null,
        cardLast4: String? = null,
        bankName: String? = null,
        onDone: (Boolean) -> Unit = {},
    ) {
        val profile = userProfile.value ?: UserProfile(
            userId = currentUserId,
            displayName = userDisplayName,
            email = userEmail,
        )
        val firstDropTotal = product.pricePaise * quantity.coerceIn(1, 20)
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createSubscription(
                profile = profile,
                product = product,
                quantity = quantity,
                slot = slot,
                address = address,
                frequency = frequency,
                deliveryDays = deliveryDays,
                paymentRequest = PaymentRequest(
                    amountPaise = firstDropTotal,
                    method = paymentMethod,
                    purposeLabel = "Bhog ${frequency.label} Subscription",
                    upiId = upiId,
                    cardLast4 = cardLast4,
                    bankName = bankName,
                ),
            )
            _isBusy.value = false
            res.onSuccess { (sub, firstOrder) ->
                _messages.tryEmit("${sub.scheduleSummary()} plan is LIVE! Tracking first delivery.")
                onDone(true)
                openOrderTracking(firstOrder.id)
            }.onFailure {
                _messages.tryEmit(it.message ?: "Could not start subscription")
                onDone(false)
            }
        }
    }

    fun updateSubscriptionDetails(
        subId: String,
        quantity: Int,
        slot: String,
        frequency: SubscriptionFrequency,
        deliveryDays: List<String>,
        address: Address?,
        onDone: (Boolean) -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateSubscriptionDetails(subId, quantity, slot, frequency, deliveryDays, address)
            _isBusy.value = false
            res.onSuccess {
                _messages.tryEmit("Subscription plan updated")
                onDone(true)
            }.onFailure {
                _messages.tryEmit(it.message ?: "Could not update subscription")
                onDone(false)
            }
        }
    }

    fun toggleSubscriptionPause(sub: Subscription) {
        val next = if (sub.parsedStatus == SubscriptionStatus.PAUSED) SubscriptionStatus.ACTIVE else SubscriptionStatus.PAUSED
        viewModelScope.launch {
            repository.setSubscriptionStatus(sub.id, next)
                .onSuccess { _messages.tryEmit("Subscription ${next.label.lowercase()}") }
                .onFailure { _messages.tryEmit(it.message ?: "Could not update subscription") }
        }
    }

    fun cancelSubscription(sub: Subscription) {
        viewModelScope.launch {
            repository.setSubscriptionStatus(sub.id, SubscriptionStatus.CANCELLED)
                .onSuccess { _messages.tryEmit("Subscription cancelled") }
                .onFailure { _messages.tryEmit(it.message ?: "Could not cancel subscription") }
        }
    }

    fun skipTomorrow(sub: Subscription) {
        viewModelScope.launch {
            repository.toggleSkipTomorrow(sub)
                .onSuccess { skipped ->
                    _messages.tryEmit(if (skipped) "Tomorrow skipped! No deduction." else "Tomorrow restored.")
                }
                .onFailure { _messages.tryEmit(it.message ?: "Could not update tomorrow") }
        }
    }

    fun updateSubscriptionSlot(subId: String, slot: String) {
        viewModelScope.launch {
            repository.updateSubscriptionSlot(subId, slot)
                .onSuccess { _messages.tryEmit("Morning slot updated to $slot") }
                .onFailure { _messages.tryEmit(it.message ?: "Could not update slot") }
        }
    }

    fun createTicket(orderId: String, category: String, subject: String, description: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val name = userProfile.value?.displayName ?: userDisplayName
            val res = repository.createSupportTicket(name, orderId, category, subject, description)
            _isBusy.value = false
            res.onSuccess {
                _messages.tryEmit("Support ticket submitted")
                onDone()
            }.onFailure { _messages.tryEmit(it.message ?: "Failed to submit ticket") }
        }
    }

    // --- Staff & Admin Actions ---

    fun updateThemePreset(preset: BrandThemePreset) {
        val updated = settings.value.copy(themePreset = preset.name)
        viewModelScope.launch {
            opsRepository.updateSiteSettings(updated)
                .onSuccess { _messages.tryEmit("Brand theme switched to ${preset.label}") }
                .onFailure { _messages.tryEmit(it.message ?: "Only Admin can update theme") }
        }
    }

    fun saveSiteSettings(newSettings: SiteSettings) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = opsRepository.updateSiteSettings(newSettings)
            _isBusy.value = false
            res.onSuccess { _messages.tryEmit("Store settings saved live") }
                .onFailure { _messages.tryEmit(it.message ?: "Could not save settings") }
        }
    }

    fun saveCategory(
        categoryId: String?,
        name: String,
        iconKey: String,
        imageKey: String,
        sortOrder: Long,
        active: Boolean,
        onDone: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = opsRepository.saveCategory(categoryId, name, iconKey, imageKey, sortOrder, active)
            _isBusy.value = false
            res.onSuccess {
                _messages.tryEmit("Category saved")
                onDone()
            }.onFailure { _messages.tryEmit(it.message ?: "Could not save category") }
        }
    }

    fun deleteCategory(categoryId: String) {
        viewModelScope.launch {
            opsRepository.deleteCategory(categoryId)
                .onSuccess { _messages.tryEmit("Category removed") }
                .onFailure { _messages.tryEmit(it.message ?: "Could not remove category") }
        }
    }

    fun saveVendorProduct(
        productId: String?,
        name: String,
        description: String,
        category: Category,
        priceRupees: Double,
        unit: String,
        imageKey: String,
        keywords: String,
        templeOrigin: String,
        stockQty: Long,
        subscribable: Boolean,
        active: Boolean = true,
        onDone: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val vendorName = userProfile.value?.displayName ?: "Bhog Sanctuary"
            val res = opsRepository.saveProduct(
                productId = productId,
                name = name,
                description = description,
                category = category,
                pricePaise = (priceRupees * 100).toLong(),
                unit = unit,
                imageKey = imageKey,
                keywords = keywords,
                templeOrigin = templeOrigin,
                stockQty = stockQty,
                subscribable = subscribable,
                vendorId = currentUserId,
                vendorName = vendorName,
                active = active,
            )
            _isBusy.value = false
            res.onSuccess {
                _messages.tryEmit("Product saved to live catalog")
                onDone()
            }.onFailure { _messages.tryEmit(it.message ?: "Could not save product") }
        }
    }

    fun deleteProduct(productId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = opsRepository.deleteProduct(productId)
            _isBusy.value = false
            res.onSuccess {
                _messages.tryEmit("Product deleted")
                onDone()
            }.onFailure { _messages.tryEmit(it.message ?: "Could not delete product") }
        }
    }

    fun advanceOrderStatus(
        order: Order,
        newStatus: OrderStatus,
        etaLabel: String,
        note: String,
    ) {
        viewModelScope.launch {
            val actorProfile = userProfile.value
            val actorName = actorProfile?.displayName ?: userDisplayName
            val role = currentRole.value
            val isDeliveryMove = newStatus == OrderStatus.OUT_FOR_DELIVERY || newStatus == OrderStatus.DELIVERED || newStatus == OrderStatus.FAILED
            opsRepository.advanceOrderStatus(
                order = order,
                newStatus = newStatus,
                actorName = actorName,
                actorRole = role,
                etaLabel = etaLabel,
                note = note,
                partnerId = if (isDeliveryMove) currentUserId else null,
                partnerName = if (isDeliveryMove) actorName else null,
                partnerPhone = if (isDeliveryMove) actorProfile?.phone else null,
            ).onSuccess {
                _messages.tryEmit("Order updated to ${newStatus.label}")
            }.onFailure {
                _messages.tryEmit(it.message ?: "Could not update order status")
            }
        }
    }

    fun rescheduleOrder(order: Order, newSlot: String, note: String) {
        viewModelScope.launch {
            val agent = userProfile.value?.displayName ?: userDisplayName
            opsRepository.rescheduleOrder(
                order = order,
                newSlot = newSlot,
                etaLabel = "Rescheduled to $newSlot",
                agentName = agent,
                actorRole = currentRole.value,
                note = note,
            ).onSuccess {
                _messages.tryEmit("Delivery rescheduled to $newSlot")
            }.onFailure {
                _messages.tryEmit(it.message ?: "Could not reschedule delivery")
            }
        }
    }

    fun creditCustomerWallet(targetUserId: String, amountPaise: Long, reason: String, orderId: String? = null) {
        viewModelScope.launch {
            opsRepository.creditCustomerWallet(targetUserId, amountPaise, reason, orderId)
                .onSuccess { _messages.tryEmit("Wallet credit issued") }
                .onFailure { _messages.tryEmit(it.message ?: "Could not credit wallet") }
        }
    }

    fun resolveTicket(ticket: SupportTicket, note: String, refundPaise: Long) {
        viewModelScope.launch {
            val agent = userProfile.value?.displayName ?: userDisplayName
            opsRepository.resolveOrRefundTicket(ticket, agent, note, refundPaise)
                .onSuccess {
                    val msg = if (refundPaise > 0L) "Refund credited to customer wallet" else "Ticket resolved"
                    _messages.tryEmit(msg)
                }
                .onFailure { _messages.tryEmit(it.message ?: "Could not update ticket") }
        }
    }

    fun updateUserRole(targetUid: String, newRole: UserRole) {
        if (targetUid == currentUserId) {
            _messages.tryEmit("Admin cannot change its own role. Use the role switchers to access all workspaces.")
            return
        }
        if (newRole == UserRole.ADMIN) {
            _messages.tryEmit("Admin role cannot be assigned from the dashboard.")
            return
        }
        viewModelScope.launch {
            opsRepository.updateUserRole(targetUid, newRole, currentUserId)
                .onSuccess { _messages.tryEmit("Role updated to ${newRole.label}") }
                .onFailure { _messages.tryEmit(it.message ?: "Could not update role") }
        }
    }

    fun runNightlyCycle() {
        viewModelScope.launch {
            _isBusy.value = true
            val res = opsRepository.runNightlySubscriptionCycle(opsSubscriptions.value)
            _isBusy.value = false
            res.onSuccess { (created, held) ->
                _messages.tryEmit("Created $created morning deliveries · $held held for low wallet")
            }.onFailure { _messages.tryEmit(it.message ?: "Cycle failed") }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5000L
    }
}
