package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val photoUrl: String? = null,
    val language: String = "bn",
    val themeMode: String = "dark",
    val voiceLanguage: String = "bn-BD",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val toolType: String = "chat",
    val preview: String = "",
    val messageCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val content: String = "",
    val hasAttachment: Boolean = false,
    val attachmentLabel: String? = null,
    val errorFlag: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SafetyReport(
    @DocumentId val id: String = "",
    val userId: String = "",
    val conversationId: String = "",
    val messageSnippet: String = "",
    val reason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

/** Unified UI model shared across Cloud Firestore (authenticated) and Room (guest mode). */
data class UiConversation(
    val id: String,
    val title: String,
    val toolType: String,
    val preview: String,
    val messageCount: Int,
    val updatedAtMillis: Long,
    val isLocalOnly: Boolean
)

/** Unified UI message model shared across Cloud Firestore and Room. */
data class UiMessage(
    val id: String,
    val role: String, // "user" or "assistant"
    val content: String,
    val hasAttachment: Boolean = false,
    val attachmentLabel: String? = null,
    val errorFlag: Boolean = false,
    val isStreaming: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)
