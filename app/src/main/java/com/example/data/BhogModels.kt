package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.NumberFormat
import java.util.Locale

const val BOOTSTRAPPED_ADMIN_EMAIL = "sneha.jaiswal.2102@gmail.com"
const val SITE_SETTINGS_DOC_ID = "site"

enum class BrandThemePreset(val label: String, val subtitle: String, val primaryHex: Long, val secondaryHex: Long, val bgHex: Long) {
    MARIGOLD_MAROON("Marigold & Maroon", "Warm temple glow", 0xFFE8731A, 0xFF7A1F3D, 0xFFFFF4E6),
    TULSI_CREAM("Tulsi Green & Cream", "Calm sacred garden", 0xFF2E7D4F, 0xFFC9A227, 0xFFF7F3E8),
    KESARI_BLUE("Kesari & Deep Blue", "Dawn aarti sky", 0xFFF28C28, 0xFF1F3A68, 0xFFFFF8EE);

    companion object {
        fun fromRaw(raw: String?): BrandThemePreset =
            entries.firstOrNull { it.name == raw } ?: MARIGOLD_MAROON
    }
}

enum class UserRole(val label: String) {
    CUSTOMER("Customer"),
    VENDOR("Vendor"),
    DELIVERY("Delivery Partner"),
    SUPPORT("Support Agent"),
    ADMIN("Admin Owner");

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.name == raw } ?: CUSTOMER
    }
}

enum class OrderStatus(val label: String, val stepIndex: Int) {
    PLACED("Order Placed", 0),
    CONFIRMED("Confirmed", 1),
    PACKED("Freshly Packed", 2),
    OUT_FOR_DELIVERY("Out for Delivery", 3),
    DELIVERED("Delivered", 4),
    CANCELLED("Cancelled", -1),
    FAILED("Delivery Failed", -1);

    companion object {
        fun fromRaw(raw: String?): OrderStatus =
            entries.firstOrNull { it.name == raw } ?: PLACED
    }
}

enum class PaymentMethod(val label: String, val subtitle: String) {
    WALLET("Bhog Wallet", "Instant debit · Zero wait"),
    UPI("UPI", "GPay, PhonePe, Paytm or BHIM"),
    CARD("Card", "Credit or debit card"),
    NETBANKING("Netbanking", "All major Indian banks");

    companion object {
        fun fromRaw(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: UPI
    }
}

enum class SubscriptionStatus(val label: String) {
    ACTIVE("Active"),
    PAUSED("Paused"),
    CANCELLED("Cancelled");

