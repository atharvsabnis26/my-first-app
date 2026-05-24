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
