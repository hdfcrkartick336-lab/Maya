package com.example.maya.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class MayaEmotion(val label: String, val bengaliHint: String) {
    HAPPY("Happy", "খুশি"),
    CALM("Calm", "শান্ত"),
    CURIOUS("Curious", "কৌতূহলী"),
    EXCITED("Excited", "উৎসাহিত"),
    SERIOUS("Serious", "মনোযোগী"),
    SAD("Sad", "সহানুভূতিশীল");

    companion object {
        fun fromRaw(raw: String?): MayaEmotion =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CALM
    }
}

enum class PreferredLanguage(val label: String, val shortLabel: String, val localeTag: String) {
    AUTO("Auto (BN/HI/EN)", "Auto", "bn-IN"),
    BENGALI("বাংলা (Bengali)", "BN", "bn-IN"),
    HINDI("हिन्दी (Hindi)", "HI", "hi-IN"),
    ENGLISH("English", "EN", "en-IN");

    companion object {
        fun fromRaw(raw: String?): PreferredLanguage =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: AUTO
    }
}

enum class MemoryCategory(val label: String) {
    NAME("Name"),
    PREFERENCE("Preference"),
    PROJECT("Project"),
    CONTEXT("Context"),
    GENERAL("General");

    companion object {
        fun fromRaw(raw: String?): MemoryCategory =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: GENERAL
    }
}

enum class MessageRole {
    USER,
    MAYA;

    companion object {
        fun fromRaw(raw: String?): MessageRole =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MAYA
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val preferredLanguage: String = PreferredLanguage.AUTO.name,
    val memoryEnabled: Boolean = true,
    val voiceReplyEnabled: Boolean = false,
    val lastEmotion: String = MayaEmotion.HAPPY.name,
    val lastEmotionScore: Long = 82L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun languageEnum(): PreferredLanguage = PreferredLanguage.fromRaw(preferredLanguage)
    fun emotionEnum(): MayaEmotion = MayaEmotion.fromRaw(lastEmotion)
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = MessageRole.USER.name,
    val text: String = "",
    val emotion: String = MayaEmotion.CALM.name,
    val emotionScore: Long = 70L,
    val hasAttachment: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun roleEnum(): MessageRole = MessageRole.fromRaw(role)
    fun emotionEnum(): MayaEmotion = MayaEmotion.fromRaw(emotion)
}

@Keep
@IgnoreExtraProperties
data class MemoryItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val content: String = "",
    val category: String = MemoryCategory.GENERAL.name,
    val pinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun categoryEnum(): MemoryCategory = MemoryCategory.fromRaw(category)
}

@Keep
@IgnoreExtraProperties
data class AndroidBlueprint(
    @DocumentId val id: String = "",
    val userId: String = "",
    val appName: String = "",
    val packageName: String = "",
    val summary: String = "",
    val folderTree: String = "",
    val manifestXml: String = "",
    val gradleKts: String = "",
    val mainActivityKt: String = "",
    val buildGuide: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class GeneratedAndroidScaffold(
    val appName: String,
    val packageName: String,
    val summary: String,
    val folderTree: String,
    val manifestXml: String,
    val gradleKts: String,
    val mainActivityKt: String,
    val buildGuide: String
)
