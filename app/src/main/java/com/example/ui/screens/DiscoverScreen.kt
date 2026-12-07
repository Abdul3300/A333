package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.os.Build
import android.provider.MediaStore
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.ImageSearch
import androidx.compose.material.icons.filled.Kitchen
import androidx.compose.material.icons.filled.LocalGroceryStore
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ai.VisualSearchQuery
import com.example.data.HomeBanner
import com.example.data.Product
import com.example.data.SellerStore
import com.example.data.UiState
import com.example.data.ZenviocoConstants
import com.example.ui.components.CommercialProductCard
import com.example.ui.components.ResellMarginDialog
import com.example.ui.components.launchWhatsAppResellShare
import com.example.ui.components.productDrawableRes
import com.example.viewmodel.MarketplaceViewModel
import kotlinx.coroutines.delay

@Composable
fun DiscoverScreen(
    viewModel: MarketplaceViewModel,
    onOpenStore: (SellerStore) -> Unit,
    onOpenProduct: (Product) -> Unit,
    onOpenCategories: () -> Unit,
    onOpenDairy: () -> Unit,
    onOpenOffers: () -> Unit
) {
    val context = LocalContext.current
    val profileUi by viewModel.userProfileState.collectAsStateWithLifecycle()
    val categoriesUi by viewModel.categoriesState.collectAsStateWithLifecycle()
    val productsUi by viewModel.approvedProductsState.collectAsStateWithLifecycle()
    val bannersUi by viewModel.homeBannersState.collectAsStateWithLifecycle()
    val appConfig by viewModel.appConfigState.collectAsStateWithLifecycle()
    val visualSearchUi by viewModel.visualSearchState.collectAsStateWithLifecycle()

    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategorySlug.collectAsStateWithLifecycle()

    val profile = (profileUi as? UiState.Success)?.data
    val currency = profile?.currency ?: "INR"
    val wishlistIds = profile?.wishlistProductIds ?: emptyList()

    val allCategories = (categoriesUi as? UiState.Success)?.data ?: ZenviocoConstants.DEFAULT_CATEGORIES
    val allProducts = (productsUi as? UiState.Success)?.data ?: emptyList()
    val banners = (bannersUi as? UiState.Success)?.data ?: ZenviocoConstants.DEFAULT_HOME_BANNERS

    var showNotificationsDialog by remember { mutableStateOf(false) }
    var showWishlistOnly by remember { mutableStateOf(false) }
    var showVisualSourceSheet by remember { mutableStateOf(false) }
    var resellTarget by remember { mutableStateOf<Product?>(null) }

    // Voice Search Launcher (system speech recognizer)
    val voiceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                viewModel.setSearchQuery(spoken)
                viewModel.showMessage("Voice search: \"$spoken\"")
            }
        }
    }

    // AI Visual Image Search — Zero-Permission Android Photo Picker
    val galleryPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            try {
                val bmp: Bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val src = ImageDecoder.createSource(context.contentResolver, uri)
                    ImageDecoder.decodeBitmap(src) { decoder, _, _ ->
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    }
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
                viewModel.runVisualImageSearch(bmp)
            } catch (e: Exception) {
                viewModel.showMessage("Could not read selected photo: ${e.localizedMessage ?: "error"}")
            }
        }
    }

    // AI Visual Image Search — Quick Camera Capture
    val cameraPreviewLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            viewModel.runVisualImageSearch(bitmap)
        }
    }

    // Background location + deliveryScope filtering
    val eligibleProducts = remember(allProducts, profile) {
        allProducts.filter { viewModel.productMatchesUserScope(profile, it) }
    }

    // Visual Search keyword + category matcher
    val visualResult = (visualSearchUi as? UiState.Success)?.data
    val filteredProducts = remember(
        eligibleProducts, searchQuery, selectedCategory, showWishlistOnly, wishlistIds, visualResult
    ) {
        eligibleProducts.filter { p ->
            val wishOk = !showWishlistOnly || p.id in wishlistIds
            val catOk = selectedCategory == null || p.categoryId == selectedCategory
            val q = searchQuery.trim()
            val queryOk = when {
                visualResult != null -> {
                    val tokens = (visualResult.keywords + visualResult.detectedItem)
                        .map { it.lowercase() }
                        .filter { it.length >= 2 }
                    p.categoryId == visualResult.categorySlug ||
                        tokens.any { tk ->
                            p.title.lowercase().contains(tk) ||
                                p.brand.lowercase().contains(tk) ||
                                p.subcategory.lowercase().contains(tk) ||
                                p.description.lowercase().contains(tk)
                        }
                }
                q.isBlank() -> true
                else -> {
                    p.title.contains(q, true) ||
                        p.brand.contains(q, true) ||
                        p.subcategory.contains(q, true) ||
                        p.storeName.contains(q, true) ||
                        p.description.contains(q, true)
                }
            }
            wishOk && catOk && queryOk
        }
    }

    val isFilteringActive = searchQuery.isNotBlank() || selectedCategory != null || showWishlistOnly || visualResult != null

    val trendingProducts = remember(eligibleProducts) {
        eligibleProducts.filter { it.trending || it.featured }.ifEmpty { eligibleProducts.take(8) }
    }
    val under299Products = remember(eligibleProducts) {
        eligibleProducts.filter { it.price <= 299.0 }.sortedBy { it.price }
    }
    val bestSellers = remember(eligibleProducts) {
        eligibleProducts.filter { it.bestSeller || it.ratingAvg >= 4.7 }.ifEmpty { eligibleProducts.sortedByDescending { it.ratingAvg }.take(8) }
    }
    val recommended = remember(eligibleProducts) {
        eligibleProducts.sortedByDescending { it.ratingAvg }.take(10)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("discover_home_list"),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. ULTRA-CLEAN COMMERCIAL HEADER (NO location bar, NO distance pills!)
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(R.drawable.ic_zenvioco_mark_1796641911567),
                                contentDescription = stringResource(R.string.cd_app_logo),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "ZENVIOCO",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Black,
                                    color = MaterialTheme.colorScheme.primary,
                                    letterSpacing = 0.8.sp
                                )
                                Text(
                                    text = "Shop • Express • Resell",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { showWishlistOnly = !showWishlistOnly },
                                modifier = Modifier.testTag("home_wishlist_button")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (wishlistIds.isNotEmpty()) {
                                            Badge { Text(wishlistIds.size.toString()) }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (showWishlistOnly) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                        contentDescription = "Wishlist",
                                        tint = if (showWishlistOnly) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            IconButton(
                                onClick = { showNotificationsDialog = true },
                                modifier = Modifier.testTag("home_notifications_button")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (!appConfig.announcementText.isNullOrBlank()) {
                                            Badge(containerColor = MaterialTheme.colorScheme.tertiary)
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (!appConfig.announcementText.isNullOrBlank()) Icons.Filled.Notifications else Icons.Outlined.Notifications,
                                        contentDescription = "Notifications",
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    // 3-MODE SEARCH BAR: Text + Voice (Mic) + AI Visual Image Search (Camera/Gallery)
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = {
                            viewModel.clearVisualSearch()
                            viewModel.setSearchQuery(it)
                        },
                        placeholder = {
                            Text(
                                "Search mobiles, milk, kirana, fashion...",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Filled.Search,
                                contentDescription = stringResource(R.string.cd_search),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (searchQuery.isNotBlank() || visualSearchUi != null) {
                                    IconButton(
                                        onClick = {
                                            viewModel.setSearchQuery("")
                                            viewModel.clearVisualSearch()
                                        }
                                    ) {
                                        Icon(Icons.Filled.Close, contentDescription = "Clear search", modifier = Modifier.size(18.dp))
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak product name to search ZENVIOCO")
                                        }
                                        try {
                                            voiceLauncher.launch(intent)
                                        } catch (_: Exception) {
                                            viewModel.showMessage("Voice input is unavailable on this device.")
                                        }
                                    },
                                    modifier = Modifier.testTag("home_voice_search_button")
                                ) {
                                    Icon(
                                        Icons.Filled.Mic,
                                        contentDescription = stringResource(R.string.cd_voice_search),
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                }
                                if (appConfig.visualSearchEnabled) {
                                    IconButton(
                                        onClick = { showVisualSourceSheet = true },
                                        modifier = Modifier.testTag("home_visual_search_button")
                                    ) {
                                        Icon(
                                            Icons.Filled.CameraAlt,
                                            contentDescription = stringResource(R.string.cd_visual_search),
                                            tint = MaterialTheme.colorScheme.tertiary
                                        )
                                    }
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_search_input")
                    )
                }
            }
        }

        // 2. AI VISUAL SEARCH LIVE STATUS / RESULT CARD
        if (visualSearchUi != null) {
            item {
                VisualSearchBannerCard(
                    state = visualSearchUi!!,
                    matchCount = filteredProducts.size,
                    onClear = {
                        viewModel.clearVisualSearch()
                        viewModel.setSearchQuery("")
                    },
                    onRetryPick = { showVisualSourceSheet = true }
                )
            }
        }

        // 3. TOP HORIZONTAL CATEGORY STRIP
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(allCategories, key = { it.slug }) { cat ->
                    val selected = selectedCategory == cat.slug
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(72.dp)
                            .clickable {
                                viewModel.selectCategory(if (selected) null else cat.slug)
                            }
                            .testTag("home_cat_${cat.slug}")
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            shadowElevation = if (selected) 3.dp else 1.dp,
                            modifier = Modifier.size(54.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = categoryIcon(cat.slug),
                                    contentDescription = cat.name,
                                    tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(5.dp))
                        Text(
                            text = cat.name,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 4. INTERACTIVE AUTO-SLIDING HERO BANNER CAROUSEL
        if (!isFilteringActive && banners.isNotEmpty()) {
            item {
                HeroBannerCarousel(
                    banners = banners,
                    onBannerTap = { banner ->
                        if (banner.targetCategorySlug == "dairy") {
                            onOpenDairy()
                        } else if (!banner.targetCategorySlug.isNullOrBlank()) {
                            viewModel.selectCategory(banner.targetCategorySlug)
                        } else {
                            onOpenOffers()
                        }
                    }
                )
            }
        }

        // 5. 3 QUICK-ACCESS ECOSYSTEM CARDS ("Shopping Store", "Daily Milk & Kirana", "Mobile Repair & Used Phones")
        if (!isFilteringActive) {
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Explore ZENVIOCO Ecosystem",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        EcosystemQuickCard(
                            title = "Shopping Store",
                            subtitle = "Deals & National",
                            icon = Icons.Filled.Storefront,
                            accent = MaterialTheme.colorScheme.primary,
                            onClick = onOpenCategories,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("eco_shopping_store")
                        )
                        EcosystemQuickCard(
                            title = "Daily Milk & Kirana",
                            subtitle = "6 AM Route & ₹0 Pickup",
                            icon = Icons.Filled.WaterDrop,
                            accent = MaterialTheme.colorScheme.secondary,
                            onClick = onOpenDairy,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("eco_daily_milk")
                        )
                        EcosystemQuickCard(
                            title = "Mobile Repair & Used",
                            subtitle = "Certified Phones",
                            icon = Icons.Filled.Build,
                            accent = MaterialTheme.colorScheme.tertiary,
                            onClick = { viewModel.selectCategory("mobile_products") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("eco_mobile_repair")
                        )
                    }
                }
            }
        }

        // 6. ACTIVE FILTERED VIEW OR CURATED COMMERCIAL SHELVES (NEVER an empty-state registration box!)
        if (isFilteringActive) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when {
                            showWishlistOnly -> "Saved Wishlist (${filteredProducts.size})"
                            visualResult != null -> "Visual Matches (${filteredProducts.size})"
                            selectedCategory != null -> "${allCategories.firstOrNull { it.slug == selectedCategory }?.name ?: "Category"} (${filteredProducts.size})"
                            else -> "Results for \"$searchQuery\" (${filteredProducts.size})"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(
                        onClick = {
                            viewModel.selectCategory(null)
                            viewModel.setSearchQuery("")
                            viewModel.clearVisualSearch()
                            showWishlistOnly = false
                        }
                    ) {
                        Text("Reset")
                    }
                }
            }
            if (filteredProducts.isNotEmpty()) {
                val rows = filteredProducts.chunked(2)
                items(rows) { pair ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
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
        } else {
            // TRENDING DEALS SHELF
            if (trendingProducts.isNotEmpty()) {
                item {
                    ProductShelfSection(
                        title = "Trending Deals",
                        badgeText = "LIVE",
                        products = trendingProducts,
                        profile = profile,
                        currency = currency,
                        wishlistIds = wishlistIds,
                        showResellButton = appConfig.whatsappResellEnabled,
                        onSeeAll = onOpenOffers,
                        onOpenProduct = onOpenProduct,
                        onAddToCart = { viewModel.addToCart(it) },
                        onToggleWishlist = { p -> viewModel.toggleWishlistProduct(p, p.id in wishlistIds) },
                        onResellClick = { resellTarget = it }
                    )
                }
            }

            // UNDER ₹99 / ₹199 / ₹299 STORE
            if (appConfig.under299StoreEnabled && under299Products.isNotEmpty()) {
                item {
                    ProductShelfSection(
                        title = "Under ₹99 / ₹199 / ₹299 Store",
                        badgeText = "BUDGET STEALS",
                        products = under299Products,
                        profile = profile,
                        currency = currency,
                        wishlistIds = wishlistIds,
                        showResellButton = appConfig.whatsappResellEnabled,
                        onSeeAll = onOpenOffers,
                        onOpenProduct = onOpenProduct,
                        onAddToCart = { viewModel.addToCart(it) },
                        onToggleWishlist = { p -> viewModel.toggleWishlistProduct(p, p.id in wishlistIds) },
                        onResellClick = { resellTarget = it }
                    )
                }
            }

            // BEST SELLERS
            if (bestSellers.isNotEmpty()) {
                item {
                    ProductShelfSection(
                        title = "Best Sellers",
                        badgeText = "TOP RATED",
                        products = bestSellers,
                        profile = profile,
                        currency = currency,
                        wishlistIds = wishlistIds,
                        showResellButton = appConfig.whatsappResellEnabled,
                        onSeeAll = onOpenCategories,
                        onOpenProduct = onOpenProduct,
                        onAddToCart = { viewModel.addToCart(it) },
                        onToggleWishlist = { p -> viewModel.toggleWishlistProduct(p, p.id in wishlistIds) },
                        onResellClick = { resellTarget = it }
                    )
                }
            }

            // RECOMMENDED FOR YOU (2-Column Commercial Product Grid)
            if (recommended.isNotEmpty()) {
                item {
                    Text(
                        text = "Recommended For You",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
                items(recommended.chunked(2)) { pair ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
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
            } else {
                // Visual Department Showcase Tiles when catalog is fresh (ZERO empty-state text!)
                item {
                    DepartmentVisualTilesGrid(
                        onTapCategory = { slug ->
                            if (slug == "dairy") onOpenDairy() else viewModel.selectCategory(slug)
                        }
                    )
                }
            }
        }
    }

    // AI Visual Image Search Source Picker (Camera or Photo Picker)
    if (showVisualSourceSheet) {
        AlertDialog(
            onDismissRequest = { showVisualSourceSheet = false },
            icon = { Icon(Icons.Filled.ImageSearch, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("AI Visual Image Search", fontWeight = FontWeight.ExtraBold) },
            text = {
                Text(
                    "Scan any product with your camera or upload a photo from your gallery. ZENVIOCO AI identifies the item and finds matching products instantly.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showVisualSourceSheet = false
                        cameraPreviewLauncher.launch(null)
                    },
                    modifier = Modifier.testTag("visual_search_camera_btn")
                ) {
                    Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Camera")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        showVisualSourceSheet = false
                        galleryPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.testTag("visual_search_gallery_btn")
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Gallery")
                }
            }
        )
    }

    // Live Notifications Dialog
    if (showNotificationsDialog) {
        AlertDialog(
            onDismissRequest = { showNotificationsDialog = false },
            title = { Text("ZENVIOCO Live Alerts", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = appConfig.announcementText ?: "Flash deals and 30-min Express Delivery are live!",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "• Automated ${appConfig.defaultCommissionPercent}% transparent pricing • ₹0 seller listing fee",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showNotificationsDialog = false }) { Text("Got it") }
            }
        )
    }

    // WhatsApp Resell & Earn Margin Dialog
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

@Composable
private fun HeroBannerCarousel(
    banners: List<HomeBanner>,
    onBannerTap: (HomeBanner) -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { banners.size })
    LaunchedEffect(banners.size) {
        if (banners.size > 1) {
            while (true) {
                delay(4500L)
                val next = (pagerState.currentPage + 1) % banners.size
                pagerState.animateScrollToPage(next)
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 16.dp),
            pageSpacing = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
        ) { page ->
            val banner = banners[page]
            Card(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { onBannerTap(banner) }
                    .testTag("hero_banner_${banner.id}"),
                shape = RoundedCornerShape(20.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(productDrawableRes(banner.imageKey)),
                        contentDescription = banner.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color(0xFF0F172A).copy(alpha = 0.88f),
                                        Color(0xFF1E3A8A).copy(alpha = 0.55f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiary,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = banner.badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = banner.title,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 2
                            )
                            Text(
                                text = banner.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.9f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Surface(
                                color = Color.White,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = "${banner.ctaText} →",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Dot indicators
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(banners.size) { idx ->
                val active = pagerState.currentPage == idx
                Box(
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .height(6.dp)
                        .width(if (active) 20.dp else 6.dp)
                        .clip(CircleShape)
                        .background(
                            if (active) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline
                        )
                )
            }
        }
    }
}

@Composable
private fun EcosystemQuickCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                color = accent.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(20.dp))
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ProductShelfSection(
    title: String,
    badgeText: String,
    products: List<Product>,
    profile: com.example.data.UserProfile?,
    currency: String,
    wishlistIds: List<String>,
    showResellButton: Boolean,
    onSeeAll: () -> Unit,
    onOpenProduct: (Product) -> Unit,
    onAddToCart: (Product) -> Unit,
    onToggleWishlist: (Product) -> Unit,
    onResellClick: (Product) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            TextButton(onClick = onSeeAll) {
                Text("View All")
            }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(products.take(10), key = { it.id }) { prod ->
                CommercialProductCard(
                    product = prod,
                    profile = profile,
                    currency = currency,
                    wishlisted = prod.id in wishlistIds,
                    showResellButton = showResellButton,
                    onOpen = { onOpenProduct(prod) },
                    onAddToCart = { onAddToCart(prod) },
                    onToggleWishlist = { onToggleWishlist(prod) },
                    onResellClick = { onResellClick(prod) },
                    modifier = Modifier.width(172.dp)
                )
            }
        }
    }
}

@Composable
private fun VisualSearchBannerCard(
    state: UiState<VisualSearchQuery>,
    matchCount: Int,
    onClear: () -> Unit,
    onRetryPick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
    ) {
        when (state) {
            UiState.Loading -> {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                    Column {
                        Text(
                            "AI Visual Search scanning photo...",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Identifying product & matching ZENVIOCO catalog",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
            is UiState.Error -> {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Visual Search Error",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error
                        )
                        Text(state.message, style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(onClick = onRetryPick) { Text("Retry") }
                }
            }
            is UiState.Success -> {
                val res = state.data
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.Verified, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Text(
                                text = "AI Detected: ${res.detectedItem}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        TextButton(onClick = onClear) { Text("Clear") }
                    }
                    Text(
                        text = "${res.summary} • $matchCount matching items",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@Composable
private fun DepartmentVisualTilesGrid(onTapCategory: (String) -> Unit) {
    val tiles = listOf(
        Triple("Electronics & 5G Mobiles", "electronics", R.drawable.img_electronics_fashion_1796641915532),
        Triple("Fresh Grocery & Kirana", "grocery", R.drawable.img_grocery_farm_1796641915136),
        Triple("Daily 6 AM Milk & Dairy", "dairy", R.drawable.img_dairy_fresh_1796641913765),
        Triple("Fashion, Home & Resell", "fashion", R.drawable.img_hero_bazaar_1796641914481)
    )
    Column(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Shop By Department",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold
        )
        tiles.chunked(2).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                row.forEach { (label, slug, resId) ->
                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .height(118.dp)
                            .clickable { onTapCategory(slug) },
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            Image(
                                painter = painterResource(resId),
                                contentDescription = label,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                                        )
                                    )
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

fun categoryIcon(slug: String): ImageVector = when (slug) {
    "electronics" -> Icons.Filled.Devices
    "mobile_products" -> Icons.Filled.Smartphone
    "grocery" -> Icons.Filled.LocalGroceryStore
    "dairy" -> Icons.Filled.WaterDrop
    "fruits_vegetables" -> Icons.Filled.Eco
    "fashion" -> Icons.Filled.Checkroom
    "home_kitchen" -> Icons.Filled.Kitchen
    "beauty_personal_care" -> Icons.Filled.Spa
    else -> Icons.Filled.Storefront
}
