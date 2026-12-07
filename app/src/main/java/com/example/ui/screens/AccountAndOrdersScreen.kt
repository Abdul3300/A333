package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DirectionsBike
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppFeatureConfig
import com.example.data.Product
import com.example.data.SellerStore
import com.example.data.TrustDispute
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.ZenviocoConstants
import com.example.data.formatInr
import com.example.location.LiveLocationTracker
import com.example.ui.components.SmallPillBadge
import com.example.ui.theme.VerifiedGreen
import com.example.ui.theme.VerifiedGreenContainer
import com.example.viewmodel.MarketplaceViewModel
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun AccountAndOrdersScreen(
    viewModel: MarketplaceViewModel,
    onOpenOrders: () -> Unit,
    onOpenDairy: () -> Unit,
    onOpenStore: (SellerStore) -> Unit,
    onOpenProduct: (Product) -> Unit,
    onOpenSellerStudio: () -> Unit,
    onOpenDeliveryPartner: () -> Unit,
    onOpenParcelHub: () -> Unit,
    onOpenAdminConsole: () -> Unit,
    onSignOutClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val profileUi by viewModel.userProfileState.collectAsStateWithLifecycle()
    val ordersUi by viewModel.buyerOrdersState.collectAsStateWithLifecycle()
    val storesUi by viewModel.approvedStoresState.collectAsStateWithLifecycle()
    val productsUi by viewModel.approvedProductsState.collectAsStateWithLifecycle()
    val disputesUi by viewModel.myDisputesState.collectAsStateWithLifecycle()
    val myStoresUi by viewModel.myStoresState.collectAsStateWithLifecycle()
    val myPartnerUi by viewModel.myDeliveryPartnerState.collectAsStateWithLifecycle()
    val myHubUi by viewModel.myParcelHubState.collectAsStateWithLifecycle()
    val resellLinksUi by viewModel.myResellLinksState.collectAsStateWithLifecycle()
    val appConfig by viewModel.appConfigState.collectAsStateWithLifecycle()

    val profile = (profileUi as? UiState.Success)?.data
    val currency = profile?.currency ?: "INR"
    val orders = (ordersUi as? UiState.Success)?.data ?: emptyList()
    val allStores = (storesUi as? UiState.Success)?.data ?: emptyList()
    val allProducts = (productsUi as? UiState.Success)?.data ?: emptyList()
    val disputes = (disputesUi as? UiState.Success)?.data ?: emptyList()
    val myStores = (myStoresUi as? UiState.Success)?.data ?: emptyList()
    val myPartner = (myPartnerUi as? UiState.Success)?.data
    val myHub = (myHubUi as? UiState.Success)?.data
    val myResellLinks = (resellLinksUi as? UiState.Success)?.data ?: emptyList()

    val followedStores = remember(profile?.followedStoreIds, allStores) {
        val ids = profile?.followedStoreIds?.toSet() ?: emptySet()
        allStores.filter { it.id in ids }
    }
    val wishlistedProducts = remember(profile?.wishlistProductIds, allProducts) {
        val ids = profile?.wishlistProductIds?.toSet() ?: emptySet()
        allProducts.filter { it.id in ids }
    }

    var showSettingsDialog by remember { mutableStateOf(false) }
    var showEarnGuideDialog by remember { mutableStateOf(false) }
    var showNewDisputeDialog by remember { mutableStateOf(false) }
    var secretAdminTaps by remember { mutableIntStateOf(0) }

    val radiusLabel = ZenviocoConstants.RADIUS_OPTIONS
        .firstOrNull { it.first == (profile?.radiusKm ?: -1L) }?.second ?: "All India"

    val liveLocationSummary = remember(profile) {
        val parts = listOfNotNull(
            profile?.locality?.takeIf { it.isNotBlank() },
            profile?.city?.takeIf { it.isNotBlank() },
            profile?.country?.takeIf { it.isNotBlank() }
        )
        val pin = profile?.pinCode?.takeIf { it.isNotBlank() }
        when {
            parts.isNotEmpty() && pin != null -> "${parts.joinToString(", ")} • PIN $pin"
            parts.isNotEmpty() -> parts.joinToString(", ")
            profile?.latitude != null && profile.longitude != null ->
                "GPS Locked (${String.format(Locale.US, "%.3f", profile.latitude)}, ${String.format(Locale.US, "%.3f", profile.longitude)})"
            else -> "Not detected yet — tap Detect Live GPS or enter manually"
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Profile Identity & Quick Stats Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = (profile?.displayName ?: viewModel.currentUserName).take(1).uppercase(Locale.ROOT),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = profile?.displayName ?: viewModel.currentUserName,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = viewModel.currentUserEmail ?: "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (viewModel.isAdminUser) {
                            SmallPillBadge(
                                "SUPER ADMIN",
                                MaterialTheme.colorScheme.secondaryContainer,
                                MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AccountStatChip("Orders", orders.size.toString(), Modifier.weight(1f))
                        AccountStatChip("Wishlist", wishlistedProducts.size.toString(), Modifier.weight(1f))
                        AccountStatChip("Resells", myResellLinks.size.toString(), Modifier.weight(1f))
                    }
                }
            }
        }

        // 2. Quick Buyer Actions: My Orders & Daily Milk Plans
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickAccountTile(
                    icon = Icons.Filled.ReceiptLong,
                    title = "My Orders",
                    subtitle = "${orders.count { it.status !in listOf("delivered", "cancelled") }} active",
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = onOpenOrders,
                    modifier = Modifier.weight(1f).testTag("account_open_orders")
                )
                if (appConfig.dairySubscriptionsEnabled) {
                    QuickAccountTile(
                        icon = Icons.Filled.WaterDrop,
                        title = "Daily Milk",
                        subtitle = "Morning plans",
                        tint = MaterialTheme.colorScheme.secondary,
                        onClick = onOpenDairy,
                        modifier = Modifier.weight(1f).testTag("account_open_dairy")
                    )
                }
            }
        }

        // 3. APP SETTINGS, LIVE GPS LOCATION & LIGHT/DARK THEME TOGGLE
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("account_settings_location_card")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showSettingsDialog = true },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.Tune, contentDescription = "Settings", tint = MaterialTheme.colorScheme.primary)
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text("Settings & Live GPS Location", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("Auto-GPS, PIN Code, Radius, Language & Theme", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = liveLocationSummary, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SmallPillBadge("Range: $radiusLabel", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                                SmallPillBadge(profile?.language ?: "English", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                                SmallPillBadge(currency, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                            }
                        }
                    }

                    // Instant Dark Mode Toggle Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Dark Mode Theme", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        }
                        Switch(
                            checked = profile?.darkModeEnabled ?: false,
                            onCheckedChange = { viewModel.toggleDarkMode(it) },
                            modifier = Modifier.testTag("account_dark_mode_switch")
                        )
                    }

                    OutlinedButton(
                        onClick = { showSettingsDialog = true },
                        modifier = Modifier.fillMaxWidth().testTag("edit_app_settings_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Filled.GpsFixed, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Detect Live GPS / Edit Delivery Location")
                    }
                }
            }
        }

        // 4. TRANSPARENT "EARN WITH ZENVIOCO" RATE CARD & GUIDE
        item {
            AccountMenuCard(
                icon = Icons.Filled.MonetizationOn,
                title = "Earn With ZENVIOCO (Rate Card & Guide)",
                subtitle = "₹0 Seller Listing (${appConfig.defaultCommissionPercent}% auto-fee) • Rider ${formatInr(appConfig.expressBasePayout, currency)}+${formatInr(appConfig.expressPerKmRate, currency)}/km • Hub ${formatInr(appConfig.hubPerParcelFee, currency)}/parcel • WhatsApp Resell",
                accentColor = VerifiedGreen,
                onClick = { showEarnGuideDialog = true },
                testTag = "account_earn_guide_card"
            )
        }

        // 5. SELLER REGISTRATION & STORE STUDIO
        if (appConfig.sellerRegistrationEnabled || myStores.isNotEmpty()) {
            item {
                AccountMenuCard(
                    icon = Icons.Filled.Storefront,
                    title = if (myStores.isNotEmpty()) "Seller Store Studio" else "Become a Seller on ZENVIOCO",
                    subtitle = if (myStores.isNotEmpty()) {
                        "Manage ${myStores.first().storeName}, 2.5% auto-pricing, delivery zones & orders"
                    } else {
                        "₹0 listing fee • Choose 3 KM to Global delivery range • Keep 100% base price"
                    },
                    accentColor = MaterialTheme.colorScheme.secondary,
                    onClick = onOpenSellerStudio,
                    testTag = "account_become_seller_button"
                )
            }
        }

        // 6. EXPRESS DELIVERY PARTNER MODE
        if (appConfig.expressDeliveryEnabled) {
            item {
                val riderSubtitle = if (myPartner != null) {
                    "${if (myPartner.online) "ONLINE" else "OFFLINE"} • Wallet ${formatInr(myPartner.walletBalance, currency)} • ${myPartner.completedDeliveries} deliveries"
                } else {
                    "Uber-style 30–60 min Express alerts • Earn ${formatInr(appConfig.expressBasePayout, currency)} + ${formatInr(appConfig.expressPerKmRate, currency)}/km"
                }
                AccountMenuCard(
                    icon = Icons.Filled.DirectionsBike,
                    title = "Delivery Partner Mode (Express)",
                    subtitle = riderSubtitle,
                    accentColor = MaterialTheme.colorScheme.tertiary,
                    onClick = onOpenDeliveryPartner,
                    testTag = "account_delivery_partner_button"
                )
            }
        }

        // 7. LOCAL PARCEL HUB OFFICE DASHBOARD
        if (appConfig.parcelHubEnabled) {
            item {
                val hubSubtitle = if (myHub != null) {
                    "${myHub.hubName} (${myHub.approvalStatus.uppercase(Locale.ROOT)}) • Wallet ${formatInr(myHub.walletBalance, currency)} • ${myHub.parcelsHandled} parcels"
                } else {
                    "Open a local Parcel Hub franchise & earn ${formatInr(appConfig.hubPerParcelFee, currency)} per parcel dispatched"
                }
                AccountMenuCard(
                    icon = Icons.Filled.Inventory2,
                    title = "Local Parcel Hub Office Dashboard",
                    subtitle = hubSubtitle,
                    accentColor = MaterialTheme.colorScheme.primary,
                    onClick = onOpenParcelHub,
                    testTag = "account_parcel_hub_button"
                )
            }
        }

        // 8. SECRET SUPER ADMIN PANEL — STRICTLY VISIBLE ONLY TO qudabdul0@gmail.com
        if (viewModel.isAdminUser) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenAdminConsole)
                        .testTag("open_admin_console_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.AdminPanelSettings, contentDescription = "Super Admin Panel", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text("Super Admin Panel", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "Commission %, Rider/Hub Rates, Banners, Approvals & Live Broadcasts",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // 9. Saved Wishlist & Favorite Stores
        if (wishlistedProducts.isNotEmpty()) {
            item {
                Text("Saved Wishlist (${wishlistedProducts.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(wishlistedProducts, key = { it.id }) { prod ->
                        FilterChip(selected = true, onClick = { onOpenProduct(prod) }, label = { Text(prod.title.take(26)) })
                    }
                }
            }
        }

        if (followedStores.isNotEmpty()) {
            item {
                Text("Favorite Local Stores (${followedStores.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(followedStores, key = { it.id }) { store ->
                        FilterChip(selected = true, onClick = { onOpenStore(store) }, label = { Text("${store.storeName} • ${store.city}") })
                    }
                }
            }
        }

        // 10. Trust & Safety / Dispute Center
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Trust, Safety & Disputes (${disputes.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Report counterfeit, fraud, food safety or refund issues", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    OutlinedButton(onClick = { showNewDisputeDialog = true }, modifier = Modifier.testTag("new_dispute_button")) {
                        Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Report")
                    }
                }
            }
        }

        items(disputes, key = { it.id }) { disp ->
            DisputeTicketCard(disp)
        }

        // 11. Sign Out & Discreet Verified Admin Gesture Footer
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onSignOutClick,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sign Out")
                }

                Text(
                    text = "ZENVIOCO • TLS Secured Marketplace",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier
                        .clickable {
                            if (viewModel.isAdminUser) {
                                secretAdminTaps++
                                if (secretAdminTaps >= 5) {
                                    secretAdminTaps = 0
                                    onOpenAdminConsole()
                                }
                            }
                        }
                        .padding(vertical = 8.dp)
                )
            }
        }
    }

    if (showSettingsDialog) {
        AppSettingsAndLocationDialog(
            profile = profile,
            internationalEnabled = appConfig.internationalRadiusEnabled,
            onDismiss = { showSettingsDialog = false },
            onSave = { country, city, pin, locality, address, lat, lng, radius, lang, curr, dark ->
                viewModel.updateLocation(country, city, pin, locality, address, lat, lng, radius, lang, curr, dark)
                showSettingsDialog = false
            }
        )
    }

    if (showEarnGuideDialog) {
        EarnWithZenviocoDialog(
            appConfig = appConfig,
            currency = currency,
            resellCount = myResellLinks.size,
            onDismiss = { showEarnGuideDialog = false },
            onOpenSeller = { showEarnGuideDialog = false; onOpenSellerStudio() },
            onOpenRider = { showEarnGuideDialog = false; onOpenDeliveryPartner() },
            onOpenHub = { showEarnGuideDialog = false; onOpenParcelHub() }
        )
    }

    if (showNewDisputeDialog) {
        var selectedType by remember { mutableStateOf("counterfeit") }
        var desc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewDisputeDialog = false },
            title = { Text("Trust & Safety Report") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(ZenviocoConstants.DISPUTE_TYPES) { (key, label) ->
                            FilterChip(selected = selectedType == key, onClick = { selectedType = key }, label = { Text(label) })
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
                Button(onClick = {
                    if (desc.trim().length >= 5) {
                        viewModel.submitDispute(null, null, selectedType, desc)
                        showNewDisputeDialog = false
                    }
                }) { Text("Submit Report") }
            },
            dismissButton = { TextButton(onClick = { showNewDisputeDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun QuickAccountTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = tint, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun AccountMenuCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = title, tint = accentColor)
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = accentColor)
        }
    }
}

