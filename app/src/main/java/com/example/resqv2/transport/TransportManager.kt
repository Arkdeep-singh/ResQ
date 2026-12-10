package com.example.resqv2.transport

import com.example.resqv2.domain.model.DiscoveredDevice
import com.example.resqv2.domain.model.TransportType
import kotlinx.coroutines.flow.StateFlow

interface TransportManager {
    val transportType: TransportType
    val isEnabled: StateFlow<Boolean>
    val discoveredDevices: StateFlow<List<DiscoveredDevice>>

    fun startDiscovery()
    fun stopDiscovery()
    fun connectToDevice(device: DiscoveredDevice)
    fun disconnect()
    fun sendMessage(targetUuid: String, content: String): Boolean
}
