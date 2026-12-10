package com.example.resqv2

import com.example.resqv2.data.local.entity.ConversationEntity
import com.example.resqv2.data.local.entity.DeviceEntity
import com.example.resqv2.data.local.entity.MessageEntity
import com.example.resqv2.domain.model.TransportType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class UserPreferencesAndDatabaseTest {

    @Test
    fun uuid_generation_isValidFormat() {
        val uuidString = UUID.randomUUID().toString()
        assertNotNull(uuidString)
        assertEquals(36, uuidString.length)
        assertTrue(uuidString.contains("-"))
    }

    @Test
    fun deviceEntity_mapping_isCorrect() {
        val device = DeviceEntity(
            uuid = "test-uuid-1234",
            profileName = "Tester Phone",
            lastConnectionType = TransportType.BLUETOOTH.name,
            isPreviouslyConnected = true
        )

        assertEquals("test-uuid-1234", device.uuid)
        assertEquals("Tester Phone", device.profileName)
        assertEquals("BLUETOOTH", device.lastConnectionType)
        assertTrue(device.isPreviouslyConnected)
    }

    @Test
    fun conversationAndMessage_entityStructure_isCorrect() {
        val conversation = ConversationEntity(
            conversationId = "conv-99",
            conversationName = "ResQ Test Room"
        )
        val message = MessageEntity(
            messageId = "msg-101",
            conversationId = conversation.conversationId,
            senderUuid = "sender-uuid",
            senderName = "Alice",
            messageContent = "Emergency broadcast test message",
            deliveryStatus = "SENT",
            transportType = TransportType.WIFI_DIRECT.name
        )

        assertEquals("conv-99", conversation.conversationId)
        assertEquals("msg-101", message.messageId)
        assertEquals("conv-99", message.conversationId)
        assertEquals("Alice", message.senderName)
        assertEquals("WIFI_DIRECT", message.transportType)
    }
}
