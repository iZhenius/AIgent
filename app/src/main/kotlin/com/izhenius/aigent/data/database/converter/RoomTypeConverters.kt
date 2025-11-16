package com.izhenius.aigent.data.database.converter

import android.util.Log
import androidx.room.TypeConverter
import com.izhenius.aigent.domain.model.AiModelEntity
import com.izhenius.aigent.domain.model.AssistantType
import com.izhenius.aigent.domain.model.ChatMessageDataEntity
import com.izhenius.aigent.domain.model.ChatMessageEntity
import com.izhenius.aigent.domain.model.ChatRoleEntity
import com.izhenius.aigent.domain.model.TokenDataEntity
import org.json.JSONObject

class RoomTypeConverters {
    
    @TypeConverter
    fun fromAssistantType(assistantType: AssistantType): String {
        return assistantType.name
    }
    
    @TypeConverter
    fun toAssistantType(assistantType: String): AssistantType {
        return AssistantType.valueOf(assistantType)
    }
    
    @TypeConverter
    fun fromChatMessageEntity(message: ChatMessageEntity): String {
        return try {
            val json = JSONObject().apply {
                put("id", message.id)
                put("role", message.role.name)
                put("data", JSONObject().apply {
                    put("text", message.data.text)
                    put("aiModel", message.data.aiModel.name)
                })
                put("tokenData", JSONObject().apply {
                    put("inputTokens", message.tokenData.inputTokens)
                    put("outputTokens", message.tokenData.outputTokens)
                    put("totalTokens", message.tokenData.totalTokens)
                    put("inputCost", message.tokenData.inputCost)
                    put("outputCost", message.tokenData.outputCost)
                    put("totalCost", message.tokenData.totalCost)
                })
            }
            json.toString()
        } catch (e: Exception) {
            Log.e("RoomTypeConverters", "Error serializing ChatMessageEntity", e)
            "{}"
        }
    }
    
    @TypeConverter
    fun toChatMessageEntity(messageJson: String): ChatMessageEntity {
        return try {
            val json = JSONObject(messageJson)
            val id = json.getString("id")
            val role = ChatRoleEntity.valueOf(json.getString("role"))
            
            val dataJson = json.getJSONObject("data")
            val text = dataJson.getString("text")
            val aiModel = AiModelEntity.valueOf(dataJson.getString("aiModel"))
            val data = ChatMessageDataEntity(text = text, aiModel = aiModel)
            
            val tokenDataJson = json.getJSONObject("tokenData")
            val tokenData = TokenDataEntity(
                inputTokens = tokenDataJson.optInt("inputTokens", 0),
                outputTokens = tokenDataJson.optInt("outputTokens", 0),
                totalTokens = tokenDataJson.optInt("totalTokens", 0),
                inputCost = tokenDataJson.optDouble("inputCost", 0.0),
                outputCost = tokenDataJson.optDouble("outputCost", 0.0),
                totalCost = tokenDataJson.optDouble("totalCost", 0.0)
            )
            
            ChatMessageEntity(
                id = id,
                role = role,
                data = data,
                tokenData = tokenData
            )
        } catch (e: Exception) {
            Log.e("RoomTypeConverters", "Error deserializing ChatMessageEntity", e)
            // Return a default/empty ChatMessageEntity as fallback
            ChatMessageEntity(
                id = "",
                role = ChatRoleEntity.User,
                data = ChatMessageDataEntity(text = "", aiModel = AiModelEntity.GPT_5),
                tokenData = TokenDataEntity()
            )
        }
    }
}

