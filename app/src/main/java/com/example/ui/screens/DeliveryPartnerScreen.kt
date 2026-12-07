package com.example.ui.screens

import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsBike
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ExpressJob
import com.example.data.UiState
import com.example.data.ZenviocoConstants
import com.example.data.formatInr
import com.example.ui.components.MetricStatCard
import com.example.ui.components.SmallPillBadge
import com.example.ui.theme.VerifiedGreen
import com.example.ui.theme.VerifiedGreenContainer
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import com.example.viewmodel.MarketplaceViewModel
import kotlinx.coroutines.delay
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeliveryPartnerScreen(
    viewModel: MarketplaceViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val profileUi by viewModel.userProfileState.collectAsStateWithLifecycle()
    val partnerUi by viewModel.myDeliveryPartnerState.collectAsStateWithLifecycle()
    val broadcastJobsUi by viewModel.broadcastingExpressJobsState.collectAsStateWithLifecycle()
    val myJobsUi by viewModel.myRiderExpressJobsState.collectAsStateWithLifecycle()
    val appConfig by viewModel.appConfigState.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()

    val profile = (profileUi as? UiState.Success)?.data
    val currency = profile?.currency ?: "INR"
    val partner = (partnerUi as? UiState.Success)?.data
    val broadcastJobs = (broadcastJobsUi as? UiState.Success)?.data ?: emptyList()
    val myJobs = (myJobsUi as? UiState.Success)?.data ?: emptyList()

    // Live 1-second ticker for incoming job countdown timers
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(broadcastJobs.size, partner?.online) {
        while (partner?.online == true && broadcastJobs.isNotEmpty()) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    // Play real audible chime when a new Uber-style Express job arrives while Online
    var alertedJobIds by remember { mutableStateOf(setOf<String>()) }
    LaunchedEffect(broadcastJobs, partner?.online) {
        if (partner?.online == true && partner.approvalStatus == "approved") {
            val freshIds = broadcastJobs.map { it.id }.filter { it !in alertedJobIds }
            if (freshIds.isNotEmpty()) {
                alertedJobIds = alertedJobIds + freshIds
                runCatching {
                    val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 85)
                    tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 350)
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Express Delivery Partner", fontWeight = FontWeight.Bold)
                        Text(
                            text = "Base ${formatInr(appConfig.expressBasePayout, currency)} + ${formatInr(appConfig.expressPerKmRate, currency)}/km • Instant Wallet",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("delivery_partner_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (partner == null) {
                item {
                    DeliveryPartnerRegistrationCard(
                        defaultName = profile?.displayName?.ifBlank { viewModel.currentUserName } ?: viewModel.currentUserName,
                        defaultCity = profile?.city.orEmpty(),
                        basePayout = appConfig.expressBasePayout,
                        perKmRate = appConfig.expressPerKmRate,
                        currency = currency,
                        busy = busy,
                        onSubmit = { name, phone, vehicle, city ->
                            viewModel.registerDeliveryPartner(name, phone, vehicle, city)
                        }
                    )
                }
            } else {
                // Status, Online/Offline Toggle & Wallet Summary
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(
                            1.5.dp,
                            if (partner.online) VerifiedGreen else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Filled.DirectionsBike, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Text(partner.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    }
                                    Text(
                                        "${partner.vehicleType} • ${partner.city} • ${partner.phone}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                SmallPillBadge(
                                    label = partner.approvalStatus.uppercase(Locale.ROOT),
                                    containerColor = if (partner.approvalStatus == "approved") VerifiedGreenContainer else WarningAmberContainer,
                                    contentColor = if (partner.approvalStatus == "approved") VerifiedGreen else WarningAmber
                                )
                            }

                            Surface(
                                color = if (partner.online) VerifiedGreenContainer else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (partner.online) "ONLINE — Live Express Radar Active" else "OFFLINE — Duty Paused",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (partner.online) VerifiedGreen else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (partner.approvalStatus != "approved") {
                                                "Awaiting Super Admin approval before accepting live jobs."
                                            } else if (partner.online) {
                                                "Audible job alerts active • First rider to tap Accept wins!"
                                            } else {
                                                "Go Online to receive instant 30–60 min Express delivery pings."
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = partner.online,
                                        enabled = partner.approvalStatus == "approved" && !busy,
                                        onCheckedChange = { viewModel.setRiderOnlineStatus(it) },
                                        modifier = Modifier.testTag("rider_online_switch")
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                MetricStatCard(
                                    title = "Delivery Wallet",
                                    value = formatInr(partner.walletBalance, currency),
                                    subtitle = "Credited per OTP drop",
                                    modifier = Modifier.weight(1f)
                                )
                                MetricStatCard(
                                    title = "Deliveries",
                                    value = "${partner.completedDeliveries}",
                                    subtitle = "Completed drops",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Active Assigned Express Deliveries (Accepted / Picked Up)
                val activeAssigned = myJobs.filter { it.status in listOf("accepted", "picked_up") }
                if (activeAssigned.isNotEmpty()) {
                    item {
                        Text(
                            "Active Assigned Deliveries (${activeAssigned.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(activeAssigned, key = { "active_${it.id}" }) { job ->
                        ActiveExpressJobCard(
                            job = job,
                            currency = currency,
                            busy = busy,
                            onNavigate = { target ->
                                val uri = Uri.parse("geo:0,0?q=${Uri.encode(target)}")
                                val mapIntent = Intent(Intent.ACTION_VIEW, uri)
                                runCatching { context.startActivity(mapIntent) }
                            },
                            onVerifyPickup = { otp -> viewModel.verifyPickupOtp(job, otp) },
                            onVerifyDelivery = { otp -> viewModel.verifyDeliveryOtp(job, otp) }
                        )
                    }
                }

                // Live Incoming Uber-Style Express Job Alerts (When Online)
                if (partner.online && partner.approvalStatus == "approved") {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                            Text(
                                "Live Incoming Express Pings (${broadcastJobs.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (broadcastJobs.isEmpty()) {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Listening for live same-city Express orders... Keep Online ON — an audible ping will sound the moment a shopper places a 30–60 min Express order.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    } else {
                        items(broadcastJobs, key = { it.id }) { job ->
                            val remainingSec = ((job.expiresAtEpochMs - nowMs) / 1000L).coerceAtLeast(0L)
                            IncomingExpressPingCard(
                                job = job,
                                remainingSec = remainingSec,
                                currency = currency,
                                busy = busy,
                                onAccept = { viewModel.acceptExpressJob(job) }
                            )
                        }
                    }
                }

                // Completed Delivery History
                val completed = myJobs.filter { it.status == "delivered" }
                if (completed.isNotEmpty()) {
                    item {
                        Text(
                            "Completed Express Drops (${completed.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(completed.take(10), key = { "done_${it.id}" }) { job ->
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${job.storeName} → ${job.buyerName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${String.format(Locale.US, "%.1f", job.distanceKm)} km • ${job.dropAddress}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                                SmallPillBadge("+${formatInr(job.riderPayout, currency)}", VerifiedGreenContainer, VerifiedGreen)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeliveryPartnerRegistrationCard(
    defaultName: String,
    defaultCity: String,
    basePayout: Double,
    perKmRate: Double,
    currency: String,
    busy: Boolean,
    onSubmit: (String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf(defaultName) }
    var phone by remember { mutableStateOf("") }
    var vehicle by remember { mutableStateOf(ZenviocoConstants.VEHICLE_TYPES.first()) }
    var city by remember { mutableStateOf(defaultCity) }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                Text("Join ZENVIOCO Express Delivery", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Text(
                "Earn ${formatInr(basePayout, currency)} base + ${formatInr(perKmRate, currency)}/km per 30–60 min hyperlocal delivery. Toggle Online anytime, claim nearby jobs first-come-first-served, and get instant Delivery Wallet credit upon OTP verification.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Full Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("rider_name_input")
            )
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it.filter { c -> c.isDigit() || c == '+' }.take(15) },
                label = { Text("Mobile Number") },
                placeholder = { Text("10-digit mobile number") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("rider_phone_input")
            )
            OutlinedTextField(
                value = city,
                onValueChange = { city = it },
                label = { Text("Operating City") },
                placeholder = { Text("Enter your current city") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("rider_city_input")
            )

            Text("Select Vehicle Type", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ZenviocoConstants.VEHICLE_TYPES) { v ->
                    FilterChip(selected = vehicle == v, onClick = { vehicle = v }, label = { Text(v) })
                }
            }

            Button(
                onClick = { onSubmit(name, phone, vehicle, city) },
                enabled = !busy && name.trim().length >= 2 && phone.trim().length >= 6 && city.trim().length >= 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("submit_delivery_partner_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(if (busy) "Submitting..." else "Register as Express Delivery Partner")
            }
        }
    }
}

@Composable
private fun IncomingExpressPingCard(
    job: ExpressJob,
    remainingSec: Long,
    currency: String,
    busy: Boolean,
    onAccept: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)),
        border = BorderStroke(2.dp, MaterialTheme.colorScheme.tertiary),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("express_ping_${job.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SmallPillBadge(
                    "⚡ EXPRESS • ${String.format(Locale.US, "%.1f", job.distanceKm)} KM",
                    MaterialTheme.colorScheme.tertiary,
                    MaterialTheme.colorScheme.onTertiary
                )
                SmallPillBadge(
                    if (remainingSec > 0) "Expires in ${remainingSec}s" else "Claim Fast!",
                    MaterialTheme.colorScheme.surface,
                    MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Pickup: ${job.storeName}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                    Text("${job.pickupLocality}, ${job.pickupCity}", style = MaterialTheme.typography.bodySmall)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("PAYOUT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        formatInr(job.riderPayout, currency),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = VerifiedGreen
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Drop-off (${job.buyerName}): ${job.dropAddress}",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(10.dp)
                )
            }

            Button(
                onClick = onAccept,
                enabled = !busy,
                colors = ButtonDefaults.buttonColors(containerColor = VerifiedGreen, contentColor = Color.White),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("accept_express_job_${job.id}"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("ACCEPT EXPRESS JOB • ${formatInr(job.riderPayout, currency)}", fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
private fun ActiveExpressJobCard(
    job: ExpressJob,
    currency: String,
    busy: Boolean,
    onNavigate: (String) -> Unit,
    onVerifyPickup: (String) -> Unit,
    onVerifyDelivery: (String) -> Unit
) {
    var otpInput by remember(job.id, job.status) { mutableStateOf("") }
    val isPickupStep = job.status == "accepted"

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("active_express_job_${job.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isPickupStep) "Step 1: Collect from Store" else "Step 2: Deliver to Customer",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
                SmallPillBadge(formatInr(job.riderPayout, currency), VerifiedGreenContainer, VerifiedGreen)
            }

            Text("Store Pickup: ${job.storeName} (${job.pickupLocality}, ${job.pickupCity})", style = MaterialTheme.typography.bodySmall)
            Text("Customer Drop: ${job.buyerName} • ${job.dropAddress}", style = MaterialTheme.typography.bodySmall)

            OutlinedButton(
                onClick = {
                    val dest = if (isPickupStep) "${job.storeName}, ${job.pickupLocality}, ${job.pickupCity}" else job.dropAddress
                    onNavigate(dest)
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Filled.Navigation, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (isPickupStep) "Open Google Maps to Store Pickup" else "Open Google Maps to Customer Drop")
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = otpInput,
                    onValueChange = { otpInput = it.filter { c -> c.isDigit() }.take(4) },
                    label = { Text(if (isPickupStep) "4-Digit Pickup OTP" else "4-Digit Delivery OTP") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        if (isPickupStep) onVerifyPickup(otpInput) else onVerifyDelivery(otpInput)
                    },
                    enabled = !busy && otpInput.length == 4,
                    modifier = Modifier.height(54.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(if (isPickupStep) "Verify Pickup" else "Complete")
                }
            }
        }
    }
}
