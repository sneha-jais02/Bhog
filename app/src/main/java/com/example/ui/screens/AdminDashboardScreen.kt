package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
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
import com.example.data.UserProfile
import com.example.data.UserRole
import com.example.data.formatRupees
import com.example.ui.theme.StatusSkipped

private enum class AdminSection(val label: String) {
    OVERVIEW("Reports"),
    CATALOG("Catalog"),
    ORDERS("Orders"),
    USERS("Users"),
    BRAND("Brand"),
}

@Composable
fun AdminDashboardContent(
    currentUserId: String,
    settings: SiteSettings,
    categories: List<Category>,
    products: List<Product>,
    orders: List<Order>,
    subscriptions: List<Subscription>,
    tickets: List<SupportTicket>,
    users: List<UserProfile>,
    isBusy: Boolean,
    onThemeSelect: (BrandThemePreset) -> Unit,
    onSaveSettings: (SiteSettings) -> Unit,
    onSaveCategory: (String?, String, String, String, Long, Boolean, () -> Unit) -> Unit,
    onDeleteCategory: (String) -> Unit,
    onSaveProduct: (String?, String, String, Category, Double, String, String, String, String, Long, Boolean, Boolean, () -> Unit) -> Unit,
    onDeleteProduct: (String, () -> Unit) -> Unit,
    onAdvanceOrder: (Order, OrderStatus, String, String) -> Unit,
    onUpdateUserRole: (String, UserRole) -> Unit,
    onRunNightlyCycle: () -> Unit,
    onSwitchWorkspace: (UserRole) -> Unit,
    onOpenCustomerStore: () -> Unit,
) {
    var section by remember { mutableStateOf(AdminSection.OVERVIEW) }
    var editingCategory by remember { mutableStateOf<Category?>(null) }
    var showNewCategory by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var showNewProduct by remember { mutableStateOf(false) }
    var orderStatusFilter by remember { mutableStateOf<OrderStatus?>(null) }
    var userRoleFilter by remember { mutableStateOf<UserRole?>(null) }
    var userQuery by remember { mutableStateOf("") }

    val roleCounts = remember(users) {
        UserRole.entries.associateWith { r -> users.count { it.parsedRole == r } }
    }
    val trimmedQuery = userQuery.trim().lowercase()
    val shownUsers = remember(users, userRoleFilter, trimmedQuery) {
        users.filter { u ->
            val matchesRole = userRoleFilter == null || u.parsedRole == userRoleFilter
            val matchesQuery = trimmedQuery.isEmpty() ||
                u.displayName.lowercase().contains(trimmedQuery) ||
                u.email.lowercase().contains(trimmedQuery) ||
                u.phone.lowercase().contains(trimmedQuery)
            matchesRole && matchesQuery
        }
    }
    val ordersByUser = remember(orders) { orders.groupBy { it.userId }.mapValues { it.value.size } }
    val productsByVendor = remember(products) { products.groupBy { it.vendorId }.mapValues { it.value.size } }
    val deliveredByPartner = remember(orders) {
        orders.filter { it.parsedStatus == OrderStatus.DELIVERED && !it.deliveryPartnerId.isNullOrBlank() }
            .groupBy { it.deliveryPartnerId.orEmpty() }
            .mapValues { it.value.size }
    }

    Column(modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp)) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(AdminSection.entries) { tab ->
                FilterChip(
                    selected = section == tab,
                    onClick = { section = tab },
                    label = { Text(tab.label) },
                    modifier = Modifier.testTag("admin_tab_${tab.name.lowercase()}"),
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when (section) {
                AdminSection.OVERVIEW -> {
                    item {
                        AdminSalesAnalyticsContent(
                            orders = orders,
                            products = products,
                            subscriptions = subscriptions,
                            tickets = tickets,
                            users = users,
                            isBusy = isBusy,
                            onRunNightlyCycle = onRunNightlyCycle,
                            onSwitchWorkspace = onSwitchWorkspace,
                            onOpenCustomerStore = onOpenCustomerStore,
                        )
                    }
                }

                AdminSection.CATALOG -> {
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Categories (${categories.size})", style = MaterialTheme.typography.titleLarge)
                            Button(onClick = { showNewCategory = true }, shape = RoundedCornerShape(12.dp)) {
                                Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add")
                            }
                        }
                    }
                    items(categories, key = { it.id }) { cat ->
                        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                BhogProductImage(cat.imageKey, cat.name, modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)))
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cat.name, style = MaterialTheme.typography.titleSmall)
                                    Text("Order ${cat.sortOrder} · ${if (cat.active) "Visible" else "Hidden"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { editingCategory = cat }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit category")
                                }
                                IconButton(onClick = { onDeleteCategory(cat.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete category")
                                }
                            }
                        }
                    }
                    item {
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Products (${products.size})", style = MaterialTheme.typography.titleLarge)
                            Button(onClick = { showNewProduct = true }, shape = RoundedCornerShape(12.dp), enabled = categories.isNotEmpty()) {
                                Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add product")
                            }
                        }
                    }
                    items(products, key = { it.id }) { p ->
                        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                BhogProductImage(p.imageKey, p.name, modifier = Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)))
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(p.name, style = MaterialTheme.typography.titleSmall)
                                        if (p.stockQty <= 10L) {
                                            StatusPill("Low stock", StatusSkipped.copy(alpha = 0.16f), StatusSkipped)
                                        }
                                    }
                                    Text(
                                        "${formatRupees(p.pricePaise)} / ${p.unit} · Stock ${p.stockQty} · ${if (p.active) "Active" else "Hidden"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (p.vendorName.isNotBlank()) {
                                        Text("Vendor: ${p.vendorName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                IconButton(
                                    onClick = { editingProduct = p },
                                    modifier = Modifier.testTag("admin_edit_product_${p.id}"),
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit product")
                                }
                            }
                        }
                    }
                }

                AdminSection.ORDERS -> {
                    item {
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            FilterChip(selected = orderStatusFilter == null, onClick = { orderStatusFilter = null }, label = { Text("All (${orders.size})") })
                            listOf(OrderStatus.PLACED, OrderStatus.CONFIRMED, OrderStatus.PACKED, OrderStatus.OUT_FOR_DELIVERY, OrderStatus.DELIVERED).forEach { st ->
                                FilterChip(
                                    selected = orderStatusFilter == st,
                                    onClick = { orderStatusFilter = if (orderStatusFilter == st) null else st },
                                    label = { Text(st.label, style = MaterialTheme.typography.labelSmall) },
                                )
                            }
                        }
                    }
                    val shownOrders = if (orderStatusFilter == null) orders else orders.filter { it.parsedStatus == orderStatusFilter }
                    items(shownOrders, key = { it.id }) { order ->
                        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("#${order.id.takeLast(5).uppercase()} · ${order.customerName}", style = MaterialTheme.typography.titleSmall)
                                    OrderStatusPill(order.parsedStatus)
                                }
                                OrderTypeBadge(sourceType = order.sourceType)
                                Text("${order.area} · ${order.slot} · ${formatRupees(order.totalPaise)} (${order.paymentStatus})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(order.itemsSummary, style = MaterialTheme.typography.bodySmall)
                                val nextStatus = when (order.parsedStatus) {
                                    OrderStatus.PLACED -> OrderStatus.CONFIRMED
                                    OrderStatus.CONFIRMED -> OrderStatus.PACKED
                                    OrderStatus.PACKED -> OrderStatus.OUT_FOR_DELIVERY
                                    OrderStatus.OUT_FOR_DELIVERY -> OrderStatus.DELIVERED
                                    else -> null
                                }
                                if (nextStatus != null) {
                                    TextButton(onClick = { onAdvanceOrder(order, nextStatus, nextStatus.label, "Updated by Admin Owner.") }) {
                                        Text("Advance to ${nextStatus.label}")
                                    }
                                }
                            }
                        }
                    }
                }

                AdminSection.USERS -> {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Registered directory (${users.size})", style = MaterialTheme.typography.titleLarge)
                            Text("Browse every Customer, Vendor, Delivery Partner, Support Agent, and Admin. Role updates apply live.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            OutlinedTextField(
                                value = userQuery,
                                onValueChange = { userQuery = it },
                                placeholder = { Text("Search name, email, or phone…") },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                trailingIcon = if (userQuery.isNotEmpty()) {
                                    {
                                        IconButton(onClick = { userQuery = "" }) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                        }
                                    }
                                } else null,
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().testTag("admin_user_search"),
                            )
                            @OptIn(ExperimentalLayoutApi::class)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                FilterChip(
                                    selected = userRoleFilter == null,
                                    onClick = { userRoleFilter = null },
                                    label = { Text("All (${users.size})", style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("admin_role_filter_all"),
                                )
                                listOf(
                                    UserRole.CUSTOMER to "Customers",
                                    UserRole.VENDOR to "Vendors",
                                    UserRole.DELIVERY to "Delivery",
                                    UserRole.SUPPORT to "Support",
                                    UserRole.ADMIN to "Admins",
                                ).forEach { (r, label) ->
                                    FilterChip(
                                        selected = userRoleFilter == r,
                                        onClick = { userRoleFilter = if (userRoleFilter == r) null else r },
                                        label = { Text("$label (${roleCounts[r] ?: 0})", style = MaterialTheme.typography.labelSmall) },
                                        modifier = Modifier.testTag("admin_role_filter_${r.name.lowercase()}"),
                                    )
                                }
                            }
                        }
                    }

                    if (shownUsers.isEmpty()) {
                        item {
                            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = if (userQuery.isNotBlank()) {
                                        "No users match \"$userQuery\"."
                                    } else {
                                        "No registered ${userRoleFilter?.label?.lowercase() ?: "users"} yet. Assign a role to any signed-in user from the All tab."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp),
                                )
                            }
                        }
                    } else {
                        items(shownUsers, key = { it.userId.ifBlank { it.id } }) { u ->
                            val uid = u.userId.ifBlank { u.id }
                            val statLine = when (u.parsedRole) {
                                UserRole.VENDOR -> "${productsByVendor[uid] ?: 0} products listed"
                                UserRole.DELIVERY -> "${deliveredByPartner[uid] ?: 0} delivered drops"
                                UserRole.SUPPORT -> "Support Desk agent"
                                UserRole.ADMIN -> "Full business owner access"
                                UserRole.CUSTOMER -> "${ordersByUser[uid] ?: 0} orders"
                            }
                            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(u.displayName.ifBlank { "Bhog User" }, style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                text = listOfNotNull(
                                                    u.email.takeIf { it.isNotBlank() },
                                                    u.phone.takeIf { it.isNotBlank() },
                                                ).joinToString(" · "),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Text(
                                                text = "$statLine · Wallet ${formatRupees(u.walletBalancePaise)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.secondary,
                                                fontWeight = FontWeight.Medium,
                                            )
                                        }
                                        val pillLabel = when (u.parsedRole) {
                                            UserRole.ADMIN -> "Admin Owner"
                                            UserRole.VENDOR -> "Vendor"
                                            UserRole.DELIVERY -> "Delivery"
                                            UserRole.SUPPORT -> "Support"
                                            UserRole.CUSTOMER -> "Customer"
                                        }
                                        StatusPill(
                                            label = pillLabel,
                                            containerColor = if (u.parsedRole == UserRole.ADMIN) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                            contentColor = if (u.parsedRole == UserRole.ADMIN) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    val isSelfOrAdmin = uid == currentUserId || u.parsedRole == UserRole.ADMIN
                                    if (isSelfOrAdmin) {
                                        Text(
                                            text = if (uid == currentUserId) {
                                                "Your Admin role is locked — you already have full access to Customer, Vendor, Delivery, and Support functions via the role switchers."
                                            } else {
                                                "Admin Owner access is protected and cannot be reassigned here."
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    } else {
                                        Spacer(Modifier.height(2.dp))
                                        @OptIn(ExperimentalLayoutApi::class)
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            listOf(
                                                UserRole.CUSTOMER to "Customer",
                                                UserRole.VENDOR to "Vendor",
                                                UserRole.DELIVERY to "Delivery",
                                                UserRole.SUPPORT to "Support",
                                            ).forEach { (r, shortLabel) ->
                                                FilterChip(
                                                    selected = u.parsedRole == r,
                                                    onClick = { onUpdateUserRole(uid, r) },
                                                    label = { Text(shortLabel, style = MaterialTheme.typography.labelSmall) },
                                                    modifier = Modifier.testTag("assign_role_${r.name.lowercase()}"),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                AdminSection.BRAND -> {
                    item {
                        AdminBrandSettingsCard(
                            settings = settings,
                            isBusy = isBusy,
                            onThemeSelect = onThemeSelect,
                            onSaveSettings = onSaveSettings,
                        )
                    }
                }
            }
        }
    }

    if (showNewCategory || editingCategory != null) {
        CategoryEditorDialog(
            initial = editingCategory,
            onDismiss = {
                showNewCategory = false
                editingCategory = null
            },
            onSave = { name, iconKey, imageKey, sortOrder, active ->
                onSaveCategory(editingCategory?.id, name, iconKey, imageKey, sortOrder, active) {
                    showNewCategory = false
                    editingCategory = null
                }
            },
        )
    }

    if ((showNewProduct || editingProduct != null) && categories.isNotEmpty()) {
        val currentEditing = editingProduct
        ProductEditorDialog(
            initial = currentEditing,
            categories = categories,
            onDismiss = {
                showNewProduct = false
                editingProduct = null
            },
            onSave = { name, desc, cat, price, unit, imgKey, kw, origin, stock, sub, active ->
                onSaveProduct(currentEditing?.id, name, desc, cat, price, unit, imgKey, kw, origin, stock, sub, active) {
                    showNewProduct = false
                    editingProduct = null
                }
            },
            onDelete = currentEditing?.let { prod ->
                {
                    onDeleteProduct(prod.id) {
                        editingProduct = null
                    }
                }
            },
        )
    }
}

@Composable
private fun AdminBrandSettingsCard(
    settings: SiteSettings,
    isBusy: Boolean,
    onThemeSelect: (BrandThemePreset) -> Unit,
    onSaveSettings: (SiteSettings) -> Unit,
) {
    var shopName by remember(settings.shopName) { mutableStateOf(settings.shopName) }
    var tagline by remember(settings.tagline) { mutableStateOf(settings.tagline) }
    var heroTitle by remember(settings.heroTitle) { mutableStateOf(settings.heroTitle) }
    var heroSubtitle by remember(settings.heroSubtitle) { mutableStateOf(settings.heroSubtitle) }
    var contactPhone by remember(settings.contactPhone) { mutableStateOf(settings.contactPhone) }
    var pincodesCsv by remember(settings.servicePincodes) { mutableStateOf(settings.servicePincodes.joinToString(", ")) }
    var slotsCsv by remember(settings.deliverySlots) { mutableStateOf(settings.deliverySlots.joinToString(", ")) }
    var logoKey by remember(settings.logoKey) { mutableStateOf(settings.logoKey) }
    var bannerKey by remember(settings.bannerKey) { mutableStateOf(settings.bannerKey) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Brand theme (no-code)", style = MaterialTheme.typography.titleLarge)
                Text("Updates colors across every customer and partner screen immediately.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                BrandThemePreset.entries.forEach { preset ->
                    ThemePresetSelectorCard(
                        preset = preset,
                        selected = settings.parsedTheme == preset,
                        onSelect = { onThemeSelect(preset) },
                    )
                }
            }
        }

        Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Logo, banner, delivery areas & slots", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(value = shopName, onValueChange = { shopName = it }, label = { Text("Shop name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = tagline, onValueChange = { tagline = it }, label = { Text("Tagline") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = heroTitle, onValueChange = { heroTitle = it }, label = { Text("Hero banner title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = heroSubtitle, onValueChange = { heroSubtitle = it }, label = { Text("Hero banner subtitle") }, modifier = Modifier.fillMaxWidth())

                Text("Hero banner image", style = MaterialTheme.typography.labelLarge)
                val artOptions = listOf("img_hero_flowers" to "Marigold", "img_cat_flowers" to "Fresh", "img_cat_diya_kit" to "Diya Kit", "img_cat_incense" to "Incense")
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    artOptions.forEach { (key, label) ->
                        FilterChip(selected = bannerKey == key, onClick = { bannerKey = key }, label = { Text(label, style = MaterialTheme.typography.labelSmall) })
                    }
                }

                Text("Brand logo emblem", style = MaterialTheme.typography.labelLarge)
                val logoOptions = listOf("ic_bhog_logo" to "Bhog Emblem", "img_cat_flowers" to "Lotus", "img_cat_diya_kit" to "Diya")
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    logoOptions.forEach { (key, label) ->
                        FilterChip(selected = logoKey == key, onClick = { logoKey = key }, label = { Text(label, style = MaterialTheme.typography.labelSmall) })
                    }
                }

                OutlinedTextField(value = contactPhone, onValueChange = { contactPhone = it }, label = { Text("Support phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = pincodesCsv, onValueChange = { pincodesCsv = it }, label = { Text("Served pincodes (comma-separated)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = slotsCsv, onValueChange = { slotsCsv = it }, label = { Text("Morning delivery slots (comma-separated)") }, modifier = Modifier.fillMaxWidth())

                Button(
                    onClick = {
                        val pins = pincodesCsv.split(",").map { it.trim() }.filter { it.length == 6 && it.all(Char::isDigit) }
                        val slots = slotsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(12)
                        onSaveSettings(
                            settings.copy(
                                shopName = shopName,
                                tagline = tagline,
                                heroTitle = heroTitle,
                                heroSubtitle = heroSubtitle,
                                contactPhone = contactPhone,
                                logoKey = logoKey,
                                bannerKey = bannerKey,
                                servicePincodes = if (pins.isNotEmpty()) pins else settings.servicePincodes,
                                deliverySlots = if (slots.isNotEmpty()) slots else settings.deliverySlots,
                            )
                        )
                    },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("save_brand_settings_button"),
                ) {
                    Text("Save storefront settings")
                }
            }
        }
    }
}

@Composable
private fun CategoryEditorDialog(
    initial: Category?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Long, Boolean) -> Unit,
) {
    var name by remember(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
    var imageKey by remember(initial?.id) { mutableStateOf(initial?.imageKey ?: "img_cat_flowers") }
    var sortText by remember(initial?.id) { mutableStateOf((initial?.sortOrder ?: 1L).toString()) }
    var active by remember(initial?.id) { mutableStateOf(initial?.active ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add category" else "Edit category") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Category name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = sortText,
                    onValueChange = { sortText = it.filter(Char::isDigit).take(3) },
                    label = { Text("Display order") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("img_cat_flowers" to "Flowers", "img_cat_incense" to "Incense", "img_cat_diya_kit" to "Diyas/Kits").forEach { (k, label) ->
                        FilterChip(selected = imageKey == k, onClick = { imageKey = k }, label = { Text(label, style = MaterialTheme.typography.labelSmall) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = active, onCheckedChange = { active = it })
                    Text("Visible on Home storefront", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, "flowers", imageKey, sortText.toLongOrNull() ?: 1L, active) },
                enabled = name.trim().isNotEmpty(),
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
