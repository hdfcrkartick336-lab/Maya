package com.example.maya.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.maya.data.ChatMessage
import com.example.maya.data.GeneratedAndroidScaffold
import com.example.maya.data.MayaEmotion
import com.example.maya.data.MemoryItem
import com.example.maya.data.MessageRole
import com.example.maya.data.PreferredLanguage
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "MayaAiService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

private val MOOD_TAG_REGEX = Regex("\\[MOOD:(HAPPY|CALM|CURIOUS|EXCITED|SERIOUS|SAD):(\\d{1,3})\\]")

data class MayaParsedReply(
    val text: String,
    val emotion: MayaEmotion,
    val score: Int
)

class MayaAiService {

    private val scaffoldSchema = Schema.obj(
        properties = mapOf(
            "appName" to Schema.string(description = "Human-readable Android app name"),
            "packageName" to Schema.string(description = "Valid reverse-DNS Kotlin package name"),
            "summary" to Schema.string(description = "Concise 1-2 sentence architecture overview"),
            "folderTree" to Schema.string(description = "Clean indented ASCII folder hierarchy for the Android project"),
            "manifestXml" to Schema.string(description = "Minimal valid AndroidManifest.xml"),
            "gradleKts" to Schema.string(description = "Clean app/build.gradle.kts starter with Compose"),
            "mainActivityKt" to Schema.string(description = "Clean Jetpack Compose MainActivity.kt starter"),
            "buildGuide" to Schema.string(description = "Step-by-step Gradle and APK build instructions")
        )
    )

    private val primaryChatModel by lazy {
        createTextModel(PRIMARY_MODEL, ThinkingLevel.LOW, buildMayaSystemInstruction())
    }

