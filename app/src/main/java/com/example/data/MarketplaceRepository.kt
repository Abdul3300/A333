package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.random.Random

class MarketplaceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val rateLimiter = mutableMapOf<String, Long>()

    private fun enforceRateLimit(actionKey: String, minIntervalMs: Long = 500L) {
        val now = System.currentTimeMillis()
        val last = rateLimiter[actionKey] ?: 0L
        if (now - last < minIntervalMs) {
            throw IllegalStateException("Please wait a moment before repeating this action.")
        }
        rateLimiter[actionKey] = now
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun <T> Flow<T>.logAndRethrow(operation: OperationType, path: String, expectedUid: String): Flow<T> =
        catch { error ->
            val firestoreError = unwrapFirestoreCause(error)
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
                handleFirestoreError(exceptionToLog, operation, path)
            }
            throw error
        }

    // --- USER PROFILE & LOCATION ---

    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .logAndRethrow(OperationType.GET, path, uid)
        )
    }

    suspend fun ensureUserProfile(uid: String, displayName: String, email: String?): Result<Unit> {
        val path = "users/$uid"
        return try {
            require(requireUserId() == uid) { "Signed-in user mismatch" }
            val ref = db.collection("users").document(uid)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val safeName = displayName.trim().ifBlank { "Zenvioco Shopper" }.take(80)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to email?.take(120),
                    "country" to "",
                    "city" to "",
                    "pinCode" to "",
                    "radiusKm" to -1L,
                    "language" to "English",
                    "currency" to "INR",
                    "darkModeEnabled" to false,
                    "followedStoreIds" to emptyList<String>(),
                    "wishlistProductIds" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserLocation(
        uid: String,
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
    ): Result<Unit> {
        val path = "users/$uid"
        return try {
            require(requireUserId() == uid)
            enforceRateLimit("updateLocation", 300L)
            val updates = mutableMapOf<String, Any>(
                "country" to country.trim().take(60),
                "city" to city.trim().take(60),
                "pinCode" to pinCode.trim().take(12),
                "locality" to locality.trim().take(80),
                "savedAddress" to savedAddress.trim().take(250),
                "radiusKm" to radiusKm.coerceIn(-2L, 100L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (latitude != null) updates["latitude"] = latitude.coerceIn(-90.0, 90.0)
            if (longitude != null) updates["longitude"] = longitude.coerceIn(-180.0, 180.0)
            if (!language.isNullOrBlank()) updates["language"] = language.trim().take(30)
            if (!currency.isNullOrBlank()) updates["currency"] = currency.trim().take(10)
            if (darkModeEnabled != null) updates["darkModeEnabled"] = darkModeEnabled
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDarkMode(uid: String, enabled: Boolean): Result<Unit> {
        val path = "users/$uid"
        return try {
            require(requireUserId() == uid)
            db.collection("users").document(uid).update(
                mapOf(
                    "darkModeEnabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleWishlistProduct(uid: String, productId: String, currentlyWishlisted: Boolean): Result<Unit> {
        val path = "users/$uid"
        return try {
            require(requireUserId() == uid)
            enforceRateLimit("wishlist_$productId", 300L)
            db.collection("users").document(uid).update(
                mapOf(
                    "wishlistProductIds" to if (currentlyWishlisted) {
                        FieldValue.arrayRemove(productId)
                    } else {
                        FieldValue.arrayUnion(productId)
                    },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeAllUsersAdmin(uid: String): Flow<List<UserProfile>> = flow {
        val path = "users"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { it.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    suspend fun toggleFollowStore(uid: String, storeId: String, currentlyFollowed: Boolean): Result<Unit> {
        val path = "users/$uid"
        return try {
            require(requireUserId() == uid)
            enforceRateLimit("follow_$storeId", 350L)
            val userRef = db.collection("users").document(uid)
            val storeRef = db.collection("stores").document(storeId)
            val delta = if (currentlyFollowed) -1L else 1L
            val batch = db.batch()
            batch.update(
                userRef,
                mapOf(
                    "followedStoreIds" to if (currentlyFollowed) FieldValue.arrayRemove(storeId) else FieldValue.arrayUnion(storeId),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                storeRef,
                mapOf(
                    "followerCount" to FieldValue.increment(delta),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- HOME BANNERS & DYNAMIC PLATFORM FEATURE CONFIG ---

    fun observeActiveHomeBanners(uid: String): Flow<List<HomeBanner>> = flow {
        val path = "homeBanners"
        emitAll(
            db.collection(path)
                .whereEqualTo("active", true)
                .snapshots()
                .map { it.toObjects(HomeBanner::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    fun observeAllHomeBannersAdmin(uid: String): Flow<List<HomeBanner>> = flow {
        val path = "homeBanners"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { it.toObjects(HomeBanner::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    suspend fun saveHomeBanner(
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
    ): Result<Unit> {
        val docRef = if (bannerId.isNullOrBlank()) {
            db.collection("homeBanners").document()
        } else {
            db.collection("homeBanners").document(bannerId)
        }
        val path = docRef.path
        return try {
            requireUserId()
            enforceRateLimit("saveBanner", 300L)
            val exists = !bannerId.isNullOrBlank() && docRef.get().await().exists()
            val safeAccent = if (accentHex.startsWith("#") && accentHex.length in 4..9) accentHex else "#FF6B35"
            val baseMap = mutableMapOf<String, Any?>(
                "title" to title.trim().ifBlank { "Featured Deal" }.take(100),
                "subtitle" to subtitle.trim().ifBlank { "Exclusive savings across ZENVIOCO" }.take(180),
                "badgeText" to badgeText.trim().ifBlank { "HOT DEAL" }.take(30),
                "ctaText" to ctaText.trim().ifBlank { "Shop Now" }.take(30),
                "imageKey" to imageKey.trim().ifBlank { "bazaar" }.take(60),
                "accentHex" to safeAccent,
                "targetCategorySlug" to targetCategorySlug?.trim()?.takeIf { it.isNotBlank() }?.take(60),
                "targetProductId" to targetProductId?.trim()?.takeIf { it.isNotBlank() }?.take(128),
                "sortOrder" to sortOrder.coerceIn(0L, 1000L),
                "active" to active,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (exists) {
                docRef.update(baseMap.filterValues { it != null }).await()
            } else {
                baseMap["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(baseMap.filterValues { it != null }).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteHomeBanner(bannerId: String): Result<Unit> {
        val path = "homeBanners/$bannerId"
        return try {
            requireUserId()
            db.collection("homeBanners").document(bannerId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeAppConfig(uid: String): Flow<AppFeatureConfig> = flow {
        val path = "appConfig/platform"
        emitAll(
            db.collection("appConfig").document("platform")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(AppFeatureConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: AppFeatureConfig()
                    } else {
                        AppFeatureConfig()
                    }
                }
                .logAndRethrow(OperationType.GET, path, uid)
        )
    }

    suspend fun saveAppConfig(config: AppFeatureConfig): Result<Unit> {
        val path = "appConfig/platform"
        return try {
            requireUserId()
            enforceRateLimit("saveAppConfig", 300L)
            val payload = mapOf(
                "dairySubscriptionsEnabled" to config.dairySubscriptionsEnabled,
                "localGroceryEnabled" to config.localGroceryEnabled,
                "nationalShippingEnabled" to config.nationalShippingEnabled,
                "under299StoreEnabled" to config.under299StoreEnabled,
                "sellerRegistrationEnabled" to config.sellerRegistrationEnabled,
                "internationalRadiusEnabled" to config.internationalRadiusEnabled,
                "expressDeliveryEnabled" to config.expressDeliveryEnabled,
                "parcelHubEnabled" to config.parcelHubEnabled,
                "whatsappResellEnabled" to config.whatsappResellEnabled,
                "visualSearchEnabled" to config.visualSearchEnabled,
                "defaultCommissionPercent" to config.defaultCommissionPercent.coerceIn(0.0, 50.0),
                "expressBasePayout" to config.expressBasePayout.coerceIn(0.0, 5000.0),
                "expressPerKmRate" to config.expressPerKmRate.coerceIn(0.0, 500.0),
                "hubPerParcelFee" to config.hubPerParcelFee.coerceIn(0.0, 500.0),
                "smallOrderMaxAmount" to config.smallOrderMaxAmount.coerceIn(0.0, 5000.0),
                "announcementText" to config.announcementText?.trim()?.takeIf { it.isNotBlank() }?.take(240),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("appConfig").document("platform").set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- CATEGORIES & COMMISSIONS ---

    fun observeActiveCategories(uid: String): Flow<List<MarketplaceCategory>> = flow {
        val path = "categories"
        emitAll(
            db.collection(path)
                .whereEqualTo("active", true)
                .snapshots()
                .map { it.toObjects(MarketplaceCategory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    fun observeAllCategoriesAdmin(uid: String): Flow<List<MarketplaceCategory>> = flow {
        val path = "categories"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { it.toObjects(MarketplaceCategory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    suspend fun saveCategory(
        slug: String,
        name: String,
        subcategories: List<String>,
        commissionType: String,
        commissionValue: Double,
        gstPercent: Double,
        requiresFssai: Boolean,
        sellingRules: String,
        active: Boolean
    ): Result<Unit> {
        val cleanSlug = slug.trim().lowercase(Locale.ROOT).replace(Regex("[^a-z0-9_\\-]"), "_").take(60)
        val path = "categories/$cleanSlug"
        return try {
            requireUserId()
            require(cleanSlug.isNotBlank()) { "Category slug required" }
            val ref = db.collection("categories").document(cleanSlug)
            val exists = ref.get().await().exists()
            val cleanedSubs = subcategories.map { it.trim() }.filter { it.isNotBlank() }.take(30)
            if (exists) {
                ref.update(
                    mapOf(
                        "name" to name.trim().take(80),
                        "subcategories" to cleanedSubs,
                        "commissionType" to if (commissionType == "fixed") "fixed" else "percentage",
                        "commissionValue" to commissionValue.coerceIn(0.0, 50000.0),
                        "gstPercent" to gstPercent.coerceIn(0.0, 40.0),
                        "requiresFssai" to requiresFssai,
                        "sellingRules" to sellingRules.trim().ifBlank { "Follow Indian e-commerce laws." }.take(500),
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "slug" to cleanSlug,
                        "name" to name.trim().take(80),
                        "subcategories" to cleanedSubs,
                        "commissionType" to if (commissionType == "fixed") "fixed" else "percentage",
                        "commissionValue" to commissionValue.coerceIn(0.0, 50000.0),
                        "gstPercent" to gstPercent.coerceIn(0.0, 40.0),
                        "requiresFssai" to requiresFssai,
                        "sellingRules" to sellingRules.trim().ifBlank { "Follow Indian e-commerce laws." }.take(500),
                        "active" to active,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- STORES & SELLER APPLICATIONS ---

    fun observeApprovedStores(uid: String): Flow<List<SellerStore>> = flow {
        val path = "stores"
        emitAll(
            db.collection(path)
                .whereEqualTo("status", "approved")
                .snapshots()
                .map { it.toObjects(SellerStore::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    fun observeMyStores(uid: String): Flow<List<SellerStore>> = flow {
        val path = "stores"
        emitAll(
            db.collection(path)
                .whereEqualTo("ownerId", uid)
                .snapshots()
                .map { it.toObjects(SellerStore::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    fun observeAllStoresAdmin(uid: String): Flow<List<SellerStore>> = flow {
        val path = "stores"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { it.toObjects(SellerStore::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    fun observeMySellerApplication(uid: String): Flow<SellerApplication?> = flow {
        val path = "sellerApplications/$uid"
        emitAll(
            db.collection("sellerApplications").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(SellerApplication::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .logAndRethrow(OperationType.GET, path, uid)
        )
    }

    fun observeAllApplicationsAdmin(uid: String): Flow<List<SellerApplication>> = flow {
        val path = "sellerApplications"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { it.toObjects(SellerApplication::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    suspend fun submitSellerRegistration(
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
        latitude: Double,
        longitude: Double,
        deliveryCharge: Double,
        minOrderValue: Double,
        deliveryRadiusKm: Long,
        deliveryScope: String,
        deliveryMethods: List<String>,
        isAdminAccount: Boolean
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val appPath = "sellerApplications/$uid"
        return try {
            val pins = serviceablePinCodes.map { it.trim() }.filter { it.length >= 4 }.take(20)
                .ifEmpty { listOf("000000") }
            val appRef = db.collection("sellerApplications").document(uid)
            val storeId = "store_$uid"
            val storeRef = db.collection("stores").document(storeId)
            val cleanSlug = storeName.trim().lowercase(Locale.ROOT)
                .replace(Regex("[^a-z0-9]+"), "-")
                .trim('-')
                .ifBlank { "seller-store" }
                .take(50) + "-" + uid.take(4).lowercase(Locale.ROOT)

            val initialStatus = if (isAdminAccount) "approved" else "pending"
            val hasFssai = !fssaiLicenseNumber.isNullOrBlank() && hygieneDeclared
            val safeScope = if (deliveryScope in ZenviocoConstants.DELIVERY_SCOPE_OPTIONS.map { it.first }) deliveryScope else "entire_city"

            val appPayload = mapOf(
                "applicantId" to uid,
                "sellerName" to sellerName.trim().take(80),
                "mobile" to mobile.trim().take(20),
                "email" to email.trim().take(120),
                "sellerType" to sellerType,
                "storeName" to storeName.trim().take(100),
                "storeCategory" to storeCategory,
                "privateAddress" to privateAddress.trim().take(250),
                "publicLocality" to publicLocality.trim().take(80),
                "city" to city.trim().take(60),
                "serviceablePinCodes" to pins,
                "identityDocNumber" to identityDocNumber.trim().take(40),
                "fssaiLicenseNumber" to fssaiLicenseNumber?.trim()?.takeIf { it.isNotBlank() }?.take(30),
                "bankAccountMasked" to bankAccountMasked.trim().take(30),
                "ifscCode" to ifscCode.trim().uppercase(Locale.ROOT).take(20),
                "hygieneDeclared" to hygieneDeclared,
                "status" to initialStatus,
                "adminNote" to if (isAdminAccount) "Auto-verified owner store" else null,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            val methods = deliveryMethods.take(8).ifEmpty { listOf("seller_self", "customer_pickup") }
            val isNational = safeScope == "all_india" || safeScope == "international" || methods.contains("india_post") || methods.contains("shiprocket")
            val storePayload = mapOf(
                "ownerId" to uid,
                "storeSlug" to cleanSlug,
                "storeName" to storeName.trim().take(100),
                "sellerType" to sellerType,
                "primaryCategory" to storeCategory,
                "description" to "Verified ${formatSellerTypeLabel(sellerType)} serving ${publicLocality.trim()}, ${city.trim()}.",
                "publicLocality" to publicLocality.trim().take(80),
                "city" to city.trim().take(60),
                "pinCode" to pins.first().take(12),
                "latitude" to latitude.coerceIn(-90.0, 90.0),
                "longitude" to longitude.coerceIn(-180.0, 180.0),
                "deliveryScope" to safeScope,
                "deliveryRadiusKm" to deliveryRadiusKm.coerceIn(1L, 100L),
                "deliveryCharge" to deliveryCharge.coerceIn(0.0, 5000.0),
                "minOrderValue" to minOrderValue.coerceIn(0.0, 100000.0),
                "estimatedDeliveryText" to if (methods.contains("seller_self")) "30-60 min Express / Same-Day" else "2-4 business days",
                "openingHours" to "7:00 AM - 9:00 PM",
                "deliveryMethods" to methods,
                "storePolicies" to "Transparent returns & freshness replacement. ₹0 listing fee store on ZENVIOCO.",
                "supportContactLabel" to "Zenvioco Store Support • ${publicLocality.trim()}",
                "ratingAvg" to 4.8,
                "ratingCount" to 0L,
                "followerCount" to 0L,
                "fssaiVerified" to (isAdminAccount && hasFssai),
                "sameDayDelivery" to methods.contains("seller_self"),
                "nationalShipping" to isNational,
                "pickupAvailable" to methods.contains("customer_pickup"),
                "subscriptionPlan" to "starter",
                "status" to initialStatus,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(appRef, appPayload)
            batch.set(storeRef, storePayload)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, appPath)
            Result.failure(e)
        }
    }

    suspend fun reviewSellerApplication(
        applicantId: String,
        approve: Boolean,
        verifyFssai: Boolean,
        adminNote: String
    ): Result<Unit> {
        val path = "sellerApplications/$applicantId"
        return try {
            requireUserId()
            val batch = db.batch()
            val appRef = db.collection("sellerApplications").document(applicantId)
            val storeRef = db.collection("stores").document("store_$applicantId")
            val newStatus = if (approve) "approved" else "rejected"
            batch.update(
                appRef,
                mapOf(
                    "status" to newStatus,
                    "adminNote" to adminNote.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val storeSnap = storeRef.get().await()
            if (storeSnap.exists()) {
                batch.update(
                    storeRef,
                    mapOf(
                        "status" to if (approve) "approved" else "suspended",
                        "fssaiVerified" to (approve && verifyFssai),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateStoreSettings(
        storeId: String,
        description: String,
        openingHours: String,
        deliveryScope: String,
        deliveryRadiusKm: Long,
        deliveryCharge: Double,
        minOrderValue: Double,
        deliveryMethods: List<String>,
        storePolicies: String
    ): Result<Unit> {
        val path = "stores/$storeId"
        return try {
            requireUserId()
            val methods = deliveryMethods.take(8).ifEmpty { listOf("seller_self") }
            val safeScope = if (deliveryScope in ZenviocoConstants.DELIVERY_SCOPE_OPTIONS.map { it.first }) deliveryScope else "entire_city"
            val isNational = safeScope == "all_india" || safeScope == "international" || methods.contains("india_post") || methods.contains("shiprocket")
            db.collection("stores").document(storeId).update(
                mapOf(
                    "description" to description.trim().ifBlank { "Local Zenvioco store" }.take(500),
                    "openingHours" to openingHours.trim().ifBlank { "8:00 AM - 9:00 PM" }.take(80),
                    "deliveryScope" to safeScope,
                    "deliveryRadiusKm" to deliveryRadiusKm.coerceIn(1L, 100L),
                    "deliveryCharge" to deliveryCharge.coerceIn(0.0, 5000.0),
                    "minOrderValue" to minOrderValue.coerceIn(0.0, 100000.0),
                    "deliveryMethods" to methods,
                    "sameDayDelivery" to methods.contains("seller_self"),
                    "nationalShipping" to isNational,
                    "pickupAvailable" to methods.contains("customer_pickup"),
                    "storePolicies" to storePolicies.trim().ifBlank { "Standard marketplace policy" }.take(400),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateStoreStatus(storeId: String, status: String, fssaiVerified: Boolean): Result<Unit> {
        val path = "stores/$storeId"
        return try {
            requireUserId()
            db.collection("stores").document(storeId).update(
                mapOf(
                    "status" to status,
                    "fssaiVerified" to fssaiVerified,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- PRODUCTS ---

    fun observeApprovedProducts(uid: String): Flow<List<Product>> = flow {
        val path = "products"
        emitAll(
            db.collection(path)
                .whereEqualTo("approvalStatus", "approved")
                .snapshots()
                .map { it.toObjects(Product::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    fun observeMyProducts(uid: String): Flow<List<Product>> = flow {
        val path = "products"
        emitAll(
            db.collection(path)
                .whereEqualTo("sellerId", uid)
                .snapshots()
                .map { it.toObjects(Product::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    fun observeAllProductsAdmin(uid: String): Flow<List<Product>> = flow {
        val path = "products"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { it.toObjects(Product::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    suspend fun addProduct(
        store: SellerStore,
        title: String,
        brand: String,
        categoryId: String,
        subcategory: String,
        description: String,
        sellerBasePrice: Double,
        commissionPercent: Double,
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
        dealTag: String?
    ): Result<Unit> {
        val docRef = db.collection("products").document()
        val path = docRef.path
        return try {
            val uid = requireUserId()
            val regulatedFood = isRegulatedFoodCategory(categoryId)
            if (regulatedFood && !store.fssaiVerified) {
                return Result.failure(
                    IllegalStateException("Food & dairy items require FSSAI verification on your store before publishing.")
                )
            }
            val cleanBase = sellerBasePrice.coerceIn(1.0, 10000000.0)
            val cleanPct = commissionPercent.coerceIn(0.0, 50.0)
            val customerPrice = calculateCustomerPrice(cleanBase, cleanPct)
            val safeMrp = max(customerPrice, mrp)
            val safeScope = if (deliveryScope in ZenviocoConstants.DELIVERY_SCOPE_OPTIONS.map { it.first }) deliveryScope else store.deliveryScope.ifBlank { "all_india" }
            val isNational = safeScope == "all_india" || safeScope == "international"
            val approval = if (store.status == "approved" && (!regulatedFood || store.fssaiVerified)) "approved" else "pending"
            val imageKey = when (categoryId) {
                "dairy" -> "dairy"
                "grocery", "fruits_vegetables" -> "grocery"
                "electronics", "mobile_products", "fashion" -> "electronics"
                else -> "bazaar"
            }
            val slots = when (categoryId) {
                "dairy" -> listOf("Morning (6:00 - 7:30 AM)", "Evening (5:30 - 7:00 PM)")
                "grocery", "fruits_vegetables" -> listOf("Morning/Evening Kirana Route", "Express 30-60 min")
                else -> listOf("Express 30-60 min (Same City)", "Standard / Parcel Hub")
            }
            val payload = mapOf(
                "storeId" to store.id,
                "sellerId" to uid,
                "storeName" to store.storeName.take(100),
                "city" to store.city.take(60),
                "latitude" to store.latitude,
                "longitude" to store.longitude,
                "title" to title.trim().take(140),
                "brand" to brand.trim().ifBlank { store.storeName }.take(80),
                "categoryId" to categoryId,
                "subcategory" to subcategory.trim().ifBlank { "General" }.take(80),
                "description" to description.trim().ifBlank { title.trim() }.take(600),
                "sellerBasePrice" to cleanBase,
                "platformCommissionPercent" to cleanPct,
                "price" to customerPrice,
                "mrp" to safeMrp.coerceIn(customerPrice, 10000000.0),
                "deliveryScope" to safeScope,
                "unitType" to if (unitType in ZenviocoConstants.UNITS) unitType else "piece",
                "unitQuantity" to unitQuantity.trim().ifBlank { "1 $unitType" }.take(40),
                "stockQuantity" to stockQuantity.coerceIn(0L, 1000000L),
                "condition" to condition,
                "regulatedFood" to regulatedFood,
                "fssaiInfo" to fssaiInfo?.trim()?.takeIf { it.isNotBlank() }?.take(250),
                "harvestOrPackInfo" to harvestOrPackInfo?.trim()?.takeIf { it.isNotBlank() }?.take(200),
                "milkType" to milkType?.trim()?.takeIf { it.isNotBlank() }?.take(40),
                "subscribableDairy" to (subscribableDairy && categoryId == "dairy"),
                "deliverySlots" to slots,
                "nationalShipping" to isNational,
                "organicVerified" to organicVerified,
                "dealTag" to dealTag?.trim()?.takeIf { it.isNotBlank() }?.take(40),
                "imageKey" to imageKey,
                "approvalStatus" to approval,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProductStockAndPrice(productId: String, price: Double, stockQuantity: Long): Result<Unit> {
        val path = "products/$productId"
        return try {
            requireUserId()
            val ref = db.collection("products").document(productId)
            val snap = ref.get().await()
            val currentMrp = snap.getDouble("mrp") ?: price
            ref.update(
                mapOf(
                    "price" to price.coerceIn(1.0, 10000000.0),
                    "mrp" to max(currentMrp, price),
                    "stockQuantity" to stockQuantity.coerceIn(0L, 1000000L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun moderateProduct(productId: String, approvalStatus: String): Result<Unit> {
        val path = "products/$productId"
        return try {
            requireUserId()
            db.collection("products").document(productId).update(
                mapOf(
                    "approvalStatus" to approvalStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateProductHighlights(
        productId: String,
        trending: Boolean,
        featured: Boolean,
        bestSeller: Boolean
    ): Result<Unit> {
        val path = "products/$productId"
        return try {
            requireUserId()
            db.collection("products").document(productId).update(
                mapOf(
                    "trending" to trending,
                    "featured" to featured,
                    "bestSeller" to bestSeller,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- MULTI-SELLER CART & CHECKOUT ---

    fun observeCartItems(uid: String): Flow<List<CartItem>> = flow {
        val path = "users/$uid/cartItems"
        emitAll(
            db.collection("users").document(uid).collection("cartItems")
                .snapshots()
                .map { it.toObjects(CartItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    suspend fun addToCart(
        uid: String,
        product: Product,
        store: SellerStore?,
        gstPercent: Double,
        quantityToAdd: Long = 1L
    ): Result<Unit> {
        val itemId = product.id
        val path = "users/$uid/cartItems/$itemId"
        return try {
            require(requireUserId() == uid)
            if (product.stockQuantity <= 0L) {
                return Result.failure(IllegalStateException("This product is currently out of stock."))
            }
            val ref = db.collection("users").document(uid).collection("cartItems").document(itemId)
            val existingSnap = ref.get().await()
            if (existingSnap.exists()) {
                val currentQty = existingSnap.getLong("quantity") ?: 1L
                val newQty = (currentQty + quantityToAdd).coerceAtMost(product.stockQuantity.coerceAtMost(100L))
                ref.update(
                    mapOf(
                        "quantity" to newQty,
                        "unitPrice" to product.price,
                        "deliveryFee" to (store?.deliveryCharge ?: 30.0),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val payload = mapOf(
                    "productId" to product.id,
                    "storeId" to product.storeId,
                    "sellerId" to product.sellerId,
                    "storeName" to product.storeName.take(100),
                    "productName" to product.title.take(140),
                    "categoryId" to product.categoryId,
                    "unitLabel" to product.unitQuantity.take(30),
                    "unitPrice" to product.price,
                    "sellerBasePrice" to product.effectiveBasePrice,
                    "quantity" to quantityToAdd.coerceIn(1L, product.stockQuantity.coerceAtMost(100L)),
                    "deliveryFee" to (store?.deliveryCharge ?: 25.0),
                    "minOrderValue" to (store?.minOrderValue ?: 0.0),
                    "taxPercent" to gstPercent.coerceIn(0.0, 40.0),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCartQuantity(uid: String, itemId: String, newQuantity: Long): Result<Unit> {
        val path = "users/$uid/cartItems/$itemId"
        return try {
            require(requireUserId() == uid)
            val ref = db.collection("users").document(uid).collection("cartItems").document(itemId)
            if (newQuantity <= 0L) {
                ref.delete().await()
            } else {
                ref.update(
                    mapOf(
                        "quantity" to newQuantity.coerceAtMost(100L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun placeMultiSellerCheckout(
        uid: String,
        buyerName: String,
        groups: List<SellerCartGroup>,
        deliveryModesByStore: Map<String, String>,
        deliverySlotsByStore: Map<String, String>,
        deliveryAddress: String,
        paymentMethod: String,
        appConfig: AppFeatureConfig,
        buyerLat: Double? = null,
        buyerLng: Double? = null,
        hubIdByStore: Map<String, String> = emptyMap()
    ): Result<Int> {
        val path = "orders"
        return try {
            require(requireUserId() == uid)
            require(groups.isNotEmpty()) { "Cart is empty" }
            require(deliveryAddress.trim().length >= 5) { "Please enter a valid delivery address." }

            val groupId = "ZNV_${System.currentTimeMillis()}"
            val batch = db.batch()
            val createdOrdersCount = groups.size

            for (group in groups) {
                val orderRef = db.collection("orders").document()
                val deliveryMode = deliveryModesByStore[group.storeId]
                    ?: if (group.smallOrderEligible) "customer_pickup" else "seller_self"
                val deliverySlot = deliverySlotsByStore[group.storeId] ?: when (deliveryMode) {
                    "express_instant" -> "⚡ Express 30-60 mins"
                    "customer_pickup" -> "Store Pickup (Ready in 20 mins)"
                    "batched_route" -> "Morning/Evening Milk & Kirana Route"
                    "parcel_hub" -> "Local Parcel Hub Dispatch"
                    else -> "Standard Delivery Slot"
                }
                val deliveryOtp = (1000 + Random.nextInt(9000)).toString()
                val pickupOtp = (1000 + Random.nextInt(9000)).toString()
                val isExpress = deliveryMode == "express_instant"
                val summary = group.items.joinToString(", ") { "${it.quantity}x ${it.productName} (${it.unitLabel})" }.take(400)
                val totalUnits = group.items.sumOf { it.quantity }.coerceAtLeast(1L)

                val riderPayout = calculateExpressRiderPayout(group.estimatedDistanceKm, appConfig)
                val effectiveDeliveryFee = when (deliveryMode) {
                    "customer_pickup" -> 0.0
                    "batched_route" -> 10.0
                    "express_instant" -> riderPayout
                    else -> group.deliveryFee
                }
                val finalTotal = (group.subtotal - group.discountAmount + group.taxAmount + effectiveDeliveryFee).coerceAtLeast(1.0)
                val primaryCategory = group.items.firstOrNull()?.categoryId ?: "other_categories"
                val courierDefault = when (deliveryMode) {
                    "express_instant" -> "ZENVIOCO Express Rider (30-60 min)"
                    "batched_route" -> "Morning/Evening Route Delivery"
                    "parcel_hub" -> "ZENVIOCO Local Parcel Hub"
                    "india_post" -> "India Post Speed Post"
                    "shiprocket" -> "Shiprocket Express"
                    "platform_partner" -> "Zenvioco Local Fleet"
                    "customer_pickup" -> "₹0 Self-Pickup at Store"
                    else -> "${group.storeName} Delivery"
                }

                val orderPayload = mapOf(
                    "orderGroupId" to groupId,
                    "buyerId" to uid,
                    "buyerName" to buyerName.trim().ifBlank { "Customer" }.take(80),
                    "sellerId" to group.sellerId,
                    "storeId" to group.storeId,
                    "storeName" to group.storeName.take(100),
                    "categoryId" to primaryCategory,
                    "itemsSummary" to summary,
                    "itemCount" to totalUnits,
                    "subtotal" to group.subtotal,
                    "deliveryFee" to effectiveDeliveryFee,
                    "discountAmount" to group.discountAmount,
                    "taxAmount" to group.taxAmount,
                    "commissionRate" to group.commissionRate,
                    "commissionAmount" to group.commissionAmount,
                    "sellerPayout" to group.sellerPayout,
                    "totalAmount" to finalTotal,
                    "deliveryMode" to deliveryMode,
                    "deliverySlot" to deliverySlot.take(80),
                    "deliveryAddress" to deliveryAddress.trim().take(250),
                    "deliveryOtp" to deliveryOtp,
                    "pickupOtp" to pickupOtp,
                    "expressDelivery" to isExpress,
                    "hubId" to hubIdByStore[group.storeId]?.takeIf { it.isNotBlank() },
                    "courierName" to courierDefault.take(80),
                    "paymentMethod" to paymentMethod.take(60),
                    "paymentStatus" to if (paymentMethod.contains("COD", ignoreCase = true)) "cod_due" else "authorized",
                    "status" to "placed",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                batch.set(orderRef, orderPayload)

                // Broadcast Uber-style live Express Job to online riders!
                if (isExpress) {
                    val jobRef = db.collection("expressJobs").document()
                    val jobPayload = mapOf(
                        "orderId" to orderRef.id,
                        "storeId" to group.storeId,
                        "storeName" to group.storeName.take(100),
                        "sellerId" to group.sellerId,
                        "buyerId" to uid,
                        "buyerName" to buyerName.trim().ifBlank { "Customer" }.take(80),
                        "pickupCity" to (group.store?.city?.ifBlank { "Local City" } ?: "Local City").take(60),
                        "pickupLocality" to (group.store?.publicLocality?.ifBlank { "Store Pickup" } ?: "Store Pickup").take(80),
                        "pickupLat" to (group.store?.latitude ?: 0.0),
                        "pickupLng" to (group.store?.longitude ?: 0.0),
                        "dropAddress" to deliveryAddress.trim().take(250),
                        "dropLat" to buyerLat,
                        "dropLng" to buyerLng,
                        "distanceKm" to group.estimatedDistanceKm.coerceIn(0.5, 50.0),
                        "riderPayout" to riderPayout,
                        "pickupOtp" to pickupOtp,
                        "deliveryOtp" to deliveryOtp,
                        "status" to "broadcasting",
                        "expiresAtEpochMs" to (System.currentTimeMillis() + 180_000L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                    batch.set(jobRef, jobPayload)
                }

                // Automated stock deduction + clear cart items
                for (item in group.items) {
                    val prodRef = db.collection("products").document(item.productId)
                    val prodSnap = prodRef.get().await()
                    val currentStock = prodSnap.getLong("stockQuantity") ?: 0L
                    if (currentStock > 0L) {
                        val nextStock = (currentStock - item.quantity).coerceAtLeast(0L)
                        if (nextStock < currentStock) {
                            batch.update(
                                prodRef,
                                mapOf(
                                    "stockQuantity" to nextStock,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }
                    val cartRef = db.collection("users").document(uid).collection("cartItems").document(item.id)
                    batch.delete(cartRef)
                }
            }

            batch.commit().await()
            Result.success(createdOrdersCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- ORDERS ---

    fun observeBuyerOrders(uid: String): Flow<List<MarketplaceOrder>> = flow {
        val path = "orders"
        emitAll(
            db.collection(path)
                .whereEqualTo("buyerId", uid)
                .snapshots()
                .map { it.toObjects(MarketplaceOrder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    fun observeSellerOrders(uid: String): Flow<List<MarketplaceOrder>> = flow {
        val path = "orders"
        emitAll(
            db.collection(path)
                .whereEqualTo("sellerId", uid)
                .snapshots()
                .map { it.toObjects(MarketplaceOrder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    fun observeAllOrdersAdmin(uid: String): Flow<List<MarketplaceOrder>> = flow {
        val path = "orders"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { it.toObjects(MarketplaceOrder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    suspend fun sellerUpdateOrder(
        orderId: String,
        newStatus: String,
        courierName: String? = null,
        trackingNumber: String? = null
    ): Result<Unit> {
        val path = "orders/$orderId"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "status" to newStatus,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!courierName.isNullOrBlank()) updates["courierName"] = courierName.trim().take(80)
            if (!trackingNumber.isNullOrBlank()) updates["trackingNumber"] = trackingNumber.trim().take(80)
            if (newStatus == "delivered") updates["paymentStatus"] = "paid"
            db.collection("orders").document(orderId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun buyerUpdateOrder(orderId: String, newStatus: String): Result<Unit> {
        val path = "orders/$orderId"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "status" to newStatus,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (newStatus == "cancelled") updates["paymentStatus"] = "refunded"
            if (newStatus == "delivered") updates["paymentStatus"] = "paid"
            db.collection("orders").document(orderId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- DAIRY & MILK SUBSCRIPTIONS ---

    fun observeBuyerSubscriptions(uid: String): Flow<List<DairySubscription>> = flow {
        val path = "dairySubscriptions"
        emitAll(
            db.collection(path)
                .whereEqualTo("buyerId", uid)
                .snapshots()
                .map { it.toObjects(DairySubscription::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    fun observeSellerSubscriptions(uid: String): Flow<List<DairySubscription>> = flow {
        val path = "dairySubscriptions"
        emitAll(
            db.collection(path)
                .whereEqualTo("sellerId", uid)
                .snapshots()
                .map { it.toObjects(DairySubscription::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    fun observeAllSubscriptionsAdmin(uid: String): Flow<List<DairySubscription>> = flow {
        val path = "dairySubscriptions"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { it.toObjects(DairySubscription::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    suspend fun createDairySubscription(
        uid: String,
        buyerName: String,
        product: Product,
        quantityMl: Long,
        planType: String,
        selectedWeekdays: List<String>,
        deliverySlot: String,
        deliveryAddress: String,
        consentAuthorized: Boolean
    ): Result<Unit> {
        val docRef = db.collection("dairySubscriptions").document()
        val path = docRef.path
        return try {
            require(requireUserId() == uid)
            require(consentAuthorized) { "Explicit payment authorization consent is required for recurring dairy billing." }
            require(deliveryAddress.trim().length >= 5) { "Delivery address is required." }

            val basePricePerLiter = if (product.unitType == "ml" && product.unitQuantity.contains("500")) {
                product.price * 2.0
            } else {
                product.price
            }
            val multiplier = if (planType == "morning_evening") 2.0 else 1.0
            val pricePerDelivery = ((basePricePerLiter * (quantityMl / 1000.0)) * multiplier).coerceAtLeast(10.0)

            val payload = mapOf(
                "buyerId" to uid,
                "buyerName" to buyerName.trim().ifBlank { "Customer" }.take(80),
                "sellerId" to product.sellerId,
                "storeId" to product.storeId,
                "storeName" to product.storeName.take(100),
                "productId" to product.id,
                "productName" to product.title.take(120),
                "milkType" to (product.milkType ?: product.subcategory).take(40),
                "quantityMl" to quantityMl.coerceIn(100L, 20000L),
                "pricePerDelivery" to pricePerDelivery,
                "planType" to planType,
                "selectedWeekdays" to selectedWeekdays.take(7),
                "deliverySlot" to deliverySlot.take(60),
                "deliveryAddress" to deliveryAddress.trim().take(250),
                "status" to "active",
                "deliveriesCompleted" to 0L,
                "pendingBalance" to 0.0,
                "consentAuthorized" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateBuyerSubscription(
        subscriptionId: String,
        status: String? = null,
        quantityMl: Long? = null,
        pricePerDelivery: Double? = null,
        deliveryAddress: String? = null,
        skipNextDate: String? = null,
        clearPendingBalance: Boolean = false
    ): Result<Unit> {
        val path = "dairySubscriptions/$subscriptionId"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            if (status != null) updates["status"] = status
            if (quantityMl != null) updates["quantityMl"] = quantityMl.coerceIn(100L, 20000L)
            if (pricePerDelivery != null) updates["pricePerDelivery"] = pricePerDelivery.coerceAtLeast(10.0)
            if (!deliveryAddress.isNullOrBlank()) updates["deliveryAddress"] = deliveryAddress.trim().take(250)
            if (!skipNextDate.isNullOrBlank()) updates["skipNextDate"] = skipNextDate.trim().take(30)
            if (clearPendingBalance) updates["pendingBalance"] = 0.0
            db.collection("dairySubscriptions").document(subscriptionId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun sellerConfirmMilkDelivery(subscription: DairySubscription): Result<Unit> {
        val path = "dairySubscriptions/${subscription.id}"
        return try {
            requireUserId()
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            db.collection("dairySubscriptions").document(subscription.id).update(
                mapOf(
                    "deliveriesCompleted" to FieldValue.increment(1L),
                    "pendingBalance" to (subscription.pendingBalance + subscription.pricePerDelivery),
                    "lastDeliveredDate" to today,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- REVIEWS & TRUST/SAFETY DISPUTES ---

    fun observeVisibleReviews(uid: String): Flow<List<StoreReview>> = flow {
        val path = "reviews"
        emitAll(
            db.collection(path)
                .whereEqualTo("visible", true)
                .snapshots()
                .map { it.toObjects(StoreReview::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    suspend fun submitStoreReview(
        uid: String,
        authorName: String,
        storeId: String,
        rating: Long,
        comment: String,
        verifiedPurchase: Boolean
    ): Result<Unit> {
        val docRef = db.collection("reviews").document()
        val path = docRef.path
        return try {
            require(requireUserId() == uid)
            val payload = mapOf(
                "authorId" to uid,
                "authorName" to authorName.trim().ifBlank { "Shopper" }.take(80),
                "storeId" to storeId,
                "rating" to rating.coerceIn(1L, 5L),
                "comment" to comment.trim().take(400),
                "verifiedPurchase" to verifiedPurchase,
                "visible" to true,
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeMyDisputes(uid: String): Flow<List<TrustDispute>> = flow {
        val path = "disputes"
        emitAll(
            db.collection(path)
                .whereEqualTo("reporterId", uid)
                .snapshots()
                .map { it.toObjects(TrustDispute::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    fun observeAllDisputesAdmin(uid: String): Flow<List<TrustDispute>> = flow {
        val path = "disputes"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { it.toObjects(TrustDispute::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    suspend fun submitDispute(
        uid: String,
        reporterName: String,
        targetStoreId: String?,
        orderId: String?,
        disputeType: String,
        description: String
    ): Result<Unit> {
        val docRef = db.collection("disputes").document()
        val path = docRef.path
        return try {
            require(requireUserId() == uid)
            val payload = mapOf(
                "reporterId" to uid,
                "reporterName" to reporterName.trim().ifBlank { "Shopper" }.take(80),
                "targetStoreId" to targetStoreId?.takeIf { it.isNotBlank() },
                "orderId" to orderId?.takeIf { it.isNotBlank() },
                "disputeType" to disputeType,
                "description" to description.trim().take(500),
                "status" to "open",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun resolveDispute(disputeId: String, status: String, resolutionNote: String): Result<Unit> {
        val path = "disputes/$disputeId"
        return try {
            requireUserId()
            db.collection("disputes").document(disputeId).update(
                mapOf(
                    "status" to status,
                    "resolutionNote" to resolutionNote.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- ADMIN STARTER CATALOG SEEDER (Writes Real Multi-Category Indian Marketplace Data to Firestore) ---

    suspend fun seedStarterMarketplaceCatalog(): Result<Unit> {
        val path = "stores"
        return try {
            val uid = requireUserId()
            val batch = db.batch()

            // 1. Seed all 9 main marketplace categories
            for (cat in ZenviocoConstants.DEFAULT_CATEGORIES) {
                val ref = db.collection("categories").document(cat.slug)
                batch.set(
                    ref,
                    mapOf(
                        "slug" to cat.slug,
                        "name" to cat.name,
                        "subcategories" to cat.subcategories,
                        "commissionType" to cat.commissionType,
                        "commissionValue" to cat.commissionValue,
                        "gstPercent" to cat.gstPercent,
                        "requiresFssai" to cat.requiresFssai,
                        "sellingRules" to cat.sellingRules,
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            // 2. Seed diverse verified Indian hyperlocal & national stores
            data class StoreSeed(
                val id: String, val slug: String, val name: String, val type: String,
                val cat: String, val desc: String, val locality: String, val city: String,
                val pin: String, val lat: Double, val lng: Double, val radius: Long,
                val deliveryFee: Double, val minOrder: Double, val eta: String, val hours: String,
                val methods: List<String>, val fssai: Boolean, val sameDay: Boolean,
                val national: Boolean, val pickup: Boolean, val rating: Double, val reviews: Long
            )

            val storeSeeds = listOf(
                StoreSeed(
                    "store_nandi_dairy", "nandi-farm-dairy", "Nandi Gir A2 Dairy Farm", "dairy_supplier",
                    "dairy", "Morning-milked A2 Cow & Buffalo milk in chilled glass bottles, kulhad curd, and fresh malai paneer.",
                    "Koramangala 4th Block", "Bengaluru", "560034", 12.9368, 77.6285, 8L,
                    0.0, 60.0, "Daily 6:00 AM & 6:00 PM slots", "5:30 AM - 8:30 PM",
                    listOf("seller_self", "customer_pickup"), true, true, false, true, 4.9, 248L
                ),
                StoreSeed(
                    "store_annapurna_kirana", "annapurna-kirana-bazaar", "Annapurna Kirana & Grains", "grocery_retailer",
                    "grocery", "Neighborhood staple store offering aged Basmati rice, chakki atta, cold-pressed oils & whole spices.",
                    "Indiranagar 100ft Rd", "Bengaluru", "560038", 12.9718, 77.6412, 10L,
                    25.0, 199.0, "Same day, 90 min - 2 hrs", "7:00 AM - 10:00 PM",
                    listOf("seller_self", "platform_partner", "customer_pickup"), true, true, false, true, 4.7, 184L
                ),
                StoreSeed(
                    "store_kisan_mandi", "sahyadri-kisan-collectives", "Sahyadri Kisan Direct Farm", "farmer",
                    "fruits_vegetables", "Harvested at dawn by local Karnataka & Maharashtra farmers. Zero middlemen, verified organic lots.",
                    "HSR Layout Sector 2", "Bengaluru", "560102", 12.9121, 77.6446, 15L,
                    20.0, 149.0, "Morning & Evening Farm Runs", "6:00 AM - 8:00 PM",
                    listOf("seller_self", "customer_pickup"), true, true, false, true, 4.8, 132L
                ),
                StoreSeed(
                    "store_deccan_tech", "deccan-mobile-hub", "Deccan Mobile & Tech Hub", "electronics_store",
                    "electronics", "Authorized smartphones, smartwatches, certified refurbished phones, original chargers & doorstep repair.",
                    "Jayanagar 4th Block", "Bengaluru", "560011", 12.9299, 77.5838, 20L,
                    49.0, 299.0, "Same-day city / 2-4d Pan-India", "10:00 AM - 9:00 PM",
                    listOf("seller_self", "platform_partner", "india_post", "shiprocket", "customer_pickup"), false, true, true, true, 4.6, 319L
                ),
                StoreSeed(
                    "store_jaipur_loom", "jaipur-handloom-house", "Jaipur Handloom & Craft House", "handmade_seller",
                    "fashion", "Block-printed cotton kurtas, handwoven sarees, leather totes & brass home decor shipped across India.",
                    "Malviya Nagar", "Jaipur", "302017", 26.8549, 75.8243, 20L,
                    60.0, 399.0, "3-5 days via India Post / Shiprocket", "10:00 AM - 8:00 PM",
                    listOf("india_post", "shiprocket", "manual_courier"), false, false, true, true, 4.9, 97L
                ),
                StoreSeed(
                    "store_prana_home", "prana-home-botanicals", "Prana Home & Ayurvedic Care", "home_business",
                    "beauty_personal_care", "Small-batch copper cookware, bamboo organizers, cold-pressed hair oils & Ayurvedic skincare.",
                    "Bandra West", "Mumbai", "400050", 19.0596, 72.8295, 12L,
                    40.0, 249.0, "Same-day Mumbai / 3-4d Pan-India", "9:30 AM - 8:30 PM",
                    listOf("platform_partner", "india_post", "shiprocket"), false, true, true, false, 4.8, 76L
                )
            )

            for (s in storeSeeds) {
                batch.set(
                    db.collection("stores").document(s.id),
                    mapOf(
                        "ownerId" to uid,
                        "storeSlug" to s.slug,
                        "storeName" to s.name,
                        "sellerType" to s.type,
                        "primaryCategory" to s.cat,
                        "description" to s.desc,
                        "publicLocality" to s.locality,
                        "city" to s.city,
                        "pinCode" to s.pin,
                        "latitude" to s.lat,
                        "longitude" to s.lng,
                        "deliveryRadiusKm" to s.radius,
                        "deliveryCharge" to s.deliveryFee,
                        "minOrderValue" to s.minOrder,
                        "estimatedDeliveryText" to s.eta,
                        "openingHours" to s.hours,
                        "deliveryMethods" to s.methods,
                        "storePolicies" to "Verified seller • Transparent returns & Zenvioco buyer protection.",
                        "supportContactLabel" to "Zenvioco Verified Store Desk • ${s.city}",
                        "ratingAvg" to s.rating,
                        "ratingCount" to s.reviews,
                        "followerCount" to (s.reviews * 2),
                        "fssaiVerified" to s.fssai,
                        "sameDayDelivery" to s.sameDay,
                        "nationalShipping" to s.national,
                        "pickupAvailable" to s.pickup,
                        "subscriptionPlan" to "growth",
                        "status" to "approved",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            // 3. Seed multi-category products across all stores
            data class ProductSeed(
                val id: String, val storeId: String, val storeName: String, val city: String,
                val lat: Double, val lng: Double, val title: String, val brand: String,
                val cat: String, val sub: String, val desc: String, val price: Double, val mrp: Double,
                val unit: String, val qtyLabel: String, val stock: Long, val cond: String,
                val regFood: Boolean, val fssaiInfo: String?, val harvest: String?, val milkType: String?,
                val subscribable: Boolean, val national: Boolean, val organic: Boolean,
                val deal: String?, val imgKey: String
            )

            val products = listOf(
                ProductSeed(
                    "prod_gir_milk", "store_nandi_dairy", "Nandi Gir A2 Dairy Farm", "Bengaluru", 12.9368, 77.6285,
                    "A2 Gir Cow Fresh Farm Milk", "Nandi Gir Farms", "dairy", "Cow Milk",
                    "Chilled at 4°C within 30 mins of milking. Zero preservatives, delivered in sealed glass bottles.",
                    84.0, 92.0, "L", "1 Liter", 140L, "fresh", true,
                    "FSSAI Reg #21224189001122 • Consume within 24 hrs • Store refrigerated at 4°C",
                    "Milked fresh daily at 4:30 AM", "Cow Milk", true, false, true, "Subscribe & Save", "dairy"
                ),
                ProductSeed(
                    "prod_buffalo_milk", "store_nandi_dairy", "Nandi Gir A2 Dairy Farm", "Bengaluru", 12.9368, 77.6285,
                    "Rich Murrah Buffalo Milk", "Nandi Gir Farms", "dairy", "Buffalo Milk",
                    "High-cream farm buffalo milk ideal for thick curd, kheer, and homemade malai.",
                    92.0, 98.0, "L", "1 Liter", 95L, "fresh", true,
                    "FSSAI Reg #21224189001122 • Boil before use • Keep chilled",
                    "Milked fresh at 4:45 AM", "Buffalo Milk", true, false, false, "Morning Slot", "dairy"
                ),
                ProductSeed(
                    "prod_malai_paneer", "store_nandi_dairy", "Nandi Gir A2 Dairy Farm", "Bengaluru", 12.9368, 77.6285,
                    "Soft Handcrafted Malai Paneer", "Nandi Gir Farms", "dairy", "Paneer",
                    "Freshly coagulated morning paneer cubes with rich creamy texture and zero starch.",
                    135.0, 150.0, "g", "250 g", 60L, "fresh", true,
                    "FSSAI Reg #21224189001122 • Best before 3 days refrigerated",
                    "Packed fresh today 6:00 AM", "Paneer", true, false, false, null, "dairy"
                ),
                ProductSeed(
                    "prod_bilona_ghee", "store_nandi_dairy", "Nandi Gir A2 Dairy Farm", "Bengaluru", 12.9368, 77.6285,
                    "Vedic Bilona A2 Desi Ghee", "Nandi Gir Farms", "dairy", "Ghee",
                    "Hand-churned curd bilona ghee in small batches with rich nutty aroma.",
                    890.0, 999.0, "ml", "500 ml", 42L, "fresh", true,
                    "FSSAI Reg #21224189001122 • Shelf life 9 months • Store cool & dry",
                    "Small-batch churned this week", "Ghee", false, true, true, "Artisanal", "dairy"
                ),
                ProductSeed(
                    "prod_basmati_5kg", "store_annapurna_kirana", "Annapurna Kirana & Grains", "Bengaluru", 12.9718, 77.6412,
                    "2-Year Aged Himalayan Basmati Rice", "Annapurna Select", "grocery", "Rice",
                    "Extra-long slender grains with rich aroma, ideal for biryani and pulao.",
                    680.0, 790.0, "kg", "5 kg", 85L, "new", true,
                    "FSSAI Lic #11223344000567 • Best before 12 months • Keep airtight",
                    "Packed Dec 2026 • Punjab Harvest", null, false, true, false, "14% Off", "grocery"
                ),
                ProductSeed(
                    "prod_toor_dal", "store_annapurna_kirana", "Annapurna Kirana & Grains", "Bengaluru", 12.9718, 77.6412,
                    "Unpolished Farm Toor Dal", "Annapurna Select", "grocery", "Pulses",
                    "Naturally dried, unpolished yellow pigeon peas with high protein and fast cooking.",
                    188.0, 215.0, "kg", "1 kg", 120L, "new", true,
                    "FSSAI Lic #11223344000567 • Best before 6 months",
                    "Fresh Mill Lot • Kalaburagi", null, false, false, true, "Local Deal", "grocery"
                ),
                ProductSeed(
                    "prod_farm_basket", "store_kisan_mandi", "Sahyadri Kisan Direct Farm", "Bengaluru", 12.9121, 77.6446,
                    "Seasonal Farm Vegetable Basket", "Sahyadri Farmers", "fruits_vegetables", "Fresh Vegetables",
                    "Curated daily harvest: country tomatoes, tender bhindi, palak, coriander, green chillies & ginger.",
                    249.0, 310.0, "box", "3 kg Basket", 50L, "fresh", true,
                    "FSSAI Farmer Collective #21225100998811 • Rinse before cooking",
                    "Harvested today 5:15 AM • Doddaballapur", null, false, false, true, "Farm Direct", "grocery"
                ),
                ProductSeed(
                    "prod_pomegranate", "store_kisan_mandi", "Sahyadri Kisan Direct Farm", "Bengaluru", 12.9121, 77.6446,
                    "Bhagwa Ruby Pomegranates", "Sahyadri Farmers", "fruits_vegetables", "Fresh Fruits",
                    "Sweet, deep-red soft-seeded Solapur pomegranates directly from orchard growers.",
                    195.0, 240.0, "kg", "1 kg", 75L, "fresh", true,
                    "FSSAI Farmer Collective #21225100998811 • Store cool",
                    "Orchard packed 18 hrs ago", null, false, false, true, "Fresh Harvest", "grocery"
                ),
                ProductSeed(
                    "prod_phone_5g", "store_deccan_tech", "Deccan Mobile & Tech Hub", "Bengaluru", 12.9299, 77.5838,
                    "Pixel 9a 5G (128 GB, Obsidian)", "Google", "mobile_products", "New Phones",
                    "Sealed Indian retail unit with 1-year manufacturer warranty, GST invoice & insured shipping.",
                    44999.0, 49999.0, "piece", "1 Unit", 18L, "new", false,
                    null, "Sealed Box • GST Invoice Included", null, false, true, false, "₹5000 Off", "electronics"
                ),
                ProductSeed(
                    "prod_refurb_watch", "store_deccan_tech", "Deccan Mobile & Tech Hub", "Bengaluru", 12.9299, 77.5838,
                    "Smartwatch Pro AMOLED (Refurbished Grade A)", "Deccan Certified", "electronics", "Smartwatches",
                    "32-point quality tested with 94% battery health, new silicone strap & 6-month store warranty.",
                    5499.0, 9999.0, "piece", "1 Unit", 12L, "refurbished", false,
                    null, "Certified Refurbished • 6m Warranty", null, false, true, false, "45% Off", "electronics"
                ),
                ProductSeed(
                    "prod_jaipur_tote", "store_jaipur_loom", "Jaipur Handloom & Craft House", "Jaipur", 26.8549, 75.8243,
                    "Handloom Terracotta Scarf & Leather Tote Set", "Jaipur Looms", "fashion", "Bags",
                    "Artisan-crafted vegetable-tanned leather tote paired with natural-dyed Bagru cotton stole.",
                    2290.0, 2950.0, "piece", "1 Set", 28L, "handmade", false,
                    null, "Handcrafted in Jaipur • Ships Pan-India", null, false, true, false, "Artisan Pick", "electronics"
                ),
                ProductSeed(
                    "prod_ayur_oil", "store_prana_home", "Prana Home & Ayurvedic Care", "Mumbai", 19.0596, 72.8295,
                    "Cold-Pressed Bhringraj & Amla Hair Oil", "Prana Botanicals", "beauty_personal_care", "Haircare",
                    "Traditional slow-infused herbal hair elixir in amber glass dropper bottle. Paraben-free.",
                    460.0, 550.0, "ml", "200 ml", 65L, "handmade", false,
                    null, "Small Batch • Best before 18 months", null, false, true, true, "Bestseller", "bazaar"
                ),
                ProductSeed(
                    "prod_fast_cable", "store_deccan_tech", "Deccan Mobile & Tech Hub", "Bengaluru", 12.9299, 77.5838,
                    "65W Braided USB-C Fast Charging Cable", "Deccan Tech", "mobile_products", "Cables",
                    "1.5m nylon-braided PD 65W cable tested for 10,000+ bends with 1-year replacement.",
                    95.0, 199.0, "piece", "1 Cable", 180L, "new", false,
                    null, "Sealed Retail Pack • Fast Ship", null, false, true, false, "Under ₹99", "electronics"
                ),
                ProductSeed(
                    "prod_tempered_glass", "store_deccan_tech", "Deccan Mobile & Tech Hub", "Bengaluru", 12.9299, 77.5838,
                    "9H Edge-to-Edge Anti-Glare Tempered Glass", "Deccan Shield", "mobile_products", "Tempered Glass",
                    "Oleophobic scratch-proof tempered glass protector with bubble-free applicator kit.",
                    149.0, 299.0, "piece", "Pack of 2", 210L, "new", false,
                    null, "Universal Models Available", null, false, true, false, "Under ₹199", "electronics"
                ),
                ProductSeed(
                    "prod_cotton_tee", "store_jaipur_loom", "Jaipur Handloom & Craft House", "Jaipur", 26.8549, 75.8243,
                    "Combed Cotton Everyday Crew Tee", "Jaipur Looms", "fashion", "Men's Clothing",
                    "Breathable 180 GSM bio-washed cotton t-shirt stitched for Indian summers.",
                    279.0, 499.0, "piece", "1 T-Shirt", 140L, "new", false,
                    null, "Bio-Washed 100% Cotton", null, false, true, false, "Under ₹299", "bazaar"
                ),
                ProductSeed(
                    "prod_masala_pack", "store_annapurna_kirana", "Annapurna Kirana & Grains", "Bengaluru", 12.9718, 77.6412,
                    "Stone-Ground Garam Masala & Haldi Combo", "Annapurna Select", "grocery", "Spices",
                    "Aromatic slow-roasted whole spices ground cold for maximum essential oil richness.",
                    89.0, 130.0, "packet", "200 g Combo", 160L, "new", true,
                    "FSSAI Lic #11223344000567 • Best before 9 months",
                    "Fresh Mill Batch", null, false, true, true, "Under ₹99", "grocery"
                )
            )

            val trendingIds = setOf("prod_phone_5g", "prod_refurb_watch", "prod_fast_cable", "prod_cotton_tee", "prod_gir_milk", "prod_jaipur_tote")
            val bestSellerIds = setOf("prod_gir_milk", "prod_basmati_5kg", "prod_ayur_oil", "prod_phone_5g", "prod_tempered_glass", "prod_masala_pack")

            for (p in products) {
                val slots = when (p.cat) {
                    "dairy" -> listOf("Morning (6:00 - 7:30 AM)", "Evening (5:30 - 7:00 PM)")
                    "grocery", "fruits_vegetables" -> listOf("Same Day (2-4 hrs)", "Tomorrow Morning")
                    else -> listOf("Local Express", "India Post Speed Post", "Shiprocket")
                }
                val customerPrice = calculateCustomerPrice(p.price, 2.5)
                val safeMrp = max(p.mrp, customerPrice)
                val scope = if (p.national) "all_india" else "entire_city"
                val payload = mapOf(
                    "storeId" to p.storeId,
                    "sellerId" to uid,
                    "storeName" to p.storeName,
                    "city" to p.city,
                    "latitude" to p.lat,
                    "longitude" to p.lng,
                    "title" to p.title,
                    "brand" to p.brand,
                    "categoryId" to p.cat,
                    "subcategory" to p.sub,
                    "description" to p.desc,
                    "sellerBasePrice" to p.price,
                    "platformCommissionPercent" to 2.5,
                    "price" to customerPrice,
                    "mrp" to safeMrp,
                    "deliveryScope" to scope,
                    "unitType" to p.unit,
                    "unitQuantity" to p.qtyLabel,
                    "stockQuantity" to p.stock,
                    "condition" to p.cond,
                    "regulatedFood" to p.regFood,
                    "fssaiInfo" to p.fssaiInfo,
                    "harvestOrPackInfo" to p.harvest,
                    "milkType" to p.milkType,
                    "subscribableDairy" to p.subscribable,
                    "deliverySlots" to slots,
                    "nationalShipping" to p.national,
                    "organicVerified" to p.organic,
                    "dealTag" to p.deal,
                    "imageKey" to p.imgKey,
                    "trending" to (p.id in trendingIds),
                    "featured" to (p.id in trendingIds || p.id in bestSellerIds),
                    "bestSeller" to (p.id in bestSellerIds),
                    "ratingAvg" to if (p.id in bestSellerIds) 4.8 else 4.6,
                    "approvalStatus" to "approved",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                batch.set(db.collection("products").document(p.id), payload)
            }

            // 4. Seed live Home Banner Carousel Slides
            for (b in ZenviocoConstants.DEFAULT_HOME_BANNERS) {
                val bannerPayload = mapOf(
                    "title" to b.title,
                    "subtitle" to b.subtitle,
                    "badgeText" to b.badgeText,
                    "ctaText" to b.ctaText,
                    "imageKey" to b.imageKey,
                    "accentHex" to b.accentHex,
                    "targetCategorySlug" to b.targetCategorySlug,
                    "sortOrder" to b.sortOrder,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                batch.set(db.collection("homeBanners").document(b.id), bannerPayload)
            }

            // 5. Seed default Dynamic Feature Flags & Rate Controller Config
            batch.set(
                db.collection("appConfig").document("platform"),
                mapOf(
                    "dairySubscriptionsEnabled" to true,
                    "localGroceryEnabled" to true,
                    "nationalShippingEnabled" to true,
                    "under299StoreEnabled" to true,
                    "sellerRegistrationEnabled" to true,
                    "internationalRadiusEnabled" to true,
                    "expressDeliveryEnabled" to true,
                    "parcelHubEnabled" to true,
                    "whatsappResellEnabled" to true,
                    "visualSearchEnabled" to true,
                    "defaultCommissionPercent" to 2.5,
                    "expressBasePayout" to 35.0,
                    "expressPerKmRate" to 10.0,
                    "hubPerParcelFee" to 18.0,
                    "smallOrderMaxAmount" to 149.0,
                    "announcementText" to "ZENVIOCO Live: ₹0 Seller Listing Fee • 2.5% Auto-Pricing • 30-Min Express Delivery!",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
