package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Order
import com.example.data.OrderEvent
import com.example.data.OrderStatus
import com.example.data.UiState
import com.example.data.formatRupees
import com.example.ui.theme.StatusDelivered
import com.example.ui.theme.StatusSkipped
import java.text.SimpleDateFormat
import java.util.Locale

private enum class OrderFilterTab(val label: String) {
    ALL("All"),
    SUBSCRIPTIONS("Subscriptions"),
    JUST_ONCE("Just Once"),
}

@Composable
fun OrdersListScreen(
    ordersState: UiState<List<Order>>,
    onOrderClick: (Order) -> Unit,
    onBrowseClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember { mutableStateOf(OrderFilterTab.ALL) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column {
                    Text("Track orders", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.secondary)
                    Text("Subscription plans and Just Once orders — both payable via Bhog Wallet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            when (ordersState) {
                is UiState.Loading -> {
                    item {
                        Text("Loading live orders...", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(24.dp))
                    }
                }
                is UiState.Error -> {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.LocalShipping,
                            title = "Couldn't load orders",
                            subtitle = ordersState.message,
                        )
                    }
                }
                is UiState.Success -> {
                    val orders = ordersState.data
                    val subOrders = orders.filter { it.sourceType.equals("SUBSCRIPTION", ignoreCase = true) }
                    val onceOrders = orders.filter { !it.sourceType.equals("SUBSCRIPTION", ignoreCase = true) }

                    if (orders.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                                title = "No orders placed yet",
                                subtitle = "Place a Just Once order or start a live daily subscription to track morning deliveries here.",
                                action = {
                                    Button(onClick = onBrowseClick, shape = RoundedCornerShape(14.dp)) {
                                        Text("Order fresh flowers")
                                    }
                                },
                            )
                        }
                    } else {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OrderFilterTab.entries.forEach { tab ->
                                    val count = when (tab) {
                                        OrderFilterTab.ALL -> orders.size
                                        OrderFilterTab.SUBSCRIPTIONS -> subOrders.size
                                        OrderFilterTab.JUST_ONCE -> onceOrders.size
                                    }
                                    FilterChip(
                                        selected = selectedTab == tab,
                                        onClick = { selectedTab = tab },
                                        label = { Text("${tab.label} ($count)") },
                                        modifier = Modifier.testTag("orders_filter_${tab.name.lowercase()}"),
                                    )
                                }
                            }
                        }

                        if (selectedTab == OrderFilterTab.ALL || selectedTab == OrderFilterTab.SUBSCRIPTIONS) {
                            if (subOrders.isNotEmpty()) {
                                item {
                                    Text(
                                        text = "Subscription Orders (${subOrders.size})",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.secondary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(top = 4.dp),
                                    )
                                }
                                items(subOrders, key = { "sub_${it.id}" }) { order ->
                                    OrderSummaryCard(order = order, onOrderClick = onOrderClick)
                                }
                            } else if (selectedTab == OrderFilterTab.SUBSCRIPTIONS) {
                                item {
                                    EmptyStatePanel(
                                        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                                        title = "No subscription orders yet",
                                        subtitle = "Subscribe to any daily flower or garland to see your live recurring drops here.",
                                        action = {
                                            Button(onClick = onBrowseClick, shape = RoundedCornerShape(14.dp)) {
                                                Text("Explore subscriptions")
                                            }
                                        },
                                    )
                                }
                            }
                        }

                        if (selectedTab == OrderFilterTab.ALL || selectedTab == OrderFilterTab.JUST_ONCE) {
                            if (onceOrders.isNotEmpty()) {
                                item {
                                    Text(
                                        text = "Just Once Orders (${onceOrders.size})",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(top = 6.dp),
                                    )
                                }
                                items(onceOrders, key = { "once_${it.id}" }) { order ->
                                    OrderSummaryCard(order = order, onOrderClick = onOrderClick)
                                }
                            } else if (selectedTab == OrderFilterTab.JUST_ONCE) {
                                item {
                                    EmptyStatePanel(
                                        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                                        title = "No Just Once orders yet",
                                        subtitle = "Add any one-time pooja essential to your basket and check out with Bhog Wallet, UPI or Card.",
                                        action = {
                                            Button(onClick = onBrowseClick, shape = RoundedCornerShape(14.dp)) {
                                                Text("Browse essentials")
                                            }
                                        },
                                    )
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
private fun OrderSummaryCard(
    order: Order,
    onOrderClick: (Order) -> Unit,
) {
    val status = order.parsedStatus
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable { onOrderClick(order) }
            .testTag("order_card_${order.id}"),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Order #${order.id.takeLast(5).uppercase()}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                OrderStatusPill(status)
            }
            Spacer(Modifier.height(6.dp))
            OrderTypeBadge(
                sourceType = order.sourceType,
                modifier = Modifier.testTag("order_type_badge_${order.id}"),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = order.itemsSummary,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${order.slot} · ${order.area} · ${order.parsedPaymentMethod.label}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = formatRupees(order.totalPaise),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderTrackingDetailScreen(
    order: Order,
    events: List<OrderEvent>,
    onBack: () -> Unit,
    onCancelOrder: (Order) -> Unit,
    onRateOrder: (String, Int) -> Unit,
    onRaiseTicket: (Order) -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val status = order.parsedStatus
    val timeFormat = SimpleDateFormat("hh:mm a, dd MMM", Locale.US)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Order #${order.id.takeLast(5).uppercase()}", style = MaterialTheme.typography.titleLarge)
                        Text(order.etaLabel ?: "Morning slot ${order.slot}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("tracking_back_button")) {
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
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Live Animated Route Tracker Canvas
                item {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Live delivery route", style = MaterialTheme.typography.titleMedium)
                                OrderStatusPill(status)
                            }
                            Spacer(Modifier.height(8.dp))
                            OrderTypeBadge(
                                sourceType = order.sourceType,
                                modifier = Modifier.testTag("tracking_order_type_badge"),
                            )
                            Spacer(Modifier.height(14.dp))
                            LiveRouteCanvas(status = status)
                            Spacer(Modifier.height(10.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Farm", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Packed", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("On way", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Doorstep", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                // Partner Contact Card
                if (!order.deliveryPartnerName.isNullOrBlank()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.LocalShipping, null, tint = Color.White)
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(order.deliveryPartnerName.orEmpty(), style = MaterialTheme.typography.titleSmall)
                                    Text("Bhog morning partner", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                }
                                if (!order.deliveryPartnerPhone.isNullOrBlank()) {
                                    IconButton(
                                        onClick = {
                                            val dial = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${order.deliveryPartnerPhone}"))
                                            context.startActivity(dial)
                                        },
                                    ) {
                                        Icon(Icons.Rounded.Call, contentDescription = "Call delivery partner", tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }

                // Live Timeline Milestones
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Live status updates", style = MaterialTheme.typography.titleMedium)
                            if (events.isEmpty()) {
                                Text("Waiting for real-time updates from Bhog sanctuary...", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                events.forEach { ev ->
                                    Row(verticalAlignment = Alignment.Top) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier
                                                .padding(top = 2.dp)
                                                .size(18.dp),
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(ev.title, style = MaterialTheme.typography.titleSmall)
                                            Text(ev.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            val ts = ev.createdAt?.toDate()?.let { timeFormat.format(it) } ?: "Just now"
                                            Text("$ts · ${ev.actorName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Receipt & Payment Info
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Order receipt", style = MaterialTheme.typography.titleMedium)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Order type", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                OrderTypeBadge(sourceType = order.sourceType)
                            }
                            Text(order.itemsSummary, style = MaterialTheme.typography.bodyMedium)
                            Text("Deliver to: ${order.addressText}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            HorizontalDivider()
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Payment", style = MaterialTheme.typography.bodySmall)
                                Text("${order.parsedPaymentMethod.label} · ${order.paymentStatus}", style = MaterialTheme.typography.labelMedium, color = StatusDelivered)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Reference ID", style = MaterialTheme.typography.bodySmall)
                                Text(order.paymentRef, style = MaterialTheme.typography.labelMedium)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Total paid", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(formatRupees(order.totalPaise), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                            }
                        }
                    }
                }

                // Post-delivery Rating
                if (status == OrderStatus.DELIVERED) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text("Rate morning freshness", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(6.dp))
                                Row {
                                    for (star in 1..5) {
                                        IconButton(onClick = { onRateOrder(order.id, star) }) {
                                            Icon(
                                                imageVector = if (star <= order.rating) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                                contentDescription = "Rate $star stars",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(28.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Support / Cancel actions
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = { onRaiseTicket(order) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.SupportAgent, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Need help?")
                        }
                        if (status == OrderStatus.PLACED) {
                            TextButton(
                                onClick = { onCancelOrder(order) },
                                modifier = Modifier.weight(0.7f),
                            ) {
                                Text("Cancel order", color = StatusSkipped)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveRouteCanvas(status: OrderStatus) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val trackBg = MaterialTheme.colorScheme.surfaceVariant
    val progress = when (status) {
        OrderStatus.PLACED -> 0.10f
        OrderStatus.CONFIRMED -> 0.30f
        OrderStatus.PACKED -> 0.52f
        OrderStatus.OUT_FOR_DELIVERY -> 0.78f
        OrderStatus.DELIVERED -> 1.0f
        OrderStatus.CANCELLED, OrderStatus.FAILED -> 0.0f
    }

    val pulseTransition = rememberInfiniteTransition(label = "route_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.7f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "pulse_scale",
    )

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp),
    ) {
        val startX = 18.dp.toPx()
        val endX = size.width - 18.dp.toPx()
        val centerY = size.height / 2f
        val span = endX - startX

        // Dashed base track
        drawLine(
            color = trackBg,
            start = Offset(startX, centerY),
            end = Offset(endX, centerY),
            strokeWidth = 6.dp.toPx(),
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)),
        )

        // Active completed line
        val currentX = startX + span * progress
        if (progress > 0f) {
            drawLine(
                color = primary,
                start = Offset(startX, centerY),
                end = Offset(currentX, centerY),
                strokeWidth = 6.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }

        // 4 Milestone nodes
        listOf(0f, 0.33f, 0.66f, 1f).forEach { fraction ->
            val x = startX + span * fraction
            val reached = progress >= fraction
            drawCircle(
                color = if (reached) primary else trackBg,
                radius = 7.dp.toPx(),
                center = Offset(x, centerY),
            )
            drawCircle(
                color = Color.White,
                radius = 3.dp.toPx(),
                center = Offset(x, centerY),
            )
        }

        // Animated beacon at active location
        if (status != OrderStatus.CANCELLED && status != OrderStatus.FAILED) {
            drawCircle(
                color = secondary.copy(alpha = 0.22f),
                radius = 13.dp.toPx() * pulseScale,
                center = Offset(currentX, centerY),
            )
            drawCircle(
                color = secondary,
                radius = 9.dp.toPx(),
                center = Offset(currentX, centerY),
            )
            drawCircle(
                color = Color.White,
                radius = 3.5.dp.toPx(),
                center = Offset(currentX, centerY),
            )
        }
    }
}
