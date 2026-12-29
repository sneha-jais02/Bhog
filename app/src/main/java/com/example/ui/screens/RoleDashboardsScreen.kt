package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Storefront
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoleWorkspaceScreen(
    role: UserRole,
    currentUserId: String,
    currentUserRole: UserRole,
    userProfile: UserProfile?,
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
    onSaveCategory: (String?, String, String, String, Long, Boolean, () -> Unit) -> Unit,
    onDeleteCategory: (String) -> Unit,
    onSaveProduct: (String?, String, String, Category, Double, String, String, String, String, Long, Boolean, Boolean, () -> Unit) -> Unit,
    onDeleteProduct: (String, () -> Unit) -> Unit,
    onAdvanceOrder: (Order, OrderStatus, String, String) -> Unit,
    onRescheduleOrder: (Order, String, String) -> Unit,
    onCreditWallet: (String, Long, String, String?) -> Unit,
    onResolveTicket: (SupportTicket, String, Long) -> Unit,
    onUpdateUserRole: (String, UserRole) -> Unit,
    onRunNightlyCycle: () -> Unit,
    onSwitchWorkspace: (UserRole) -> Unit,
    onOpenCustomerStore: () -> Unit,
) {
    BackHandler(onBack = onBack)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(role.label, style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = when (role) {
                                UserRole.ADMIN -> "Full business control"
                                UserRole.VENDOR -> "Own products, stock & incoming orders"
                                UserRole.DELIVERY -> "Today's route by area"
                                UserRole.SUPPORT -> "Tickets, lookup, reschedule & credits"
                                UserRole.CUSTOMER -> ""
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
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
                    currentUserId = currentUserId,
                    settings = settings,
                    categories = categories,
                    products = products,
                    orders = orders,
                    subscriptions = subscriptions,
                    tickets = tickets,
                    users = users,
                    isBusy = isBusy,
                    onThemeSelect = onThemeSelect,
                    onSaveSettings = onSaveSettings,
                    onSaveCategory = onSaveCategory,
                    onDeleteCategory = onDeleteCategory,
                    onSaveProduct = onSaveProduct,
                    onDeleteProduct = onDeleteProduct,
                    onAdvanceOrder = onAdvanceOrder,
                    onUpdateUserRole = onUpdateUserRole,
                    onRunNightlyCycle = onRunNightlyCycle,
                    onSwitchWorkspace = onSwitchWorkspace,
                    onOpenCustomerStore = onOpenCustomerStore,
                )
                UserRole.VENDOR -> VendorPortalContent(
                    currentUserId = currentUserId,
                    isAdminViewing = currentUserRole == UserRole.ADMIN,
                    userProfile = userProfile,
                    categories = categories,
                    products = products,
                    orders = orders,
                    onSaveProduct = onSaveProduct,
                    onDeleteProduct = onDeleteProduct,
                    onAdvanceOrder = onAdvanceOrder,
                )
                UserRole.DELIVERY -> DeliveryPartnerContent(
                    orders = orders,
                    onAdvanceOrder = onAdvanceOrder,
                )
                UserRole.SUPPORT -> SupportDeskContent(
                    orders = orders,
                    tickets = tickets,
                    settings = settings,
                    onResolveTicket = onResolveTicket,
                    onRescheduleOrder = onRescheduleOrder,
                    onCreditWallet = onCreditWallet,
                )
                UserRole.CUSTOMER -> Unit
            }
        }
    }
}

