package com.example.resqv2.ui.screen.scan

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiFind
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.resqv2.domain.model.DiscoveredDevice
import com.example.resqv2.transport.wifidirect.WifiDirectTransportManager
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WifiDirectScanScreen(
    wifiDirectTransportManager: WifiDirectTransportManager,
    onNavigateBack: () -> Unit,
    onNavigateToConversation: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var isWifiEnabled by remember {
        mutableStateOf(checkWifiEnabled(context))
    }

    var hasPermissions by remember {
        mutableStateOf(checkWifiPermissions(context))
    }

    var isScanning by remember {
        mutableStateOf(false)
    }

    var isConnecting by remember {
        mutableStateOf(false)
    }

    var connectionError by remember {
        mutableStateOf<String?>(null)
    }

    var selectedDeviceForPopup by remember {
        mutableStateOf<DiscoveredDevice?>(null)
    }

    var isPreviouslyConnectedPopup by remember {
        mutableStateOf(false)
    }

    val discoveredDevices by
    wifiDirectTransportManager.discoveredDevices.collectAsState()

    val connectionReadyDeviceId by
    wifiDirectTransportManager.connectionReadyDeviceId.collectAsState()

    val permissionsToRequest =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(Manifest.permission.NEARBY_WIFI_DEVICES)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasPermissions = checkWifiPermissions(context)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isWifiEnabled = checkWifiEnabled(context)
                hasPermissions = checkWifiPermissions(context)
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            wifiDirectTransportManager.stopDiscovery()
        }
    }

    LaunchedEffect(connectionReadyDeviceId) {
        connectionReadyDeviceId?.let { deviceId ->
            isConnecting = false
            isScanning = false
            connectionError = null

            wifiDirectTransportManager.clearConnectionReady()

            onNavigateToConversation(deviceId)
        }
    }

    LaunchedEffect(isConnecting) {
        if (isConnecting) {
            delay(20000)

            if (wifiDirectTransportManager.connectedPeerUuid.value == null) {
                isConnecting = false
                connectionError =
                    "Connection timed out. Please try again."
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Wi-Fi Direct Discovery",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (isWifiEnabled && hasPermissions) {
                        MaterialTheme.colorScheme.primaryContainer.copy(
                            alpha = 0.4f
                        )
                    } else {
                        MaterialTheme.colorScheme.errorContainer.copy(
                            alpha = 0.4f
                        )
                    }
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isWifiEnabled && hasPermissions) {
                                Icons.Default.CheckCircle
                            } else {
                                Icons.Default.Warning
                            },
                            contentDescription = null
                        )

                        Spacer(modifier = Modifier.width(10.dp))

                        Text(
                            text = when {
                                !hasPermissions -> "Permissions Required"
                                !isWifiEnabled -> "Wi-Fi Disabled"
                                else -> "Wi-Fi Direct Ready"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    when {
                        !hasPermissions -> {
                            Text(
                                "Grant Nearby Wi-Fi Devices permission to discover peers."
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            Button(
                                onClick = {
                                    permissionLauncher.launch(
                                        permissionsToRequest
                                    )
                                }
                            ) {
                                Text("Grant Permissions")
                            }
                        }

                        !isWifiEnabled -> {
                            Text(
                                "Wi-Fi must be enabled for Wi-Fi Direct."
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            Button(
                                onClick = {
                                    context.startActivity(
                                        Intent(Settings.ACTION_WIFI_SETTINGS)
                                    )
                                }
                            ) {
                                Text("Open Wi-Fi Settings")
                            }
                        }

                        else -> {
                            Text(
                                "Ready to discover nearby Wi-Fi Direct devices."
                            )
                        }
                    }
                }
            }

            Button(
                onClick = {
                    if (isScanning) {
                        wifiDirectTransportManager.stopDiscovery()
                        isScanning = false
                    } else {
                        wifiDirectTransportManager.startDiscovery()
                        isScanning = true
                        connectionError = null
                    }
                },
                enabled = isWifiEnabled && hasPermissions && !isConnecting,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                if (isScanning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp
                    )

                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Stop Scanning")
                } else {
                    Icon(
                        Icons.Default.WifiFind,
                        contentDescription = null
                    )

                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Scan using Wi-Fi Direct",
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (isConnecting) {
                Card(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.dp
                        )

                        Spacer(modifier = Modifier.width(12.dp))

                        Text("Connecting and verifying ResQ identity...")
                    }
                }
            }

            connectionError?.let {
                Text(
                    text = it,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Text(
                text = "Discovered Devices (${discoveredDevices.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            if (discoveredDevices.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            if (isScanning) {
                                "Searching for nearby devices..."
                            } else {
                                "Tap scan to discover nearby devices."
                            }
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(discoveredDevices) { device ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isConnecting) {
                                    selectedDeviceForPopup = device
                                    isPreviouslyConnectedPopup =
                                        device.isPreviouslyConnected
                                },
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Wifi,
                                    contentDescription = null,
                                    modifier = Modifier.size(32.dp)
                                )

                                Spacer(modifier = Modifier.width(16.dp))

                                Column(
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        device.profileName,
                                        fontWeight = FontWeight.SemiBold
                                    )

                                    Text(
                                        "Device ID: ${device.addressOrId}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        selectedDeviceForPopup?.let { device ->

            if (isPreviouslyConnectedPopup) {
                WelcomeBackDialog(
                    device = device,
                    onOpenChat = {
                        selectedDeviceForPopup = null
                        isConnecting = true
                        connectionError = null

                        wifiDirectTransportManager.connectToDevice(device)
                    },
                    onDismiss = {
                        selectedDeviceForPopup = null
                    }
                )
            } else {
                NewDeviceAddedDialog(
                    device = device,
                    onStartChat = {
                        selectedDeviceForPopup = null
                        isConnecting = true
                        connectionError = null

                        wifiDirectTransportManager.connectToDevice(device)
                    },
                    onDone = {
                        selectedDeviceForPopup = null
                    }
                )
            }
        }
    }
}

private fun checkWifiEnabled(context: Context): Boolean {
    val wifiManager =
        context.applicationContext.getSystemService(
            Context.WIFI_SERVICE
        ) as? WifiManager

    return wifiManager?.isWifiEnabled == true
}

private fun checkWifiPermissions(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.checkSelfPermission(
            Manifest.permission.NEARBY_WIFI_DEVICES
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        context.checkSelfPermission(
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }
}