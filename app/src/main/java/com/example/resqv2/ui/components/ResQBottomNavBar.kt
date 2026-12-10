package com.example.resqv2.ui.components

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.resqv2.ui.navigation.Screen
import com.example.resqv2.ui.theme.ResQRedPrimary

@Composable
fun ResQBottomNavBar(
    currentRoute: String?,
    onNavigate: (String) -> Unit
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .shadow(elevation = 12.dp, shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
    ) {
        NavigationBarItem(
            icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
            label = { Text("Home", fontWeight = FontWeight.SemiBold) },
            selected = currentRoute == Screen.Home.route,
            onClick = {
                if (currentRoute != Screen.Home.route) {
                    onNavigate(Screen.Home.route)
                }
            },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = ResQRedPrimary,
                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                selectedTextColor = ResQRedPrimary,
                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                indicatorColor = ResQRedPrimary.copy(alpha = 0.15f)
            )
        )

        NavigationBarItem(
            icon = { Icon(Icons.Default.ChatBubble, contentDescription = "Messages") },
            label = { Text("Messages", fontWeight = FontWeight.SemiBold) },
            selected = currentRoute == Screen.ChatList.route,
            onClick = {
                if (currentRoute != Screen.ChatList.route) {
                    onNavigate(Screen.ChatList.route)
                }
            },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = ResQRedPrimary,
                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                selectedTextColor = ResQRedPrimary,
                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                indicatorColor = ResQRedPrimary.copy(alpha = 0.15f)
            )
        )

        NavigationBarItem(
            icon = { Icon(Icons.Default.WifiTethering, contentDescription = "Scan") },
            label = { Text("Scan", fontWeight = FontWeight.SemiBold) },
            selected = currentRoute == Screen.ScanOptions.route || currentRoute == Screen.BluetoothScan.route || currentRoute == Screen.WifiDirectScan.route,
            onClick = {
                if (currentRoute != Screen.ScanOptions.route) {
                    onNavigate(Screen.ScanOptions.route)
                }
            },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = ResQRedPrimary,
                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                selectedTextColor = ResQRedPrimary,
                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                indicatorColor = ResQRedPrimary.copy(alpha = 0.15f)
            )
        )

        NavigationBarItem(
            icon = { Icon(Icons.Default.Person, contentDescription = "Profile") },
            label = { Text("Profile", fontWeight = FontWeight.SemiBold) },
            selected = currentRoute == Screen.Profile.route,
            onClick = {
                if (currentRoute != Screen.Profile.route) {
                    onNavigate(Screen.Profile.route)
                }
            },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = ResQRedPrimary,
                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                selectedTextColor = ResQRedPrimary,
                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                indicatorColor = ResQRedPrimary.copy(alpha = 0.15f)
            )
        )
    }
}
