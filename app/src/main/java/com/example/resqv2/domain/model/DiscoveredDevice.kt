package com.example.resqv2.domain.model

data class DiscoveredDevice(
    val addressOrId: String,
    val profileName: String,
    val uuid: String? = null,
    val rssi: Int = 0,
    val transportType: TransportType,
    val isPreviouslyConnected: Boolean = false,
    val connectionState: DeviceConnectionState = DeviceConnectionState.DISCONNECTED
)
