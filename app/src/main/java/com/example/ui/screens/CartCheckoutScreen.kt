package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppFeatureConfig
import com.example.data.ParcelHub
import com.example.data.SellerCartGroup
import com.example.data.UiState
import com.example.data.calculateExpressRiderPayout
import com.example.data.formatDeliveryModeLabel
import com.example.data.formatInr
import com.example.ui.components.EmptyMarketplaceCard
import com.example.ui.components.SmallPillBadge
import com.example.ui.theme.VerifiedGreen
import com.example.ui.theme.VerifiedGreenContainer
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import com.example.viewmodel.MarketplaceViewModel
import java.util.Locale

private fun computeEffectiveDeliveryFee(
    mode: String,
    group: SellerCartGroup,
    appConfig: AppFeatureConfig
): Double = when (mode) {
    "customer_pickup" -> 0.0
    "batched_route" -> if (group.smallOrderEligible) 10.0 else 15.0
    "express_instant" -> calculateExpressRiderPayout(group.estimatedDistanceKm, appConfig)
    "parcel_hub" -> appConfig.hubPerParcelFee + 12.0
    else -> group.deliveryFee
}

private fun buildAvailableModes(
    group: SellerCartGroup,
    appConfig: AppFeatureConfig,
    hasApprovedHubs: Boolean
): List<String> {
    val modes = linkedSetOf<String>()
    if (group.smallOrderEligible) {
        modes += "customer_pickup"
        modes += "batched_route"
    }
    if (group.sameCityForExpress && appConfig.expressDeliveryEnabled) {
        modes += "express_instant"
    }
    val storeModes = group.store?.deliveryMethods?.ifEmpty {
        listOf("seller_self", "customer_pickup", "india_post")
    } ?: listOf("seller_self", "customer_pickup", "india_post")
    modes.addAll(storeModes)
    if (appConfig.parcelHubEnabled && hasApprovedHubs) {
        modes += "parcel_hub"
    }
    return modes.toList()
}

