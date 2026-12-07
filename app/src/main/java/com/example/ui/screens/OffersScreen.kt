package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.Product
import com.example.data.UiState
import com.example.data.calculateDiscountPercent
import com.example.ui.components.CommercialProductCard
import com.example.ui.components.ResellMarginDialog
import com.example.ui.components.launchWhatsAppResellShare
import com.example.viewmodel.MarketplaceViewModel

@Composable
fun OffersScreen(
    viewModel: MarketplaceViewModel,
    onOpenProduct: (Product) -> Unit
) {
    val context = LocalContext.current
    val productsUi by viewModel.approvedProductsState.collectAsStateWithLifecycle()
    val profileUi by viewModel.userProfileState.collectAsStateWithLifecycle()
    val appConfig by viewModel.appConfigState.collectAsStateWithLifecycle()

    val allProducts = (productsUi as? UiState.Success)?.data ?: emptyList()
    val profile = (profileUi as? UiState.Success)?.data
    val currency = profile?.currency ?: "INR"
    val wishlistIds = profile?.wishlistProductIds ?: emptyList()

    var selectedBucket by remember { mutableIntStateOf(0) } // 0 = All Deals, 1 = Under ₹99, 2 = Under ₹199, 3 = Under ₹299, 4 = Top % Off
    var resellTarget by remember { mutableStateOf<Product?>(null) }

    val bucketOptions = listOf("All Deals", "Under ₹99", "Under ₹199", "Under ₹299", "Biggest % Off")

    val deals = remember(allProducts, selectedBucket, profile) {
        val eligible = allProducts.filter { viewModel.productMatchesUserScope(profile, it) }
        when (selectedBucket) {
            1 -> eligible.filter { it.price <= 99.0 }.sortedBy { it.price }
            2 -> eligible.filter { it.price <= 199.0 }.sortedBy { it.price }
            3 -> eligible.filter { it.price <= 299.0 }.sortedBy { it.price }
            4 -> eligible.sortedByDescending { calculateDiscountPercent(it.price, it.mrp) }
            else -> eligible.sortedByDescending { calculateDiscountPercent(it.price, it.mrp) }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("offers_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "ZENVIOCO Flash Deals & Resell Zone",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Text(
                        text = "Transparent ${appConfig.defaultCommissionPercent}% pricing, real MRP discounts & 1-tap WhatsApp Resell margins!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(bucketOptions.indices.toList()) { idx ->
                    FilterChip(
                        selected = selectedBucket == idx,
                        onClick = { selectedBucket = idx },
                        label = { Text(bucketOptions[idx]) },
                        modifier = Modifier.testTag("offer_filter_$idx")
                    )
                }
            }
        }

        if (deals.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Text(
                        text = "No active deals in this price tier yet. Try 'All Deals' to browse all verified discounts.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(deals.chunked(2)) { pair ->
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
