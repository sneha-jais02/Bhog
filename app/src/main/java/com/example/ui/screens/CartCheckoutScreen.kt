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
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.ShoppingBag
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
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import com.example.data.Address
import com.example.data.CartItem
import com.example.data.PaymentMethod
import com.example.data.SiteSettings
import com.example.data.formatRupees
import com.example.ui.theme.StatusActive
import com.example.ui.theme.StatusActiveContainer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CartCheckoutScreen(
    cart: List<CartItem>,
    subtotalPaise: Long,
    walletBalancePaise: Long,
    addresses: List<Address>,
    activeAddress: Address?,
    settings: SiteSettings,
    selectedSlot: String,
    isLiveKeyConfigured: Boolean,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSlotSelected: (String) -> Unit,
    onUpdateQty: (String, Int) -> Unit,
    onSaveAddress: (String, String, String, String, String, String, (Boolean) -> Unit) -> Unit,
    onJoinWaitlist: (String, String, String) -> Unit,
    onPlaceOrder: (Address, String, PaymentMethod, String?, String?, String?) -> Unit,
) {
    BackHandler(onBack = onBack)

    var chosenAddress by remember(activeAddress, addresses) { mutableStateOf(activeAddress ?: addresses.firstOrNull()) }
    var paymentMethod by remember { mutableStateOf(if (walletBalancePaise >= subtotalPaise && subtotalPaise > 0) PaymentMethod.WALLET else PaymentMethod.UPI) }
    var upiId by remember { mutableStateOf("") }
    var cardLast4 by remember { mutableStateOf("") }
    var selectedBank by remember { mutableStateOf("HDFC Bank") }
    var showAddAddress by remember { mutableStateOf(false) }

    val addressIsServed = chosenAddress?.let { settings.servicePincodes.isEmpty() || settings.servicePincodes.contains(it.pincode) } ?: true
    val walletEnough = walletBalancePaise >= subtotalPaise

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Cart & Checkout", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("checkout_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        bottomBar = {
            if (cart.isNotEmpty()) {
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
                            Text("To pay", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = formatRupees(subtotalPaise),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Button(
                            onClick = {
                                val addr = chosenAddress
                                if (addr == null) {
                                    showAddAddress = true
                                } else {
                                    onPlaceOrder(
                                        addr,
                                        selectedSlot,
                                        paymentMethod,
                                        upiId.takeIf { it.isNotBlank() },
                                        cardLast4.takeIf { it.isNotBlank() },
                                        selectedBank,
                                    )
                                }
                            },
                            enabled = !isBusy && (chosenAddress == null || addressIsServed) && (paymentMethod != PaymentMethod.WALLET || walletEnough),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("place_order_button"),
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Processing...")
                            } else {
                                Icon(Icons.Rounded.Lock, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (chosenAddress == null) "Add address" else "Pay & Place Order",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                )
                            }
                        }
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
            if (cart.isEmpty()) {
                EmptyStatePanel(
                    icon = Icons.Rounded.ShoppingBag,
                    title = "Your pooja basket is empty",
                    subtitle = "Add fresh morning marigold, mogra garlands, or agarbatti to schedule delivery.",
                    modifier = Modifier.padding(16.dp),
                    action = {
                        Button(onClick = onBack, shape = RoundedCornerShape(14.dp)) {
                            Text("Browse items")
                        }
                    },
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Cart Items
                    item {
                        Text("Basket (${cart.sumOf { it.quantity }} items)", style = MaterialTheme.typography.titleMedium)
                    }
                    items(cart, key = { it.product.id }) { item ->
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                BhogProductImage(
                                    imageKey = item.product.imageKey,
                                    contentDescription = item.product.name,
                                    modifier = Modifier
                                        .size(62.dp)
                                        .clip(RoundedCornerShape(12.dp)),
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.product.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "${item.product.unit} · ${formatRupees(item.product.pricePaise)} each",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = formatRupees(item.lineTotalPaise),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                QuantityStepper(
                                    quantity = item.quantity,
                                    onDecrement = { onUpdateQty(item.product.id, item.quantity - 1) },
                                    onIncrement = { onUpdateQty(item.product.id, item.quantity + 1) },
                                )
                            }
                        }
                    }

                    // Delivery Address & Serviceable Area Check
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("Delivery address", style = MaterialTheme.typography.titleMedium)
                                    TextButton(onClick = { showAddAddress = true }) {
                                        Icon(Icons.Rounded.AddLocationAlt, null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Add new")
                                    }
                                }
                                if (addresses.isEmpty()) {
                                    Text(
                                        text = "Add your home address to confirm morning delivery availability.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                } else {
                                    addresses.forEach { addr ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { chosenAddress = addr }
                                                .padding(vertical = 6.dp),
                                        ) {
                                            RadioButton(selected = chosenAddress?.id == addr.id, onClick = { chosenAddress = addr })
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(addr.label, style = MaterialTheme.typography.titleSmall)
                                                Text(addr.formattedLine(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }
                                }
                                if (chosenAddress != null && !addressIsServed) {
                                    Spacer(Modifier.height(8.dp))
                                    Surface(
                                        color = StatusActiveContainer,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Rounded.WarningAmber, null, tint = StatusActive, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Coming soon to ${chosenAddress!!.pincode}", style = MaterialTheme.typography.titleSmall, color = StatusActive)
                                            }
                                            Text(
                                                text = "We don't deliver here yet. Join the waitlist for early launch.",
                                                style = MaterialTheme.typography.bodySmall,
                                            )
                                            Spacer(Modifier.height(6.dp))
                                            OutlinedButton(
                                                onClick = { onJoinWaitlist(chosenAddress!!.pincode, chosenAddress!!.area, "") },
                                                shape = RoundedCornerShape(10.dp),
                                            ) {
                                                Text("Notify me when live")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Morning Delivery Slot
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("Choose morning slot", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    settings.deliverySlots.forEach { slot ->
                                        FilterChip(
                                            selected = selectedSlot == slot,
                                            onClick = { onSlotSelected(slot) },
                                            label = { Text(slot) },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Payment Methods
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("Payment method", style = MaterialTheme.typography.titleMedium)
                                    if (!isLiveKeyConfigured) {
                                        StatusPill(
                                            label = "Sandbox mode",
                                            containerColor = StatusActiveContainer,
                                            contentColor = StatusActive,
                                        )
                                    }
                                }
                                if (!isLiveKeyConfigured) {
                                    Text(
                                        text = "Live Razorpay merchant key is not configured yet. Payments run in secure test mode and record verified test references.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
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
                                        "Balance ${formatRupees(walletBalancePaise)} · Just Once & Subscriptions" + if (!walletEnough) " · Insufficient" else ""
                                    } else method.subtitle

                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(
                                                width = if (selected) 2.dp else 1.dp,
                                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                                shape = RoundedCornerShape(14.dp),
                                            )
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { paymentMethod = method }
                                            .padding(12.dp)
                                            .testTag("pay_method_${method.name.lowercase()}"),
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(icon, null, tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(method.label, style = MaterialTheme.typography.titleSmall)
                                                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            RadioButton(selected = selected, onClick = { paymentMethod = method })
                                        }
                                        if (selected && method == PaymentMethod.UPI) {
                                            Spacer(Modifier.height(8.dp))
                                            OutlinedTextField(
                                                value = upiId,
                                                onValueChange = { upiId = it },
                                                label = { Text("UPI ID (optional for intent)") },
                                                placeholder = { Text("devotee@upi") },
                                                singleLine = true,
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }
                                        if (selected && method == PaymentMethod.CARD) {
                                            Spacer(Modifier.height(8.dp))
                                            OutlinedTextField(
                                                value = cardLast4,
                                                onValueChange = { cardLast4 = it.filter(Char::isDigit).take(4) },
                                                label = { Text("Card last 4 digits (demo verification)") },
                                                placeholder = { Text("4242") },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                            Text(
                                                "Bhog never stores full card numbers or CVVs.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(top = 4.dp),
                                            )
                                        }
                                        if (selected && method == PaymentMethod.NETBANKING) {
                                            Spacer(Modifier.height(8.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    }

                    // Bill Summary
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Bill details", style = MaterialTheme.typography.titleMedium)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Items subtotal", style = MaterialTheme.typography.bodyMedium)
                                    Text(formatRupees(subtotalPaise), style = MaterialTheme.typography.bodyMedium)
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Morning doorstep delivery", style = MaterialTheme.typography.bodyMedium)
                                    Text("FREE", style = MaterialTheme.typography.labelLarge, color = Color(0xFF2E7D4F))
                                }
                                HorizontalDivider()
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Grand total", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(formatRupees(subtotalPaise), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }

    if (showAddAddress) {
        AddAddressDialog(
            defaultPincode = settings.servicePincodes.firstOrNull() ?: "400001",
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
fun AddAddressDialog(
    defaultPincode: String = "400001",
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String) -> Unit,
) {
    var label by remember { mutableStateOf("Home") }
    var flat by remember { mutableStateOf("") }
    var landmark by remember { mutableStateOf("") }
    var area by remember { mutableStateOf("") }
    var pincode by remember { mutableStateOf(defaultPincode) }
    var note by remember { mutableStateOf("Hang bag on main door hook before 7 AM") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add delivery address", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Home", "Mandir", "Office").forEach { tag ->
                        FilterChip(selected = label == tag, onClick = { label = tag }, label = { Text(tag) })
                    }
                }
                OutlinedTextField(value = flat, onValueChange = { flat = it }, label = { Text("Flat / House / Building") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = area, onValueChange = { area = it }, label = { Text("Area / Locality") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = landmark, onValueChange = { landmark = it }, label = { Text("Landmark (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = pincode,
                    onValueChange = { pincode = it.filter(Char::isDigit).take(6) },
                    label = { Text("6-digit pincode") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Morning delivery note") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(label, flat, landmark, area, pincode, note) },
                enabled = flat.trim().length >= 2 && area.trim().length >= 2 && pincode.length == 6,
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
