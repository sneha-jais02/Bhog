package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.Order
import com.example.data.OrderStatus
import com.example.data.SiteSettings
import com.example.data.SupportTicket
import com.example.data.TicketStatus
import com.example.data.formatRupees
import com.example.ui.theme.StatusDelivered
import com.example.ui.theme.StatusSkipped

@Composable
fun DeliveryPartnerContent(
    orders: List<Order>,
    onAdvanceOrder: (Order, OrderStatus, String, String) -> Unit,
) {
    val context = LocalContext.current
    val deliveredOrders = remember(orders) { orders.filter { it.parsedStatus == OrderStatus.DELIVERED } }
    val activeRoute = remember(orders) {
        orders.filter {
            it.parsedStatus in listOf(
                OrderStatus.PLACED,
                OrderStatus.CONFIRMED,
                OrderStatus.PACKED,
                OrderStatus.OUT_FOR_DELIVERY,
            )
        }.sortedWith(compareBy<Order> { it.area.lowercase() }.thenBy { it.slot })
    }
    val groupedByArea = remember(activeRoute) {
        activeRoute.groupBy { it.area.ifBlank { "General Route" } }
    }
    var selectedAreaFilter by remember { mutableStateOf<String?>(null) }
    val areas = remember(groupedByArea) { groupedByArea.keys.toList() }
    val visibleGroups = remember(groupedByArea, selectedAreaFilter) {
        if (selectedAreaFilter == null || selectedAreaFilter !in groupedByArea) groupedByArea
        else groupedByArea.filterKeys { it == selectedAreaFilter }
    }
    val earningsPaise = deliveredOrders.size * 2500L

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Earnings & Route Summary
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard("Pending drops", activeRoute.size.toString(), Modifier.weight(1f))
                KpiCard("Delivered", deliveredOrders.size.toString(), Modifier.weight(1f))
                KpiCard("Earnings", formatRupees(earningsPaise), Modifier.weight(1f))
            }
        }
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Today's earnings summary", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "${deliveredOrders.size} drops × ₹25 base payout · ${areas.size} active area${if (areas.size == 1) "" else "s"}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Text(
                        text = formatRupees(earningsPaise),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // Area Filter Chips
        if (areas.size > 1) {
            item {
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedAreaFilter == null,
                        onClick = { selectedAreaFilter = null },
                        label = { Text("All areas (${activeRoute.size})") },
                    )
                    areas.forEach { area ->
                        FilterChip(
                            selected = selectedAreaFilter == area,
                            onClick = { selectedAreaFilter = if (selectedAreaFilter == area) null else area },
                            label = { Text("$area (${groupedByArea[area]?.size ?: 0})") },
                        )
                    }
                }
            }
        }

        if (activeRoute.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.CheckCircle,
                    title = "Morning route clear",
                    subtitle = "All scheduled orders have been delivered. Enjoy a peaceful morning!",
                )
            }
        } else {
            visibleGroups.forEach { (areaName, areaOrders) ->
                item(key = "area_header_$areaName") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.LocationOn, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(areaName, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.secondary)
                        }
                        StatusPill(
                            label = "${areaOrders.size} drop${if (areaOrders.size == 1) "" else "s"}",
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                items(areaOrders, key = { it.id }) { order ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("#${order.id.takeLast(5).uppercase()} · ${order.slot}", style = MaterialTheme.typography.titleSmall)
                                OrderStatusPill(order.parsedStatus)
                            }
                            OrderTypeBadge(sourceType = order.sourceType)
                            Text(
                                text = "${order.customerName} — ${order.addressText}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(order.itemsSummary, style = MaterialTheme.typography.bodyMedium)
                            if (!order.deliveryNote.isNullOrBlank()) {
                                Text(
                                    text = "Note: ${order.deliveryNote}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }

                            Spacer(Modifier.height(2.dp))
                            @OptIn(ExperimentalLayoutApi::class)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val query = Uri.encode("${order.addressText} ${order.pincode}".trim())
                                        val mapIntent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$query"))
                                        runCatching { context.startActivity(mapIntent) }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.testTag("delivery_map_button"),
                                ) {
                                    Icon(Icons.Rounded.Directions, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Map")
                                }
                                if (order.customerPhone.isNotBlank()) {
                                    OutlinedButton(
                                        onClick = {
                                            val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${order.customerPhone}"))
                                            runCatching { context.startActivity(dialIntent) }
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.testTag("delivery_call_button"),
                                    ) {
                                        Icon(Icons.Rounded.Call, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Call")
                                    }
                                }
                                if (order.parsedStatus != OrderStatus.OUT_FOR_DELIVERY) {
                                    Button(
                                        onClick = {
                                            onAdvanceOrder(
                                                order,
                                                OrderStatus.OUT_FOR_DELIVERY,
                                                "Arriving in 15 mins",
                                                "Partner picked up flowers and is en route.",
                                            )
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.testTag("delivery_pickup_button"),
                                    ) { Text("Picked up") }
                                } else {
                                    Button(
                                        onClick = {
                                            onAdvanceOrder(
                                                order,
                                                OrderStatus.DELIVERED,
                                                "Delivered at doorstep",
                                                "Fresh flowers placed safely at doorstep.",
                                            )
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.testTag("delivery_complete_button"),
                                    ) { Text("Delivered") }
                                    TextButton(
                                        onClick = {
                                            onAdvanceOrder(
                                                order,
                                                OrderStatus.FAILED,
                                                "Delivery attempt missed",
                                                "Customer unavailable during morning slot.",
                                            )
                                        },
                                    ) { Text("Failed", color = StatusSkipped) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SupportDeskContent(
    orders: List<Order>,
    tickets: List<SupportTicket>,
    settings: SiteSettings,
    onResolveTicket: (SupportTicket, String, Long) -> Unit,
    onRescheduleOrder: (Order, String, String) -> Unit,
    onCreditWallet: (String, Long, String, String?) -> Unit,
) {
    var orderQuery by remember { mutableStateOf("") }
    var selectedTicket by remember { mutableStateOf<SupportTicket?>(null) }
    var rescheduleTarget by remember { mutableStateOf<Order?>(null) }
    var creditTarget by remember { mutableStateOf<Order?>(null) }

    val matchingOrders = remember(orders, orderQuery) {
        val q = orderQuery.trim().lowercase()
        if (q.isEmpty()) orders.take(5)
        else orders.filter { o ->
            o.id.lowercase().contains(q) ||
                o.customerName.lowercase().contains(q) ||
                o.customerPhone.lowercase().contains(q) ||
                o.area.lowercase().contains(q) ||
                o.itemsSummary.lowercase().contains(q)
        }.take(10)
    }
    val openCount = remember(tickets) { tickets.count { it.parsedStatus == TicketStatus.OPEN || it.parsedStatus == TicketStatus.IN_PROGRESS } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard("Open tickets", openCount.toString(), Modifier.weight(1f))
                KpiCard("Total tickets", tickets.size.toString(), Modifier.weight(1f))
                KpiCard("Orders", orders.size.toString(), Modifier.weight(1f))
            }
        }

        // Order Lookup & Quick Actions (Reschedule / Wallet Credit)
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Order lookup", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = orderQuery,
                        onValueChange = { orderQuery = it },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Rounded.Search, null) },
                        placeholder = { Text("Search order ID, customer, phone, or area") },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("support_order_search_input"),
                    )
                    if (matchingOrders.isEmpty()) {
                        Text(
                            text = "No matching orders found.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        matchingOrders.forEach { ord ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("#${ord.id.takeLast(5).uppercase()} · ${ord.customerName}", style = MaterialTheme.typography.titleSmall)
                                        OrderStatusPill(ord.parsedStatus)
                                    }
                                    OrderTypeBadge(sourceType = ord.sourceType)
                                    Text(
                                        text = "${ord.slot} · ${ord.area} · ${formatRupees(ord.totalPaise)} (${ord.paymentMethod})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(ord.itemsSummary, style = MaterialTheme.typography.bodySmall)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (ord.parsedStatus !in listOf(OrderStatus.DELIVERED, OrderStatus.CANCELLED)) {
                                            OutlinedButton(
                                                onClick = { rescheduleTarget = ord },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.testTag("support_reschedule_button"),
                                            ) {
                                                Icon(Icons.Rounded.Schedule, null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Reschedule")
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = { creditTarget = ord },
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.testTag("support_credit_wallet_button"),
                                        ) {
                                            Icon(Icons.Rounded.AccountBalanceWallet, null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Wallet credit")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Tickets Queue
        item {
            Text("Support tickets (${tickets.size})", style = MaterialTheme.typography.titleLarge)
        }
        if (tickets.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.CheckCircle,
                    title = "Inbox clear",
                    subtitle = "No customer support tickets waiting right now.",
                )
            }
        } else {
            items(tickets, key = { it.id }) { ticket ->
                val linkedOrder = remember(orders, ticket.orderId) {
                    if (ticket.orderId.isBlank()) null
                    else orders.firstOrNull { it.id == ticket.orderId || it.id.endsWith(ticket.orderId, ignoreCase = true) }
                }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(ticket.subject, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            StatusPill(ticket.parsedStatus.label, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary)
                        }
                        Text(
                            text = "${ticket.customerName} · ${ticket.category}" + (if (ticket.orderId.isNotBlank()) " · #${ticket.orderId.takeLast(5).uppercase()}" else ""),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(ticket.description, style = MaterialTheme.typography.bodyMedium)
                        if (ticket.parsedStatus == TicketStatus.OPEN || ticket.parsedStatus == TicketStatus.IN_PROGRESS) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { selectedTicket = ticket }, shape = RoundedCornerShape(10.dp)) {
                                    Text("Reply / Refund")
                                }
                                if (linkedOrder != null && linkedOrder.parsedStatus !in listOf(OrderStatus.DELIVERED, OrderStatus.CANCELLED)) {
                                    OutlinedButton(onClick = { rescheduleTarget = linkedOrder }, shape = RoundedCornerShape(10.dp)) {
                                        Text("Reschedule")
                                    }
                                }
                            }
                        } else if (!ticket.resolutionNote.isNullOrBlank()) {
                            Text("Resolution: ${ticket.resolutionNote}", style = MaterialTheme.typography.bodySmall, color = StatusDelivered)
                        }
                    }
                }
            }
        }
    }

    selectedTicket?.let { t ->
        var reply by remember(t.id) { mutableStateOf("Sorry for the inconvenience! We have credited your Bhog Wallet.") }
        var refundText by remember(t.id) { mutableStateOf("0") }
        AlertDialog(
            onDismissRequest = { selectedTicket = null },
            title = { Text("Resolve ticket") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = reply, onValueChange = { reply = it }, label = { Text("Reply message") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = refundText,
                        onValueChange = { refundText = it.filter(Char::isDigit).take(5) },
                        label = { Text("Wallet refund credit (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val refundPaise = (refundText.toLongOrNull() ?: 0L) * 100L
                    onResolveTicket(t, reply, refundPaise)
                    selectedTicket = null
                }) { Text("Send") }
            },
            dismissButton = { TextButton(onClick = { selectedTicket = null }) { Text("Cancel") } },
        )
    }

    rescheduleTarget?.let { ord ->
        var selectedSlot by remember(ord.id) { mutableStateOf(settings.deliverySlots.firstOrNull { it != ord.slot } ?: ord.slot) }
        var note by remember(ord.id) { mutableStateOf("Rescheduled at customer's request.") }
        AlertDialog(
            onDismissRequest = { rescheduleTarget = null },
            title = { Text("Reschedule #${ord.id.takeLast(5).uppercase()}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Current slot: ${ord.slot} · ${ord.area}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        settings.deliverySlots.forEach { slot ->
                            FilterChip(
                                selected = selectedSlot == slot,
                                onClick = { selectedSlot = slot },
                                label = { Text(slot) },
                            )
                        }
                    }
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Tracking note") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    onRescheduleOrder(ord, selectedSlot, note)
                    rescheduleTarget = null
                }) { Text("Confirm") }
            },
            dismissButton = { TextButton(onClick = { rescheduleTarget = null }) { Text("Cancel") } },
        )
    }

    creditTarget?.let { ord ->
        var amountText by remember(ord.id) { mutableStateOf("50") }
        var reason by remember(ord.id) { mutableStateOf("Goodwill credit for #${ord.id.takeLast(5).uppercase()}") }
        val amtRupees = amountText.toLongOrNull() ?: 0L
        AlertDialog(
            onDismissRequest = { creditTarget = null },
            title = { Text("Issue wallet credit") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Customer: ${ord.customerName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it.filter(Char::isDigit).take(5) },
                        label = { Text("Credit amount (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Reason") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreditWallet(ord.userId, amtRupees * 100L, reason, ord.id)
                        creditTarget = null
                    },
                    enabled = amtRupees in 1..10000,
                ) { Text("Credit ₹$amtRupees") }
            },
            dismissButton = { TextButton(onClick = { creditTarget = null }) { Text("Cancel") } },
        )
    }
}
