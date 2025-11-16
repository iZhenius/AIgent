package com.izhenius.aigent.presentation.viewmodel

import android.util.Log
import com.izhenius.aigent.domain.model.AiModelEntity
import com.izhenius.aigent.domain.model.AiTemperatureEntity
import com.izhenius.aigent.domain.model.AssistantType
import com.izhenius.aigent.domain.model.ChatMessageDataEntity
import com.izhenius.aigent.domain.model.ChatMessageEntity
import com.izhenius.aigent.domain.model.ChatRoleEntity
import com.izhenius.aigent.domain.model.TokenDataEntity
import com.izhenius.aigent.domain.repository.ChatRepository
import com.izhenius.aigent.domain.repository.HFRepository
import com.izhenius.aigent.domain.repository.OpenAiRepository
import com.izhenius.aigent.presentation.mvi.ChatUiAction
import com.izhenius.aigent.presentation.mvi.ChatUiReducer
import com.izhenius.aigent.presentation.mvi.ChatUiReducer.assistantTypeChange
import com.izhenius.aigent.presentation.mvi.ChatUiReducer.contentLoading
import com.izhenius.aigent.presentation.mvi.ChatUiReducer.contentLoadingFinish
import com.izhenius.aigent.presentation.mvi.ChatUiReducer.messagesChange
import com.izhenius.aigent.presentation.mvi.ChatUiState
import com.izhenius.aigent.presentation.mvi.MviViewModel
import com.izhenius.aigent.util.launch
import kotlinx.coroutines.Job

