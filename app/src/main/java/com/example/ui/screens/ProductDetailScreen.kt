package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.Product
import com.example.data.SellerStore
import com.example.data.UiState
import com.example.data.calculateDiscountPercent
import com.example.data.deliveryEligibilityReason
import com.example.data.formatDeliveryScopeLabel
import com.example.data.formatInr
import com.example.ui.components.ResellMarginDialog
import com.example.ui.components.SmallPillBadge
import com.example.ui.components.drawableForImageKey
import com.example.ui.components.launchWhatsAppResellShare
import com.example.ui.theme.VerifiedGreen
import com.example.ui.theme.VerifiedGreenContainer
import com.example.ui.theme.WhatsAppGreen
import com.example.viewmodel.MarketplaceViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProductDetailScreen(
    product: Product,
    viewModel: MarketplaceViewModel,
    onBack: () -> Unit,
    onOpenStore: (SellerStore) -> Unit,
    onOpenDairySubscribe: (Product) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val storesUi by viewModel.approvedStoresState.collectAsStateWithLifecycle()
    val profileUi by viewModel.userProfileState.collectAsStateWithLifecycle()
    val appConfig by viewModel.appConfigState.collectAsStateWithLifecycle()

    val profile = (profileUi as? UiState.Success)?.data
    val currency = profile?.currency ?: "INR"
    val store = ((storesUi as? UiState.Success)?.data ?: emptyList()).firstOrNull { it.id == product.storeId }
    var quantity by remember { mutableLongStateOf(1L) }
    var showResellDialog by remember { mutableStateOf(false) }

    val discountPct = calculateDiscountPercent(product.price, product.mrp)
    val ineligibilityReason = remember(profile, product) { deliveryEligibilityReason(profile, product) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(product.subcategory, maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("product_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Image(
                painter = painterResource(id = drawableForImageKey(product.imageKey)),
                contentDescription = product.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(22.dp)),
                contentScale = ContentScale.Crop
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SmallPillBadge(product.brand, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                SmallPillBadge(product.condition.replaceFirstChar { it.uppercase() }, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                SmallPillBadge(
                    formatDeliveryScopeLabel(product.deliveryScope),
                    MaterialTheme.colorScheme.secondaryContainer,
                    MaterialTheme.colorScheme.onSecondaryContainer
                )
                if (product.organicVerified) {
                    SmallPillBadge("Verified Organic", VerifiedGreenContainer, VerifiedGreen)
                }
                if (discountPct > 0) {
                    SmallPillBadge("$discountPct% OFF", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                }
            }

            Text(
                text = product.title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = formatInr(product.price, currency),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "/ ${product.unitQuantity}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (product.mrp > product.price) {
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = formatInr(product.mrp, currency),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textDecoration = TextDecoration.LineThrough
                        )
                    }
                }
                Text(
                    text = "Transparent ZENVIOCO price (includes ${product.platformCommissionPercent}% platform fee • ₹0 listing fee for seller)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (ineligibilityReason != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = ineligibilityReason,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Text(
                text = if (product.stockQuantity > 0) "In Stock: ${product.stockQuantity} units available" else "Currently Out of Stock",
                style = MaterialTheme.typography.labelLarge,
                color = if (product.stockQuantity > 0) VerifiedGreen else MaterialTheme.colorScheme.error
            )

            Text(
                text = product.description,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Food Safety / Harvest / Packaging Compliance Card
            if (!product.fssaiInfo.isNullOrBlank() || !product.harvestOrPackInfo.isNullOrBlank()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Quality, Freshness & Compliance", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        if (!product.fssaiInfo.isNullOrBlank()) {
                            Text(product.fssaiInfo, style = MaterialTheme.typography.bodySmall)
                        }
                        if (!product.harvestOrPackInfo.isNullOrBlank()) {
                            Text("Origin / Pack: ${product.harvestOrPackInfo}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (product.deliverySlots.isNotEmpty()) {
                            Text("Delivery Slots: ${product.deliverySlots.joinToString(" • ")}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            // Seller Store Link Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Sold by ${product.storeName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (store != null) "${store.publicLocality}, ${store.city} • ${formatDeliveryScopeLabel(store.deliveryScope)}" else product.city,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (store != null) {
                        OutlinedButton(onClick = { onOpenStore(store) }) {
                            Icon(Icons.Filled.Storefront, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Visit Store")
                        }
                    }
                }
            }

            // Quantity & Add to Cart CTAs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { if (quantity > 1) quantity-- },
                    shape = RoundedCornerShape(12.dp)
                ) { Text("-") }
                Text("$quantity", style = MaterialTheme.typography.titleMedium)
                OutlinedButton(
                    onClick = { if (quantity < product.stockQuantity.coerceAtMost(20L)) quantity++ },
                    shape = RoundedCornerShape(12.dp)
                ) { Text("+") }
                Button(
                    onClick = { viewModel.addToCart(product, quantity) },
                    enabled = product.stockQuantity > 0 && ineligibilityReason == null,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("product_detail_add_cart"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.AddShoppingCart, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Add • ${formatInr(product.price * quantity, currency)}")
                }
            }

            // 1-Click WhatsApp Resell & Earn CTA
            if (appConfig.whatsappResellEnabled) {
                Button(
                    onClick = { showResellDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen, contentColor = Color.White),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("product_detail_resell_whatsapp"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Share & Earn on WhatsApp (Add Your Margin)", fontWeight = FontWeight.Bold)
                }
            }

            if (product.subscribableDairy) {
                OutlinedButton(
                    onClick = { onOpenDairySubscribe(product) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("product_detail_subscribe_dairy"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.CalendarMonth, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Set Up Daily Milk Subscription")
                }
            }
        }
    }

    if (showResellDialog) {
        ResellMarginDialog(
            product = product,
            currency = currency,
            onDismiss = { showResellDialog = false },
            onConfirmShare = { margin ->
                showResellDialog = false
                viewModel.createResellLink(product, margin) { link ->
                    launchWhatsAppResellShare(context, product, link, currency)
                }
            }
        )
    }
}
