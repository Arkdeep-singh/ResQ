package com.example.resqv2.transport.wifidirect

import android.Manifest
import android.content.Context
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pDeviceList
import android.net.wifi.p2p.WifiP2pInfo
import android.net.wifi.p2p.WifiP2pManager
import android.os.Build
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.util.UUID

class WifiDirectTransportManager(
    private val context: Context,
    private val deviceDao: DeviceDao,
    private val conversationDao: ConversationDao,
    private val messageDao: MessageDao,
    private val userPreferencesRepository: UserPreferencesRepository
) : TransportManager {

    companion object {
        private const val TAG = "RESQ_WIFI_DIRECT"
        private const val SOCKET_PORT = 8888
    }

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val wifiP2pManager =
        context.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager

    private var channel: WifiP2pManager.Channel? = null
    private var receiver: WifiP2pBroadcastReceiver? = null
    private var isReceiverRegistered = false

    override val transportType = TransportType.WIFI_DIRECT

    private val _isEnabled = MutableStateFlow(false)
    override val isEnabled: StateFlow<Boolean> = _isEnabled.asStateFlow()

    private val _discoveredDevices =
        MutableStateFlow<List<DiscoveredDevice>>(emptyList())

    override val discoveredDevices: StateFlow<List<DiscoveredDevice>> =
        _discoveredDevices.asStateFlow()

    private val _connectionReadyDeviceId = MutableStateFlow<String?>(null)
    val connectionReadyDeviceId: StateFlow<String?> =
        _connectionReadyDeviceId.asStateFlow()

    private val _connectedPeerUuid = MutableStateFlow<String?>(null)
    val connectedPeerUuid: StateFlow<String?> =
        _connectedPeerUuid.asStateFlow()

    private var serverSocket: ServerSocket? = null
    private var serverJob: Job? = null
    private var clientJob: Job? = null

    @Volatile
    private var activeSocket: Socket? = null

    private val socketLock = Any()

    init {
        channel = wifiP2pManager?.initialize(
            context,
            context.mainLooper,
            null
        )
    }

    fun clearConnectionReady() {
        _connectionReadyDeviceId.value = null
    }

    fun setWifiP2pEnabled(enabled: Boolean) {
        _isEnabled.value = enabled
    }

    fun isConnectedTo(uuid: String): Boolean {
        val socket = activeSocket
        return _connectedPeerUuid.value == uuid &&
                socket != null &&
                socket.isConnected &&
                !socket.isClosed
    }

    override fun startDiscovery() {
        if (!hasRequiredPermissions()) {
            Log.e(TAG, "Missing Wi-Fi Direct permissions")
            return
        }

        val manager = wifiP2pManager ?: return
        val ch = channel ?: return

        registerReceiver()

        try {
            manager.discoverPeers(
                ch,
                object : WifiP2pManager.ActionListener {
                    override fun onSuccess() {
                        Log.i(TAG, "Peer discovery started")
                    }

                    override fun onFailure(reasonCode: Int) {
                        Log.e(TAG, "Discovery failed: $reasonCode")
                    }
                }
            )
        } catch (e: SecurityException) {
            Log.e(TAG, "Discovery security exception", e)
        }
    }

    override fun stopDiscovery() {
        if (!hasRequiredPermissions()) return

        try {
            wifiP2pManager?.stopPeerDiscovery(channel, null)
        } catch (e: Exception) {
            Log.e(TAG, "Stop discovery error", e)
        }
    }

    fun onPeersAvailable(peerList: WifiP2pDeviceList) {
        scope.launch {
            val list = peerList.deviceList.map { device ->
                DiscoveredDevice(
                    addressOrId = device.deviceAddress,
                    profileName = device.deviceName.ifBlank {
                        "ResQ P2P Device"
                    },
                    uuid = null,
                    rssi = -60,
                    transportType = TransportType.WIFI_DIRECT,
                    isPreviouslyConnected = false,
                    connectionState = DeviceConnectionState.DISCONNECTED
                )
            }

            _discoveredDevices.value = list
            Log.d(TAG, "Peer list updated: ${list.size}")
        }
    }

    override fun connectToDevice(device: DiscoveredDevice) {
        if (!hasRequiredPermissions()) {
            Log.e(TAG, "Missing permissions for connection")
            return
        }

        val manager = wifiP2pManager ?: return
        val ch = channel ?: return

        _connectionReadyDeviceId.value = null
        _connectedPeerUuid.value = null

        registerReceiver()

        val config = WifiP2pConfig().apply {
            deviceAddress = device.addressOrId
        }

        try {
            manager.connect(
                ch,
                config,
                object : WifiP2pManager.ActionListener {
                    override fun onSuccess() {
                        Log.i(TAG, "Connection request submitted")
                    }

                    override fun onFailure(reasonCode: Int) {
                        Log.e(TAG, "Connection request failed: $reasonCode")
                    }
                }
            )
        } catch (e: SecurityException) {
            Log.e(TAG, "Connection security exception", e)
        }
    }

    fun onConnectionInfoAvailable(info: WifiP2pInfo) {
        if (!info.groupFormed) return

        if (info.isGroupOwner) {
            Log.i(TAG, "This device is Group Owner")
            startP2pServerSocket()
        } else {
            val ownerAddress =
                info.groupOwnerAddress?.hostAddress ?: return

            Log.i(TAG, "This device is Client: $ownerAddress")
            startP2pClientSocket(ownerAddress)
        }
    }

    private fun startP2pServerSocket() {
        if (serverJob?.isActive == true) return

        serverJob = scope.launch {
            try {
                serverSocket?.close()

                val server = ServerSocket(SOCKET_PORT)
                serverSocket = server

                Log.i(TAG, "TCP server listening on $SOCKET_PORT")

                while (!server.isClosed) {
                    val socket = server.accept()

                    setActiveSocket(socket)

                    Log.i(TAG, "TCP client connected")

                    startSocketReader(socket)
                    sendHello(socket)
                }
            } catch (e: Exception) {
                if (serverSocket?.isClosed != true) {
                    Log.e(TAG, "TCP server error", e)
                }
            }
        }
    }

    private fun startP2pClientSocket(hostAddress: String) {
        if (clientJob?.isActive == true) return

        clientJob = scope.launch {
            var connected = false

            for (attempt in 1..10) {
                try {
                    val socket = Socket()

                    socket.bind(null)

                    socket.connect(
                        InetSocketAddress(hostAddress, SOCKET_PORT),
                        5000
                    )

                    setActiveSocket(socket)
                    connected = true

                    Log.i(TAG, "TCP connected to $hostAddress")

                    startSocketReader(socket)
                    sendHello(socket)

                    break
                } catch (e: Exception) {
                    Log.w(
                        TAG,
                        "Connection attempt $attempt failed: ${e.message}"
                    )

                    delay(1500)
                }
            }

            if (!connected) {
                Log.e(TAG, "TCP connection failed after 10 attempts")
            }
        }
    }

    private fun setActiveSocket(socket: Socket) {
        synchronized(socketLock) {
            try {
                activeSocket?.close()
            } catch (_: Exception) {
            }

            activeSocket = socket
        }
    }

    private suspend fun sendHello(socket: Socket) {
        try {
            val userUuid =
                userPreferencesRepository.getOrCreateInstallationUuid()

            val profileName =
                userPreferencesRepository.getProfileName()

            val json = JSONObject().apply {
                put("type", "HELLO")
                put("senderUuid", userUuid)
                put("senderName", profileName)
            }

            synchronized(socketLock) {
                if (activeSocket !== socket || socket.isClosed) {
                    return
                }

                socket.getOutputStream().apply {
                    write(
                        (json.toString() + "\n")
                            .toByteArray(StandardCharsets.UTF_8)
                    )
                    flush()
                }
            }

            Log.i(TAG, "HELLO sent: $userUuid")
        } catch (e: Exception) {
            Log.e(TAG, "HELLO transmission failed", e)
        }
    }

    private fun startSocketReader(socket: Socket) {
        scope.launch {
            try {
                val reader = BufferedReader(
                    InputStreamReader(
                        socket.getInputStream(),
                        StandardCharsets.UTF_8
                    )
                )

                while (true) {
                    val line = reader.readLine() ?: break

                    if (line.isBlank()) continue

                    handleIncomingData(line)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Socket reader failed", e)
            } finally {
                synchronized(socketLock) {
                    if (activeSocket === socket) {
                        activeSocket = null
                        _connectedPeerUuid.value = null
                    }
                }

                try {
                    socket.close()
                } catch (_: Exception) {
                }
            }
        }
    }

    private suspend fun handleIncomingData(rawJson: String) {
        try {
            val json = JSONObject(rawJson)

            when (json.optString("type")) {
                "HELLO" -> handleHello(json)
                else -> parseAndSaveIncomingMessage(json)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Incoming data processing failed", e)
        }
    }

    private suspend fun handleHello(json: JSONObject) {
        val remoteUuid = json.getString("senderUuid")
        val remoteName = json.optString("senderName", "ResQ User")

        if (remoteUuid.isBlank()) return

        _connectedPeerUuid.value = remoteUuid
        _connectionReadyDeviceId.value = remoteUuid

        conversationDao.insertOrUpdateConversation(
            ConversationEntity(
                conversationId = remoteUuid,
                conversationName = remoteName,
                updatedAt = System.currentTimeMillis()
            )
        )

        Log.i(TAG, "Peer identity verified: $remoteName ($remoteUuid)")
    }

    private suspend fun parseAndSaveIncomingMessage(json: JSONObject) {
        val senderUuid = json.getString("senderUuid")
        val senderName = json.optString("senderName", "ResQ User")
        val content = json.getString("messageContent")

        val messageId = json.optString(
            "messageId",
            UUID.randomUUID().toString()
        )

        val timestamp = json.optLong(
            "timestamp",
            System.currentTimeMillis()
        )

        conversationDao.insertOrUpdateConversation(
            ConversationEntity(
                conversationId = senderUuid,
                conversationName = senderName,
                updatedAt = timestamp
            )
        )

        messageDao.insertMessage(
            MessageEntity(
                messageId = messageId,
                conversationId = senderUuid,
                senderUuid = senderUuid,
                senderName = senderName,
                messageContent = content,
                timestamp = timestamp,
                deliveryStatus = "DELIVERED",
                transportType = "WIFI_DIRECT"
            )
        )

        Log.i(TAG, "Incoming message saved from $senderName")
    }

    suspend fun sendMessageAwait(
        targetUuid: String,
        content: String
    ): Boolean = withContext(Dispatchers.IO) {

        val socket = activeSocket ?: return@withContext false

        if (!socket.isConnected || socket.isClosed) {
            return@withContext false
        }

        if (_connectedPeerUuid.value != targetUuid) {
            return@withContext false
        }

        try {
            val userUuid =
                userPreferencesRepository.getOrCreateInstallationUuid()

            val profileName =
                userPreferencesRepository.getProfileName()

            val json = JSONObject().apply {
                put("type", "CHAT")
                put("messageId", UUID.randomUUID().toString())
                put("conversationId", targetUuid)
                put("senderUuid", userUuid)
                put("senderName", profileName)
                put("targetUuid", targetUuid)
                put("messageContent", content)
                put("timestamp", System.currentTimeMillis())
                put("transportType", "WIFI_DIRECT")
            }

            synchronized(socketLock) {
                if (activeSocket !== socket || socket.isClosed) {
                    throw IllegalStateException("Socket is no longer active")
                }

                socket.getOutputStream().apply {
                    write(
                        (json.toString() + "\n")
                            .toByteArray(StandardCharsets.UTF_8)
                    )
                    flush()
                }
            }

            true
        } catch (e: Exception) {
            Log.e(TAG, "Message transmission failed", e)
            false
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

    override fun disconnect() {
        stopDiscovery()

        clientJob?.cancel()
        serverJob?.cancel()

        try {
            activeSocket?.close()
            serverSocket?.close()
        } catch (e: Exception) {
            Log.e(TAG, "Socket closing error", e)
        }

        activeSocket = null
        serverSocket = null

        _connectedPeerUuid.value = null
        _connectionReadyDeviceId.value = null

        unregisterReceiver()

        Log.i(TAG, "Wi-Fi Direct disconnected")
    }

    private fun registerReceiver() {
        if (isReceiverRegistered) return

        val intentFilter = IntentFilter().apply {
            addAction(WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_THIS_DEVICE_CHANGED_ACTION)
        }

        receiver = WifiP2pBroadcastReceiver(
            wifiP2pManager,
            channel,
            this
        )

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(
                    receiver,
                    intentFilter,
                    Context.RECEIVER_EXPORTED
                )
            } else {
                context.registerReceiver(receiver, intentFilter)
            }

            isReceiverRegistered = true
        } catch (e: Exception) {
            Log.e(TAG, "Receiver registration failed", e)
        }
    }

    private fun unregisterReceiver() {
        if (!isReceiverRegistered || receiver == null) return

        try {
            context.unregisterReceiver(receiver)
        } catch (e: Exception) {
            Log.e(TAG, "Receiver unregistration failed", e)
        } finally {
            isReceiverRegistered = false
            receiver = null
        }
    }

    private fun hasRequiredPermissions(): Boolean {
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
}