package com.example.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.Address
import com.example.data.BhogRepository
import com.example.data.PaymentMethod
import com.example.data.Subscription
import com.example.data.SubscriptionFrequency
import com.example.data.SubscriptionStatus
import com.example.data.WalletTransaction
import com.example.data.detectFrequencyFromDays
import com.example.data.formatRupees
import com.example.ui.theme.StatusActive
import com.example.ui.theme.StatusActiveContainer
import com.example.ui.theme.StatusDelivered
import com.example.ui.theme.StatusDeliveredContainer
import com.example.ui.theme.StatusSkipped
import com.example.ui.theme.StatusSkippedContainer
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun SubscriptionsWalletScreen(
    subscriptions: List<Subscription>,
    walletBalancePaise: Long,
    transactions: List<WalletTransaction>,
    deliverySlots: List<String>,
    addresses: List<Address>,
    isLiveKeyConfigured: Boolean,
    isBusy: Boolean,
    onTogglePause: (Subscription) -> Unit,
    onSkipTomorrow: (Subscription) -> Unit,
    onCancelSubscription: (Subscription) -> Unit,
    onSlotChange: (String, String) -> Unit,
    onEditSubscription: (String, Int, String, SubscriptionFrequency, List<String>, Address?, (Boolean) -> Unit) -> Unit,
    onTopUpWallet: (Long, PaymentMethod, String?, String?, String?, (Boolean) -> Unit) -> Unit,
    onBrowseProducts: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showTopUpDialog by remember { mutableStateOf(false) }
    var presetTopUpPaise by remember { mutableStateOf(50000L) }
    var editingSubscription by remember { mutableStateOf<Subscription?>(null) }
    var cancellingSubscription by remember { mutableStateOf<Subscription?>(null) }
    val tomorrowIso = remember { BhogRepository.tomorrowIso() }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Column {
                    Text("Daily subscriptions", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.secondary)
                    Text("Subscribe once, pause or skip tomorrow in two taps.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            // Bhog Wallet Card (Country Delight model — PDF Page 4)
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.secondary,
                                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.85f),
                                )
                            )
                        )
                        .padding(20.dp),
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.AccountBalanceWallet, null, tint = Color(0xFFFFD699))
                                Spacer(Modifier.width(8.dp))
                                Text("Bhog Wallet", style = MaterialTheme.typography.titleMedium, color = Color(0xFFFFF4E6))
                            }
                            if (!isLiveKeyConfigured) {
                                StatusPill(label = "Test mode", containerColor = Color(0x33FFFFFF), contentColor = Color.White)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = formatRupees(walletBalancePaise),
                            style = MaterialTheme.typography.displayLarge,
                            color = Color.White,
                        )
                        Text(
                            text = "Works for both Just Once orders & live Subscriptions — auto-deducts morning drops.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFFFE9CF),
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            listOf(20000L to "+₹200", 50000L to "+₹500", 100000L to "+₹1,000").forEach { (paise, label) ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0x28FFFFFF),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            presetTopUpPaise = paise
                                            showTopUpDialog = true
                                        },
                                ) {
                                    Text(
                                        text = label,
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            Button(
                                onClick = { showTopUpDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("add_money_button"),
                            ) {
                                Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add money")
                            }
                        }
                    }
                }
            }

            // Active Subscriptions List
            item {
                Text("My morning plans", style = MaterialTheme.typography.titleLarge)
            }

            if (subscriptions.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.AutoAwesome,
                        title = "No daily deliveries yet",
                        subtitle = "Pick fresh marigold blossoms, mogra garlands, or a morning pooja kit to wake up to flowers every dawn.",
                        action = {
                            Button(onClick = onBrowseProducts, shape = RoundedCornerShape(14.dp)) {
                                Text("Explore daily flowers")
                            }
                        },
                    )
                }
            } else {
                items(subscriptions, key = { it.id }) { sub ->
                    val status = sub.parsedStatus
                    val isSkippedTomorrow = sub.skippedDates.contains(tomorrowIso)
                    val (bg, fg) = when (status) {
                        SubscriptionStatus.ACTIVE -> StatusDeliveredContainer to StatusDelivered
                        SubscriptionStatus.PAUSED -> StatusActiveContainer to StatusActive
                        SubscriptionStatus.CANCELLED -> StatusSkippedContainer to StatusSkipped
                    }

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                BhogProductImage(
                                    imageKey = sub.imageKey,
                                    contentDescription = sub.productName,
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(14.dp)),
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(sub.productName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                        StatusPill(status.label, bg, fg)
                                    }
                                    Text(
                                        text = "${sub.quantity}× ${sub.unit} · ${sub.scheduleSummary()} · ${sub.slot}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = "${formatRupees(sub.pricePaise * sub.quantity)}/delivery · ${sub.area}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.secondary,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    if (status == SubscriptionStatus.ACTIVE) {
                                        Text(
                                            text = "LIVE · Delivering ${sub.scheduleSummary()} until paused or cancelled",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = StatusDelivered,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(10.dp))
                            WeekdayStatusStrip(activeDays = sub.effectiveDeliveryDays())

                            if (status != SubscriptionStatus.CANCELLED) {
                                Spacer(Modifier.height(12.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (status == SubscriptionStatus.PAUSED) {
                                        Button(
                                            onClick = { onTogglePause(sub) },
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = StatusDelivered),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("sub_resume_button"),
                                        ) {
                                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Resume")
                                        }
                                    } else {
                                        OutlinedButton(
                                            onClick = { onTogglePause(sub) },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("sub_pause_button"),
                                        ) {
                                            Icon(Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Pause")
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = { editingSubscription = sub },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("sub_edit_button"),
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Edit plan")
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    OutlinedButton(
                                        onClick = { onSkipTomorrow(sub) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.testTag("sub_skip_tomorrow_button"),
                                    ) {
                                        Icon(Icons.Rounded.EventBusy, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (isSkippedTomorrow) "Restore tomorrow" else "Skip tomorrow")
                                    }
                                    TextButton(onClick = { cancellingSubscription = sub }) {
                                        Text("Cancel", color = StatusSkipped)
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    deliverySlots.forEach { slot ->
                                        FilterChip(
                                            selected = sub.slot == slot,
                                            onClick = { onSlotChange(sub.id, slot) },
                                            label = { Text(slot, style = MaterialTheme.typography.labelSmall) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // This Month Delivery Calendar Dot Grid (PDF Page 4 wireframe!)
            item {
                MonthlyDeliveryCalendarCard(subscriptions = subscriptions)
            }

            // Wallet Transaction Ledger
            item {
                Text("Wallet ledger", style = MaterialTheme.typography.titleLarge)
            }

            if (transactions.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "No wallet transactions yet. Top up once to automate morning flower deliveries.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            } else {
                items(transactions, key = { it.id }) { tx ->
                    val isCredit = tx.type == "TOPUP" || tx.type == "REFUND"
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(if (isCredit) StatusDeliveredContainer else MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (isCredit) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                                    contentDescription = null,
                                    tint = if (isCredit) StatusDelivered else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tx.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${tx.paymentMethod} · ${tx.paymentRef}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = (if (isCredit) "+" else "-") + formatRupees(tx.amountPaise),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isCredit) StatusDelivered else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "Bal ${formatRupees(tx.balanceAfterPaise)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTopUpDialog) {
        WalletTopUpDialog(
            initialPaise = presetTopUpPaise,
            isLiveKeyConfigured = isLiveKeyConfigured,
            isBusy = isBusy,
            onDismiss = { showTopUpDialog = false },
            onConfirm = { amountPaise, method, upi, card4, bank ->
                onTopUpWallet(amountPaise, method, upi, card4, bank) { ok ->
                    if (ok) showTopUpDialog = false
                }
            },
        )
    }

    editingSubscription?.let { sub ->
        EditSubscriptionDialog(
            subscription = sub,
            deliverySlots = deliverySlots,
            addresses = addresses,
            isBusy = isBusy,
            onDismiss = { editingSubscription = null },
            onSave = { qty, slot, freq, days, addr ->
                onEditSubscription(sub.id, qty, slot, freq, days, addr) { ok ->
                    if (ok) editingSubscription = null
                }
            },
        )
    }

    cancellingSubscription?.let { sub ->
        AlertDialog(
            onDismissRequest = { cancellingSubscription = null },
            title = { Text("Cancel subscription?") },
            text = {
                Text(
                    "Your ${sub.productName} (${sub.scheduleSummary()}) deliveries will stop. You can also pause instead to resume anytime.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCancelSubscription(sub)
                        cancellingSubscription = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusSkipped),
                ) {
                    Text("Cancel plan")
                }
            },
            dismissButton = {
                TextButton(onClick = { cancellingSubscription = null }) {
                    Text("Keep plan")
                }
            },
        )
    }
}

@Composable
private fun MonthlyDeliveryCalendarCard(subscriptions: List<Subscription>) {
    val cal = remember { Calendar.getInstance() }
    val monthTitle = remember { SimpleDateFormat("MMMM yyyy", Locale.US).format(cal.time) }
    val daysInMonth = remember { cal.getActualMaximum(Calendar.DAY_OF_MONTH) }
    val todayDay = remember { cal.get(Calendar.DAY_OF_MONTH) }
    val yearMonthPrefix = remember { SimpleDateFormat("yyyy-MM-", Locale.US).format(cal.time) }

    val deliveredDays = remember(subscriptions) {
        subscriptions.flatMap { it.deliveredDates }
            .filter { it.startsWith(yearMonthPrefix) }
            .mapNotNull { it.takeLast(2).toIntOrNull() }
            .toSet()
    }
    val skippedDays = remember(subscriptions) {
        subscriptions.flatMap { it.skippedDates }
            .filter { it.startsWith(yearMonthPrefix) }
            .mapNotNull { it.takeLast(2).toIntOrNull() }
            .toSet()
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("This month · $monthTitle", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    LegendDot(StatusDelivered, "Delivered")
                    LegendDot(StatusSkipped, "Skipped")
                }
            }
            Spacer(Modifier.height(12.dp))
            (1..daysInMonth).chunked(7).forEach { week ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    week.forEach { day ->
                        val isDelivered = day in deliveredDays
                        val isSkipped = day in skippedDays
                        val isToday = day == todayDay
                        val dotBg = when {
                            isDelivered -> StatusDelivered
                            isSkipped -> StatusSkipped
                            isToday -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                        val dotFg = if (isDelivered || isSkipped || isToday) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(32.dp)
                                .clip(CircleShape)
                                .background(dotBg)
                                .border(
                                    width = if (isToday) 2.dp else 0.dp,
                                    color = if (isToday) MaterialTheme.colorScheme.secondary else Color.Transparent,
                                    shape = CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = day.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = dotFg,
                                fontWeight = if (isToday || isDelivered || isSkipped) FontWeight.Bold else FontWeight.Normal,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    repeat(7 - week.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun WalletTopUpDialog(
    initialPaise: Long,
    isLiveKeyConfigured: Boolean,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Long, PaymentMethod, String?, String?, String?) -> Unit,
) {
    var amountText by remember { mutableStateOf((initialPaise / 100L).toString()) }
    var method by remember { mutableStateOf(PaymentMethod.UPI) }
    var upiId by remember { mutableStateOf("") }
    var cardLast4 by remember { mutableStateOf("") }
    val amountRupees = amountText.toLongOrNull() ?: 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Add money to Bhog", style = MaterialTheme.typography.titleLarge)
                if (!isLiveKeyConfigured) {
                    StatusPill("Test", StatusActiveContainer, StatusActive)
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter(Char::isDigit).take(5) },
                    label = { Text("Amount (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("200", "500", "1000").forEach { amt ->
                        FilterChip(selected = amountText == amt, onClick = { amountText = amt }, label = { Text("₹$amt") })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(PaymentMethod.UPI, PaymentMethod.CARD, PaymentMethod.NETBANKING).forEach { m ->
                        FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m.label) })
                    }
                }
                if (method == PaymentMethod.UPI) {
                    OutlinedTextField(value = upiId, onValueChange = { upiId = it }, label = { Text("UPI ID (optional)") }, placeholder = { Text("name@upi") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                if (method == PaymentMethod.CARD) {
                    OutlinedTextField(
                        value = cardLast4,
                        onValueChange = { cardLast4 = it.filter(Char::isDigit).take(4) },
                        label = { Text("Card last 4 digits") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        amountRupees * 100L,
                        method,
                        upiId.takeIf { it.isNotBlank() },
                        cardLast4.takeIf { it.isNotBlank() },
                        "HDFC Bank",
                    )
                },
                enabled = !isBusy && amountRupees in 1..10000,
            ) {
                Text("Pay ₹$amountRupees")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun EditSubscriptionDialog(
    subscription: Subscription,
    deliverySlots: List<String>,
    addresses: List<Address>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (Int, String, SubscriptionFrequency, List<String>, Address?) -> Unit,
) {
    val initialDays = remember(subscription.id) { subscription.effectiveDeliveryDays() }
    var quantity by remember(subscription.id) { mutableIntStateOf(subscription.quantity.toInt().coerceIn(1, 20)) }
    var selectedSlot by remember(subscription.id) { mutableStateOf(subscription.slot) }
    var selectedFrequency by remember(subscription.id) { mutableStateOf(detectFrequencyFromDays(initialDays)) }
    var selectedDays by remember(subscription.id) { mutableStateOf(initialDays) }
    var selectedAddress by remember(subscription.id, addresses) {
        mutableStateOf(
            addresses.firstOrNull { it.formattedLine() == subscription.addressText }
                ?: addresses.firstOrNull()
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Edit subscription", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "${subscription.productName} · ${subscription.unit}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("Quantity per drop", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = formatRupees(subscription.pricePaise * quantity) + "/delivery",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    QuantityStepper(
                        quantity = quantity,
                        onDecrement = { if (quantity > 1) quantity-- },
                        onIncrement = { if (quantity < 20) quantity++ },
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Delivery schedule", style = MaterialTheme.typography.titleSmall)
                    SubscriptionSchedulePicker(
                        selectedFrequency = selectedFrequency,
                        selectedDays = selectedDays,
                        onScheduleChange = { freq, days ->
                            selectedFrequency = freq
                            selectedDays = days
                        },
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Morning slot", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        deliverySlots.forEach { slot ->
                            FilterChip(
                                selected = selectedSlot == slot,
                                onClick = { selectedSlot = slot },
                                label = { Text(slot, style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }
                }

                if (addresses.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Delivery address", style = MaterialTheme.typography.titleSmall)
                        addresses.forEach { addr ->
                            val isSelected = selectedAddress?.id == addr.id
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(
                                        width = if (isSelected) 1.5.dp else 0.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                        shape = RoundedCornerShape(12.dp),
                                    )
                                    .clickable { selectedAddress = addr },
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        Icons.Rounded.LocationOn,
                                        contentDescription = null,
                                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(addr.label, style = MaterialTheme.typography.labelLarge)
                                        Text(addr.formattedLine(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                onClick = { onSave(quantity, selectedSlot, selectedFrequency, selectedDays, selectedAddress) },
                enabled = !isBusy && selectedDays.isNotEmpty(),
                modifier = Modifier.testTag("sub_save_changes_button"),
            ) {
                Text("Save changes")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
