package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.flow.map

/**
 * Staff & Admin operations repository (Vendor Portal, Delivery Route, Support Desk, Admin Dashboard).
 * All queries are only attached when the signed-in user holds the corresponding role in Firestore rules.
 */
class BhogOpsRepository(private val db: FirebaseFirestore) {
    private val auth = Firebase.auth

    private fun <T> Flow<T>.logErrors(op: OperationType, path: String, expectedUid: String): Flow<T> =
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

    fun observeAllOrders(uid: String): Flow<List<Order>> =
        db.collection("orders")
            .snapshots()
            .map { snap ->
                snap.toObjects(Order::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .logErrors(OperationType.LIST, "orders", uid)

    fun observeAllSubscriptions(uid: String): Flow<List<Subscription>> =
        db.collection("subscriptions")
            .snapshots()
            .map { snap ->
                snap.toObjects(Subscription::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .logErrors(OperationType.LIST, "subscriptions", uid)

    fun observeAllTickets(uid: String): Flow<List<SupportTicket>> =
        db.collection("tickets")
            .snapshots()
            .map { snap ->
                snap.toObjects(SupportTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .logErrors(OperationType.LIST, "tickets", uid)

    fun observeAllUsers(uid: String): Flow<List<UserProfile>> =
        db.collection("users")
            .snapshots()
            .map { snap ->
                snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .logErrors(OperationType.LIST, "users", uid)

    // --- Admin Catalog & Brand Seeding ---

    suspend fun seedInitialCatalogIfNeeded(adminUid: String): Result<Unit> {
        return try {
            val settingsRef = db.collection("settings").document(SITE_SETTINGS_DOC_ID)
            val settingsSnap = settingsRef.get().await()
            val batch = db.batch()
            var hasWrites = false

            if (!settingsSnap.exists()) {
                val s = SeedData.defaultSettings
                batch.set(
                    settingsRef,
                    mapOf(
                        "themePreset" to s.themePreset,
                        "shopName" to s.shopName,
                        "tagline" to s.tagline,
                        "heroTitle" to s.heroTitle,
                        "heroSubtitle" to s.heroSubtitle,
                        "servicePincodes" to s.servicePincodes,
                        "deliverySlots" to s.deliverySlots,
                        "contactPhone" to s.contactPhone,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                hasWrites = true
            }

            val catSnap = db.collection("categories").limit(1).get().await()
            if (catSnap.isEmpty) {
                for (cat in SeedData.defaultCategories) {
                    val catRef = db.collection("categories").document(cat.id)
                    batch.set(
                        catRef,
                        mapOf(
                            "name" to cat.name,
                            "iconKey" to cat.iconKey,
                            "imageKey" to cat.imageKey,
                            "sortOrder" to cat.sortOrder,
                            "active" to cat.active,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
                hasWrites = true
            }

            val prodSnap = db.collection("products").limit(1).get().await()
            if (prodSnap.isEmpty) {
                for (prod in SeedData.defaultProducts(adminUid)) {
                    val prodRef = db.collection("products").document(prod.id)
                    batch.set(
                        prodRef,
                        mapOf(
                            "name" to prod.name,
                            "description" to prod.description,
                            "categoryId" to prod.categoryId,
                            "categoryName" to prod.categoryName,
                            "pricePaise" to prod.pricePaise,
                            "unit" to prod.unit,
                            "imageKey" to prod.imageKey,
                            "keywords" to prod.keywords,
                            "templeOrigin" to prod.templeOrigin,
                            "vendorId" to adminUid,
                            "vendorName" to prod.vendorName,
                            "stockQty" to prod.stockQty,
                            "subscribable" to prod.subscribable,
                            "active" to prod.active,
                            "rating" to prod.rating,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
                hasWrites = true
            }

            if (hasWrites) batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "settings/$SITE_SETTINGS_DOC_ID")
            Result.failure(e)
        }
    }

    suspend fun updateSiteSettings(settings: SiteSettings): Result<Unit> {
        val ref = db.collection("settings").document(SITE_SETTINGS_DOC_ID)
        return try {
            ref.set(
                mapOf(
                    "themePreset" to settings.themePreset,
                    "shopName" to settings.shopName.trim().ifBlank { "Bhog" }.take(60),
                    "tagline" to settings.tagline.trim().take(140),
                    "heroTitle" to settings.heroTitle.trim().take(100),
                    "heroSubtitle" to settings.heroSubtitle.trim().take(180),
                    "servicePincodes" to settings.servicePincodes.take(50),
                    "deliverySlots" to settings.deliverySlots.take(12),
                    "contactPhone" to settings.contactPhone.trim().take(24),
                    "logoKey" to settings.logoKey.trim().ifBlank { "ic_bhog_logo" }.take(120),
                    "bannerKey" to settings.bannerKey.trim().ifBlank { "img_hero_flowers" }.take(120),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    // --- Admin Category Management ---

    suspend fun saveCategory(
        categoryId: String?,
        name: String,
        iconKey: String,
        imageKey: String,
        sortOrder: Long,
        active: Boolean,
    ): Result<Unit> {
        val cleanName = name.trim().take(60)
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Category name is required."))
        val safeId = if (categoryId.isNullOrBlank()) {
            "cat_" + cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').take(32).ifBlank { System.currentTimeMillis().toString() }
        } else {
            categoryId
        }
        val ref = db.collection("categories").document(safeId)
        return try {
            ref.set(
                mapOf(
                    "name" to cleanName,
                    "iconKey" to iconKey.trim().ifBlank { "flowers" }.take(40),
                    "imageKey" to imageKey.trim().ifBlank { "img_cat_flowers" }.take(60),
                    "sortOrder" to sortOrder.coerceIn(0L, 999L),
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun deleteCategory(categoryId: String): Result<Unit> {
        val ref = db.collection("categories").document(categoryId)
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

    suspend fun updateUserRole(targetUid: String, newRole: UserRole, currentUserId: String): Result<Unit> {
        if (targetUid == currentUserId) {
            return Result.failure(IllegalStateException("Admin cannot assign or change its own role."))
        }
        if (newRole == UserRole.ADMIN) {
            return Result.failure(IllegalStateException("Admin role cannot be assigned from this screen."))
        }
        val ref = db.collection("users").document(targetUid)
        return try {
            ref.update(
                mapOf("role" to newRole.name, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    // --- Vendor Product Management ---

    suspend fun saveProduct(
        productId: String?,
        name: String,
        description: String,
        category: Category,
        pricePaise: Long,
        unit: String,
        imageKey: String,
        keywords: String,
        templeOrigin: String,
        stockQty: Long,
        subscribable: Boolean,
        vendorId: String,
        vendorName: String,
        active: Boolean = true,
    ): Result<Unit> {
        val cleanName = name.trim().take(100)
        if (cleanName.length < 2) return Result.failure(IllegalArgumentException("Product name is too short."))
        if (pricePaise < 100L) return Result.failure(IllegalArgumentException("Price must be at least ₹1."))
        val ref = if (productId.isNullOrBlank()) {
            db.collection("products").document()
        } else {
            db.collection("products").document(productId)
        }
        return try {
            if (productId.isNullOrBlank()) {
                ref.set(
                    mapOf(
                        "name" to cleanName,
                        "description" to description.trim().take(800),
                        "categoryId" to category.id,
                        "categoryName" to category.name.take(60),
                        "pricePaise" to pricePaise,
                        "unit" to unit.trim().ifBlank { "1 pack" }.take(40),
                        "imageKey" to imageKey.trim().take(240),
                        "keywords" to keywords.trim().take(400),
                        "templeOrigin" to templeOrigin.trim().ifBlank { "Bhog Verified Farm" }.take(120),
                        "vendorId" to vendorId,
                        "vendorName" to vendorName.ifBlank { "Bhog Sanctuary" }.take(80),
                        "stockQty" to stockQty.coerceIn(0L, 100000L),
                        "subscribable" to subscribable,
                        "active" to active,
                        "rating" to 4.8,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "name" to cleanName,
                        "description" to description.trim().take(800),
                        "categoryId" to category.id,
                        "categoryName" to category.name.take(60),
                        "pricePaise" to pricePaise,
                        "unit" to unit.trim().ifBlank { "1 pack" }.take(40),
                        "imageKey" to imageKey.trim().take(240),
                        "keywords" to keywords.trim().take(400),
                        "templeOrigin" to templeOrigin.trim().ifBlank { "Bhog Verified Farm" }.take(120),
                        "stockQty" to stockQty.coerceIn(0L, 100000L),
                        "subscribable" to subscribable,
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(productId: String): Result<Unit> {
        val ref = db.collection("products").document(productId)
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

    // --- Real-Time Order Status Progression (Vendor / Delivery / Admin) ---

    suspend fun advanceOrderStatus(
        order: Order,
        newStatus: OrderStatus,
        actorName: String,
        actorRole: UserRole,
        etaLabel: String,
        note: String,
        partnerId: String? = null,
        partnerName: String? = null,
        partnerPhone: String? = null,
    ): Result<Unit> {
        val orderRef = db.collection("orders").document(order.id)
        val eventRef = orderRef.collection("events").document()
        return try {
            val updateMap = mutableMapOf<String, Any>(
                "orderStatus" to newStatus.name,
                "etaLabel" to etaLabel.take(80),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (partnerId != null && partnerName != null) {
                updateMap["deliveryPartnerId"] = partnerId.take(128)
                updateMap["deliveryPartnerName"] = partnerName.take(80)
                if (!partnerPhone.isNullOrBlank()) {
                    updateMap["deliveryPartnerPhone"] = partnerPhone.take(24)
                }
            }
            val batch = db.batch()
            batch.update(orderRef, updateMap)
            batch.set(
                eventRef,
                mapOf(
                    "orderId" to order.id,
                    "status" to newStatus.name,
                    "title" to newStatus.label,
                    "note" to note.ifBlank { "Status updated to ${newStatus.label}" }.take(240),
                    "actorName" to actorName.ifBlank { actorRole.label }.take(80),
                    "actorRole" to actorRole.name,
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

    // --- Support Desk Reply, Reschedule & Instant Wallet Credit ---

    suspend fun rescheduleOrder(
        order: Order,
        newSlot: String,
        etaLabel: String,
        agentName: String,
        actorRole: UserRole,
        note: String,
    ): Result<Unit> {
        val orderRef = db.collection("orders").document(order.id)
        val eventRef = orderRef.collection("events").document()
        return try {
            val batch = db.batch()
            batch.update(
                orderRef,
                mapOf(
                    "slot" to newSlot.take(40),
                    "etaLabel" to etaLabel.ifBlank { "Rescheduled to $newSlot" }.take(80),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.set(
                eventRef,
                mapOf(
                    "orderId" to order.id,
                    "status" to order.orderStatus,
                    "title" to "Delivery rescheduled",
                    "note" to note.ifBlank { "Moved to $newSlot slot by ${agentName.ifBlank { "Support" }}." }.take(240),
                    "actorName" to agentName.ifBlank { "Bhog Support" }.take(80),
                    "actorRole" to actorRole.name,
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

    suspend fun creditCustomerWallet(
        targetUserId: String,
        amountPaise: Long,
        reason: String,
        orderId: String? = null,
    ): Result<Unit> {
        if (amountPaise <= 0L) return Result.failure(IllegalArgumentException("Credit amount must be greater than ₹0."))
        val userRef = db.collection("users").document(targetUserId)
        val txRef = userRef.collection("wallet_transactions").document()
        return try {
            db.runTransaction { transaction ->
                val snap = transaction.get(userRef)
                val curBalance = snap.getLong("walletBalancePaise") ?: 0L
                val newBalance = curBalance + amountPaise
                transaction.update(
                    userRef,
                    mapOf("walletBalancePaise" to newBalance, "updatedAt" to FieldValue.serverTimestamp()),
                )
                transaction.set(
                    txRef,
                    mapOf(
                        "userId" to targetUserId,
                        "type" to "REFUND",
                        "amountPaise" to amountPaise,
                        "balanceAfterPaise" to newBalance,
                        "title" to reason.ifBlank { "Support wallet credit" }.take(120),
                        "paymentMethod" to "WALLET",
                        "paymentRef" to "crd_${txRef.id.takeLast(6).uppercase()}",
                        "orderId" to orderId?.takeIf { it.isNotBlank() },
                        "createdAt" to FieldValue.serverTimestamp(),
                    ).filterValues { it != null },
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userRef.path)
            Result.failure(e)
        }
    }

    suspend fun resolveOrRefundTicket(
        ticket: SupportTicket,
        agentName: String,
        resolutionNote: String,
        refundAmountPaise: Long,
    ): Result<Unit> {
        val ticketRef = db.collection("tickets").document(ticket.id)
        val userRef = db.collection("users").document(ticket.userId)
        val txRef = userRef.collection("wallet_transactions").document()
        val isRefund = refundAmountPaise > 0L
        return try {
            db.runTransaction { transaction ->
                if (isRefund) {
                    val userSnap = transaction.get(userRef)
                    val curBalance = userSnap.getLong("walletBalancePaise") ?: 0L
                    val newBalance = curBalance + refundAmountPaise
                    transaction.update(
                        userRef,
                        mapOf("walletBalancePaise" to newBalance, "updatedAt" to FieldValue.serverTimestamp()),
                    )
                    transaction.set(
                        txRef,
                        mapOf(
                            "userId" to ticket.userId,
                            "type" to "REFUND",
                            "amountPaise" to refundAmountPaise,
                            "balanceAfterPaise" to newBalance,
                            "title" to "Support refund: ${ticket.subject.take(40)}",
                            "paymentMethod" to "WALLET",
                            "paymentRef" to "ref_${ticket.id.takeLast(6).uppercase()}",
                            "orderId" to ticket.orderId.takeIf { it.isNotBlank() },
                            "createdAt" to FieldValue.serverTimestamp(),
                        ).filterValues { it != null },
                    )
                }
                transaction.update(
                    ticketRef,
                    mapOf(
                        "status" to if (isRefund) TicketStatus.REFUNDED.name else TicketStatus.RESOLVED.name,
                        "resolutionNote" to resolutionNote.trim().take(500),
                        "refundAmountPaise" to refundAmountPaise.coerceAtLeast(0L),
                        "assignedAgentName" to agentName.ifBlank { "Bhog Support" }.take(80),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ticketRef.path)
            Result.failure(e)
        }
    }

    // --- Nightly Subscription Cycle Generator (PDF Page 9) ---

    suspend fun runNightlySubscriptionCycle(subscriptions: List<Subscription>): Result<Pair<Int, Int>> {
        val tomorrow = BhogRepository.tomorrowIso()
        val tomorrowDay = BhogRepository.tomorrowDayCode()
        val eligible = subscriptions.filter {
            it.parsedStatus == SubscriptionStatus.ACTIVE &&
                !it.skippedDates.contains(tomorrow) &&
                it.isScheduledForDay(tomorrowDay)
        }
        var createdCount = 0
        var heldLowBalance = 0

        return try {
            for (sub in eligible) {
                val cost = sub.pricePaise * sub.quantity
                val userRef = db.collection("users").document(sub.userId)
                val userSnap = userRef.get().await()
                val balance = userSnap.getLong("walletBalancePaise") ?: 0L
                val customerName = userSnap.getString("displayName") ?: "Devotee"
                val phone = userSnap.getString("phone") ?: ""

                if (balance < cost) {
                    heldLowBalance++
                    continue
                }

                val orderRef = db.collection("orders").document()
                val eventRef = orderRef.collection("events").document()
                val txRef = userRef.collection("wallet_transactions").document()
                val subRef = db.collection("subscriptions").document(sub.id)
                val newBalance = balance - cost
                val updatedDelivered = (sub.deliveredDates + tomorrow).distinct().takeLast(90)

                val batch = db.batch()
                batch.update(userRef, mapOf("walletBalancePaise" to newBalance, "updatedAt" to FieldValue.serverTimestamp()))
                batch.set(
                    txRef,
                    mapOf(
                        "userId" to sub.userId,
                        "type" to "SUBSCRIPTION_DEBIT",
                        "amountPaise" to cost,
                        "balanceAfterPaise" to newBalance,
                        "title" to "Morning sub: ${sub.productName.take(40)}",
                        "paymentMethod" to "WALLET",
                        "paymentRef" to "sub_${orderRef.id.takeLast(6).uppercase()}",
                        "orderId" to orderRef.id,
                        "createdAt" to FieldValue.serverTimestamp(),
                    ),
                )
                batch.set(
                    orderRef,
                    mapOf(
                        "userId" to sub.userId,
                        "customerName" to customerName.take(80),
                        "customerPhone" to phone.take(24),
                        "addressText" to sub.addressText.ifBlank { sub.area }.take(300),
                        "area" to sub.area.ifBlank { "Morning Route" }.take(80),
                        "pincode" to sub.pincode.ifBlank { "400001" }.take(12),
                        "slot" to sub.slot.take(40),
                        "itemsSummary" to "${sub.quantity}× ${sub.productName}".take(400),
                        "itemCount" to sub.quantity,
                        "subtotalPaise" to cost,
                        "deliveryFeePaise" to 0L,
                        "totalPaise" to cost,
                        "paymentMethod" to PaymentMethod.WALLET.name,
                        "paymentStatus" to "PAID",
                        "paymentRef" to "sub_${orderRef.id.takeLast(6).uppercase()}",
                        "orderStatus" to OrderStatus.PLACED.name,
                        "etaLabel" to "Tomorrow ${sub.slot}",
                        "rating" to 0L,
                        "subscriptionId" to sub.id,
                        "sourceType" to "SUBSCRIPTION",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                batch.set(
                    eventRef,
                    mapOf(
                        "orderId" to orderRef.id,
                        "status" to OrderStatus.PLACED.name,
                        "title" to "Scheduled morning delivery",
                        "note" to "Generated automatically from daily subscription ($tomorrow).",
                        "actorName" to "Bhog Morning Scheduler",
                        "actorRole" to "ADMIN",
                        "createdAt" to FieldValue.serverTimestamp(),
                    ),
                )
                batch.update(subRef, mapOf("deliveredDates" to updatedDelivered, "updatedAt" to FieldValue.serverTimestamp()))
                batch.commit().await()
                createdCount++
            }
            Result.success(createdCount to heldLowBalance)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "subscriptions")
            Result.failure(e)
        }
    }
}
