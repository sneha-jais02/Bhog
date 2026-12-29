package com.example.ui.screens

import com.example.data.Order
import com.example.data.OrderStatus
import com.example.data.Product
import com.example.data.Subscription
import com.example.data.SubscriptionStatus
import com.example.data.SupportTicket
import com.example.data.TicketStatus
import com.example.data.UserProfile
import com.example.data.UserRole
import com.example.data.formatRupees
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private fun escapeCsvCell(raw: String): String {
    val safe = if (raw.isNotEmpty() && raw[0] in charArrayOf('=', '+', '-', '@', '\t', '\r')) {
        "'$raw"
    } else {
        raw
    }
    return "\"" + safe.replace("\"", "\"\"") + "\""
}

private fun formatInrPlain(paise: Long): String {
    val rupees = paise / 100.0
    return if (paise % 100L == 0L) (paise / 100L).toString() else String.format(Locale.US, "%.2f", rupees)
}

fun defaultReportFileName(): String {
    val stamp = SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.US).format(Date())
    return "bhog_business_report_$stamp.csv"
}

fun orderTypeLabel(sourceType: String): String =
    if (sourceType.equals("SUBSCRIPTION", ignoreCase = true)) "Daily Subscription" else "Just Once"

fun buildBusinessAnalyticsCsv(
    orders: List<Order>,
    products: List<Product>,
    subscriptions: List<Subscription>,
    tickets: List<SupportTicket>,
    users: List<UserProfile>,
): String {
    val generatedAt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
    val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val dayShortFmt = SimpleDateFormat("EEE", Locale.US)
    val dateTimeFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)

    val validOrders = orders.filter { it.parsedStatus != OrderStatus.CANCELLED }
    val revenuePaise = validOrders.sumOf { it.totalPaise }
    val aovPaise = if (validOrders.isEmpty()) 0L else revenuePaise / validOrders.size
    val deliveredCount = orders.count { it.parsedStatus == OrderStatus.DELIVERED }
    val completionPct = if (orders.isEmpty()) 0 else (deliveredCount * 100) / orders.size
    val activeSubs = subscriptions.filter { it.parsedStatus == SubscriptionStatus.ACTIVE }
    val pausedSubs = subscriptions.count { it.parsedStatus == SubscriptionStatus.PAUSED }
    val estMonthlySubPaise = activeSubs.sumOf { sub ->
        (sub.pricePaise * sub.quantity * sub.effectiveDeliveryDays().size * 43L) / 10L
    }
    val uniqueBuyers = validOrders.map { it.userId }.distinct().size
    val repeatCustomers = validOrders.groupBy { it.userId }.count { it.value.size >= 2 }
    val repeatPct = if (uniqueBuyers == 0) 0 else (repeatCustomers * 100) / uniqueBuyers
    val openTickets = tickets.count { it.parsedStatus == TicketStatus.OPEN || it.parsedStatus == TicketStatus.IN_PROGRESS }
    val lowStockCount = products.count { it.active && it.stockQty <= 10L }
    val roleCounts = UserRole.entries.associateWith { r -> users.count { it.parsedRole == r } }
    val subOrderCount = validOrders.count { it.sourceType.equals("SUBSCRIPTION", ignoreCase = true) }
    val onceOrderCount = validOrders.size - subOrderCount

    val sb = StringBuilder()
    // UTF-8 BOM so Excel/Sheets renders currency and unicode dashes cleanly
    sb.append('\uFEFF')

    fun row(vararg cells: String) {
        sb.appendLine(cells.joinToString(",") { escapeCsvCell(it) })
    }

    row("Bhog Business Analytics Report", "Generated At", generatedAt)
    sb.appendLine()

    // 1. Executive KPIs
    row("SECTION 1: EXECUTIVE KPI SUMMARY", "VALUE")
    row("Total Revenue (INR)", formatInrPlain(revenuePaise))
    row("Total Orders (All)", orders.size.toString())
    row("Valid Orders (Non-Cancelled)", validOrders.size.toString())
    row("Subscription Orders", subOrderCount.toString())
    row("One-Time (Just Once) Orders", onceOrderCount.toString())
    row("Delivered Orders", deliveredCount.toString())
    row("Fulfillment Completion Rate (%)", "$completionPct%")
    row("Average Order Value (INR)", formatInrPlain(aovPaise))
    row("Active Subscriptions", activeSubs.size.toString())
    row("Paused Subscriptions", pausedSubs.toString())
    row("Estimated Monthly Recurring Revenue (INR)", formatInrPlain(estMonthlySubPaise))
    row("Unique Buyers", uniqueBuyers.toString())
    row("Repeat Buyers (%)", "$repeatPct%")
    row("Open Support Tickets", openTickets.toString())
    row("Low Stock Products (<=10 units)", lowStockCount.toString())
    row("Registered Customers", (roleCounts[UserRole.CUSTOMER] ?: 0).toString())
    row("Registered Vendors", (roleCounts[UserRole.VENDOR] ?: 0).toString())
    row("Registered Delivery Partners", (roleCounts[UserRole.DELIVERY] ?: 0).toString())
    row("Registered Support Agents", (roleCounts[UserRole.SUPPORT] ?: 0).toString())
    row("Registered Admins", (roleCounts[UserRole.ADMIN] ?: 0).toString())
    sb.appendLine()

    // 2. 7-Day Revenue Trend
    row("SECTION 2: 7-DAY REVENUE TREND", "Day", "Orders", "Revenue (INR)")
    val revByDay = mutableMapOf<String, Pair<Int, Long>>()
    validOrders.forEach { ord ->
        val d = ord.createdAt?.toDate() ?: return@forEach
        val key = dateFmt.format(d)
        val prev = revByDay[key] ?: (0 to 0L)
        revByDay[key] = (prev.first + 1) to (prev.second + ord.totalPaise)
    }
    val cal = Calendar.getInstance()
    cal.add(Calendar.DAY_OF_YEAR, -6)
    repeat(7) {
        val key = dateFmt.format(cal.time)
        val dayName = dayShortFmt.format(cal.time)
        val pair = revByDay[key] ?: (0 to 0L)
        row(key, dayName, pair.first.toString(), formatInrPlain(pair.second))
        cal.add(Calendar.DAY_OF_YEAR, 1)
    }
    sb.appendLine()

    // 3. Order Fulfillment Funnel
    row("SECTION 3: ORDER FULFILLMENT FUNNEL", "Count", "Share (%)")
    val totalOrdDenom = orders.size.coerceAtLeast(1)
    OrderStatus.entries.forEach { st ->
        val cnt = orders.count { it.parsedStatus == st }
        val pct = (cnt * 100) / totalOrdDenom
        row(st.label, cnt.toString(), "$pct%")
    }
    sb.appendLine()

    // 4. Revenue by Area
    row("SECTION 4: REVENUE BY DELIVERY AREA", "Orders", "Revenue (INR)")
    validOrders.groupBy { it.area.ifBlank { "General" } }
        .mapValues { (_, list) -> list.size to list.sumOf { it.totalPaise } }
        .entries.sortedByDescending { it.value.second }
        .forEach { (area, pair) ->
            row(area, pair.first.toString(), formatInrPlain(pair.second))
        }
    sb.appendLine()

    // 5. Payment Method Mix
    row("SECTION 5: PAYMENT METHOD MIX", "Orders", "Revenue (INR)", "Share (%)")
    val revDenom = revenuePaise.coerceAtLeast(1L)
    validOrders.groupBy { it.paymentMethod }
        .mapValues { (_, list) -> list.size to list.sumOf { it.totalPaise } }
        .entries.sortedByDescending { it.value.second }
        .forEach { (method, pair) ->
            val pct = (pair.second * 100L) / revDenom
            row(method, pair.first.toString(), formatInrPlain(pair.second), "$pct%")
        }
    sb.appendLine()

    // 6. Product Performance & Stock
    row("SECTION 6: PRODUCT PERFORMANCE & STOCK", "Category", "Vendor", "Price (INR)", "Stock Qty", "Order Mentions", "Active Subs", "Status")
    products.forEach { p ->
        val orderHits = validOrders.count { it.itemsSummary.contains(p.name, ignoreCase = true) }
        val subHits = activeSubs.count { it.productId == p.id || it.productName.equals(p.name, ignoreCase = true) }
        row(
            p.name,
            p.categoryName,
            p.vendorName,
            formatInrPlain(p.pricePaise),
            p.stockQty.toString(),
            orderHits.toString(),
            subHits.toString(),
            if (p.active) "Active" else "Hidden",
        )
    }
    sb.appendLine()

    // 7. Orders Detail Log
    row("SECTION 7: ORDERS DETAIL LOG", "Created At", "Customer", "Order Type", "Area", "Slot", "Payment Method", "Payment Status", "Order Status", "Total (INR)", "Items")
    orders.forEach { o ->
        val createdStr = o.createdAt?.toDate()?.let { dateTimeFmt.format(it) } ?: ""
        row(
            o.id,
            createdStr,
            o.customerName,
            orderTypeLabel(o.sourceType),
            o.area,
            o.slot,
            o.parsedPaymentMethod.label,
            o.paymentStatus,
            o.parsedStatus.label,
            formatInrPlain(o.totalPaise),
            o.itemsSummary,
        )
    }
    sb.appendLine()

    // 8. Registered Users Directory
    row("SECTION 8: REGISTERED USERS DIRECTORY", "Email", "Phone", "Role", "Wallet Balance (INR)")
    users.forEach { u ->
        row(
            u.displayName.ifBlank { "Bhog User" },
            u.email,
            u.phone,
            u.parsedRole.label,
            formatInrPlain(u.walletBalancePaise),
        )
    }

    return sb.toString()
}

