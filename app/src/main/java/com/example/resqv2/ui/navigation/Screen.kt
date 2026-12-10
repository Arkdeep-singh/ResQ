package com.example.resqv2.ui.navigation

sealed class Screen(val route: String) {
    object Splash : Screen("splash")
    object Home : Screen("home")
    object ScanOptions : Screen("scan_options")
    object BluetoothScan : Screen("bluetooth_scan")
    object WifiDirectScan : Screen("wifi_direct_scan")
    object ChatList : Screen("chat_list")
    object Conversation : Screen("conversation/{conversationId}") {
        fun createRoute(conversationId: String) = "conversation/$conversationId"
    }
    object Profile : Screen("profile")
}
