package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import com.example.data.BrandThemePreset
import com.example.data.Category
import com.example.data.Order
import com.example.data.OrderStatus
import com.example.data.Product
import com.example.data.SiteSettings
import com.example.data.Subscription
import com.example.data.SupportTicket
import com.example.data.TicketStatus
import com.example.data.UserProfile
import com.example.data.UserRole
import com.example.data.formatRupees
import com.example.ui.theme.StatusDelivered
import com.example.ui.theme.StatusSkipped

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoleWorkspaceScreen(
    role: UserRole,
    settings: SiteSettings,
    categories: List<Category>,
    products: List<Product>,
    orders: List<Order>,
    subscriptions: List<Subscription>,
    tickets: List<SupportTicket>,
    users: List<UserProfile>,
    isBusy: Boolean,
    onBack: () -> Unit,
    onThemeSelect: (BrandThemePreset) -> Unit,
    onSaveSettings: (SiteSettings) -> Unit,
    onSaveProduct: (String?, String, String, Category, Double, String, String, String, String, Long, Boolean, () -> Unit) -> Unit,
    onAdvanceOrder: (Order, OrderStatus, String, String) -> Unit,
    onResolveTicket: (SupportTicket, String, Long) -> Unit,
    onUpdateUserRole: (String, UserRole) -> Unit,
    onRunNightlyCycle: () -> Unit,
) {
    BackHandler(onBack = onBack)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(role.label, style = MaterialTheme.typography.titleLarge)
                        Text("Live Firestore operations", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("workspace_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            when (role) {
                UserRole.ADMIN -> AdminDashboardContent(
                    settings = settings,
                    orders = orders,
                    subscriptions = subscriptions,
                    tickets = tickets,
                    users = users,
                    isBusy = isBusy,
                    onThemeSelect = onThemeSelect,
                    onSaveSettings = onSaveSettings,
                    onUpdateUserRole = onUpdateUserRole,
                    onRunNightlyCycle = onRunNightlyCycle,
                )
                UserRole.VENDOR -> VendorPortalContent(
                    categories = categories,
                    products = products,
                    orders = orders,
                    onSaveProduct = onSaveProduct,
                    onAdvanceOrder = onAdvanceOrder,
                )
                UserRole.DELIVERY -> DeliveryPartnerContent(
                    orders = orders,
                    onAdvanceOrder = onAdvanceOrder,
                )
                UserRole.SUPPORT -> SupportDeskContent(
                    tickets = tickets,
                    onResolveTicket = onResolveTicket,
                )
                UserRole.CUSTOMER -> Unit
            }
        }
    }
}

