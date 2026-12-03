package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.*
import com.example.data.repository.AutoReplyRepository
import com.example.domain.AutoReplyEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PlaygroundMessage(
    val isCustomer: Boolean,
    val text: String,
    val tag: String = ""
)

@HiltViewModel
class TrainingViewModel @Inject constructor(
    private val repository: AutoReplyRepository,
    private val autoReplyEngine: AutoReplyEngine
) : ViewModel() {

    val businessProfile: StateFlow<BusinessProfileEntity> = repository.businessProfile
        .map { it ?: BusinessProfileEntity() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BusinessProfileEntity())

    val knowledgeItems: StateFlow<List<KnowledgeItemEntity>> = repository.knowledgeItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val exampleReplies: StateFlow<List<ExampleReplyEntity>> = repository.exampleReplies
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val learnedReplies: StateFlow<List<LearnedReplyEntity>> = repository.learnedReplies
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val contactMemories: StateFlow<List<ContactMemoryEntity>> = repository.contactMemories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _playgroundMessages = MutableStateFlow<List<PlaygroundMessage>>(emptyList())
    val playgroundMessages: StateFlow<List<PlaygroundMessage>> = _playgroundMessages.asStateFlow()

    private val _playgroundLoading = MutableStateFlow(false)
    val playgroundLoading: StateFlow<Boolean> = _playgroundLoading.asStateFlow()

    private val _statusMsg = MutableStateFlow<String?>(null)
    val statusMsg: StateFlow<String?> = _statusMsg.asStateFlow()

    fun clearStatus() {
        _statusMsg.value = null
    }

    fun saveProfile(profile: BusinessProfileEntity) {
        viewModelScope.launch {
            repository.saveBusinessProfile(profile)
            _statusMsg.value = "বিজনেস প্রোফাইল সংরক্ষিত হয়েছে"
        }
    }

    fun addKnowledge(title: String, category: String, content: String) {
        viewModelScope.launch {
            repository.addKnowledge(title, category, content)
            _statusMsg.value = "নতুন তথ্য যোগ হয়েছে"
        }
    }

    fun deleteKnowledge(id: Long) {
        viewModelScope.launch { repository.deleteKnowledge(id) }
    }

    fun importFile(uri: Uri) {
        viewModelScope.launch {
            val res = repository.importKnowledgeFromUri(uri)
            _statusMsg.value = res.fold(
                onSuccess = { count -> if (count > 0) "$count টি তথ্য ইমপোর্ট হয়েছে" else "ফাইল থেকে কোনো টেক্সট পাওয়া যায়নি" },
                onFailure = { "ফাইল ইমপোর্ট ব্যর্থ: ${it.localizedMessage}" }
            )
        }
    }

    fun addExample(question: String, reply: String) {
        viewModelScope.launch {
            repository.addExample(question, reply)
            _statusMsg.value = "উদাহরণ উত্তর যোগ হয়েছে"
        }
    }

    fun deleteExample(id: Long) {
        viewModelScope.launch { repository.deleteExample(id) }
    }

    fun updateLearned(item: LearnedReplyEntity) {
        viewModelScope.launch {
            repository.updateLearnedReply(item)
            _statusMsg.value = "শেখা উত্তর আপডেট হয়েছে"
        }
    }

    fun deleteLearned(id: Long) {
        viewModelScope.launch { repository.deleteLearnedReply(id) }
    }

    fun clearMemory(chatId: String) {
        viewModelScope.launch { repository.clearContactMemory(chatId) }
    }

    fun sendPlaygroundMessage(senderName: String, message: String) {
        if (message.isBlank()) return
        val history = _playgroundMessages.value.map {
            MemoryTurn(if (it.isCustomer) "USER" else "AI", it.text, System.currentTimeMillis())
        }
        _playgroundMessages.value = _playgroundMessages.value + PlaygroundMessage(isCustomer = true, text = message)
        _playgroundLoading.value = true

        viewModelScope.launch {
            val (intentTag, reply) = autoReplyEngine.testInPlayground(senderName, message, history)
            _playgroundMessages.value = _playgroundMessages.value + PlaygroundMessage(
                isCustomer = false,
                text = reply,
                tag = intentTag
            )
            _playgroundLoading.value = false
        }
    }

    fun resetPlayground() {
        _playgroundMessages.value = emptyList()
    }
}
