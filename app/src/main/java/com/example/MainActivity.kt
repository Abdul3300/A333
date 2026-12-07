package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.AuthScreen
import com.example.auth.authStateFlow
import com.example.auth.performSignOut
import com.example.data.LogisticsAndGrowthRepository
import com.example.data.MarketplaceRepository
import com.example.data.Product
import com.example.data.SellerStore
import com.example.data.UiState
import com.example.location.LiveLocationTracker
import com.example.ui.screens.AccountAndOrdersScreen
import com.example.ui.screens.AdminConsoleScreen
import com.example.ui.screens.CartCheckoutScreen
import com.example.ui.screens.CategoriesScreen
import com.example.ui.screens.DairyScreen
import com.example.ui.screens.DeliveryPartnerScreen
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.GuestMarketplaceScreen
import com.example.ui.screens.OffersScreen
import com.example.ui.screens.OrdersScreen
import com.example.ui.screens.ParcelHubScreen
import com.example.ui.screens.ProductDetailScreen
import com.example.ui.screens.SellerStudioScreen
import com.example.ui.screens.StoreDetailScreen
import com.example.ui.theme.ZenviocoTheme
import com.example.viewmodel.MarketplaceViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // CRITICAL: Configure Firebase App Check synchronously BEFORE any Firebase AI / Firestore calls
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            ZenviocoAppRoot()
        }
    }
}

