package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.HomeBanner
import com.example.data.MarketplaceCategory
import com.example.data.UiState
import com.example.data.ZenviocoConstants
import com.example.data.formatInr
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
fun AdminConsoleScreen(
    viewModel: MarketplaceViewModel,
    onBack: () -> Unit
) {
    // Hard UI route guard — server-side Firestore rules enforce qudabdul0@gmail.com as well
    if (!viewModel.isAdminUser) {
        onBack()
        return
    }
    BackHandler(onBack = onBack)

    val categoriesUi by viewModel.categoriesState.collectAsStateWithLifecycle()
    val bannersUi by viewModel.adminAllBannersState.collectAsStateWithLifecycle()
    val appConfig by viewModel.appConfigState.collectAsStateWithLifecycle()
    val usersUi by viewModel.adminAllUsersState.collectAsStateWithLifecycle()
    val appsUi by viewModel.adminApplicationsState.collectAsStateWithLifecycle()
    val storesUi by viewModel.adminAllStoresState.collectAsStateWithLifecycle()
    val productsUi by viewModel.adminAllProductsState.collectAsStateWithLifecycle()
    val ordersUi by viewModel.adminAllOrdersState.collectAsStateWithLifecycle()
    val subsUi by viewModel.adminAllSubscriptionsState.collectAsStateWithLifecycle()
    val disputesUi by viewModel.adminAllDisputesState.collectAsStateWithLifecycle()
    val partnersUi by viewModel.adminAllDeliveryPartnersState.collectAsStateWithLifecycle()
    val hubsUi by viewModel.adminAllParcelHubsState.collectAsStateWithLifecycle()

    val categories = (categoriesUi as? UiState.Success)?.data ?: ZenviocoConstants.DEFAULT_CATEGORIES
    val banners = (bannersUi as? UiState.Success)?.data ?: emptyList()
    val users = (usersUi as? UiState.Success)?.data ?: emptyList()
    val applications = (appsUi as? UiState.Success)?.data ?: emptyList()
    val stores = (storesUi as? UiState.Success)?.data ?: emptyList()
    val products = (productsUi as? UiState.Success)?.data ?: emptyList()
    val orders = (ordersUi as? UiState.Success)?.data ?: emptyList()
    val subs = (subsUi as? UiState.Success)?.data ?: emptyList()
    val disputes = (disputesUi as? UiState.Success)?.data ?: emptyList()
    val deliveryPartners = (partnersUi as? UiState.Success)?.data ?: emptyList()
    val parcelHubs = (hubsUi as? UiState.Success)?.data ?: emptyList()

    var tabIndex by remember { mutableIntStateOf(0) }
    var editingBanner by remember { mutableStateOf<HomeBanner?>(null) }
    var showNewBannerDialog by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<MarketplaceCategory?>(null) }
    var showNewCategoryDialog by remember { mutableStateOf(false) }

    val tabs = listOf(
        "Overview",
        "Banners (${banners.size})",
        "Trending (${products.size})",
        "Rates & Modules",
        "Approvals & Users"
    )

    val totalGmv = orders.filter { it.status != "cancelled" }.sumOf { it.totalAmount }
    val totalCommission = orders.filter { it.status != "cancelled" }.sumOf { it.commissionAmount }
    val salesByCategory = remember(orders) {
        orders.filter { it.status != "cancelled" }
            .groupBy { it.categoryId }
            .mapValues { (_, list) -> list.sumOf { it.totalAmount } }
            .entries.sortedByDescending { it.value }
    }
    val storesByCity = remember(stores) {
        stores.groupBy { it.city }.mapValues { it.value.size }.entries.sortedByDescending { it.value }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("ZENVIOCO Super Admin", fontWeight = FontWeight.Bold)
                        Text(
                            text = "Verified: ${viewModel.currentUserEmail ?: ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("admin_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            ScrollableTabRow(selectedTabIndex = tabIndex, edgePadding = 12.dp) {
                tabs.forEachIndexed { idx, label ->
                    Tab(
                        selected = tabIndex == idx,
                        onClick = { tabIndex = idx },
                        text = { Text(label) },
                        modifier = Modifier.testTag("admin_tab_$idx")
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (tabIndex) {
                    // TAB 0: OVERVIEW & REVENUE ANALYTICS
                    0 -> {
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Quick Marketplace Bootstrap", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        "Publish 9 categories, 6 verified stores, 16 products (including Under ₹99/₹199/₹299 & Trending deals), 4 carousel banners, and default feature flags to Firestore.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Button(
                                        onClick = viewModel::adminSeedStarterCatalog,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("admin_seed_catalog_button")
                                    ) {
                                        Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Publish / Sync Starter Catalog & Banners")
                                    }
                                }
                            }
                        }

                        item {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                MetricStatCard("Gross GMV", formatInr(totalGmv), "${orders.size} total orders", Modifier.weight(1f))
                                MetricStatCard("Commission Rev", formatInr(totalCommission), "Platform earnings", Modifier.weight(1f))
                            }
                        }
                        item {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                MetricStatCard("Users", "${users.size}", "Registered shoppers", Modifier.weight(1f))
                                MetricStatCard("Stores", "${stores.count { it.status == "approved" }}/${stores.size}", "${applications.count { it.status == "pending" }} pending KYC", Modifier.weight(1f))
                            }
                        }
                        item {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                MetricStatCard("Live Products", "${products.count { it.approvalStatus == "approved" }}", "${products.count { it.trending }} trending", Modifier.weight(1f))
                                MetricStatCard("Dairy Subs", "${subs.count { it.status == "active" }}", "${disputes.count { it.status == "open" }} open disputes", Modifier.weight(1f))
                            }
                        }
                        item {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                MetricStatCard("Express Riders", "${deliveryPartners.count { it.approvalStatus == "approved" }}/${deliveryPartners.size}", "${deliveryPartners.count { it.online }} online now", Modifier.weight(1f))
                                MetricStatCard("Parcel Hubs", "${parcelHubs.count { it.approvalStatus == "approved" }}/${parcelHubs.size}", "₹${appConfig.hubPerParcelFee.toInt()}/parcel", Modifier.weight(1f))
                            }
                        }

                        if (salesByCategory.isNotEmpty()) {
                            item {
                                Text("Revenue by Category", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            items(salesByCategory, key = { it.key }) { entry ->
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(entry.key.replace('_', ' ').uppercase(Locale.ROOT), style = MaterialTheme.typography.labelLarge)
                                        Text(formatInr(entry.value), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        if (storesByCity.isNotEmpty()) {
                            item {
                                Text("Seller Coverage by City", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            items(storesByCity, key = { it.key }) { entry ->
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(entry.key, style = MaterialTheme.typography.titleSmall)
                                        Text("${entry.value} store${if (entry.value == 1) "" else "s"}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                                    }
                                }
                            }
                        }
                    }

                    // TAB 1: HOME SLIDER / AD BANNER MANAGER
                    1 -> {
                        item {
                            Button(
                                onClick = { showNewBannerDialog = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_add_banner_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add New Home Carousel Banner Slide")
                            }
                        }
                        if (banners.isEmpty()) {
                            item {
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("No custom banners in Firestore yet", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "Home Screen is showing built-in slides. Add your first live banner above or tap Sync Starter Catalog in Overview.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        } else {
                            itemsIndexed(banners, key = { _, b -> b.id }) { idx, banner ->
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                SmallPillBadge(
                                                    "#${idx + 1} • ${banner.badgeText}",
                                                    MaterialTheme.colorScheme.secondaryContainer,
                                                    MaterialTheme.colorScheme.onSecondaryContainer
                                                )
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(banner.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                                Text(banner.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            Switch(
                                                checked = banner.active,
                                                onCheckedChange = { isActive ->
                                                    viewModel.adminSaveHomeBanner(
                                                        bannerId = banner.id,
                                                        title = banner.title,
                                                        subtitle = banner.subtitle,
                                                        badgeText = banner.badgeText,
                                                        ctaText = banner.ctaText,
                                                        imageKey = banner.imageKey,
                                                        accentHex = banner.accentHex,
                                                        targetCategorySlug = banner.targetCategorySlug,
                                                        targetProductId = banner.targetProductId,
                                                        sortOrder = banner.sortOrder,
                                                        active = isActive
                                                    )
                                                }
                                            )
                                        }
                                        Text(
                                            text = "Art: ${banner.imageKey} • Link: ${banner.targetCategorySlug ?: banner.targetProductId ?: "None"} • CTA: ${banner.ctaText}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            if (idx > 0) {
                                                OutlinedButton(
                                                    onClick = {
                                                        viewModel.adminSaveHomeBanner(
                                                            banner.id, banner.title, banner.subtitle, banner.badgeText,
                                                            banner.ctaText, banner.imageKey, banner.accentHex,
                                                            banner.targetCategorySlug, banner.targetProductId,
                                                            (idx - 1).toLong(), banner.active
                                                        )
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 10.dp)
                                                ) {
                                                    Icon(Icons.Filled.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(16.dp))
                                                }
                                            }
                                            if (idx < banners.lastIndex) {
                                                OutlinedButton(
                                                    onClick = {
                                                        viewModel.adminSaveHomeBanner(
                                                            banner.id, banner.title, banner.subtitle, banner.badgeText,
                                                            banner.ctaText, banner.imageKey, banner.accentHex,
                                                            banner.targetCategorySlug, banner.targetProductId,
                                                            (idx + 1).toLong(), banner.active
                                                        )
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 10.dp)
                                                ) {
                                                    Icon(Icons.Filled.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(16.dp))
                                                }
                                            }
                                            OutlinedButton(onClick = { editingBanner = banner }) {
                                                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Edit")
                                            }
                                            OutlinedButton(onClick = { viewModel.adminDeleteHomeBanner(banner.id) }) {
                                                Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // TAB 2: TRENDING & FEATURED PRODUCTS CONTROL + MODERATION
                    2 -> {
                        item {
                            Text("Pin Products to Home Shelves", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "Toggle Trending, Featured, or Best Seller on any product to immediately control what shoppers see on Home.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        items(products, key = { it.id }) { prod ->
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(prod.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(
                                                "${prod.storeName} • ${formatInr(prod.price)} • ${prod.categoryId}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        SmallPillBadge(
                                            prod.approvalStatus.uppercase(Locale.ROOT),
                                            if (prod.approvalStatus == "approved") VerifiedGreenContainer else WarningAmberContainer,
                                            if (prod.approvalStatus == "approved") VerifiedGreen else WarningAmber
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChip(
                                            selected = prod.trending,
                                            onClick = {
                                                viewModel.adminUpdateProductHighlights(prod.id, !prod.trending, prod.featured, prod.bestSeller)
                                            },
                                            label = { Text("Trending") }
                                        )
                                        FilterChip(
                                            selected = prod.featured,
                                            onClick = {
                                                viewModel.adminUpdateProductHighlights(prod.id, prod.trending, !prod.featured, prod.bestSeller)
                                            },
                                            label = { Text("Featured") }
                                        )
                                        FilterChip(
                                            selected = prod.bestSeller,
                                            onClick = {
                                                viewModel.adminUpdateProductHighlights(prod.id, prod.trending, prod.featured, !prod.bestSeller)
                                            },
                                            label = { Text("Best Seller") }
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (prod.approvalStatus != "approved") {
                                            Button(onClick = { viewModel.adminModerateProduct(prod.id, "approved") }) {
                                                Text("Approve")
                                            }
                                        }
                                        if (prod.approvalStatus != "rejected") {
                                            OutlinedButton(onClick = { viewModel.adminModerateProduct(prod.id, "rejected") }) {
                                                Text("Hide / Reject")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // TAB 3: DYNAMIC FEATURE & MODULE MANAGER + CUSTOM CATEGORIES
                    3 -> {
                        adminModulesAndCategoriesItems(
                            appConfig = appConfig,
                            categories = categories,
                            onSaveConfig = viewModel::adminSaveAppConfig,
                            onAddCategory = { showNewCategoryDialog = true },
                            onEditCategory = { editingCategory = it }
                        )
                    }

                    // TAB 4: SELLERS, LOGISTICS, USERS, ORDERS & DISPUTES
                    4 -> {
                        adminSellersUsersAndOrdersItems(
                            applications = applications,
                            stores = stores,
                            deliveryPartners = deliveryPartners,
                            parcelHubs = parcelHubs,
                            users = users,
                            orders = orders,
                            disputes = disputes,
                            onReviewApp = viewModel::adminReviewSellerApplication,
                            onUpdateStore = viewModel::adminUpdateStoreStatus,
                            onUpdatePartner = viewModel::adminUpdateDeliveryPartnerStatus,
                            onUpdateHub = viewModel::adminUpdateParcelHubStatus,
                            onResolveDispute = viewModel::adminResolveDispute
                        )
                    }
                }
            }
        }
    }

    if (showNewBannerDialog || editingBanner != null) {
        HomeBannerEditorDialog(
            initial = editingBanner,
            defaultOrder = banners.size.toLong(),
            categories = categories,
            onDismiss = {
                showNewBannerDialog = false
                editingBanner = null
            },
            onSave = { id, title, subtitle, badge, cta, imgKey, accentHex, catSlug, prodId, order, active ->
                viewModel.adminSaveHomeBanner(id, title, subtitle, badge, cta, imgKey, accentHex, catSlug, prodId, order, active)
                showNewBannerDialog = false
                editingBanner = null
            }
        )
    }

    if (showNewCategoryDialog || editingCategory != null) {
        CategoryEditorDialog(
            initial = editingCategory,
            onDismiss = {
                showNewCategoryDialog = false
                editingCategory = null
            },
            onSave = { slug, name, subsList, commType, commVal, gst, fssai, rules, active ->
                viewModel.adminSaveCategory(slug, name, subsList, commType, commVal, gst, fssai, rules, active)
                showNewCategoryDialog = false
                editingCategory = null
            }
        )
    }
}
