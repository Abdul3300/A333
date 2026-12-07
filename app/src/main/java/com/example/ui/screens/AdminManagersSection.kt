package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AppFeatureConfig
import com.example.data.HomeBanner
import com.example.data.MarketplaceCategory
import com.example.data.MarketplaceOrder
import com.example.data.SellerApplication
import com.example.data.SellerStore
import com.example.data.TrustDispute
import com.example.data.UserProfile
import com.example.data.formatInr
import com.example.data.formatSellerTypeLabel
import com.example.ui.components.SmallPillBadge
import com.example.ui.theme.VerifiedGreen
import com.example.ui.theme.VerifiedGreenContainer
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import java.util.Locale

fun LazyListScope.adminModulesAndCategoriesItems(
    appConfig: AppFeatureConfig,
    categories: List<MarketplaceCategory>,
    onSaveConfig: (AppFeatureConfig) -> Unit,
    onAddCategory: () -> Unit,
    onEditCategory: (MarketplaceCategory) -> Unit
) {
    item {
        DynamicModulesCard(appConfig = appConfig, onSaveConfig = onSaveConfig)
    }

    item {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Categories & Commission Rules (${categories.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Button(onClick = onAddCategory, modifier = Modifier.testTag("admin_add_category_button")) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text("New")
            }
        }
    }

    items(categories, key = { it.slug }) { cat ->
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(cat.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        val commLabel = if (cat.commissionType == "fixed") {
                            "${formatInr(cat.commissionValue)} fixed/unit"
                        } else {
                            "${cat.commissionValue}% commission"
                        }
                        Text(
                            "$commLabel • GST ${cat.gstPercent}% • ${if (cat.requiresFssai) "FSSAI Req" else "Standard"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    OutlinedButton(onClick = { onEditCategory(cat) }) { Text("Edit") }
                }
                Text(
                    "Subcategories: ${cat.subcategories.joinToString(", ")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun DynamicModulesCard(
    appConfig: AppFeatureConfig,
    onSaveConfig: (AppFeatureConfig) -> Unit
) {
    var announcement by remember(appConfig.announcementText) { mutableStateOf(appConfig.announcementText ?: "") }
    var commissionPct by remember(appConfig.defaultCommissionPercent) { mutableStateOf(appConfig.defaultCommissionPercent.toString()) }
    var riderBase by remember(appConfig.expressBasePayout) { mutableStateOf(appConfig.expressBasePayout.toString()) }
    var riderPerKm by remember(appConfig.expressPerKmRate) { mutableStateOf(appConfig.expressPerKmRate.toString()) }
    var hubFee by remember(appConfig.hubPerParcelFee) { mutableStateOf(appConfig.hubPerParcelFee.toString()) }
    var smallOrderMax by remember(appConfig.smallOrderMaxAmount) { mutableStateOf(appConfig.smallOrderMaxAmount.toString()) }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Commission, Rider & Hub Rate Controller", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "Changes apply instantly across seller auto-pricing, Express delivery payouts, Parcel Hub handling fees, and Small-Order rules.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = commissionPct,
                    onValueChange = { commissionPct = it },
                    label = { Text("Commission %") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = hubFee,
                    onValueChange = { hubFee = it },
                    label = { Text("Hub ₹/Parcel") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = riderBase,
                    onValueChange = { riderBase = it },
                    label = { Text("Rider Base ₹") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = riderPerKm,
                    onValueChange = { riderPerKm = it },
                    label = { Text("Rider ₹/KM") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = smallOrderMax,
                    onValueChange = { smallOrderMax = it },
                    label = { Text("Small Ord ≤₹") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = announcement,
                onValueChange = { announcement = it },
                label = { Text("Live Global Notification / Flash Deal Broadcast") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    onSaveConfig(
                        appConfig.copy(
                            defaultCommissionPercent = (commissionPct.toDoubleOrNull() ?: appConfig.defaultCommissionPercent).coerceIn(0.0, 50.0),
                            expressBasePayout = (riderBase.toDoubleOrNull() ?: appConfig.expressBasePayout).coerceIn(10.0, 500.0),
                            expressPerKmRate = (riderPerKm.toDoubleOrNull() ?: appConfig.expressPerKmRate).coerceIn(1.0, 100.0),
                            hubPerParcelFee = (hubFee.toDoubleOrNull() ?: appConfig.hubPerParcelFee).coerceIn(1.0, 200.0),
                            smallOrderMaxAmount = (smallOrderMax.toDoubleOrNull() ?: appConfig.smallOrderMaxAmount).coerceIn(20.0, 1000.0),
                            announcementText = announcement.trim()
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth().testTag("admin_save_rates_button")
            ) {
                Text("Save Rates & Broadcast Live Alert")
            }

            Text("Live Feature Module Toggles", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            ModuleToggleRow(
                label = "⚡ Uber-Style Express Delivery (30–60 mins)",
                checked = appConfig.expressDeliveryEnabled,
                onChecked = { onSaveConfig(appConfig.copy(expressDeliveryEnabled = it)) }
            )
            ModuleToggleRow(
                label = "📦 Local Parcel Hub Office Network",
                checked = appConfig.parcelHubEnabled,
                onChecked = { onSaveConfig(appConfig.copy(parcelHubEnabled = it)) }
            )
            ModuleToggleRow(
                label = "💬 WhatsApp Resell & Earn Margin Sharing",
                checked = appConfig.whatsappResellEnabled,
                onChecked = { onSaveConfig(appConfig.copy(whatsappResellEnabled = it)) }
            )
            ModuleToggleRow(
                label = "📷 AI Visual Image Search (Gemini Vision)",
                checked = appConfig.visualSearchEnabled,
                onChecked = { onSaveConfig(appConfig.copy(visualSearchEnabled = it)) }
            )
            ModuleToggleRow(
                label = "Under ₹99 / ₹199 / ₹299 Store Shelf",
                checked = appConfig.under299StoreEnabled,
                onChecked = { onSaveConfig(appConfig.copy(under299StoreEnabled = it)) }
            )
            ModuleToggleRow(
                label = "Daily Dairy Subscriptions Module",
                checked = appConfig.dairySubscriptionsEnabled,
                onChecked = { onSaveConfig(appConfig.copy(dairySubscriptionsEnabled = it)) }
            )
            ModuleToggleRow(
                label = "Seller Registration in Account Tab",
                checked = appConfig.sellerRegistrationEnabled,
                onChecked = { onSaveConfig(appConfig.copy(sellerRegistrationEnabled = it)) }
            )
            ModuleToggleRow(
                label = "International Delivery Scope Option",
                checked = appConfig.internationalRadiusEnabled,
                onChecked = { onSaveConfig(appConfig.copy(internationalRadiusEnabled = it)) }
            )
        }
    }
}

@Composable
private fun ModuleToggleRow(label: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChecked)
    }
}

fun LazyListScope.adminSellersUsersAndOrdersItems(
    applications: List<SellerApplication>,
    stores: List<SellerStore>,
    deliveryPartners: List<com.example.data.DeliveryPartner>,
    parcelHubs: List<com.example.data.ParcelHub>,
    users: List<UserProfile>,
    orders: List<MarketplaceOrder>,
    disputes: List<TrustDispute>,
    onReviewApp: (String, Boolean, Boolean, String) -> Unit,
    onUpdateStore: (String, String, Boolean) -> Unit,
    onUpdatePartner: (String, String) -> Unit,
    onUpdateHub: (String, String) -> Unit,
    onResolveDispute: (String, String, String) -> Unit
) {
    // Express Delivery Partner Approvals
    item {
        Text("Express Delivery Partner Approvals (${deliveryPartners.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
    if (deliveryPartners.isEmpty()) {
        item { Text("No delivery partners registered yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    } else {
        items(deliveryPartners, key = { "adm_dp_${it.id}" }) { partner ->
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${partner.name} (${partner.vehicleType})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("${partner.city} • ${partner.phone} • ${partner.approvalStatus.uppercase(Locale.ROOT)} • Wallet ${formatInr(partner.walletBalance)}", style = MaterialTheme.typography.labelSmall)
                    }
                    if (partner.approvalStatus != "approved") {
                        Button(onClick = { onUpdatePartner(partner.id, "approved") }) { Text("Approve") }
                    } else {
                        OutlinedButton(onClick = { onUpdatePartner(partner.id, "suspended") }) { Text("Suspend") }
                    }
                }
            }
        }
    }

    // Local Parcel Hub Office Approvals
    item {
        Text("Local Parcel Hub Approvals (${parcelHubs.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
    if (parcelHubs.isEmpty()) {
        item { Text("No parcel hub applications yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    } else {
        items(parcelHubs, key = { "adm_hub_${it.id}" }) { hub ->
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(hub.hubName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("${hub.operatorName} • ${hub.city} (${hub.pinCode}) • ${hub.approvalStatus.uppercase(Locale.ROOT)}", style = MaterialTheme.typography.labelSmall)
                    }
                    if (hub.approvalStatus != "approved") {
                        Button(onClick = { onUpdateHub(hub.id, "approved") }) { Text("Approve") }
                    } else {
                        OutlinedButton(onClick = { onUpdateHub(hub.id, "suspended") }) { Text("Suspend") }
                    }
                }
            }
        }
    }

    item {
        Text("Seller KYC & Approval Queue (${applications.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
    if (applications.isEmpty()) {
        item { Text("No seller applications pending.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    } else {
        items(applications, key = { it.id }) { app ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(app.storeName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        SmallPillBadge(
                            app.status.uppercase(Locale.ROOT),
                            if (app.status == "approved") VerifiedGreenContainer else WarningAmberContainer,
                            if (app.status == "approved") VerifiedGreen else WarningAmber
                        )
                    }
                    Text("${app.sellerName} • ${formatSellerTypeLabel(app.sellerType)} • ${app.city}", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "KYC: ${app.identityDocNumber} • FSSAI: ${app.fssaiLicenseNumber ?: "N/A"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (app.status != "approved") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    val hasFssai = !app.fssaiLicenseNumber.isNullOrBlank() && app.hygieneDeclared
                                    onReviewApp(app.applicantId, true, hasFssai, "Approved by Super Admin")
                                }
                            ) { Text("Approve Store") }
                            OutlinedButton(
                                onClick = { onReviewApp(app.applicantId, false, false, "Additional KYC required") }
                            ) { Text("Reject") }
                        }
                    }
                }
            }
        }
    }

    item {
        Text("Store Moderation (${stores.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
    items(stores, key = { "adm_st_${it.id}" }) { store ->
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(store.storeName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("${store.city} • ${store.status} • FSSAI: ${if (store.fssaiVerified) "Yes" else "No"}", style = MaterialTheme.typography.labelSmall)
                }
                if (store.status != "approved") {
                    Button(onClick = { onUpdateStore(store.id, "approved", store.fssaiVerified) }) { Text("Approve") }
                } else {
                    OutlinedButton(onClick = { onUpdateStore(store.id, "suspended", store.fssaiVerified) }) { Text("Suspend") }
                }
            }
        }
    }

    item {
        Text("Registered Users (${users.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
    items(users.take(15), key = { "usr_${it.id}" }) { user ->
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(user.displayName.ifBlank { "Shopper" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("${user.email ?: "Private"} • ${user.city} (${user.pinCode})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                SmallPillBadge(user.currency, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    item {
        Text("Order Monitoring (${orders.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
    items(orders.take(10), key = { "adm_ord_${it.id}" }) { ord ->
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("${ord.storeName} • ${ord.buyerName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("${ord.status.uppercase(Locale.ROOT)} • ${formatInr(ord.totalAmount)} (Comm ${formatInr(ord.commissionAmount)})", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }

    if (disputes.isNotEmpty()) {
        item {
            Text("Trust & Safety Disputes (${disputes.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        items(disputes, key = { "adm_disp_${it.id}" }) { disp ->
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(disp.disputeType.replace('_', ' ').uppercase(Locale.ROOT), style = MaterialTheme.typography.labelLarge)
                        SmallPillBadge(disp.status.uppercase(Locale.ROOT), WarningAmberContainer, WarningAmber)
                    }
                    Text("${disp.reporterName}: ${disp.description}", style = MaterialTheme.typography.bodySmall)
                    if (disp.status != "resolved") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onResolveDispute(disp.id, "resolved", "Resolved with buyer protection.") }) { Text("Resolve") }
                            OutlinedButton(onClick = { onResolveDispute(disp.id, "dismissed", "Reviewed; no violation found.") }) { Text("Dismiss") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HomeBannerEditorDialog(
    initial: HomeBanner?,
    defaultOrder: Long,
    categories: List<MarketplaceCategory>,
    onDismiss: () -> Unit,
    onSave: (String?, String, String, String, String, String, String, String?, String?, Long, Boolean) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var subtitle by remember { mutableStateOf(initial?.subtitle ?: "") }
    var badge by remember { mutableStateOf(initial?.badgeText ?: "FLASH DEAL") }
    var cta by remember { mutableStateOf(initial?.ctaText ?: "Shop Now") }
    var imageKey by remember { mutableStateOf(initial?.imageKey ?: "electronics") }
    var accentHex by remember { mutableStateOf(initial?.accentHex ?: "#FF6B35") }
    var targetCat by remember { mutableStateOf(initial?.targetCategorySlug ?: "") }
    var targetProd by remember { mutableStateOf(initial?.targetProductId ?: "") }
    var active by remember { mutableStateOf(initial?.active ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Create Carousel Banner" else "Edit Banner Slide") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Headline Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = subtitle, onValueChange = { subtitle = it }, label = { Text("Offer Subtitle") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = badge, onValueChange = { badge = it }, label = { Text("Badge") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = cta, onValueChange = { cta = it }, label = { Text("CTA Text") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Text("Banner Artwork Theme", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("electronics", "bazaar", "grocery", "dairy")) { key ->
                        FilterChip(selected = imageKey == key, onClick = { imageKey = key }, label = { Text(key.replaceFirstChar { it.uppercase() }) })
                    }
                }
                Text("Accent Badge Color", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("#FF6B35" to "Saffron", "#10B981" to "Emerald", "#FBBF24" to "Amber", "#22D3EE" to "Cyan", "#8B5CF6" to "Violet")) { (hex, label) ->
                        FilterChip(selected = accentHex == hex, onClick = { accentHex = hex }, label = { Text(label) })
                    }
                }
                Text("Link to Category (Optional)", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(selected = targetCat.isBlank(), onClick = { targetCat = "" }, label = { Text("None") })
                    }
                    items(categories) { cat ->
                        FilterChip(selected = targetCat == cat.slug, onClick = { targetCat = cat.slug }, label = { Text(cat.name) })
                    }
                }
                OutlinedTextField(
                    value = targetProd,
                    onValueChange = { targetProd = it },
                    label = { Text("Link Product ID (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = active, onCheckedChange = { active = it })
                    Text("Live on Home Screen Carousel")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.trim().length >= 2 && subtitle.trim().length >= 2) {
                        onSave(
                            initial?.id,
                            title,
                            subtitle,
                            badge,
                            cta,
                            imageKey,
                            accentHex,
                            targetCat.takeIf { it.isNotBlank() },
                            targetProd.takeIf { it.isNotBlank() },
                            initial?.sortOrder ?: defaultOrder,
                            active
                        )
                    }
                }
            ) { Text("Save Banner") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun CategoryEditorDialog(
    initial: MarketplaceCategory?,
    onDismiss: () -> Unit,
    onSave: (String, String, List<String>, String, Double, Double, Boolean, String, Boolean) -> Unit
) {
    var slug by remember { mutableStateOf(initial?.slug ?: "") }
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var subsCsv by remember { mutableStateOf(initial?.subcategories?.joinToString(", ") ?: "") }
    var commType by remember { mutableStateOf(initial?.commissionType ?: "percentage") }
    var commValue by remember { mutableStateOf((initial?.commissionValue ?: 5.0).toString()) }
    var gst by remember { mutableStateOf((initial?.gstPercent ?: 12.0).toString()) }
    var fssai by remember { mutableStateOf(initial?.requiresFssai ?: false) }
    var rules by remember { mutableStateOf(initial?.sellingRules ?: "Follow Indian e-commerce compliance rules.") }
    var active by remember { mutableStateOf(initial?.active ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Create Custom Category" else "Edit ${initial.name}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        if (initial == null) {
                            slug = it.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "_").trim('_')
                        }
                    },
                    label = { Text("Category Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = slug,
                    onValueChange = { if (initial == null) slug = it },
                    enabled = initial == null,
                    label = { Text("Slug ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = subsCsv,
                    onValueChange = { subsCsv = it },
                    label = { Text("Subcategories (comma separated)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = commType == "percentage", onClick = { commType = "percentage" }, label = { Text("% Commission") })
                    FilterChip(selected = commType == "fixed", onClick = { commType = "fixed" }, label = { Text("Fixed ₹") })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = commValue,
                        onValueChange = { commValue = it },
                        label = { Text(if (commType == "fixed") "Fee (₹)" else "Rate (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = gst,
                        onValueChange = { gst = it },
                        label = { Text("GST %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = rules,
                    onValueChange = { rules = it },
                    label = { Text("Selling Rules & Restrictions") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = fssai, onCheckedChange = { fssai = it })
                    Text("Requires FSSAI License")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = active, onCheckedChange = { active = it })
                    Text("Category Active")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val subs = subsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
                    if (slug.isNotBlank() && name.isNotBlank()) {
                        onSave(
                            slug,
                            name,
                            subs.ifEmpty { listOf("General") },
                            commType,
                            commValue.toDoubleOrNull() ?: 5.0,
                            gst.toDoubleOrNull() ?: 5.0,
                            fssai,
                            rules,
                            active
                        )
                    }
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
