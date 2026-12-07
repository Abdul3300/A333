package com.example.data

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
import kotlin.random.Random

class LogisticsAndGrowthRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Please sign in with Google first.")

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

    // --- DELIVERY PARTNER (UBER-STYLE EXPRESS RIDERS) ---

    fun observeMyDeliveryPartner(uid: String): Flow<DeliveryPartner?> = flow {
        val path = "deliveryPartners/$uid"
        emitAll(
            db.collection("deliveryPartners").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(DeliveryPartner::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .logAndRethrow(OperationType.GET, path, uid)
        )
    }

    fun observeAllDeliveryPartnersAdmin(uid: String): Flow<List<DeliveryPartner>> = flow {
        val path = "deliveryPartners"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { it.toObjects(DeliveryPartner::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    suspend fun registerDeliveryPartner(
        name: String,
        phone: String,
        vehicleType: String,
        city: String,
        latitude: Double?,
        longitude: Double?,
        isAdminAccount: Boolean
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val path = "deliveryPartners/$uid"
        return try {
            val safeVehicle = if (vehicleType in ZenviocoConstants.VEHICLE_TYPES) vehicleType else "Bike"
            val payload = mapOf(
                "userId" to uid,
                "name" to name.trim().ifBlank { "Delivery Partner" }.take(80),
                "phone" to phone.trim().take(20),
                "vehicleType" to safeVehicle,
                "city" to city.trim().ifBlank { "Local Area" }.take(60),
                "latitude" to latitude?.coerceIn(-90.0, 90.0),
                "longitude" to longitude?.coerceIn(-180.0, 180.0),
                "online" to isAdminAccount,
                "walletBalance" to 0.0,
                "completedDeliveries" to 0L,
                "approvalStatus" to if (isAdminAccount) "approved" else "pending",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("deliveryPartners").document(uid).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun setRiderOnlineStatus(online: Boolean, city: String? = null, lat: Double? = null, lng: Double? = null): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val path = "deliveryPartners/$uid"
        return try {
            val updates = mutableMapOf<String, Any>(
                "online" to online,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!city.isNullOrBlank()) updates["city"] = city.trim().take(60)
            if (lat != null) updates["latitude"] = lat.coerceIn(-90.0, 90.0)
            if (lng != null) updates["longitude"] = lng.coerceIn(-180.0, 180.0)
            db.collection("deliveryPartners").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateDeliveryPartnerStatus(partnerId: String, approvalStatus: String): Result<Unit> {
        val path = "deliveryPartners/$partnerId"
        return try {
            requireUserId()
            db.collection("deliveryPartners").document(partnerId).update(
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

    // --- EXPRESS JOBS (LIVE UBER-STYLE BROADCAST + FIRST-RIDER-ACCEPTS) ---

    fun observeBroadcastingExpressJobs(uid: String): Flow<List<ExpressJob>> = flow {
        val path = "expressJobs"
        emitAll(
            db.collection(path)
                .whereEqualTo("status", "broadcasting")
                .snapshots()
                .map { it.toObjects(ExpressJob::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    fun observeMyRiderExpressJobs(uid: String): Flow<List<ExpressJob>> = flow {
        val path = "expressJobs"
        emitAll(
            db.collection(path)
                .whereEqualTo("riderId", uid)
                .snapshots()
                .map { it.toObjects(ExpressJob::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    fun observeBuyerExpressJobs(uid: String): Flow<List<ExpressJob>> = flow {
        val path = "expressJobs"
        emitAll(
            db.collection(path)
                .whereEqualTo("buyerId", uid)
                .snapshots()
                .map { it.toObjects(ExpressJob::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    suspend fun acceptExpressJob(jobId: String, riderName: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val path = "expressJobs/$jobId"
        return try {
            val jobRef = db.collection("expressJobs").document(jobId)
            db.runTransaction { tx ->
                val snap = tx.get(jobRef)
                val currentStatus = snap.getString("status")
                if (currentStatus != "broadcasting") {
                    throw IllegalStateException("This express order was already accepted by another rider.")
                }
                tx.update(
                    jobRef,
                    mapOf(
                        "status" to "accepted",
                        "riderId" to uid,
                        "riderName" to riderName.trim().ifBlank { "Zenvioco Rider" }.take(80),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun verifyPickupOtpAndMarkPickedUp(job: ExpressJob, enteredOtp: String): Result<Unit> {
        val path = "expressJobs/${job.id}"
        return try {
            requireUserId()
            if (enteredOtp.trim() != job.pickupOtp.trim()) {
                return Result.failure(IllegalArgumentException("Incorrect 4-digit Pickup OTP. Ask seller to confirm."))
            }
            db.collection("expressJobs").document(job.id).update(
                mapOf(
                    "status" to "picked_up",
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

    suspend fun verifyDeliveryOtpAndCompleteJob(job: ExpressJob, enteredOtp: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val path = "expressJobs/${job.id}"
        return try {
            if (enteredOtp.trim() != job.deliveryOtp.trim()) {
                return Result.failure(IllegalArgumentException("Incorrect 4-digit Delivery OTP. Ask customer to confirm."))
            }
            val jobRef = db.collection("expressJobs").document(job.id)
            val partnerRef = db.collection("deliveryPartners").document(uid)
            val batch = db.batch()
            batch.update(
                jobRef,
                mapOf(
                    "status" to "delivered",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val partnerSnap = partnerRef.get().await()
            if (partnerSnap.exists()) {
                val curWallet = partnerSnap.getDouble("walletBalance") ?: 0.0
                val curCount = partnerSnap.getLong("completedDeliveries") ?: 0L
                batch.update(
                    partnerRef,
                    mapOf(
                        "walletBalance" to (curWallet + job.riderPayout),
                        "completedDeliveries" to (curCount + 1L),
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

    // --- LOCAL PARCEL HUB / COLLECTION OFFICE ---

    fun observeApprovedParcelHubs(uid: String): Flow<List<ParcelHub>> = flow {
        val path = "parcelHubs"
        emitAll(
            db.collection(path)
                .whereEqualTo("approvalStatus", "approved")
                .snapshots()
                .map { it.toObjects(ParcelHub::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    fun observeMyParcelHub(uid: String): Flow<ParcelHub?> = flow {
        val path = "parcelHubs/hub_$uid"
        emitAll(
            db.collection("parcelHubs").document("hub_$uid")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(ParcelHub::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .logAndRethrow(OperationType.GET, path, uid)
        )
    }

    fun observeAllParcelHubsAdmin(uid: String): Flow<List<ParcelHub>> = flow {
        val path = "parcelHubs"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { it.toObjects(ParcelHub::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    fun observeMyHubParcels(uid: String): Flow<List<HubParcel>> = flow {
        val path = "hubParcels"
        emitAll(
            db.collection(path)
                .whereEqualTo("hubOwnerId", uid)
                .snapshots()
                .map { it.toObjects(HubParcel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    suspend fun registerParcelHub(
        hubName: String,
        operatorName: String,
        mobile: String,
        city: String,
        pinCode: String,
        locality: String,
        address: String,
        isAdminAccount: Boolean
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val hubId = "hub_$uid"
        val path = "parcelHubs/$hubId"
        return try {
            val payload = mapOf(
                "ownerId" to uid,
                "hubName" to hubName.trim().take(100),
                "operatorName" to operatorName.trim().take(80),
                "mobile" to mobile.trim().take(20),
                "city" to city.trim().take(60),
                "pinCode" to pinCode.trim().take(12),
                "locality" to locality.trim().take(80),
                "address" to address.trim().take(250),
                "walletBalance" to 0.0,
                "parcelsHandled" to 0L,
                "approvalStatus" to if (isAdminAccount) "approved" else "pending",
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("parcelHubs").document(hubId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateParcelHubStatus(hubId: String, approvalStatus: String): Result<Unit> {
        val path = "parcelHubs/$hubId"
        return try {
            requireUserId()
            db.collection("parcelHubs").document(hubId).update(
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

    suspend fun intakeHubParcel(
        hub: ParcelHub,
        orderId: String,
        trackingCode: String,
        sellerStoreName: String,
        destinationCity: String,
        routeLabel: String,
        handlingFee: Double
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val parcelRef = db.collection("hubParcels").document()
        val path = parcelRef.path
        return try {
            val payload = mapOf(
                "hubId" to hub.id,
                "hubOwnerId" to uid,
                "orderId" to orderId.trim().ifBlank { "ORD_${System.currentTimeMillis()}" }.take(128),
                "trackingCode" to trackingCode.trim().ifBlank { "ZNVHUB${Random.nextInt(100000, 999999)}" }.take(60),
                "sellerStoreName" to sellerStoreName.trim().ifBlank { "Local Seller" }.take(100),
                "destinationCity" to destinationCity.trim().ifBlank { hub.city }.take(60),
                "routeLabel" to routeLabel.trim().ifBlank { "Zone A Sort" }.take(80),
                "handlingFee" to handlingFee.coerceIn(0.0, 1000.0),
                "status" to "received",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            parcelRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun advanceHubParcelStatus(hub: ParcelHub, parcel: HubParcel, nextStatus: String, routeLabel: String? = null): Result<Unit> {
        val path = "hubParcels/${parcel.id}"
        return try {
            requireUserId()
            val parcelRef = db.collection("hubParcels").document(parcel.id)
            val hubRef = db.collection("parcelHubs").document(hub.id)
            val batch = db.batch()
            val updates = mutableMapOf<String, Any>(
                "status" to nextStatus,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!routeLabel.isNullOrBlank()) updates["routeLabel"] = routeLabel.trim().take(80)
            batch.update(parcelRef, updates)

            // Credit Hub Wallet upon dispatch/delivery once
            if (nextStatus == "dispatched" && parcel.status != "dispatched" && parcel.status != "delivered") {
                val hubSnap = hubRef.get().await()
                if (hubSnap.exists()) {
                    val curWallet = hubSnap.getDouble("walletBalance") ?: 0.0
                    val curHandled = hubSnap.getLong("parcelsHandled") ?: 0L
                    batch.update(
                        hubRef,
                        mapOf(
                            "walletBalance" to (curWallet + parcel.handlingFee),
                            "parcelsHandled" to (curHandled + 1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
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

    // --- WHATSAPP RESELL & EARN ---

    fun observeMyResellLinks(uid: String): Flow<List<ResellLink>> = flow {
        val path = "resellLinks"
        emitAll(
            db.collection(path)
                .whereEqualTo("resellerId", uid)
                .snapshots()
                .map { it.toObjects(ResellLink::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    suspend fun createResellLink(
        resellerName: String,
        product: Product,
        margin: Double
    ): Result<ResellLink> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val ref = db.collection("resellLinks").document()
        val path = ref.path
        return try {
            val safeMargin = margin.coerceIn(0.0, 500000.0)
            val finalPrice = product.price + safeMargin
            val code = "ZNV${uid.take(4).uppercase()}${Random.nextInt(1000, 9999)}"
            val payload = mapOf(
                "resellerId" to uid,
                "resellerName" to resellerName.trim().ifBlank { "Zenvioco Partner" }.take(80),
                "productId" to product.id,
                "productTitle" to product.title.take(140),
                "baseCustomerPrice" to product.price,
                "resellerMargin" to safeMargin,
                "finalSharedPrice" to finalPrice,
                "shareCode" to code,
                "status" to "shared",
                "createdAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(
                ResellLink(
                    id = ref.id,
                    resellerId = uid,
                    resellerName = resellerName,
                    productId = product.id,
                    productTitle = product.title,
                    baseCustomerPrice = product.price,
                    resellerMargin = safeMargin,
                    finalSharedPrice = finalPrice,
                    shareCode = code,
                    status = "shared"
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}
