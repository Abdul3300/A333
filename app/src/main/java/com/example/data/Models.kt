package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val phone: String? = null,
    val country: String = "",
    val city: String = "",
    val pinCode: String = "",
    val locality: String? = null,
    val savedAddress: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val radiusKm: Long = -1L, // 1, 3, 5, 10, 20, 0 = Entire City, -1 = All India, -2 = International
    val language: String = "English",
    val currency: String = "INR",
    val darkModeEnabled: Boolean = false,
    val followedStoreIds: List<String> = emptyList(),
    val wishlistProductIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val hasDetectedLocation: Boolean
        get() = city.isNotBlank() || (latitude != null && longitude != null)
}

@Keep
@IgnoreExtraProperties
data class CartItem(
    @DocumentId val id: String = "",
    val productId: String = "",
    val storeId: String = "",
    val sellerId: String = "",
    val storeName: String = "",
    val productName: String = "",
    val categoryId: String = "",
    val unitLabel: String = "piece",
    val unitPrice: Double = 0.0,
    val sellerBasePrice: Double = 0.0,
    val quantity: Long = 1L,
    val deliveryFee: Double = 0.0,
    val minOrderValue: Double = 0.0,
    val taxPercent: Double = 5.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MarketplaceCategory(
    @DocumentId val id: String = "",
    val slug: String = "",
    val name: String = "",
    val subcategories: List<String> = emptyList(),
    val commissionType: String = "percentage",
    val commissionValue: Double = 2.5,
    val gstPercent: Double = 5.0,
    val requiresFssai: Boolean = false,
    val sellingRules: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SellerApplication(
    @DocumentId val id: String = "",
    val applicantId: String = "",
    val sellerName: String = "",
    val mobile: String = "",
    val email: String = "",
    val sellerType: String = "local_shop",
    val storeName: String = "",
    val storeCategory: String = "grocery",
    val privateAddress: String = "",
    val publicLocality: String = "",
    val city: String = "",
    val serviceablePinCodes: List<String> = emptyList(),
    val identityDocNumber: String = "",
    val fssaiLicenseNumber: String? = null,
    val bankAccountMasked: String = "",
    val ifscCode: String = "",
    val hygieneDeclared: Boolean = false,
    val status: String = "pending",
    val adminNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SellerStore(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val storeSlug: String = "",
    val storeName: String = "",
    val sellerType: String = "local_shop",
    val primaryCategory: String = "grocery",
    val description: String = "",
    val publicLocality: String = "",
    val city: String = "",
    val pinCode: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val deliveryScope: String = "entire_city", // within_3km | within_10km | entire_city | all_india | international
    val deliveryRadiusKm: Long = 10L,
    val deliveryCharge: Double = 25.0,
    val minOrderValue: Double = 0.0,
    val estimatedDeliveryText: String = "Same day, 2-4 hrs",
    val openingHours: String = "7:00 AM - 9:30 PM",
    val deliveryMethods: List<String> = listOf("seller_self", "customer_pickup"),
    val storePolicies: String = "7-day return for non-perishables; instant replacement on spoiled fresh items.",
    val supportContactLabel: String = "In-app Zenvioco Store Support",
    val ratingAvg: Double = 4.6,
    val ratingCount: Long = 0L,
    val followerCount: Long = 0L,
    val fssaiVerified: Boolean = false,
    val sameDayDelivery: Boolean = false,
    val nationalShipping: Boolean = false,
    val pickupAvailable: Boolean = true,
    val subscriptionPlan: String = "starter",
    val status: String = "pending",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val storeId: String = "",
    val sellerId: String = "",
    val storeName: String = "",
    val city: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val title: String = "",
    val brand: String = "",
    val categoryId: String = "grocery",
    val subcategory: String = "Daily Essentials",
    val description: String = "",
    val sellerBasePrice: Double = 0.0,
    val platformCommissionPercent: Double = 2.5,
    val price: Double = 0.0,
    val mrp: Double = 0.0,
    val deliveryScope: String = "all_india", // within_3km | within_10km | entire_city | all_india | international
    val unitType: String = "piece",
    val unitQuantity: String = "1 piece",
    val stockQuantity: Long = 0L,
    val condition: String = "new",
    val regulatedFood: Boolean = false,
    val fssaiInfo: String? = null,
    val harvestOrPackInfo: String? = null,
    val milkType: String? = null,
    val subscribableDairy: Boolean = false,
    val deliverySlots: List<String> = emptyList(),
    val nationalShipping: Boolean = false,
    val organicVerified: Boolean = false,
    val dealTag: String? = null,
    val imageKey: String = "bazaar",
    val trending: Boolean = false,
    val featured: Boolean = false,
    val bestSeller: Boolean = false,
    val ratingAvg: Double = 4.6,
    val approvalStatus: String = "pending",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val effectiveBasePrice: Double
        get() = if (sellerBasePrice > 0.0) sellerBasePrice else round((price / (1.0 + platformCommissionPercent / 100.0)) * 100.0) / 100.0
}

@Keep
@IgnoreExtraProperties
data class MarketplaceOrder(
    @DocumentId val id: String = "",
    val orderGroupId: String = "",
    val buyerId: String = "",
    val buyerName: String = "",
    val sellerId: String = "",
    val storeId: String = "",
    val storeName: String = "",
    val categoryId: String = "",
    val itemsSummary: String = "",
    val itemCount: Long = 1L,
    val subtotal: Double = 0.0,
    val deliveryFee: Double = 0.0,
    val discountAmount: Double = 0.0,
    val taxAmount: Double = 0.0,
    val commissionRate: Double = 2.5,
    val commissionAmount: Double = 0.0,
    val sellerPayout: Double = 0.0,
    val totalAmount: Double = 0.0,
    val deliveryMode: String = "seller_self",
    val deliverySlot: String = "Standard Slot",
    val deliveryAddress: String = "",
    val deliveryOtp: String = "0000",
    val pickupOtp: String? = null,
    val expressDelivery: Boolean = false,
    val hubId: String? = null,
    val resellerId: String? = null,
    val resellerMargin: Double = 0.0,
    val courierName: String? = null,
    val trackingNumber: String? = null,
    val paymentMethod: String = "UPI Authorized",
    val paymentStatus: String = "authorized",
    val status: String = "placed",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DairySubscription(
    @DocumentId val id: String = "",
    val buyerId: String = "",
    val buyerName: String = "",
    val sellerId: String = "",
    val storeId: String = "",
    val storeName: String = "",
    val productId: String = "",
    val productName: String = "",
    val milkType: String = "Cow Milk",
    val quantityMl: Long = 500L,
    val pricePerDelivery: Double = 0.0,
    val planType: String = "daily",
    val selectedWeekdays: List<String> = emptyList(),
    val deliverySlot: String = "Morning (6:00 - 7:30 AM)",
    val deliveryAddress: String = "",
    val status: String = "active",
    val skipNextDate: String? = null,
    val deliveriesCompleted: Long = 0L,
    val pendingBalance: Double = 0.0,
    val consentAuthorized: Boolean = false,
    val lastDeliveredDate: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StoreReview(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val storeId: String = "",
    val rating: Long = 5L,
    val comment: String = "",
    val verifiedPurchase: Boolean = false,
    val visible: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TrustDispute(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val reporterName: String = "",
    val targetStoreId: String? = null,
    val orderId: String? = null,
    val disputeType: String = "order_issue",
    val description: String = "",
    val status: String = "open",
    val resolutionNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class HomeBanner(
    @DocumentId val id: String = "",
    val title: String = "",
    val subtitle: String = "",
    val badgeText: String = "FEATURED",
    val ctaText: String = "Shop Now",
    val imageKey: String = "bazaar",
    val accentHex: String = "#1D4ED8",
    val targetCategorySlug: String? = null,
    val targetProductId: String? = null,
    val sortOrder: Long = 0L,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppFeatureConfig(
    @DocumentId val id: String = "platform",
    val dairySubscriptionsEnabled: Boolean = true,
    val localGroceryEnabled: Boolean = true,
    val nationalShippingEnabled: Boolean = true,
    val under299StoreEnabled: Boolean = true,
    val sellerRegistrationEnabled: Boolean = true,
    val internationalRadiusEnabled: Boolean = true,
    val expressDeliveryEnabled: Boolean = true,
    val parcelHubEnabled: Boolean = true,
    val whatsappResellEnabled: Boolean = true,
    val visualSearchEnabled: Boolean = true,
    val defaultCommissionPercent: Double = 2.5,
    val expressBasePayout: Double = 35.0,
    val expressPerKmRate: Double = 10.0,
    val hubPerParcelFee: Double = 18.0,
    val smallOrderMaxAmount: Double = 149.0,
    val announcementText: String? = "ZENVIOCO Live: 0% Seller Listing Fee • 30-Min Express Delivery • Scan & Search with AI!",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DeliveryPartner(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val phone: String = "",
    val vehicleType: String = "Bike",
    val city: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val online: Boolean = false,
    val walletBalance: Double = 0.0,
    val completedDeliveries: Long = 0L,
    val approvalStatus: String = "pending", // pending | approved | suspended
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ExpressJob(
    @DocumentId val id: String = "",
    val orderId: String = "",
    val storeId: String = "",
    val storeName: String = "",
    val sellerId: String = "",
    val buyerId: String = "",
    val buyerName: String = "",
    val pickupCity: String = "",
    val pickupLocality: String = "",
    val pickupLat: Double = 0.0,
    val pickupLng: Double = 0.0,
    val dropAddress: String = "",
    val dropLat: Double? = null,
    val dropLng: Double? = null,
    val distanceKm: Double = 2.5,
    val riderPayout: Double = 60.0,
    val pickupOtp: String = "0000",
    val deliveryOtp: String = "0000",
    val status: String = "broadcasting", // broadcasting | accepted | picked_up | delivered | cancelled
    val riderId: String? = null,
    val riderName: String? = null,
    val expiresAtEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ParcelHub(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val hubName: String = "",
    val operatorName: String = "",
    val mobile: String = "",
    val city: String = "",
    val pinCode: String = "",
    val locality: String = "",
    val address: String = "",
    val walletBalance: Double = 0.0,
    val parcelsHandled: Long = 0L,
    val approvalStatus: String = "pending", // pending | approved | suspended
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class HubParcel(
    @DocumentId val id: String = "",
    val hubId: String = "",
    val hubOwnerId: String = "",
    val orderId: String = "",
    val trackingCode: String = "",
    val sellerStoreName: String = "",
    val destinationCity: String = "",
    val routeLabel: String = "",
    val handlingFee: Double = 18.0,
    val status: String = "received", // received | sorted | dispatched | delivered
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ResellLink(
    @DocumentId val id: String = "",
    val resellerId: String = "",
    val resellerName: String = "",
    val productId: String = "",
    val productTitle: String = "",
    val baseCustomerPrice: Double = 0.0,
    val resellerMargin: Double = 0.0,
    val finalSharedPrice: Double = 0.0,
    val shareCode: String = "",
    val status: String = "shared", // shared | ordered | settled
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class CityCoordinateOption(
    val country: String,
    val city: String,
    val locality: String,
    val pinCode: String,
    val latitude: Double,
    val longitude: Double
)

data class SellerCartGroup(
    val storeId: String,
    val sellerId: String,
    val storeName: String,
    val store: SellerStore?,
    val items: List<CartItem>,
    val subtotal: Double,
    val deliveryFee: Double,
    val discountAmount: Double,
    val taxAmount: Double,
    val commissionRate: Double,
    val commissionAmount: Double,
    val sellerPayout: Double,
    val totalAmount: Double,
    val minOrderMet: Boolean,
    val smallOrderEligible: Boolean = false,
    val sameCityForExpress: Boolean = false,
    val estimatedDistanceKm: Double = 3.0
)

object ZenviocoConstants {
    const val BOOTSTRAPPED_ADMIN_EMAIL = "qudabdul0@gmail.com"
    const val DEFAULT_COMMISSION_PERCENT = 2.5

    val RADIUS_OPTIONS: List<Pair<Long, String>> = listOf(
        1L to "1 KM",
        3L to "3 KM",
        5L to "5 KM",
        10L to "10 KM",
        20L to "20 KM",
        0L to "Entire City",
        -1L to "All India",
        -2L to "International"
    )

    val DELIVERY_SCOPE_OPTIONS: List<Pair<String, String>> = listOf(
        "within_3km" to "Within 3 KM",
        "within_10km" to "Within 10 KM",
        "entire_city" to "Entire City",
        "all_india" to "All India (National)",
        "international" to "International (Global)"
    )

    val VEHICLE_TYPES: List<String> = listOf("Bike", "Scooter", "EV Scooter", "Cycle", "Auto")

    val LANGUAGE_OPTIONS: List<String> = listOf(
        "English",
        "हिन्दी (Hindi)",
        "தமிழ் (Tamil)",
        "తెలుగు (Telugu)",
        "ಕನ್ನಡ (Kannada)",
        "मराठी (Marathi)"
    )

    val CURRENCY_OPTIONS: List<Pair<String, String>> = listOf(
        "INR" to "INR (₹)",
        "USD" to "USD ($)"
    )

    val DEFAULT_HOME_BANNERS: List<HomeBanner> = listOf(
        HomeBanner(
            id = "banner_mega_electronics",
            title = "Mega Tech & 5G Mobile Fest",
            subtitle = "Up to 45% off smartphones, smartwatches, verified used phones & instant repairs",
            badgeText = "HOT DEALS",
            ctaText = "Shop Electronics",
            imageKey = "electronics",
            accentHex = "#1D4ED8",
            targetCategorySlug = "mobile_products",
            sortOrder = 0L,
            active = true
        ),
        HomeBanner(
            id = "banner_under_299",
            title = "Under ₹99 • ₹199 • ₹299 Store",
            subtitle = "Everyday steals with transparent pricing + WhatsApp Resell & Earn margins",
            badgeText = "BUDGET STEALS",
            ctaText = "Explore Deals",
            imageKey = "bazaar",
            accentHex = "#F97316",
            targetCategorySlug = "fashion",
            sortOrder = 1L,
            active = true
        ),
        HomeBanner(
            id = "banner_fresh_farm",
            title = "Daily Kirana & Farm Harvest",
            subtitle = "₹0 self-pickup or morning/evening route delivery on local daily essentials",
            badgeText = "KIRANA DIRECT",
            ctaText = "Shop Grocery",
            imageKey = "grocery",
            accentHex = "#059669",
            targetCategorySlug = "grocery",
            sortOrder = 2L,
            active = true
        ),
        HomeBanner(
            id = "banner_morning_dairy",
            title = "6 AM Pure A2 Milk & Dairy",
            subtitle = "Chilled doorstep morning/evening milk plans — pause or skip any day",
            badgeText = "DAILY DAIRY",
            ctaText = "Start Plan",
            imageKey = "dairy",
            accentHex = "#0EA5E9",
            targetCategorySlug = "dairy",
            sortOrder = 3L,
            active = true
        )
    )

    // Optional quick-pick directory for manual selection ONLY (never auto-defaulted)
    val MANUAL_CITY_DIRECTORY: List<CityCoordinateOption> = listOf(
        CityCoordinateOption("India", "Mumbai", "Bandra West", "400050", 19.0596, 72.8295),
        CityCoordinateOption("India", "New Delhi", "Connaught Place", "110001", 28.6315, 77.2167),
        CityCoordinateOption("India", "Hyderabad", "Jubilee Hills", "500033", 17.4326, 78.4071),
        CityCoordinateOption("India", "Pune", "Kothrud", "411038", 18.5074, 73.8077),
        CityCoordinateOption("India", "Chennai", "Adyar", "600020", 13.0012, 80.2565),
        CityCoordinateOption("India", "Kolkata", "Salt Lake", "700091", 22.5867, 88.4171),
        CityCoordinateOption("India", "Jaipur", "Malviya Nagar", "302017", 26.8549, 75.8243),
        CityCoordinateOption("India", "Ahmedabad", "Navrangpura", "380009", 23.0365, 72.5611),
        CityCoordinateOption("India", "Lucknow", "Gomti Nagar", "226010", 26.8467, 80.9462),
        CityCoordinateOption("India", "Patna", "Boring Road", "800001", 25.6127, 85.1180),
        CityCoordinateOption("UAE", "Dubai", "Downtown", "00000", 25.2048, 55.2708),
        CityCoordinateOption("United Kingdom", "London", "Westminster", "SW1A", 51.5072, -0.1276)
    )

    val SELLER_TYPES: List<Pair<String, String>> = listOf(
        "individual" to "Individual Seller",
        "local_shop" to "Local Shop Owner",
        "grocery_retailer" to "Grocery / Kirana Store",
        "dairy_supplier" to "Dairy Supplier",
        "farmer" to "Farmer / Agri Producer",
        "clothing_store" to "Clothing & Fashion Store",
        "electronics_store" to "Electronics & Mobile Store",
        "home_business" to "Home-Based Business",
        "handmade_seller" to "Handmade / Artisan Seller",
        "used_product_seller" to "Used Phone & Repair Store"
    )

    val DELIVERY_MODES: List<Pair<String, String>> = listOf(
        "express_instant" to "⚡ Express Instant (30-60 mins)",
        "customer_pickup" to "₹0 Customer Self-Pickup",
        "batched_route" to "Morning/Evening Milk & Kirana Route",
        "seller_self" to "Seller Standard Delivery",
        "parcel_hub" to "Local Parcel Hub Dispatch",
        "platform_partner" to "Zenvioco Local Partner",
        "india_post" to "India Post Speed Post",
        "shiprocket" to "Shiprocket National",
        "manual_courier" to "Courier Tracking"
    )

    val UNITS: List<String> = listOf("g", "kg", "ml", "L", "piece", "packet", "box")

    val DAIRY_PLAN_TYPES: List<Pair<String, String>> = listOf(
        "daily" to "Daily",
        "morning" to "Morning Only",
        "evening" to "Evening Only",
        "morning_evening" to "Morning & Evening",
        "weekdays" to "Selected Weekdays",
        "weekly" to "Weekly",
        "monthly" to "Monthly"
    )

    val DISPUTE_TYPES: List<Pair<String, String>> = listOf(
        "order_issue" to "Order / Delivery Issue",
        "food_safety" to "Food Safety / FSSAI Complaint",
        "counterfeit" to "Counterfeit Product Report",
        "fraud" to "Suspected Seller Fraud",
        "prohibited_product" to "Prohibited Item Report",
        "refund_request" to "Cancellation / Refund Dispute"
    )

    val DEFAULT_CATEGORIES: List<MarketplaceCategory> = listOf(
        MarketplaceCategory(
            id = "electronics",
            slug = "electronics",
            name = "Electronics",
            subcategories = listOf(
                "Smartphones", "Laptops", "Tablets", "Televisions",
                "Accessories", "Smartwatches", "Cameras", "Electronic Gadgets"
            ),
            commissionType = "percentage",
            commissionValue = 2.5,
            gstPercent = 18.0,
            requiresFssai = false,
            sellingRules = "BIS-certified or genuine branded electronics only. Serial/IMEI transparency required.",
            active = true
        ),
        MarketplaceCategory(
            id = "mobile_products",
            slug = "mobile_products",
            name = "Mobile & Repair",
            subcategories = listOf(
                "New Phones", "Used Phones", "Refurbished Phones", "Mobile Covers",
                "Tempered Glass", "Chargers", "Cables", "Repair Services"
            ),
            commissionType = "percentage",
            commissionValue = 2.5,
            gstPercent = 18.0,
            requiresFssai = false,
            sellingRules = "Disclose battery health, warranty & condition accurately for used/refurbished devices.",
            active = true
        ),
        MarketplaceCategory(
            id = "grocery",
            slug = "grocery",
            name = "Grocery",
            subcategories = listOf(
                "Rice", "Wheat Flour", "Pulses", "Cooking Oil",
                "Sugar", "Spices", "Packaged Foods", "Daily Essentials"
            ),
            commissionType = "percentage",
            commissionValue = 2.5,
            gstPercent = 5.0,
            requiresFssai = true,
            sellingRules = "Valid FSSAI registration, net weight per unit, MRP, and expiry date mandatory.",
            active = true
        ),
        MarketplaceCategory(
            id = "dairy",
            slug = "dairy",
            name = "Dairy",
            subcategories = listOf(
                "Cow Milk", "Buffalo Milk", "Toned Milk", "Curd",
                "Paneer", "Butter", "Ghee", "Other Dairy Products"
            ),
            commissionType = "percentage",
            commissionValue = 2.5,
            gstPercent = 0.0,
            requiresFssai = true,
            sellingRules = "FSSAI verification & cold-chain hygiene declaration required before publishing dairy items.",
            active = true
        ),
        MarketplaceCategory(
            id = "fruits_vegetables",
            slug = "fruits_vegetables",
            name = "Fruits & Veg",
            subcategories = listOf(
                "Fresh Fruits", "Fresh Vegetables", "Seasonal Products",
                "Farm Produce", "Verified Organic"
            ),
            commissionType = "percentage",
            commissionValue = 2.5,
            gstPercent = 0.0,
            requiresFssai = true,
            sellingRules = "Harvest/packing freshness info required. Organic tag requires verified certification.",
            active = true
        ),
        MarketplaceCategory(
            id = "fashion",
            slug = "fashion",
            name = "Fashion",
            subcategories = listOf(
                "Men's Clothing", "Women's Clothing", "Children's Clothing",
                "Shoes", "Bags", "Accessories"
            ),
            commissionType = "percentage",
            commissionValue = 2.5,
            gstPercent = 12.0,
            requiresFssai = false,
            sellingRules = "No counterfeit luxury items. Accurate sizing and return policy mandatory.",
            active = true
        ),
        MarketplaceCategory(
            id = "home_kitchen",
            slug = "home_kitchen",
            name = "Home & Kitchen",
            subcategories = listOf(
                "Furniture", "Kitchen Products", "Home Decoration",
                "Cleaning Products", "Storage Products", "Household Essentials"
            ),
            commissionType = "percentage",
            commissionValue = 2.5,
            gstPercent = 12.0,
            requiresFssai = false,
            sellingRules = "Dimensions, material safety, and assembly terms must be clearly stated.",
            active = true
        ),
        MarketplaceCategory(
            id = "beauty_personal_care",
            slug = "beauty_personal_care",
            name = "Beauty",
            subcategories = listOf(
                "Skincare", "Haircare", "Beauty Products", "Personal Care"
            ),
            commissionType = "percentage",
            commissionValue = 2.5,
            gstPercent = 18.0,
            requiresFssai = false,
            sellingRules = "Batch expiry, ingredient disclosure, and sealed original packaging required.",
            active = true
        ),
        MarketplaceCategory(
            id = "other_categories",
            slug = "other_categories",
            name = "More",
            subcategories = listOf(
                "Books", "Stationery", "Sports Products", "Toys", "Baby Products",
                "Pet Supplies", "Handicrafts", "Local Handmade", "Second-Hand Goods",
                "Professional Services"
            ),
            commissionType = "percentage",
            commissionValue = 2.5,
            gstPercent = 12.0,
            requiresFssai = false,
            sellingRules = "Only legally permitted items. Prohibited weapons, counterfeits, or restricted items banned.",
            active = true
        )
    )
}

fun calculateCustomerPrice(sellerBasePrice: Double, commissionPercent: Double = ZenviocoConstants.DEFAULT_COMMISSION_PERCENT): Double {
    val cleanBase = sellerBasePrice.coerceAtLeast(1.0)
    val cleanPct = commissionPercent.coerceIn(0.0, 50.0)
    return round(cleanBase * (1.0 + cleanPct / 100.0) * 100.0) / 100.0
}

fun calculateDiscountPercent(sellingPrice: Double, mrp: Double): Int {
    if (mrp <= sellingPrice || mrp <= 0.0) return 0
    return round(((mrp - sellingPrice) / mrp) * 100.0).toInt().coerceIn(1, 99)
}

fun calculateExpressRiderPayout(distanceKm: Double, config: AppFeatureConfig): Double {
    val km = distanceKm.coerceIn(0.5, 40.0)
    return round((config.expressBasePayout + km * config.expressPerKmRate)).coerceAtLeast(30.0)
}

fun formatDeliveryScopeLabel(scope: String): String =
    ZenviocoConstants.DELIVERY_SCOPE_OPTIONS.firstOrNull { it.first == scope }?.second ?: "All India"

fun deliveryEligibilityReason(profile: UserProfile?, product: Product): String? {
    val scope = product.deliveryScope.ifBlank { if (product.nationalShipping) "all_india" else "entire_city" }
    if (scope == "international") return null
    if (scope == "all_india" || product.nationalShipping) {
        val country = profile?.country?.trim().orEmpty()
        if (country.isBlank() || country.equals("India", ignoreCase = true) || country.equals("Detected Region", ignoreCase = true)) {
            return null
        }
        return "Ships within India only (current region: $country)"
    }
    if (profile == null || !profile.hasDetectedLocation) {
        return null // Allow browsing before GPS resolves; validated cleanly once location is set
    }
    val userLat = profile.latitude
    val userLng = profile.longitude
    val hasCoords = userLat != null && userLng != null && (product.latitude != 0.0 || product.longitude != 0.0)
    val distKm = if (hasCoords) haversineKm(userLat!!, userLng!!, product.latitude, product.longitude) else null

    return when (scope) {
        "within_3km" -> {
            if (distKm != null && distKm > 3.0) {
                "Seller delivers within 3 KM of ${product.city} only (${String.format(Locale.US, "%.1f", distKm)} km away)"
            } else if (distKm == null && profile.city.isNotBlank() && !profile.city.equals(product.city, ignoreCase = true)) {
                "Seller delivers within 3 KM of ${product.city} only"
            } else null
        }
        "within_10km" -> {
            if (distKm != null && distKm > 10.0) {
                "Seller delivers within 10 KM of ${product.city} only (${String.format(Locale.US, "%.1f", distKm)} km away)"
            } else if (distKm == null && profile.city.isNotBlank() && !profile.city.equals(product.city, ignoreCase = true)) {
                "Seller delivers within 10 KM of ${product.city} only"
            } else null
        }
        "entire_city" -> {
            val sameCity = profile.city.isNotBlank() && profile.city.equals(product.city, ignoreCase = true)
            val nearCity = distKm != null && distKm <= 35.0
            if (!sameCity && !nearCity) {
                "Seller delivers within ${product.city} city only"
            } else null
        }
        else -> null
    }
}

fun formatInr(amount: Double, currency: String = "INR"): String {
    if (currency.equals("USD", ignoreCase = true)) {
        val usd = amount / 84.0
        val formatter = NumberFormat.getCurrencyInstance(Locale.US)
        formatter.maximumFractionDigits = 2
        return formatter.format(usd)
    }
    val formatter = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("en-IN"))
    formatter.maximumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
    return formatter.format(amount)
}

fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val r = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = sin(dLat / 2).pow(2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
    return 2 * r * atan2(sqrt(a), sqrt(1 - a))
}

fun formatDeliveryModeLabel(mode: String): String =
    ZenviocoConstants.DELIVERY_MODES.firstOrNull { it.first == mode }?.second ?: mode

fun formatSellerTypeLabel(type: String): String =
    ZenviocoConstants.SELLER_TYPES.firstOrNull { it.first == type }?.second ?: type

fun isRegulatedFoodCategory(categoryId: String): Boolean =
    categoryId in setOf("grocery", "dairy", "fruits_vegetables")