class ChatViewModel(
    private val openAiRepository: OpenAiRepository,
    private val hfRepository: HFRepository,
    private val chatRepository: ChatRepository,
) : MviViewModel<ChatUiState, ChatUiAction>() {

    private var sendMessageJob: Job? = null

    init {
        loadMessages()
    }

    override fun setInitialUiState(): ChatUiState {
        return ChatUiReducer.initial(
            assistantType = AssistantType.BUDDY,
            aiTemperature = AiTemperatureEntity.LOW,
            aiModel = AiModelEntity.GPT_5_NANO,
            availableAiModels = listOf(
                AiModelEntity.GPT_5_NANO,
                AiModelEntity.GPT_5_MINI,
                AiModelEntity.GPT_5,
            ),
        )
    }

    override fun onUiAction(uiAction: ChatUiAction) {
        when (uiAction) {
            is ChatUiAction.OnSendMessage -> sendMessage(uiAction.text)
            is ChatUiAction.OnChangeAssistantType -> updateAssistantType(uiAction.assistantType)
            is ChatUiAction.OnChangeTemperatureLevel -> updateTemperatureLevel(uiAction.aiTemperature)
            is ChatUiAction.OnChangeModel -> updateModel(uiAction.aiModel)
            is ChatUiAction.OnClearChat -> clearChat()
            is ChatUiAction.OnIsSummarizationNeededCheck -> handleOnIsSummarizationNeededCheck(uiAction.isChecked)
        }
    }

    private fun updateAssistantType(assistantType: AssistantType) {
        updateUiState {
            assistantTypeChange(assistantType)
        }
    }

    private fun updateTemperatureLevel(aiTemperature: AiTemperatureEntity) {
        updateUiState {
            copy(aiTemperature = aiTemperature)
        }
    }

    private fun updateModel(aiModel: AiModelEntity) {
        updateUiState {
            copy(aiModel = aiModel)
        }
    }

    private fun clearChat() {
        launch(
            onError = {
                Log.e("ChatViewModel", "Error clearing chat", it)
                updateUiState { contentLoadingFinish() }
            },
        ) {
            chatRepository.deleteMessagesByAssistantType(uiState.assistantType)
            updateUiState {
                messagesChange(
                    messages = uiState.messages - uiState.assistantType,
                    isLoading = false,
                )
            }
        }
    }

    private fun handleOnIsSummarizationNeededCheck(isChecked: Boolean) {
        updateUiState { copy(isSummarizationNeeded = isChecked) }

        launch(
            onError = {
                Log.e("ChatViewModel", "Error summarizing messages", it)
                updateUiState { contentLoadingFinish() }
            },
        ) {
            updateUiState { contentLoading() }

            var summarizationMessage: ChatMessageEntity? = null
            val fromLastSummarizationMessages: List<ChatMessageEntity> = getFromLastSummarizationMessages()
            if (uiState.isSummarizationNeeded && checkIfSummarizationThresholdReached(fromLastSummarizationMessages)) {
                summarizationMessage = summariseMessages(fromLastSummarizationMessages)
                chatRepository.saveMessage(uiState.assistantType, summarizationMessage)
            }

            val updatedBySummarizationMessages = uiState.currentMessages + listOfNotNull(summarizationMessage)

            updateUiState {
                messagesChange(
                    messages = uiState.messages + (uiState.assistantType to updatedBySummarizationMessages),
                    isLoading = false,
                )
            }
        }
    }

    private fun loadMessages() {
        launch(
            onError = {
                Log.e("ChatViewModel", "Error loading messages", it)
                updateUiState { contentLoadingFinish() }
            },
        ) {
            updateUiState { contentLoading() }

            val savedMessages = chatRepository.getMessages()
            updateUiState {
                messagesChange(
                    messages = savedMessages,
                    isLoading = false,
                )
            }
        }
    }

    private fun sendMessage(text: String) {
        if (text.isBlank()) return
        sendMessageJob?.cancel()
        sendMessageJob = launch(
            onError = {
                Log.e("OpenAiRepository", it.stackTraceToString())
                updateUiState { contentLoadingFinish() }
            },
        ) {
            updateUiState { contentLoading() }

            val userMessage = ChatMessageEntity(
                id = System.nanoTime().toString(),
                role = ChatRoleEntity.User,
                data = ChatMessageDataEntity(
                    text = text,
                    aiModel = uiState.aiModel,
                ),
                tokenData = TokenDataEntity(),
            )
            chatRepository.saveMessage(uiState.assistantType, userMessage)
            val updatedByUserMessages = uiState.currentMessages + userMessage
            updateUiState {
                messagesChange(
                    messages = uiState.messages + (uiState.assistantType to updatedByUserMessages),
                    isLoading = true,
                )
            }

            var summarizationMessage: ChatMessageEntity? = null
            val fromLastSummarizationMessages: List<ChatMessageEntity> = getFromLastSummarizationMessages()
            if (uiState.isSummarizationNeeded && checkIfSummarizationThresholdReached(fromLastSummarizationMessages)) {
                summarizationMessage = summariseMessages(fromLastSummarizationMessages)
                chatRepository.saveMessage(uiState.assistantType, summarizationMessage)
            }

            val assistantMessage = sendInput(
                assistantType = uiState.assistantType,
                messages = fromLastSummarizationMessages,
            )
            chatRepository.saveMessage(uiState.assistantType, assistantMessage)

            val updatedByAssistantMessages =
                updatedByUserMessages + listOfNotNull(summarizationMessage, assistantMessage)

            updateUiState {
                messagesChange(
                    messages = uiState.messages + (uiState.assistantType to updatedByAssistantMessages),
                    isLoading = false,
                )
            }
        }
    }

    private fun checkIfSummarizationThresholdReached(
        messages: List<ChatMessageEntity>,
    ): Boolean {
        val assistantMessageCount = messages.count { it.role == ChatRoleEntity.Assistant }
        val isSummarizationThresholdReached = if (assistantMessageCount > 0 && uiState.summarizationThreshold > 0) {
            (assistantMessageCount % uiState.summarizationThreshold) == 0
        } else false
        return isSummarizationThresholdReached
    }

    private fun getFromLastSummarizationMessages(): List<ChatMessageEntity> {
        val messages = uiState.currentMessages
        val lastSummarizationIndex = messages.indexOfLast {
            it.role == ChatRoleEntity.Summarization
        }.coerceAtLeast(0)
        return messages.subList(lastSummarizationIndex, messages.size)
    }

    private suspend fun summariseMessages(
        messages: List<ChatMessageEntity>,
    ): ChatMessageEntity {
        return sendInput(
            assistantType = uiState.assistantType,
            messages = messages,
            isSummarization = true,
        )
    }

    private suspend fun sendInput(
        assistantType: AssistantType,
        messages: List<ChatMessageEntity>,
        isSummarization: Boolean = false,
    ): ChatMessageEntity {
        return when (uiState.aiModel) {
            AiModelEntity.GPT_5,
            AiModelEntity.GPT_5_MINI,
            AiModelEntity.GPT_5_NANO,
                -> {
                openAiRepository.sendInput(
                    assistantType = assistantType,
                    input = messages,
                    aiModel = uiState.aiModel,
                    aiTemperature = uiState.aiTemperature,
                    isSummarization = isSummarization,
                )
            }

            AiModelEntity.ZAI_ORG,
            AiModelEntity.DEEP_SEEK,
            AiModelEntity.KIMI_K2,
                -> {
                hfRepository.sendInput(
                    assistantType = assistantType,
                    input = messages,
                    aiModel = uiState.aiModel,
                    aiTemperature = uiState.aiTemperature,
                    isSummarization = isSummarization,
                )
            }
        }
    }
}
