package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.DairySubscription
import com.example.data.Product
import com.example.data.UiState
import com.example.data.ZenviocoConstants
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
import com.example.viewmodel.MarketplaceViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DairyScreen(
    viewModel: MarketplaceViewModel,
    initialProductToSubscribe: Product? = null,
    onClearInitialSubscribe: () -> Unit = {},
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
                    title = { Text("Daily Milk & Dairy Plans", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("dairy_back_button")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            }
        ) { innerPadding ->
            DairyScreenContent(
                viewModel = viewModel,
                initialProductToSubscribe = initialProductToSubscribe,
                onClearInitialSubscribe = onClearInitialSubscribe,
                modifier = Modifier.fillMaxSize().padding(innerPadding)
            )
        }
    } else {
        DairyScreenContent(
            viewModel = viewModel,
            initialProductToSubscribe = initialProductToSubscribe,
            onClearInitialSubscribe = onClearInitialSubscribe,
            modifier = modifier
        )
    }
}

@Composable
private fun DairyScreenContent(
    viewModel: MarketplaceViewModel,
    initialProductToSubscribe: Product? = null,
    onClearInitialSubscribe: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val profileUi by viewModel.userProfileState.collectAsStateWithLifecycle()
    val productsUi by viewModel.approvedProductsState.collectAsStateWithLifecycle()
    val subscriptionsUi by viewModel.buyerSubscriptionsState.collectAsStateWithLifecycle()

    val profile = (profileUi as? UiState.Success)?.data
    val allDairyProducts = remember(productsUi) {
        ((productsUi as? UiState.Success)?.data ?: emptyList()).filter { it.categoryId == "dairy" }
    }
    val subscriptions = (subscriptionsUi as? UiState.Success)?.data ?: emptyList()

    var selectedMilkFilter by remember { mutableStateOf("All") }
    var productForDialog by remember(initialProductToSubscribe) { mutableStateOf(initialProductToSubscribe) }
    var editingAddressSub by remember { mutableStateOf<DairySubscription?>(null) }
    var editingQtySub by remember { mutableStateOf<DairySubscription?>(null) }

    val dairyFilters = listOf("All", "Cow Milk", "Buffalo Milk", "Toned Milk", "Curd", "Paneer", "Butter", "Ghee")
    val filteredDairy = remember(allDairyProducts, selectedMilkFilter) {
        if (selectedMilkFilter == "All") allDairyProducts
        else allDairyProducts.filter {
            it.subcategory.equals(selectedMilkFilter, ignoreCase = true) ||
                it.milkType.equals(selectedMilkFilter, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Editorial Dairy Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .height(175.dp)
                    .clip(RoundedCornerShape(22.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_dairy_fresh_1796641913765),
                    contentDescription = stringResource(R.string.cd_dairy_banner),
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color(0x22042B22), Color(0xD9042B22))))
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(18.dp)
                ) {
                    SmallPillBadge("FSSAI VERIFIED DAIRIES", VerifiedGreenContainer, VerifiedGreen)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Fresh Milk & Daily Dairy Subscriptions",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Morning & evening slots • Pause, skip or adjust quantity anytime",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD2EFE7)
                    )
                }
            }
        }

        // Active Customer Subscriptions
        item {
            SectionHeaderRow(
                title = "My Milk Subscriptions (${subscriptions.size})",
                subtitle = "Automatic recurring reminders with explicit billing consent"
            )
        }

        if (subscriptions.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text(
                        text = "No active milk subscriptions yet. Pick any fresh milk or dairy item below to schedule morning or evening doorstep delivery.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(subscriptions, key = { it.id }) { sub ->
                DairySubscriptionCard(
                    sub = sub,
                    onPauseResume = {
                        val next = if (sub.status == "active") "paused" else "active"
                        viewModel.updateBuyerSubscription(
                            subscriptionId = sub.id,
                            status = next,
                            feedback = if (next == "paused") "Subscription paused" else "Subscription resumed"
                        )
                    },
                    onSkipTomorrow = {
                        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }
                        val tomorrow = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
                        viewModel.updateBuyerSubscription(
                            subscriptionId = sub.id,
                            skipNextDate = tomorrow,
                            feedback = "Skipped delivery for $tomorrow"
                        )
                    },
                    onEditQuantity = { editingQtySub = sub },
                    onEditAddress = { editingAddressSub = sub },
                    onPayPending = {
                        viewModel.updateBuyerSubscription(
                            subscriptionId = sub.id,
                            clearPendingBalance = true,
                            feedback = "Settled invoice balance of ${formatInr(sub.pendingBalance)}"
                        )
                    },
                    onCancel = {
                        viewModel.updateBuyerSubscription(
                            subscriptionId = sub.id,
                            status = "cancelled",
                            feedback = "Milk subscription cancelled"
                        )
                    }
                )
            }
        }

        // Dairy Category Filter Chips
        item {
            SectionHeaderRow(
                title = "Fresh Dairy Marketplace",
                subtitle = "Verified source, packaging, freshness & daily stock"
            )
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(dairyFilters) { filter ->
                    FilterChip(
                        selected = selectedMilkFilter == filter,
                        onClick = { selectedMilkFilter = filter },
                        label = { Text(filter) }
                    )
                }
            }
        }

        if (filteredDairy.isEmpty()) {
            item {
                EmptyMarketplaceCard(
                    title = "No dairy listings available",
                    message = if (viewModel.isAdminUser) {
                        "Seed the starter catalog or register an FSSAI-verified dairy seller to list cow milk, buffalo milk, curd, paneer, and ghee."
                    } else {
                        "No verified dairy items match this filter yet."
                    },
                    primaryLabel = if (viewModel.isAdminUser) "Populate Starter Catalog" else null,
                    onPrimaryClick = if (viewModel.isAdminUser) viewModel::adminSeedStarterCatalog else null
                )
            }
        } else {
            items(filteredDairy, key = { it.id }) { prod ->
                DairyProductMarketplaceCard(
                    product = prod,
                    onBuyOnce = { viewModel.addToCart(prod) },
                    onSubscribe = { productForDialog = prod }
                )
            }
        }
    }

    // Create Dairy Subscription Modal
    val activeProduct = productForDialog
    if (activeProduct != null) {
        val cleanDefaultAddress = profile?.savedAddress?.takeIf { it.isNotBlank() }
            ?: listOfNotNull(
                profile?.locality?.takeIf { it.isNotBlank() },
                profile?.city?.takeIf { it.isNotBlank() },
                profile?.pinCode?.takeIf { it.isNotBlank() }
            ).joinToString(", ")
        CreateDairySubscriptionDialog(
            product = activeProduct,
            defaultAddress = cleanDefaultAddress,
            onDismiss = {
                productForDialog = null
                onClearInitialSubscribe()
            },
            onConfirm = { qtyMl, planType, weekdays, slot, address, consent ->
                viewModel.createDairySubscription(
                    product = activeProduct,
                    quantityMl = qtyMl,
                    planType = planType,
                    selectedWeekdays = weekdays,
                    deliverySlot = slot,
                    deliveryAddress = address,
                    consentAuthorized = consent
                ) {
                    productForDialog = null
                    onClearInitialSubscribe()
                }
            }
        )
    }

    // Change Quantity Dialog
    editingQtySub?.let { sub ->
        var qtyInput by remember(sub.id) { mutableStateOf(sub.quantityMl.toString()) }
        AlertDialog(
            onDismissRequest = { editingQtySub = null },
            title = { Text("Change Delivery Quantity (ml)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(250L, 500L, 1000L, 2000L).forEach { preset ->
                            FilterChip(
                                selected = qtyInput == preset.toString(),
                                onClick = { qtyInput = preset.toString() },
                                label = { Text(if (preset >= 1000L) "${preset / 1000}L" else "${preset}ml") }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = qtyInput,
                        onValueChange = { qtyInput = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Custom quantity (ml)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val newMl = qtyInput.toLongOrNull()?.coerceIn(100L, 20000L) ?: sub.quantityMl
                    val ratio = newMl.toDouble() / sub.quantityMl.coerceAtLeast(100L).toDouble()
                    val newPrice = (sub.pricePerDelivery * ratio).coerceAtLeast(10.0)
                    viewModel.updateBuyerSubscription(
                        subscriptionId = sub.id,
                        quantityMl = newMl,
                        pricePerDelivery = newPrice,
                        feedback = "Updated quantity to ${newMl} ml"
                    )
                    editingQtySub = null
                }) { Text("Update") }
            },
            dismissButton = { TextButton(onClick = { editingQtySub = null }) { Text("Cancel") } }
        )
    }

    // Change Address Dialog
    editingAddressSub?.let { sub ->
        var addrInput by remember(sub.id) { mutableStateOf(sub.deliveryAddress) }
        AlertDialog(
            onDismissRequest = { editingAddressSub = null },
            title = { Text("Update Milk Delivery Address") },
            text = {
                OutlinedTextField(
                    value = addrInput,
                    onValueChange = { addrInput = it },
                    label = { Text("Delivery Address") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (addrInput.trim().length >= 5) {
                        viewModel.updateBuyerSubscription(
                            subscriptionId = sub.id,
                            deliveryAddress = addrInput,
                            feedback = "Delivery address updated"
                        )
                        editingAddressSub = null
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingAddressSub = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun DairyProductMarketplaceCard(
    product: Product,
    onBuyOnce: () -> Unit,
    onSubscribe: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SmallPillBadge(product.milkType ?: product.subcategory, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                        if (product.organicVerified) {
                            SmallPillBadge("A2 / Organic", VerifiedGreenContainer, VerifiedGreen)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(product.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("${product.storeName} • ${product.unitQuantity}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(formatInr(product.price), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Text("Stock: ${product.stockQuantity}", style = MaterialTheme.typography.labelSmall, color = VerifiedGreen)
                }
            }

            if (!product.harvestOrPackInfo.isNullOrBlank()) {
                Text("Freshness: ${product.harvestOrPackInfo}", style = MaterialTheme.typography.bodySmall)
            }
            if (!product.fssaiInfo.isNullOrBlank()) {
                Text(product.fssaiInfo, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onBuyOnce,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Buy Once") }
                Button(
                    onClick = onSubscribe,
                    modifier = Modifier
                        .weight(1.3f)
                        .testTag("subscribe_dairy_${product.id}"),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Subscribe Daily") }
            }
        }
    }
}

@Composable
private fun DairySubscriptionCard(
    sub: DairySubscription,
    onPauseResume: () -> Unit,
    onSkipTomorrow: () -> Unit,
    onEditQuantity: () -> Unit,
    onEditAddress: () -> Unit,
    onPayPending: () -> Unit,
    onCancel: () -> Unit
) {
    val badgeBg = when (sub.status) {
        "active" -> VerifiedGreenContainer
        "paused" -> WarningAmberContainer
        else -> MaterialTheme.colorScheme.errorContainer
    }
    val badgeFg = when (sub.status) {
        "active" -> VerifiedGreen
        "paused" -> WarningAmber
        else -> MaterialTheme.colorScheme.onErrorContainer
    }
    val planLabel = ZenviocoConstants.DAIRY_PLAN_TYPES.firstOrNull { it.first == sub.planType }?.second ?: sub.planType

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("dairy_sub_card_${sub.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(sub.productName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("${sub.storeName} • ${sub.quantityMl} ml • $planLabel", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                SmallPillBadge(sub.status.uppercase(Locale.ROOT), badgeBg, badgeFg)
            }

            Text("Slot: ${sub.deliverySlot}", style = MaterialTheme.typography.bodySmall)
            Text("Address: ${sub.deliveryAddress}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!sub.skipNextDate.isNullOrBlank()) {
                Text("Skipping delivery on: ${sub.skipNextDate}", style = MaterialTheme.typography.labelMedium, color = WarningAmber)
            }

            // Delivery history & billing invoice summary
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Delivered", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${sub.deliveriesCompleted} days", style = MaterialTheme.typography.titleSmall)
                        if (!sub.lastDeliveredDate.isNullOrBlank()) {
                            Text("Last: ${sub.lastDeliveredDate}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Per Delivery: ${formatInr(sub.pricePerDelivery)}", style = MaterialTheme.typography.labelMedium)
                        Text(
                            "Pending Due: ${formatInr(sub.pendingBalance)}",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (sub.pendingBalance > 0) MaterialTheme.colorScheme.secondary else VerifiedGreen
                        )
                    }
                }
            }

            if (sub.status != "cancelled") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        OutlinedButton(onClick = onPauseResume) {
                            Text(if (sub.status == "active") "Pause" else "Resume")
                        }
                    }
                    item {
                        OutlinedButton(onClick = onSkipTomorrow) { Text("Skip Tomorrow") }
                    }
                    item {
                        OutlinedButton(onClick = onEditQuantity) { Text("Change Qty") }
                    }
                    item {
                        OutlinedButton(onClick = onEditAddress) { Text("Change Address") }
                    }
                    if (sub.pendingBalance > 0) {
                        item {
                            Button(onClick = onPayPending) { Text("Pay Invoice") }
                        }
                    }
                    item {
                        TextButton(onClick = onCancel) {
                            Text("Cancel", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateDairySubscriptionDialog(
    product: Product,
    defaultAddress: String,
    onDismiss: () -> Unit,
    onConfirm: (Long, String, List<String>, String, String, Boolean) -> Unit
) {
    var selectedQtyMl by remember { mutableLongStateOf(500L) }
    var customQtyText by remember { mutableStateOf("") }
    var selectedPlan by remember { mutableStateOf("daily") }
    var selectedWeekdays by remember { mutableStateOf(setOf("Mon", "Wed", "Fri")) }
    var selectedSlot by remember { mutableStateOf("Morning (6:00 - 7:30 AM)") }
    var address by remember { mutableStateOf(defaultAddress) }
    var consentChecked by remember { mutableStateOf(false) }

    val effectiveMl = customQtyText.toLongOrNull()?.coerceIn(100L, 20000L) ?: selectedQtyMl
    val unitPriceEst = product.price * (effectiveMl / 1000.0) * (if (selectedPlan == "morning_evening") 2.0 else 1.0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Subscribe: ${product.title}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Select Quantity per Delivery", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf(250L to "250 ml", 500L to "500 ml", 1000L to "1 Liter", 2000L to "2 Liters")) { (ml, lbl) ->
                        FilterChip(
                            selected = customQtyText.isBlank() && selectedQtyMl == ml,
                            onClick = {
                                customQtyText = ""
                                selectedQtyMl = ml
                            },
                            label = { Text(lbl) }
                        )
                    }
                }
                OutlinedTextField(
                    value = customQtyText,
                    onValueChange = { customQtyText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Or Custom Quantity (ml)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Subscription Plan", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ZenviocoConstants.DAIRY_PLAN_TYPES) { (key, label) ->
                        FilterChip(
                            selected = selectedPlan == key,
                            onClick = {
                                selectedPlan = key
                                selectedSlot = when (key) {
                                    "evening" -> "Evening (5:30 - 7:00 PM)"
                                    "morning_evening" -> "Morning 6:30 AM & Evening 6:00 PM"
                                    else -> "Morning (6:00 - 7:30 AM)"
                                }
                            },
                            label = { Text(label) }
                        )
                    }
                }

                if (selectedPlan == "weekdays") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")) { day ->
                            FilterChip(
                                selected = day in selectedWeekdays,
                                onClick = {
                                    selectedWeekdays = if (day in selectedWeekdays) selectedWeekdays - day else selectedWeekdays + day
                                },
                                label = { Text(day) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Delivery Address") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "Estimated ${formatInr(unitPriceEst)} / delivery • Slot: $selectedSlot",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = consentChecked,
                                onCheckedChange = { consentChecked = it },
                                modifier = Modifier.testTag("dairy_billing_consent_checkbox")
                            )
                            Text(
                                text = "I explicitly authorize recurring billing reminders & payment settlement for confirmed milk deliveries. I can pause or cancel anytime.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        effectiveMl,
                        selectedPlan,
                        selectedWeekdays.toList(),
                        selectedSlot,
                        address,
                        consentChecked
                    )
                },
                enabled = consentChecked && address.trim().length >= 5,
                modifier = Modifier.testTag("confirm_dairy_subscription_button")
            ) {
                Text("Activate Plan")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
