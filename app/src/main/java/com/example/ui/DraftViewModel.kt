package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.DraftEntity
import com.example.data.DraftRepository
import com.example.data.GeneratedHistoryEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed class UiState {
    object Idle : UiState()
    object Loading : UiState()
    data class Success(val text: String) : UiState()
    data class Error(val message: String) : UiState()
}

enum class ChatSender {
    USER, MODEL
}

data class ChatMessage(
    val id: String = java.util.UUID.randomUUID().toString(),
    val sender: ChatSender,
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
    val modelUsed: String? = null,
    val isError: Boolean = false
)

data class ChatRolePreset(
    val title: String,
    val roleName: String,
    val systemInstruction: String,
    val iconName: String = "AutoAwesome"
)

val defaultChatRoles = listOf(
    ChatRolePreset(
        title = "Writing Assistant",
        roleName = "General Writing Assistant",
        systemInstruction = "You are Draftly AI Chatbot, an expert writing assistant and conversational AI. Help users brainstorm, outline, draft, refine, proofread, translate, and polish messages, emails, blog posts, social media captions, and professional correspondence.",
        iconName = "Create"
    ),
    ChatRolePreset(
        title = "Creative Copywriter",
        roleName = "Copywriter & Growth Strategist",
        systemInstruction = "You are an expert copywriter and marketing strategist. Help create captivating headlines, persuasive pitch text, viral hooks, and creative storytelling.",
        iconName = "AutoAwesome"
    ),
    ChatRolePreset(
        title = "Tone & Grammar Editor",
        roleName = "Meticulous Grammar & Tone Editor",
        systemInstruction = "You are a meticulous editor and proofreader. Focus on sentence structure, active voice, conciseness, grammar corrections, and refining tone to be formal, polite, or persuasive.",
        iconName = "Spellcheck"
    ),
    ChatRolePreset(
        title = "Social Media Growth",
        roleName = "Social Media Content Specialist",
        systemInstruction = "You are a social media growth manager. Help draft punchy tweets, viral Instagram reels captions, LinkedIn thought-leadership posts, and engaging replies with smart hashtags.",
        iconName = "Share"
    ),
    ChatRolePreset(
        title = "Custom Role",
        roleName = "Custom Role Persona",
        systemInstruction = "",
        iconName = "Tune"
    )
)

class DraftViewModel(private val repository: DraftRepository) : ViewModel() {

    val savedDrafts: StateFlow<List<DraftEntity>> = repository.allDrafts
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val generatedHistory: StateFlow<List<GeneratedHistoryEntity>> = repository.allHistory
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _uiState = MutableStateFlow<UiState>(UiState.Idle)
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    // Form inputs
    private val _promptInput = MutableStateFlow("")
    val promptInput = _promptInput.asStateFlow()

    private val _selectedContentType = MutableStateFlow("Email")
    val selectedContentType = _selectedContentType.asStateFlow()

    private val _selectedTone = MutableStateFlow("Professional")
    val selectedTone = _selectedTone.asStateFlow()

    private val _selectedLanguage = MutableStateFlow("English")
    val selectedLanguage = _selectedLanguage.asStateFlow()

    fun updatePromptInput(value: String) {
        _promptInput.value = value
    }

    fun updateContentType(value: String) {
        _selectedContentType.value = value
    }

    fun updateTone(value: String) {
        _selectedTone.value = value
    }

    fun updateLanguage(value: String) {
        _selectedLanguage.value = value
    }

    fun generateDraft() {
        val prompt = _promptInput.value.trim()
        if (prompt.isEmpty()) {
            _uiState.value = UiState.Error("Please enter what you want to write (e.g., Leave application).")
            return
        }

        _uiState.value = UiState.Loading

        viewModelScope.launch {
            try {
                val result = repository.generateAIDraft(
                    prompt = prompt,
                    contentType = _selectedContentType.value,
                    tone = _selectedTone.value,
                    language = _selectedLanguage.value
                )
                _uiState.value = UiState.Success(result)
            } catch (e: Exception) {
                _uiState.value = UiState.Error(e.message ?: "An unknown network error occurred.")
            }
        }
    }

    fun saveDraft(text: String) {
        viewModelScope.launch {
            val entity = DraftEntity(
                prompt = _promptInput.value,
                contentType = _selectedContentType.value,
                tone = _selectedTone.value,
                generatedText = text
            )
            repository.insertDraft(entity)
        }
    }