private data class NavDestination(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

private sealed interface DetailOverlay {
    data class Store(val store: SellerStore) : DetailOverlay
    data class ProductDetail(val product: Product) : DetailOverlay
    data object Orders : DetailOverlay
    data object Dairy : DetailOverlay
    data object SellerStudio : DetailOverlay
    data object DeliveryPartner : DetailOverlay
    data object ParcelHub : DetailOverlay
    data object AdminConsole : DetailOverlay
}

@Composable
fun ZenviocoAppRoot() {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser
    var isGuestMode by remember { mutableStateOf(false) }

    LaunchedEffect(user?.uid) {
        if (user != null) {
            isGuestMode = false
        }
    }

    if (user == null) {
        ZenviocoTheme(darkTheme = false) {
            if (isGuestMode) {
                GuestMarketplaceScreen(
                    onRequireSignIn = { isGuestMode = false }
                )
            } else {
                AuthScreen(
                    onAuthSuccess = { isGuestMode = false },
                    onBrowseAsGuest = { isGuestMode = true }
                )
            }
        }
    } else {
        key(user.uid) {
            AuthenticatedZenviocoApp(
                currentUserId = user.uid,
                currentUserName = user.displayName ?: user.phoneNumber ?: "Zenvioco Shopper",
                currentUserEmail = user.email
            )
        }
    }
}

@Composable
private fun AuthenticatedZenviocoApp(
    currentUserId: String,
    currentUserName: String,
    currentUserEmail: String?
) {
    val viewModel: MarketplaceViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MarketplaceViewModel(
                    repository = MarketplaceRepository(db),
                    logisticsRepo = LogisticsAndGrowthRepository(db),
                    currentUserId = currentUserId,
                    currentUserName = currentUserName,
                    currentUserEmail = currentUserEmail
                )
            }
        }
    )

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val profileUi by viewModel.userProfileState.collectAsStateWithLifecycle()
    val profile = (profileUi as? UiState.Success)?.data
    val darkModeEnabled = profile?.darkModeEnabled ?: false

    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val cartUi by viewModel.cartItemsState.collectAsStateWithLifecycle()
    val cartCount = ((cartUi as? UiState.Success)?.data ?: emptyList()).sumOf { it.quantity }.toInt()

    var selectedTab by remember { mutableIntStateOf(0) }
    var activeOverlay by remember { mutableStateOf<DetailOverlay?>(null) }
    var pendingDairyProduct by remember { mutableStateOf<Product?>(null) }

    // Continuous real-time GPS background observer (updates dynamically as the user moves, ONLY when permission is granted)
    LaunchedEffect(currentUserId) {
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (hasFine || hasCoarse) {
            LiveLocationTracker.observeLocationUpdates(context).collect { loc ->
                val detected = LiveLocationTracker.reverseGeocode(context, loc.latitude, loc.longitude)
                viewModel.applyDetectedGpsLocation(detected, silent = true)
            }
        }
    }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    // 5 Clean Commercial Buyer Tabs: Home | Categories | Offers | Cart | Account
    val destinations = remember {
        listOf(
            NavDestination(R.string.nav_discover, Icons.Filled.Home, Icons.Outlined.Home, "nav_discover"),
            NavDestination(R.string.nav_categories, Icons.Filled.Category, Icons.Outlined.Category, "nav_categories"),
            NavDestination(R.string.nav_offers, Icons.Filled.LocalOffer, Icons.Outlined.LocalOffer, "nav_offers"),
            NavDestination(R.string.nav_cart, Icons.Filled.ShoppingCart, Icons.Outlined.ShoppingCart, "nav_cart"),
            NavDestination(R.string.nav_account, Icons.Filled.AccountCircle, Icons.Outlined.AccountCircle, "nav_account")
        )
    }

    ZenviocoTheme(darkTheme = darkModeEnabled) {
        // Secondary Detail Overlays (each includes BackHandler)
        when (val overlay = activeOverlay) {
            is DetailOverlay.Store -> {
                StoreDetailScreen(
                    store = overlay.store,
                    viewModel = viewModel,
                    onBack = { activeOverlay = null },
                    onOpenProduct = { prod -> activeOverlay = DetailOverlay.ProductDetail(prod) }
                )
                return@ZenviocoTheme
            }
            is DetailOverlay.ProductDetail -> {
                ProductDetailScreen(
                    product = overlay.product,
                    viewModel = viewModel,
                    onBack = { activeOverlay = null },
                    onOpenStore = { st -> activeOverlay = DetailOverlay.Store(st) },
                    onOpenDairySubscribe = { prod ->
                        pendingDairyProduct = prod
                        activeOverlay = DetailOverlay.Dairy
                    }
                )
                return@ZenviocoTheme
            }
            DetailOverlay.Orders -> {
                OrdersScreen(
                    viewModel = viewModel,
                    onContinueShopping = {
                        activeOverlay = null
                        selectedTab = 0
                    },
                    onBack = { activeOverlay = null }
                )
                return@ZenviocoTheme
            }
            DetailOverlay.Dairy -> {
                DairyScreen(
                    viewModel = viewModel,
                    initialProductToSubscribe = pendingDairyProduct,
                    onClearInitialSubscribe = { pendingDairyProduct = null },
                    onBack = { activeOverlay = null }
                )
                return@ZenviocoTheme
            }
            DetailOverlay.SellerStudio -> {
                SellerStudioScreen(
                    viewModel = viewModel,
                    onBack = { activeOverlay = null }
                )
                return@ZenviocoTheme
            }
            DetailOverlay.DeliveryPartner -> {
                DeliveryPartnerScreen(
                    viewModel = viewModel,
                    onBack = { activeOverlay = null }
                )
                return@ZenviocoTheme
            }
            DetailOverlay.ParcelHub -> {
                ParcelHubScreen(
                    viewModel = viewModel,
                    onBack = { activeOverlay = null }
                )
                return@ZenviocoTheme
            }
            DetailOverlay.AdminConsole -> {
                if (viewModel.isAdminUser) {
                    AdminConsoleScreen(
                        viewModel = viewModel,
                        onBack = { activeOverlay = null }
                    )
                    return@ZenviocoTheme
                } else {
                    activeOverlay = null
                }
            }
            null -> Unit
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 700.dp

            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                            destinations.forEachIndexed { idx, dest ->
                                NavigationBarItem(
                                    selected = selectedTab == idx,
                                    onClick = { selectedTab = idx },
                                    icon = {
                                        NavTabIcon(
                                            dest = dest,
                                            selected = selectedTab == idx,
                                            badgeCount = if (idx == 3) cartCount else 0
                                        )
                                    },
                                    label = { Text(stringResource(dest.labelRes)) },
                                    modifier = Modifier.testTag(dest.tag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                            destinations.forEachIndexed { idx, dest ->
                                NavigationRailItem(
                                    selected = selectedTab == idx,
                                    onClick = { selectedTab = idx },
                                    icon = {
                                        NavTabIcon(
                                            dest = dest,
                                            selected = selectedTab == idx,
                                            badgeCount = if (idx == 3) cartCount else 0
                                        )
                                    },
                                    label = { Text(stringResource(dest.labelRes)) },
                                    modifier = Modifier.testTag(dest.tag)
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        when (selectedTab) {
                            0 -> DiscoverScreen(
                                viewModel = viewModel,
                                onOpenStore = { activeOverlay = DetailOverlay.Store(it) },
                                onOpenProduct = { activeOverlay = DetailOverlay.ProductDetail(it) },
                                onOpenCategories = { selectedTab = 1 },
                                onOpenDairy = { activeOverlay = DetailOverlay.Dairy },
                                onOpenOffers = { selectedTab = 2 }
                            )
                            1 -> CategoriesScreen(
                                viewModel = viewModel,
                                onOpenProduct = { activeOverlay = DetailOverlay.ProductDetail(it) },
                                onOpenDairySubscriptions = { activeOverlay = DetailOverlay.Dairy }
                            )
                            2 -> OffersScreen(
                                viewModel = viewModel,
                                onOpenProduct = { activeOverlay = DetailOverlay.ProductDetail(it) }
                            )
                            3 -> CartCheckoutScreen(
                                viewModel = viewModel,
                                onContinueShopping = { selectedTab = 0 },
                                onOrderPlaced = { activeOverlay = DetailOverlay.Orders }
                            )
                            4 -> AccountAndOrdersScreen(
                                viewModel = viewModel,
                                onOpenOrders = { activeOverlay = DetailOverlay.Orders },
                                onOpenDairy = { activeOverlay = DetailOverlay.Dairy },
                                onOpenStore = { activeOverlay = DetailOverlay.Store(it) },
                                onOpenProduct = { activeOverlay = DetailOverlay.ProductDetail(it) },
                                onOpenSellerStudio = { activeOverlay = DetailOverlay.SellerStudio },
                                onOpenDeliveryPartner = { activeOverlay = DetailOverlay.DeliveryPartner },
                                onOpenParcelHub = { activeOverlay = DetailOverlay.ParcelHub },
                                onOpenAdminConsole = {
                                    if (viewModel.isAdminUser) activeOverlay = DetailOverlay.AdminConsole
                                },
                                onSignOutClick = {
                                    performSignOut(credentialManager, scope)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NavTabIcon(
    dest: NavDestination,
    selected: Boolean,
    badgeCount: Int
) {
    val icon = if (selected) dest.selectedIcon else dest.unselectedIcon
    if (badgeCount > 0) {
        BadgedBox(badge = { Badge { Text(badgeCount.toString()) } }) {
            Icon(imageVector = icon, contentDescription = stringResource(dest.labelRes))
        }
    } else {
        Icon(imageVector = icon, contentDescription = stringResource(dest.labelRes))
    }
}