fun buildBusinessSummaryText(
    orders: List<Order>,
    products: List<Product>,
    subscriptions: List<Subscription>,
    tickets: List<SupportTicket>,
    users: List<UserProfile>,
): String {
    val validOrders = orders.filter { it.parsedStatus != OrderStatus.CANCELLED }
    val revenuePaise = validOrders.sumOf { it.totalPaise }
    val aovPaise = if (validOrders.isEmpty()) 0L else revenuePaise / validOrders.size
    val delivered = orders.count { it.parsedStatus == OrderStatus.DELIVERED }
    val completionPct = if (orders.isEmpty()) 0 else (delivered * 100) / orders.size
    val activeSubs = subscriptions.filter { it.parsedStatus == SubscriptionStatus.ACTIVE }
    val mrrPaise = activeSubs.sumOf { (it.pricePaise * it.quantity * it.effectiveDeliveryDays().size * 43L) / 10L }
    val openTickets = tickets.count { it.parsedStatus == TicketStatus.OPEN || it.parsedStatus == TicketStatus.IN_PROGRESS }
    val lowStock = products.count { it.active && it.stockQty <= 10L }
    val stamp = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date())

    return buildString {
        appendLine("Bhog Business Analytics Summary")
        appendLine("Generated: $stamp")
        appendLine("--------------------------------")
        appendLine("Total Revenue: ${formatRupees(revenuePaise)}")
        appendLine("Valid Orders: ${validOrders.size} (Delivered: $delivered · $completionPct%)")
        appendLine("Avg Order Value: ${formatRupees(aovPaise)}")
        appendLine("Active Subscriptions: ${activeSubs.size} (Est. MRR: ${formatRupees(mrrPaise)})")
        appendLine("Registered Users: ${users.size}")
        appendLine("Open Support Tickets: $openTickets")
        appendLine("Low Stock Products (<=10): $lowStock")
    }
}
