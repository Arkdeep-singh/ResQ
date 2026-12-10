package com.example.resqv2.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import com.example.resqv2.data.local.ResQDatabase
import com.example.resqv2.data.local.entity.ConversationEntity
import com.example.resqv2.data.local.entity.MessageEntity
import com.example.resqv2.data.preferences.UserPreferencesRepository
import com.example.resqv2.transport.bluetooth.BluetoothTransportManager
import com.example.resqv2.transport.wifidirect.WifiDirectTransportManager
import com.example.resqv2.ui.screen.chat.ChatListScreen
import com.example.resqv2.ui.screen.chat.ConversationScreen
import com.example.resqv2.ui.screen.home.HomeScreen
import com.example.resqv2.ui.screen.home.SplashScreen
import com.example.resqv2.ui.screen.profile.ProfileScreen
import com.example.resqv2.ui.screen.scan.BluetoothScanScreen
import com.example.resqv2.ui.screen.scan.ScanOptionsScreen
import com.example.resqv2.ui.screen.scan.WifiDirectScanScreen
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun ResQNavGraph(
    navController: NavHostController,
    userPreferencesRepository: UserPreferencesRepository,
    database: ResQDatabase,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var currentUuid by remember { mutableStateOf("") }

    val currentProfileName by userPreferencesRepository.profileNameFlow
        .collectAsState(initial = "ResQ User")

    val conversations by database.conversationDao()
        .getAllConversations()
        .collectAsState(initial = emptyList())

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val bluetoothTransportManager = remember(context, database) {
        BluetoothTransportManager(
            context = context.applicationContext,
            deviceDao = database.deviceDao(),
            conversationDao = database.conversationDao(),
            messageDao = database.messageDao(),
            userPreferencesRepository = userPreferencesRepository,
        )
    }

    val wifiDirectTransportManager = remember(context, database) {
        WifiDirectTransportManager(
            context = context.applicationContext,
            deviceDao = database.deviceDao(),
            conversationDao = database.conversationDao(),
            messageDao = database.messageDao(),
            userPreferencesRepository = userPreferencesRepository,
        )
    }

    LaunchedEffect(Unit) {
        currentUuid = userPreferencesRepository.getOrCreateInstallationUuid()
    }

    NavHost(
        navController = navController,
        startDestination = Screen.Splash.route,
    ) {

        composable(Screen.Splash.route) {
            SplashScreen(
                onGetStarted = {
                    navController.navigate(Screen.Home.route) {
                        popUpTo(Screen.Splash.route) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.Home.route) {
            HomeScreen(
                currentRoute = currentRoute,
                onNavigate = { route ->
                    navController.navigate(route) {
                        popUpTo(Screen.Home.route) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                onNavigateToScan = {
                    navController.navigate(Screen.ScanOptions.route)
                },
                onNavigateToChat = {
                    navController.navigate(Screen.ChatList.route)
                },
                onNavigateToProfile = {
                    navController.navigate(Screen.Profile.route)
                },
            )
        }

        composable(Screen.ScanOptions.route) {
            ScanOptionsScreen(
                currentRoute = currentRoute,
                onNavigate = { route ->
                    navController.navigate(route) {
                        popUpTo(Screen.Home.route) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                onSelectBluetooth = {
                    navController.navigate(Screen.BluetoothScan.route)
                },
                onSelectWifiDirect = {
                    navController.navigate(Screen.WifiDirectScan.route)
                },
                onNavigateBack = {
                    navController.popBackStack()
                },
            )
        }

        composable(Screen.BluetoothScan.route) {
            BluetoothScanScreen(
                bluetoothTransportManager = bluetoothTransportManager,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onNavigateToConversation = { peerUuid ->
                    scope.launch {
                        val existing = database.conversationDao()
                            .getConversationById(peerUuid)

                        if (existing == null) {
                            database.conversationDao().insertOrUpdateConversation(
                                ConversationEntity(
                                    conversationId = peerUuid,
                                    conversationName = "ResQ Peer ($peerUuid)",
                                    createdAt = System.currentTimeMillis(),
                                    updatedAt = System.currentTimeMillis(),
                                ),
                            )
                        }
                    }

                    navController.navigate(
                        Screen.Conversation.createRoute(peerUuid),
                    )
                },
            )
        }

        composable(Screen.WifiDirectScan.route) {
            WifiDirectScanScreen(
                wifiDirectTransportManager = wifiDirectTransportManager,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onNavigateToConversation = { peerUuid ->
                    scope.launch {
                        val existing = database.conversationDao()
                            .getConversationById(peerUuid)

                        if (existing == null) {
                            database.conversationDao().insertOrUpdateConversation(
                                ConversationEntity(
                                    conversationId = peerUuid,
                                    conversationName = "ResQ P2P Peer ($peerUuid)",
                                    createdAt = System.currentTimeMillis(),
                                    updatedAt = System.currentTimeMillis(),
                                ),
                            )
                        }
                    }

                    navController.navigate(
                        Screen.Conversation.createRoute(peerUuid),
                    )
                },
            )
        }

        composable(Screen.ChatList.route) {
            ChatListScreen(
                conversations = conversations,
                currentRoute = currentRoute,
                onNavigate = { route ->
                    navController.navigate(route) {
                        popUpTo(Screen.Home.route) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                onSelectConversation = { id ->
                    navController.navigate(
                        Screen.Conversation.createRoute(id),
                    )
                },
                onNavigateBack = {
                    navController.popBackStack()
                },
            )
        }

        composable(Screen.Conversation.route) { backStackEntry ->

            val conversationId = backStackEntry.arguments
                ?.getString("conversationId") ?: ""

            val messages by database.messageDao()
                .getMessagesForConversation(conversationId)
                .collectAsState(initial = emptyList())

            ConversationScreen(
                conversationId = conversationId,
                currentUserId = currentUuid,
                messages = messages,

                onSendMessage = { text ->

                    if (text.isBlank() || currentUuid.isBlank()) {
                        return@ConversationScreen
                    }

                    scope.launch {

                        val messageId = UUID.randomUUID().toString()
                        val timestamp = System.currentTimeMillis()

                        val bluetoothConnected =
                            bluetoothTransportManager.connectedPeerUuid.value == conversationId

                        val wifiConnected =
                            wifiDirectTransportManager.connectedPeerUuid.value == conversationId

                        val transportType = when {
                            bluetoothConnected -> "BLUETOOTH"
                            wifiConnected -> "WIFI_DIRECT"
                            else -> null
                        }

                        val newMessage = MessageEntity(
                            messageId = messageId,
                            conversationId = conversationId,
                            senderUuid = currentUuid,
                            senderName = currentProfileName,
                            messageContent = text,
                            timestamp = timestamp,
                            deliveryStatus = "PENDING",
                            transportType = transportType ?: "UNKNOWN",
                        )

                        database.messageDao().insertMessage(newMessage)

                        database.conversationDao().insertOrUpdateConversation(
                            ConversationEntity(
                                conversationId = conversationId,
                                conversationName = "ResQ Peer",
                                updatedAt = timestamp,
                            ),
                        )

                        val sent = when (transportType) {
                            "BLUETOOTH" -> {
                                bluetoothTransportManager.sendMessageAwait(
                                    targetUuid = conversationId,
                                    content = text,
                                    messageId = messageId,
                                    timestamp = timestamp,
                                )
                            }

                            "WIFI_DIRECT" -> {
                                wifiDirectTransportManager.sendMessage(
                                    targetUuid = conversationId,
                                    content = text,
                                )
                            }

                            else -> false
                        }

                        database.messageDao().updateMessageStatus(
                            messageId = messageId,
                            status = if (sent) "SENT" else "FAILED",
                        )
                    }
                },

                onNavigateBack = {
                    navController.popBackStack()
                },
            )
        }

        composable(Screen.Profile.route) {
            ProfileScreen(
                currentName = currentProfileName,
                uuid = currentUuid,
                currentRoute = currentRoute,
                onNavigate = { route ->
                    navController.navigate(route) {
                        popUpTo(Screen.Home.route) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                onSaveProfileName = { newName ->
                    scope.launch {
                        userPreferencesRepository.updateProfileName(newName)
                    }
                },
                onNavigateBack = {
                    navController.popBackStack()
                },
            )
        }
    }
}
