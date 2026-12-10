package com.example.resqv2.data.local.entity

import androidx.room.Entity

@Entity(
    tableName = "conversation_participants",
    primaryKeys = ["conversationId", "deviceUuid"]
)
data class ConversationParticipantEntity(
    val conversationId: String,
    val deviceUuid: String,
    val joinedAt: Long = System.currentTimeMillis()
)
