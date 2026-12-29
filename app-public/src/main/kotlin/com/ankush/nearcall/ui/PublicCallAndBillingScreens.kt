package com.ankush.nearcall.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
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
import com.ankush.nearcall.*
import com.ankush.nearcall.core.design.*
import com.ankush.nearcall.core.model.*
import com.ankush.nearcall.core.network.BillingUiEvent

@Composable
fun IncomingCallScreen(
    state: PublicUiState,
    viewModel: PublicViewModel
) {
    LiquidGlassScaffoldBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(modifier = Modifier.height(24.dp))
                StatusPill("Incoming Internet Voice Call", accentColor = NearCallPalette.ElectricCyan)
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    shape = CircleShape,
                    color = NearCallPalette.RoyalBlue,
                    modifier = Modifier.size(104.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = state.incomingCallerName.take(2).uppercase(),
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(state.incomingCallerName, style = MaterialTheme.typography.headlineMedium)
                Text("Audio-only VoIP call", style = MaterialTheme.typography.bodySmall, color = NearCallPalette.SoftSky)
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                LiquidPrimaryButton(
                    text = "Decline",
                    onClick = { viewModel.declineIncomingCall() },
                    containerColor = NearCallPalette.RoseAlert,
                    modifier = Modifier.weight(1f)
                )
                LiquidPrimaryButton(
                    text = "Answer",
                    onClick = { viewModel.answerIncomingCall() },
                    containerColor = NearCallPalette.EmeraldOnline,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun ActiveCallScreen(
    state: PublicUiState,
    viewModel: PublicViewModel
) {
    val call = state.activeCall
    val mins = call.durationSeconds / 60
    val secs = call.durationSeconds % 60
    val formatted = "%02d:%02d".format(mins, secs)

    LiquidGlassScaffoldBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Spacer(modifier = Modifier.height(12.dp))
                StatusPill(call.networkStatusLabel, accentColor = NearCallPalette.EmeraldOnline)
                call.remainingFreeSeconds?.let { rem ->
                    Text(
                        text = "Free daily limit remaining: ${rem / 60}m ${rem % 60}s",
                        style = MaterialTheme.typography.bodySmall,
                        color = NearCallPalette.AmberGold
                    )
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    shape = CircleShape,
                    color = NearCallPalette.RoyalBlue,
                    modifier = Modifier.size(104.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = call.peerName.ifBlank { "NC" }.take(2).uppercase(),
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(call.peerName.ifBlank { "NearCall User" }, style = MaterialTheme.typography.headlineMedium)
                Spacer(modifier = Modifier.height(6.dp))
                Text(formatted, style = MaterialTheme.typography.titleLarge, color = NearCallPalette.ElectricCyan)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Route: ${call.connectedBluetoothName ?: call.audioRoute.name}",
                    style = MaterialTheme.typography.bodySmall,
                    color = NearCallPalette.TextMutedDark
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilledTonalButton(
                        onClick = {
                            val next = if (call.audioRoute == AudioRoute.SPEAKER) AudioRoute.EARPIECE else AudioRoute.SPEAKER
                            viewModel.selectAudioRoute(next)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (call.audioRoute == AudioRoute.SPEAKER) "Speaker On" else "Speaker")
                    }
                    FilledTonalButton(
                        onClick = { viewModel.toggleMute() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (call.isMuted) "Unmute" else "Mute")
                    }
                    FilledTonalButton(
                        onClick = {
                            val next = if (call.audioRoute == AudioRoute.BLUETOOTH) AudioRoute.EARPIECE else AudioRoute.BLUETOOTH
                            viewModel.selectAudioRoute(next)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("BT Route")
                    }
                }

                LiquidPrimaryButton(
                    text = "End Call",
                    onClick = { viewModel.endActiveCall() },
                    containerColor = NearCallPalette.RoseAlert,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun PremiumScreen(
    state: PublicUiState,
    viewModel: PublicViewModel
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("NearCall Premium", style = MaterialTheme.typography.titleLarge)

        LiquidGlassCard {
            Text(
                text = "Current Plan: ${state.quotaStatus.subscriptionTier.name}",
                style = MaterialTheme.typography.titleMedium,
                color = NearCallPalette.ElectricCyan
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (state.quotaStatus.isUnlimited) {
                    "Unlimited calling active."
                } else {
                    "Free allowance: ${state.quotaStatus.freeDailyMinutesLimit} minutes/day (${state.quotaStatus.remainingSecondsToday / 60} min remaining today)."
                },
                style = MaterialTheme.typography.bodySmall
            )
        }

        NearCallPlans.all.forEach { plan ->
            LiquidGlassCard(
                borderColor = if (plan.tier == SubscriptionTier.YEARLY) NearCallPalette.AmberGold else NearCallPalette.GlassBorderDark
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(plan.title, style = MaterialTheme.typography.titleMedium)
                    Text(plan.billingCycleLabel, style = MaterialTheme.typography.titleMedium, color = NearCallPalette.AmberGold)
                }
                Spacer(modifier = Modifier.height(8.dp))
                plan.benefits.forEach { b ->
                    Text("• $b", style = MaterialTheme.typography.bodySmall, color = NearCallPalette.TextMutedDark)
                }
                Spacer(modifier = Modifier.height(10.dp))
                LiquidPrimaryButton(
                    text = "Choose ${plan.billingCycleLabel}",
                    onClick = { viewModel.selectPlanAndOpenCheckout(plan) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        OutlinedButton(
            onClick = { viewModel.playBilling.restorePurchases() },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Restore Play Store Purchase")
        }
    }
}

@Composable
fun CheckoutScreen(
    state: PublicUiState,
    viewModel: PublicViewModel
) {
    val activity = LocalContext.current as? Activity

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { viewModel.navigate(PublicRoute.PREMIUM) }) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "Back")
            }
            Text("Subscription Checkout", style = MaterialTheme.typography.titleLarge)
        }

        LiquidGlassCard {
            Text(state.selectedPlan.title, style = MaterialTheme.typography.titleMedium)
            Text(state.selectedPlan.billingCycleLabel, style = MaterialTheme.typography.titleLarge, color = NearCallPalette.AmberGold)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Purchases are verified server-side via Google Play Developer API before activating Premium. Replay attempts and unverified claims are rejected.",
                style = MaterialTheme.typography.bodySmall,
                color = NearCallPalette.TextMutedDark
            )
            Spacer(modifier = Modifier.height(12.dp))
            LiquidPrimaryButton(
                text = "Pay with Google Play Billing",
                enabled = activity != null,
                onClick = { activity?.let { viewModel.launchPlayBillingPurchase(it) } },
                modifier = Modifier.fillMaxWidth()
            )
            if (state.billingEvent is BillingUiEvent.Unavailable) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = (state.billingEvent as BillingUiEvent.Unavailable).reason,
                    style = MaterialTheme.typography.bodySmall,
                    color = NearCallPalette.AmberGold
                )
            }
        }

        LiquidGlassCard(borderColor = NearCallPalette.AmberGold) {
            Text("UPI & Alternative Payment Policy", style = MaterialTheme.typography.titleMedium, color = NearCallPalette.AmberGold)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (BuildConfig.ALLOW_ALTERNATIVE_UPI) {
                    "Alternative UPI is enabled only with server-verified gateway webhooks."
                } else {
                    "Alternative UPI QR checkout is disabled in this Play Store build pending compliance configuration. NearCall never asks for UPI PIN, OTP, or bank passwords, and never activates Premium from screenshots."
                },
                style = MaterialTheme.typography.bodySmall
            )
        }

        Text("Recent Transactions (${state.transactions.size})", style = MaterialTheme.typography.titleMedium)
        if (state.transactions.isEmpty()) {
            LiquidGlassCard {
                Text("No verified transactions yet.", style = MaterialTheme.typography.bodySmall, color = NearCallPalette.TextMutedDark)
            }
        } else {
            state.transactions.forEach { tx ->
                LiquidGlassCard {
                    Text("${tx.tier.name} · ₹${tx.amountInr} · ${tx.status}", style = MaterialTheme.typography.bodyMedium)
                    Text("Ref: ${tx.providerReference}", style = MaterialTheme.typography.bodySmall, color = NearCallPalette.TextMutedDark)
                }
            }
        }
    }
}

