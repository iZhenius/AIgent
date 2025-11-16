package com.izhenius.aigent.data.repository

import com.izhenius.aigent.data.database.dao.ChatDao
import com.izhenius.aigent.data.database.entity.ChatMessage
import com.izhenius.aigent.domain.model.AssistantType
import com.izhenius.aigent.domain.model.ChatMessageEntity
import com.izhenius.aigent.domain.repository.ChatRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ChatRepositoryImpl(
    private val chatDao: ChatDao,
) : ChatRepository {

    override suspend fun saveMessage(
        assistantType: AssistantType,
        message: ChatMessageEntity,
    ) {
        withContext(Dispatchers.IO) {
            val timestamp = System.currentTimeMillis()
            val chatMessage = ChatMessage(
                timestamp = timestamp,
                assistantType = assistantType,
                message = message,
            )
            chatDao.insertMessage(chatMessage)
        }
    }

    override suspend fun getMessages(): Map<AssistantType, List<ChatMessageEntity>> {
        return withContext(Dispatchers.IO) {
            val messagesByType = chatDao.getMessages()
                .groupBy { it.assistantType }
                .mapValues { (_, messages) ->
                    messages.map { it.message }
                }
            messagesByType
        }
    }

    override suspend fun deleteMessagesByAssistantType(assistantType: AssistantType) {
        withContext(Dispatchers.IO) {
            chatDao.deleteMessagesByAssistantType(assistantType)
        }
    }
}
