package com.ankush.nearcall.ui

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ankush.nearcall.PublicRoute
import com.ankush.nearcall.PublicUiState
import com.ankush.nearcall.PublicViewModel
import com.ankush.nearcall.core.design.*
import com.ankush.nearcall.core.model.*

@Composable
fun PublicHomeScreen(
    state: PublicUiState,
    viewModel: PublicViewModel
) {
    val remainingMins = (state.quotaStatus.remainingSecondsToday / 60).coerceAtLeast(0)
    val connectedBt = state.pairedBluetoothDevices.firstOrNull { it.isConnected }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NearCallLogoTile(size = 42.dp)
                Column {
                    Text("NearCall", style = MaterialTheme.typography.titleLarge)
                    Text("by ${NearCallBrand.DEVELOPER_OWNER_NAME}", style = MaterialTheme.typography.bodySmall, color = NearCallPalette.ElectricCyan)
                }
            }
            StatusPill(
                text = if (state.quotaStatus.isUnlimited) "Premium" else "$remainingMins/${state.quotaStatus.freeDailyMinutesLimit} min",
                accentColor = if (state.quotaStatus.isUnlimited) NearCallPalette.AmberGold else NearCallPalette.ElectricCyan
            )
        }

        if (!state.firebaseConfigured || state.backendHealthy == false) {
            LiquidGlassCard(borderColor = NearCallPalette.AmberGold) {
                Text("Live Backend Connection Pending", style = MaterialTheme.typography.titleMedium, color = NearCallPalette.AmberGold)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Calls, OTP sign-in, and daily minute accounting require Firebase + Cloud Run setup. Open Settings to configure a backend URL.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        LiquidGlassCard(
            modifier = Modifier.clickable { viewModel.navigate(PublicRoute.BLUETOOTH_AUDIO) },
            borderColor = if (connectedBt != null) NearCallPalette.EmeraldOnline else NearCallPalette.GlassBorderDark
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.BluetoothAudio,
                        contentDescription = "Audio accessory route",
                        tint = if (connectedBt != null) NearCallPalette.EmeraldOnline else NearCallPalette.ElectricCyan
                    )
                    Column {
                        Text(
                            text = connectedBt?.name ?: "Phone Earpiece / Speaker",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (connectedBt != null) "Bluetooth audio accessory ready" else "Tap to manage earbuds or car audio",
                            style = MaterialTheme.typography.bodySmall,
                            color = NearCallPalette.TextMutedDark
                        )
                    }
                }
                Text(state.activeAudioRoute.name, style = MaterialTheme.typography.bodySmall, color = NearCallPalette.ElectricCyan)
            }
        }

        LiquidPrimaryButton(
            text = "Choose NearCall Contact to Call",
            onClick = { viewModel.navigate(PublicRoute.CONTACTS) },
            modifier = Modifier.fillMaxWidth()
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HomeTileCard(
                title = "Contacts",
                subtitle = "NearCall + Phone",
                icon = Icons.Rounded.Contacts,
                onClick = { viewModel.navigate(PublicRoute.CONTACTS) },
                modifier = Modifier.weight(1f)
            )
            HomeTileCard(
                title = "Recent Calls",
                subtitle = "${state.recentCalls.size} records",
                icon = Icons.Rounded.History,
                onClick = { viewModel.navigate(PublicRoute.RECENT_CALLS) },
                modifier = Modifier.weight(1f)
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HomeTileCard(
                title = "Go Premium",
                subtitle = "₹49/mo · ₹399/yr",
                icon = Icons.Rounded.WorkspacePremium,
                onClick = { viewModel.navigate(PublicRoute.PREMIUM) },
                modifier = Modifier.weight(1f)
            )
            HomeTileCard(
                title = "Support",
                subtitle = "Help & Tickets",
                icon = Icons.Rounded.SupportAgent,
                onClick = { viewModel.navigate(PublicRoute.SUPPORT_ABOUT) },
                modifier = Modifier.weight(1f)
            )
        }

        LiquidGlassCard {
            Text(
                text = "Simple contact-first voice calling (no numeric dial pad). Free plan includes ${state.quotaStatus.freeDailyMinutesLimit} minutes daily, resetting at midnight IST.",
                style = MaterialTheme.typography.bodySmall,
                color = NearCallPalette.TextMutedDark
            )
        }
    }
}