@Composable
fun ProfileSafetyScreen(
    state: PublicUiState,
    viewModel: PublicViewModel
) {
    var confirmDelete by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Profile & Safety", style = MaterialTheme.typography.titleLarge)

        LiquidGlassCard {
            Text(state.userProfile?.displayName ?: "NearCall Member", style = MaterialTheme.typography.titleMedium)
            Text("Phone: ${state.userProfile?.phoneNumberE164 ?: "Not linked"}", style = MaterialTheme.typography.bodySmall)
            Text("Email: ${state.userProfile?.email ?: "Not linked"}", style = MaterialTheme.typography.bodySmall)
        }

        LiquidGlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Settings & Backend Config", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = { viewModel.navigate(PublicRoute.SETTINGS) }) { Text("Open") }
            }
            HorizontalDivider(color = NearCallPalette.GlassBorderDark)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Support & About NearCall", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = { viewModel.navigate(PublicRoute.SUPPORT_ABOUT) }) { Text("Open") }
            }
        }

        OutlinedButton(onClick = { viewModel.signOut() }, modifier = Modifier.fillMaxWidth()) {
            Text("Sign Out")
        }

        OutlinedButton(
            onClick = { confirmDelete = true },
            colors = ButtonDefaults.outlinedButtonColors(contentColor = NearCallPalette.RoseAlert),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Delete My Account")
        }

        if (confirmDelete) {
            AlertDialog(
                onDismissRequest = { confirmDelete = false },
                title = { Text("Delete Account Permanently?") },
                text = { Text("This deletes your NearCall profile, call logs, and auth credentials from our servers.") },
                confirmButton = {
                    Button(onClick = {
                        confirmDelete = false
                        viewModel.deleteAccount()
                    }) { Text("Delete") }
                },
                dismissButton = {
                    TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
                }
            )
        }
    }
}

