package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.Product
import com.example.data.SellerStore
import com.example.data.UiState
import com.example.data.ZenviocoConstants
import com.example.data.formatDeliveryModeLabel
import com.example.data.formatDeliveryScopeLabel
import com.example.data.formatInr
import com.example.data.formatSellerTypeLabel
import com.example.ui.components.ProductCard
import com.example.ui.components.SmallPillBadge
import com.example.ui.components.drawableForImageKey
import com.example.ui.components.formatDistance
import com.example.ui.theme.VerifiedGreen
import com.example.ui.theme.VerifiedGreenContainer
import com.example.viewmodel.MarketplaceViewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoreDetailScreen(
    store: SellerStore,
    viewModel: MarketplaceViewModel,
    onBack: () -> Unit,
    onOpenProduct: (Product) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val profileUi by viewModel.userProfileState.collectAsStateWithLifecycle()
    val productsUi by viewModel.approvedProductsState.collectAsStateWithLifecycle()
    val reviewsUi by viewModel.reviewsState.collectAsStateWithLifecycle()

    val profile = (profileUi as? UiState.Success)?.data
    val isFollowed = profile?.followedStoreIds?.contains(store.id) == true
    val storeProducts = remember(productsUi, store.id) {
        ((productsUi as? UiState.Success)?.data ?: emptyList()).filter { it.storeId == store.id }
    }
    val storeReviews = remember(reviewsUi, store.id) {
        ((reviewsUi as? UiState.Success)?.data ?: emptyList()).filter { it.storeId == store.id }
    }
    val distanceKm = viewModel.distanceToStore(profile, store)
    val storeUrl = "https://zenvioco.in/store/${store.storeSlug}"

    var showReviewDialog by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(store.storeName, maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("store_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            val shareText = "Shop at ${store.storeName} on Zenvioco!\n$storeUrl\n${store.publicLocality}, ${store.city}"
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                putExtra(Intent.EXTRA_TEXT, shareText)
                                type = "text/plain"
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share store via WhatsApp or Social"))
                        },
                        modifier = Modifier.testTag("share_store_button")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = stringResource(R.string.cd_share_store))
                    }
                    IconButton(
                        onClick = { showReportDialog = true },
                        modifier = Modifier.testTag("report_store_button")
                    ) {
                        Icon(Icons.Filled.Flag, contentDescription = "Report store or safety concern")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Banner & Identity
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(175.dp)
                ) {
                    Image(
                        painter = painterResource(id = drawableForImageKey(store.primaryCategory)),
                        contentDescription = store.storeName,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(listOf(Color(0x22000000), Color(0xCC042B22))))
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SmallPillBadge(formatSellerTypeLabel(store.sellerType), MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                            if (store.fssaiVerified) {
                                SmallPillBadge("FSSAI Verified", VerifiedGreenContainer, VerifiedGreen)
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = store.storeName,
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${store.publicLocality}, ${store.city} (${store.pinCode}) • ${distanceKm?.let { formatDistance(it) } ?: formatDeliveryScopeLabel(store.deliveryScope)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFD2EFE7)
                        )
                    }
                }
            }

            // Store URL, Follow & Metrics Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = storeUrl,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Star, contentDescription = null, tint = Color(0xFFE09F1F), modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "${String.format(Locale.US, "%.1f", store.ratingAvg)} (${store.ratingCount + storeReviews.size} reviews) • ${store.followerCount} followers",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Button(
                                onClick = { viewModel.toggleFollowStore(store, isFollowed) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("follow_store_button")
                            ) {
                                Icon(
                                    imageVector = if (isFollowed) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isFollowed) "Following" else "Follow")
                            }
                        }

                        Text(
                            text = store.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        // Delivery & Policy Details (Private address NEVER shown)
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Hours: ${store.openingHours}", style = MaterialTheme.typography.labelMedium)
                                Text(
                                    "Zone: ${formatDeliveryScopeLabel(store.deliveryScope)} • Delivery ${if (store.deliveryCharge <= 0.0) "Free" else formatInr(store.deliveryCharge)} • Min Order ${formatInr(store.minOrderValue)}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text("ETA: ${store.estimatedDeliveryText}", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    "Modes: ${store.deliveryMethods.joinToString(", ") { formatDeliveryModeLabel(it) }}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text("Policies: ${store.storePolicies}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Support: ${store.supportContactLabel} (Private residential address protected)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }

            // Store Catalog
            item {
                Text(
                    text = "Store Catalog (${storeProducts.size})",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            items(storeProducts, key = { it.id }) { product ->
                ProductCard(
                    product = product,
                    onClick = { onOpenProduct(product) },
                    onAddToCart = { viewModel.addToCart(product) },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // Reviews Section
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Customer Reviews (${storeReviews.size})", style = MaterialTheme.typography.titleLarge)
                    OutlinedButton(onClick = { showReviewDialog = true }, modifier = Modifier.testTag("write_review_button")) {
                        Text("Write Review")
                    }
                }
            }

            if (storeReviews.isEmpty()) {
                item {
                    Text(
                        text = "No reviews posted yet. Order from this store and share your feedback.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            } else {
                items(storeReviews, key = { it.id }) { rev ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(rev.authorName, style = MaterialTheme.typography.titleSmall)
                                Text("★ ${rev.rating}/5", style = MaterialTheme.typography.labelLarge, color = Color(0xFFB57B0A))
                            }
                            if (rev.verifiedPurchase) {
                                Text("Verified Purchase", style = MaterialTheme.typography.labelSmall, color = VerifiedGreen)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(rev.comment, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }

    if (showReviewDialog) {
        var rating by remember { mutableLongStateOf(5L) }
        var comment by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReviewDialog = false },
            title = { Text("Review ${store.storeName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (1L..5L).forEach { star ->
                            FilterChip(
                                selected = rating == star,
                                onClick = { rating = star },
                                label = { Text("${star}★") }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = comment,
                        onValueChange = { comment = it },
                        label = { Text("Your experience") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (comment.trim().length >= 2) {
                            viewModel.submitStoreReview(store.id, rating, comment)
                            showReviewDialog = false
                        }
                    }
                ) { Text("Submit") }
            },
            dismissButton = { TextButton(onClick = { showReviewDialog = false }) { Text("Cancel") } }
        )
    }

    if (showReportDialog) {
        var selectedType by remember { mutableStateOf("food_safety") }
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = { Text("Report Trust & Safety Issue") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ZenviocoConstants.DISPUTE_TYPES.take(4).forEach { (key, label) ->
                        FilterChip(
                            selected = selectedType == key,
                            onClick = { selectedType = key },
                            label = { Text(label) }
                        )
                    }
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Describe the concern (min 5 chars)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (reason.trim().length >= 5) {
                            viewModel.submitDispute(store.id, null, selectedType, reason)
                            showReportDialog = false
                        }
                    }
                ) { Text("Report") }
            },
            dismissButton = { TextButton(onClick = { showReportDialog = false }) { Text("Cancel") } }
        )
    }
}