    fun deleteDraft(draft: DraftEntity) {
        viewModelScope.launch {
            repository.deleteDraftById(draft.id)
        }
    }

    fun deleteHistory(history: GeneratedHistoryEntity) {
        viewModelScope.launch {
            repository.deleteHistoryById(history.id)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            repository.deleteAllHistory()
        }
    }
    
    fun setEditState(text: String) {
        _uiState.value = UiState.Success(text)
    }

    fun clearState() {
        _uiState.value = UiState.Idle
    }

    // --- Gemini Chatbot State & Logic ---
    private val _chatMessages = MutableStateFlow<List<ChatMessage>>(
        listOf(
            ChatMessage(
                sender = ChatSender.MODEL,
                text = "Hello! I'm your Draftly Gemini AI Chatbot. How can I help you brainstorm, refine writing, or draft new content today?",
                modelUsed = "gemini-3.5-flash"
            )
        )
    )
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _isChatGenerating = MutableStateFlow(false)
    val isChatGenerating: StateFlow<Boolean> = _isChatGenerating.asStateFlow()

    private val _selectedChatModel = MutableStateFlow("gemini-3.5-flash")
    val selectedChatModel: StateFlow<String> = _selectedChatModel.asStateFlow()

    private val _selectedChatRole = MutableStateFlow(defaultChatRoles.first())
    val selectedChatRole: StateFlow<ChatRolePreset> = _selectedChatRole.asStateFlow()

    private val _customSystemInstruction = MutableStateFlow("")
    val customSystemInstruction: StateFlow<String> = _customSystemInstruction.asStateFlow()

    private val _chatInputText = MutableStateFlow("")
    val chatInputText: StateFlow<String> = _chatInputText.asStateFlow()

    fun updateChatInput(value: String) {
        _chatInputText.value = value
    }

    fun updateChatModel(model: String) {
        _selectedChatModel.value = model
    }

    fun updateChatRole(role: ChatRolePreset) {
        _selectedChatRole.value = role
        if (role.title != "Custom Role") {
            _customSystemInstruction.value = role.systemInstruction
        }
    }

    fun updateCustomSystemInstruction(instruction: String) {
        _customSystemInstruction.value = instruction
    }

    fun sendChatMessage(prompt: String? = null) {
        val userText = (prompt ?: _chatInputText.value).trim()
        if (userText.isEmpty() || _isChatGenerating.value) return

        val userMessage = ChatMessage(
            sender = ChatSender.USER,
            text = userText
        )

        val currentList = _chatMessages.value.toMutableList()
        currentList.add(userMessage)
        _chatMessages.value = currentList
        if (prompt == null) {
            _chatInputText.value = ""
        }

        _isChatGenerating.value = true

        val activeModel = _selectedChatModel.value
        val activeSystemInstruction = if (_selectedChatRole.value.title == "Custom Role") {
            _customSystemInstruction.value
        } else {
            _selectedChatRole.value.systemInstruction
        }

        viewModelScope.launch {
            try {
                val responseText = repository.sendChatMessage(
                    messageHistory = currentList.dropLast(1),
                    newPrompt = userText,
                    modelName = activeModel,
                    systemInstructionText = activeSystemInstruction
                )

                val aiMessage = ChatMessage(
                    sender = ChatSender.MODEL,
                    text = responseText,
                    modelUsed = activeModel
                )
                val updatedList = _chatMessages.value.toMutableList()
                updatedList.add(aiMessage)
                _chatMessages.value = updatedList
            } catch (e: Exception) {
                val errorMessage = ChatMessage(
                    sender = ChatSender.MODEL,
                    text = "⚠️ Failed to receive response from Gemini: ${e.message ?: "Unknown error"}",
                    modelUsed = activeModel,
                    isError = true
                )
                val updatedList = _chatMessages.value.toMutableList()
                updatedList.add(errorMessage)
                _chatMessages.value = updatedList
            } finally {
                _isChatGenerating.value = false
            }
        }
    }

    fun clearChat() {
        _chatMessages.value = listOf(
            ChatMessage(
                sender = ChatSender.MODEL,
                text = "Chat history cleared. How can I assist you with your next draft?",
                modelUsed = _selectedChatModel.value
            )
        )
    }
}

class DraftViewModelFactory(private val repository: DraftRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(DraftViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return DraftViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
