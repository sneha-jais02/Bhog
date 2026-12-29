package com.example.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
import com.example.ui.theme.StatusActive
import com.example.ui.theme.StatusDelivered
import com.example.ui.theme.StatusSkipped
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun AdminQuickWorkspaceRow(
    onSwitchWorkspace: (UserRole) -> Unit,
    onOpenCustomerStore: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Switch role view (Admin access)", style = MaterialTheme.typography.titleSmall)
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FilterChip(
                    selected = false,
                    onClick = onOpenCustomerStore,
                    label = { Text("Customer Store", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("admin_switch_customer"),
                )
                FilterChip(
                    selected = false,
                    onClick = { onSwitchWorkspace(UserRole.VENDOR) },
                    leadingIcon = { Icon(Icons.Rounded.Storefront, null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Vendor", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("admin_switch_vendor"),
                )
                FilterChip(
                    selected = false,
                    onClick = { onSwitchWorkspace(UserRole.DELIVERY) },
                    leadingIcon = { Icon(Icons.Rounded.LocalShipping, null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Delivery", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("admin_switch_delivery"),
                )
                FilterChip(
                    selected = false,
                    onClick = { onSwitchWorkspace(UserRole.SUPPORT) },
                    leadingIcon = { Icon(Icons.Rounded.SupportAgent, null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Support", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("admin_switch_support"),
                )
            }
        }
    }
}

@Composable
fun AdminSalesAnalyticsContent(
    orders: List<Order>,
    products: List<Product>,
    subscriptions: List<Subscription>,
    tickets: List<SupportTicket>,
    users: List<UserProfile>,
    isBusy: Boolean,
    onRunNightlyCycle: () -> Unit,
    onSwitchWorkspace: (UserRole) -> Unit,
    onOpenCustomerStore: () -> Unit,
) {
    val validOrders = remember(orders) { orders.filter { it.parsedStatus != OrderStatus.CANCELLED } }
    val revenuePaise = remember(validOrders) { validOrders.sumOf { it.totalPaise } }
    val aovPaise = remember(validOrders, revenuePaise) {
        if (validOrders.isEmpty()) 0L else revenuePaise / validOrders.size
    }
    val deliveredCount = remember(orders) { orders.count { it.parsedStatus == OrderStatus.DELIVERED } }
    val completionPct = remember(orders, deliveredCount) {
        if (orders.isEmpty()) 0 else (deliveredCount * 100) / orders.size
    }
    val activeSubs = remember(subscriptions) { subscriptions.filter { it.parsedStatus == SubscriptionStatus.ACTIVE } }
    val pausedSubs = remember(subscriptions) { subscriptions.count { it.parsedStatus == SubscriptionStatus.PAUSED } }
    val estMonthlySubPaise = remember(activeSubs) {
        activeSubs.sumOf { sub ->
            val daysPerWeek = sub.effectiveDeliveryDays().size
            (sub.pricePaise * sub.quantity * daysPerWeek * 43L) / 10L
        }
    }
    val repeatCustomers = remember(validOrders) {
        validOrders.groupBy { it.userId }.count { (_, list) -> list.size >= 2 }
    }
    val uniqueBuyers = remember(validOrders) {
        validOrders.map { it.userId }.distinct().size
    }
    val repeatPct = if (uniqueBuyers == 0) 0 else (repeatCustomers * 100) / uniqueBuyers
    val openTickets = remember(tickets) {
        tickets.count { it.parsedStatus == TicketStatus.OPEN || it.parsedStatus == TicketStatus.IN_PROGRESS }
    }
    val lowStockProducts = remember(products) { products.filter { it.active && it.stockQty <= 10L } }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Core Revenue & Growth KPIs
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KpiCard("Revenue", formatRupees(revenuePaise), Modifier.weight(1f))
            KpiCard("Avg Order", formatRupees(aovPaise), Modifier.weight(1f))
            KpiCard("Completion", "$completionPct%", Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KpiCard("Active Subs", activeSubs.size.toString(), Modifier.weight(1f))
            KpiCard("Est. MRR", formatRupees(estMonthlySubPaise), Modifier.weight(1f))
            KpiCard("Repeat Buyers", "$repeatPct%", Modifier.weight(1f))
        }

        // Export Business Analytics Report (CSV file download + Share summary)
        ExportBusinessReportCard(
            orders = orders,
            products = products,
            subscriptions = subscriptions,
            tickets = tickets,
            users = users,
        )

        // Quick role access right from Admin Dashboard
        AdminQuickWorkspaceRow(
            onSwitchWorkspace = onSwitchWorkspace,
            onOpenCustomerStore = onOpenCustomerStore,
        )

        // Actionable Growth Insights
        GrowthInsightsCard(
            revenuePaise = revenuePaise,
            lowStockProducts = lowStockProducts,
            pausedSubsCount = pausedSubs,
            openTickets = openTickets,
            uniqueBuyers = uniqueBuyers,
            activeSubsCount = activeSubs.size,
            validOrders = validOrders,
            usersCount = users.size,
        )

        // 7-Day Revenue Trend Bar Chart
        RevenueTrendChartCard(validOrders = validOrders)

        // Morning Subscription Cycle Trigger
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Morning subscription cycle", style = MaterialTheme.typography.titleMedium)
                    Text("Generate tomorrow's drops & auto-debit wallets for scheduled plans.", style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.width(10.dp))
                Button(
                    onClick = onRunNightlyCycle,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("run_nightly_cycle_button"),
                ) {
                    Icon(Icons.Rounded.PlayCircle, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Run")
                }
            }
        }

        // Order Fulfillment Funnel
        OrderFunnelCard(orders = orders)

        // Top Selling Products (derived live from order summaries)
        TopProductsCard(products = products, validOrders = validOrders, activeSubs = activeSubs)

        // Revenue by Delivery Area
        RevenueByAreaCard(validOrders = validOrders)

        // Payment Method Mix
        PaymentMixCard(validOrders = validOrders, totalRevenuePaise = revenuePaise)
    }
}

@Composable
private fun ExportBusinessReportCard(
    orders: List<Order>,
    products: List<Product>,
    subscriptions: List<Subscription>,
    tickets: List<SupportTicket>,
    users: List<UserProfile>,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val saved = runCatching {
                val csv = withContext(Dispatchers.Default) {
                    buildBusinessAnalyticsCsv(orders, products, subscriptions, tickets, users)
                }
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(csv.toByteArray(Charsets.UTF_8))
                    } ?: error("Could not open selected file")
                }
            }
            saved.onSuccess {
                Toast.makeText(context, "Business report saved as CSV!", Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                Toast.makeText(context, err.message ?: "Failed to save report", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Export business report", style = MaterialTheme.typography.titleSmall)
            Text(
                text = "Download a full Excel/Sheets-ready CSV covering KPIs, 7-day sales, products, orders, and user directory.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { saveCsvLauncher.launch(defaultReportFileName()) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("admin_download_report_button"),
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Download CSV")
                }
                OutlinedButton(
                    onClick = {
                        val summary = buildBusinessSummaryText(orders, products, subscriptions, tickets, users)
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Bhog Business Analytics Summary")
                            putExtra(Intent.EXTRA_TEXT, summary)
                        }
                        runCatching {
                            context.startActivity(Intent.createChooser(shareIntent, "Share business report"))
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("admin_share_report_button"),
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share")
                }
            }
        }
    }
}

@Composable
private fun GrowthInsightsCard(
    revenuePaise: Long,
    lowStockProducts: List<Product>,
    pausedSubsCount: Int,
    openTickets: Int,
    uniqueBuyers: Int,
    activeSubsCount: Int,
    validOrders: List<Order>,
    usersCount: Int,
) {
    val topArea = remember(validOrders) {
        validOrders.groupBy { it.area.ifBlank { "General" } }
            .maxByOrNull { (_, list) -> list.sumOf { it.totalPaise } }
    }
    val insights = remember(revenuePaise, lowStockProducts, pausedSubsCount, openTickets, uniqueBuyers, activeSubsCount, topArea, usersCount) {
        buildList {
            if (lowStockProducts.isNotEmpty()) {
                add(Icons.Rounded.WarningAmber to "${lowStockProducts.size} product${if (lowStockProducts.size == 1) "" else "s"} running low on stock (≤10 units): ${lowStockProducts.take(2).joinToString { it.name }}. Restock soon.")
            }
            if (pausedSubsCount > 0) {
                add(Icons.Rounded.AutoAwesome to "$pausedSubsCount paused subscription${if (pausedSubsCount == 1) "" else "s"} — offer a morning slot switch or quick wallet bonus to win back.")
            }
            if (openTickets > 0) {
                add(Icons.Rounded.SupportAgent to "$openTickets open support ticket${if (openTickets == 1) "" else "s"} awaiting reply — fast refunds protect daily habit retention.")
            }
            if (topArea != null) {
                val areaRev = formatRupees(topArea.value.sumOf { it.totalPaise })
                add(Icons.Rounded.TrendingUp to "Top demand area: ${topArea.key} ($areaRev across ${topArea.value.size} orders). Prioritize early 5–6 AM rider coverage there.")
            }
            if (uniqueBuyers > activeSubsCount && uniqueBuyers > 0) {
                add(Icons.Rounded.Lightbulb to "${uniqueBuyers - activeSubsCount} one-time buyer${if (uniqueBuyers - activeSubsCount == 1) "" else "s"} haven't subscribed yet — promote Weekend or Custom day plans.")
            }
            if (isEmpty()) {
                add(Icons.Rounded.Inventory2 to "$usersCount registered user${if (usersCount == 1) "" else "s"} ready. Share your morning flower catalog to populate live growth insights.")
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Lightbulb, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Growth insights", style = MaterialTheme.typography.titleMedium)
            }
            insights.forEach { (icon, text) ->
                Row(verticalAlignment = Alignment.Top) {
                    Icon(icon, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp).padding(top = 2.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun RevenueTrendChartCard(validOrders: List<Order>) {
    val buckets = remember(validOrders) {
        val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val labelFmt = SimpleDateFormat("EEE", Locale.US)
        val revenueByDay = mutableMapOf<String, Long>()
        validOrders.forEach { ord ->
            val date = ord.createdAt?.toDate() ?: return@forEach
            val key = dayFmt.format(date)
            revenueByDay[key] = (revenueByDay[key] ?: 0L) + ord.totalPaise
        }
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -6)
        (0..6).map {
            val key = dayFmt.format(cal.time)
            val label = labelFmt.format(cal.time).take(2)
            val total = revenueByDay[key] ?: 0L
            cal.add(Calendar.DAY_OF_YEAR, 1)
            label to total
        }
    }
    val maxVal = buckets.maxOfOrNull { it.second }?.coerceAtLeast(1L) ?: 1L
    val weekTotal = buckets.sumOf { it.second }

    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("7-day revenue trend", style = MaterialTheme.typography.titleMedium)
                Text(formatRupees(weekTotal), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                buckets.forEach { (dayLabel, amount) ->
                    val frac = (amount.toFloat() / maxVal.toFloat()).coerceIn(if (amount > 0L) 0.08f else 0.03f, 1f)
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                    ) {
                        if (amount > 0L) {
                            Text(
                                text = "₹${amount / 100L}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                            Spacer(Modifier.height(4.dp))
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.72f)
                                .fillMaxHeight(frac * 0.72f)
                                .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                                .background(
                                    if (amount > 0L) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant
                                ),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(dayLabel, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

@Composable
private fun OrderFunnelCard(orders: List<Order>) {
    val stages = remember(orders) {
        listOf(
            "Placed" to orders.count { it.parsedStatus == OrderStatus.PLACED },
            "Confirmed" to orders.count { it.parsedStatus == OrderStatus.CONFIRMED },
            "Packed" to orders.count { it.parsedStatus == OrderStatus.PACKED },
            "Out for Delivery" to orders.count { it.parsedStatus == OrderStatus.OUT_FOR_DELIVERY },
            "Delivered" to orders.count { it.parsedStatus == OrderStatus.DELIVERED },
            "Cancelled/Failed" to orders.count { it.parsedStatus == OrderStatus.CANCELLED || it.parsedStatus == OrderStatus.FAILED },
        )
    }
    val total = orders.size.coerceAtLeast(1)

    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Order fulfillment funnel", style = MaterialTheme.typography.titleMedium)
            stages.forEach { (label, count) ->
                val tint = when (label) {
                    "Delivered" -> StatusDelivered
                    "Cancelled/Failed" -> StatusSkipped
                    "Out for Delivery" -> StatusActive
                    else -> MaterialTheme.colorScheme.primary
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(label, style = MaterialTheme.typography.bodySmall)
                        Text(count.toString(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    }
                    LinearProgressIndicator(
                        progress = { (count.toFloat() / total.toFloat()).coerceIn(0f, 1f) },
                        color = tint,
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                    )
                }
            }
        }
    }
}

@Composable
private fun TopProductsCard(
    products: List<Product>,
    validOrders: List<Order>,
    activeSubs: List<Subscription>,
) {
    val ranked = remember(products, validOrders, activeSubs) {
        products.map { p ->
            val orderHits = validOrders.count { it.itemsSummary.contains(p.name, ignoreCase = true) }
            val subHits = activeSubs.count { it.productId == p.id || it.productName.equals(p.name, ignoreCase = true) }
            Triple(p, orderHits, subHits)
        }.filter { it.second > 0 || it.third > 0 }
            .sortedByDescending { it.second * 2 + it.third * 3 }
            .take(5)
    }

    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Top products & subscriber demand", style = MaterialTheme.typography.titleMedium)
            if (ranked.isEmpty()) {
                Text("Order and subscription activity will rank your bestsellers here.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                ranked.forEach { (p, orderHits, subHits) ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            BhogProductImage(p.imageKey, p.name, modifier = Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)))
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(p.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text("Stock ${p.stockQty} · ${formatRupees(p.pricePaise)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Text("$orderHits ord · $subHits sub", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun RevenueByAreaCard(validOrders: List<Order>) {
    val byArea = remember(validOrders) {
        validOrders.groupBy { it.area.ifBlank { "General" } }
            .mapValues { (_, list) -> list.sumOf { it.totalPaise } }
            .entries.sortedByDescending { it.value }
    }
    val maxArea = byArea.maxOfOrNull { it.value }?.coerceAtLeast(1L) ?: 1L
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Revenue by delivery area", style = MaterialTheme.typography.titleMedium)
            if (byArea.isEmpty()) {
                Text("No revenue data yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                byArea.take(6).forEach { (area, total) ->
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(area, style = MaterialTheme.typography.bodySmall)
                            Text(formatRupees(total), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        }
                        LinearProgressIndicator(
                            progress = { (total.toFloat() / maxArea.toFloat()).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PaymentMixCard(validOrders: List<Order>, totalRevenuePaise: Long) {
    val byMethod = remember(validOrders) {
        validOrders.groupBy { it.paymentMethod }
            .mapValues { (_, list) -> list.size to list.sumOf { it.totalPaise } }
    }
    val denom = totalRevenuePaise.coerceAtLeast(1L)
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Payment method mix", style = MaterialTheme.typography.titleMedium)
            if (byMethod.isEmpty()) {
                Text("Orders will appear here as customers pay.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                byMethod.forEach { (method, pair) ->
                    val pct = (pair.second * 100L) / denom
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("$method (${pair.first} orders · $pct%)", style = MaterialTheme.typography.bodySmall)
                            Text(formatRupees(pair.second), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        }
                        LinearProgressIndicator(
                            progress = { (pair.second.toFloat() / denom.toFloat()).coerceIn(0f, 1f) },
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                        )
                    }
                }
            }
        }
    }
}
