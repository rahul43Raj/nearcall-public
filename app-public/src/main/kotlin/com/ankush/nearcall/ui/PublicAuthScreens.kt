package com.ankush.nearcall.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.HeadsetMic
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ankush.nearcall.PublicRoute
import com.ankush.nearcall.PublicUiState
import com.ankush.nearcall.PublicViewModel
import com.ankush.nearcall.core.design.*
import com.ankush.nearcall.core.model.NearCallBrand

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun SplashScreen() {
    LiquidGlassScaffoldBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            NearCallLogoTile(size = 88.dp)
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = NearCallBrand.PUBLIC_APP_NAME,
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White
            )
            Text(
                text = "by ${NearCallBrand.DEVELOPER_OWNER_NAME}",
                style = MaterialTheme.typography.titleMedium,
                color = NearCallPalette.ElectricCyan
            )
            Spacer(modifier = Modifier.height(20.dp))
            LiquidGlassCard {
                Text(
                    text = NearCallBrand.BRAND_TAGLINE,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Internet Voice Calling · Adaptive Audio",
                    style = MaterialTheme.typography.bodySmall,
                    color = NearCallPalette.SoftSky,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
            CircularProgressIndicator(color = NearCallPalette.ElectricCyan, strokeWidth = 3.dp)
        }
    }
}

@Composable
fun OnboardingScreen(onContinue: () -> Unit) {
    LiquidGlassScaffoldBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(16.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = NearCallPalette.RoyalBlue.copy(alpha = 0.28f),
                    modifier = Modifier.size(104.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.HeadsetMic,
                            contentDescription = "Internet calling and audio accessories",
                            tint = NearCallPalette.ElectricCyan,
                            modifier = Modifier.size(52.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = "Internet Voice Calling & Audio Gear",
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Call NearCall users over Wi-Fi or mobile data. Pair Bluetooth earbuds, headsets, or car audio anytime for hands-free listening.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NearCallPalette.TextMutedDark,
                    textAlign = TextAlign.Center
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                LiquidGlassCard {
                    Text("Important Clarifications", style = MaterialTheme.typography.titleMedium, color = NearCallPalette.ElectricCyan)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("• Audio-only calls over the internet (no video in this release).", style = MaterialTheme.typography.bodySmall)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("• Voice clarity adapts to your live network & infrastructure.", style = MaterialTheme.typography.bodySmall)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("• Bluetooth is strictly for headset/earbud/car audio routing, never phone-to-phone calling.", style = MaterialTheme.typography.bodySmall)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("• 60 free minutes per day enforced by the server (IST midnight reset).", style = MaterialTheme.typography.bodySmall)
                }

                LiquidPrimaryButton(
                    text = "Continue to Sign In",
                    onClick = onContinue,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun AuthScreen(
    state: PublicUiState,
    viewModel: PublicViewModel
) {
    val activity = LocalContext.current.findActivity()
    var usePhoneTab by remember { mutableStateOf(false) }
    var phoneInput by remember { mutableStateOf("") }
    var otpInput by remember { mutableStateOf("") }
    var emailInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var displayNameInput by remember { mutableStateOf("") }
    var isSignUp by remember { mutableStateOf(false) }

    LiquidGlassScaffoldBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                NearCallLogoTile(size = 56.dp)
                Column {
                    Text(NearCallBrand.PUBLIC_APP_NAME, style = MaterialTheme.typography.titleLarge)
                    Text("by ${NearCallBrand.DEVELOPER_OWNER_NAME}", style = MaterialTheme.typography.bodySmall, color = NearCallPalette.ElectricCyan)
                }
            }

            if (!state.firebaseConfigured) {
                LiquidGlassCard(borderColor = NearCallPalette.AmberGold) {
                    Text(
                        text = "Backend & Firebase Setup Pending",
                        style = MaterialTheme.typography.titleMedium,
                        color = NearCallPalette.AmberGold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "google-services.json is not bundled in this debug APK yet. Live OTP/Email auth requires Firebase configuration; you can still inspect the full UI, Bluetooth audio routing, and support options below.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(onClick = { viewModel.navigate(PublicRoute.HOME) }) {
                        Text("Preview App Screens")
                    }
                }
            }

            state.errorBanner?.let { err ->
                LiquidGlassCard(borderColor = NearCallPalette.RoseAlert) {
                    Text(err, color = Color(0xFFFCA5A5), style = MaterialTheme.typography.bodySmall)
                }
            }
            state.statusBanner?.let { msg ->
                LiquidGlassCard(borderColor = NearCallPalette.EmeraldOnline) {
                    Text(msg, color = Color(0xFFA7F3D0), style = MaterialTheme.typography.bodySmall)
                }
            }

            LiquidGlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !usePhoneTab,
                        onClick = { usePhoneTab = false },
                        label = { Text("Email / Password") },
                        leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = usePhoneTab,
                        onClick = { usePhoneTab = true },
                        label = { Text("Mobile OTP") },
                        leadingIcon = { Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (usePhoneTab) {
                    OutlinedTextField(
                        value = phoneInput,
                        onValueChange = { phoneInput = it },
                        label = { Text("Mobile Number (+91 / 10 digits)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    if (state.otpVerificationId == null) {
                        LiquidPrimaryButton(
                            text = if (state.isLoading) "Sending OTP..." else "Send Verification OTP",
                            enabled = !state.isLoading && activity != null,
                            onClick = { activity?.let { viewModel.sendPhoneOtp(it, phoneInput) } },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        OutlinedTextField(
                            value = otpInput,
                            onValueChange = { otpInput = it },
                            label = { Text("Enter 6-digit OTP") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LiquidPrimaryButton(
                            text = if (state.isLoading) "Verifying..." else "Verify OTP & Continue",
                            enabled = !state.isLoading,
                            onClick = { viewModel.verifyPhoneOtp(otpInput) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    if (isSignUp) {
                        OutlinedTextField(
                            value = displayNameInput,
                            onValueChange = { displayNameInput = it },
                            label = { Text("Full Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                    OutlinedTextField(
                        value = emailInput,
                        onValueChange = { emailInput = it },
                        label = { Text("Email Address") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = { passwordInput = it },
                        label = { Text("Password (min 6 chars)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    LiquidPrimaryButton(
                        text = if (state.isLoading) "Signing in..." else if (isSignUp) "Create Account" else "Sign In with Email",
                        enabled = !state.isLoading,
                        onClick = { viewModel.signInWithEmail(emailInput, passwordInput, isSignUp, displayNameInput) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(onClick = { isSignUp = !isSignUp }) {
                            Text(if (isSignUp) "Already have an account?" else "Create new account")
                        }
                        TextButton(onClick = { viewModel.sendPasswordReset(emailInput) }) {
                            Text("Reset Password")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = NearCallPalette.GlassBorderDark)
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    enabled = !state.isLoading && activity != null,
                    onClick = { activity?.let { viewModel.signInWithGoogle(it) } },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (state.isLoading) "Connecting Google..." else "Continue with Google Sign-In")
                }
            }

            Text(
                text = "By continuing, you agree to NearCall's Privacy Policy and Terms. Mobile & Email credentials link to a single NearCall UID to prevent duplicate accounts.",
                style = MaterialTheme.typography.bodySmall,
                color = NearCallPalette.TextMutedDark,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