@Composable
private fun AdminDashboardContent(
    settings: SiteSettings,
    orders: List<Order>,
    subscriptions: List<Subscription>,
    tickets: List<SupportTicket>,
    users: List<UserProfile>,
    isBusy: Boolean,
    onThemeSelect: (BrandThemePreset) -> Unit,
    onSaveSettings: (SiteSettings) -> Unit,
    onUpdateUserRole: (String, UserRole) -> Unit,
    onRunNightlyCycle: () -> Unit,
) {
    var shopName by remember(settings.shopName) { mutableStateOf(settings.shopName) }
    var heroTitle by remember(settings.heroTitle) { mutableStateOf(settings.heroTitle) }
    var pincodesCsv by remember(settings.servicePincodes) { mutableStateOf(settings.servicePincodes.joinToString(", ")) }
    val revenuePaise = remember(orders) { orders.filter { it.parsedStatus != OrderStatus.CANCELLED }.sumOf { it.totalPaise } }
    val openTickets = remember(tickets) { tickets.count { it.parsedStatus == TicketStatus.OPEN } }
    val activeSubs = remember(subscriptions) { subscriptions.count { it.status == "ACTIVE" } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // KPI Summary
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard("Revenue", formatRupees(revenuePaise), Modifier.weight(1f))
                KpiCard("Orders", orders.size.toString(), Modifier.weight(1f))
                KpiCard("Active Subs", activeSubs.toString(), Modifier.weight(1f))
                KpiCard("Open", openTickets.toString(), Modifier.weight(1f))
            }
        }

        // No-Code Brand Theme Customizer (PDF Page 7!)
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Brand theme (no-code)", style = MaterialTheme.typography.titleLarge)
                    Text("Changes colors across every screen instantly.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    BrandThemePreset.entries.forEach { preset ->
                        ThemePresetSelectorCard(
                            preset = preset,
                            selected = settings.parsedTheme == preset,
                            onSelect = { onThemeSelect(preset) },
                        )
                    }
                }
            }
        }

        // Shop name, Hero banner & Served Pincodes
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Storefront copy & pincodes", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(value = shopName, onValueChange = { shopName = it }, label = { Text("Shop name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = heroTitle, onValueChange = { heroTitle = it }, label = { Text("Hero banner title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = pincodesCsv, onValueChange = { pincodesCsv = it }, label = { Text("Served pincodes (comma-separated)") }, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            val pins = pincodesCsv.split(",").map { it.trim() }.filter { it.length == 6 && it.all(Char::isDigit) }
                            onSaveSettings(
                                settings.copy(
                                    shopName = shopName,
                                    heroTitle = heroTitle,
                                    servicePincodes = if (pins.isNotEmpty()) pins else settings.servicePincodes,
                                )
                            )
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("Save storefront settings")
                    }
                }
            }
        }

        // Nightly Subscription Cycle Trigger (PDF Page 9)
        item {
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
                        Text("Generate tomorrow's tasks & auto-debit wallets for active plans.", style = MaterialTheme.typography.bodySmall)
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
        }

        // Staff Roles Management
        item {
            Text("Users & roles (${users.size})", style = MaterialTheme.typography.titleLarge)
        }
        items(users, key = { it.userId.ifBlank { it.id } }) { u ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(u.displayName, style = MaterialTheme.typography.titleSmall)
                    Text("${u.email} · Wallet ${formatRupees(u.walletBalancePaise)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(UserRole.CUSTOMER, UserRole.VENDOR, UserRole.DELIVERY, UserRole.SUPPORT).forEach { r ->
                            FilterChip(
                                selected = u.parsedRole == r,
                                onClick = { onUpdateUserRole(u.userId.ifBlank { u.id }, r) },
                                label = { Text(r.name.take(4), style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiCard(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun VendorPortalContent(
    categories: List<Category>,
    products: List<Product>,
    orders: List<Order>,
    onSaveProduct: (String?, String, String, Category, Double, String, String, String, String, Long, Boolean, () -> Unit) -> Unit,
    onAdvanceOrder: (Order, OrderStatus, String, String) -> Unit,
) {
    var showAddProduct by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Incoming orders", style = MaterialTheme.typography.titleLarge)
                Button(onClick = { showAddProduct = true }, shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add product")
                }
            }
        }
        items(orders.filter { it.parsedStatus in listOf(OrderStatus.PLACED, OrderStatus.CONFIRMED) }, key = { it.id }) { order ->
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("#${order.id.takeLast(5).uppercase()} · ${order.slot}", style = MaterialTheme.typography.titleSmall)
                        OrderStatusPill(order.parsedStatus)
                    }
                    Text(order.itemsSummary, style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (order.parsedStatus == OrderStatus.PLACED) {
                            Button(
                                onClick = { onAdvanceOrder(order, OrderStatus.CONFIRMED, "Preparing for ${order.slot}", "Order confirmed by sanctuary.") },
                                shape = RoundedCornerShape(10.dp),
                            ) { Text("Confirm") }
                        }
                        OutlinedButton(
                            onClick = { onAdvanceOrder(order, OrderStatus.PACKED, "Packed · awaiting rider", "Fresh blossoms wrapped in damp muslin.") },
                            shape = RoundedCornerShape(10.dp),
                        ) { Text("Mark Packed") }
                    }
                }
            }
        }
        item { Text("Catalog (${products.size})", style = MaterialTheme.typography.titleLarge) }
        items(products, key = { it.id }) { p ->
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    BhogProductImage(p.imageKey, p.name, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(p.name, style = MaterialTheme.typography.titleSmall)
                        Text("${p.unit} · Stock ${p.stockQty} · ${formatRupees(p.pricePaise)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    if (showAddProduct && categories.isNotEmpty()) {
        AddProductDialog(
            categories = categories,
            onDismiss = { showAddProduct = false },
            onSave = { name, desc, cat, price, unit, imgKey, kw, origin, stock, sub ->
                onSaveProduct(null, name, desc, cat, price, unit, imgKey, kw, origin, stock, sub) { showAddProduct = false }
            },
        )
    }
}

@Composable
private fun AddProductDialog(
    categories: List<Category>,
    onDismiss: () -> Unit,
    onSave: (String, String, Category, Double, String, String, String, String, Long, Boolean) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("65") }
    var unit by remember { mutableStateOf("250 g") }
    var origin by remember { mutableStateOf("Kashi Farm") }
    var keywords by remember { mutableStateOf("pooja puja fresh") }
    var stock by remember { mutableStateOf("50") }
    var subscribable by remember { mutableStateOf(true) }
    var selectedCat by remember { mutableStateOf(categories.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add catalog product") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Product name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Short description") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = price, onValueChange = { price = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Price (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Unit") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categories.take(3).forEach { cat ->
                        FilterChip(selected = selectedCat.id == cat.id, onClick = { selectedCat = cat }, label = { Text(cat.name, style = MaterialTheme.typography.labelSmall) })
                    }
                }
                OutlinedTextField(value = keywords, onValueChange = { keywords = it }, label = { Text("Search synonyms") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = subscribable, onCheckedChange = { subscribable = it })
                    Text("Allow daily morning subscription", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name, desc, selectedCat, price.toDoubleOrNull() ?: 50.0,
                        unit, selectedCat.imageKey, keywords, origin, stock.toLongOrNull() ?: 50L, subscribable,
                    )
                },
                enabled = name.trim().length >= 2,
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun DeliveryPartnerContent(
    orders: List<Order>,
    onAdvanceOrder: (Order, OrderStatus, String, String) -> Unit,
) {
    val context = LocalContext.current
    val deliveredCount = remember(orders) { orders.count { it.parsedStatus == OrderStatus.DELIVERED } }
    val activeRoute = remember(orders) {
        orders.filter { it.parsedStatus in listOf(OrderStatus.PLACED, OrderStatus.CONFIRMED, OrderStatus.PACKED, OrderStatus.OUT_FOR_DELIVERY) }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard("Pending drops", activeRoute.size.toString(), Modifier.weight(1f))
                KpiCard("Delivered", deliveredCount.toString(), Modifier.weight(1f))
                KpiCard("Earnings", formatRupees(deliveredCount * 2500L), Modifier.weight(1f))
            }
        }
        if (activeRoute.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.CheckCircle,
                    title = "Morning route clear",
                    subtitle = "All scheduled orders have been delivered or confirmed.",
                )
            }
        } else {
            items(activeRoute, key = { it.id }) { order ->
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${order.area} · ${order.slot}", style = MaterialTheme.typography.titleMedium)
                            OrderStatusPill(order.parsedStatus)
                        }
                        Text("${order.customerName} — ${order.addressText}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(order.itemsSummary, style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (order.customerPhone.isNotBlank()) {
                                OutlinedButton(
                                    onClick = { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${order.customerPhone}"))) },
                                    shape = RoundedCornerShape(10.dp),
                                ) {
                                    Icon(Icons.Rounded.Call, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Call")
                                }
                            }
                            if (order.parsedStatus != OrderStatus.OUT_FOR_DELIVERY) {
                                Button(
                                    onClick = { onAdvanceOrder(order, OrderStatus.OUT_FOR_DELIVERY, "Arriving in 15 mins", "Partner picked up flowers and is en route.") },
                                    shape = RoundedCornerShape(10.dp),
                                ) { Text("Out for Delivery") }
                            } else {
                                Button(
                                    onClick = { onAdvanceOrder(order, OrderStatus.DELIVERED, "Delivered at doorstep", "Fresh flowers placed safely at doorstep.") },
                                    shape = RoundedCornerShape(10.dp),
                                ) { Text("Mark Delivered") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SupportDeskContent(
    tickets: List<SupportTicket>,
    onResolveTicket: (SupportTicket, String, Long) -> Unit,
) {
    var selectedTicket by remember { mutableStateOf<SupportTicket?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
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
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(ticket.subject, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            StatusPill(ticket.parsedStatus.label, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary)
                        }
                        Text("${ticket.customerName} · ${ticket.category}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(ticket.description, style = MaterialTheme.typography.bodyMedium)
                        if (ticket.parsedStatus == TicketStatus.OPEN || ticket.parsedStatus == TicketStatus.IN_PROGRESS) {
                            Button(onClick = { selectedTicket = ticket }, shape = RoundedCornerShape(10.dp)) {
                                Text("Reply / Issue Refund")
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
        var reply by remember { mutableStateOf("Sorry for the inconvenience! We have credited your Bhog Wallet.") }
        var refundText by remember { mutableStateOf("0") }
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
}
