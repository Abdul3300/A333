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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.MarketplaceOrder
import com.example.data.UiState
import com.example.data.ZenviocoConstants
import com.example.data.formatDeliveryModeLabel
import com.example.data.formatInr
import com.example.ui.components.EmptyMarketplaceCard
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.SmallPillBadge
import com.example.ui.theme.VerifiedGreen
import com.example.ui.theme.VerifiedGreenContainer
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import com.example.data.ExpressJob
import com.example.viewmodel.MarketplaceViewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrdersScreen(
    viewModel: MarketplaceViewModel,
    onContinueShopping: () -> Unit,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (onBack != null) {
        BackHandler(onBack = onBack)
    }
    if (onBack != null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("My Orders & Live Tracking", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("orders_back_button")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            }
        ) { innerPadding ->
            OrdersScreenContent(
                viewModel = viewModel,
                onContinueShopping = onContinueShopping,
                modifier = Modifier.fillMaxSize().padding(innerPadding)
            )
        }
    } else {
        OrdersScreenContent(
            viewModel = viewModel,
            onContinueShopping = onContinueShopping,
            modifier = modifier
        )
    }
}

@Composable
private fun OrdersScreenContent(
    viewModel: MarketplaceViewModel,
    onContinueShopping: () -> Unit,
    modifier: Modifier = Modifier
) {
    val profileUi by viewModel.userProfileState.collectAsStateWithLifecycle()
    val ordersUi by viewModel.buyerOrdersState.collectAsStateWithLifecycle()
    val expressJobsUi by viewModel.buyerExpressJobsState.collectAsStateWithLifecycle()

    val currency = (profileUi as? UiState.Success)?.data?.currency ?: "INR"
    val orders = (ordersUi as? UiState.Success)?.data ?: emptyList()
    val expressJobsByOrderId = remember(expressJobsUi) {
        ((expressJobsUi as? UiState.Success)?.data ?: emptyList()).associateBy { it.orderId }
    }

    var statusFilter by remember { mutableStateOf("all") }
    var disputeOrder by remember { mutableStateOf<MarketplaceOrder?>(null) }

    val filteredOrders = remember(orders, statusFilter) {
        when (statusFilter) {
            "active" -> orders.filter { it.status !in listOf("delivered", "cancelled") }
            "delivered" -> orders.filter { it.status == "delivered" }
            "cancelled" -> orders.filter { it.status in listOf("cancelled", "disputed") }
            else -> orders
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeaderRow(
                title = "My Orders (${orders.size})",
                subtitle = "Live delivery OTP, courier tracking & buyer protection"
            )
        }

        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("all" to "All", "active" to "In Progress", "delivered" to "Delivered", "cancelled" to "Cancelled / Issues").forEach { (key, label) ->
                    item {
                        FilterChip(
                            selected = statusFilter == key,
                            onClick = { statusFilter = key },
                            label = { Text(label) },
                            modifier = Modifier.testTag("orders_filter_$key")
                        )
                    }
                }
            }
        }

        if (filteredOrders.isEmpty()) {
            item {
                EmptyMarketplaceCard(
                    title = if (orders.isEmpty()) "No orders yet" else "No orders in this filter",
                    message = if (orders.isEmpty()) {
                        "Place an order from ZENVIOCO to track real-time seller fulfillment, Delivery OTP, and shipment tracking right here."
                    } else {
                        "Switch filters to view your other past or active orders."
                    },
                    primaryLabel = if (orders.isEmpty()) "Start Shopping" else "Show All Orders",
                    onPrimaryClick = if (orders.isEmpty()) onContinueShopping else ({ statusFilter = "all" })
                )
            }
        } else {
            items(filteredOrders, key = { it.id }) { order ->
                BuyerOrderCard(
                    order = order,
                    expressJob = expressJobsByOrderId[order.id],
                    currency = currency,
                    onCancel = { viewModel.buyerUpdateOrder(order.id, "cancelled") },
                    onConfirmDelivery = { viewModel.buyerUpdateOrder(order.id, "delivered") },
                    onReportIssue = { disputeOrder = order },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
    }

    if (disputeOrder != null) {
        var selectedType by remember { mutableStateOf("order_issue") }
        var desc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { disputeOrder = null },
            title = { Text("Report Order Issue") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Order #${disputeOrder!!.id.take(6).uppercase(Locale.ROOT)} • ${disputeOrder!!.storeName}",
                        style = MaterialTheme.typography.labelLarge
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(ZenviocoConstants.DISPUTE_TYPES) { (key, label) ->
                            FilterChip(
                                selected = selectedType == key,
                                onClick = { selectedType = key },
                                label = { Text(label) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text("Describe the issue (min 5 chars)") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (desc.trim().length >= 5) {
                            viewModel.submitDispute(disputeOrder?.storeId, disputeOrder?.id, selectedType, desc)
                            disputeOrder?.let { viewModel.buyerUpdateOrder(it.id, "disputed") }
                            disputeOrder = null
                        }
                    }
                ) { Text("Submit Report") }
            },
            dismissButton = {
                TextButton(onClick = { disputeOrder = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun BuyerOrderCard(
    order: MarketplaceOrder,
    expressJob: ExpressJob? = null,
    currency: String,
    onCancel: () -> Unit,
    onConfirmDelivery: () -> Unit,
    onReportIssue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val badgeBg = when (order.status) {
        "delivered" -> VerifiedGreenContainer
        "cancelled", "disputed" -> MaterialTheme.colorScheme.errorContainer
        else -> WarningAmberContainer
    }
    val badgeFg = when (order.status) {
        "delivered" -> VerifiedGreen
        "cancelled", "disputed" -> MaterialTheme.colorScheme.onErrorContainer
        else -> WarningAmber
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("buyer_order_card_${order.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(order.storeName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Order #${order.id.take(8).uppercase(Locale.ROOT)} • ${formatDeliveryModeLabel(order.deliveryMode)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                SmallPillBadge(order.status.replace('_', ' ').uppercase(Locale.ROOT), badgeBg, badgeFg)
            }

            Text(order.itemsSummary, style = MaterialTheme.typography.bodySmall)
            Text(
                "Slot: ${order.deliverySlot} • Payment: ${order.paymentMethod} (${order.paymentStatus})",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (expressJob != null) {
                val expressStatusText = when (expressJob.status) {
                    "broadcasting" -> "⚡ Broadcasting to nearby Express riders (30–60 mins)..."
                    "accepted" -> "⚡ Rider ${expressJob.riderName ?: "Partner"} heading to ${expressJob.storeName} for pickup"
                    "picked_up" -> "⚡ Rider ${expressJob.riderName ?: "Partner"} is on the way! Share Delivery OTP ${order.deliveryOtp}"
                    "delivered" -> "⚡ Express Delivered by ${expressJob.riderName ?: "Partner"}"
                    else -> "⚡ Express Delivery (${expressJob.status})"
                }
                Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = RoundedCornerShape(10.dp)) {
                    Text(
                        text = expressStatusText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            if (!order.trackingNumber.isNullOrBlank()) {
                Surface(color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f), shape = RoundedCornerShape(10.dp)) {
                    Text(
                        text = "Shipment Tracking: ${order.courierName ?: "Logistics"} • ${order.trackingNumber}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Paid: ${formatInr(order.totalAmount, currency)}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                if (order.status !in listOf("delivered", "cancelled")) {
                    SmallPillBadge(
                        "OTP: ${order.deliveryOtp}",
                        MaterialTheme.colorScheme.secondaryContainer,
                        MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (order.status in listOf("placed", "confirmed")) {
                    OutlinedButton(onClick = onCancel) { Text("Cancel Order") }
                }
                if (order.status == "out_for_delivery") {
                    Button(onClick = onConfirmDelivery) { Text("Confirm Received") }
                }
                if (order.status == "delivered") {
                    OutlinedButton(onClick = onReportIssue) { Text("Report Issue / Refund") }
                }
            }
        }
    }
}
