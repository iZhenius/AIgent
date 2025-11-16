package com.izhenius.aigent.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.izhenius.aigent.data.database.entity.ChatMessage
import com.izhenius.aigent.domain.model.AssistantType

@Dao
abstract class ChatDao {
    
    /**
     * Helper function for inserting messages
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertMessages(messages: List<ChatMessage>)
    
    /**
     * Insert one ChatMessage entity
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertMessage(message: ChatMessage)
    
    /**
     * Get all ChatMessage entities without filtering by AssistantType
     */
    @Query("SELECT * FROM chat_messages ORDER BY timestamp ASC")
    abstract suspend fun getMessages(): List<ChatMessage>
    
    /**
     * Get all ChatMessage entities filtered by AssistantType
     */
    @Query("SELECT * FROM chat_messages WHERE assistantType = :assistantType ORDER BY timestamp ASC")
    abstract suspend fun getMessagesByAssistantType(assistantType: AssistantType): List<ChatMessage>
    
    /**
     * Delete all ChatMessage entities without filtering by AssistantType
     */
    @Query("DELETE FROM chat_messages")
    abstract suspend fun deleteMessages()
    
    /**
     * Delete all ChatMessage entities filtered by AssistantType
     */
    @Query("DELETE FROM chat_messages WHERE assistantType = :assistantType")
    abstract suspend fun deleteMessagesByAssistantType(assistantType: AssistantType)
}