@Composable
fun SettingsScreen(
    state: PublicUiState,
    viewModel: PublicViewModel
) {
    var backendInput by remember(state.backendUrl) { mutableStateOf(state.backendUrl) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { viewModel.navigate(PublicRoute.PROFILE) }) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "Back")
            }
            Text("Settings", style = MaterialTheme.typography.titleLarge)
        }

        LiquidGlassCard {
            Text("Free Calling Allowance", style = MaterialTheme.typography.titleMedium)
            Text("${state.quotaStatus.freeDailyMinutesLimit} minutes / day · Resets 12:00 AM ${state.quotaStatus.resetTimezone}", style = MaterialTheme.typography.bodySmall)
        }

        if (BuildConfig.DEBUG) {
            LiquidGlassCard {
                Text("Debug Backend Server URL", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = backendInput,
                    onValueChange = { backendInput = it },
                    label = { Text("https://... or http://10.0.2.2:8080") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                LiquidPrimaryButton(
                    text = "Save & Test Health",
                    onClick = { viewModel.updateBackendUrl(backendInput) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun SupportAboutScreen(
    state: PublicUiState,
    viewModel: PublicViewModel
) {
    val context = LocalContext.current
    var subject by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var contact by remember { mutableStateOf(state.userProfile?.phoneNumberE164 ?: state.userProfile?.email.orEmpty()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { viewModel.navigate(PublicRoute.HOME) }) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "Back")
            }
            Text("Support & About", style = MaterialTheme.typography.titleLarge)
        }

        LiquidGlassCard {
            Text("NearCall by ${NearCallBrand.DEVELOPER_OWNER_NAME}", style = MaterialTheme.typography.titleMedium, color = NearCallPalette.ElectricCyan)
            Spacer(modifier = Modifier.height(4.dp))
            Text("Developer & Owner: ${NearCallBrand.DEVELOPER_OWNER_NAME}", style = MaterialTheme.typography.bodySmall)
            if (BuildConfig.SUPPORT_EMAIL.isNotBlank()) {
                Text("Support Email: ${BuildConfig.SUPPORT_EMAIL}", style = MaterialTheme.typography.bodySmall)
            }
            if (BuildConfig.SUPPORT_PHONE.isNotBlank()) {
                Text("Support Phone: ${BuildConfig.SUPPORT_PHONE}", style = MaterialTheme.typography.bodySmall)
            }
            Text("Support Hours: ${NearCallBrand.SUPPORT_HOURS_LABEL}", style = MaterialTheme.typography.bodySmall, color = NearCallPalette.TextMutedDark)
            if (BuildConfig.SUPPORT_PHONE.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                LiquidPrimaryButton(
                    text = "Call Phone Support",
                    onClick = {
                        val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${BuildConfig.SUPPORT_PHONE}"))
                        context.startActivity(dialIntent)
                    },
                    containerColor = NearCallPalette.EmeraldOnline,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        LiquidGlassCard {
            Text("In-App Support Form (Fallback)", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(value = contact, onValueChange = { contact = it }, label = { Text("Your phone or email") }, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject") }, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(value = message, onValueChange = { message = it }, label = { Text("Describe your issue") }, minLines = 3, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(10.dp))
            LiquidPrimaryButton(
                text = "Submit Support Ticket",
                onClick = {
                    viewModel.submitSupportTicket(subject, message, contact)
                    subject = ""
                    message = ""
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
