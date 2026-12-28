package com.example.maya.ui

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.maya.ai.MayaAiService
import com.example.maya.data.AndroidBlueprint
import com.example.maya.data.ChatMessage
import com.example.maya.data.GeneratedAndroidScaffold
import com.example.maya.data.MayaEmotion
import com.example.maya.data.MayaRepository
import com.example.maya.data.MemoryCategory
import com.example.maya.data.MemoryItem
import com.example.maya.data.MessageRole
import com.example.maya.data.PreferredLanguage
import com.example.maya.data.UiState
import com.example.maya.data.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "MayaViewModel"

class MayaViewModel(
    private val userId: String,
    private val defaultDisplayName: String,
    private val repository: MayaRepository,
    private val aiService: MayaAiService = MayaAiService()
) : ViewModel() {

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeProfile(userId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            emit(UiState.Error(root.message ?: "Unable to load profile."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val messagesState: StateFlow<UiState<List<ChatMessage>>> = repository.observeMessages(userId)
        .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            emit(UiState.Error(root.message ?: "Unable to observe conversation."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val memoriesState: StateFlow<UiState<List<MemoryItem>>> = repository.observeMemories(userId)
        .map<List<MemoryItem>, UiState<List<MemoryItem>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            emit(UiState.Error(root.message ?: "Unable to load memories."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val projectsState: StateFlow<UiState<List<AndroidBlueprint>>> = repository.observeProjects(userId)
        .map<List<AndroidBlueprint>, UiState<List<AndroidBlueprint>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            emit(UiState.Error(root.message ?: "Unable to load saved projects."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _isChatBusy = MutableStateFlow(false)
    val isChatBusy: StateFlow<Boolean> = _isChatBusy.asStateFlow()

    private val _streamingReply = MutableStateFlow("")
    val streamingReply: StateFlow<String> = _streamingReply.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val _liveEmotion = MutableStateFlow(MayaEmotion.HAPPY)
    val liveEmotion: StateFlow<MayaEmotion> = _liveEmotion.asStateFlow()

    private val _liveEmotionScore = MutableStateFlow(84)
    val liveEmotionScore: StateFlow<Int> = _liveEmotionScore.asStateFlow()

    private val _isVisionBusy = MutableStateFlow(false)
    val isVisionBusy: StateFlow<Boolean> = _isVisionBusy.asStateFlow()

    private val _visionOutput = MutableStateFlow("")
    val visionOutput: StateFlow<String> = _visionOutput.asStateFlow()

    private val _visionError = MutableStateFlow<String?>(null)
    val visionError: StateFlow<String?> = _visionError.asStateFlow()

    private val _isCodeBusy = MutableStateFlow(false)
    val isCodeBusy: StateFlow<Boolean> = _isCodeBusy.asStateFlow()

    private val _codeOutput = MutableStateFlow("")
    val codeOutput: StateFlow<String> = _codeOutput.asStateFlow()

    private val _codeError = MutableStateFlow<String?>(null)
    val codeError: StateFlow<String?> = _codeError.asStateFlow()

    private val _isBuilderBusy = MutableStateFlow(false)
    val isBuilderBusy: StateFlow<Boolean> = _isBuilderBusy.asStateFlow()

    private val _latestScaffold = MutableStateFlow<GeneratedAndroidScaffold?>(null)
    val latestScaffold: StateFlow<GeneratedAndroidScaffold?> = _latestScaffold.asStateFlow()

    private val _builderError = MutableStateFlow<String?>(null)
    val builderError: StateFlow<String?> = _builderError.asStateFlow()

    private val _actionBanner = MutableStateFlow<String?>(null)
    val actionBanner: StateFlow<String?> = _actionBanner.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureProfile(defaultDisplayName)
        }
        viewModelScope.launch {
            profileState.collect { state ->
                if (state is UiState.Success && state.data != null) {
                    _liveEmotion.value = state.data.emotionEnum()
                    _liveEmotionScore.value = state.data.lastEmotionScore.toInt().coerceIn(0, 100)
                }
            }
        }
    }

    private fun currentProfile(): UserProfile? =
        (profileState.value as? UiState.Success)?.data

    private fun currentLanguage(): PreferredLanguage =
        currentProfile()?.languageEnum() ?: PreferredLanguage.AUTO

    private fun currentMemories(): List<MemoryItem> =
        (memoriesState.value as? UiState.Success)?.data ?: emptyList()

    private fun currentMessages(): List<ChatMessage> =
        (messagesState.value as? UiState.Success)?.data ?: emptyList()

    fun sendMessage(
        text: String,
        attachedImage: Bitmap? = null,
        onReplyComplete: (String, PreferredLanguage) -> Unit = { _, _ -> }
    ) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() && attachedImage == null) return
        if (_isChatBusy.value) return

        val promptToSend = trimmed.ifEmpty {
            "Please look at this image and tell me what you see."
        }
        val profile = currentProfile()
        val lang = profile?.languageEnum() ?: PreferredLanguage.AUTO
        val memoryEnabled = profile?.memoryEnabled ?: true
        val userName = profile?.displayName?.ifBlank { defaultDisplayName } ?: defaultDisplayName
        val historySnapshot = currentMessages()
        val memoriesSnapshot = currentMemories()

        _isChatBusy.value = true
        _streamingReply.value = ""
        _chatError.value = null

        viewModelScope.launch {
            try {
                val saveUserRes = repository.addMessage(
                    role = MessageRole.USER,
                    text = promptToSend,
                    emotion = MayaEmotion.CURIOUS,
                    emotionScore = 70,
                    hasAttachment = attachedImage != null
                )
                if (saveUserRes.isFailure) {
                    _chatError.value = "Could not save message to cloud history."
                }

                val parsed = aiService.sendChatMessageStreaming(
                    userMessage = promptToSend,
                    recentHistory = historySnapshot,
                    userName = userName,
                    language = lang,
                    memoryEnabled = memoryEnabled,
                    memories = memoriesSnapshot,
                    attachedImage = attachedImage,
                    onStreamText = { partial ->
                        _streamingReply.value = partial
                    }
                )

                _liveEmotion.value = parsed.emotion
                _liveEmotionScore.value = parsed.score

                repository.addMessage(
                    role = MessageRole.MAYA,
                    text = parsed.text,
                    emotion = parsed.emotion,
                    emotionScore = parsed.score,
                    hasAttachment = false
                )
                repository.updateProfilePreferences(
                    lastEmotion = parsed.emotion,
                    lastEmotionScore = parsed.score
                )
                _streamingReply.value = ""

                if (profile?.voiceReplyEnabled == true) {
                    onReplyComplete(parsed.text, lang)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat reply timed out", e)
                _chatError.value = "Maya took too long to reply. Please try again."
                _streamingReply.value = ""
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat generation failed", e)
                _chatError.value = e.localizedMessage ?: "Maya couldn't respond right now."
                _streamingReply.value = ""
            } finally {
                _isChatBusy.value = false
            }
        }
    }

    fun clearChat() {
        viewModelScope.launch {
            val res = repository.clearMessages()
            if (res.isSuccess) {
                _actionBanner.value = "Conversation cleared."
            } else {
                _chatError.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to clear chat."
            }
        }
    }

    fun analyzeScreen(
        instruction: String,
        screenshot: Bitmap?,
        accessibilityDump: String?
    ) {
        if (screenshot == null && accessibilityDump.isNullOrBlank()) {
            _visionError.value = "Pick a screenshot or capture visible screen nodes first."
            return
        }
        if (_isVisionBusy.value) return

        _isVisionBusy.value = true
        _visionOutput.value = ""
        _visionError.value = null

        viewModelScope.launch {
            try {
                val result = aiService.analyzeScreenStreaming(
                    userInstruction = instruction,
                    screenshot = screenshot,
                    accessibilityDump = accessibilityDump,
                    language = currentLanguage(),
                    onStreamText = { partial ->
                        _visionOutput.value = partial
                    }
                )
                _visionOutput.value = result
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Vision analysis timed out", e)
                _visionError.value = "Screen analysis timed out. Please try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Vision analysis failed", e)
                _visionError.value = e.localizedMessage ?: "Screen analysis failed."
            } finally {
                _isVisionBusy.value = false
            }
        }
    }

    fun askCodeAssistant(targetLanguage: String, actionMode: String, prompt: String) {
        if (prompt.isBlank()) {
            _codeError.value = "Describe your coding task or paste code to debug."
            return
        }
        if (_isCodeBusy.value) return

        _isCodeBusy.value = true
        _codeOutput.value = ""
        _codeError.value = null

        viewModelScope.launch {
            try {
                val result = aiService.askCodingAssistantStreaming(
                    targetLanguage = targetLanguage,
                    actionMode = actionMode,
                    prompt = prompt,
                    language = currentLanguage(),
                    onStreamText = { partial ->
                        _codeOutput.value = partial
                    }
                )
                _codeOutput.value = result
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Code assistant timed out", e)
                _codeError.value = "Code generation timed out. Please try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Code assistant failed", e)
                _codeError.value = e.localizedMessage ?: "Code assistant failed."
            } finally {
                _isCodeBusy.value = false
            }
        }
    }

    fun generateAndroidProject(appIdea: String, appName: String, packageName: String) {
        if (appIdea.isBlank()) {
            _builderError.value = "Describe the Android app you want Maya to scaffold."
            return
        }
        if (_isBuilderBusy.value) return

        _isBuilderBusy.value = true
        _builderError.value = null

        viewModelScope.launch {
            try {
                val scaffold = aiService.generateAndroidBlueprint(
                    appIdea = appIdea.trim(),
                    requestedAppName = appName.trim(),
                    requestedPackage = packageName.trim()
                )
                _latestScaffold.value = scaffold
                val saveRes = repository.saveProjectBlueprint(scaffold)
                if (saveRes.isSuccess) {
                    _actionBanner.value = "Saved ${scaffold.appName} blueprint!"
                } else {
                    _builderError.value = "Generated blueprint, but cloud save failed."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Android builder timed out", e)
                _builderError.value = "Project generation timed out. Please try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Android builder failed", e)
                _builderError.value = e.localizedMessage ?: "Failed to generate Android project."
            } finally {
                _isBuilderBusy.value = false
            }
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            val res = repository.deleteProjectBlueprint(projectId)
            if (res.isFailure) {
                _builderError.value = res.exceptionOrNull()?.localizedMessage ?: "Delete failed."
            }
        }
    }

    fun saveMemory(title: String, content: String, category: MemoryCategory, pinned: Boolean) {
        viewModelScope.launch {
            val res = repository.addMemory(title, content, category, pinned)
            if (res.isSuccess) {
                _actionBanner.value = "Saved to Maya's memory."
            } else {
                _actionBanner.value = res.exceptionOrNull()?.localizedMessage ?: "Could not save memory."
            }
        }
    }

    fun updateMemory(
        memoryId: String,
        title: String,
        content: String,
        category: MemoryCategory,
        pinned: Boolean
    ) {
        viewModelScope.launch {
            val res = repository.updateMemory(memoryId, title, content, category, pinned)
            if (res.isSuccess) {
                _actionBanner.value = "Memory updated."
            } else {
                _actionBanner.value = res.exceptionOrNull()?.localizedMessage ?: "Update failed."
            }
        }
    }

    fun toggleMemoryPin(memoryId: String, pinned: Boolean) {
        viewModelScope.launch {
            repository.toggleMemoryPin(memoryId, pinned)
        }
    }

    fun deleteMemory(memoryId: String) {
        viewModelScope.launch {
            val res = repository.deleteMemory(memoryId)
            if (res.isFailure) {
                _actionBanner.value = res.exceptionOrNull()?.localizedMessage ?: "Delete failed."
            }
        }
    }

    fun updatePreferences(
        displayName: String? = null,
        preferredLanguage: PreferredLanguage? = null,
        memoryEnabled: Boolean? = null,
        voiceReplyEnabled: Boolean? = null
    ) {
        viewModelScope.launch {
            val res = repository.updateProfilePreferences(
                displayName = displayName,
                preferredLanguage = preferredLanguage,
                memoryEnabled = memoryEnabled,
                voiceReplyEnabled = voiceReplyEnabled
            )
            if (res.isFailure) {
                _actionBanner.value = res.exceptionOrNull()?.localizedMessage ?: "Could not update preferences."
            }
        }
    }

    fun clearBanner() {
        _actionBanner.value = null
    }

    fun clearChatError() {
        _chatError.value = null
    }

    fun clearVisionError() {
        _visionError.value = null
    }

    fun clearCodeError() {
        _codeError.value = null
    }

    fun clearBuilderError() {
        _builderError.value = null
    }
}
