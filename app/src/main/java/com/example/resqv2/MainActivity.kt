package com.example.resqv2

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.navigation.compose.rememberNavController
import com.example.resqv2.data.local.ResQDatabase
import com.example.resqv2.data.preferences.UserPreferencesRepository
import com.example.resqv2.ui.navigation.ResQNavGraph
import com.example.resqv2.ui.theme.ResQV2Theme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val userPreferencesRepository = UserPreferencesRepository(applicationContext)
        val database = ResQDatabase.getDatabase(applicationContext)

        setContent {
            ResQV2Theme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    val navController = rememberNavController()
                    ResQNavGraph(
                        navController = navController,
                        userPreferencesRepository = userPreferencesRepository,
                        database = database,
                    )
                }
            }
        }
    }
}
