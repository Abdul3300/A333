const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_buyer_101";
const BOB_UID = "bob_seller_202";
const ADMIN_UID = "admin_owner_999";
const ADMIN_EMAIL = "qudabdul0@gmail.com";
const FORMER_NON_ADMIN_EMAIL = "aq779350@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const pastDate = (msAgo = 5000) => new Date(Date.now() - msAgo);

function validStorePayload(ownerId, overrides = {}) {
  const ts = pastDate(10000);
  return {
    ownerId,
    storeSlug: "nandi-dairy-1234",
    storeName: "Nandi Gir A2 Dairy",
    sellerType: "dairy_supplier",
    primaryCategory: "dairy",
    description: "Fresh morning farm milk",
    publicLocality: "Koramangala 4th Block",
    city: "Bengaluru",
    pinCode: "560034",
    latitude: 12.9368,
    longitude: 77.6285,
    deliveryRadiusKm: 10,
    deliveryCharge: 20,
    minOrderValue: 100,
    estimatedDeliveryText: "Morning 6-7:30 AM",
    openingHours: "5:30 AM - 8:30 PM",
    deliveryMethods: ["seller_self", "customer_pickup"],
    storePolicies: "Freshness guarantee",
    supportContactLabel: "Zenvioco Store Desk",
    ratingAvg: 4.8,
    ratingCount: 12,
    followerCount: 25,
    fssaiVerified: false,
    sameDayDelivery: true,
    nationalShipping: false,
    pickupAvailable: true,
    subscriptionPlan: "starter",
    status: "pending",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validProductPayload(storeId, sellerId, overrides = {}) {
  const ts = pastDate(8000);
  return {
    storeId,
    sellerId,
    storeName: "Nandi Gir A2 Dairy",
    city: "Bengaluru",
    latitude: 12.9368,
    longitude: 77.6285,
    title: "A2 Gir Cow Fresh Milk",
    brand: "Nandi Farms",
    categoryId: "dairy",
    subcategory: "Cow Milk",
    description: "Chilled glass-bottle farm milk",
    price: 84,
    mrp: 92,
    unitType: "L",
    unitQuantity: "1 Liter",
    stockQuantity: 100,
    condition: "fresh",
    regulatedFood: true,
    fssaiInfo: "FSSAI #21224189001122",
    harvestOrPackInfo: "Milked at 4:30 AM",
    milkType: "Cow Milk",
    subscribableDairy: true,
    deliverySlots: ["Morning (6:00 - 7:30 AM)"],
    nationalShipping: false,
    organicVerified: true,
    imageKey: "dairy",
    approvalStatus: "approved",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

// 1. Unauthenticated denial across all collections
test("Unauthenticated user cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("stores").where("status", "==", "approved").get());
  await assertFails(unauth.collection("products").where("approvalStatus", "==", "approved").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("orders").where("buyerId", "==", ALICE_UID).get());
});

// 2. Private User Profile & Scoped Multi-Seller Cart
test("User profile PII isolation & scoped cart CRUD", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Sharma",
      email: "alice@example.com",
      city: "Bengaluru",
      pinCode: "560034",
      locality: "Koramangala",
      savedAddress: "12th Main, Koramangala",
      latitude: 12.9352,
      longitude: 77.6245,
      radiusKm: 10,
      followedStoreIds: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Cross-user PII read MUST fail
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  // Future timestamp tampering MUST fail
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      city: "Mumbai",
      updatedAt: new Date(Date.now() + 120000),
    })
  );
  // Valid update of language, currency, international radius (-2), and wishlistProductIds
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      radiusKm: -2,
      language: "हिन्दी (Hindi)",
      currency: "USD",
      wishlistProductIds: ["prod_1", "prod_2"],
      updatedAt: pastDate(1500),
    })
  );

  // Shadow ghost field injection MUST fail
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(1000),
    })
  );

  // Valid cart item CRUD
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("cartItems").doc("prod_1").set({
      productId: "prod_1",
      storeId: "store_bob",
      sellerId: BOB_UID,
      storeName: "Nandi Dairy",
      productName: "A2 Milk",
      categoryId: "dairy",
      unitLabel: "1 L",
      unitPrice: 84,
      quantity: 2,
      deliveryFee: 0,
      minOrderValue: 60,
      taxPercent: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("cartItems").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("cartItems").get());
});

