package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.DairySubscription
import com.example.data.MarketplaceOrder
import com.example.data.Product
import com.example.data.SellerStore
import com.example.data.UiState
import com.example.data.ZenviocoConstants
import com.example.data.calculateCustomerPrice
import com.example.data.calculateDiscountPercent
import com.example.data.formatDeliveryModeLabel
import com.example.data.formatDeliveryScopeLabel
import com.example.data.formatInr
import com.example.data.isRegulatedFoodCategory
import com.example.ui.components.MetricStatCard
import com.example.ui.components.SmallPillBadge
import com.example.ui.theme.VerifiedGreen
import com.example.ui.theme.VerifiedGreenContainer
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import com.example.viewmodel.MarketplaceViewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SellerStudioScreen(
    viewModel: MarketplaceViewModel,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (onBack != null) {
        BackHandler(onBack = onBack)
    }

    val content: @Composable (Modifier) -> Unit = { innerMod ->
        SellerStudioBody(viewModel = viewModel, modifier = innerMod)
    }

    if (onBack != null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Seller Registration & Store Studio") },
                    navigationIcon = {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("seller_studio_back")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            }
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                content(Modifier.fillMaxSize())
            }
        }
    } else {
        content(modifier)
    }
}

@Composable
private fun SellerStudioBody(
    viewModel: MarketplaceViewModel,
    modifier: Modifier = Modifier
) {
    val profileUi by viewModel.userProfileState.collectAsStateWithLifecycle()
    val myStoresUi by viewModel.myStoresState.collectAsStateWithLifecycle()
    val myAppUi by viewModel.mySellerApplicationState.collectAsStateWithLifecycle()
    val myProductsUi by viewModel.myProductsState.collectAsStateWithLifecycle()
    val sellerOrdersUi by viewModel.sellerOrdersState.collectAsStateWithLifecycle()
    val sellerSubsUi by viewModel.sellerSubscriptionsState.collectAsStateWithLifecycle()
    val categoriesUi by viewModel.categoriesState.collectAsStateWithLifecycle()
    val appConfig by viewModel.appConfigState.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()

    val profile = (profileUi as? UiState.Success)?.data
    val myStores = (myStoresUi as? UiState.Success)?.data ?: emptyList()
    val myApp = (myAppUi as? UiState.Success)?.data
    val myProducts = (myProductsUi as? UiState.Success)?.data ?: emptyList()
    val sellerOrders = (sellerOrdersUi as? UiState.Success)?.data ?: emptyList()
    val sellerSubs = (sellerSubsUi as? UiState.Success)?.data ?: emptyList()
    val categories = (categoriesUi as? UiState.Success)?.data ?: ZenviocoConstants.DEFAULT_CATEGORIES

    val primaryStore = myStores.firstOrNull()

    if (primaryStore == null && myApp == null) {
        SellerRegistrationFlow(
            defaultName = viewModel.currentUserName,
            defaultEmail = viewModel.currentUserEmail ?: "",
            defaultCity = profile?.city.orEmpty(),
            defaultLocality = profile?.locality.orEmpty(),
            defaultPin = profile?.pinCode.orEmpty(),
            commissionPercent = appConfig.defaultCommissionPercent,
            busy = busy,
            onSubmit = { name, mobile, email, type, storeName, cat, privAddr, pubLoc, city, pins, idDoc, fssai, bank, ifsc, hygiene, fee, minOrd, radius, scope, methods ->
                viewModel.submitSellerRegistration(
                    sellerName = name, mobile = mobile, email = email, sellerType = type,
                    storeName = storeName, storeCategory = cat, privateAddress = privAddr,
                    publicLocality = pubLoc, city = city, serviceablePinCodes = pins,
                    identityDocNumber = idDoc, fssaiLicenseNumber = fssai,
                    bankAccountMasked = bank, ifscCode = ifsc, hygieneDeclared = hygiene,
                    deliveryCharge = fee, minOrderValue = minOrd, deliveryRadiusKm = radius,
                    deliveryScope = scope, deliveryMethods = methods
                )
            },
            modifier = modifier
        )
        return
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddProductDialog by remember { mutableStateOf(false) }
    var showEditStoreZoneDialog by remember { mutableStateOf(false) }
    var dispatchOrderDialog by remember { mutableStateOf<MarketplaceOrder?>(null) }
    var editStockProduct by remember { mutableStateOf<Product?>(null) }
    val context = LocalContext.current

    val totalSales = sellerOrders.filter { it.status != "cancelled" }.sumOf { it.subtotal }
    val totalCommission = sellerOrders.filter { it.status != "cancelled" }.sumOf { it.commissionAmount }
    val netSettlement = sellerOrders.filter { it.status != "cancelled" }.sumOf { it.sellerPayout }
    val pendingOrders = sellerOrders.count { it.status in listOf("placed", "confirmed", "packed") }

    Column(modifier = modifier.fillMaxSize()) {
        // Store Header Strip
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = primaryStore?.storeName ?: myApp?.storeName ?: "Seller Studio",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            val status = primaryStore?.status ?: myApp?.status ?: "pending"
                            SmallPillBadge(
                                label = status.uppercase(Locale.ROOT),
                                containerColor = if (status == "approved") VerifiedGreenContainer else WarningAmberContainer,
                                contentColor = if (status == "approved") VerifiedGreen else WarningAmber
                            )
                            if (primaryStore != null) {
                                SmallPillBadge(
                                    formatDeliveryScopeLabel(primaryStore.deliveryScope),
                                    MaterialTheme.colorScheme.secondaryContainer,
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            if (primaryStore?.fssaiVerified == true) {
                                SmallPillBadge("FSSAI Verified", VerifiedGreenContainer, VerifiedGreen)
                            }
                        }
                    }
                    if (primaryStore != null) {
                        OutlinedButton(
                            onClick = {
                                val url = "https://zenvioco.in/store/${primaryStore.storeSlug}"
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    putExtra(Intent.EXTRA_TEXT, "Visit my Zenvioco store: ${primaryStore.storeName}\n$url")
                                    type = "text/plain"
                                }
                                context.startActivity(Intent.createChooser(intent, "Share Store Link"))
                            }
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share")
                        }
                    }
                }
            }
        }

        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Overview") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Orders (${sellerOrders.size})") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Catalog (${myProducts.size})") })
            Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("Dairy (${sellerSubs.size})") })
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (selectedTab) {
                0 -> {
                    item {
                        Surface(
                            color = VerifiedGreenContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "₹0 Listing Fee • Automatic ${appConfig.defaultCommissionPercent}% platform fee is added to customer price so you receive 100% of your base selling price!",
                                style = MaterialTheme.typography.bodySmall,
                                color = VerifiedGreen,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MetricStatCard("Total Sales", formatInr(totalSales), "${sellerOrders.size} total orders", Modifier.weight(1f))
                            MetricStatCard("Pending", "$pendingOrders", "Action required", Modifier.weight(1f))
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MetricStatCard("Net Payout", formatInr(netSettlement), "100% base price", Modifier.weight(1f))
                            MetricStatCard("Platform Fee", formatInr(totalCommission), "${appConfig.defaultCommissionPercent}% auto-added", Modifier.weight(1f))
                        }
                    }
                    if (primaryStore != null) {
                        item {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Storefront & Delivery Zone", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        OutlinedButton(onClick = { showEditStoreZoneDialog = true }) {
                                            Icon(Icons.Filled.Edit, contentDescription = null)
                                            Spacer(Modifier.width(4.dp))
                                            Text("Edit Zone")
                                        }
                                    }
                                    Text("Public URL: https://zenvioco.in/store/${primaryStore.storeSlug}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                    Text("Public Area: ${primaryStore.publicLocality}, ${primaryStore.city} (Private address hidden)", style = MaterialTheme.typography.bodySmall)
                                    Text("Delivery Scope: ${formatDeliveryScopeLabel(primaryStore.deliveryScope)} • Charge: ${formatInr(primaryStore.deliveryCharge)} • Min Order: ${formatInr(primaryStore.minOrderValue)}", style = MaterialTheme.typography.bodySmall)
                                    Text("Modes: ${primaryStore.deliveryMethods.joinToString(", ") { formatDeliveryModeLabel(it) }}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                    item {
                        Button(
                            onClick = { showAddProductDialog = true },
                            enabled = primaryStore != null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("seller_add_product_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("List a New Product (₹0 Fee)")
                        }
                    }
                }

                1 -> {
                    if (sellerOrders.isEmpty()) {
                        item { Text("No orders received yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    } else {
                        items(sellerOrders, key = { it.id }) { order ->
                            SellerOrderCard(
                                order = order,
                                onConfirm = { viewModel.sellerUpdateOrder(order.id, "confirmed") },
                                onPack = { viewModel.sellerUpdateOrder(order.id, "packed") },
                                onDispatch = { dispatchOrderDialog = order },
                                onDeliver = { viewModel.sellerUpdateOrder(order.id, "delivered") }
                            )
                        }
                    }
                }

                2 -> {
                    item {
                        Button(
                            onClick = { showAddProductDialog = true },
                            enabled = primaryStore != null,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Add Product to Catalog (₹0 Fee)")
                        }
                    }
                    items(myProducts, key = { it.id }) { prod ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(prod.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        "Customer: ${formatInr(prod.price)} (Your Payout: ${formatInr(prod.effectiveBasePrice)}) • Stock: ${prod.stockQuantity}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(
                                        "${formatDeliveryScopeLabel(prod.deliveryScope)} • ${prod.approvalStatus.uppercase(Locale.ROOT)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                OutlinedButton(onClick = { editStockProduct = prod }) {
                                    Text("Stock/Price")
                                }
                            }
                        }
                    }
                }

                3 -> {
                    val activeSubs = sellerSubs.filter { it.status == "active" }
                    val dailyLiters = activeSubs.sumOf { it.quantityMl } / 1000.0
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MetricStatCard("Daily Supply", String.format(Locale.US, "%.1f L", dailyLiters), "${activeSubs.size} active subscribers", Modifier.weight(1f))
                            MetricStatCard("Pending Dues", formatInr(sellerSubs.sumOf { it.pendingBalance }), "Milk billing ledger", Modifier.weight(1f))
                        }
                    }
                    if (sellerSubs.isEmpty()) {
                        item { Text("No dairy subscriptions assigned to your store yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    } else {
                        items(sellerSubs, key = { it.id }) { sub ->
                            SellerDairySubCard(
                                sub = sub,
                                onConfirmDelivery = { viewModel.sellerConfirmMilkDelivery(sub) }
                            )
                        }
                    }
                }
            }
        }
    }

    // Add Product Dialog with Automated 2.5% Commission Calculator & Delivery Range Selector
    if (showAddProductDialog && primaryStore != null) {
        AddProductDialog(
            store = primaryStore,
            commissionPercent = appConfig.defaultCommissionPercent,
            categories = categories.map { it.slug to it.name },
            onDismiss = { showAddProductDialog = false },
            onSave = { title, brand, cat, sub, desc, basePrice, mrp, deliveryScope, unit, qtyLabel, stock, cond, fssai, harvest, milkType, subscribable, organic, deal ->
                viewModel.addProduct(
                    store = primaryStore, title = title, brand = brand, categoryId = cat,
                    subcategory = sub, description = desc, sellerBasePrice = basePrice, mrp = mrp,
                    deliveryScope = deliveryScope, unitType = unit, unitQuantity = qtyLabel,
                    stockQuantity = stock, condition = cond, fssaiInfo = fssai,
                    harvestOrPackInfo = harvest, milkType = milkType,
                    subscribableDairy = subscribable, organicVerified = organic, dealTag = deal
                ) { showAddProductDialog = false }
            }
        )
    }

    // Store Delivery Scope & Charge Editor
    if (showEditStoreZoneDialog && primaryStore != null) {
        var scope by remember(primaryStore.id) { mutableStateOf(primaryStore.deliveryScope) }
        var fee by remember(primaryStore.id) { mutableStateOf(primaryStore.deliveryCharge.toString()) }
        var minOrd by remember(primaryStore.id) { mutableStateOf(primaryStore.minOrderValue.toString()) }
        AlertDialog(
            onDismissRequest = { showEditStoreZoneDialog = false },
            title = { Text("Update Delivery Range & Charges") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Where do you want to sell & deliver?", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(ZenviocoConstants.DELIVERY_SCOPE_OPTIONS) { (key, label) ->
                            FilterChip(selected = scope == key, onClick = { scope = key }, label = { Text(label) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = fee, onValueChange = { fee = it }, label = { Text("Delivery Fee (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = minOrd, onValueChange = { minOrd = it }, label = { Text("Min Order (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val radiusKm = when (scope) {
                        "within_3km" -> 3L
                        "within_10km" -> 10L
                        "entire_city" -> 25L
                        else -> 500L
                    }
                    viewModel.updateStoreSettings(
                        storeId = primaryStore.id,
                        description = primaryStore.description,
                        openingHours = primaryStore.openingHours,
                        deliveryScope = scope,
                        deliveryRadiusKm = radiusKm,
                        deliveryCharge = fee.toDoubleOrNull() ?: primaryStore.deliveryCharge,
                        minOrderValue = minOrd.toDoubleOrNull() ?: primaryStore.minOrderValue,
                        deliveryMethods = primaryStore.deliveryMethods,
                        storePolicies = primaryStore.storePolicies
                    )
                    showEditStoreZoneDialog = false
                }) { Text("Save Zone") }
            },
            dismissButton = { TextButton(onClick = { showEditStoreZoneDialog = false }) { Text("Cancel") } }
        )
    }

    // Dispatch & National Shipping / Tracking Dialog
    dispatchOrderDialog?.let { ord ->
        var courier by remember { mutableStateOf(ord.courierName ?: "India Post Speed Post") }
        var tracking by remember { mutableStateOf(ord.trackingNumber ?: "EE${System.currentTimeMillis().toString().takeLast(9)}IN") }
        AlertDialog(
            onDismissRequest = { dispatchOrderDialog = null },
            title = { Text("Dispatch & Tracking") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Select Courier / Logistics Partner", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("India Post Speed Post", "Shiprocket Express", "Local Parcel Hub", "Express Rider", "Seller Self-Rider")) { c ->
                            FilterChip(selected = courier == c, onClick = { courier = c }, label = { Text(c) })
                        }
                    }
                    OutlinedTextField(
                        value = tracking,
                        onValueChange = { tracking = it },
                        label = { Text("AWB / Speed Post Tracking #") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!ord.pickupOtp.isNullOrBlank()) {
                        Text("Rider Pickup OTP: ${ord.pickupOtp}", style = MaterialTheme.typography.labelMedium, color = VerifiedGreen)
                    }
                    Text("Customer Delivery OTP: ${ord.deliveryOtp}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.sellerUpdateOrder(ord.id, "out_for_delivery", courier, tracking)
                    dispatchOrderDialog = null
                }) { Text("Mark Dispatched") }
            },
            dismissButton = { TextButton(onClick = { dispatchOrderDialog = null }) { Text("Cancel") } }
        )
    }

    // Dynamic Stock & Price Edit Dialog
    editStockProduct?.let { prod ->
        var priceText by remember(prod.id) { mutableStateOf(prod.price.toString()) }
        var stockText by remember(prod.id) { mutableStateOf(prod.stockQuantity.toString()) }
        AlertDialog(
            onDismissRequest = { editStockProduct = null },
            title = { Text("Update Stock & Customer Price") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it },
                        label = { Text("Customer Price (INR)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = stockText,
                        onValueChange = { stockText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Available Stock") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val p = priceText.toDoubleOrNull() ?: prod.price
                    val s = stockText.toLongOrNull() ?: prod.stockQuantity
                    viewModel.updateProductStockPrice(prod.id, p, s)
                    editStockProduct = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editStockProduct = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SellerRegistrationFlow(
    defaultName: String,
    defaultEmail: String,
    defaultCity: String,
    defaultLocality: String,
    defaultPin: String,
    commissionPercent: Double,
    busy: Boolean,
    onSubmit: (
        String, String, String, String, String, String, String, String, String,
        List<String>, String, String?, String, String, Boolean, Double, Double, Long, String, List<String>
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    var sellerName by remember { mutableStateOf(defaultName) }
    var mobile by remember { mutableStateOf("") }
    var email by remember { mutableStateOf(defaultEmail) }
    var sellerType by remember { mutableStateOf("local_shop") }
    var storeName by remember { mutableStateOf("") }
    var storeCategory by remember { mutableStateOf("grocery") }
    var privateAddress by remember { mutableStateOf("") }
    var publicLocality by remember { mutableStateOf(defaultLocality) }
    var city by remember { mutableStateOf(defaultCity) }
    var pinCodes by remember { mutableStateOf(defaultPin) }
    var identityDoc by remember { mutableStateOf("") }
    var fssaiLicense by remember { mutableStateOf("") }
    var bankAccount by remember { mutableStateOf("") }
    var ifscCode by remember { mutableStateOf("") }
    var hygieneDeclared by remember { mutableStateOf(false) }
    var deliveryCharge by remember { mutableStateOf("25") }
    var minOrder by remember { mutableStateOf("149") }
    var deliveryScope by remember { mutableStateOf("entire_city") }
    var selectedMethods by remember { mutableStateOf(setOf("express_instant", "customer_pickup", "seller_self", "india_post")) }

    val foodRequired = isRegulatedFoodCategory(storeCategory) || sellerType in listOf("grocery_retailer", "dairy_supplier", "farmer")

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Sell on ZENVIOCO — ₹0 Listing Fee", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
            "List unlimited products for ₹0. ZENVIOCO adds only $commissionPercent% automatically to the customer price so you keep 100% of your base price. Choose your exact delivery range (3 KM to Global) below.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Text("1. Seller Type", style = MaterialTheme.typography.titleSmall)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(ZenviocoConstants.SELLER_TYPES) { (key, label) ->
                FilterChip(selected = sellerType == key, onClick = { sellerType = key }, label = { Text(label) })
            }
        }

        Text("2. Primary Category", style = MaterialTheme.typography.titleSmall)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(ZenviocoConstants.DEFAULT_CATEGORIES) { cat ->
                FilterChip(selected = storeCategory == cat.slug, onClick = { storeCategory = cat.slug }, label = { Text(cat.name) })
            }
        }

        Text("3. Delivery Range Selector (Where You Want to Sell)", style = MaterialTheme.typography.titleSmall)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(ZenviocoConstants.DELIVERY_SCOPE_OPTIONS) { (key, label) ->
                FilterChip(selected = deliveryScope == key, onClick = { deliveryScope = key }, label = { Text(label) })
            }
        }

        OutlinedTextField(value = sellerName, onValueChange = { sellerName = it }, label = { Text("Seller Full Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = mobile, onValueChange = { mobile = it.take(15) }, label = { Text("Mobile (Private)") }, placeholder = { Text("10-digit mobile") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City") }, placeholder = { Text("Your city") }, singleLine = true, modifier = Modifier.weight(1f))
        }
        OutlinedTextField(value = storeName, onValueChange = { storeName = it }, label = { Text("Business / Store Name") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("seller_store_name_input"))
        OutlinedTextField(value = publicLocality, onValueChange = { publicLocality = it }, label = { Text("Public Neighborhood / Market Area (Shown to Buyers)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = privateAddress, onValueChange = { privateAddress = it }, label = { Text("Private Street / Residential Address (Never Public)") }, minLines = 2, modifier = Modifier.fillMaxWidth().testTag("seller_private_address_input"))
        OutlinedTextField(value = pinCodes, onValueChange = { pinCodes = it }, label = { Text("Serviceable PIN Codes (comma-separated)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

        Text("4. Verification, Compliance & Bank Payout", style = MaterialTheme.typography.titleSmall)
        OutlinedTextField(value = identityDoc, onValueChange = { identityDoc = it }, label = { Text("PAN / Aadhaar / Udyam Verification Ref") }, placeholder = { Text("PAN / Udyam #") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        if (foodRequired) {
            OutlinedTextField(value = fssaiLicense, onValueChange = { fssaiLicense = it }, label = { Text("FSSAI Registration / License # (Required for Food/Dairy)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = hygieneDeclared, onCheckedChange = { hygieneDeclared = it })
                Text("I declare full compliance with food safety, storage & hygiene regulations.", style = MaterialTheme.typography.bodySmall)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = bankAccount, onValueChange = { bankAccount = it }, label = { Text("Bank A/C (Masked)") }, placeholder = { Text("XXXX-8942") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = ifscCode, onValueChange = { ifscCode = it }, label = { Text("IFSC Code") }, placeholder = { Text("SBIN0001234") }, singleLine = true, modifier = Modifier.weight(0.8f))
        }

        Text("5. Delivery Methods & Charges", style = MaterialTheme.typography.titleSmall)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(ZenviocoConstants.DELIVERY_MODES) { (key, label) ->
                FilterChip(
                    selected = key in selectedMethods,
                    onClick = {
                        selectedMethods = if (key in selectedMethods && selectedMethods.size > 1) selectedMethods - key else selectedMethods + key
                    },
                    label = { Text(label) }
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = deliveryCharge, onValueChange = { deliveryCharge = it }, label = { Text("Fee (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = minOrder, onValueChange = { minOrder = it }, label = { Text("Min Order") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
        }

        Button(
            onClick = {
                val radiusKm = when (deliveryScope) {
                    "within_3km" -> 3L
                    "within_10km" -> 10L
                    "entire_city" -> 25L
                    else -> 500L
                }
                onSubmit(
                    sellerName, mobile.ifBlank { "0000000000" }, email.ifBlank { "seller@zenvioco.in" }, sellerType,
                    storeName, storeCategory, privateAddress, publicLocality.ifBlank { city }, city,
                    pinCodes.split(",").map { it.trim() }.filter { it.isNotBlank() }.ifEmpty { listOf("000000") },
                    identityDoc.ifBlank { "KYC-PENDING" }, fssaiLicense.takeIf { it.isNotBlank() },
                    bankAccount.ifBlank { "PENDING" }, ifscCode.ifBlank { "PENDING" },
                    hygieneDeclared, deliveryCharge.toDoubleOrNull() ?: 25.0,
                    minOrder.toDoubleOrNull() ?: 149.0, radiusKm, deliveryScope,
                    selectedMethods.toList()
                )
            },
            enabled = !busy && storeName.trim().length >= 2 && city.trim().length >= 2 && privateAddress.trim().length >= 5 && (!foodRequired || hygieneDeclared),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("submit_seller_registration_button"),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text(if (busy) "Submitting..." else "Submit Registration & Open Store")
        }
    }
}

@Composable
private fun SellerOrderCard(
    order: MarketplaceOrder,
    onConfirm: () -> Unit,
    onPack: () -> Unit,
    onDispatch: () -> Unit,
    onDeliver: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Order #${order.id.take(6).uppercase(Locale.ROOT)} • ${order.buyerName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                SmallPillBadge(order.status.replace('_', ' ').uppercase(Locale.ROOT), MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Text(order.itemsSummary, style = MaterialTheme.typography.bodySmall)
            Text("Mode: ${formatDeliveryModeLabel(order.deliveryMode)} • Slot: ${order.deliverySlot}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Address: ${order.deliveryAddress}", style = MaterialTheme.typography.bodySmall)
            if (order.expressDelivery && !order.pickupOtp.isNullOrBlank()) {
                Surface(color = VerifiedGreenContainer, shape = RoundedCornerShape(10.dp)) {
                    Text(
                        text = "⚡ Express Rider Pickup OTP: ${order.pickupOtp} (Share with arriving ZENVIOCO rider)",
                        style = MaterialTheme.typography.labelMedium,
                        color = VerifiedGreen,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
            if (!order.trackingNumber.isNullOrBlank()) {
                Text("Tracking: ${order.courierName ?: "Courier"} • ${order.trackingNumber}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
            Text(
                "Total: ${formatInr(order.totalAmount)} • Platform Fee: ${formatInr(order.commissionAmount)} • Your Payout: ${formatInr(order.sellerPayout)}",
                style = MaterialTheme.typography.labelMedium,
                color = VerifiedGreen
            )
            if (order.status !in listOf("delivered", "cancelled")) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    when (order.status) {
                        "placed" -> Button(onClick = onConfirm) { Text("Confirm Order") }
                        "confirmed" -> Button(onClick = onPack) { Text("Mark Packed") }
                        "packed" -> Button(onClick = onDispatch) { Text("Dispatch / Ship") }
                        "out_for_delivery" -> Button(onClick = onDeliver) { Text("Complete (OTP ${order.deliveryOtp})") }
                    }
                }
            }
        }
    }
}

@Composable
private fun SellerDairySubCard(
    sub: DairySubscription,
    onConfirmDelivery: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${sub.buyerName} • ${sub.quantityMl} ml", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                SmallPillBadge(sub.status.uppercase(Locale.ROOT), VerifiedGreenContainer, VerifiedGreen)
            }
            Text("${sub.productName} • ${sub.deliverySlot}", style = MaterialTheme.typography.bodySmall)
            Text("Address: ${sub.deliveryAddress}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Completed: ${sub.deliveriesCompleted} • Pending Bill: ${formatInr(sub.pendingBalance)}", style = MaterialTheme.typography.labelMedium)
            if (sub.status == "active") {
                Button(onClick = onConfirmDelivery) { Text("Confirm Today's Delivery") }
            }
        }
    }
}

@Composable
private fun AddProductDialog(
    store: SellerStore,
    commissionPercent: Double,
    categories: List<Pair<String, String>>,
    onDismiss: () -> Unit,
    onSave: (
        String, String, String, String, String, Double, Double, String, String, String, Long,
        String, String?, String?, String?, Boolean, Boolean, String?
    ) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var brand by remember { mutableStateOf(store.storeName) }
    var categoryId by remember { mutableStateOf(store.primaryCategory) }
    var subcategory by remember { mutableStateOf("General") }
    var description by remember { mutableStateOf("") }
    var basePriceText by remember { mutableStateOf("") }
    var mrpText by remember { mutableStateOf("") }
    var deliveryScope by remember { mutableStateOf(store.deliveryScope.ifBlank { "entire_city" }) }
    var unitType by remember { mutableStateOf("piece") }
    var unitQty by remember { mutableStateOf("1 piece") }
    var stock by remember { mutableStateOf("25") }
    var condition by remember { mutableStateOf("new") }
    var fssaiInfo by remember { mutableStateOf("") }
    var harvestInfo by remember { mutableStateOf("") }
    var milkType by remember { mutableStateOf("") }
    var subscribable by remember { mutableStateOf(categoryId == "dairy") }
    var organic by remember { mutableStateOf(false) }
    var pickedPhotoLabel by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) pickedPhotoLabel = "Photo attached via Android Photo Picker"
    }

    val isFood = isRegulatedFoodCategory(categoryId)
    val foodBlocked = isFood && !store.fssaiVerified
    val basePrice = basePriceText.toDoubleOrNull() ?: 0.0
    val autoCustomerPrice = if (basePrice > 0.0) calculateCustomerPrice(basePrice, commissionPercent) else 0.0
    val mrpVal = mrpText.toDoubleOrNull() ?: autoCustomerPrice
    val discountPct = if (autoCustomerPrice > 0.0) calculateDiscountPercent(autoCustomerPrice, mrpVal) else 0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("List Product (₹0 Listing Fee)") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(categories) { (slug, name) ->
                        FilterChip(selected = categoryId == slug, onClick = { categoryId = slug }, label = { Text(name) })
                    }
                }
                if (foodBlocked) {
                    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(10.dp)) {
                        Text(
                            text = "Food & dairy listings require FSSAI verification on your store by Admin before publishing.",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Product Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = brand, onValueChange = { brand = it }, label = { Text("Brand / Farm") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = subcategory, onValueChange = { subcategory = it }, label = { Text("Subcategory") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = basePriceText,
                        onValueChange = { basePriceText = it },
                        label = { Text("Your Base Payout (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = mrpText,
                        onValueChange = { mrpText = it },
                        label = { Text("Product MRP (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Live Auto-Commission & Strikethrough MRP Preview
                if (basePrice > 0.0) {
                    Surface(
                        color = VerifiedGreenContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "Auto-Calculated Customer Price (+$commissionPercent% Fee)",
                                style = MaterialTheme.typography.labelSmall,
                                color = VerifiedGreen,
                                fontWeight = FontWeight.Bold
                            )
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = formatInr(autoCustomerPrice),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (mrpVal > autoCustomerPrice) {
                                    Text(
                                        text = formatInr(mrpVal),
                                        style = MaterialTheme.typography.bodySmall.copy(textDecoration = TextDecoration.LineThrough),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "$discountPct% OFF",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                            }
                            Text(
                                text = "You receive 100% of ${formatInr(basePrice)} • ₹0 listing fee",
                                style = MaterialTheme.typography.labelSmall,
                                color = VerifiedGreen
                            )
                        }
                    }
                }

                Text("Delivery Range for this Product", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ZenviocoConstants.DELIVERY_SCOPE_OPTIONS) { (key, label) ->
                        FilterChip(selected = deliveryScope == key, onClick = { deliveryScope = key }, label = { Text(label) })
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ZenviocoConstants.UNITS) { u ->
                        FilterChip(selected = unitType == u, onClick = { unitType = u; unitQty = "1 $u" }, label = { Text(u) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = unitQty, onValueChange = { unitQty = it }, label = { Text("Pack Size") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = stock, onValueChange = { stock = it.filter { c -> c.isDigit() } }, label = { Text("Stock") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(0.8f))
                }
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                if (isFood) {
                    OutlinedTextField(value = fssaiInfo, onValueChange = { fssaiInfo = it }, label = { Text("FSSAI, Expiry & Storage Info") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = harvestInfo, onValueChange = { harvestInfo = it }, label = { Text("Harvest / Packing Freshness") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                if (categoryId == "dairy") {
                    OutlinedTextField(value = milkType, onValueChange = { milkType = it }, label = { Text("Milk Type (Cow / Buffalo / Toned)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = subscribable, onCheckedChange = { subscribable = it })
                        Text("Enable Daily Milk Subscription", style = MaterialTheme.typography.bodySmall)
                    }
                }
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(pickedPhotoLabel ?: "Attach Product Photo (Photo Picker)")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val bp = basePriceText.toDoubleOrNull() ?: return@Button
                    val m = mrpText.toDoubleOrNull()?.coerceAtLeast(autoCustomerPrice) ?: autoCustomerPrice
                    val s = stock.toLongOrNull() ?: 10L
                    onSave(
                        title, brand, categoryId, subcategory, description, bp, m,
                        deliveryScope, unitType, unitQty, s, condition, fssaiInfo.takeIf { it.isNotBlank() },
                        harvestInfo.takeIf { it.isNotBlank() }, milkType.takeIf { it.isNotBlank() },
                        subscribable, organic, null
                    )
                },
                enabled = !foodBlocked && title.trim().length >= 2 && basePrice > 0.0
            ) { Text("Publish") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
