package com.example.resqv2.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "devices")
data class DeviceEntity(
    @PrimaryKey val uuid: String,
    val profileName: String,
    val firstConnectedAt: Long = System.currentTimeMillis(),
    val lastConnectedAt: Long = System.currentTimeMillis(),
    val lastConnectionType: String,
    val isPreviouslyConnected: Boolean = true
)
