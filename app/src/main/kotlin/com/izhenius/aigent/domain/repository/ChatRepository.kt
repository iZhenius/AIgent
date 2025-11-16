package com.izhenius.aigent.domain.repository

import com.izhenius.aigent.domain.model.AssistantType
import com.izhenius.aigent.domain.model.ChatMessageEntity

interface ChatRepository {

    suspend fun saveMessage(assistantType: AssistantType, message: ChatMessageEntity)
    
    suspend fun getMessages(): Map<AssistantType, List<ChatMessageEntity>>
    
    suspend fun deleteMessagesByAssistantType(assistantType: AssistantType)
}
