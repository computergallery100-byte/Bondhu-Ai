package com.example.ui.state

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.PreferencesManager
import com.example.core.SafetyUtils
import com.example.core.UserPreferences
import com.example.data.AuthHelper
import com.example.data.AuthResult
import com.example.data.BondhuAiRepository
import com.example.data.DeleteAuthOutcome
import com.example.data.FirestoreRepository
import com.example.data.GuestConversationEntity
import com.example.data.GuestLocalDatabase
import com.example.data.GuestMessageEntity
import com.example.data.MediaProcessor
import com.example.data.PdfLoadResult
import com.example.data.UiConversation
import com.example.data.UiMessage
import com.example.ui.theme.ThemeMode
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface GenerationState {
    data object Idle : GenerationState
    data object Loading : GenerationState
    data class Streaming(val text: String) : GenerationState
    data class Success(val text: String) : GenerationState
    data class Error(val message: String) : GenerationState
}

@OptIn(ExperimentalCoroutinesApi::class)
class BondhuAppViewModel(
    private val appContext: Context,
    val preferencesManager: PreferencesManager,
    private val firestoreRepository: FirestoreRepository,
    private val guestDb: GuestLocalDatabase,
    val aiRepository: BondhuAiRepository
) : ViewModel() {

    private val auth: FirebaseAuth = Firebase.auth

    private val _currentUser = MutableStateFlow<FirebaseUser?>(auth.currentUser)
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _authBusy = MutableStateFlow(false)
    val authBusy: StateFlow<Boolean> = _authBusy.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _preferences = MutableStateFlow(UserPreferences())
    val preferences: StateFlow<UserPreferences> = _preferences.asStateFlow()

    private val _preferencesLoaded = MutableStateFlow(false)
    val preferencesLoaded: StateFlow<Boolean> = _preferencesLoaded.asStateFlow()

    private val _historyError = MutableStateFlow<String?>(null)
    val historyError: StateFlow<String?> = _historyError.asStateFlow()

    // Active Chat State
    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    private val _activeToolType = MutableStateFlow("chat")
    val activeToolType: StateFlow<String> = _activeToolType.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<UiMessage>>(emptyList())
    val chatMessages: StateFlow<List<UiMessage>> = _chatMessages.asStateFlow()

    private val _chatGenerating = MutableStateFlow(false)
    val chatGenerating: StateFlow<Boolean> = _chatGenerating.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private var chatJob: Job? = null
    private var messageObserverJob: Job? = null
    private var lastUserPromptForRetry: String? = null

    // Account deletion state
    private val _accountDeleteBusy = MutableStateFlow(false)
    val accountDeleteBusy: StateFlow<Boolean> = _accountDeleteBusy.asStateFlow()
    private val _needsReauthForDelete = MutableStateFlow(false)
    val needsReauthForDelete: StateFlow<Boolean> = _needsReauthForDelete.asStateFlow()

    // Pre-filled prompt transferred from Home Dashboard -> Chat
    private val _pendingChatPrompt = MutableStateFlow<String?>(null)
    val pendingChatPrompt: StateFlow<String?> = _pendingChatPrompt.asStateFlow()

    private val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val user = firebaseAuth.currentUser
        _currentUser.value = user
        if (user != null) {
            viewModelScope.launch {
                preferencesManager.setGuestMode(false)
                val prefs = _preferences.value
                firestoreRepository.ensureUserProfile(
                    displayName = user.displayName ?: "Bondhu User",
                    email = user.email,
                    photoUrl = user.photoUrl?.toString(),
                    language = prefs.language,
                    themeMode = prefs.themeMode.id,
                    voiceLanguage = prefs.voiceLanguage
                )
            }
        }
    }

    init {
        auth.addAuthStateListener(authListener)
        viewModelScope.launch {
            preferencesManager.preferencesFlow.collect { prefs ->
                _preferences.value = prefs
                _preferencesLoaded.value = true
            }
        }
    }

    override fun onCleared() {
        auth.removeAuthStateListener(authListener)
        chatJob?.cancel()
        messageObserverJob?.cancel()
        super.onCleared()
    }

    /** Cloud conversations when signed in; on-device Room conversations in Guest mode. */
    val conversations: StateFlow<List<UiConversation>> = _currentUser
        .flatMapLatest { user ->
            if (user != null) {
                firestoreRepository.observeConversations(user.uid)
                    .map { list ->
                        _historyError.value = null
                        list.map { c ->
                            UiConversation(
                                id = c.id,
                                title = c.title,
                                toolType = c.toolType,
                                preview = c.preview,
                                messageCount = c.messageCount.toInt(),
                                updatedAtMillis = c.updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
                                isLocalOnly = false
                            )
                        }
                    }
                    .catch { error ->
                        val fsErr = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (fsErr == null && error is CancellationException) throw error
                        _historyError.value = (fsErr ?: error).localizedMessage ?: "Failed to sync history."
                        emit(emptyList())
                    }
            } else {
                guestDb.guestHistoryDao().observeConversations()
                    .map { list ->
                        list.map { c ->
                            UiConversation(
                                id = c.id,
                                title = c.title,
                                toolType = c.toolType,
                                preview = c.preview,
                                messageCount = c.messageCount,
                                updatedAtMillis = c.updatedAtMillis,
                                isLocalOnly = true
                            )
                        }
                    }
                    .catch { emit(emptyList()) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val isBengali: Boolean
        get() = _preferences.value.language == "bn"

    fun clearStatusMessage() { _statusMessage.value = null }
    fun clearAuthError() { _authError.value = null }
    fun showToast(msg: String) { _statusMessage.value = msg }

    fun completeOnboarding() {
        viewModelScope.launch { preferencesManager.setOnboardingCompleted(true) }
    }

    fun continueAsGuest() {
        viewModelScope.launch {
            preferencesManager.setOnboardingCompleted(true)
            preferencesManager.setGuestMode(true)
            _authError.value = null
        }
    }

    fun setLanguage(lang: String) {
        viewModelScope.launch {
            preferencesManager.setLanguage(lang)
            if (_currentUser.value != null) {
                val p = _preferences.value
                firestoreRepository.syncPreferences(lang, p.themeMode.id, p.voiceLanguage)
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferencesManager.setThemeMode(mode)
            if (_currentUser.value != null) {
                val p = _preferences.value
                firestoreRepository.syncPreferences(p.language, mode.id, p.voiceLanguage)
            }
        }
    }

    fun setVoiceLanguage(localeTag: String) {
        viewModelScope.launch {
            preferencesManager.setVoiceLanguage(localeTag)
            if (_currentUser.value != null) {
                val p = _preferences.value
                firestoreRepository.syncPreferences(p.language, p.themeMode.id, localeTag)
            }
        }
    }

    fun setSpeechRate(rate: Float) {
        viewModelScope.launch { preferencesManager.setSpeechRate(rate) }
    }

    fun acceptMediaConsent() {
        viewModelScope.launch { preferencesManager.setMediaUploadConsentAccepted(true) }
    }

    fun signInWithGoogle(context: Context, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _authBusy.value = true
            _authError.value = null
            when (val res = AuthHelper.signInWithGoogle(context)) {
                is AuthResult.Success -> {
                    preferencesManager.setOnboardingCompleted(true)
                    preferencesManager.setGuestMode(false)
                    _authBusy.value = false
                    onSuccess()
                }
                is AuthResult.Cancelled -> {
                    _authBusy.value = false
                }
                is AuthResult.Error -> {
                    _authBusy.value = false
                    _authError.value = res.message
                }
            }
        }
    }

    fun signOut(context: Context, onComplete: () -> Unit) {
        viewModelScope.launch {
            messageObserverJob?.cancel()
            chatJob?.cancel()
            _activeConversationId.value = null
            _chatMessages.value = emptyList()
            AuthHelper.signOut(context) {
                viewModelScope.launch {
                    preferencesManager.setGuestMode(false)
                    onComplete()
                }
            }
        }
    }

    fun queueChatPrompt(prompt: String) {
        _pendingChatPrompt.value = prompt.trim()
    }

    fun consumePendingChatPrompt(): String? {
        val value = _pendingChatPrompt.value
        _pendingChatPrompt.value = null
        return value
    }

    fun startNewConversation(toolType: String = "chat") {
        chatJob?.cancel()
        messageObserverJob?.cancel()
        _activeConversationId.value = null
        _activeToolType.value = toolType
        _chatMessages.value = emptyList()
        _chatGenerating.value = false
        _chatError.value = null
        lastUserPromptForRetry = null
    }

    fun openConversation(conversationId: String, toolType: String = "chat") {
        chatJob?.cancel()
        messageObserverJob?.cancel()
        _activeConversationId.value = conversationId
        _activeToolType.value = toolType
        _chatGenerating.value = false
        _chatError.value = null

        val user = _currentUser.value
        messageObserverJob = viewModelScope.launch {
            if (user != null) {
                firestoreRepository.observeMessages(user.uid, conversationId)
                    .map { msgs ->
                        msgs.map { m ->
                            UiMessage(
                                id = m.id,
                                role = m.role,
                                content = m.content,
                                hasAttachment = m.hasAttachment,
                                attachmentLabel = m.attachmentLabel,
                                errorFlag = m.errorFlag,
                                createdAtMillis = m.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                            )
                        }
                    }
                    .catch { error ->
                        val fsErr = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (fsErr == null && error is CancellationException) throw error
                        _chatError.value = (fsErr ?: error).localizedMessage ?: "Failed to load messages."
                    }
                    .collect { msgs ->
                        if (!_chatGenerating.value) {
                            _chatMessages.value = msgs
                        }
                    }
            } else {
                guestDb.guestHistoryDao().observeMessages(conversationId)
                    .collect { msgs ->
                        if (!_chatGenerating.value) {
                            _chatMessages.value = msgs.map { m ->
                                UiMessage(
                                    id = m.id,
                                    role = m.role,
                                    content = m.content,
                                    hasAttachment = m.hasAttachment,
                                    attachmentLabel = m.attachmentLabel,
                                    errorFlag = m.errorFlag,
                                    createdAtMillis = m.createdAtMillis
                                )
                            }
                        }
                    }
            }
        }
    }

    fun sendMessage(rawPrompt: String, toolType: String = _activeToolType.value) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty() || _chatGenerating.value) return

        if (!SafetyUtils.isNetworkAvailable(appContext)) {
            _chatError.value = if (isBengali) {
                "ইন্টারনেট সংযোগ নেই। অনলাইন হয়ে আবার চেষ্টা করুন।"
            } else {
                "No internet connection. Please reconnect and try again."
            }
            return
        }

        _chatError.value = null
        lastUserPromptForRetry = prompt
        val priorHistory = _chatMessages.value.toList()
        val tempUserMsg = UiMessage(
            id = "local_u_${UUID.randomUUID()}",
            role = "user",
            content = prompt,
            createdAtMillis = System.currentTimeMillis()
        )
        val tempAiId = "local_a_${UUID.randomUUID()}"
        val placeholderAiMsg = UiMessage(
            id = tempAiId,
            role = "assistant",
            content = "",
            isStreaming = true,
            createdAtMillis = System.currentTimeMillis() + 1
        )
        _chatMessages.value = priorHistory + tempUserMsg + placeholderAiMsg
        _chatGenerating.value = true

        chatJob = viewModelScope.launch {
            val user = _currentUser.value
            val convId = ensureActiveConversation(title = prompt.take(48), toolType = toolType, preview = prompt)
            persistMessage(convId, "user", prompt, false, null, false, priorHistory.size + 1, user != null)

            try {
                val reply = aiRepository.streamChatTurn(
                    historyMessages = priorHistory,
                    userPrompt = prompt,
                    onChunk = { accumulated ->
                        _chatMessages.value = _chatMessages.value.map { msg ->
                            if (msg.id == tempAiId) msg.copy(content = accumulated, isStreaming = true) else msg
                        }
                    }
                )
                val finalText = reply.trim()
                if (finalText.isNotEmpty()) {
                    _chatMessages.value = _chatMessages.value.map { msg ->
                        if (msg.id == tempAiId) msg.copy(content = finalText, isStreaming = false, errorFlag = false) else msg
                    }
                    persistMessage(convId, "assistant", finalText, false, null, false, priorHistory.size + 2, user != null)
                } else {
                    val emptyMsg = if (isBengali) "মডেল কোনো উত্তর দেয়নি। আবার চেষ্টা করুন।" else "Model returned an empty response."
                    _chatMessages.value = _chatMessages.value.map { msg ->
                        if (msg.id == tempAiId) msg.copy(content = emptyMsg, isStreaming = false, errorFlag = true) else msg
                    }
                    _chatError.value = emptyMsg
                }
            } catch (e: CancellationException) {
                val partial = _chatMessages.value.firstOrNull { it.id == tempAiId }?.content.orEmpty()
                if (partial.isNotBlank()) {
                    _chatMessages.value = _chatMessages.value.map { msg ->
                        if (msg.id == tempAiId) msg.copy(isStreaming = false) else msg
                    }
                    persistMessage(convId, "assistant", partial, false, null, false, priorHistory.size + 2, user != null)
                } else {
                    _chatMessages.value = _chatMessages.value.filterNot { it.id == tempAiId }
                }
                throw e
            } catch (e: Exception) {
                Log.e("BondhuChat", "Chat generation failed", e)
                val friendly = SafetyUtils.friendlyAiError(e, isBengali)
                _chatMessages.value = _chatMessages.value.map { msg ->
                    if (msg.id == tempAiId) msg.copy(content = friendly, isStreaming = false, errorFlag = true) else msg
                }
                _chatError.value = friendly
            } finally {
                _chatGenerating.value = false
            }
        }
    }

    fun stopGeneration() {
        chatJob?.cancel()
        _chatGenerating.value = false
    }

    fun regenerateLastResponse() {
        if (_chatGenerating.value) return
        val messages = _chatMessages.value
        val lastUserIdx = messages.indexOfLast { it.role == "user" }
        if (lastUserIdx == -1) return
        val prompt = messages[lastUserIdx].content
        _chatMessages.value = messages.take(lastUserIdx)
        sendMessage(prompt)
    }

    fun retryLastFailed() {
        val retry = lastUserPromptForRetry ?: return
        val msgs = _chatMessages.value
        if (msgs.lastOrNull()?.errorFlag == true) {
            val trimmed = msgs.dropLast(2)
            _chatMessages.value = trimmed
        }
        sendMessage(retry)
    }

    fun clearActiveConversation() {
        val convId = _activeConversationId.value
        if (convId != null) {
            deleteConversation(convId)
        }
        startNewConversation()
    }

    private suspend fun ensureActiveConversation(title: String, toolType: String, preview: String): String {
        _activeConversationId.value?.let { return it }
        val user = _currentUser.value
        val newId = if (user != null) {
            firestoreRepository.createConversation(title, toolType, preview).getOrElse {
                "conv_${UUID.randomUUID().toString().replace("-", "").take(20)}"
            }
        } else {
            val id = "guest_${UUID.randomUUID().toString().replace("-", "").take(20)}"
            val now = System.currentTimeMillis()
            guestDb.guestHistoryDao().upsertConversation(
                GuestConversationEntity(
                    id = id,
                    title = title.ifBlank { "New Chat" }.take(120),
                    toolType = toolType,
                    preview = preview.take(300),
                    messageCount = 0,
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            )
            id
        }
        _activeConversationId.value = newId
        return newId
    }

    private suspend fun persistMessage(
        conversationId: String,
        role: String,
        content: String,
        hasAttachment: Boolean,
        attachmentLabel: String?,
        errorFlag: Boolean,
        newCount: Int,
        isCloud: Boolean
    ) {
        if (isCloud && _currentUser.value != null) {
            firestoreRepository.addMessage(
                conversationId = conversationId,
                role = role,
                content = content,
                hasAttachment = hasAttachment,
                attachmentLabel = attachmentLabel,
                errorFlag = errorFlag,
                newMessageCount = newCount
            )
        } else {
            val now = System.currentTimeMillis()
            guestDb.guestHistoryDao().upsertMessage(
                GuestMessageEntity(
                    id = "gmsg_${UUID.randomUUID()}",
                    conversationId = conversationId,
                    role = role,
                    content = content,
                    hasAttachment = hasAttachment,
                    attachmentLabel = attachmentLabel,
                    errorFlag = errorFlag,
                    createdAtMillis = now
                )
            )
            val existing = guestDb.guestHistoryDao().getConversation(conversationId)
            if (existing != null) {
                guestDb.guestHistoryDao().upsertConversation(
                    existing.copy(
                        preview = content.replace("\n", " ").trim().take(300),
                        messageCount = newCount,
                        updatedAtMillis = now
                    )
                )
            }
        }
    }

    fun renameConversation(conversationId: String, newTitle: String) {
        val clean = newTitle.trim().take(120)
        if (clean.isEmpty()) return
        viewModelScope.launch {
            if (_currentUser.value != null) {
                firestoreRepository.renameConversation(conversationId, clean)
                    .onSuccess { showToast(if (isBengali) "নাম পরিবর্তন হয়েছে" else "Conversation renamed") }
                    .onFailure { showToast(it.localizedMessage ?: "Rename failed") }
            } else {
                guestDb.guestHistoryDao().renameConversation(conversationId, clean, System.currentTimeMillis())
                showToast(if (isBengali) "নাম পরিবর্তন হয়েছে" else "Conversation renamed")
            }
        }
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            if (_activeConversationId.value == conversationId) {
                startNewConversation()
            }
            if (_currentUser.value != null) {
                firestoreRepository.deleteConversation(conversationId)
                    .onSuccess { showToast(if (isBengali) "চ্যাট মুছে ফেলা হয়েছে" else "Conversation deleted") }
                    .onFailure { showToast(it.localizedMessage ?: "Delete failed") }
            } else {
                guestDb.guestHistoryDao().deleteMessagesForConversation(conversationId)
                guestDb.guestHistoryDao().deleteConversation(conversationId)
                showToast(if (isBengali) "চ্যাট মুছে ফেলা হয়েছে" else "Conversation deleted")
            }
        }
    }

    fun deleteAllHistory() {
        viewModelScope.launch {
            startNewConversation()
            if (_currentUser.value != null) {
                firestoreRepository.deleteAllUserConversations()
                    .onSuccess { showToast(if (isBengali) "সব চ্যাট হিস্ট্রি মুছে ফেলা হয়েছে" else "All cloud history deleted") }
                    .onFailure { showToast(it.localizedMessage ?: "Failed to clear cloud history") }
            } else {
                guestDb.guestHistoryDao().deleteAllMessages()
                guestDb.guestHistoryDao().deleteAllConversations()
                showToast(if (isBengali) "লোকাল চ্যাট হিস্ট্রি মুছে ফেলা হয়েছে" else "Local history cleared")
            }
        }
    }

    fun reportAiResponse(snippet: String, reason: String) {
        viewModelScope.launch {
            val convId = _activeConversationId.value.orEmpty()
            if (_currentUser.value != null) {
                firestoreRepository.submitSafetyReport(convId, snippet, reason)
                    .onSuccess {
                        showToast(if (isBengali) "রিপোর্ট পাঠানো হয়েছে। ধন্যবাদ।" else "Report submitted. Thank you for helping keep Bondhu AI safe.")
                    }
                    .onFailure {
                        showToast(if (isBengali) "রিপোর্ট পাঠাতে ব্যর্থ হয়েছে।" else "Failed to submit report.")
                    }
            } else {
                showToast(
                    if (isBengali) "রিপোর্ট সংরক্ষণের জন্য Google দিয়ে সাইন ইন করুন।"
                    else "Sign in with Google to submit a safety report to our team."
                )
            }
        }
    }

    fun deleteAccount(context: Context, onDeleted: () -> Unit) {
        val user = _currentUser.value ?: run {
            showToast(if (isBengali) "কোনো সাইন ইন অ্যাকাউন্ট নেই।" else "No signed-in account to delete.")
            return
        }
        viewModelScope.launch {
            _accountDeleteBusy.value = true
            _needsReauthForDelete.value = false
            try {
                // Step 1: Delete Firestore data first while authenticated
                val dataResult = firestoreRepository.deleteAllUserDataForAccountDeletion(user.uid)
                if (dataResult.isFailure) {
                    _accountDeleteBusy.value = false
                    showToast(
                        if (isBengali) "ক্লাউড ডেটা মুছতে ব্যর্থ হয়েছে। পুনরায় চেষ্টা করুন।"
                        else "Failed to delete cloud data: ${dataResult.exceptionOrNull()?.localizedMessage}"
                    )
                    return@launch
                }

                // Step 2: Delete Firebase Authentication account
                when (val outcome = AuthHelper.deleteCurrentAuthUser()) {
                    DeleteAuthOutcome.Deleted -> {
                        // Also wipe any local guest history
                        guestDb.guestHistoryDao().deleteAllMessages()
                        guestDb.guestHistoryDao().deleteAllConversations()
                        preferencesManager.setGuestMode(false)
                        AuthHelper.signOut(context)
                        _accountDeleteBusy.value = false
                        showToast(if (isBengali) "আপনার অ্যাকাউন্ট ও ডেটা সফলভাবে মুছে ফেলা হয়েছে।" else "Your account and data have been permanently deleted.")
                        onDeleted()
                    }
                    DeleteAuthOutcome.RequiresReauth -> {
                        _accountDeleteBusy.value = false
                        _needsReauthForDelete.value = true
                        showToast(
                            if (isBengali) "নিরাপত্তার জন্য পুনরায় Google দিয়ে সাইন ইন করুন।"
                            else "Please re-authenticate with Google to complete account deletion."
                        )
                    }
                    is DeleteAuthOutcome.Error -> {
                        _accountDeleteBusy.value = false
                        showToast(outcome.message)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _accountDeleteBusy.value = false
                showToast(e.localizedMessage ?: "Account deletion failed.")
            }
        }
    }

    fun reauthenticateAndDeleteAccount(context: Context, onDeleted: () -> Unit) {
        viewModelScope.launch {
            _accountDeleteBusy.value = true
            when (val res = AuthHelper.reauthenticateWithGoogle(context)) {
                is AuthResult.Success -> {
                    _needsReauthForDelete.value = false
                    deleteAccount(context, onDeleted)
                }
                is AuthResult.Cancelled -> {
                    _accountDeleteBusy.value = false
                }
                is AuthResult.Error -> {
                    _accountDeleteBusy.value = false
                    showToast(res.message)
                }
            }
        }
    }

    // --- Multimodal Image Analysis ---
    private val _imageState = MutableStateFlow<GenerationState>(GenerationState.Idle)
    val imageState: StateFlow<GenerationState> = _imageState.asStateFlow()
    private var imageJob: Job? = null

    fun analyzeImage(bitmap: Bitmap, question: String) {
        val prompt = question.trim().ifBlank {
            if (isBengali) "এই ছবিটি বিস্তারিতভাবে ব্যাখ্যা করো।" else "Explain this image clearly and concisely."
        }
        imageJob?.cancel()
        _imageState.value = GenerationState.Loading
        imageJob = viewModelScope.launch {
            try {
                val full = aiRepository.streamImagePrompt(bitmap, prompt) { acc ->
                    _imageState.value = GenerationState.Streaming(acc)
                }
                if (full.isNotBlank()) {
                    _imageState.value = GenerationState.Success(full)
                } else {
                    _imageState.value = GenerationState.Error("No response received for this image.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _imageState.value = GenerationState.Error(SafetyUtils.friendlyAiError(e, isBengali))
            }
        }
    }

    fun resetImageState() {
        imageJob?.cancel()
        _imageState.value = GenerationState.Idle
    }

    // --- PDF Assistant ---
    private val _pdfLoadState = MutableStateFlow<PdfLoadResult?>(null)
    val pdfLoadState: StateFlow<PdfLoadResult?> = _pdfLoadState.asStateFlow()
    private val _pdfLoadingFile = MutableStateFlow(false)
    val pdfLoadingFile: StateFlow<Boolean> = _pdfLoadingFile.asStateFlow()
    private val _pdfAiState = MutableStateFlow<GenerationState>(GenerationState.Idle)
    val pdfAiState: StateFlow<GenerationState> = _pdfAiState.asStateFlow()
    private var pdfUri: Uri? = null
    private var pdfJob: Job? = null

    fun loadPdf(uri: Uri) {
        pdfUri = uri
        _pdfAiState.value = GenerationState.Idle
        _pdfLoadingFile.value = true
        viewModelScope.launch {
            val result = MediaProcessor.processPdf(appContext, uri)
            _pdfLoadState.value = result
            _pdfLoadingFile.value = false
        }
    }

    fun clearPdf() {
        pdfJob?.cancel()
        pdfUri = null
        _pdfLoadState.value = null
        _pdfAiState.value = GenerationState.Idle
    }

    fun runPdfTask(taskPrompt: String) {
        val loaded = _pdfLoadState.value as? PdfLoadResult.Ready ?: return
        pdfJob?.cancel()
        _pdfAiState.value = GenerationState.Loading

        pdfJob = viewModelScope.launch {
            try {
                if (loaded.isScannedOrImageOnly && pdfUri != null) {
                    val pages = MediaProcessor.renderPdfPagesForScan(appContext, pdfUri!!, maxPages = 2)
                    if (pages.isEmpty()) {
                        _pdfAiState.value = GenerationState.Error(
                            if (isBengali) "স্ক্যান করা PDF পড়া যায়নি।"
                            else "Could not render pages from this scanned PDF."
                        )
                        return@launch
                    }
                    val fullPrompt = "This appears to be a scanned PDF named '${loaded.fileName}'. Task: $taskPrompt\nAnalyze the visible text from the attached page image(s)."
                    val full = aiRepository.streamImagePrompt(pages.first(), fullPrompt) { acc ->
                        _pdfAiState.value = GenerationState.Streaming(acc)
                    }
                    _pdfAiState.value = if (full.isNotBlank()) GenerationState.Success(full)
                    else GenerationState.Error("Empty response from AI.")
                } else {
                    val prompt = """
                        You are analyzing a PDF document named "${loaded.fileName}" (${loaded.pageCount} pages).
                        ${if (loaded.isTruncated) "Note: Text was truncated to the first ${MediaProcessor.MAX_EXTRACTED_CHARS} characters." else ""}
                        User request: $taskPrompt

                        Document text:
                        \"\"\"
                        ${loaded.extractedText}
                        \"\"\"
                    """.trimIndent()
                    val full = aiRepository.streamSinglePrompt(prompt) { acc ->
                        _pdfAiState.value = GenerationState.Streaming(acc)
                    }
                    _pdfAiState.value = if (full.isNotBlank()) GenerationState.Success(full)
                    else GenerationState.Error("Empty response from AI.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _pdfAiState.value = GenerationState.Error(SafetyUtils.friendlyAiError(e, isBengali))
            }
        }
    }

    // --- AI Writing Studio ---
    private val _writingState = MutableStateFlow<GenerationState>(GenerationState.Idle)
    val writingState: StateFlow<GenerationState> = _writingState.asStateFlow()
    private var writingJob: Job? = null

    fun generateWriting(toolTitle: String, promptDetails: String, targetLanguage: String) {
        writingJob?.cancel()
        _writingState.value = GenerationState.Loading
        val langInstruction = if (targetLanguage == "bn") "Write the output in natural, polished Bengali (বাংলা)."
        else "Write the output in clear, polished English."

        val fullPrompt = """
            Task: $toolTitle
            Language instruction: $langInstruction
            User instructions and details:
            $promptDetails

            Deliver ready-to-use, well-structured content with no unnecessary meta preamble.
        """.trimIndent()

        writingJob = viewModelScope.launch {
            try {
                val full = aiRepository.streamSinglePrompt(fullPrompt) { acc ->
                    _writingState.value = GenerationState.Streaming(acc)
                }
                _writingState.value = if (full.isNotBlank()) GenerationState.Success(full)
                else GenerationState.Error("Empty response generated.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _writingState.value = GenerationState.Error(SafetyUtils.friendlyAiError(e, isBengali))
            }
        }
    }

    fun resetWritingState() {
        writingJob?.cancel()
        _writingState.value = GenerationState.Idle
    }
}
