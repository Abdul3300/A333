package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.Product
import com.example.data.UiState
import com.example.data.ZenviocoConstants
import com.example.ui.components.CommercialProductCard
import com.example.ui.components.ResellMarginDialog
import com.example.ui.components.launchWhatsAppResellShare
import com.example.viewmodel.MarketplaceViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoriesScreen(
    viewModel: MarketplaceViewModel,
    onOpenProduct: (Product) -> Unit,
    onOpenDairySubscriptions: () -> Unit
) {
    val context = LocalContext.current
    val categoriesUi by viewModel.categoriesState.collectAsStateWithLifecycle()
    val productsUi by viewModel.approvedProductsState.collectAsStateWithLifecycle()
    val profileUi by viewModel.userProfileState.collectAsStateWithLifecycle()
    val appConfig by viewModel.appConfigState.collectAsStateWithLifecycle()

    val categories = (categoriesUi as? UiState.Success)?.data ?: ZenviocoConstants.DEFAULT_CATEGORIES
    val allProducts = (productsUi as? UiState.Success)?.data ?: emptyList()
    val profile = (profileUi as? UiState.Success)?.data
    val currency = profile?.currency ?: "INR"
    val wishlistIds = profile?.wishlistProductIds ?: emptyList()

    var activeSlug by remember { mutableStateOf<String?>(null) }
    var activeSub by remember { mutableStateOf<String?>(null) }
    var resellTarget by remember { mutableStateOf<Product?>(null) }

    val matchingProducts = remember(allProducts, activeSlug, activeSub, profile) {
        allProducts.filter { p ->
            viewModel.productMatchesUserScope(profile, p) &&
                (activeSlug == null || p.categoryId == activeSlug) &&
                (activeSub == null || p.subcategory.equals(activeSub, ignoreCase = true))
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("categories_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "All Categories",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "Hyperlocal kirana, 6 AM dairy, mobile repair, fashion & nationwide stores",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Quick-access Daily Milk & Subscriptions banner
        if (appConfig.dairySubscriptionsEnabled) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenDairySubscriptions)
                        .testTag("cat_open_dairy_card"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Filled.WaterDrop,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(30.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    "Daily Milk & Dairy Subscriptions",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    "Morning/Evening chilled doorstep plans — pause or skip anytime",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                        Button(onClick = onOpenDairySubscriptions, shape = RoundedCornerShape(10.dp)) {
                            Text("Open")
                        }
                    }
                }
            }
        }

        // Category directory grid
        items(categories, key = { it.slug }) { cat ->
            val selected = activeSlug == cat.slug
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        activeSlug = if (selected) null else cat.slug
                        activeSub = null
                    }
                    .testTag("category_dir_${cat.slug}"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(
                    1.dp,
                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (cat.slug == "mobile_products") Icons.Filled.Build else categoryIcon(cat.slug),
                                    contentDescription = cat.name,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = cat.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${cat.subcategories.size} subcategories • ${if (cat.requiresFssai) "FSSAI Verified" else "Buyer Protected"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (selected) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            cat.subcategories.forEach { sub ->
                                FilterChip(
                                    selected = activeSub == sub,
                                    onClick = { activeSub = if (activeSub == sub) null else sub },
                                    label = { Text(sub) }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (activeSlug != null && matchingProducts.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Products (${matchingProducts.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            items(matchingProducts.chunked(2)) { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { prod ->
                        CommercialProductCard(
                            product = prod,
                            profile = profile,
                            currency = currency,
                            wishlisted = prod.id in wishlistIds,
                            showResellButton = appConfig.whatsappResellEnabled,
                            onOpen = { onOpenProduct(prod) },
                            onAddToCart = { viewModel.addToCart(prod) },
                            onToggleWishlist = { viewModel.toggleWishlistProduct(prod, prod.id in wishlistIds) },
                            onResellClick = { resellTarget = prod },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }

    resellTarget?.let { target ->
        ResellMarginDialog(
            product = target,
            currency = currency,
            onDismiss = { resellTarget = null },
            onConfirmShare = { margin ->
                resellTarget = null
                viewModel.createResellLink(target, margin) { link ->
                    launchWhatsAppResellShare(context, target, link, currency)
                }
            }
        )
    }
}