// 3. Red Team: Email Spoofing Test (unverified admin email rejected)
test("Admin access requires verified email; spoofed unverified admin email is rejected", async () => {
  const spoofedAdmin = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const realAdmin = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const ts = pastDate(4000);

  const catPayload = {
    slug: "organic_spices",
    name: "Organic Spices",
    subcategories: ["Turmeric", "Cardamom"],
    commissionType: "percentage",
    commissionValue: 4,
    gstPercent: 5,
    requiresFssai: true,
    sellingRules: "FSSAI required",
    active: true,
    createdAt: ts,
    updatedAt: ts,
  };

  const formerEmailCtx = testEnv.authenticatedContext("other_uid", {
    email: FORMER_NON_ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await assertFails(spoofedAdmin.collection("categories").doc("organic_spices").set(catPayload));
  await assertFails(formerEmailCtx.collection("categories").doc("organic_spices").set(catPayload));
  await assertSucceeds(realAdmin.collection("categories").doc("organic_spices").set(catPayload));
  // Active categories list query matches Kotlin client
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(alice.collection("categories").where("active", "==", true).get());
  // Unfiltered categories query by non-admin fails
  await assertFails(alice.collection("categories").get());
});

// 3b. Super Admin Home Banners & Dynamic Feature Config
test("Super Admin controls Home Banners and Dynamic Feature Flags; non-admins are read-only", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const formerEmail = testEnv.authenticatedContext("former_uid", {
    email: FORMER_NON_ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const admin = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const ts = pastDate(4000);

  const bannerPayload = {
    title: "Mega Tech & Mobile Fest",
    subtitle: "Up to 45% off 5G smartphones and smartwatches",
    badgeText: "HOT DEALS",
    ctaText: "Shop Electronics",
    imageKey: "electronics",
    accentHex: "#FF6B35",
    targetCategorySlug: "mobile_products",
    sortOrder: 0,
    active: true,
    createdAt: ts,
    updatedAt: ts,
  };

  // Non-admin & former email CANNOT create banners or modify appConfig
  await assertFails(alice.collection("homeBanners").doc("b1").set(bannerPayload));
  await assertFails(formerEmail.collection("homeBanners").doc("b1").set(bannerPayload));
  await assertSucceeds(admin.collection("homeBanners").doc("b1").set(bannerPayload));

  // Regular user can list active banners, NOT unfiltered banners
  await assertSucceeds(alice.collection("homeBanners").where("active", "==", true).get());
  await assertFails(alice.collection("homeBanners").get());
  // Super Admin can list all banners and update/delete
  await assertSucceeds(admin.collection("homeBanners").get());
  await assertSucceeds(
    admin.collection("homeBanners").doc("b1").update({
      sortOrder: 2,
      active: false,
      updatedAt: pastDate(1000),
    })
  );

  const configPayload = {
    dairySubscriptionsEnabled: true,
    localGroceryEnabled: true,
    nationalShippingEnabled: true,
    under299StoreEnabled: false,
    sellerRegistrationEnabled: true,
    internationalRadiusEnabled: true,
    announcementText: "Flash Sale Live!",
    updatedAt: ts,
  };
  await assertFails(alice.collection("appConfig").doc("platform").set(configPayload));
  await assertFails(formerEmail.collection("appConfig").doc("platform").set(configPayload));
  await assertSucceeds(admin.collection("appConfig").doc("platform").set(configPayload));
  // Signed-in shoppers can read /appConfig/platform
  await assertSucceeds(alice.collection("appConfig").doc("platform").get());
});

// 4. Seller Application PII Isolation & FSSAI Food Safety Product Gate
test("Seller application isolates residential PII and blocks unverified regulated food publishing", async () => {
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const admin = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const ts = pastDate(5000);

  await assertSucceeds(
    bob.collection("sellerApplications").doc(BOB_UID).set({
      applicantId: BOB_UID,
      sellerName: "Bob Gowda",
      mobile: "9876543210",
      email: "bob@farm.in",
      sellerType: "dairy_supplier",
      storeName: "Nandi Gir A2 Dairy",
      storeCategory: "dairy",
      privateAddress: "House 42, Private Lane, Bengaluru",
      publicLocality: "Koramangala 4th Block",
      city: "Bengaluru",
      serviceablePinCodes: ["560034"],
      identityDocNumber: "PAN-XXXX1234X",
      fssaiLicenseNumber: "21224189001122",
      bankAccountMasked: "XXXX8942",
      ifscCode: "SBIN0001234",
      hygieneDeclared: true,
      status: "pending",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Buyer Alice CANNOT read Bob's private residential address / KYC application
  await assertFails(alice.collection("sellerApplications").doc(BOB_UID).get());
  // Bob cannot self-approve his own application
  await assertFails(
    bob.collection("sellerApplications").doc(BOB_UID).update({
      status: "approved",
      updatedAt: pastDate(1000),
    })
  );

  // Bob creates pending store (cannot self-verify FSSAI or self-approve)
  await assertFails(bob.collection("stores").doc("store_bob").set(validStorePayload(BOB_UID, { status: "approved" })));
  await assertSucceeds(bob.collection("stores").doc("store_bob").set(validStorePayload(BOB_UID)));

  // Unverified store CANNOT publish regulated food as approved
  await assertFails(
    bob.collection("products").doc("prod_milk").set(validProductPayload("store_bob", BOB_UID, { approvalStatus: "approved" }))
  );

  // Admin approves store AND verifies FSSAI
  await assertSucceeds(
    admin.collection("stores").doc("store_bob").update({
      status: "approved",
      fssaiVerified: true,
      updatedAt: pastDate(1000),
    })
  );

  // Now FSSAI-verified store CAN publish regulated dairy product as approved
  await assertSucceeds(
    bob.collection("products").doc("prod_milk").set(validProductPayload("store_bob", BOB_UID, { approvalStatus: "approved" }))
  );

  // Client aligned queries succeed; unfiltered queries fail for non-admin
  await assertSucceeds(alice.collection("stores").where("status", "==", "approved").get());
  await assertFails(alice.collection("stores").get());
  await assertSucceeds(alice.collection("products").where("approvalStatus", "==", "approved").get());
  await assertFails(alice.collection("products").get());
});

// 5. Orders Terminal Lock, Dairy Subscription Explicit Consent & Disputes
test("Orders, Dairy Subscriptions consent gate, and Trust Disputes enforce isolation and state locks", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const admin = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const ts = pastDate(8000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("stores").doc("store_bob").set(
      validStorePayload(BOB_UID, { status: "approved", fssaiVerified: true })
    );
  });

  // Order creation by buyer Alice
  await assertSucceeds(
    alice.collection("orders").doc("ord_1").set({
      orderGroupId: "ZNV_1001",
      buyerId: ALICE_UID,
      buyerName: "Alice",
      sellerId: BOB_UID,
      storeId: "store_bob",
      storeName: "Nandi Gir A2 Dairy",
      categoryId: "dairy",
      itemsSummary: "2x A2 Milk (1 L)",
      itemCount: 2,
      subtotal: 168,
      deliveryFee: 0,
      discountAmount: 0,
      taxAmount: 0,
      commissionRate: 4,
      commissionAmount: 8,
      sellerPayout: 160,
      totalAmount: 168,
      deliveryMode: "seller_self",
      deliverySlot: "Morning 6-7:30 AM",
      deliveryAddress: "12th Main, Koramangala, Bengaluru",
      deliveryOtp: "4821",
      courierName: "Nandi Rider",
      paymentMethod: "UPI Authorized",
      paymentStatus: "authorized",
      status: "placed",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Seller updates order to delivered; then terminal state lock blocks further seller edits
  await assertSucceeds(bob.collection("orders").doc("ord_1").update({ status: "delivered", paymentStatus: "paid", updatedAt: pastDate(2000) }));
  await assertFails(bob.collection("orders").doc("ord_1").update({ status: "cancelled", updatedAt: pastDate(1000) }));

  // Dairy subscription REJECTED without explicit consentAuthorized == true
  const baseSub = {
    buyerId: ALICE_UID,
    buyerName: "Alice",
    sellerId: BOB_UID,
    storeId: "store_bob",
    storeName: "Nandi Gir A2 Dairy",
    productId: "prod_milk",
    productName: "A2 Gir Cow Milk",
    milkType: "Cow Milk",
    quantityMl: 1000,
    pricePerDelivery: 84,
    planType: "daily",
    selectedWeekdays: [],
    deliverySlot: "Morning (6:00 - 7:30 AM)",
    deliveryAddress: "12th Main, Koramangala, Bengaluru",
    status: "active",
    deliveriesCompleted: 0,
    pendingBalance: 0,
    consentAuthorized: false,
    createdAt: ts,
    updatedAt: ts,
  };
  await assertFails(alice.collection("dairySubscriptions").doc("sub_1").set(baseSub));
  await assertSucceeds(alice.collection("dairySubscriptions").doc("sub_1").set({ ...baseSub, consentAuthorized: true }));
  // Seller confirms daily milk delivery
  await assertSucceeds(
    bob.collection("dairySubscriptions").doc("sub_1").update({
      deliveriesCompleted: 1,
      pendingBalance: 84,
      lastDeliveredDate: "2026-12-07",
      updatedAt: pastDate(1000),
    })
  );

  // Trust & Safety Dispute: Buyer opens, non-admin cannot resolve, Admin resolves
  await assertSucceeds(
    alice.collection("disputes").doc("disp_1").set({
      reporterId: ALICE_UID,
      reporterName: "Alice",
      targetStoreId: "store_bob",
      orderId: "ord_1",
      disputeType: "food_safety",
      description: "Seal appeared loose on bottle.",
      status: "open",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(alice.collection("disputes").doc("disp_1").update({ status: "resolved", updatedAt: pastDate(500) }));
  await assertSucceeds(
    admin.collection("disputes").doc("disp_1").update({
      status: "resolved",
      resolutionNote: "Replacement issued & seller audited.",
      updatedAt: pastDate(500),
    })
  );
});

// 6. GPS-Clean User Profile (empty city/pin allowed) & Dark Mode toggle
test("GPS-clean user profile allows empty city/pin and darkModeEnabled toggle", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastDate(5000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Traveler",
      email: "alice@example.com",
      country: "",
      city: "",
      pinCode: "",
      locality: null,
      savedAddress: null,
      latitude: null,
      longitude: null,
      radiusKm: -1,
      language: "English",
      currency: "INR",
      darkModeEnabled: false,
      followedStoreIds: [],
      wishlistProductIds: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      darkModeEnabled: true,
      country: "India",
      city: "Jaipur",
      pinCode: "302017",
      latitude: 26.8549,
      longitude: 75.8243,
      updatedAt: pastDate(1000),
    })
  );
});

// 7. Express Delivery Partners & First-Rider-Wins Concurrency Lock
test("Delivery partner self-approval is blocked; approved rider claims Express job first-come-first-served", async () => {
  const rider1 = testEnv.authenticatedContext("rider_one").firestore();
  const rider2 = testEnv.authenticatedContext("rider_two").firestore();
  const buyer = testEnv.authenticatedContext(ALICE_UID).firestore();
  const admin = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const ts = pastDate(6000);

  // Rider cannot self-approve
  await assertFails(
    rider1.collection("deliveryPartners").doc("rider_one").set({
      userId: "rider_one",
      name: "Ravi Rider",
      phone: "9876543210",
      vehicleType: "Bike",
      city: "Jaipur",
      online: false,
      walletBalance: 0,
      completedDeliveries: 0,
      approvalStatus: "approved",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Rider registers as pending
  await assertSucceeds(
    rider1.collection("deliveryPartners").doc("rider_one").set({
      userId: "rider_one",
      name: "Ravi Rider",
      phone: "9876543210",
      vehicleType: "Bike",
      city: "Jaipur",
      online: false,
      walletBalance: 0,
      completedDeliveries: 0,
      approvalStatus: "pending",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Super Admin approves rider1
  await assertSucceeds(
    admin.collection("deliveryPartners").doc("rider_one").update({
      approvalStatus: "approved",
      updatedAt: pastDate(4000),
    })
  );

  // Rider toggles Online
  await assertSucceeds(
    rider1.collection("deliveryPartners").doc("rider_one").update({
      online: true,
      updatedAt: pastDate(3500),
    })
  );

  // Buyer creates broadcasting Express Job
  await assertSucceeds(
    buyer.collection("expressJobs").doc("job_1").set({
      orderId: "ord_exp_1",
      storeId: "store_1",
      storeName: "Quick Kirana",
      sellerId: BOB_UID,
      buyerId: ALICE_UID,
      buyerName: "Alice",
      pickupCity: "Jaipur",
      pickupLocality: "Malviya Nagar",
      pickupLat: 26.8549,
      pickupLng: 75.8243,
      dropAddress: "22 Bapu Nagar, Jaipur 302015",
      distanceKm: 3.5,
      riderPayout: 70,
      pickupOtp: "1234",
      deliveryOtp: "5678",
      status: "broadcasting",
      riderId: null,
      riderName: null,
      expiresAtEpochMs: Date.now() + 180000,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Rider 1 claims broadcasting job (first rider wins)
  await assertSucceeds(
    rider1.collection("expressJobs").doc("job_1").update({
      status: "accepted",
      riderId: "rider_one",
      riderName: "Ravi Rider",
      updatedAt: pastDate(2500),
    })
  );

  // Rider 2 CANNOT steal already-accepted job
  await assertFails(
    rider2.collection("expressJobs").doc("job_1").update({
      status: "accepted",
      riderId: "rider_two",
      riderName: "Second Rider",
      updatedAt: pastDate(2000),
    })
  );

  // Rider 1 progresses accepted -> picked_up -> delivered
  await assertSucceeds(
    rider1.collection("expressJobs").doc("job_1").update({
      status: "picked_up",
      updatedAt: pastDate(1500),
    })
  );
  await assertSucceeds(
    rider1.collection("expressJobs").doc("job_1").update({
      status: "delivered",
      updatedAt: pastDate(1000),
    })
  );
});

// 8. Local Parcel Hubs, Hub Parcels & WhatsApp Resell Links
test("Parcel Hubs, Hub Parcels, and WhatsApp Resell Links enforce strict ownership and admin approvals", async () => {
  const hubOp = testEnv.authenticatedContext("hub_op_1").firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const admin = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const ts = pastDate(5000);

  // Hub operator cannot self-approve
  await assertFails(
    hubOp.collection("parcelHubs").doc("hub_op_1").set({
      ownerId: "hub_op_1",
      hubName: "Central Parcel Hub",
      operatorName: "Karan",
      mobile: "9988776655",
      city: "Pune",
      pinCode: "411038",
      locality: "Kothrud",
      address: "Shop 12, Paud Road, Pune",
      walletBalance: 0,
      parcelsHandled: 0,
      approvalStatus: "approved",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Hub operator applies as pending
  await assertSucceeds(
    hubOp.collection("parcelHubs").doc("hub_op_1").set({
      ownerId: "hub_op_1",
      hubName: "Central Parcel Hub",
      operatorName: "Karan",
      mobile: "9988776655",
      city: "Pune",
      pinCode: "411038",
      locality: "Kothrud",
      address: "Shop 12, Paud Road, Pune",
      walletBalance: 0,
      parcelsHandled: 0,
      approvalStatus: "pending",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Admin approves Parcel Hub
  await assertSucceeds(
    admin.collection("parcelHubs").doc("hub_op_1").update({
      approvalStatus: "approved",
      updatedAt: pastDate(3000),
    })
  );

  // Hub operator logs incoming parcel & dispatches
  await assertSucceeds(
    hubOp.collection("hubParcels").doc("hp_1").set({
      hubId: "hub_op_1",
      hubOwnerId: "hub_op_1",
      orderId: "ORD-901",
      trackingCode: "ZNV1234567",
      sellerStoreName: "Pune Electronics",
      destinationCity: "Mumbai",
      routeLabel: "Mumbai Express Bag",
      handlingFee: 18,
      status: "received",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(alice.collection("hubParcels").doc("hp_1").get());
  await assertSucceeds(
    hubOp.collection("hubParcels").doc("hp_1").update({
      status: "dispatched",
      updatedAt: pastDate(1000),
    })
  );

  // WhatsApp Resell Link create & isolation
  await assertSucceeds(
    alice.collection("resellLinks").doc("resell_1").set({
      resellerId: ALICE_UID,
      resellerName: "Alice",
      productId: "prod_1",
      productTitle: "Wireless Earbuds",
      baseCustomerPrice: 499,
      resellerMargin: 100,
      finalSharedPrice: 599,
      shareCode: "ZNV-ABCD12",
      status: "shared",
      createdAt: ts,
    })
  );
  await assertSucceeds(alice.collection("resellLinks").where("resellerId", "==", ALICE_UID).get());
  await assertFails(hubOp.collection("resellLinks").doc("resell_1").get());
});

