package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ALL_WEEKDAYS
import com.example.data.BrandThemePreset
import com.example.data.OrderStatus
import com.example.data.SubscriptionFrequency
import com.example.data.detectFrequencyFromDays
import com.example.data.normalizeDeliveryDays
import com.example.data.weekdayFullName
import com.example.data.weekdayShortLetter
import com.example.ui.theme.StatusActive
import com.example.ui.theme.StatusActiveContainer
import com.example.ui.theme.StatusDelivered
import com.example.ui.theme.StatusDeliveredContainer
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusInfoContainer
import com.example.ui.theme.StatusSkipped
import com.example.ui.theme.StatusSkippedContainer

fun imageKeyToDrawableRes(imageKey: String): Int = when (imageKey) {
    "img_hero_flowers" -> R.drawable.img_hero_flowers
    "img_cat_incense" -> R.drawable.img_cat_incense
    "img_cat_diya_kit" -> R.drawable.img_cat_diya_kit
    "ic_bhog_logo" -> R.drawable.ic_bhog_logo
    else -> R.drawable.img_cat_flowers
}

@Composable
fun BhogProductImage(
    imageKey: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val fallbackRes = imageKeyToDrawableRes(imageKey)
    val model: Any = if (imageKey.startsWith("https://")) imageKey else fallbackRes
    val previewPainter = if (LocalInspectionMode.current) painterResource(fallbackRes) else null
    AsyncImage(
        model = model,
        contentDescription = contentDescription,
        placeholder = previewPainter,
        error = painterResource(fallbackRes),
        contentScale = contentScale,
        modifier = modifier,
    )
}

@Composable
fun StatusPill(
    label: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = containerColor,
        modifier = modifier,
    ) {
        Text(
            text = label,
            color = contentColor,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun OrderStatusPill(status: OrderStatus, modifier: Modifier = Modifier) {
    val (bg, fg) = when (status) {
        OrderStatus.DELIVERED -> StatusDeliveredContainer to StatusDelivered
        OrderStatus.OUT_FOR_DELIVERY -> StatusActiveContainer to StatusActive
        OrderStatus.CONFIRMED, OrderStatus.PACKED -> StatusInfoContainer to StatusInfo
        OrderStatus.CANCELLED, OrderStatus.FAILED -> StatusSkippedContainer to StatusSkipped
        OrderStatus.PLACED -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
    }
    StatusPill(label = status.label, containerColor = bg, contentColor = fg, modifier = modifier)
}

@Composable
fun OrderTypeBadge(sourceType: String, modifier: Modifier = Modifier) {
    val isSub = sourceType.equals("SUBSCRIPTION", ignoreCase = true)
    val bg = if (isSub) StatusActiveContainer else MaterialTheme.colorScheme.surfaceVariant
    val fg = if (isSub) StatusActive else MaterialTheme.colorScheme.onSurfaceVariant
    val icon = if (isSub) Icons.Rounded.AutoAwesome else Icons.Rounded.ShoppingBag
    val label = if (isSub) "Daily Subscription" else "Just Once"
    Surface(
        shape = RoundedCornerShape(50),
        color = bg,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(12.dp),
            )
            Text(
                text = label,
                color = fg,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
fun QuantityStepper(
    quantity: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = modifier,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onDecrement,
                modifier = Modifier.testTag("qty_decrement"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = "Decrease quantity",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = quantity.toString(),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            IconButton(
                onClick = onIncrement,
                modifier = Modifier.testTag("qty_increment"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Increase quantity",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
fun EmptyStatePanel(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(30.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (action != null) {
                Spacer(Modifier.height(16.dp))
                action()
            }
        }
    }
}

@Composable
fun ThemePresetSelectorCard(
    preset: BrandThemePreset,
    selected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .border(if (selected) 2.dp else 1.dp, borderColor, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onSelect)
            .testTag("theme_preset_${preset.name.lowercase()}"),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                    Box(
                        Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Color(preset.primaryHex))
                            .border(2.dp, Color.White, CircleShape)
                    )
                    Box(
                        Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Color(preset.secondaryHex))
                            .border(2.dp, Color.White, CircleShape)
                    )
                    Box(
                        Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Color(preset.bgHex))
                            .border(1.dp, Color(0xFFD0C4B8), CircleShape)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(preset.label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                    Text(preset.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected theme",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubscriptionSchedulePicker(
    selectedFrequency: SubscriptionFrequency,
    selectedDays: List<String>,
    onScheduleChange: (SubscriptionFrequency, List<String>) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SubscriptionFrequency.entries.forEach { freq ->
                FilterChip(
                    selected = selectedFrequency == freq,
                    onClick = {
                        val nextDays = if (freq == SubscriptionFrequency.CUSTOM) {
                            normalizeDeliveryDays(selectedDays).ifEmpty { freq.defaultDays }
                        } else {
                            freq.defaultDays
                        }
                        onScheduleChange(freq, nextDays)
                    },
                    label = { Text(freq.label) },
                    modifier = Modifier.testTag("freq_chip_${freq.name.lowercase()}"),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ALL_WEEKDAYS.forEach { dayCode ->
                val isSelected = selectedDays.contains(dayCode)
                val fullName = weekdayFullName(dayCode)
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.secondary
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                        .border(
                            width = if (isSelected) 0.dp else 1.dp,
                            color = if (isSelected) Color.Transparent else MaterialTheme.colorScheme.outlineVariant,
                            shape = CircleShape,
                        )
                        .clickable {
                            val nextDays = if (isSelected) {
                                if (selectedDays.size > 1) selectedDays - dayCode else selectedDays
                            } else {
                                normalizeDeliveryDays(selectedDays + dayCode)
                            }
                            onScheduleChange(detectFrequencyFromDays(nextDays), nextDays)
                        }
                        .semantics { contentDescription = "$fullName${if (isSelected) ", selected" else ""}" }
                        .testTag("day_toggle_${dayCode.lowercase()}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = weekdayShortLetter(dayCode),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Text(
            text = when (selectedFrequency) {
                SubscriptionFrequency.DAILY -> "Delivers every morning (7 days/week)"
                SubscriptionFrequency.WEEKDAYS -> "Delivers Monday to Friday (5 days/week)"
                SubscriptionFrequency.WEEKENDS -> "Delivers Saturday & Sunday (2 days/week)"
                SubscriptionFrequency.CUSTOM -> "Delivers ${selectedDays.size} day${if (selectedDays.size == 1) "" else "s"}/week — tap days to toggle"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun WeekdayStatusStrip(
    activeDays: List<String>,
    modifier: Modifier = Modifier,
) {
    val activeSet = activeDays.toSet()
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ALL_WEEKDAYS.forEach { dayCode ->
            val isOn = dayCode in activeSet
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(
                        if (isOn) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                    )
                    .semantics { contentDescription = "${weekdayFullName(dayCode)}: ${if (isOn) "scheduled" else "off"}" },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = weekdayShortLetter(dayCode),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isOn) FontWeight.Bold else FontWeight.Normal,
                    color = if (isOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                )
            }
        }
    }
}