    companion object {
        fun fromRaw(raw: String?): SubscriptionStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

val ALL_WEEKDAYS: List<String> = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")
val WEEKDAY_CODES: List<String> = listOf("MON", "TUE", "WED", "THU", "FRI")
val WEEKEND_CODES: List<String> = listOf("SAT", "SUN")

fun weekdayShortLetter(code: String): String = when (code) {
    "MON" -> "M"
    "TUE" -> "T"
    "WED" -> "W"
    "THU" -> "T"
    "FRI" -> "F"
    "SAT" -> "S"
    "SUN" -> "S"
    else -> code.take(1)
}

fun weekdayDisplayLabel(code: String): String = when (code) {
    "MON" -> "Mon"
    "TUE" -> "Tue"
    "WED" -> "Wed"
    "THU" -> "Thu"
    "FRI" -> "Fri"
    "SAT" -> "Sat"
    "SUN" -> "Sun"
    else -> code
}

fun weekdayFullName(code: String): String = when (code) {
    "MON" -> "Monday"
    "TUE" -> "Tuesday"
    "WED" -> "Wednesday"
    "THU" -> "Thursday"
    "FRI" -> "Friday"
    "SAT" -> "Saturday"
    "SUN" -> "Sunday"
    else -> code
}

fun normalizeDeliveryDays(days: List<String>): List<String> {
    val clean = days.map { it.uppercase(Locale.US) }.filter { it in ALL_WEEKDAYS }.toSet()
    return ALL_WEEKDAYS.filter { it in clean }
}

fun detectFrequencyFromDays(days: List<String>): SubscriptionFrequency {
    val norm = normalizeDeliveryDays(days)
    return when {
        norm.size == 7 -> SubscriptionFrequency.DAILY
        norm == WEEKDAY_CODES -> SubscriptionFrequency.WEEKDAYS
        norm == WEEKEND_CODES -> SubscriptionFrequency.WEEKENDS
        else -> SubscriptionFrequency.CUSTOM
    }
}

enum class SubscriptionFrequency(
    val label: String,
    val subtitle: String,
    val defaultDays: List<String>,
) {
    DAILY("Daily", "Every day", ALL_WEEKDAYS),
    WEEKDAYS("Weekdays", "Mon – Fri", WEEKDAY_CODES),
    WEEKENDS("Weekends", "Sat – Sun", WEEKEND_CODES),
    CUSTOM("Custom", "Pick days", listOf("MON", "WED", "FRI"));

    companion object {
        fun fromRaw(raw: String?): SubscriptionFrequency =
            entries.firstOrNull { it.name == raw } ?: DAILY
    }
}

enum class TicketStatus(val label: String) {
    OPEN("Open"),
    IN_PROGRESS("In Progress"),
    RESOLVED("Resolved"),
    REFUNDED("Refunded");

    companion object {
        fun fromRaw(raw: String?): TicketStatus =
            entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

@Keep
@IgnoreExtraProperties
data class SiteSettings(
    @DocumentId val id: String = SITE_SETTINGS_DOC_ID,
    val themePreset: String = BrandThemePreset.MARIGOLD_MAROON.name,
    val shopName: String = "Bhog",
    val tagline: String = "Fresh flowers & pooja essentials, delivered every morning",
    val heroTitle: String = "Fresh flowers every morning",
    val heroSubtitle: String = "Temple-grade marigold, mogra & tulsi at your doorstep by 7 AM.",
    val servicePincodes: List<String> = listOf("400001", "400050", "400053", "400058", "400069", "400076", "411001", "560001", "221001", "110001"),
    val deliverySlots: List<String> = listOf("5–6 AM", "6–7 AM", "7–8 AM"),
    val contactPhone: String = "+919820010808",
    val logoKey: String = "ic_bhog_logo",
    val bannerKey: String = "img_hero_flowers",
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedTheme: BrandThemePreset get() = BrandThemePreset.fromRaw(themePreset)
}

@Keep
@IgnoreExtraProperties
data class Category(
    @DocumentId val id: String = "",
    val name: String = "",
    val iconKey: String = "flowers",
    val imageKey: String = "img_cat_flowers",
    val sortOrder: Long = 0L,
    val active: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val categoryId: String = "",
    val categoryName: String = "",
    val pricePaise: Long = 0L,
    val unit: String = "",
    val imageKey: String = "img_cat_flowers",
    val keywords: String = "",
    val templeOrigin: String = "",
    val vendorId: String = "",
    val vendorName: String = "Bhog Sanctuary",
    val stockQty: Long = 0L,
    val subscribable: Boolean = false,
    val active: Boolean = true,
    val rating: Double = 4.8,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val phone: String = "",
    val role: String = UserRole.CUSTOMER.name,
    val walletBalancePaise: Long = 0L,
    val activeAddressId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedRole: UserRole get() = UserRole.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class Address(
    @DocumentId val id: String = "",
    val userId: String = "",
    val label: String = "Home",
    val flatLine: String = "",
    val landmark: String? = null,
    val area: String = "",
    val pincode: String = "",
    val deliveryNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun formattedLine(): String = buildString {
        append(flatLine)
        if (!landmark.isNullOrBlank()) append(", near $landmark")
        append(", $area - $pincode")
    }
}

@Keep
@IgnoreExtraProperties
data class WalletTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = "TOPUP",
    val amountPaise: Long = 0L,
    val balanceAfterPaise: Long = 0L,
    val title: String = "",
    val paymentMethod: String = "UPI",
    val paymentRef: String = "",
    val orderId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Order(
    @DocumentId val id: String = "",
    val userId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val addressText: String = "",
    val area: String = "",
    val pincode: String = "",
    val slot: String = "6–7 AM",
    val itemsSummary: String = "",
    val itemCount: Long = 1L,
    val subtotalPaise: Long = 0L,
    val deliveryFeePaise: Long = 0L,
    val totalPaise: Long = 0L,
    val paymentMethod: String = PaymentMethod.UPI.name,
    val paymentStatus: String = "TEST_PAID",
    val paymentRef: String = "",
    val orderStatus: String = OrderStatus.PLACED.name,
    val deliveryPartnerId: String? = null,
    val deliveryPartnerName: String? = null,
    val deliveryPartnerPhone: String? = null,
    val etaLabel: String? = null,
    val deliveryNote: String? = null,
    val rating: Long = 0L,
    val subscriptionId: String? = null,
    val sourceType: String = "ONCE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedStatus: OrderStatus get() = OrderStatus.fromRaw(orderStatus)
    val parsedPaymentMethod: PaymentMethod get() = PaymentMethod.fromRaw(paymentMethod)
}

@Keep
@IgnoreExtraProperties
data class OrderEvent(
    @DocumentId val id: String = "",
    val orderId: String = "",
    val status: String = "PLACED",
    val title: String = "",
    val note: String = "",
    val actorName: String = "",
    val actorRole: String = "CUSTOMER",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Subscription(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productId: String = "",
    val productName: String = "",
    val unit: String = "",
    val imageKey: String = "img_cat_flowers",
    val pricePaise: Long = 0L,
    val quantity: Long = 1L,
    val slot: String = "6–7 AM",
    val area: String = "",
    val addressText: String = "",
    val pincode: String = "",
    val status: String = SubscriptionStatus.ACTIVE.name,
    val frequency: String = SubscriptionFrequency.DAILY.name,
    val deliveryDays: List<String> = ALL_WEEKDAYS,
    val skippedDates: List<String> = emptyList(),
    val deliveredDates: List<String> = emptyList(),
    val startDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedStatus: SubscriptionStatus get() = SubscriptionStatus.fromRaw(status)
    val parsedFrequency: SubscriptionFrequency get() = SubscriptionFrequency.fromRaw(frequency)

    fun effectiveDeliveryDays(): List<String> {
        val norm = normalizeDeliveryDays(deliveryDays)
        return when {
            norm.isNotEmpty() -> norm
            parsedFrequency.defaultDays.isNotEmpty() -> parsedFrequency.defaultDays
            else -> ALL_WEEKDAYS
        }
    }

    fun isScheduledForDay(dayCode: String): Boolean =
        effectiveDeliveryDays().contains(dayCode.uppercase(Locale.US))

    fun scheduleSummary(): String {
        val days = effectiveDeliveryDays()
        return when (detectFrequencyFromDays(days)) {
            SubscriptionFrequency.DAILY -> "Daily"
            SubscriptionFrequency.WEEKDAYS -> "Weekdays (Mon–Fri)"
            SubscriptionFrequency.WEEKENDS -> "Weekends (Sat–Sun)"
            SubscriptionFrequency.CUSTOM -> days.joinToString(", ") { weekdayDisplayLabel(it) }
        }
    }
}

@Keep
@IgnoreExtraProperties
data class SupportTicket(
    @DocumentId val id: String = "",
    val userId: String = "",
    val customerName: String = "",
    val orderId: String = "",
    val category: String = "Delivery Issue",
    val subject: String = "",
    val description: String = "",
    val status: String = TicketStatus.OPEN.name,
    val resolutionNote: String? = null,
    val refundAmountPaise: Long = 0L,
    val assignedAgentName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedStatus: TicketStatus get() = TicketStatus.fromRaw(status)
}

data class CartItem(
    val product: Product,
    val quantity: Int,
) {
    val lineTotalPaise: Long get() = product.pricePaise * quantity
}

fun formatRupees(paise: Long): String {
    val rupees = paise / 100.0
    val formatter = NumberFormat.getCurrencyInstance(Locale.Builder().setLanguage("en").setRegion("IN").build())
    formatter.maximumFractionDigits = if (paise % 100L == 0L) 0 else 2
    formatter.minimumFractionDigits = 0
    return formatter.format(rupees)
}
