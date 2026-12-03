package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.*
import com.example.data.repository.AutoReplyRepository
import com.example.domain.AutoReplyEngine
import com.example.ui.SystemHelper
import com.example.widget.AutoReplyWidgetProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: AutoReplyRepository,
    private val appPreferences: AppPreferences,
    private val secureKeyStore: SecureKeyStore,
    private val autoReplyEngine: AutoReplyEngine
) : ViewModel() {

    val settings: StateFlow<AppSettings> = appPreferences.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val apiKeys: StateFlow<List<ApiKeyEntry>> = secureKeyStore.keysFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val appModes: StateFlow<List<AppModeConfigEntity>> = repository.appModes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val chatMessages: StateFlow<List<ChatMessageEntity>> = repository.chatMessages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pendingApprovals: StateFlow<List<ChatMessageEntity>> = repository.pendingApprovals
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val orders: StateFlow<List<OrderEntity>> = repository.orders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val leads: StateFlow<List<LeadEntity>> = repository.leads
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val quickTemplates: StateFlow<List<QuickTemplateEntity>> = repository.quickTemplates
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val contactRules: StateFlow<List<ContactRuleEntity>> = repository.contactRules
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentTokenUsage: StateFlow<List<DailyTokenUsageEntity>> = repository.recentTokenUsage
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val crashLogs: StateFlow<List<CrashLogEntity>> = repository.crashLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val businessProfile: StateFlow<BusinessProfileEntity> = repository.businessProfile
        .map { it ?: BusinessProfileEntity() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BusinessProfileEntity())

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    val todayUsage: StateFlow<DailyTokenUsageEntity> = recentTokenUsage
        .map { list ->
            val today = LocalDate.now().toString()
            list.firstOrNull { it.dateKey == today } ?: DailyTokenUsageEntity(dateKey = today)
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            DailyTokenUsageEntity(dateKey = LocalDate.now().toString())
        )

    fun clearToast() {
        _toastMessage.value = null
    }

    fun toggleEmergencyStop() {
        viewModelScope.launch {
            val stopped = appPreferences.toggleEmergencyStop()
            AutoReplyWidgetProvider.requestRefresh(context)
            _toastMessage.value = if (stopped) "জরুরি স্টপ চালু হয়েছে" else "অটো রিপ্লাই পুনরায় চালু হয়েছে"
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            appPreferences.setOnboardingDone(true)
        }
    }

    fun setAppMode(pkg: String, mode: AppMode) {
        viewModelScope.launch { repository.setAppMode(pkg, mode) }
    }

    fun approvePending(messageId: Long, editedReply: String) {
        viewModelScope.launch {
            val ok = autoReplyEngine.approveAndSendPending(messageId, editedReply)
            _toastMessage.value = if (ok) "রিপ্লাই পাঠানো হয়েছে ও AI শিখে নিয়েছে" else "নোটিফিকেশন টার্গেট পাওয়া যায়নি"
        }
    }

    fun rejectPending(messageId: Long) {
        viewModelScope.launch {
            autoReplyEngine.rejectPending(messageId)
            _toastMessage.value = "রিপ্লাই বাতিল করা হয়েছে"
        }
    }

    fun sendManualReply(msg: ChatMessageEntity, reply: String) {
        viewModelScope.launch {
            val ok = autoReplyEngine.sendManualReplyAndLearn(msg, reply)
            _toastMessage.value = if (ok) "উত্তর পাঠানো হয়েছে ও AI শিখে নিয়েছে" else "AI উত্তরটি শিখে নিয়েছে (টার্গেট মেয়াদোত্তীর্ণ)"
        }
    }

    fun resumeHandover(chatId: String) {
        viewModelScope.launch {
            repository.resumeContactHandover(chatId)
            _toastMessage.value = "এই কন্টাক্টের জন্য AI পুনরায় চালু হয়েছে"
        }
    }

    fun updateOrderStatus(order: OrderEntity, status: OrderStatus) {
        viewModelScope.launch { repository.updateOrderStatus(order, status) }
    }

    fun deleteOrder(id: Long) {
        viewModelScope.launch { repository.deleteOrder(id) }
    }

    fun updateLeadStatus(lead: LeadEntity, status: LeadStatus) {
        viewModelScope.launch { repository.updateLeadStatus(lead, status) }
    }

    fun deleteLead(id: Long) {
        viewModelScope.launch { repository.deleteLead(id) }
    }

    fun exportOrdersCsv() {
        viewModelScope.launch {
            val csv = repository.buildOrdersCsv()
            SystemHelper.shareExportFile(context, "autoreply_orders.csv", csv, "text/csv")
        }
    }

    fun exportLeadsCsv() {
        viewModelScope.launch {
            val csv = repository.buildLeadsCsv()
            SystemHelper.shareExportFile(context, "autoreply_leads.csv", csv, "text/csv")
        }
    }

    fun addApiKey(label: String, key: String) {
        secureKeyStore.addKey(label, key)
        _toastMessage.value = "API Key নিরাপদে সংরক্ষিত হয়েছে"
    }

    fun toggleApiKey(id: String, enabled: Boolean) = secureKeyStore.toggleKey(id, enabled)
    fun removeApiKey(id: String) = secureKeyStore.removeKey(id)

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch { appPreferences.setDarkMode(enabled) }
    }

    fun setAppLanguage(lang: String) {
        viewModelScope.launch { appPreferences.setAppLanguage(lang) }
    }

    fun updateSchedule(enabled: Boolean, start: Int, end: Int, awayOutside: Boolean) {
        viewModelScope.launch {
            appPreferences.updateSchedule(enabled, start, end, awayOutside)
            _toastMessage.value = "সময়সূচি সংরক্ষিত হয়েছে"
        }
    }

    fun updateLimits(hourly: Int, daily: Int, tokens: Int) {
        viewModelScope.launch {
            appPreferences.updateLimits(hourly, daily, tokens)
            _toastMessage.value = "লিমিট আপডেট হয়েছে"
        }
    }

    fun setFollowUpEnabled(enabled: Boolean) {
        viewModelScope.launch { appPreferences.setFollowUpEnabled(enabled) }
    }

    fun setWhitelistOnly(enabled: Boolean) {
        viewModelScope.launch { appPreferences.setWhitelistOnly(enabled) }
    }

    fun setGreetingEnabled(enabled: Boolean) {
        viewModelScope.launch { appPreferences.setGreetingEnabled(enabled) }
    }

    fun addTemplate(keywords: String, reply: String) {
        viewModelScope.launch { repository.addTemplate(keywords, reply) }
    }

    fun toggleTemplate(tpl: QuickTemplateEntity) {
        viewModelScope.launch { repository.toggleTemplate(tpl) }
    }

    fun deleteTemplate(id: Long) {
        viewModelScope.launch { repository.deleteTemplate(id) }
    }

    fun addContactRule(nameOrId: String, type: RuleType) {
        viewModelScope.launch { repository.addContactRule(nameOrId, type) }
    }

    fun deleteContactRule(id: Long) {
        viewModelScope.launch { repository.deleteContactRule(id) }
    }

    fun saveGreetingAndAway(greeting: String, away: String) {
        viewModelScope.launch {
            val current = repository.getProfileOrDefault()
            repository.saveBusinessProfile(current.copy(greetingMessage = greeting, awayMessage = away))
            _toastMessage.value = "স্বাগত ও অ্যাওয়ে মেসেজ সংরক্ষিত হয়েছে"
        }
    }

    fun exportBackup() {
        viewModelScope.launch {
            val json = repository.exportBackupJson()
            SystemHelper.shareExportFile(context, "autoreply_backup.json", json, "application/json")
        }
    }

    fun restoreBackupFromUri(uri: Uri) {
        viewModelScope.launch {
            val raw = runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BufferedReader(InputStreamReader(stream)).readText()
                }.orEmpty()
            }.getOrDefault("")
            val res = repository.restoreBackupJson(raw)
            _toastMessage.value = if (res.isSuccess) "ব্যাকআপ সফলভাবে রিস্টোর হয়েছে" else "ব্যাকআপ ফাইল সঠিক নয়"
        }
    }

    fun clearCrashLogs() {
        viewModelScope.launch { repository.clearCrashLogs() }
    }

    fun clearAllData() {
        viewModelScope.launch {
            repository.clearAllAppData()
            _toastMessage.value = "সব ডাটা মুছে ফেলা হয়েছে"
        }
    }
}