@Composable
fun CartCheckoutScreen(
    viewModel: MarketplaceViewModel,
    onContinueShopping: () -> Unit,
    onOrderPlaced: () -> Unit,
    modifier: Modifier = Modifier
) {
    val profileUi by viewModel.userProfileState.collectAsStateWithLifecycle()
    val groups by viewModel.groupedCartState.collectAsStateWithLifecycle()
    val appConfig by viewModel.appConfigState.collectAsStateWithLifecycle()
    val parcelHubsUi by viewModel.approvedParcelHubsState.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()

    val profile = (profileUi as? UiState.Success)?.data
    val currency = profile?.currency ?: "INR"
    val approvedHubs = (parcelHubsUi as? UiState.Success)?.data ?: emptyList()

    val initialAddress = remember(profile?.savedAddress, profile?.locality, profile?.city, profile?.pinCode) {
        profile?.savedAddress?.takeIf { it.isNotBlank() }
            ?: listOfNotNull(
                profile?.locality?.takeIf { it.isNotBlank() },
                profile?.city?.takeIf { it.isNotBlank() },
                profile?.pinCode?.takeIf { it.isNotBlank() }
            ).joinToString(", ")
    }
    var deliveryAddress by remember(initialAddress) { mutableStateOf(initialAddress) }
    var paymentMethod by remember { mutableStateOf("UPI Authorized") }
    val paymentOptions = listOf("UPI Authorized", "RuPay / Card Authorized", "NetBanking", "Cash on Delivery (COD)")

    val deliveryModesByStore = remember { mutableStateMapOf<String, String>() }
    val deliverySlotsByStore = remember { mutableStateMapOf<String, String>() }
    val hubIdsByStore = remember { mutableStateMapOf<String, String>() }

    if (groups.isEmpty()) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(top = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            EmptyMarketplaceCard(
                title = "Your Multi-Seller Cart is Empty",
                message = "Add groceries, daily milk, electronics, fashion, or handmade essentials. ZENVIOCO automatically splits orders by seller with smart low-cost small-order delivery and 30–60 min Express options.",
                primaryLabel = "Explore Marketplace",
                onPrimaryClick = onContinueShopping
            )
        }
        return
    }

    val grandSubtotal = groups.sumOf { it.subtotal }
    val grandDelivery = groups.sumOf { grp ->
        val modes = buildAvailableModes(grp, appConfig, approvedHubs.isNotEmpty())
        val mode = deliveryModesByStore[grp.storeId] ?: modes.first()
        computeEffectiveDeliveryFee(mode, grp, appConfig)
    }
    val grandDiscount = groups.sumOf { it.discountAmount }
    val grandTax = groups.sumOf { it.taxAmount }
    val grandPayable = (grandSubtotal - grandDiscount + grandTax + grandDelivery).coerceAtLeast(1.0)
    val allMinOrdersMet = groups.all { it.minOrderMet }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Multi-seller & transparent logistics banner
        item {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Grouped into ${groups.size} seller order${if (groups.size > 1) "s" else ""}. Small orders (≤ ${formatInr(appConfig.smallOrderMaxAmount, currency)}) unlock ₹0 Self-Pickup or ₹10 Morning/Evening route delivery; same-city orders support 30–60 min Express riders.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

        // Individual Seller Cart Groups
        items(groups, key = { it.storeId }) { group ->
            val availableModes = buildAvailableModes(group, appConfig, approvedHubs.isNotEmpty())
            val chosenMode = deliveryModesByStore[group.storeId] ?: availableModes.first()
            val chosenSlot = deliverySlotsByStore[group.storeId] ?: when (chosenMode) {
                "express_instant" -> "⚡ Instant Express (30-60 mins)"
                "batched_route" -> "Morning (6:00 - 9:00 AM)"
                else -> "Today (2:00 - 6:00 PM)"
            }
            val effectiveDelivery = computeEffectiveDeliveryFee(chosenMode, group, appConfig)
            val chosenHubId = hubIdsByStore[group.storeId] ?: approvedHubs.firstOrNull()?.id

            SellerCheckoutGroupCard(
                group = group,
                appConfig = appConfig,
                currency = currency,
                availableModes = availableModes,
                selectedMode = chosenMode,
                selectedSlot = chosenSlot,
                effectiveDeliveryFee = effectiveDelivery,
                approvedHubs = approvedHubs,
                selectedHubId = chosenHubId,
                onModeSelected = { mode ->
                    deliveryModesByStore[group.storeId] = mode
                    if (mode == "express_instant") {
                        deliverySlotsByStore[group.storeId] = "⚡ Instant Express (30-60 mins)"
                    } else if (mode == "batched_route") {
                        deliverySlotsByStore[group.storeId] = "Morning (6:00 - 9:00 AM)"
                    }
                },
                onSlotSelected = { deliverySlotsByStore[group.storeId] = it },
                onHubSelected = { hubIdsByStore[group.storeId] = it },
                onUpdateQty = { itemId, newQty -> viewModel.updateCartItemQuantity(itemId, newQty) }
            )
        }

        // Delivery Address & Payment Authorization
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Delivery Address & Payment Authorization",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = deliveryAddress,
                        onValueChange = { deliveryAddress = it },
                        label = { Text("Full Delivery Address, City & PIN Code") },
                        placeholder = { Text("House/Flat, Street, Locality, City, PIN") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("checkout_address_input")
                    )
                    if (deliveryAddress.trim().length < 5) {
                        Text(
                            text = "Enter your full delivery address or detect Live GPS in Account > Settings to proceed.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Text("Select Payment Authorization", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(paymentOptions) { opt ->
                            FilterChip(
                                selected = paymentMethod == opt,
                                onClick = { paymentMethod = opt },
                                label = { Text(opt) }
                            )
                        }
                    }
                }
            }
        }

        // Unified Bill Summary
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Total Payable Breakdown", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    SummaryLine("Products Subtotal (incl. ${appConfig.defaultCommissionPercent}% fee)", formatInr(grandSubtotal, currency))
                    SummaryLine(
                        "Delivery Charges",
                        if (grandDelivery <= 0.0) "FREE" else formatInr(grandDelivery, currency),
                        if (grandDelivery <= 0.0) VerifiedGreen else MaterialTheme.colorScheme.onSurface
                    )
                    if (grandDiscount > 0) {
                        SummaryLine("Marketplace Discounts", "-${formatInr(grandDiscount, currency)}", VerifiedGreen)
                    }
                    SummaryLine("Applicable GST / Taxes", formatInr(grandTax, currency))
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Final Payable Amount", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            formatInr(grandPayable, currency),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            val resolvedModes = groups.associate { g ->
                                val modes = buildAvailableModes(g, appConfig, approvedHubs.isNotEmpty())
                                g.storeId to (deliveryModesByStore[g.storeId] ?: modes.first())
                            }
                            val resolvedSlots = groups.associate { g ->
                                val m = resolvedModes[g.storeId]
                                g.storeId to (deliverySlotsByStore[g.storeId] ?: when (m) {
                                    "express_instant" -> "⚡ Instant Express (30-60 mins)"
                                    "batched_route" -> "Morning (6:00 - 9:00 AM)"
                                    else -> "Today (2:00 - 6:00 PM)"
                                })
                            }
                            val resolvedHubs = groups.mapNotNull { g ->
                                if (resolvedModes[g.storeId] == "parcel_hub") {
                                    val hubId = hubIdsByStore[g.storeId] ?: approvedHubs.firstOrNull()?.id
                                    hubId?.let { g.storeId to it }
                                } else null
                            }.toMap()

                            viewModel.placeMultiSellerOrder(
                                deliveryModesByStore = resolvedModes,
                                deliverySlotsByStore = resolvedSlots,
                                deliveryAddress = deliveryAddress,
                                paymentMethod = paymentMethod,
                                hubIdByStore = resolvedHubs,
                                onComplete = onOrderPlaced
                            )
                        },
                        enabled = !busy && allMinOrdersMet && deliveryAddress.trim().length >= 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("place_multi_seller_order_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            text = if (busy) "Creating Seller Orders..." else "Place ${groups.size} Seller Order${if (groups.size > 1) "s" else ""} • ${formatInr(grandPayable, currency)}",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SellerCheckoutGroupCard(
    group: SellerCartGroup,
    appConfig: AppFeatureConfig,
    currency: String,
    availableModes: List<String>,
    selectedMode: String,
    selectedSlot: String,
    effectiveDeliveryFee: Double,
    approvedHubs: List<ParcelHub>,
    selectedHubId: String?,
    onModeSelected: (String) -> Unit,
    onSlotSelected: (String) -> Unit,
    onHubSelected: (String) -> Unit,
    onUpdateQty: (String, Long) -> Unit
) {
    val slotOptions = when (selectedMode) {
        "express_instant" -> listOf("⚡ Instant Express (30-60 mins)")
        "batched_route" -> listOf("Morning (6:00 - 9:00 AM)", "Evening (5:00 - 8:00 PM)")
        else -> listOf("Morning (6:00 - 9:00 AM)", "Today (2:00 - 6:00 PM)", "Standard Dispatch")
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(group.storeName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            group.store?.let { "${it.publicLocality}, ${it.city}" } ?: "Verified Seller",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (group.minOrderMet) {
                    SmallPillBadge("Ready", VerifiedGreenContainer, VerifiedGreen)
                } else {
                    SmallPillBadge("Below Min Order", WarningAmberContainer, WarningAmber)
                }
            }

            if (group.smallOrderEligible) {
                Surface(
                    color = VerifiedGreenContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Small-Order Savings (≤ ${formatInr(appConfig.smallOrderMaxAmount, currency)}): Zero hub overhead — choose ₹0 Self-Pickup or ₹10 Morning/Evening Kirana Route!",
                        style = MaterialTheme.typography.labelSmall,
                        color = VerifiedGreen,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (!group.minOrderMet) {
                Text(
                    text = "Add more from ${group.storeName} to meet minimum order of ${formatInr(group.store?.minOrderValue ?: 0.0, currency)}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = WarningAmber
                )
            }

            group.items.forEach { item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.productName, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${item.unitLabel} • ${formatInr(item.unitPrice, currency)} each",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { onUpdateQty(item.id, item.quantity - 1) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                        ) { Text("-") }
                        Text("${item.quantity}", style = MaterialTheme.typography.titleSmall)
                        OutlinedButton(
                            onClick = { onUpdateQty(item.id, item.quantity + 1) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                        ) { Text("+") }
                    }
                }
            }

            HorizontalDivider()

            Text("Fulfillment Method", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(availableModes) { mode ->
                    FilterChip(
                        selected = selectedMode == mode,
                        onClick = { onModeSelected(mode) },
                        label = { Text(formatDeliveryModeLabel(mode)) }
                    )
                }
            }

            if (selectedMode == "express_instant") {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.Bolt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Uber-style Express Dispatch (~${String.format(Locale.US, "%.1f", group.estimatedDistanceKm)} km): Live broadcast to online riders • Payout ${formatInr(effectiveDeliveryFee, currency)} • Pickup & Delivery OTP protected.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }

            if (selectedMode == "parcel_hub" && approvedHubs.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.LocalShipping,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Select Authorized Local Parcel Hub", style = MaterialTheme.typography.labelMedium)
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(approvedHubs, key = { it.id }) { hub ->
                            FilterChip(
                                selected = selectedHubId == hub.id,
                                onClick = { onHubSelected(hub.id) },
                                label = { Text("${hub.hubName} (${hub.city})") }
                            )
                        }
                    }
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(slotOptions) { slot ->
                    FilterChip(
                        selected = selectedSlot == slot,
                        onClick = { onSlotSelected(slot) },
                        label = { Text(slot) }
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    SummaryLine("Seller Subtotal", formatInr(group.subtotal, currency))
                    SummaryLine(
                        "Delivery (${formatDeliveryModeLabel(selectedMode)})",
                        if (effectiveDeliveryFee <= 0.0) "Free" else formatInr(effectiveDeliveryFee, currency),
                        if (effectiveDeliveryFee <= 0.0) VerifiedGreen else MaterialTheme.colorScheme.onSurface
                    )
                    SummaryLine("GST", formatInr(group.taxAmount, currency))
                    SummaryLine(
                        "Seller Order Total",
                        formatInr((group.subtotal - group.discountAmount + group.taxAmount + effectiveDeliveryFee).coerceAtLeast(1.0), currency),
                        MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryLine(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelLarge, color = valueColor)
    }
}
