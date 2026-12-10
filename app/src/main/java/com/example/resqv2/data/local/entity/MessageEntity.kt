package com.example.resqv2.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "messages",
    indices = [Index(value = ["conversationId"]), Index(value = ["timestamp"])]
)
data class MessageEntity(
    @PrimaryKey val messageId: String,
    val conversationId: String,
    val senderUuid: String,
    val senderName: String,
    val messageContent: String,
    val timestamp: Long = System.currentTimeMillis(),
    val deliveryStatus: String, // PENDING, SENT, DELIVERED, FAILED
    val transportType: String  // BLUETOOTH, WIFI_DIRECT
)
