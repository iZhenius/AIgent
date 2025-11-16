package com.izhenius.aigent.data.database.entity

import androidx.room.Entity
import androidx.room.TypeConverters
import com.izhenius.aigent.data.database.converter.RoomTypeConverters
import com.izhenius.aigent.domain.model.AssistantType
import com.izhenius.aigent.domain.model.ChatMessageEntity

@Entity(
    tableName = "chat_messages",
    primaryKeys = ["timestamp", "assistantType"]
)
@TypeConverters(RoomTypeConverters::class)
data class ChatMessage(
    val timestamp: Long,
    val assistantType: AssistantType,
    val message: ChatMessageEntity,
) {
    init {
        // Ensure composite primary key
        require(timestamp > 0) { "Timestamp must be positive" }
    }
}

