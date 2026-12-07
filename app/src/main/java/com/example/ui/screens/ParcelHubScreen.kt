package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.HubParcel
import com.example.data.UiState
import com.example.data.formatInr
import com.example.ui.components.MetricStatCard
import com.example.ui.components.SmallPillBadge
import com.example.ui.theme.VerifiedGreen
import com.example.ui.theme.VerifiedGreenContainer
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import com.example.viewmodel.MarketplaceViewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ParcelHubScreen(
    viewModel: MarketplaceViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val profileUi by viewModel.userProfileState.collectAsStateWithLifecycle()
    val myHubUi by viewModel.myParcelHubState.collectAsStateWithLifecycle()
    val hubParcelsUi by viewModel.myHubParcelsState.collectAsStateWithLifecycle()
    val appConfig by viewModel.appConfigState.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()

    val profile = (profileUi as? UiState.Success)?.data
    val currency = profile?.currency ?: "INR"
    val hub = (myHubUi as? UiState.Success)?.data
    val parcels = (hubParcelsUi as? UiState.Success)?.data ?: emptyList()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Local Parcel Hub Office", fontWeight = FontWeight.Bold)
                        Text(
                            text = "Earn ${formatInr(appConfig.hubPerParcelFee, currency)} / parcel handled & dispatched",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("parcel_hub_back")) {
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
            if (hub == null) {
                item {
                    ParcelHubApplicationCard(
                        defaultOperator = profile?.displayName?.ifBlank { viewModel.currentUserName } ?: viewModel.currentUserName,
                        defaultCity = profile?.city.orEmpty(),
                        defaultPin = profile?.pinCode.orEmpty(),
                        defaultLocality = profile?.locality.orEmpty(),
                        perParcelFee = appConfig.hubPerParcelFee,
                        currency = currency,
                        busy = busy,
                        onSubmit = { hubName, opName, mobile, city, pin, locality, addr ->
                            viewModel.registerParcelHub(hubName, opName, mobile, city, pin, locality, addr)
                        }
                    )
                }
            } else {
                // Hub Status & Wallet
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                                        Icon(Icons.Filled.Inventory2, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Text(hub.hubName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    }
                                    Text(
                                        "${hub.locality}, ${hub.city} (${hub.pinCode}) • Operator: ${hub.operatorName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                SmallPillBadge(
                                    label = hub.approvalStatus.uppercase(Locale.ROOT),
                                    containerColor = if (hub.approvalStatus == "approved") VerifiedGreenContainer else WarningAmberContainer,
                                    contentColor = if (hub.approvalStatus == "approved") VerifiedGreen else WarningAmber
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                MetricStatCard(
                                    title = "Hub Wallet",
                                    value = formatInr(hub.walletBalance, currency),
                                    subtitle = "${formatInr(appConfig.hubPerParcelFee, currency)} / parcel",
                                    modifier = Modifier.weight(1f)
                                )
                                MetricStatCard(
                                    title = "Parcels Handled",
                                    value = "${hub.parcelsHandled}",
                                    subtitle = "${parcels.size} total logged",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Scan / Intake Incoming Parcel Form
                if (hub.approvalStatus == "approved") {
                    item {
                        ParcelIntakeCard(
                            hubCity = hub.city,
                            busy = busy,
                            onIntake = { orderId, tracking, storeName, destCity, route ->
                                viewModel.intakeHubParcel(hub, orderId, tracking, storeName, destCity, route)
                            }
                        )
                    }
                } else {
                    item {
                        Surface(
                            color = WarningAmberContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Your ZENVIOCO Parcel Hub franchise application is pending Super Admin verification. Once approved, you can scan incoming parcels, sort by route, and earn per-parcel handling commission.",
                                style = MaterialTheme.typography.bodySmall,
                                color = WarningAmber,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }

                // Live Parcel Queue
                item {
                    Text(
                        "Live Hub Parcel Queue (${parcels.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (parcels.isEmpty()) {
                    item {
                        Text(
                            text = "No parcels scanned into your hub yet. Log an incoming seller drop-off above to begin sorting and dispatch.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(parcels, key = { it.id }) { parcel ->
                        HubParcelCard(
                            parcel = parcel,
                            currency = currency,
                            busy = busy,
                            onAdvance = { next -> viewModel.advanceHubParcelStatus(hub, parcel, next) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ParcelHubApplicationCard(
    defaultOperator: String,
    defaultCity: String,
    defaultPin: String,
    defaultLocality: String,
    perParcelFee: Double,
    currency: String,
    busy: Boolean,
    onSubmit: (String, String, String, String, String, String, String) -> Unit
) {
    var hubName by remember { mutableStateOf("") }
    var operatorName by remember { mutableStateOf(defaultOperator) }
    var mobile by remember { mutableStateOf("") }
    var city by remember { mutableStateOf(defaultCity) }
    var pinCode by remember { mutableStateOf(defaultPin) }
    var locality by remember { mutableStateOf(defaultLocality) }
    var address by remember { mutableStateOf("") }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.LocalShipping, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Open a Local Parcel Hub Office", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Text(
                "Become an authorized ZENVIOCO Parcel Hub franchise in your town or neighborhood. Receive seller drop-offs, sort parcels by route/city, dispatch to courier or route riders, and earn ${formatInr(perParcelFee, currency)} per parcel!",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(value = hubName, onValueChange = { hubName = it }, label = { Text("Parcel Hub Office Name") }, placeholder = { Text("e.g., Central Express Hub") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("hub_name_input"))
            OutlinedTextField(value = operatorName, onValueChange = { operatorName = it }, label = { Text("Operator Full Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = mobile, onValueChange = { mobile = it.filter { c -> c.isDigit() || c == '+' }.take(15) }, label = { Text("Operator Mobile") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = pinCode, onValueChange = { pinCode = it.take(10) }, label = { Text("PIN / ZIP") }, singleLine = true, modifier = Modifier.weight(0.8f))
            }
            OutlinedTextField(value = locality, onValueChange = { locality = it }, label = { Text("Market / Locality") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Full Hub Office Address") }, minLines = 2, modifier = Modifier.fillMaxWidth())

            Button(
                onClick = { onSubmit(hubName, operatorName, mobile, city, pinCode, locality, address) },
                enabled = !busy && hubName.trim().length >= 2 && city.trim().length >= 2 && address.trim().length >= 5,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("submit_parcel_hub_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(if (busy) "Submitting..." else "Apply for Authorized Parcel Hub")
            }
        }
    }
}

@Composable
private fun ParcelIntakeCard(
    hubCity: String,
    busy: Boolean,
    onIntake: (String, String, String, String, String) -> Unit
) {
    var orderId by remember { mutableStateOf("") }
    var tracking by remember { mutableStateOf("ZNV${System.currentTimeMillis().toString().takeLast(7)}") }
    var sellerStore by remember { mutableStateOf("") }
    var destCity by remember { mutableStateOf(hubCity) }
    var routeLabel by remember { mutableStateOf("City Dispatch Bag A") }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.QrCodeScanner, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Scan / Intake Incoming Parcel", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = orderId, onValueChange = { orderId = it }, label = { Text("Order ID") }, placeholder = { Text("ORD-1024") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = tracking, onValueChange = { tracking = it }, label = { Text("Barcode / AWB") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            OutlinedTextField(value = sellerStore, onValueChange = { sellerStore = it }, label = { Text("Seller Store Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = destCity, onValueChange = { destCity = it }, label = { Text("Destination City") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = routeLabel, onValueChange = { routeLabel = it }, label = { Text("Sorting Route") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            Button(
                onClick = {
                    onIntake(orderId, tracking, sellerStore, destCity, routeLabel)
                    orderId = ""
                    tracking = "ZNV${System.currentTimeMillis().toString().takeLast(7)}"
                    sellerStore = ""
                },
                enabled = !busy && orderId.trim().length >= 2 && tracking.trim().length >= 3 && sellerStore.trim().length >= 2,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Log Parcel Intake")
            }
        }
    }
}

@Composable
private fun HubParcelCard(
    parcel: HubParcel,
    currency: String,
    busy: Boolean,
    onAdvance: (String) -> Unit
) {
    val badgeBg = when (parcel.status) {
        "dispatched", "delivered" -> VerifiedGreenContainer
        else -> WarningAmberContainer
    }
    val badgeFg = when (parcel.status) {
        "dispatched", "delivered" -> VerifiedGreen
        else -> WarningAmber
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${parcel.trackingCode} • ${parcel.sellerStoreName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                SmallPillBadge(parcel.status.uppercase(Locale.ROOT), badgeBg, badgeFg)
            }
            Text("Order: ${parcel.orderId} • To: ${parcel.destinationCity}", style = MaterialTheme.typography.bodySmall)
            Text("Route: ${parcel.routeLabel} • Commission: ${formatInr(parcel.handlingFee, currency)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when (parcel.status) {
                    "received" -> Button(onClick = { onAdvance("sorted") }, enabled = !busy) { Text("Mark Sorted") }
                    "sorted" -> Button(onClick = { onAdvance("dispatched") }, enabled = !busy) { Text("Dispatch (+${formatInr(parcel.handlingFee, currency)})") }
                    "dispatched" -> OutlinedButton(onClick = { onAdvance("delivered") }, enabled = !busy) { Text("Mark Delivered") }
                }
            }
        }
    }
}
