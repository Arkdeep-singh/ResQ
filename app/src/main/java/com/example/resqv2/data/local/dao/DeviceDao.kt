package com.example.resqv2.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.resqv2.data.local.entity.DeviceEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DeviceDao {
    @Query("SELECT * FROM devices ORDER BY lastConnectedAt DESC")
    fun getAllDevices(): Flow<List<DeviceEntity>>

    @Query("SELECT * FROM devices WHERE uuid = :uuid LIMIT 1")
    suspend fun getDeviceByUuid(uuid: String): DeviceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateDevice(device: DeviceEntity)

    @Query("UPDATE devices SET lastConnectedAt = :timestamp, lastConnectionType = :connectionType, isPreviouslyConnected = 1 WHERE uuid = :uuid")
    suspend fun updateLastConnection(uuid: String, timestamp: Long, connectionType: String)
}