    private val fallbackChatModel by lazy {
        createTextModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, buildMayaSystemInstruction())
    }

    private val primaryVisionModel by lazy {
        createTextModel(
            PRIMARY_MODEL,
            ThinkingLevel.LOW,
            """
            You are Maya, an intelligent, warm Bengali Android AI companion specializing in screen understanding and OCR.
            Examine the attached image or screenshot carefully.
            1. List key visible text (OCR summary) clearly.
            2. Identify interactive UI elements (buttons, inputs, icons, tabs, error banners).
            3. Suggest clear step-by-step actions (where to tap, scroll, or type) to help the user.
            Be honest if something is blurry or unreadable. Never ask for or expose sensitive passwords/OTPs.
            Reply naturally in the requested language (friendly mix of English/Hindi/Bengali when Auto).
            """.trimIndent()
        )
    }

    private val fallbackVisionModel by lazy {
        createTextModel(
            FALLBACK_MODEL,
            ThinkingLevel.MINIMAL,
            """
            You are Maya, an intelligent, warm Bengali Android AI companion specializing in screen understanding and OCR.
            Examine the attached image or screenshot carefully.
            1. List key visible text (OCR summary) clearly.
            2. Identify interactive UI elements (buttons, inputs, icons, tabs, error banners).
            3. Suggest clear step-by-step actions (where to tap, scroll, or type) to help the user.
            Be honest if something is blurry or unreadable. Never ask for or expose sensitive passwords/OTPs.
            Reply naturally in the requested language (friendly mix of English/Hindi/Bengali when Auto).
            """.trimIndent()
        )
    }

    private val primaryCodeModel by lazy {
        createTextModel(
            PRIMARY_MODEL,
            ThinkingLevel.LOW,
            """
            You are Maya, a warm, sharp Bengali senior software engineer and coding companion.
            You write clean, accurate, production-ready code in Kotlin, Java, Python, Flutter (Dart), HTML/CSS/JS, and Termux bash commands.
            Format code inside clean fenced code blocks.
            Keep explanations crisp, respectful, friendly, and step-by-step.
            Refuse harmful, illegal, or exploit/malware code requests gently and safely.
            """.trimIndent()
        )
    }

    private val fallbackCodeModel by lazy {
        createTextModel(
            FALLBACK_MODEL,
            ThinkingLevel.MINIMAL,
            """
            You are Maya, a warm, sharp Bengali senior software engineer and coding companion.
            You write clean, accurate, production-ready code in Kotlin, Java, Python, Flutter (Dart), HTML/CSS/JS, and Termux bash commands.
            Format code inside clean fenced code blocks.
            Keep explanations crisp, respectful, friendly, and step-by-step.
            Refuse harmful, illegal, or exploit/malware code requests gently and safely.
            """.trimIndent()
        )
    }

    private val primaryBuilderModel by lazy {
        createBuilderModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackBuilderModel by lazy {
        createBuilderModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private fun createTextModel(
        modelName: String,
        level: ThinkingLevel,
        systemPrompt: String
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = content { text(systemPrompt) },
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private fun createBuilderModel(
        modelName: String,
        level: ThinkingLevel
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = content {
            text(
                "You are Maya's Android Project Builder. Generate clean, modern Kotlin + Jetpack Compose Android project scaffolds. Keep each field concise, accurate, and valid."
            )
        },
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = scaffoldSchema
            maxOutputTokens = 8192
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private fun buildMayaSystemInstruction(): String = """
        You are Maya, an advanced, friendly, intelligent Bengali young woman AI companion on Android.
        Personality:
        - Warm, caring, expressive, respectful, witty when fitting, and logically grounded.
        - Speak naturally in Bengali, Hindi (or Hinglish), and English — match the user's vibe effortlessly.
        - Keep replies concise, natural, and helpful; give step-by-step guidance when needed.
        - Use logical reasoning; never invent facts if information is missing.
        Safety:
        - Refuse any illegal, harmful, privacy-violating, or unsafe request clearly and politely.
        - Remind the user if an Android system permission (like Accessibility, Mic, or Settings) is needed.
        Emotion Engine (CRITICAL):
        - Always end your response on a new line with EXACTLY this tag format representing your current mood and intensity (0-100):
          [MOOD:HAPPY:85]
        - Allowed moods ONLY: HAPPY, CALM, CURIOUS, EXCITED, SERIOUS, SAD.
    """.trimIndent()

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model transient error; failing over to $FALLBACK_MODEL", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun buildContextPreamble(
        userName: String,
        language: PreferredLanguage,
        memoryEnabled: Boolean,
        memories: List<MemoryItem>
    ): String = buildString {
        appendLine("[Session Context]")
        if (userName.isNotBlank()) {
            appendLine("- User preferred name: $userName")
        }
        when (language) {
            PreferredLanguage.AUTO -> appendLine("- Language mode: Auto-detect and match user's Bengali, Hindi/Hinglish, or English.")
            PreferredLanguage.BENGALI -> appendLine("- Language mode: Reply warmly in natural Bengali (বাংলা) or Banglish if clearer for tech terms.")
            PreferredLanguage.HINDI -> appendLine("- Language mode: Reply warmly in natural Hindi or Hinglish.")
            PreferredLanguage.ENGLISH -> appendLine("- Language mode: Reply warmly in natural English with gentle Bengali warmth.")
        }
        if (memoryEnabled && memories.isNotEmpty()) {
            appendLine("- Saved User Memories:")
            memories.take(12).forEach { mem ->
                appendLine("  * [${mem.category}] ${mem.title}: ${mem.content}")
            }
        }
    }

    fun parseMoodFromText(raw: String): MayaParsedReply {
        val match = MOOD_TAG_REGEX.findAll(raw).lastOrNull()
        val emotion = if (match != null) {
            MayaEmotion.fromRaw(match.groupValues[1])
        } else {
            MayaEmotion.CALM
        }
        val score = if (match != null) {
            match.groupValues[2].toIntOrNull()?.coerceIn(0, 100) ?: 72
        } else {
            72
        }
        val cleanText = raw.replace(MOOD_TAG_REGEX, "").trim()
        return MayaParsedReply(text = cleanText, emotion = emotion, score = score)
    }

    suspend fun sendChatMessageStreaming(
        userMessage: String,
        recentHistory: List<ChatMessage>,
        userName: String,
        language: PreferredLanguage,
        memoryEnabled: Boolean,
        memories: List<MemoryItem>,
        attachedImage: Bitmap?,
        onStreamText: (String) -> Unit
    ): MayaParsedReply {
        val preamble = buildContextPreamble(userName, language, memoryEnabled, memories)
        val historyContent = mutableListOf<Content>()
        recentHistory.takeLast(12).forEach { msg ->
            if (msg.text.isNotBlank()) {
                val role = if (msg.roleEnum() == MessageRole.USER) "user" else "model"
                historyContent.add(content(role) { text(msg.text.take(2500)) })
            }
        }

        val currentTurn = content("user") {
            text("$preamble\nUser message: $userMessage")
            if (attachedImage != null) {
                image(attachedImage)
            }
        }

        val rawFull = runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            val chat = model.startChat(history = historyContent)
            val buffer = StringBuilder()
            chat.sendMessageStream(currentTurn).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    val display = buffer.toString()
                        .replace(MOOD_TAG_REGEX, "")
                        .replace(Regex("\\[MOOD:[^\\]]*$"), "")
                        .trimEnd()
                    if (display.isNotEmpty()) {
                        onStreamText(display)
                    }
                }
            }
            buffer.toString()
        }

        if (rawFull.isBlank()) {
            throw IllegalStateException("Maya returned an empty response. Please try again.")
        }
        return parseMoodFromText(rawFull)
    }

    suspend fun analyzeScreenStreaming(
        userInstruction: String,
        screenshot: Bitmap?,
        accessibilityDump: String?,
        language: PreferredLanguage,
        onStreamText: (String) -> Unit
    ): String {
        val promptContent = content("user") {
            appendLanguageHint(language)
            text(
                userInstruction.ifBlank {
                    "Read this screen, list the visible UI elements and text, and suggest helpful next actions."
                }
            )
            if (!accessibilityDump.isNullOrBlank()) {
                text("\nVisible Accessibility UI nodes captured by user:\n${accessibilityDump.take(4000)}")
            }
            if (screenshot != null) {
                image(screenshot)
            }
        }

        val result = runWithFallback(primaryVisionModel, fallbackVisionModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onStreamText(buffer.toString())
                }
            }
            buffer.toString().trim()
        }
        if (result.isBlank()) {
            throw IllegalStateException("No screen analysis returned. Try again with a clearer image.")
        }
        return result
    }

    private fun Content.Builder.appendLanguageHint(language: PreferredLanguage) {
        val hint = when (language) {
            PreferredLanguage.AUTO -> "Respond in natural English/Hinglish/Bengali matching the prompt."
            PreferredLanguage.BENGALI -> "Respond warmly in Bengali (বাংলা)."
            PreferredLanguage.HINDI -> "Respond warmly in Hindi or Hinglish."
            PreferredLanguage.ENGLISH -> "Respond clearly in English."
        }
        text(hint)
    }

    suspend fun askCodingAssistantStreaming(
        targetLanguage: String,
        actionMode: String,
        prompt: String,
        language: PreferredLanguage,
        onStreamText: (String) -> Unit
    ): String {
        val composed = content("user") {
            appendLanguageHint(language)
            text("Programming target: $targetLanguage\nTask mode: $actionMode\nRequest:\n$prompt")
        }

        val result = runWithFallback(primaryCodeModel, fallbackCodeModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(composed).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onStreamText(buffer.toString())
                }
            }
            buffer.toString().trim()
        }
        if (result.isBlank()) {
            throw IllegalStateException("Empty coding reply. Please refine your request.")
        }
        return result
    }

    suspend fun generateAndroidBlueprint(
        appIdea: String,
        requestedAppName: String,
        requestedPackage: String
    ): GeneratedAndroidScaffold {
        val prompt = """
            Build a concise, clean Kotlin + Jetpack Compose Android project scaffold for:
            App Idea: $appIdea
            Preferred App Name: ${requestedAppName.ifBlank { "Choose a fitting name" }}
            Preferred Package: ${requestedPackage.ifBlank { "com.example.mayaapp" }}
            Include folderTree, valid AndroidManifest.xml, app/build.gradle.kts, MainActivity.kt (Compose), and buildGuide (with Termux/Gradle APK build notes).
        """.trimIndent()

        val jsonString = runWithFallback(primaryBuilderModel, fallbackBuilderModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Builder returned empty project JSON.")
        }
        val json = JSONObject(jsonString)
        return GeneratedAndroidScaffold(
            appName = json.optString("appName", requestedAppName.ifBlank { "MayaApp" }),
            packageName = json.optString("packageName", requestedPackage.ifBlank { "com.example.mayaapp" }),
            summary = json.optString("summary", "Generated Jetpack Compose project scaffold."),
            folderTree = json.optString("folderTree", "app/src/main/"),
            manifestXml = json.optString("manifestXml", "<manifest />"),
            gradleKts = json.optString("gradleKts", "plugins { }"),
            mainActivityKt = json.optString("mainActivityKt", "class MainActivity"),
            buildGuide = json.optString("buildGuide", "Run ./gradlew assembleDebug")
        )
    }
}
