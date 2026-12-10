package com.example.resqv2.transport.bluetooth

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.bluetooth.le.BluetoothLeAdvertiser
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.ParcelUuid
import android.util.Log
import com.example.resqv2.data.local.dao.ConversationDao
import com.example.resqv2.data.local.dao.DeviceDao
import com.example.resqv2.data.local.dao.MessageDao
import com.example.resqv2.data.local.entity.ConversationEntity
import com.example.resqv2.data.local.entity.MessageEntity
import com.example.resqv2.data.preferences.UserPreferencesRepository
import com.example.resqv2.domain.model.DeviceConnectionState
import com.example.resqv2.domain.model.DiscoveredDevice
import com.example.resqv2.domain.model.TransportType
import com.example.resqv2.transport.TransportManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.nio.ByteBuffer
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class BluetoothTransportManager(
    private val context: Context,
    private val deviceDao: DeviceDao,
    private val conversationDao: ConversationDao,
    private val messageDao: MessageDao,
    private val userPreferencesRepository: UserPreferencesRepository
) : TransportManager {

    companion object {
        private const val TAG = "ResQ_BT_Transport"

        val RESQ_SERVICE_UUID: ParcelUuid =
            ParcelUuid.fromString("0000FE33-0000-1000-8000-00805F9B34FB")

        val RFCOMM_UUID: UUID =
            UUID.fromString("fa87c0d0-afac-11de-8a39-0800200c9a66")
    }

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val bluetoothManager =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager

    private val bluetoothAdapter: BluetoothAdapter?
        get() = bluetoothManager?.adapter

    override val transportType = TransportType.BLUETOOTH

    private val _isEnabled = MutableStateFlow(false)
    override val isEnabled: StateFlow<Boolean> = _isEnabled.asStateFlow()

    private val _discoveredDevices =
        MutableStateFlow<List<DiscoveredDevice>>(emptyList())

    override val discoveredDevices: StateFlow<List<DiscoveredDevice>> =
        _discoveredDevices.asStateFlow()

    private val _connectedPeerUuid = MutableStateFlow<String?>(null)
    val connectedPeerUuid: StateFlow<String?> =
        _connectedPeerUuid.asStateFlow()

    private val _connectionReadyDeviceId = MutableStateFlow<String?>(null)
    val connectionReadyDeviceId: StateFlow<String?> =
        _connectionReadyDeviceId.asStateFlow()

    private val deviceMap =
        ConcurrentHashMap<String, DiscoveredDevice>()

    private var bleScanner: BluetoothLeScanner? = null
    private var bleAdvertiser: BluetoothLeAdvertiser? = null

    @Volatile
    private var isScanning = false

    @Volatile
    private var isAdvertising = false

    @Volatile
    private var serverSocket: BluetoothServerSocket? = null

    @Volatile
    private var activeSocket: BluetoothSocket? = null

    @Volatile
    private var activeOutputStream: OutputStream? = null

    private val writeMutex = Mutex()

    private var serverJob: kotlinx.coroutines.Job? = null
    private var readerJob: kotlinx.coroutines.Job? = null
    private var clientJob: kotlinx.coroutines.Job? = null

    init {
        checkStatus()
    }

    fun checkStatus() {
        _isEnabled.value = bluetoothAdapter?.isEnabled == true
    }

    fun clearConnectionReady() {
        _connectionReadyDeviceId.value = null
    }

    fun isConnectedTo(uuid: String): Boolean {
        return activeSocket?.isConnected == true &&
                _connectedPeerUuid.value == uuid
    }

    override fun startDiscovery() {
        if (!hasRequiredPermissions()) {
            Log.w(TAG, "Missing Bluetooth permissions")
            return
        }

        val adapter = bluetoothAdapter ?: return

        if (!adapter.isEnabled) {
            checkStatus()
            return
        }

        if (isScanning) return

        bleScanner = adapter.bluetoothLeScanner

        if (bleScanner == null) {
            Log.e(TAG, "BLE scanner unavailable")
            return
        }

        val filters = listOf(
            ScanFilter.Builder()
                .setServiceUuid(RESQ_SERVICE_UUID)
                .build()
        )

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        try {
            bleScanner?.startScan(filters, settings, scanCallback)
            isScanning = true

            startAdvertising()
            startRfcommServer()

            Log.i(TAG, "Bluetooth discovery started")
        } catch (e: Exception) {
            Log.e(TAG, "Unable to start discovery", e)
        }
    }

    override fun stopDiscovery() {
        if (hasRequiredPermissions()) {
            try {
                if (isScanning) {
                    bleScanner?.stopScan(scanCallback)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error stopping BLE scan", e)
            }

            try {
                stopAdvertising()
            } catch (e: Exception) {
                Log.e(TAG, "Error stopping advertising", e)
            }
        }

        isScanning = false

        serverJob?.cancel()
        serverJob = null

        try {
            serverSocket?.close()
        } catch (_: Exception) {
        }

        serverSocket = null

        Log.i(TAG, "Discovery stopped; active connection retained")
    }

    fun startAdvertising() {
        if (!hasRequiredPermissions()) return
        if (isAdvertising) return

        val adapter = bluetoothAdapter ?: return
        if (!adapter.isEnabled) return

        bleAdvertiser = adapter.bluetoothLeAdvertiser

        if (bleAdvertiser == null) {
            Log.w(TAG, "BLE advertising unavailable")
            return
        }

        scope.launch {
            try {
                val userUuid =
                    userPreferencesRepository.getOrCreateInstallationUuid()

                val uuid = UUID.fromString(userUuid)

                val uuidBytes = ByteBuffer.allocate(16)
                    .putLong(uuid.mostSignificantBits)
                    .putLong(uuid.leastSignificantBits)
                    .array()

                val settings = AdvertiseSettings.Builder()
                    .setAdvertiseMode(
                        AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY
                    )
                    .setTxPowerLevel(
                        AdvertiseSettings.ADVERTISE_TX_POWER_HIGH
                    )
                    .setConnectable(true)
                    .build()

                val advertiseData = AdvertiseData.Builder()
                    .addServiceUuid(RESQ_SERVICE_UUID)
                    .addServiceData(RESQ_SERVICE_UUID, uuidBytes)
                    .build()

                val scanResponse = AdvertiseData.Builder()
                    .setIncludeDeviceName(true)
                    .build()

                bleAdvertiser?.startAdvertising(
                    settings,
                    advertiseData,
                    scanResponse,
                    advertiseCallback
                )

                isAdvertising = true

                Log.i(TAG, "Advertising as $userUuid")
            } catch (e: Exception) {
                Log.e(TAG, "Advertising failed", e)
            }
        }
    }

    fun stopAdvertising() {
        if (!isAdvertising || !hasRequiredPermissions()) return

        try {
            bleAdvertiser?.stopAdvertising(advertiseCallback)
        } catch (e: Exception) {
            Log.e(TAG, "Unable to stop advertising", e)
        }

        isAdvertising = false
    }

    override fun connectToDevice(device: DiscoveredDevice) {
        if (!hasRequiredPermissions()) return

        val adapter = bluetoothAdapter ?: return

        clientJob?.cancel()

        clientJob = scope.launch {
            var socket: BluetoothSocket? = null

            try {
                closeActiveSocket()

                val remoteDevice: BluetoothDevice =
                    adapter.getRemoteDevice(device.addressOrId)

                try {
                    adapter.cancelDiscovery()
                } catch (_: Exception) {
                }

                socket = remoteDevice
                    .createInsecureRfcommSocketToServiceRecord(RFCOMM_UUID)

                socket.connect()

                activateSocket(socket)

                Log.i(TAG, "RFCOMM connected to ${device.profileName}")

                sendHello()
                startSocketReader(socket)

            } catch (e: Exception) {
                Log.e(TAG, "Bluetooth connection failed", e)

                try {
                    socket?.close()
                } catch (_: Exception) {
                }

                _connectedPeerUuid.value = null
            }
        }
    }

    private fun startRfcommServer() {
        if (!hasRequiredPermissions()) return
        if (serverJob?.isActive == true) return

        val adapter = bluetoothAdapter ?: return

        serverJob = scope.launch {
            try {
                serverSocket =
                    adapter.listenUsingInsecureRfcommWithServiceRecord(
                        "ResQChat",
                        RFCOMM_UUID
                    )

                Log.i(TAG, "RFCOMM server listening")

                while (isScanning || isAdvertising) {
                    val socket = serverSocket?.accept() ?: break

                    Log.i(TAG, "Incoming RFCOMM connection")

                    activateSocket(socket)
                    sendHello()
                    startSocketReader(socket)
                }

            } catch (e: Exception) {
                if (isScanning || isAdvertising) {
                    Log.e(TAG, "RFCOMM server error", e)
                }
            }
        }
    }

    private fun activateSocket(socket: BluetoothSocket) {
        activeSocket = socket
        activeOutputStream = socket.outputStream
        _connectedPeerUuid.value = null
    }

    private suspend fun sendHello() {
        val userUuid =
            userPreferencesRepository.getOrCreateInstallationUuid()

        val profileName =
            userPreferencesRepository.getProfileName()

        val json = JSONObject().apply {
            put("type", "HELLO")
            put("senderUuid", userUuid)
            put("senderName", profileName)
        }

        writeJson(json)
    }

    private fun startSocketReader(socket: BluetoothSocket) {
        readerJob?.cancel()

        readerJob = scope.launch {
            try {
                val reader = BufferedReader(
                    InputStreamReader(socket.inputStream)
                )

                while (socket.isConnected) {
                    val line = reader.readLine() ?: break

                    if (line.isBlank()) continue

                    handleIncomingData(line)
                }

            } catch (e: Exception) {
                Log.e(TAG, "Socket reader stopped", e)
            } finally {
                if (activeSocket == socket) {
                    closeActiveSocket()
                }
            }
        }
    }

    private suspend fun handleIncomingData(rawJson: String) {
        try {
            val json = JSONObject(rawJson)

            when (json.optString("type")) {
                "HELLO" -> handleHello(json)
                "CHAT" -> parseAndSaveIncomingMessage(json)
                else -> Log.w(TAG, "Unknown Bluetooth packet")
            }

        } catch (e: Exception) {
            Log.e(TAG, "Invalid incoming Bluetooth data", e)
        }
    }

    private suspend fun handleHello(json: JSONObject) {
        val senderUuid = json.getString("senderUuid")
        val senderName = json.optString("senderName", "ResQ Peer")

        if (senderUuid.isBlank()) return

        _connectedPeerUuid.value = senderUuid
        _connectionReadyDeviceId.value = senderUuid

        val now = System.currentTimeMillis()

        conversationDao.insertOrUpdateConversation(
            ConversationEntity(
                conversationId = senderUuid,
                conversationName = senderName,
                createdAt = now,
                updatedAt = now
            )
        )

        Log.i(TAG, "Verified Bluetooth peer: $senderName ($senderUuid)")
    }

    suspend fun sendMessageAwait(
        targetUuid: String,
        content: String,
        messageId: String = UUID.randomUUID().toString(),
        timestamp: Long = System.currentTimeMillis()
    ): Boolean {
        if (!isConnectedTo(targetUuid)) {
            Log.w(TAG, "No verified Bluetooth connection to $targetUuid")
            return false
        }

        return try {
            val userUuid =
                userPreferencesRepository.getOrCreateInstallationUuid()

            val profileName =
                userPreferencesRepository.getProfileName()

            val json = JSONObject().apply {
                put("type", "CHAT")
                put("messageId", messageId)
                put("conversationId", userUuid)
                put("senderUuid", userUuid)
                put("senderName", profileName)
                put("targetUuid", targetUuid)
                put("messageContent", content)
                put("timestamp", timestamp)
                put("deliveryStatus", "SENT")
                put("transportType", "BLUETOOTH")
            }

            writeJson(json)
            true

        } catch (e: Exception) {
            Log.e(TAG, "Bluetooth message sending failed", e)
            false
        }
    }

    private suspend fun writeJson(json: JSONObject) {
        writeMutex.withLock {
            val socket = activeSocket
                ?: throw IllegalStateException("No active Bluetooth socket")

            if (!socket.isConnected) {
                throw IllegalStateException("Bluetooth socket disconnected")
            }

            val output = activeOutputStream
                ?: throw IllegalStateException("Output stream unavailable")

            val data = json.toString() + "\n"

            withContext(Dispatchers.IO) {
                output.write(data.toByteArray(Charsets.UTF_8))
                output.flush()
            }
        }
    }

    override fun sendMessage(
        targetUuid: String,
        content: String
    ): Boolean {
        if (!isConnectedTo(targetUuid)) return false

        scope.launch {
            sendMessageAwait(targetUuid, content)
        }

        return true
    }

    private suspend fun parseAndSaveIncomingMessage(json: JSONObject) {
        try {
            val senderUuid = json.getString("senderUuid")
            val senderName = json.optString("senderName", "ResQ Peer")
            val messageContent = json.getString("messageContent")
            val messageId = json.getString("messageId")
            val timestamp = json.getLong("timestamp")

            if (senderUuid.isBlank()) return

            conversationDao.insertOrUpdateConversation(
                ConversationEntity(
                    conversationId = senderUuid,
                    conversationName = senderName,
                    createdAt = timestamp,
                    updatedAt = timestamp
                )
            )

            messageDao.insertMessage(
                MessageEntity(
                    messageId = messageId,
                    conversationId = senderUuid,
                    senderUuid = senderUuid,
                    senderName = senderName,
                    messageContent = messageContent,
                    timestamp = timestamp,
                    deliveryStatus = "DELIVERED",
                    transportType = "BLUETOOTH"
                )
            )

            Log.i(TAG, "Incoming message saved from $senderName")

        } catch (e: Exception) {
            Log.e(TAG, "Unable to save incoming message", e)
        }
    }

    private fun closeActiveSocket() {
        try {
            readerJob?.cancel()
        } catch (_: Exception) {
        }

        try {
            activeSocket?.close()
        } catch (_: Exception) {
        }

        activeSocket = null
        activeOutputStream = null
        _connectedPeerUuid.value = null
    }

    override fun disconnect() {
        stopDiscovery()
        closeActiveSocket()

        try {
            serverSocket?.close()
        } catch (_: Exception) {
        }

        serverSocket = null
        _connectionReadyDeviceId.value = null
    }

    private val scanCallback = object : ScanCallback() {

        override fun onScanResult(
            callbackType: Int,
            result: ScanResult?
        ) {
            result?.let { handleScanResult(it) }
        }

        override fun onBatchScanResults(results: MutableList<ScanResult>?) {
            results?.forEach { handleScanResult(it) }
        }

        override fun onScanFailed(errorCode: Int) {
            Log.e(TAG, "BLE scan failed: $errorCode")
        }
    }

    private fun handleScanResult(result: ScanResult) {
        val device = result.device ?: return
        val address = device.address
        val record = result.scanRecord ?: return

        val serviceData = record.getServiceData(RESQ_SERVICE_UUID)
            ?: return

        if (serviceData.size < 16) return

        val peerUuid = try {
            val buffer = ByteBuffer.wrap(serviceData)
            UUID(buffer.long, buffer.long).toString()
        } catch (e: Exception) {
            Log.e(TAG, "Invalid peer UUID in advertisement", e)
            return
        }

        val peerName = record.deviceName ?: "ResQ Peer"

        scope.launch {
            try {
                val knownDevice = deviceDao.getDeviceByUuid(peerUuid)

                val discovered = DiscoveredDevice(
                    addressOrId = address,
                    profileName = knownDevice?.profileName ?: peerName,
                    uuid = peerUuid,
                    rssi = result.rssi,
                    transportType = TransportType.BLUETOOTH,
                    isPreviouslyConnected = knownDevice != null,
                    connectionState = DeviceConnectionState.DISCONNECTED
                )

                deviceMap[address] = discovered
                _discoveredDevices.value = deviceMap.values.toList()

            } catch (e: Exception) {
                Log.e(TAG, "Unable to process discovered device", e)
            }
        }
    }

    private val advertiseCallback = object : AdvertiseCallback() {

        override fun onStartSuccess(
            settingsInEffect: AdvertiseSettings?
        ) {
            Log.i(TAG, "BLE advertising started")
        }

        override fun onStartFailure(errorCode: Int) {
            isAdvertising = false
            Log.e(TAG, "BLE advertising failed: $errorCode")
        }
    }

    private fun hasRequiredPermissions(): Boolean {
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
}