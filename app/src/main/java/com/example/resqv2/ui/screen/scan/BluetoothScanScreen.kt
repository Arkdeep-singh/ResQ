package com.example.resqv2.ui.screen.scan

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.BluetoothSearching
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.resqv2.domain.model.DiscoveredDevice
import com.example.resqv2.transport.bluetooth.BluetoothTransportManager
import com.example.resqv2.ui.theme.ResQRedPrimary
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BluetoothScanScreen(
    bluetoothTransportManager: BluetoothTransportManager,
    onNavigateBack: () -> Unit,
    onNavigateToConversation: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var isBluetoothEnabled by remember {
        mutableStateOf(checkBluetoothEnabled(context))
    }

    var hasPermissions by remember {
        mutableStateOf(checkBluetoothPermissions(context))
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
    bluetoothTransportManager.discoveredDevices.collectAsState()

    val connectionReadyDeviceId by
    bluetoothTransportManager.connectionReadyDeviceId.collectAsState()

    val permissionsToRequest =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_ADVERTISE
            )
        } else {
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasPermissions = checkBluetoothPermissions(context)

        if (hasPermissions && isBluetoothEnabled) {
            bluetoothTransportManager.startAdvertising()
        }
    }

    val enableBluetoothLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        isBluetoothEnabled = checkBluetoothEnabled(context)

        if (hasPermissions && isBluetoothEnabled) {
            bluetoothTransportManager.startAdvertising()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isBluetoothEnabled = checkBluetoothEnabled(context)
                hasPermissions = checkBluetoothPermissions(context)
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            bluetoothTransportManager.stopDiscovery()
        }
    }

    LaunchedEffect(hasPermissions, isBluetoothEnabled) {
        if (hasPermissions && isBluetoothEnabled) {
            bluetoothTransportManager.startAdvertising()
        }
    }

    LaunchedEffect(connectionReadyDeviceId) {
        connectionReadyDeviceId?.let { deviceId ->
            isConnecting = false
            isScanning = false
            connectionError = null

            bluetoothTransportManager.clearConnectionReady()

            onNavigateToConversation(deviceId)
        }
    }

    LaunchedEffect(isConnecting) {
        if (isConnecting) {
            delay(20000)

            if (bluetoothTransportManager.connectedPeerUuid.value == null) {
                isConnecting = false
                connectionError =
                    "Connection timed out. Please try connecting again."
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Bluetooth Discovery",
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
                    containerColor = if (
                        isBluetoothEnabled && hasPermissions
                    ) {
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
                            imageVector = if (
                                isBluetoothEnabled && hasPermissions
                            ) {
                                Icons.Default.CheckCircle
                            } else {
                                Icons.Default.Warning
                            },
                            contentDescription = null,
                            tint = if (
                                isBluetoothEnabled && hasPermissions
                            ) {
                                ResQRedPrimary
                            } else {
                                MaterialTheme.colorScheme.error
                            }
                        )

                        Spacer(modifier = Modifier.width(10.dp))

                        Text(
                            text = when {
                                !hasPermissions -> "Permissions Required"
                                !isBluetoothEnabled -> "Bluetooth Disabled"
                                else -> "Bluetooth Active"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    when {
                        !hasPermissions -> {
                            Text(
                                "Grant Bluetooth permissions to discover nearby ResQ devices."
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            Button(
                                onClick = {
                                    permissionLauncher.launch(
                                        permissionsToRequest
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ResQRedPrimary
                                )
                            ) {
                                Text("Grant Permissions")
                            }
                        }

                        !isBluetoothEnabled -> {
                            Text("Bluetooth is currently turned off.")

                            Spacer(modifier = Modifier.height(12.dp))

                            Button(
                                onClick = {
                                    enableBluetoothLauncher.launch(
                                        Intent(
                                            BluetoothAdapter.ACTION_REQUEST_ENABLE
                                        )
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ResQRedPrimary
                                )
                            ) {
                                Text("Turn On Bluetooth")
                            }
                        }

                        else -> {
                            Text(
                                "Your device is broadcasting its ResQ identity and searching for nearby ResQ devices."
                            )
                        }
                    }
                }
            }

            Button(
                onClick = {
                    if (isScanning) {
                        bluetoothTransportManager.stopDiscovery()
                        isScanning = false
                    } else {
                        bluetoothTransportManager.startDiscovery()
                        isScanning = true
                        connectionError = null
                    }
                },
                enabled = isBluetoothEnabled && hasPermissions && !isConnecting,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ResQRedPrimary
                )
            ) {
                if (isScanning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )

                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Stop BLE Scan")
                } else {
                    Icon(
                        Icons.AutoMirrored.Filled.BluetoothSearching,
                        contentDescription = null
                    )

                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Scan for ResQ Devices")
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
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Text(
                text = "Discovered ResQ Devices (${discoveredDevices.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            if (discoveredDevices.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(
                            alpha = 0.3f
                        )
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (isScanning) {
                                "Searching for nearby ResQ devices..."
                            } else {
                                "Tap scan to discover nearby ResQ devices."
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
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
                            shape = RoundedCornerShape(14.dp),
                            elevation = CardDefaults.cardElevation(
                                defaultElevation = 1.dp
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Bluetooth,
                                    contentDescription = null,
                                    tint = ResQRedPrimary,
                                    modifier = Modifier.size(32.dp)
                                )

                                Spacer(modifier = Modifier.width(16.dp))

                                Column(
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = device.profileName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )

                                    Text(
                                        text = "App UUID: ${device.uuid ?: "Unknown"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                if (device.isPreviouslyConnected) {
                                    Text(
                                        text = "Known Peer",
                                        color = ResQRedPrimary,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelMedium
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

                        bluetoothTransportManager.connectToDevice(device)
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

                        bluetoothTransportManager.connectToDevice(device)
                    },
                    onDone = {
                        selectedDeviceForPopup = null
                    }
                )
            }
        }
    }
}

private fun checkBluetoothEnabled(context: Context): Boolean {
    val bluetoothManager =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager

    return bluetoothManager?.adapter?.isEnabled == true
}

private fun checkBluetoothPermissions(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.checkSelfPermission(
            Manifest.permission.BLUETOOTH_SCAN
        ) == PackageManager.PERMISSION_GRANTED &&
                context.checkSelfPermission(
                    Manifest.permission.BLUETOOTH_CONNECT
                ) == PackageManager.PERMISSION_GRANTED &&
                context.checkSelfPermission(
                    Manifest.permission.BLUETOOTH_ADVERTISE
                ) == PackageManager.PERMISSION_GRANTED
    } else {
        context.checkSelfPermission(
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }
}