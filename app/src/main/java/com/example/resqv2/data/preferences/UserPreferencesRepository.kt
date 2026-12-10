package com.example.resqv2.data.preferences

import android.bluetooth.BluetoothManager
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_preferences")

class UserPreferencesRepository(private val context: Context) {

    private object PreferencesKeys {
        val INSTALLATION_UUID = stringPreferencesKey("installation_uuid")
        val PROFILE_NAME = stringPreferencesKey("profile_name")
    }

    val userUuidFlow: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[PreferencesKeys.INSTALLATION_UUID] ?: ""
    }

    val profileNameFlow: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[PreferencesKeys.PROFILE_NAME] ?: getInitialProfileName()
    }

    suspend fun getOrCreateInstallationUuid(): String {
        val currentUuid = context.dataStore.data.first()[PreferencesKeys.INSTALLATION_UUID]
        if (!currentUuid.isNullOrEmpty()) {
            return currentUuid
        }
        val newUuid = UUID.randomUUID().toString()
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.INSTALLATION_UUID] = newUuid
        }
        return newUuid
    }

    suspend fun getProfileName(): String {
        val currentName = context.dataStore.data.first()[PreferencesKeys.PROFILE_NAME]
        if (!currentName.isNullOrEmpty()) {
            return currentName
        }
        val defaultName = getInitialProfileName()
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.PROFILE_NAME] = defaultName
        }
        return defaultName
    }

    suspend fun updateProfileName(name: String) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.PROFILE_NAME] = name.trim()
        }
    }

    private fun getInitialProfileName(): String {
        try {
            val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val adapter = bluetoothManager?.adapter
            if ((adapter != null) && !adapter.name.isNullOrBlank()) {
                return adapter.name
            }
        } catch (_: SecurityException) {
            // Permission not yet granted
        } catch (_: Exception) {
            // Bluetooth unavailable
        }
        return "ResQ User"
    }
}
