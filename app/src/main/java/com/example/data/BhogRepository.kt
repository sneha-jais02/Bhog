package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class BhogRepository(
    val db: FirebaseFirestore,
    val paymentGateway: PaymentGateway = BhogPaymentGateway(),
) {
    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")

    private fun currentUserEmail(): String = auth.currentUser?.email.orEmpty()

    private fun isBootstrappedAdmin(): Boolean =
        auth.currentUser?.let {
            it.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true) && it.isEmailVerified
        } ?: false

    private fun <T> Flow<T>.logFirestoreErrors(op: OperationType, path: String, expectedUid: String): Flow<T> =
        catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val toLog = fsError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == expectedUid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // --- Real-time Streams ---

    fun observeSettings(uid: String): Flow<SiteSettings> =
        db.collection("settings").document(SITE_SETTINGS_DOC_ID)
            .snapshots()
            .map { snap ->
                snap.toObject(SiteSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: SeedData.defaultSettings
            }
            .logFirestoreErrors(OperationType.GET, "settings/$SITE_SETTINGS_DOC_ID", uid)

    fun observeCategories(uid: String): Flow<List<Category>> =
        db.collection("categories")
            .orderBy("sortOrder", Query.Direction.ASCENDING)
            .snapshots()
            .map { snap ->
                val list = snap.toObjects(Category::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (list.isEmpty()) SeedData.defaultCategories else list.filter { it.active }
            }
            .logFirestoreErrors(OperationType.LIST, "categories", uid)

    fun observeProducts(uid: String): Flow<List<Product>> =
        db.collection("products")
            .snapshots()
            .map { snap ->
                val list = snap.toObjects(Product::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (list.isEmpty()) SeedData.defaultProducts("bhog_sanctuary") else list
            }
            .logFirestoreErrors(OperationType.LIST, "products", uid)

    fun observeUserProfile(uid: String): Flow<UserProfile?> =
        db.collection("users").document(uid)
            .snapshots()
            .map { snap ->
                snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .logFirestoreErrors(OperationType.GET, "users/$uid", uid)

    fun observeAddresses(uid: String): Flow<List<Address>> =
        db.collection("users").document(uid).collection("addresses")
            .snapshots()
            .map { snap ->
                snap.toObjects(Address::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }
            .logFirestoreErrors(OperationType.LIST, "users/$uid/addresses", uid)

    fun observeWalletTransactions(uid: String): Flow<List<WalletTransaction>> =
        db.collection("users").document(uid).collection("wallet_transactions")
            .snapshots()
            .map { snap ->
                snap.toObjects(WalletTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .logFirestoreErrors(OperationType.LIST, "users/$uid/wallet_transactions", uid)

    fun observeCustomerOrders(uid: String): Flow<List<Order>> =
        db.collection("orders")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Order::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .logFirestoreErrors(OperationType.LIST, "orders", uid)

    fun observeOrderEvents(uid: String, orderId: String): Flow<List<OrderEvent>> =
        db.collection("orders").document(orderId).collection("events")
            .snapshots()
            .map { snap ->
                snap.toObjects(OrderEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .logFirestoreErrors(OperationType.LIST, "orders/$orderId/events", uid)

    fun observeCustomerSubscriptions(uid: String): Flow<List<Subscription>> =
        db.collection("subscriptions")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Subscription::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .logFirestoreErrors(OperationType.LIST, "subscriptions", uid)

    fun observeCustomerTickets(uid: String): Flow<List<SupportTicket>> =
        db.collection("tickets")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(SupportTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .logFirestoreErrors(OperationType.LIST, "tickets", uid)

    // --- Profile Bootstrap ---

    suspend fun ensureUserProfile(displayName: String, email: String): Result<UserProfile> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (isBootstrappedAdmin() && existing != null && existing.parsedRole != UserRole.ADMIN) {
                    docRef.update(
                        mapOf(
                            "role" to UserRole.ADMIN.name,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                    return Result.success(existing.copy(role = UserRole.ADMIN.name))
                }
                return Result.success(existing ?: UserProfile(userId = uid, displayName = displayName, email = email))
            }
            val role = if (isBootstrappedAdmin()) UserRole.ADMIN.name else UserRole.CUSTOMER.name
            val safeName = displayName.ifBlank { email.substringBefore("@").ifBlank { "Devotee" } }.take(80)
            val payload = mapOf(
                "userId" to uid,
                "displayName" to safeName,
                "email" to email.take(160),
                "phone" to "",
                "role" to role,
                "walletBalancePaise" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(UserProfile(id = uid, userId = uid, displayName = safeName, email = email, role = role, walletBalancePaise = 0L))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(displayName: String, phone: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanName = displayName.trim().take(80)
        val cleanPhone = phone.trim().take(24)
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Name cannot be empty."))
        val path = "users/$uid"
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to cleanName,
                    "phone" to cleanPhone,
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

    // --- Addresses & Waitlist ---

    suspend fun saveAddress(
        label: String,
        flatLine: String,
        landmark: String,
        area: String,
        pincode: String,
        deliveryNote: String,
    ): Result<Address> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanLabel = label.trim().ifBlank { "Home" }.take(40)
        val cleanFlat = flatLine.trim().take(160)
        val cleanArea = area.trim().take(80)
        val cleanPin = pincode.trim()
        if (cleanFlat.length < 2) return Result.failure(IllegalArgumentException("Enter flat/house details."))
        if (cleanArea.length < 2) return Result.failure(IllegalArgumentException("Enter locality / area."))
        if (!Regex("^[0-9]{6}$").matches(cleanPin)) return Result.failure(IllegalArgumentException("Enter a valid 6-digit pincode."))

        val ref = db.collection("users").document(uid).collection("addresses").document()
        return try {
            val payload = mapOf(
                "userId" to uid,
                "label" to cleanLabel,
                "flatLine" to cleanFlat,
                "landmark" to landmark.trim().take(120).takeIf { it.isNotEmpty() },
                "area" to cleanArea,
                "pincode" to cleanPin,
                "deliveryNote" to deliveryNote.trim().take(200).takeIf { it.isNotEmpty() },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            val batch = db.batch()
            batch.set(ref, payload)
            batch.update(
                db.collection("users").document(uid),
                mapOf("activeAddressId" to ref.id, "updatedAt" to FieldValue.serverTimestamp()),
            )
            batch.commit().await()
            Result.success(
                Address(
                    id = ref.id,
                    userId = uid,
                    label = cleanLabel,
                    flatLine = cleanFlat,
                    landmark = landmark.trim().takeIf { it.isNotEmpty() },
                    area = cleanArea,
                    pincode = cleanPin,
                    deliveryNote = deliveryNote.trim().takeIf { it.isNotEmpty() },
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun deleteAddress(addressId: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val ref = db.collection("users").document(uid).collection("addresses").document(addressId)
        return try {
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun joinWaitlist(pincode: String, area: String, phone: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanPin = pincode.trim()
        if (!Regex("^[0-9]{6}$").matches(cleanPin)) return Result.failure(IllegalArgumentException("Enter a valid 6-digit pincode."))
        val ref = db.collection("waitlist").document()
        return try {
            ref.set(
                mapOf(
                    "userId" to uid,
                    "pincode" to cleanPin,
                    "area" to area.trim().ifBlank { "New Locality" }.take(80),
                    "phone" to phone.trim().take(24),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    // --- Wallet & Secure Checkout ---

    suspend fun topUpWallet(
        amountPaise: Long,
        paymentRequest: PaymentRequest,
    ): Result<PaymentReceipt> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (amountPaise !in 100L..1000000L) {
            return Result.failure(IllegalArgumentException("Top-up amount must be between ₹1 and ₹10,000."))
        }
        val receipt = paymentGateway.processPayment(paymentRequest.copy(amountPaise = amountPaise))
            .getOrElse { return Result.failure(it) }

        val userRef = db.collection("users").document(uid)
        val txRef = userRef.collection("wallet_transactions").document()
        return try {
            db.runTransaction { transaction ->
                val userSnap = transaction.get(userRef)
                val currentBalance = userSnap.getLong("walletBalancePaise") ?: 0L
                val newBalance = currentBalance + amountPaise
                transaction.update(
                    userRef,
                    mapOf("walletBalancePaise" to newBalance, "updatedAt" to FieldValue.serverTimestamp()),
                )
                transaction.set(
                    txRef,
                    mapOf(
                        "userId" to uid,
                        "type" to "TOPUP",
                        "amountPaise" to amountPaise,
                        "balanceAfterPaise" to newBalance,
                        "title" to if (receipt.sandboxMode) "Wallet top-up (Test mode)" else "Wallet top-up",
                        "paymentMethod" to receipt.method.name,
                        "paymentRef" to receipt.paymentRef,
                        "createdAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }.await()
            Result.success(receipt)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userRef.path)
            Result.failure(e)
        }
    }

    suspend fun placeOrder(
        profile: UserProfile,
        cart: List<CartItem>,
        address: Address,
        slot: String,
        paymentRequest: PaymentRequest,
        deliveryFeePaise: Long = 0L,
    ): Result<Order> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (cart.isEmpty()) return Result.failure(IllegalArgumentException("Your cart is empty."))
        val subtotal = cart.sumOf { it.lineTotalPaise }
        val total = subtotal + deliveryFeePaise
        val itemCount = cart.sumOf { it.quantity }.toLong()
        val summary = cart.joinToString(", ") { "${it.quantity}× ${it.product.name}" }.take(400)

        if (paymentRequest.method == PaymentMethod.WALLET && profile.walletBalancePaise < total) {
            return Result.failure(IllegalStateException("Insufficient Bhog Wallet balance. Top up or choose UPI."))
        }

        val receipt = paymentGateway.processPayment(paymentRequest.copy(amountPaise = total))
            .getOrElse { return Result.failure(it) }

        val userRef = db.collection("users").document(uid)
        val orderRef = db.collection("orders").document()
        val eventRef = orderRef.collection("events").document()
        val txRef = userRef.collection("wallet_transactions").document()
        val customerName = profile.displayName.ifBlank { currentUserEmail().substringBefore("@").ifBlank { "Devotee" } }.take(80)

        return try {
            db.runTransaction { transaction ->
                var newBalance: Long? = null
                if (receipt.method == PaymentMethod.WALLET) {
                    val userSnap = transaction.get(userRef)
                    val currentBalance = userSnap.getLong("walletBalancePaise") ?: 0L
                    if (currentBalance < total) {
                        throw IllegalStateException("Insufficient Bhog Wallet balance.")
                    }
                    newBalance = currentBalance - total
                    transaction.update(
                        userRef,
                        mapOf("walletBalancePaise" to newBalance, "updatedAt" to FieldValue.serverTimestamp()),
                    )
                }

                val orderPayload = mapOf(
                    "userId" to uid,
                    "customerName" to customerName,
                    "customerPhone" to profile.phone.take(24),
                    "addressText" to address.formattedLine().take(300),
                    "area" to address.area.take(80),
                    "pincode" to address.pincode.take(12),
                    "slot" to slot.take(40),
                    "itemsSummary" to summary,
                    "itemCount" to itemCount,
                    "subtotalPaise" to subtotal,
                    "deliveryFeePaise" to deliveryFeePaise,
                    "totalPaise" to total,
                    "paymentMethod" to receipt.method.name,
                    "paymentStatus" to receipt.paymentStatus,
                    "paymentRef" to receipt.paymentRef,
                    "orderStatus" to OrderStatus.PLACED.name,
                    "etaLabel" to "Scheduled for $slot",
                    "deliveryNote" to address.deliveryNote?.take(200),
                    "rating" to 0L,
                    "sourceType" to "ONCE",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                transaction.set(orderRef, orderPayload)

                transaction.set(
                    eventRef,
                    mapOf(
                        "orderId" to orderRef.id,
                        "status" to OrderStatus.PLACED.name,
                        "title" to "Order placed",
                        "note" to "${receipt.summary} · Ref ${receipt.paymentRef}",
                        "actorName" to customerName,
                        "actorRole" to "CUSTOMER",
                        "createdAt" to FieldValue.serverTimestamp(),
                    ),
                )

                if (newBalance != null) {
                    transaction.set(
                        txRef,
                        mapOf(
                            "userId" to uid,
                            "type" to "ORDER_PAYMENT",
                            "amountPaise" to total,
                            "balanceAfterPaise" to newBalance,
                            "title" to "Order #${orderRef.id.takeLast(5).uppercase()}",
                            "paymentMethod" to PaymentMethod.WALLET.name,
                            "paymentRef" to receipt.paymentRef,
                            "orderId" to orderRef.id,
                            "createdAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
            }.await()

            Result.success(
                Order(
                    id = orderRef.id,
                    userId = uid,
                    customerName = customerName,
                    customerPhone = profile.phone,
                    addressText = address.formattedLine(),
                    area = address.area,
                    pincode = address.pincode,
                    slot = slot,
                    itemsSummary = summary,
                    itemCount = itemCount,
                    subtotalPaise = subtotal,
                    deliveryFeePaise = deliveryFeePaise,
                    totalPaise = total,
                    paymentMethod = receipt.method.name,
                    paymentStatus = receipt.paymentStatus,
                    paymentRef = receipt.paymentRef,
                    orderStatus = OrderStatus.PLACED.name,
                    etaLabel = "Scheduled for $slot",
                    deliveryNote = address.deliveryNote,
                    sourceType = "ONCE",
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, orderRef.path)
            Result.failure(e)
        }
    }

    suspend fun cancelOrder(order: Order, actorName: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val orderRef = db.collection("orders").document(order.id)
        val eventRef = orderRef.collection("events").document()
        return try {
            val batch = db.batch()
            batch.update(
                orderRef,
                mapOf("orderStatus" to OrderStatus.CANCELLED.name, "updatedAt" to FieldValue.serverTimestamp()),
            )
            batch.set(
                eventRef,
                mapOf(
                    "orderId" to order.id,
                    "status" to OrderStatus.CANCELLED.name,
                    "title" to "Order cancelled",
                    "note" to "Cancelled by customer before packing.",
                    "actorName" to actorName.ifBlank { "Customer" }.take(80),
                    "actorRole" to if (uid == order.userId) "CUSTOMER" else "ADMIN",
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, orderRef.path)
            Result.failure(e)
        }
    }

    suspend fun rateOrder(orderId: String, rating: Int): Result<Unit> {
        try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val clamped = rating.coerceIn(1, 5).toLong()
        val orderRef = db.collection("orders").document(orderId)
        return try {
            orderRef.update(
                mapOf("rating" to clamped, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, orderRef.path)
            Result.failure(e)
        }
    }

    // --- Daily Subscriptions ---

    suspend fun createSubscription(
        profile: UserProfile,
        product: Product,
        quantity: Int,
        slot: String,
        address: Address,
        frequency: SubscriptionFrequency = SubscriptionFrequency.DAILY,
        deliveryDays: List<String> = ALL_WEEKDAYS,
        paymentRequest: PaymentRequest,
    ): Result<Pair<Subscription, Order>> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val safeQty = quantity.coerceIn(1, 20)
        val firstDropTotal = product.pricePaise * safeQty
        val normalizedDays = normalizeDeliveryDays(deliveryDays).ifEmpty { frequency.defaultDays.ifEmpty { ALL_WEEKDAYS } }
        val resolvedFreq = detectFrequencyFromDays(normalizedDays)

        if (paymentRequest.method == PaymentMethod.WALLET && profile.walletBalancePaise < firstDropTotal) {
            return Result.failure(IllegalStateException("Insufficient Bhog Wallet balance. Top up or pay via UPI."))
        }

        val receipt = paymentGateway.processPayment(paymentRequest.copy(amountPaise = firstDropTotal))
            .getOrElse { return Result.failure(it) }

        val userRef = db.collection("users").document(uid)
        val subRef = db.collection("subscriptions").document()
        val orderRef = db.collection("orders").document()
        val eventRef = orderRef.collection("events").document()
        val txRef = userRef.collection("wallet_transactions").document()
        val today = todayIso()
        val safeImageKey = product.imageKey.trim().take(240).ifBlank { "img_cat_flowers" }
        val customerName = profile.displayName.ifBlank { currentUserEmail().substringBefore("@").ifBlank { "Devotee" } }.take(80)
        val summary = "${safeQty}× ${product.name}".take(400)
        val scheduleLabel = when (resolvedFreq) {
            SubscriptionFrequency.DAILY -> "Daily"
            SubscriptionFrequency.WEEKDAYS -> "Weekdays (Mon–Fri)"
            SubscriptionFrequency.WEEKENDS -> "Weekends (Sat–Sun)"
            SubscriptionFrequency.CUSTOM -> normalizedDays.joinToString(", ") { weekdayDisplayLabel(it) }
        }

        return try {
            db.runTransaction { transaction ->
                var newBalance: Long? = null
                if (receipt.method == PaymentMethod.WALLET) {
                    val userSnap = transaction.get(userRef)
                    val currentBalance = userSnap.getLong("walletBalancePaise") ?: 0L
                    if (currentBalance < firstDropTotal) {
                        throw IllegalStateException("Insufficient Bhog Wallet balance.")
                    }
                    newBalance = currentBalance - firstDropTotal
                    transaction.update(
                        userRef,
                        mapOf("walletBalancePaise" to newBalance, "updatedAt" to FieldValue.serverTimestamp()),
                    )
                }

                val subPayload = mapOf(
                    "userId" to uid,
                    "productId" to product.id.ifBlank { "prod_item" },
                    "productName" to product.name.take(100),
                    "unit" to product.unit.take(40),
                    "imageKey" to safeImageKey,
                    "pricePaise" to product.pricePaise,
                    "quantity" to safeQty.toLong(),
                    "slot" to slot.take(40),
                    "area" to address.area.take(80),
                    "addressText" to address.formattedLine().take(300),
                    "pincode" to address.pincode.take(12),
                    "status" to SubscriptionStatus.ACTIVE.name,
                    "frequency" to resolvedFreq.name,
                    "deliveryDays" to normalizedDays,
                    "skippedDates" to emptyList<String>(),
                    "deliveredDates" to emptyList<String>(),
                    "startDate" to today,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                transaction.set(subRef, subPayload)

                val orderPayload = mapOf(
                    "userId" to uid,
                    "customerName" to customerName,
                    "customerPhone" to profile.phone.take(24),
                    "addressText" to address.formattedLine().take(300),
                    "area" to address.area.take(80),
                    "pincode" to address.pincode.take(12),
                    "slot" to slot.take(40),
                    "itemsSummary" to summary,
                    "itemCount" to safeQty.toLong(),
                    "subtotalPaise" to firstDropTotal,
                    "deliveryFeePaise" to 0L,
                    "totalPaise" to firstDropTotal,
                    "paymentMethod" to receipt.method.name,
                    "paymentStatus" to receipt.paymentStatus,
                    "paymentRef" to receipt.paymentRef,
                    "orderStatus" to OrderStatus.PLACED.name,
                    "etaLabel" to "First drop · $slot ($scheduleLabel)".take(80),
                    "deliveryNote" to address.deliveryNote?.take(200),
                    "rating" to 0L,
                    "subscriptionId" to subRef.id,
                    "sourceType" to "SUBSCRIPTION",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                transaction.set(orderRef, orderPayload)

                transaction.set(
                    eventRef,
                    mapOf(
                        "orderId" to orderRef.id,
                        "status" to OrderStatus.PLACED.name,
                        "title" to "Subscription activated",
                        "note" to "LIVE $scheduleLabel plan · First drop scheduled for $slot · ${receipt.summary}".take(240),
                        "actorName" to customerName,
                        "actorRole" to "CUSTOMER",
                        "createdAt" to FieldValue.serverTimestamp(),
                    ),
                )

                if (newBalance != null) {
                    transaction.set(
                        txRef,
                        mapOf(
                            "userId" to uid,
                            "type" to "SUBSCRIPTION_DEBIT",
                            "amountPaise" to firstDropTotal,
                            "balanceAfterPaise" to newBalance,
                            "title" to "Sub: ${product.name.take(48)}",
                            "paymentMethod" to PaymentMethod.WALLET.name,
                            "paymentRef" to receipt.paymentRef,
                            "orderId" to orderRef.id,
                            "createdAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
            }.await()

            val sub = Subscription(
                id = subRef.id,
                userId = uid,
                productId = product.id,
                productName = product.name,
                unit = product.unit,
                imageKey = safeImageKey,
                pricePaise = product.pricePaise,
                quantity = safeQty.toLong(),
                slot = slot,
                area = address.area,
                addressText = address.formattedLine(),
                pincode = address.pincode,
                status = SubscriptionStatus.ACTIVE.name,
                frequency = resolvedFreq.name,
                deliveryDays = normalizedDays,
                startDate = today,
            )
            val order = Order(
                id = orderRef.id,
                userId = uid,
                customerName = customerName,
                customerPhone = profile.phone,
                addressText = address.formattedLine(),
                area = address.area,
                pincode = address.pincode,
                slot = slot,
                itemsSummary = summary,
                itemCount = safeQty.toLong(),
                subtotalPaise = firstDropTotal,
                deliveryFeePaise = 0L,
                totalPaise = firstDropTotal,
                paymentMethod = receipt.method.name,
                paymentStatus = receipt.paymentStatus,
                paymentRef = receipt.paymentRef,
                orderStatus = OrderStatus.PLACED.name,
                etaLabel = "First drop · $slot ($scheduleLabel)".take(80),
                deliveryNote = address.deliveryNote,
                subscriptionId = subRef.id,
                sourceType = "SUBSCRIPTION",
            )
            Result.success(sub to order)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, subRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateSubscriptionDetails(
        subId: String,
        quantity: Int,
        slot: String,
        frequency: SubscriptionFrequency,
        deliveryDays: List<String>,
        address: Address?,
    ): Result<Unit> {
        try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val normalizedDays = normalizeDeliveryDays(deliveryDays).ifEmpty { frequency.defaultDays.ifEmpty { ALL_WEEKDAYS } }
        val resolvedFreq = detectFrequencyFromDays(normalizedDays)
        val updates = mutableMapOf<String, Any>(
            "quantity" to quantity.coerceIn(1, 20).toLong(),
            "slot" to slot.take(40),
            "frequency" to resolvedFreq.name,
            "deliveryDays" to normalizedDays,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (address != null) {
            updates["area"] = address.area.take(80)
            updates["addressText"] = address.formattedLine().take(300)
            updates["pincode"] = address.pincode.take(12)
        }
        val ref = db.collection("subscriptions").document(subId)
        return try {
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun setSubscriptionStatus(subId: String, status: SubscriptionStatus): Result<Unit> {
        try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val ref = db.collection("subscriptions").document(subId)
        return try {
            ref.update(
                mapOf("status" to status.name, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun toggleSkipTomorrow(sub: Subscription): Result<Boolean> {
        try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val tomorrow = tomorrowIso()
        val alreadySkipped = sub.skippedDates.contains(tomorrow)
        val updatedDates = if (alreadySkipped) {
            sub.skippedDates - tomorrow
        } else {
            (sub.skippedDates + tomorrow).distinct().takeLast(90)
        }
        val ref = db.collection("subscriptions").document(sub.id)
        return try {
            ref.update(
                mapOf("skippedDates" to updatedDates, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(!alreadySkipped)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun updateSubscriptionSlot(subId: String, slot: String): Result<Unit> {
        try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val ref = db.collection("subscriptions").document(subId)
        return try {
            ref.update(
                mapOf("slot" to slot.take(40), "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    // --- Support Tickets ---

    suspend fun createSupportTicket(
        customerName: String,
        orderId: String,
        category: String,
        subject: String,
        description: String,
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (subject.trim().length < 2) return Result.failure(IllegalArgumentException("Please enter a short subject."))
        if (description.trim().length < 4) return Result.failure(IllegalArgumentException("Please describe the issue briefly."))
        val ref = db.collection("tickets").document()
        return try {
            ref.set(
                mapOf(
                    "userId" to uid,
                    "customerName" to customerName.ifBlank { "Customer" }.take(80),
                    "orderId" to orderId.trim().take(128),
                    "category" to category.take(60),
                    "subject" to subject.trim().take(120),
                    "description" to description.trim().take(1000),
                    "status" to TicketStatus.OPEN.name,
                    "refundAmountPaise" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    companion object {
        fun todayIso(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Calendar.getInstance().time)
        fun tomorrowIso(): String {
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, 1)
            return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
        }
        fun tomorrowDayCode(): String {
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, 1)
            return when (cal.get(Calendar.DAY_OF_WEEK)) {
                Calendar.MONDAY -> "MON"
                Calendar.TUESDAY -> "TUE"
                Calendar.WEDNESDAY -> "WED"
                Calendar.THURSDAY -> "THU"
                Calendar.FRIDAY -> "FRI"
                Calendar.SATURDAY -> "SAT"
                Calendar.SUNDAY -> "SUN"
                else -> "MON"
            }
        }
    }
}
