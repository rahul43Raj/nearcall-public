package com.ankush.nearcall

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.ankush.nearcall.core.calling.CallNotificationHelper
import com.ankush.nearcall.core.design.*
import com.ankush.nearcall.ui.*

class MainActivity : ComponentActivity() {
    private val viewModel: PublicViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)

        setContent {
            NearCallTheme {
                NearCallPublicAppRoot(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == CallNotificationHelper.ACTION_INCOMING_CALL) {
            val callId = intent.getStringExtra(CallNotificationHelper.EXTRA_CALL_ID).orEmpty()
            val callerUid = intent.getStringExtra(CallNotificationHelper.EXTRA_CALLER_UID).orEmpty()
            val callerName = intent.getStringExtra(CallNotificationHelper.EXTRA_CALLER_NAME).orEmpty()
            if (callId.isNotBlank() && callerUid.isNotBlank()) {
                viewModel.handleIncomingPushIntent(callId, callerUid, callerName)
            }
        }
    }
}

@Composable
fun NearCallPublicAppRoot(viewModel: PublicViewModel) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsState()

    fun syncPermissions() {
        val contactsOk = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
        val micOk = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val btOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else true
        viewModel.updatePermissionFlags(contactsOk, btOk, micOk)
    }

    LaunchedEffect(Unit) {
        syncPermissions()
    }

    val contactsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        syncPermissions()
        if (granted) viewModel.loadPhoneContactsAndMatch()
    }
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        syncPermissions()
    }
    val btLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        syncPermissions()
    }

    when (state.route) {
        PublicRoute.SPLASH -> SplashScreen()
        PublicRoute.ONBOARDING -> OnboardingScreen(onContinue = { viewModel.navigate(PublicRoute.AUTH) })
        PublicRoute.AUTH -> AuthScreen(state = state, viewModel = viewModel)
        PublicRoute.INCOMING_CALL -> IncomingCallScreen(state = state, viewModel = viewModel)
        PublicRoute.ACTIVE_CALL -> ActiveCallScreen(state = state, viewModel = viewModel)
        else -> {
            LiquidGlassScaffoldBackground {
                Scaffold(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent,
                    bottomBar = {
                        NavigationBar(containerColor = NearCallPalette.DeepNavy.copy(alpha = 0.92f)) {
                            NavigationBarItem(
                                selected = state.route == PublicRoute.HOME || state.route == PublicRoute.CONTACTS || state.route == PublicRoute.RECENT_CALLS,
                                onClick = { viewModel.navigate(PublicRoute.HOME) },
                                icon = { Icon(Icons.Rounded.Home, contentDescription = "Home") },
                                label = { Text("Home") }
                            )
                            NavigationBarItem(
                                selected = state.route == PublicRoute.BLUETOOTH_AUDIO,
                                onClick = { viewModel.navigate(PublicRoute.BLUETOOTH_AUDIO) },
                                icon = { Icon(Icons.Rounded.BluetoothAudio, contentDescription = "Audio") },
                                label = { Text("Audio") }
                            )
                            NavigationBarItem(
                                selected = state.route == PublicRoute.PREMIUM || state.route == PublicRoute.CHECKOUT,
                                onClick = { viewModel.navigate(PublicRoute.PREMIUM) },
                                icon = { Icon(Icons.Rounded.WorkspacePremium, contentDescription = "Premium") },
                                label = { Text("Premium") }
                            )
                            NavigationBarItem(
                                selected = state.route == PublicRoute.PROFILE || state.route == PublicRoute.SETTINGS || state.route == PublicRoute.SUPPORT_ABOUT,
                                onClick = { viewModel.navigate(PublicRoute.PROFILE) },
                                icon = { Icon(Icons.Rounded.Person, contentDescription = "Profile") },
                                label = { Text("Profile") }
                            )
                        }
                    }
                ) { padding ->
                    Column(modifier = Modifier.padding(padding)) {
                        state.errorBanner?.let { err ->
                            Surface(color = NearCallPalette.RoseAlert.copy(alpha = 0.25f), modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(err, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                    TextButton(onClick = { viewModel.clearBanners() }) { Text("OK") }
                                }
                            }
                        }
                        state.statusBanner?.let { msg ->
                            Surface(color = NearCallPalette.EmeraldOnline.copy(alpha = 0.25f), modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(msg, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                    TextButton(onClick = { viewModel.clearBanners() }) { Text("OK") }
                                }
                            }
                        }

                        when (state.route) {
                            PublicRoute.HOME -> PublicHomeScreen(state, viewModel)
                            PublicRoute.CONTACTS -> ContactsScreen(
                                state = state,
                                viewModel = viewModel,
                                onRequestContactsPermission = { contactsLauncher.launch(Manifest.permission.READ_CONTACTS) },
                                onRequestMicPermission = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                            )
                            PublicRoute.RECENT_CALLS -> RecentCallsScreen(state, viewModel)
                            PublicRoute.BLUETOOTH_AUDIO -> BluetoothAudioScreen(
                                state = state,
                                viewModel = viewModel,
                                onRequestBluetoothPermission = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                        btLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                                    }
                                }
                            )
                            PublicRoute.PREMIUM -> PremiumScreen(state, viewModel)
                            PublicRoute.CHECKOUT -> CheckoutScreen(state, viewModel)
                            PublicRoute.PROFILE -> ProfileSafetyScreen(state, viewModel)
                            PublicRoute.SETTINGS -> SettingsScreen(state, viewModel)
                            PublicRoute.SUPPORT_ABOUT -> SupportAboutScreen(state, viewModel)
                            else -> PublicHomeScreen(state, viewModel)
                        }
                    }
                }
            }
        }
    }
}