@Composable
fun KpiCard(label: String, value: String, modifier: Modifier = Modifier) {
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
    currentUserId: String,
    isAdminViewing: Boolean,
    userProfile: UserProfile?,
    categories: List<Category>,
    products: List<Product>,
    orders: List<Order>,
    onSaveProduct: (String?, String, String, Category, Double, String, String, String, String, Long, Boolean, Boolean, () -> Unit) -> Unit,
    onDeleteProduct: (String, () -> Unit) -> Unit,
    onAdvanceOrder: (Order, OrderStatus, String, String) -> Unit,
) {
    var showAddProduct by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }

    val ownProducts = remember(products, currentUserId, isAdminViewing) {
        if (isAdminViewing) products else products.filter { it.vendorId == currentUserId }
    }
    val ownProductNames = remember(ownProducts) {
        ownProducts.map { it.name.lowercase() }
    }
    val incomingOrders = remember(orders, ownProductNames, isAdminViewing) {
        val pending = orders.filter { it.parsedStatus in listOf(OrderStatus.PLACED, OrderStatus.CONFIRMED) }
        if (isAdminViewing) pending
        else pending.filter { ord ->
            val summaryLower = ord.itemsSummary.lowercase()
            ownProductNames.any { summaryLower.contains(it) }
        }
    }
    val ownSalesPaise = remember(orders, ownProductNames, isAdminViewing) {
        orders.filter { ord ->
            ord.parsedStatus != OrderStatus.CANCELLED && (
                isAdminViewing || ownProductNames.any { ord.itemsSummary.lowercase().contains(it) }
            )
        }.sumOf { it.totalPaise }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Vendor Profile Summary
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(44.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Storefront, null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(userProfile?.displayName?.ifBlank { "Bhog Supplier" } ?: "Bhog Supplier", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = userProfile?.email.orEmpty() + if (!userProfile?.phone.isNullOrBlank()) " · ${userProfile?.phone}" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    StatusPill("Verified", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary)
                }
            }
        }

        // Vendor KPIs (Own sales only)
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard("My Sales", formatRupees(ownSalesPaise), Modifier.weight(1f))
                KpiCard("Products", ownProducts.size.toString(), Modifier.weight(1f))
                KpiCard("To Pack", incomingOrders.size.toString(), Modifier.weight(1f))
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Incoming orders (${incomingOrders.size})", style = MaterialTheme.typography.titleLarge)
                Button(onClick = { showAddProduct = true }, shape = RoundedCornerShape(12.dp), enabled = categories.isNotEmpty()) {
                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add product")
                }
            }
        }

        if (incomingOrders.isEmpty()) {
            item {
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (ownProducts.isEmpty()) "Add your first product below to start receiving morning orders." else "No pending orders for your items right now.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }
        } else {
            items(incomingOrders, key = { it.id }) { order ->
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("#${order.id.takeLast(5).uppercase()} · ${order.slot} · ${order.area}", style = MaterialTheme.typography.titleSmall)
                            OrderStatusPill(order.parsedStatus)
                        }
                        OrderTypeBadge(sourceType = order.sourceType)
                        Text(order.itemsSummary, style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (order.parsedStatus == OrderStatus.PLACED) {
                                Button(
                                    onClick = { onAdvanceOrder(order, OrderStatus.CONFIRMED, "Preparing for ${order.slot}", "Order confirmed by supplier.") },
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
        }

        item { Text("My catalog (${ownProducts.size})", style = MaterialTheme.typography.titleLarge) }
        items(ownProducts, key = { it.id }) { p ->
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    BhogProductImage(
                        imageKey = p.imageKey,
                        contentDescription = p.name,
                        modifier = Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(p.name, style = MaterialTheme.typography.titleSmall)
                            if (p.stockQty <= 10L) {
                                StatusPill("Low stock", StatusSkipped.copy(alpha = 0.16f), StatusSkipped)
                            }
                        }
                        Text(
                            text = "${formatRupees(p.pricePaise)} / ${p.unit} · Stock ${p.stockQty} · ${if (p.active) "Live" else "Hidden"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = { editingProduct = p },
                        modifier = Modifier.testTag("vendor_edit_product_${p.id}"),
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit ${p.name}")
                    }
                }
            }
        }
    }

    if ((showAddProduct || editingProduct != null) && categories.isNotEmpty()) {
        val currentEditing = editingProduct
        ProductEditorDialog(
            initial = currentEditing,
            categories = categories,
            onDismiss = {
                showAddProduct = false
                editingProduct = null
            },
            onSave = { name, desc, cat, price, unit, imgKey, kw, origin, stock, sub, active ->
                onSaveProduct(currentEditing?.id, name, desc, cat, price, unit, imgKey, kw, origin, stock, sub, active) {
                    showAddProduct = false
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
fun ProductEditorDialog(
    initial: Product?,
    categories: List<Category>,
    onDismiss: () -> Unit,
    onSave: (String, String, Category, Double, String, String, String, String, Long, Boolean, Boolean) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val presetOptions = remember {
        listOf(
            "img_cat_flowers" to "Flowers",
            "img_hero_flowers" to "Marigold",
            "img_cat_incense" to "Incense",
            "img_cat_diya_kit" to "Diya Kit",
        )
    }
    val initialIsUrl = initial?.imageKey?.startsWith("https://") == true

    var name by remember(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
    var desc by remember(initial?.id) { mutableStateOf(initial?.description.orEmpty()) }
    var price by remember(initial?.id) {
        mutableStateOf(
            if (initial != null) {
                val r = initial.pricePaise / 100.0
                if (initial.pricePaise % 100L == 0L) (initial.pricePaise / 100L).toString() else r.toString()
            } else "65"
        )
    }
    var unit by remember(initial?.id) { mutableStateOf(initial?.unit ?: "250 g") }
    var origin by remember(initial?.id) { mutableStateOf(initial?.templeOrigin ?: "Kashi Farm") }
    var keywords by remember(initial?.id) { mutableStateOf(initial?.keywords ?: "pooja puja fresh") }
    var stock by remember(initial?.id) { mutableStateOf((initial?.stockQty ?: 50L).toString()) }
    var selectedPreset by remember(initial?.id) {
        mutableStateOf(
            if (initial != null && !initialIsUrl) initial.imageKey else categories.first().imageKey
        )
    }
    var customUrl by remember(initial?.id) {
        mutableStateOf(if (initialIsUrl) initial?.imageKey.orEmpty() else "")
    }
    var subscribable by remember(initial?.id) { mutableStateOf(initial?.subscribable ?: true) }
    var active by remember(initial?.id) { mutableStateOf(initial?.active ?: true) }
    var selectedCat by remember(initial?.id) {
        mutableStateOf(categories.firstOrNull { it.id == initial?.categoryId } ?: categories.first())
    }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val trimmedUrl = customUrl.trim()
    val urlInvalid = trimmedUrl.isNotEmpty() && (!trimmedUrl.startsWith("https://") || trimmedUrl.length > 240)
    val effectiveImageKey = if (trimmedUrl.startsWith("https://") && trimmedUrl.length <= 240) trimmedUrl else selectedPreset

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(if (initial == null) "Add catalog product" else "Edit product")
                if (onDelete != null) {
                    IconButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.testTag("product_delete_button"),
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete product",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth().height(128.dp),
                ) {
                    BhogProductImage(
                        imageKey = effectiveImageKey,
                        contentDescription = name.ifBlank { "Product preview" },
                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp)),
                    )
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Product name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Short description") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = price,
                        onValueChange = { price = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Price (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Unit") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = stock,
                        onValueChange = { stock = it.filter(Char::isDigit).take(6) },
                        label = { Text("Stock qty") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(value = origin, onValueChange = { origin = it }, label = { Text("Origin/farm") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Text("Category", style = MaterialTheme.typography.labelLarge)
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categories.forEach { cat ->
                        FilterChip(selected = selectedCat.id == cat.id, onClick = { selectedCat = cat }, label = { Text(cat.name, style = MaterialTheme.typography.labelSmall) })
                    }
                }
                Text("Photo preset", style = MaterialTheme.typography.labelLarge)
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    presetOptions.forEach { (k, label) ->
                        FilterChip(
                            selected = trimmedUrl.isEmpty() && selectedPreset == k,
                            onClick = {
                                selectedPreset = k
                                customUrl = ""
                            },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
                OutlinedTextField(
                    value = customUrl,
                    onValueChange = { customUrl = it.take(240) },
                    label = { Text("Or HTTPS photo URL (optional)") },
                    placeholder = { Text("https://...") },
                    isError = urlInvalid,
                    supportingText = if (urlInvalid) {
                        { Text("Start with https:// (max 240 chars)") }
                    } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("product_image_url_input"),
                )
                OutlinedTextField(value = keywords, onValueChange = { keywords = it }, label = { Text("Search synonyms") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = subscribable, onCheckedChange = { subscribable = it })
                    Text("Allow recurring subscriptions", style = MaterialTheme.typography.bodySmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = active, onCheckedChange = { active = it })
                    Text("Show product in store", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name,
                        desc,
                        selectedCat,
                        price.toDoubleOrNull() ?: 50.0,
                        unit,
                        effectiveImageKey,
                        keywords,
                        origin,
                        stock.toLongOrNull() ?: 50L,
                        subscribable,
                        active,
                    )
                },
                enabled = name.trim().length >= 2 && (price.toDoubleOrNull() ?: 0.0) >= 1.0 && !urlInvalid,
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )

    if (showDeleteConfirm && onDelete != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete product?") },
            text = { Text("Remove \"${initial?.name ?: name}\" from the Bhog catalog? Existing orders remain intact.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    },
                    modifier = Modifier.testTag("confirm_delete_product_button"),
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Keep") }
            },
        )
    }
}