@Composable
private fun HomeTileCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    LiquidGlassCard(modifier = modifier.clickable(onClick = onClick)) {
        Icon(icon, contentDescription = null, tint = NearCallPalette.ElectricCyan)
        Spacer(modifier = Modifier.height(10.dp))
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = NearCallPalette.TextMutedDark)
    }
}

@Composable
fun ContactsScreen(
    state: PublicUiState,
    viewModel: PublicViewModel,
    onRequestContactsPermission: () -> Unit,
    onRequestMicPermission: () -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var filterNearCallOnly by remember { mutableStateOf(false) }

    val filtered = remember(state.contacts, searchQuery, filterNearCallOnly) {
        state.contacts.filter { c ->
            (!filterNearCallOnly || c.isNearCallUser) &&
                (searchQuery.isBlank() ||
                    c.displayName.contains(searchQuery, ignoreCase = true) ||
                    (c.phoneNumberE164?.contains(searchQuery) == true))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Contacts", style = MaterialTheme.typography.titleLarge)

        if (!state.contactsPermissionGranted) {
            LiquidGlassCard(borderColor = NearCallPalette.ElectricCyan) {
                Text("Phone Contacts Permission", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "NearCall only checks hashed phone numbers to find which friends already use NearCall. We never upload your raw address book silently.",
                    style = MaterialTheme.typography.bodySmall,
                    color = NearCallPalette.TextMutedDark
                )
                Spacer(modifier = Modifier.height(10.dp))
                LiquidPrimaryButton(
                    text = "Allow Contacts Access",
                    onClick = onRequestContactsPermission,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = { Text("Search name or phone number") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !filterNearCallOnly,
                onClick = { filterNearCallOnly = false },
                label = { Text("All (${state.contacts.size})") }
            )
            FilterChip(
                selected = filterNearCallOnly,
                onClick = { filterNearCallOnly = true },
                label = { Text("NearCall Users (${state.contacts.count { it.isNearCallUser }})") }
            )
            if (state.contactsPermissionGranted) {
                TextButton(onClick = { viewModel.loadPhoneContactsAndMatch() }) {
                    Text("Refresh")
                }
            }
        }

        if (filtered.isEmpty()) {
            LiquidGlassCard {
                Text(
                    text = if (state.contactsPermissionGranted) {
                        "No matching contacts found. Share NearCall with friends to start internet voice calls."
                    } else {
                        "Grant contacts access above or refresh once synced."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = NearCallPalette.TextMutedDark
                )
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(filtered, key = { it.id }) { contact ->
                    LiquidGlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(contact.displayName, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = if (contact.isNearCallUser) {
                                        if (contact.isAvailableOnline) "Available on NearCall" else "NearCall Member"
                                    } else {
                                        contact.phoneNumberE164 ?: "Phone Contact"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (contact.isNearCallUser) NearCallPalette.EmeraldOnline else NearCallPalette.TextMutedDark
                                )
                            }
                            if (contact.isNearCallUser && contact.nearCallUid != null) {
                                Button(onClick = {
                                    if (!state.micPermissionGranted) {
                                        onRequestMicPermission()
                                    } else {
                                        viewModel.startVoiceCall(contact.nearCallUid!!, contact.displayName)
                                    }
                                }) {
                                    Text("Call")
                                }
                            } else {
                                OutlinedButton(onClick = {
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            "Join me on NearCall by Ankush for internet voice calls!"
                                        )
                                    }
                                    context.startActivity(Intent.createChooser(share, "Invite to NearCall"))
                                }) {
                                    Text("Invite")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RecentCallsScreen(
    state: PublicUiState,
    viewModel: PublicViewModel
) {
    var missedOnly by remember { mutableStateOf(false) }
    val records = state.recentCalls.filter { !missedOnly || it.direction == CallDirection.MISSED }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Recent Calls", style = MaterialTheme.typography.titleLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !missedOnly, onClick = { missedOnly = false }, label = { Text("All") })
                FilterChip(selected = missedOnly, onClick = { missedOnly = true }, label = { Text("Missed") })
            }
        }

        if (records.isEmpty()) {
            LiquidGlassCard {
                Text(
                    text = "No call history recorded yet. Completed and missed internet voice calls appear here from the server log.",
                    style = MaterialTheme.typography.bodySmall,
                    color = NearCallPalette.TextMutedDark
                )
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(records, key = { it.callId }) { rec ->
                    LiquidGlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rec.peerName, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${rec.direction.name} · ${rec.durationSeconds}s · Route: ${rec.audioRouteUsed.name}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (rec.direction == CallDirection.MISSED) NearCallPalette.RoseAlert else NearCallPalette.TextMutedDark
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(onClick = { viewModel.toggleBlockUser(rec.peerUid, true) }) {
                                    Text("Block")
                                }
                                Button(onClick = { viewModel.startVoiceCall(rec.peerUid, rec.peerName) }) {
                                    Text("Call")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BluetoothAudioScreen(
    state: PublicUiState,
    viewModel: PublicViewModel,
    onRequestBluetoothPermission: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Audio Accessories", style = MaterialTheme.typography.titleLarge)

        LiquidGlassCard(borderColor = NearCallPalette.ElectricCyan) {
            Text(
                text = "Bluetooth is used ONLY for earbuds, headsets, and car audio output. All NearCall phone-to-phone voice calls run over the internet.",
                style = MaterialTheme.typography.bodySmall
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AudioRoute.entries.forEach { route ->
                FilterChip(
                    selected = state.activeAudioRoute == route,
                    onClick = { viewModel.selectAudioRoute(route) },
                    label = { Text(route.name) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (!state.bluetoothPermissionGranted) {
            LiquidGlassCard(borderColor = NearCallPalette.AmberGold) {
                Text("Allow Nearby Bluetooth Audio Permission", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(4.dp))
                Text("Required on Android 12+ to detect paired headsets and car kits.", style = MaterialTheme.typography.bodySmall)
                Spacer(modifier = Modifier.height(8.dp))
                LiquidPrimaryButton(text = "Grant Bluetooth Access", onClick = onRequestBluetoothPermission, modifier = Modifier.fillMaxWidth())
            }
        } else {
            OutlinedButton(onClick = { viewModel.audioRouter.refreshAudioDevices() }) {
                Text("Scan Paired Audio Gear")
            }
        }

        if (state.pairedBluetoothDevices.isEmpty()) {
            LiquidGlassCard {
                Text(
                    text = "No paired Bluetooth audio devices detected. Pair your earbuds or headset in Android Bluetooth Settings, then refresh here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = NearCallPalette.TextMutedDark
                )
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(state.pairedBluetoothDevices, key = { it.id }) { dev ->
                    LiquidGlassCard(
                        borderColor = if (dev.isActiveRoute) NearCallPalette.EmeraldOnline else NearCallPalette.GlassBorderDark
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(dev.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${dev.deviceCategory} · ${dev.addressMasked}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NearCallPalette.TextMutedDark
                                )
                            }
                            Button(onClick = { viewModel.selectAudioRoute(AudioRoute.BLUETOOTH) }) {
                                Text(if (dev.isActiveRoute) "Active" else "Use Audio")
                            }
                        }
                    }
                }
            }
        }
    }
}
