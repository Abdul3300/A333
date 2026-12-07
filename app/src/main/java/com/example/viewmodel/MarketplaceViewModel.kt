package com.example.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.VisualSearchQuery
import com.example.ai.VisualSearchService
import com.example.data.AppFeatureConfig
import com.example.data.CartItem
import com.example.data.DairySubscription
import com.example.data.DeliveryPartner
import com.example.data.ExpressJob
import com.example.data.HomeBanner
import com.example.data.HubParcel
import com.example.data.LogisticsAndGrowthRepository
import com.example.data.MarketplaceCategory
import com.example.data.MarketplaceOrder
import com.example.data.MarketplaceRepository
import com.example.data.ParcelHub
import com.example.data.Product
import com.example.data.ResellLink
import com.example.data.SellerApplication
import com.example.data.SellerCartGroup
import com.example.data.SellerStore
import com.example.data.StoreReview
import com.example.data.TrustDispute
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.ZenviocoConstants
import com.example.data.deliveryEligibilityReason
import com.example.data.haversineKm
import com.example.data.unwrapFirestoreCause
import com.example.location.DetectedGpsLocation
import com.google.firebase.Timestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.round

class MarketplaceViewModel(
    private val repository: MarketplaceRepository,
    private val logisticsRepo: LogisticsAndGrowthRepository,
    val currentUserId: String,
    val currentUserName: String,
    val currentUserEmail: String?
) : ViewModel() {

    val isAdminUser: Boolean =
        currentUserEmail?.equals(ZenviocoConstants.BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true) == true

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    // Discovery filter states
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategorySlug = MutableStateFlow<String?>(null)
    val selectedCategorySlug: StateFlow<String?> = _selectedCategorySlug.asStateFlow()

    private val _selectedSubcategory = MutableStateFlow<String?>(null)
    val selectedSubcategory: StateFlow<String?> = _selectedSubcategory.asStateFlow()

    private val _selectedBrand = MutableStateFlow<String?>(null)
    val selectedBrand: StateFlow<String?> = _selectedBrand.asStateFlow()

    private val _sameDayOnly = MutableStateFlow(false)
    val sameDayOnly: StateFlow<Boolean> = _sameDayOnly.asStateFlow()

    // Real AI Visual Search state (Firebase AI Logic Gemini Vision)
    private val _visualSearchState = MutableStateFlow<UiState<VisualSearchQuery>?>(null)
    val visualSearchState: StateFlow<UiState<VisualSearchQuery>?> = _visualSearchState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(
                uid = currentUserId,
                displayName = currentUserName,
                email = currentUserEmail
            )
        }
    }

    private fun <T> Flow<T>.toUiState(tag: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = unwrapFirestoreCause(error)
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w("MarketplaceVM", "Error observing $tag", root)
                emit(UiState.Error(root.message ?: "Failed to load $tag"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).toUiState("userProfile")

    val categoriesState: StateFlow<UiState<List<MarketplaceCategory>>> =
        (if (isAdminUser) repository.observeAllCategoriesAdmin(currentUserId) else repository.observeActiveCategories(currentUserId))
            .map { remote ->
                if (remote.isEmpty()) ZenviocoConstants.DEFAULT_CATEGORIES
                else {
                    val bySlug = remote.associateBy { it.slug }
                    val mergedDefaults = ZenviocoConstants.DEFAULT_CATEGORIES.map { bySlug[it.slug] ?: it }
                    val customOnes = remote.filter { r -> ZenviocoConstants.DEFAULT_CATEGORIES.none { it.slug == r.slug } }
                    (mergedDefaults + customOnes).filter { isAdminUser || it.active }
                }
            }
            .toUiState("categories")

    val approvedStoresState: StateFlow<UiState<List<SellerStore>>> =
        repository.observeApprovedStores(currentUserId)
            .map { list -> list.sortedByDescending { it.ratingAvg } }
            .toUiState("stores")

    val myStoresState: StateFlow<UiState<List<SellerStore>>> =
        repository.observeMyStores(currentUserId).toUiState("myStores")

    val mySellerApplicationState: StateFlow<UiState<SellerApplication?>> =
        repository.observeMySellerApplication(currentUserId).toUiState("sellerApplication")

    val approvedProductsState: StateFlow<UiState<List<Product>>> =
        repository.observeApprovedProducts(currentUserId)
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("products")

    val myProductsState: StateFlow<UiState<List<Product>>> =
        repository.observeMyProducts(currentUserId)
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("myProducts")

    val cartItemsState: StateFlow<UiState<List<CartItem>>> =
        repository.observeCartItems(currentUserId).toUiState("cartItems")

    val buyerOrdersState: StateFlow<UiState<List<MarketplaceOrder>>> =
        repository.observeBuyerOrders(currentUserId)
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("buyerOrders")

    val sellerOrdersState: StateFlow<UiState<List<MarketplaceOrder>>> =
        repository.observeSellerOrders(currentUserId)
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("sellerOrders")

    val buyerSubscriptionsState: StateFlow<UiState<List<DairySubscription>>> =
        repository.observeBuyerSubscriptions(currentUserId)
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("buyerSubscriptions")

    val sellerSubscriptionsState: StateFlow<UiState<List<DairySubscription>>> =
        repository.observeSellerSubscriptions(currentUserId)
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("sellerSubscriptions")

    val reviewsState: StateFlow<UiState<List<StoreReview>>> =
        repository.observeVisibleReviews(currentUserId)
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("reviews")

    val myDisputesState: StateFlow<UiState<List<TrustDispute>>> =
        repository.observeMyDisputes(currentUserId)
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("myDisputes")

    val homeBannersState: StateFlow<UiState<List<HomeBanner>>> =
        repository.observeActiveHomeBanners(currentUserId)
            .map { list ->
                val sorted = list.sortedBy { it.sortOrder }
                if (sorted.isEmpty()) ZenviocoConstants.DEFAULT_HOME_BANNERS else sorted
            }
            .toUiState("homeBanners")

    val appConfigState: StateFlow<AppFeatureConfig> =
        repository.observeAppConfig(currentUserId)
            .catch { emit(AppFeatureConfig()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppFeatureConfig())

    // --- NEW LOGISTICS & GROWTH STREAMS ---

    val myDeliveryPartnerState: StateFlow<UiState<DeliveryPartner?>> =
        logisticsRepo.observeMyDeliveryPartner(currentUserId).toUiState("deliveryPartner")

    val broadcastingExpressJobsState: StateFlow<UiState<List<ExpressJob>>> =
        logisticsRepo.observeBroadcastingExpressJobs(currentUserId)
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("broadcastingJobs")

    val myRiderExpressJobsState: StateFlow<UiState<List<ExpressJob>>> =
        logisticsRepo.observeMyRiderExpressJobs(currentUserId)
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("myRiderJobs")

    val buyerExpressJobsState: StateFlow<UiState<List<ExpressJob>>> =
        logisticsRepo.observeBuyerExpressJobs(currentUserId)
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("buyerExpressJobs")

    val approvedParcelHubsState: StateFlow<UiState<List<ParcelHub>>> =
        logisticsRepo.observeApprovedParcelHubs(currentUserId).toUiState("parcelHubs")

    val myParcelHubState: StateFlow<UiState<ParcelHub?>> =
        logisticsRepo.observeMyParcelHub(currentUserId).toUiState("myParcelHub")

    val myHubParcelsState: StateFlow<UiState<List<HubParcel>>> =
        logisticsRepo.observeMyHubParcels(currentUserId)
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("myHubParcels")

    val myResellLinksState: StateFlow<UiState<List<ResellLink>>> =
        logisticsRepo.observeMyResellLinks(currentUserId)
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("myResellLinks")

    // --- ADMIN-ONLY STREAMS (strictly guarded) ---

    val adminAllBannersState: StateFlow<UiState<List<HomeBanner>>> =
        (if (isAdminUser) repository.observeAllHomeBannersAdmin(currentUserId) else flowOf(emptyList()))
            .map { list -> list.sortedBy { it.sortOrder } }
            .toUiState("adminBanners")

    val adminAllUsersState: StateFlow<UiState<List<UserProfile>>> =
        (if (isAdminUser) repository.observeAllUsersAdmin(currentUserId) else flowOf(emptyList()))
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("adminUsers")

    val adminApplicationsState: StateFlow<UiState<List<SellerApplication>>> =
        (if (isAdminUser) repository.observeAllApplicationsAdmin(currentUserId) else flowOf(emptyList()))
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("adminApplications")

    val adminAllStoresState: StateFlow<UiState<List<SellerStore>>> =
        (if (isAdminUser) repository.observeAllStoresAdmin(currentUserId) else flowOf(emptyList()))
            .toUiState("adminStores")

    val adminAllProductsState: StateFlow<UiState<List<Product>>> =
        (if (isAdminUser) repository.observeAllProductsAdmin(currentUserId) else flowOf(emptyList()))
            .toUiState("adminProducts")

    val adminAllOrdersState: StateFlow<UiState<List<MarketplaceOrder>>> =
        (if (isAdminUser) repository.observeAllOrdersAdmin(currentUserId) else flowOf(emptyList()))
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("adminOrders")

    val adminAllSubscriptionsState: StateFlow<UiState<List<DairySubscription>>> =
        (if (isAdminUser) repository.observeAllSubscriptionsAdmin(currentUserId) else flowOf(emptyList()))
            .toUiState("adminSubscriptions")

    val adminAllDisputesState: StateFlow<UiState<List<TrustDispute>>> =
        (if (isAdminUser) repository.observeAllDisputesAdmin(currentUserId) else flowOf(emptyList()))
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("adminDisputes")

    val adminAllDeliveryPartnersState: StateFlow<UiState<List<DeliveryPartner>>> =
        (if (isAdminUser) logisticsRepo.observeAllDeliveryPartnersAdmin(currentUserId) else flowOf(emptyList()))
            .toUiState("adminDeliveryPartners")

    val adminAllParcelHubsState: StateFlow<UiState<List<ParcelHub>>> =
        (if (isAdminUser) logisticsRepo.observeAllParcelHubsAdmin(currentUserId) else flowOf(emptyList()))
            .toUiState("adminParcelHubs")

    // Multi-seller cart with 2.5% auto-commission settlement, Small-Order Rule (₹20-₹149), and Express distance check
    val groupedCartState: StateFlow<List<SellerCartGroup>> = combine(
        cartItemsState,
        approvedStoresState,
        userProfileState,
        appConfigState
    ) { cartUi, storesUi, profileUi, config ->
        val items = (cartUi as? UiState.Success)?.data ?: emptyList()
        val stores = (storesUi as? UiState.Success)?.data?.associateBy { it.id } ?: emptyMap()
        val profile = (profileUi as? UiState.Success)?.data

        items.groupBy { it.storeId }.map { (storeId, storeItems) ->
            val store = stores[storeId]
            val first = storeItems.first()
            val subtotal = storeItems.sumOf { it.unitPrice * it.quantity }
            val sellerBaseSubtotal = storeItems.sumOf {
                val base = if (it.sellerBasePrice > 0.0) it.sellerBasePrice else (it.unitPrice / (1.0 + config.defaultCommissionPercent / 100.0))
                base * it.quantity
            }
            val commissionAmount = (subtotal - sellerBaseSubtotal).coerceAtLeast(0.0)
            val discount = if (subtotal >= 999.0) round(subtotal * 0.05) else 0.0
            val tax = round(storeItems.sumOf { (it.unitPrice * it.quantity) * (it.taxPercent / 100.0) })
            val sellerPayout = round(sellerBaseSubtotal * 100.0) / 100.0
            val smallOrderEligible = subtotal <= config.smallOrderMaxAmount
            val deliveryFee = if (smallOrderEligible) 0.0 else (store?.deliveryCharge ?: first.deliveryFee)
            val minOrder = if (smallOrderEligible) 0.0 else (store?.minOrderValue ?: first.minOrderValue)

            val distKm = if (profile?.latitude != null && profile.longitude != null && store != null && (store.latitude != 0.0 || store.longitude != 0.0)) {
                haversineKm(profile.latitude, profile.longitude, store.latitude, store.longitude)
            } else 3.2
            val sameCity = (profile?.city?.isNotBlank() == true && store?.city?.equals(profile.city, ignoreCase = true) == true) || distKm <= 25.0

            val total = (subtotal - discount + tax + deliveryFee).coerceAtLeast(1.0)
            SellerCartGroup(
                storeId = storeId,
                sellerId = first.sellerId,
                storeName = store?.storeName ?: first.storeName,
                store = store,
                items = storeItems,
                subtotal = subtotal,
                deliveryFee = deliveryFee,
                discountAmount = discount,
                taxAmount = tax,
                commissionRate = config.defaultCommissionPercent,
                commissionAmount = round(commissionAmount * 100.0) / 100.0,
                sellerPayout = sellerPayout,
                totalAmount = total,
                minOrderMet = subtotal >= minOrder,
                smallOrderEligible = smallOrderEligible,
                sameCityForExpress = sameCity,
                estimatedDistanceKm = distKm.coerceIn(0.8, 35.0)
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // --- FILTER & VISUAL SEARCH CONTROLS ---

    fun setSearchQuery(query: String) { _searchQuery.value = query }
    fun selectCategory(slug: String?) {
        _selectedCategorySlug.value = slug
        _selectedSubcategory.value = null
        _selectedBrand.value = null
    }
    fun selectSubcategory(sub: String?) { _selectedSubcategory.value = sub }
    fun selectBrand(brand: String?) { _selectedBrand.value = brand }
    fun toggleSameDayOnly() { _sameDayOnly.value = !_sameDayOnly.value }
    fun clearSnackbar() { _snackbarMessage.value = null }
    fun showMessage(message: String) { _snackbarMessage.value = message }

    fun runVisualImageSearch(bitmap: Bitmap) {
        viewModelScope.launch {
            _visualSearchState.value = UiState.Loading
            val result = VisualSearchService.analyzeProductImage(bitmap)
            result.onSuccess { query ->
                _visualSearchState.value = UiState.Success(query)
                _selectedCategorySlug.value = null
                _searchQuery.value = query.detectedItem
            }.onFailure { err ->
                _visualSearchState.value = UiState.Error(err.localizedMessage ?: "Visual search failed.")
                _snackbarMessage.value = err.localizedMessage ?: "Visual search failed."
            }
        }
    }

    fun clearVisualSearch() {
        _visualSearchState.value = null
    }

    fun distanceToStore(profile: UserProfile?, store: SellerStore): Double? {
        val lat = profile?.latitude ?: return null
        val lng = profile.longitude ?: return null
        if (store.latitude == 0.0 && store.longitude == 0.0) return null
        return haversineKm(lat, lng, store.latitude, store.longitude)
    }

    fun productMatchesUserScope(profile: UserProfile?, product: Product): Boolean {
        // 1. Respect seller's chosen deliveryScope
        if (deliveryEligibilityReason(profile, product) != null) return false
        // 2. Respect buyer's chosen radius preference (only when GPS/city is active)
        val radius = profile?.radiusKm ?: -1L
        if (radius <= -1L || profile == null || !profile.hasDetectedLocation) return true
        if (radius == 0L) {
            return product.city.equals(profile.city, ignoreCase = true) || product.nationalShipping
        }
        val lat = profile.latitude ?: return true
        val lng = profile.longitude ?: return true
        if (product.latitude == 0.0 && product.longitude == 0.0) return true
        return haversineKm(lat, lng, product.latitude, product.longitude) <= radius.toDouble() || product.nationalShipping
    }

    // --- MUTATIONS ---

    private fun launchMutation(successMsg: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _busy.value = true
            val result = block()
            _busy.value = false
            result.onSuccess {
                _snackbarMessage.value = successMsg
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Action failed. Please try again."
            }
        }
    }

    fun applyDetectedGpsLocation(detected: DetectedGpsLocation, silent: Boolean = false) {
        val current = (userProfileState.value as? UiState.Success)?.data
        viewModelScope.launch {
            val result = repository.updateUserLocation(
                uid = currentUserId,
                country = detected.country,
                city = detected.city,
                pinCode = detected.pinCode,
                locality = detected.locality,
                savedAddress = current?.savedAddress?.takeIf { it.isNotBlank() } ?: detected.formattedAddress,
                latitude = detected.latitude,
                longitude = detected.longitude,
                radiusKm = current?.radiusKm ?: -1L
            )
            if (!silent) {
                result.onSuccess {
                    val label = listOf(detected.locality, detected.city, detected.pinCode).filter { it.isNotBlank() }.joinToString(", ")
                    _snackbarMessage.value = "Live GPS updated: ${label.ifBlank { "Coordinates locked" }}"
                }.onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "Could not save GPS location"
                }
            }
        }
    }

    fun updateLocation(
        country: String,
        city: String,
        pinCode: String,
        locality: String,
        savedAddress: String,
        latitude: Double?,
        longitude: Double?,
        radiusKm: Long,
        language: String? = null,
        currency: String? = null,
        darkModeEnabled: Boolean? = null
    ) = launchMutation("Location & app settings saved") {
        repository.updateUserLocation(
            uid = currentUserId,
            country = country,
            city = city,
            pinCode = pinCode,
            locality = locality,
            savedAddress = savedAddress,
            latitude = latitude,
            longitude = longitude,
            radiusKm = radiusKm,
            language = language,
            currency = currency,
            darkModeEnabled = darkModeEnabled
        )
    }

    fun toggleDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateDarkMode(currentUserId, enabled)
        }
    }

    fun toggleWishlistProduct(product: Product, currentlyWishlisted: Boolean) =
        launchMutation(if (currentlyWishlisted) "Removed from Wishlist" else "Saved ${product.title} to Wishlist") {
            repository.toggleWishlistProduct(currentUserId, product.id, currentlyWishlisted)
        }

    fun toggleFollowStore(store: SellerStore, currentlyFollowed: Boolean) =
        launchMutation(if (currentlyFollowed) "Unfollowed ${store.storeName}" else "Following ${store.storeName}") {
            repository.toggleFollowStore(currentUserId, store.id, currentlyFollowed)
        }

    fun addToCart(product: Product, quantity: Long = 1L) {
        val profile = (userProfileState.value as? UiState.Success)?.data
        val reason = deliveryEligibilityReason(profile, product)
        if (reason != null) {
            _snackbarMessage.value = reason
            return
        }
        val stores = (approvedStoresState.value as? UiState.Success)?.data ?: emptyList()
        val store = stores.firstOrNull { it.id == product.storeId }
        val cats = (categoriesState.value as? UiState.Success)?.data ?: ZenviocoConstants.DEFAULT_CATEGORIES
        val gst = cats.firstOrNull { it.slug == product.categoryId }?.gstPercent ?: 5.0
        launchMutation("Added ${product.title} to cart") {
            repository.addToCart(currentUserId, product, store, gst, quantity)
        }
    }

    fun updateCartItemQuantity(itemId: String, newQty: Long) {
        viewModelScope.launch {
            repository.updateCartQuantity(currentUserId, itemId, newQty)
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to update cart" }
        }
    }

    fun placeMultiSellerOrder(
        deliveryModesByStore: Map<String, String>,
        deliverySlotsByStore: Map<String, String>,
        deliveryAddress: String,
        paymentMethod: String,
        hubIdByStore: Map<String, String> = emptyMap(),
        onComplete: () -> Unit
    ) {
        val groups = groupedCartState.value
        if (groups.isEmpty()) {
            _snackbarMessage.value = "Your cart is empty."
            return
        }
        val unmet = groups.firstOrNull { !it.minOrderMet }
        if (unmet != null) {
            _snackbarMessage.value = "Minimum order value not met for ${unmet.storeName}."
            return
        }
        val profile = (userProfileState.value as? UiState.Success)?.data
        viewModelScope.launch {
            _busy.value = true
            val result = repository.placeMultiSellerCheckout(
                uid = currentUserId,
                buyerName = currentUserName,
                groups = groups,
                deliveryModesByStore = deliveryModesByStore,
                deliverySlotsByStore = deliverySlotsByStore,
                deliveryAddress = deliveryAddress,
                paymentMethod = paymentMethod,
                appConfig = appConfigState.value,
                buyerLat = profile?.latitude,
                buyerLng = profile?.longitude,
                hubIdByStore = hubIdByStore
            )
            _busy.value = false
            result.onSuccess { count ->
                val hasExpress = deliveryModesByStore.values.any { it == "express_instant" }
                _snackbarMessage.value = if (hasExpress) {
                    "Order placed! Express Delivery broadcast sent to nearby riders."
                } else {
                    "Placed $count seller fulfillment order${if (count > 1) "s" else ""}!"
                }
                onComplete()
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Checkout failed."
            }
        }
    }

    // --- DAIRY SUBSCRIPTIONS ---

    fun createDairySubscription(
        product: Product,
        quantityMl: Long,
        planType: String,
        selectedWeekdays: List<String>,
        deliverySlot: String,
        deliveryAddress: String,
        consentAuthorized: Boolean,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.createDairySubscription(
                uid = currentUserId,
                buyerName = currentUserName,
                product = product,
                quantityMl = quantityMl,
                planType = planType,
                selectedWeekdays = selectedWeekdays,
                deliverySlot = deliverySlot,
                deliveryAddress = deliveryAddress,
                consentAuthorized = consentAuthorized
            )
            _busy.value = false
            result.onSuccess {
                _snackbarMessage.value = "Daily milk subscription activated!"
                onSuccess()
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Could not start subscription."
            }
        }
    }

    fun updateBuyerSubscription(
        subscriptionId: String,
        status: String? = null,
        quantityMl: Long? = null,
        pricePerDelivery: Double? = null,
        deliveryAddress: String? = null,
        skipNextDate: String? = null,
        clearPendingBalance: Boolean = false,
        feedback: String = "Subscription updated"
    ) = launchMutation(feedback) {
        repository.updateBuyerSubscription(
            subscriptionId, status, quantityMl, pricePerDelivery,
            deliveryAddress, skipNextDate, clearPendingBalance
        )
    }

    fun sellerConfirmMilkDelivery(subscription: DairySubscription) =
        launchMutation("Confirmed today's milk delivery for ${subscription.buyerName}") {
            repository.sellerConfirmMilkDelivery(subscription)
        }

    // --- SELLER STUDIO ---

    fun submitSellerRegistration(
        sellerName: String,
        mobile: String,
        email: String,
        sellerType: String,
        storeName: String,
        storeCategory: String,
        privateAddress: String,
        publicLocality: String,
        city: String,
        serviceablePinCodes: List<String>,
        identityDocNumber: String,
        fssaiLicenseNumber: String?,
        bankAccountMasked: String,
        ifscCode: String,
        hygieneDeclared: Boolean,
        deliveryCharge: Double,
        minOrderValue: Double,
        deliveryRadiusKm: Long,
        deliveryScope: String,
        deliveryMethods: List<String>
    ) {
        val profile = (userProfileState.value as? UiState.Success)?.data
        val matchedCity = ZenviocoConstants.MANUAL_CITY_DIRECTORY.firstOrNull {
            it.city.equals(city.trim(), ignoreCase = true)
        }
        val lat = profile?.latitude ?: matchedCity?.latitude ?: 0.0
        val lng = profile?.longitude ?: matchedCity?.longitude ?: 0.0
        launchMutation(
            if (isAdminUser) "Seller store approved and live!" else "Seller registration submitted for verification!"
        ) {
            repository.submitSellerRegistration(
                sellerName = sellerName,
                mobile = mobile,
                email = email,
                sellerType = sellerType,
                storeName = storeName,
                storeCategory = storeCategory,
                privateAddress = privateAddress,
                publicLocality = publicLocality,
                city = city,
                serviceablePinCodes = serviceablePinCodes,
                identityDocNumber = identityDocNumber,
                fssaiLicenseNumber = fssaiLicenseNumber,
                bankAccountMasked = bankAccountMasked,
                ifscCode = ifscCode,
                hygieneDeclared = hygieneDeclared,
                latitude = lat,
                longitude = lng,
                deliveryCharge = deliveryCharge,
                minOrderValue = minOrderValue,
                deliveryRadiusKm = deliveryRadiusKm,
                deliveryScope = deliveryScope,
                deliveryMethods = deliveryMethods,
                isAdminAccount = isAdminUser
            )
        }
    }

    fun updateStoreSettings(
        storeId: String,
        description: String,
        openingHours: String,
        deliveryScope: String,
        deliveryRadiusKm: Long,
        deliveryCharge: Double,
        minOrderValue: Double,
        deliveryMethods: List<String>,
        storePolicies: String
    ) = launchMutation("Store delivery range & settings saved") {
        repository.updateStoreSettings(
            storeId, description, openingHours, deliveryScope,
            deliveryRadiusKm, deliveryCharge, minOrderValue, deliveryMethods, storePolicies
        )
    }

    fun addProduct(
        store: SellerStore,
        title: String,
        brand: String,
        categoryId: String,
        subcategory: String,
        description: String,
        sellerBasePrice: Double,
        mrp: Double,
        deliveryScope: String,
        unitType: String,
        unitQuantity: String,
        stockQuantity: Long,
        condition: String,
        fssaiInfo: String?,
        harvestOrPackInfo: String?,
        milkType: String?,
        subscribableDairy: Boolean,
        organicVerified: Boolean,
        dealTag: String?,
        onDone: () -> Unit = {}
    ) {
        val commissionPct = appConfigState.value.defaultCommissionPercent
        viewModelScope.launch {
            _busy.value = true
            val result = repository.addProduct(
                store = store,
                title = title,
                brand = brand,
                categoryId = categoryId,
                subcategory = subcategory,
                description = description,
                sellerBasePrice = sellerBasePrice,
                commissionPercent = commissionPct,
                mrp = mrp,
                deliveryScope = deliveryScope,
                unitType = unitType,
                unitQuantity = unitQuantity,
                stockQuantity = stockQuantity,
                condition = condition,
                fssaiInfo = fssaiInfo,
                harvestOrPackInfo = harvestOrPackInfo,
                milkType = milkType,
                subscribableDairy = subscribableDairy,
                organicVerified = organicVerified,
                dealTag = dealTag
            )
            _busy.value = false
            result.onSuccess {
                _snackbarMessage.value = "Product published with automatic ${commissionPct}% pricing!"
                onDone()
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Failed to add product"
            }
        }
    }

    fun updateProductStockPrice(productId: String, price: Double, stock: Long) =
        launchMutation("Inventory & price updated") {
            repository.updateProductStockAndPrice(productId, price, stock)
        }

    fun sellerUpdateOrder(orderId: String, status: String, courier: String? = null, tracking: String? = null) =
        launchMutation("Order marked as ${status.replace('_', ' ')}") {
            repository.sellerUpdateOrder(orderId, status, courier, tracking)
        }

    fun buyerUpdateOrder(orderId: String, status: String) =
        launchMutation("Order updated to ${status.replace('_', ' ')}") {
            repository.buyerUpdateOrder(orderId, status)
        }

    // --- DELIVERY PARTNER (UBER-STYLE EXPRESS RIDERS) ---

    fun registerDeliveryPartner(name: String, phone: String, vehicleType: String, city: String) {
        val profile = (userProfileState.value as? UiState.Success)?.data
        launchMutation(
            if (isAdminUser) "Delivery Partner profile activated!" else "Delivery Partner application submitted for approval!"
        ) {
            logisticsRepo.registerDeliveryPartner(
                name = name,
                phone = phone,
                vehicleType = vehicleType,
                city = city.ifBlank { profile?.city.orEmpty().ifBlank { "Local City" } },
                latitude = profile?.latitude,
                longitude = profile?.longitude,
                isAdminAccount = isAdminUser
            )
        }
    }

    fun setRiderOnlineStatus(online: Boolean) {
        val profile = (userProfileState.value as? UiState.Success)?.data
        launchMutation(if (online) "You are ONLINE — listening for live Express jobs" else "You are now OFFLINE") {
            logisticsRepo.setRiderOnlineStatus(online, profile?.city, profile?.latitude, profile?.longitude)
        }
    }

    fun acceptExpressJob(job: ExpressJob) =
        launchMutation("Express Delivery accepted! Head to ${job.storeName} for pickup.") {
            val partner = (myDeliveryPartnerState.value as? UiState.Success)?.data
            logisticsRepo.acceptExpressJob(job.id, partner?.name ?: currentUserName)
        }

    fun verifyPickupOtp(job: ExpressJob, otp: String) =
        launchMutation("Pickup verified! Navigate to customer drop location.") {
            logisticsRepo.verifyPickupOtpAndMarkPickedUp(job, otp)
        }

    fun verifyDeliveryOtp(job: ExpressJob, otp: String) =
        launchMutation("Delivery completed! Payout credited to your Delivery Wallet.") {
            logisticsRepo.verifyDeliveryOtpAndCompleteJob(job, otp)
        }

    // --- LOCAL PARCEL HUB OFFICE ---

    fun registerParcelHub(
        hubName: String,
        operatorName: String,
        mobile: String,
        city: String,
        pinCode: String,
        locality: String,
        address: String
    ) = launchMutation(
        if (isAdminUser) "Parcel Hub Office activated!" else "Parcel Hub franchise application submitted!"
    ) {
        logisticsRepo.registerParcelHub(
            hubName, operatorName, mobile, city, pinCode, locality, address, isAdminUser
        )
    }

    fun intakeHubParcel(
        hub: ParcelHub,
        orderId: String,
        trackingCode: String,
        sellerStoreName: String,
        destinationCity: String,
        routeLabel: String
    ) = launchMutation("Parcel scanned & logged at ${hub.hubName}") {
        logisticsRepo.intakeHubParcel(
            hub = hub,
            orderId = orderId,
            trackingCode = trackingCode,
            sellerStoreName = sellerStoreName,
            destinationCity = destinationCity,
            routeLabel = routeLabel,
            handlingFee = appConfigState.value.hubPerParcelFee
        )
    }

    fun advanceHubParcelStatus(hub: ParcelHub, parcel: HubParcel, nextStatus: String, routeLabel: String? = null) =
        launchMutation(
            if (nextStatus == "dispatched") "Parcel dispatched & handling commission credited to Hub Wallet!"
            else "Parcel marked $nextStatus"
        ) {
            logisticsRepo.advanceHubParcelStatus(hub, parcel, nextStatus, routeLabel)
        }

    // --- WHATSAPP RESELL & EARN ---

    fun createResellLink(product: Product, margin: Double, onCreated: (ResellLink) -> Unit) {
        viewModelScope.launch {
            _busy.value = true
            val result = logisticsRepo.createResellLink(currentUserName, product, margin)
            _busy.value = false
            result.onSuccess { link ->
                _snackbarMessage.value = "Resell code ${link.shareCode} saved! Opening WhatsApp..."
                onCreated(link)
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Failed to generate resell link"
            }
        }
    }

    // --- REVIEWS & DISPUTES ---

    fun submitStoreReview(storeId: String, rating: Long, comment: String) {
        val orders = (buyerOrdersState.value as? UiState.Success)?.data ?: emptyList()
        val verified = orders.any { it.storeId == storeId && it.status == "delivered" }
        launchMutation("Thank you for reviewing this store!") {
            repository.submitStoreReview(currentUserId, currentUserName, storeId, rating, comment, verified)
        }
    }

    fun submitDispute(targetStoreId: String?, orderId: String?, disputeType: String, description: String) =
        launchMutation("Trust & Safety report logged for review") {
            repository.submitDispute(currentUserId, currentUserName, targetStoreId, orderId, disputeType, description)
        }

    // --- SUPER ADMIN ACTIONS (qudabdul0@gmail.com ONLY) ---

    fun adminSaveCategory(
        slug: String,
        name: String,
        subcategories: List<String>,
        commissionType: String,
        commissionValue: Double,
        gstPercent: Double,
        requiresFssai: Boolean,
        sellingRules: String,
        active: Boolean
    ) = launchMutation("Category '$name' saved") {
        repository.saveCategory(slug, name, subcategories, commissionType, commissionValue, gstPercent, requiresFssai, sellingRules, active)
    }

    fun adminReviewSellerApplication(applicantId: String, approve: Boolean, verifyFssai: Boolean, note: String) =
        launchMutation(if (approve) "Seller application approved" else "Seller application rejected") {
            repository.reviewSellerApplication(applicantId, approve, verifyFssai, note)
        }

    fun adminUpdateStoreStatus(storeId: String, status: String, fssaiVerified: Boolean) =
        launchMutation("Store moderation updated") {
            repository.adminUpdateStoreStatus(storeId, status, fssaiVerified)
        }

    fun adminModerateProduct(productId: String, status: String) =
        launchMutation("Product marked $status") {
            repository.moderateProduct(productId, status)
        }

    fun adminUpdateProductHighlights(productId: String, trending: Boolean, featured: Boolean, bestSeller: Boolean) =
        launchMutation("Home shelf placement updated") {
            repository.adminUpdateProductHighlights(productId, trending, featured, bestSeller)
        }

    fun adminSaveHomeBanner(
        bannerId: String?,
        title: String,
        subtitle: String,
        badgeText: String,
        ctaText: String,
        imageKey: String,
        accentHex: String,
        targetCategorySlug: String?,
        targetProductId: String?,
        sortOrder: Long,
        active: Boolean
    ) = launchMutation(if (bannerId.isNullOrBlank()) "Banner slide published" else "Banner slide updated") {
        repository.saveHomeBanner(
            bannerId, title, subtitle, badgeText, ctaText, imageKey,
            accentHex, targetCategorySlug, targetProductId, sortOrder, active
        )
    }

    fun adminDeleteHomeBanner(bannerId: String) =
        launchMutation("Banner slide deleted") {
            repository.deleteHomeBanner(bannerId)
        }

    fun adminSaveAppConfig(config: AppFeatureConfig) =
        launchMutation("Platform commission, rates & live modules updated!") {
            repository.saveAppConfig(config)
        }

    fun adminUpdateDeliveryPartnerStatus(partnerId: String, approvalStatus: String) =
        launchMutation("Delivery Partner marked $approvalStatus") {
            logisticsRepo.adminUpdateDeliveryPartnerStatus(partnerId, approvalStatus)
        }

    fun adminUpdateParcelHubStatus(hubId: String, approvalStatus: String) =
        launchMutation("Parcel Hub marked $approvalStatus") {
            logisticsRepo.adminUpdateParcelHubStatus(hubId, approvalStatus)
        }

    fun adminResolveDispute(disputeId: String, status: String, note: String) =
        launchMutation("Dispute updated to $status") {
            repository.resolveDispute(disputeId, status, note)
        }

    fun adminSeedStarterCatalog() =
        launchMutation("Full marketplace catalog, banners & rate config synced to Firestore!") {
            repository.seedStarterMarketplaceCatalog()
        }
}
