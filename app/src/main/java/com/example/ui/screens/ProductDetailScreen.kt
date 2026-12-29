package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ALL_WEEKDAYS
import com.example.data.Address
import com.example.data.PaymentMethod
import com.example.data.Product
import com.example.data.SubscriptionFrequency
import com.example.data.formatRupees
import com.example.ui.theme.StatusActive
import com.example.ui.theme.StatusActiveContainer
import com.example.ui.theme.StatusDelivered
import com.example.ui.theme.StatusDeliveredContainer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductDetailScreen(
    product: Product,
    relatedProducts: List<Product>,
    deliverySlots: List<String>,
    addresses: List<Address>,
    activeAddress: Address?,
    walletBalancePaise: Long,
    servicePincodes: List<String>,
    isLiveKeyConfigured: Boolean,
    isBusy: Boolean,
    onBack: () -> Unit,
    onAddToCart: (Product, Int) -> Unit,
    onSaveAddress: (String, String, String, String, String, String, (Boolean) -> Unit) -> Unit,
    onStartSubscription: (
        Product,
        Int,
        String,
        Address,
        SubscriptionFrequency,
        List<String>,
        PaymentMethod,
        String?,
        String?,
        String?,
        (Boolean) -> Unit,
    ) -> Unit,
    onRelatedClick: (Product) -> Unit,
) {
    BackHandler(onBack = onBack)

    var quantity by remember(product.id) { mutableIntStateOf(1) }
    var isSubscribeMode by remember(product.id) { mutableStateOf(product.subscribable) }
    var selectedSlot by remember(deliverySlots) { mutableStateOf(deliverySlots.firstOrNull() ?: "6–7 AM") }
    var selectedFrequency by remember(product.id) { mutableStateOf(SubscriptionFrequency.DAILY) }
    var selectedDays by remember(product.id) { mutableStateOf(ALL_WEEKDAYS) }
    var showActivateDialog by remember(product.id) { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = product.categoryName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("product_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                shadowElevation = 8.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column {
                        Text(
                            text = if (isSubscribeMode) "First drop" else "Total",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = formatRupees(product.pricePaise * quantity),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Button(
                        onClick = {
                            if (isSubscribeMode) {
                                showActivateDialog = true
                            } else {
                                onAddToCart(product, quantity)
                            }
                        },
                        enabled = !isBusy && (!isSubscribeMode || selectedDays.isNotEmpty()),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isSubscribeMode) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("product_primary_cta"),
                    ) {
                        val ctaText = if (isSubscribeMode) {
                            when (selectedFrequency) {
                                SubscriptionFrequency.DAILY -> "Subscribe daily"
                                SubscriptionFrequency.WEEKDAYS -> "Subscribe weekdays"
                                SubscriptionFrequency.WEEKENDS -> "Subscribe weekends"
                                SubscriptionFrequency.CUSTOM -> "Subscribe (${selectedDays.size} days/wk)"
                            }
                        } else {
                            "Add to cart"
                        }
                        Text(
                            text = ctaText,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .aspectRatio(4f / 3f)
                        .clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    BhogProductImage(
                        imageKey = product.imageKey,
                        contentDescription = product.name,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xD9FFFFFF),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = product.templeOrigin.ifBlank { "Temple-grade quality" },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF2B2B2B),
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = product.name,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${product.unit} · By ${product.vendorName}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.Star, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = String.format("%.1f", product.rating),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = formatRupees(product.pricePaise),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = product.description,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Spacer(Modifier.height(18.dp))

                    // Buy Once vs Daily Subscription toggle (PDF Page 4 & 8)
                    if (product.subscribable) {
                        Text("How would you like it?", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            PurchaseModeCard(
                                title = "Subscribe",
                                subtitle = "Daily, weekends or custom",
                                icon = Icons.Rounded.AutoAwesome,
                                selected = isSubscribeMode,
                                onClick = { isSubscribeMode = true },
                                modifier = Modifier.weight(1f),
                            )
                            PurchaseModeCard(
                                title = "Buy once",
                                subtitle = "Single morning drop",
                                icon = Icons.Rounded.Schedule,
                                selected = !isSubscribeMode,
                                onClick = { isSubscribeMode = false },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (isSubscribeMode) {
                            Spacer(Modifier.height(16.dp))
                            Text("Delivery schedule", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            SubscriptionSchedulePicker(
                                selectedFrequency = selectedFrequency,
                                selectedDays = selectedDays,
                                onScheduleChange = { freq, days ->
                                    selectedFrequency = freq
                                    selectedDays = days
                                },
                            )
                            Spacer(Modifier.height(8.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = StatusDeliveredContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "Goes LIVE immediately · pay your first drop now via Bhog Wallet, UPI, Card or Netbanking. Pause or cancel anytime.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = StatusDelivered,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                    }

                    // Delivery Slot picker
                    Text("Morning delivery slot", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        deliverySlots.forEach { slot ->
                            FilterChip(
                                selected = selectedSlot == slot,
                                onClick = { selectedSlot = slot },
                                label = { Text(slot) },
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text("Quantity", style = MaterialTheme.typography.titleMedium)
                            if (activeAddress != null) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.LocationOn, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        text = "${activeAddress.label} · ${activeAddress.area}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        QuantityStepper(
                            quantity = quantity,
                            onDecrement = { if (quantity > 1) quantity-- },
                            onIncrement = { if (quantity < 20) quantity++ },
                        )
                    }

                    if (relatedProducts.isNotEmpty()) {
                        Spacer(Modifier.height(26.dp))
                        Text("Similar pooja essentials", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(10.dp))
                    }
                }

                if (relatedProducts.isNotEmpty()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(relatedProducts, key = { it.id }) { related ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 2.dp,
                                modifier = Modifier
                                    .width(148.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onRelatedClick(related) },
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    BhogProductImage(
                                        imageKey = related.imageKey,
                                        contentDescription = related.name,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(12.dp)),
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = related.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = formatRupees(related.pricePaise),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.secondary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showActivateDialog) {
        ActivateSubscriptionDialog(
            product = product,
            quantity = quantity,
            slot = selectedSlot,
            frequency = selectedFrequency,
            deliveryDays = selectedDays,
            addresses = addresses,
            activeAddress = activeAddress,
            walletBalancePaise = walletBalancePaise,
            servicePincodes = servicePincodes,
            isLiveKeyConfigured = isLiveKeyConfigured,
            isBusy = isBusy,
            onDismiss = { showActivateDialog = false },
            onSaveAddress = onSaveAddress,
            onConfirm = { addr, method, upi, card4, bank ->
                onStartSubscription(
                    product,
                    quantity,
                    selectedSlot,
                    addr,
                    selectedFrequency,
                    selectedDays,
                    method,
                    upi,
                    card4,
                    bank,
                ) { ok ->
                    if (ok) showActivateDialog = false
                }
            },
        )
    }
}

@Composable
private fun ActivateSubscriptionDialog(
    product: Product,
    quantity: Int,
    slot: String,
    frequency: SubscriptionFrequency,
    deliveryDays: List<String>,
    addresses: List<Address>,
    activeAddress: Address?,
    walletBalancePaise: Long,
    servicePincodes: List<String>,
    isLiveKeyConfigured: Boolean,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSaveAddress: (String, String, String, String, String, String, (Boolean) -> Unit) -> Unit,
    onConfirm: (Address, PaymentMethod, String?, String?, String?) -> Unit,
) {
    val firstDropTotal = product.pricePaise * quantity.coerceIn(1, 20)
    val walletEnough = walletBalancePaise >= firstDropTotal

    var chosenAddress by remember(activeAddress, addresses) {
        mutableStateOf(activeAddress ?: addresses.firstOrNull())
    }
    var paymentMethod by remember(firstDropTotal, walletBalancePaise) {
        mutableStateOf(if (walletEnough) PaymentMethod.WALLET else PaymentMethod.UPI)
    }
    var upiId by remember { mutableStateOf("") }
    var cardLast4 by remember { mutableStateOf("") }
    var selectedBank by remember { mutableStateOf("HDFC Bank") }
    var showAddAddress by remember { mutableStateOf(false) }

    val addressIsServed = chosenAddress?.let {
        servicePincodes.isEmpty() || servicePincodes.contains(it.pincode)
    } ?: true

    val scheduleText = when (frequency) {
        SubscriptionFrequency.DAILY -> "Daily"
        SubscriptionFrequency.WEEKDAYS -> "Weekdays (Mon–Fri)"
        SubscriptionFrequency.WEEKENDS -> "Weekends (Sat–Sun)"
        SubscriptionFrequency.CUSTOM -> "Custom (${deliveryDays.joinToString(", ")})"
    }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Activate live plan", style = MaterialTheme.typography.titleLarge)
                    StatusPill(
                        label = "LIVE",
                        containerColor = StatusDeliveredContainer,
                        contentColor = StatusDelivered,
                    )
                }
                Text(
                    text = "First drop starts right now & repeats until paused or cancelled.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BhogProductImage(
                            imageKey = product.imageKey,
                            contentDescription = product.name,
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(10.dp)),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${quantity}× ${product.name}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "$scheduleText · $slot",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "First drop: ${formatRupees(firstDropTotal)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                // Address section
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Delivery address", style = MaterialTheme.typography.titleSmall)
                        TextButton(
                            onClick = { showAddAddress = true },
                            modifier = Modifier.testTag("sub_add_address_button"),
                        ) {
                            Icon(Icons.Rounded.AddLocationAlt, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (addresses.isEmpty()) "Add address" else "Add new")
                        }
                    }
                    if (addresses.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = StatusActiveContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Add a delivery address to start your morning subscription.",
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusActive,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(addresses, key = { it.id }) { addr ->
                                val selected = chosenAddress?.id == addr.id
                                FilterChip(
                                    selected = selected,
                                    onClick = { chosenAddress = addr },
                                    label = {
                                        Text(
                                            text = "${addr.label} · ${addr.area}",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                )
                            }
                        }
                        if (chosenAddress != null && !addressIsServed) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(top = 2.dp),
                            ) {
                                Icon(Icons.Rounded.WarningAmber, null, tint = StatusActive, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Pincode ${chosenAddress!!.pincode} is outside our current delivery zone.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StatusActive,
                                )
                            }
                        }
                    }
                }

                HorizontalDivider()

                // Payment Method picker
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Pay first drop via", style = MaterialTheme.typography.titleSmall)
                        if (!isLiveKeyConfigured) {
                            StatusPill("Test mode", StatusActiveContainer, StatusActive)
                        }
                    }
                    PaymentMethod.entries.forEach { method ->
                        val selected = paymentMethod == method
                        val icon = when (method) {
                            PaymentMethod.WALLET -> Icons.Rounded.AccountBalanceWallet
                            PaymentMethod.UPI -> Icons.Rounded.QrCode2
                            PaymentMethod.CARD -> Icons.Rounded.CreditCard
                            PaymentMethod.NETBANKING -> Icons.Rounded.AccountBalance
                        }
                        val subtitle = if (method == PaymentMethod.WALLET) {
                            "Balance ${formatRupees(walletBalancePaise)}" + if (!walletEnough) " · Insufficient" else " · Instant"
                        } else method.subtitle

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(12.dp),
                                )
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { paymentMethod = method }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("sub_pay_method_${method.name.lowercase()}"),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    icon,
                                    null,
                                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(method.label, style = MaterialTheme.typography.labelLarge)
                                    Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                RadioButton(selected = selected, onClick = { paymentMethod = method })
                            }
                            if (selected && method == PaymentMethod.UPI) {
                                OutlinedTextField(
                                    value = upiId,
                                    onValueChange = { upiId = it },
                                    label = { Text("UPI ID (optional)") },
                                    placeholder = { Text("devotee@upi") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp),
                                )
                            }
                            if (selected && method == PaymentMethod.CARD) {
                                OutlinedTextField(
                                    value = cardLast4,
                                    onValueChange = { cardLast4 = it.filter(Char::isDigit).take(4) },
                                    label = { Text("Card last 4 digits") },
                                    placeholder = { Text("4242") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp),
                                )
                            }
                            if (selected && method == PaymentMethod.NETBANKING) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(top = 6.dp),
                                ) {
                                    listOf("HDFC Bank", "ICICI Bank", "SBI").forEach { bank ->
                                        FilterChip(
                                            selected = selectedBank == bank,
                                            onClick = { selectedBank = bank },
                                            label = { Text(bank.substringBefore(" ")) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val addr = chosenAddress
                    if (addr == null) {
                        showAddAddress = true
                    } else {
                        onConfirm(
                            addr,
                            paymentMethod,
                            upiId.takeIf { it.isNotBlank() },
                            cardLast4.takeIf { it.isNotBlank() },
                            selectedBank,
                        )
                    }
                },
                enabled = !isBusy && (chosenAddress == null || addressIsServed) && (paymentMethod != PaymentMethod.WALLET || walletEnough),
                modifier = Modifier.testTag("activate_subscription_confirm"),
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Activating...")
                } else {
                    Icon(Icons.Rounded.Lock, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (chosenAddress == null) "Add address" else "Activate & Pay ${formatRupees(firstDropTotal)}")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text("Cancel")
            }
        },
    )

    if (showAddAddress) {
        AddAddressDialog(
            defaultPincode = servicePincodes.firstOrNull() ?: "400001",
            onDismiss = { showAddAddress = false },
            onSave = { label, flat, landmark, area, pin, note ->
                onSaveAddress(label, flat, landmark, area, pin, note) { ok ->
                    if (ok) showAddAddress = false
                }
            },
        )
    }
}

@Composable
private fun PurchaseModeCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        modifier = modifier
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(16.dp),
            )
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.height(6.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