@Composable
private fun AccountStatChip(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun EarnWithZenviocoDialog(
    appConfig: AppFeatureConfig,
    currency: String,
    resellCount: Int,
    onDismiss: () -> Unit,
    onOpenSeller: () -> Unit,
    onOpenRider: () -> Unit,
    onOpenHub: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Earn With ZENVIOCO — Transparent Rate Card", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                EarnRuleBlock(
                    title = "1. Sell Products (₹0 Listing Fee)",
                    details = "List unlimited products for ₹0. You set your Base Payout Price and MRP. ZENVIOCO automatically adds ${appConfig.defaultCommissionPercent}% to the customer price so you receive 100% of your base price!"
                )
                EarnRuleBlock(
                    title = "2. Express Delivery Partner (30–60 Min Drops)",
                    details = "Earn ${formatInr(appConfig.expressBasePayout, currency)} base + ${formatInr(appConfig.expressPerKmRate, currency)} per km for every OTP-verified delivery. Go Online/Offline anytime with instant Delivery Wallet credits."
                )
                EarnRuleBlock(
                    title = "3. Local Parcel Hub Office Franchise",
                    details = "Receive seller drop-offs, sort parcels by city/route, and dispatch to courier/route riders. Earn ${formatInr(appConfig.hubPerParcelFee, currency)} handling commission per parcel in your Hub Wallet!"
                )
                EarnRuleBlock(
                    title = "4. WhatsApp Resell & Earn ($resellCount shared)",
                    details = "Tap the green Share & Earn button on any product, add your custom profit margin (e.g. +₹50 or +₹200), and share directly on WhatsApp to earn unlimited reselling income!"
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = onOpenSeller) { Text("Sell") }
                TextButton(onClick = onOpenRider) { Text("Deliver") }
                Button(onClick = onOpenHub) { Text("Open Hub") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun EarnRuleBlock(title: String, details: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun AppSettingsAndLocationDialog(
    profile: UserProfile?,
    internationalEnabled: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, Double?, Double?, Long, String, String, Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var country by remember { mutableStateOf(profile?.country.orEmpty()) }
    var city by remember { mutableStateOf(profile?.city.orEmpty()) }
    var locality by remember { mutableStateOf(profile?.locality.orEmpty()) }
    var pinCode by remember { mutableStateOf(profile?.pinCode.orEmpty()) }
    var address by remember { mutableStateOf(profile?.savedAddress.orEmpty()) }
    var lat by remember { mutableStateOf(profile?.latitude) }
    var lng by remember { mutableStateOf(profile?.longitude) }
    var radius by remember { mutableStateOf(profile?.radiusKm ?: -1L) }
    var language by remember { mutableStateOf(profile?.language ?: "English") }
    var currency by remember { mutableStateOf(profile?.currency ?: "INR") }
    var darkMode by remember { mutableStateOf(profile?.darkModeEnabled ?: false) }
    var gpsStatus by remember { mutableStateOf<String?>(null) }
    var detectingGps by remember { mutableStateOf(false) }

    val radiusList = remember(internationalEnabled) {
        if (internationalEnabled) ZenviocoConstants.RADIUS_OPTIONS
        else ZenviocoConstants.RADIUS_OPTIONS.filter { it.first != -2L }
    }

    val runRealGpsDetection: () -> Unit = {
        scope.launch {
            detectingGps = true
            gpsStatus = "Detecting live GPS coordinates..."
            val result = LiveLocationTracker.fetchCurrentLocationOnce(context)
            detectingGps = false
            result.onSuccess { detected ->
                lat = detected.latitude
                lng = detected.longitude
                if (detected.country.isNotBlank()) country = detected.country
                if (detected.city.isNotBlank()) city = detected.city
                if (detected.locality.isNotBlank()) locality = detected.locality
                if (detected.pinCode.isNotBlank()) pinCode = detected.pinCode
                if (detected.formattedAddress.isNotBlank()) address = detected.formattedAddress
                val locLabel = listOf(detected.locality, detected.city, detected.pinCode)
                    .filter { it.isNotBlank() }
                    .joinToString(", ")
                gpsStatus = "Live GPS locked: ${locLabel.ifBlank { "${String.format(Locale.US, "%.4f", detected.latitude)}, ${String.format(Locale.US, "%.4f", detected.longitude)}" }}"
            }.onFailure { err ->
                gpsStatus = err.localizedMessage ?: "GPS signal unavailable on this device. Enter your City & PIN manually below."
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val fine = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarse = grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (fine || coarse) runRealGpsDetection()
        else gpsStatus = "Location permission denied. Enter your City & PIN manually below."
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Settings & Live GPS Location") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        if (hasFine || hasCoarse) {
                            runRealGpsDetection()
                        } else {
                            permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        }
                    },
                    enabled = !detectingGps,
                    modifier = Modifier.fillMaxWidth().testTag("detect_live_gps_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    if (detectingGps) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    } else {
                        Icon(Icons.Filled.GpsFixed, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (detectingGps) "Detecting Live GPS..." else "Auto-Detect Real Live GPS")
                }
                if (gpsStatus != null) {
                    Text(gpsStatus ?: "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }

                Text("Optional Manual City Directory", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ZenviocoConstants.MANUAL_CITY_DIRECTORY) { preset ->
                        FilterChip(
                            selected = city.equals(preset.city, ignoreCase = true),
                            onClick = {
                                country = preset.country
                                city = preset.city
                                locality = preset.locality
                                pinCode = preset.pinCode
                                lat = preset.latitude
                                lng = preset.longitude
                                address = "${preset.locality}, ${preset.city} ${preset.pinCode}"
                            },
                            label = { Text(preset.city) }
                        )
                    }
                }

                OutlinedTextField(
                    value = country,
                    onValueChange = { country = it },
                    label = { Text("Country") },
                    placeholder = { Text("e.g., India, UAE, UK") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = city,
                        onValueChange = { city = it },
                        label = { Text("City") },
                        placeholder = { Text("Your live city") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = pinCode,
                        onValueChange = { pinCode = it.take(10) },
                        label = { Text("PIN / ZIP") },
                        singleLine = true,
                        modifier = Modifier.weight(0.8f)
                    )
                }
                OutlinedTextField(
                    value = locality,
                    onValueChange = { locality = it },
                    label = { Text("Neighborhood / Area") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Saved Delivery Address (Private)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Discovery Radius (1 KM to National / International)", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(radiusList) { (km, label) ->
                        FilterChip(selected = radius == km, onClick = { radius = km }, label = { Text(label) })
                    }
                }

                Text("Display Language", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ZenviocoConstants.LANGUAGE_OPTIONS) { lang ->
                        FilterChip(selected = language == lang, onClick = { language = lang }, label = { Text(lang) })
                    }
                }

                Text("Currency", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ZenviocoConstants.CURRENCY_OPTIONS.forEach { (code, label) ->
                        FilterChip(selected = currency == code, onClick = { currency = code }, label = { Text(label) })
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Dark Mode Theme", style = MaterialTheme.typography.labelLarge)
                    Switch(checked = darkMode, onCheckedChange = { darkMode = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(country, city, pinCode, locality, address, lat, lng, radius, language, currency, darkMode) },
                modifier = Modifier.testTag("save_location_button")
            ) { Text("Save Settings") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun DisputeTicketCard(disp: TrustDispute) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(disp.disputeType.replace('_', ' ').uppercase(Locale.ROOT), style = MaterialTheme.typography.labelLarge)
                SmallPillBadge(disp.status.uppercase(Locale.ROOT), MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(disp.description, style = MaterialTheme.typography.bodySmall)
            if (!disp.resolutionNote.isNullOrBlank()) {
                Text("Resolution: ${disp.resolutionNote}", style = MaterialTheme.typography.labelMedium, color = VerifiedGreen)
            }
        }
    }
}
