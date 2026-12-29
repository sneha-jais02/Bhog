package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.Address
import com.example.data.SiteSettings
import com.example.data.Subscription
import com.example.data.SubscriptionStatus
import com.example.data.SupportTicket
import com.example.data.TicketStatus
import com.example.data.UserProfile
import com.example.data.UserRole
import com.example.data.formatRupees
import com.example.ui.theme.StatusActive
import com.example.ui.theme.StatusActiveContainer
import com.example.ui.theme.StatusDelivered
import com.example.ui.theme.StatusDeliveredContainer
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusInfoContainer
import com.example.ui.theme.StatusSkipped

@Composable
fun AccountScreen(
    profile: UserProfile?,
    currentRole: UserRole,
    settings: SiteSettings,
    addresses: List<Address>,
    subscriptions: List<Subscription>,
    tickets: List<SupportTicket>,
    onUpdateProfile: (String, String, () -> Unit) -> Unit,
    onSaveAddress: (String, String, String, String, String, String, (Boolean) -> Unit) -> Unit,
    onDeleteAddress: (String) -> Unit,
    onTogglePauseSubscription: (Subscription) -> Unit,
    onCancelSubscription: (Subscription) -> Unit,
    onManageSubscriptions: () -> Unit,
    onCreateTicket: (String, String, String, String, () -> Unit) -> Unit,
    onOpenWorkspace: (UserRole) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showEditProfile by remember { mutableStateOf(false) }
    var showAddAddress by remember { mutableStateOf(false) }
    var showNewTicket by remember { mutableStateOf(false) }
    var cancelTargetSub by remember { mutableStateOf<Subscription?>(null) }

    val liveSubscriptions = remember(subscriptions) {
        subscriptions.filter { it.parsedStatus != SubscriptionStatus.CANCELLED }
    }

    val availableWorkspaces = remember(currentRole) {
        when (currentRole) {
            UserRole.ADMIN -> listOf(UserRole.ADMIN, UserRole.VENDOR, UserRole.DELIVERY, UserRole.SUPPORT)
            UserRole.VENDOR -> listOf(UserRole.VENDOR)
            UserRole.DELIVERY -> listOf(UserRole.DELIVERY)
            UserRole.SUPPORT -> listOf(UserRole.SUPPORT)
            UserRole.CUSTOMER -> emptyList()
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Text("Account", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.secondary)
            }

            // Profile Card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = (profile?.displayName?.firstOrNull() ?: 'B').uppercase(),
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White,
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile?.displayName?.ifBlank { "Bhog Devotee" } ?: "Bhog Devotee",
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Text(
                                text = profile?.email.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(4.dp))
                            StatusPill(
                                label = currentRole.label,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.primary,
                            )
                        }
                        IconButton(onClick = { showEditProfile = true }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit profile")
                        }
                    }
                }
            }

            // Authorized Role Workspaces (Proposal Page 3)
            if (availableWorkspaces.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Operations workspaces", style = MaterialTheme.typography.titleMedium)
                            availableWorkspaces.forEach { role ->
                                val (icon, subtitle) = when (role) {
                                    UserRole.ADMIN -> Icons.Rounded.AdminPanelSettings to "Brand theme, KPIs, scheduler & roles"
                                    UserRole.VENDOR -> Icons.Rounded.Storefront to "Products, stock & order packing"
                                    UserRole.DELIVERY -> Icons.Rounded.LocalShipping to "Morning routes, dialer & live updates"
                                    UserRole.SUPPORT -> Icons.Rounded.SupportAgent to "Tickets, replies & instant refunds"
                                    UserRole.CUSTOMER -> Icons.Rounded.Storefront to ""
                                }
                                WorkspaceRow(
                                    icon = icon,
                                    title = role.label,
                                    subtitle = subtitle,
                                    onClick = { onOpenWorkspace(role) },
                                    tag = "open_workspace_${role.name.lowercase()}",
                                )
                            }
                        }
                    }
                }
            }

            // Live Subscriptions (Pause / Resume / Cancel right from Profile)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Live subscriptions (${liveSubscriptions.size})", style = MaterialTheme.typography.titleLarge)
                    TextButton(
                        onClick = onManageSubscriptions,
                        modifier = Modifier.testTag("profile_manage_subscriptions_button"),
                    ) {
                        Text(if (liveSubscriptions.isEmpty()) "Start plan" else "Edit plans")
                    }
                }
            }

            if (liveSubscriptions.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "No live recurring deliveries yet. Subscribe to fresh flowers to get daily, weekday, weekend, or custom drops.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            } else {
                items(liveSubscriptions, key = { "profile_sub_${it.id}" }) { sub ->
                    val isPaused = sub.parsedStatus == SubscriptionStatus.PAUSED
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_sub_card_${sub.id}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                BhogProductImage(
                                    imageKey = sub.imageKey,
                                    contentDescription = sub.productName,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(12.dp)),
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(sub.productName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "${sub.quantity}× ${sub.unit} · ${formatRupees(sub.pricePaise * sub.quantity)}/drop · ${sub.slot}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                StatusPill(
                                    label = if (isPaused) "Paused" else "Live",
                                    containerColor = if (isPaused) StatusActiveContainer else StatusDeliveredContainer,
                                    contentColor = if (isPaused) StatusActive else StatusDelivered,
                                )
                            }
                            WeekdayStatusStrip(activeDays = sub.effectiveDeliveryDays())
                            Text(
                                text = if (isPaused) {
                                    "Paused — morning deliveries and wallet deductions are stopped until you resume."
                                } else {
                                    "Delivering ${sub.scheduleSummary()} until you pause or cancel."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isPaused) StatusActive else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedButton(
                                    onClick = { onTogglePauseSubscription(sub) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("profile_sub_toggle_${sub.id}"),
                                ) {
                                    Icon(
                                        imageVector = if (isPaused) Icons.Rounded.PlayCircleOutline else Icons.Rounded.PauseCircleOutline,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isPaused) "Resume" else "Pause")
                                }
                                TextButton(
                                    onClick = { cancelTargetSub = sub },
                                    modifier = Modifier.testTag("profile_sub_cancel_${sub.id}"),
                                ) {
                                    Text("Cancel", color = StatusSkipped)
                                }
                            }
                        }
                    }
                }
            }

            // Saved Addresses
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Saved addresses", style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = { showAddAddress = true }) {
                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add")
                    }
                }
            }

            if (addresses.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "No saved delivery addresses yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            } else {
                items(addresses, key = { it.id }) { addr ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.LocationOn, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(addr.label, style = MaterialTheme.typography.titleSmall)
                                Text(addr.formattedLine(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { onDeleteAddress(addr.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete address", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            // Support Tickets
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Help & support", style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = { showNewTicket = true }) {
                        Icon(Icons.Rounded.SupportAgent, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Raise ticket")
                    }
                }
            }

            if (tickets.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Need help with freshness, a missed drop, or payment? Raise a ticket anytime.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            } else {
                items(tickets, key = { it.id }) { ticket ->
                    val status = ticket.parsedStatus
                    val (bg, fg) = when (status) {
                        TicketStatus.REFUNDED, TicketStatus.RESOLVED -> StatusDeliveredContainer to StatusDelivered
                        TicketStatus.IN_PROGRESS -> StatusInfoContainer to StatusInfo
                        TicketStatus.OPEN -> StatusActiveContainer to StatusActive
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(ticket.subject, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                StatusPill(status.label, bg, fg)
                            }
                            Text(ticket.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (!ticket.resolutionNote.isNullOrBlank()) {
                                Text(
                                    text = "Reply: ${ticket.resolutionNote}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StatusDelivered,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                            if (ticket.refundAmountPaise > 0L) {
                                Text(
                                    text = "Wallet refund credited: ${formatRupees(ticket.refundAmountPaise)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = StatusDelivered,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }

            // Sign Out
            item {
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = onSignOut,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("sign_out_button"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, null, tint = StatusSkipped, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Sign out", color = StatusSkipped)
                }
            }
        }
    }

    if (showEditProfile) {
        EditProfileDialog(
            initialName = profile?.displayName.orEmpty(),
            initialPhone = profile?.phone.orEmpty(),
            onDismiss = { showEditProfile = false },
            onSave = { name, phone -> onUpdateProfile(name, phone) { showEditProfile = false } },
        )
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

    if (showNewTicket) {
        CreateTicketDialog(
            initialOrderId = "",
            onDismiss = { showNewTicket = false },
            onSubmit = { orderId, cat, subj, desc ->
                onCreateTicket(orderId, cat, subj, desc) { showNewTicket = false }
            },
        )
    }

    cancelTargetSub?.let { sub ->
        AlertDialog(
            onDismissRequest = { cancelTargetSub = null },
            title = { Text("Cancel subscription?") },
            text = {
                Text("Stop recurring deliveries for ${sub.productName} (${sub.scheduleSummary()}, ${sub.slot})? No further morning drops or wallet deductions will occur.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCancelSubscription(sub)
                        cancelTargetSub = null
                    },
                    modifier = Modifier.testTag("confirm_profile_cancel_sub"),
                ) {
                    Text("Cancel plan")
                }
            },
            dismissButton = {
                TextButton(onClick = { cancelTargetSub = null }) {
                    Text("Keep plan")
                }
            },
        )
    }
}

@Composable
private fun WorkspaceRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    tag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .clickable(onClick = onClick)
            .padding(12.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Rounded.ArrowForwardIos, null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun EditProfileDialog(
    initialName: String,
    initialPhone: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var phone by remember { mutableStateOf(initialPhone) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit profile") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it.take(20) }, label = { Text("Mobile number") }, placeholder = { Text("+91 98XXXXXXXX") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = { onSave(name, phone) }, enabled = name.trim().isNotEmpty()) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun CreateTicketDialog(
    initialOrderId: String,
    onDismiss: () -> Unit,
    onSubmit: (String, String, String, String) -> Unit,
) {
    var orderId by remember { mutableStateOf(initialOrderId) }
    var category by remember { mutableStateOf("Missed Delivery") }
    var subject by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Raise support ticket", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Missed Delivery", "Freshness", "Payment").forEach { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat, style = MaterialTheme.typography.labelSmall) })
                    }
                }
                OutlinedTextField(value = orderId, onValueChange = { orderId = it }, label = { Text("Order ID (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("How can we help?") }, minLines = 3, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(orderId, category, subject, description) },
                enabled = subject.trim().length >= 2 && description.trim().length >= 4,
            ) {
                Text("Submit")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
