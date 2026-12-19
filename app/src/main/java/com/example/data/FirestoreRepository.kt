package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class FirestoreRepository(private val db: FirebaseFirestore) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google to access cloud history.")
    }

    private fun safeId(prefix: String): String {
        val raw = "${prefix}_${UUID.randomUUID().toString().replace("-", "")}"
        return raw.take(64)
    }

    suspend fun ensureUserProfile(
        displayName: String,
        email: String?,
        photoUrl: String?,
        language: String,
        themeMode: String,
        voiceLanguage: String
    ): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val existing = ref.get().await()
            val cleanName = displayName.trim().ifBlank { "Bondhu User" }.take(100)
            val cleanEmail = email?.trim()?.takeIf { it.isNotEmpty() }?.take(200)
            val cleanPhoto = photoUrl?.trim()?.takeIf { it.isNotEmpty() }?.take(500)
            val safeLang = if (language == "en") "en" else "bn"
            val safeTheme = if (themeMode in listOf("dark", "light", "system")) themeMode else "dark"
            val safeVoice = if (voiceLanguage == "en-US") "en-US" else "bn-BD"

            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "email" to cleanEmail,
                    "photoUrl" to cleanPhoto,
                    "language" to safeLang,
                    "themeMode" to safeTheme,
                    "voiceLanguage" to safeVoice,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
            } else {
                val updates = mapOf(
                    "displayName" to cleanName,
                    "email" to cleanEmail,
                    "photoUrl" to cleanPhoto,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncPreferences(
        language: String,
        themeMode: String,
        voiceLanguage: String
    ): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val safeLang = if (language == "en") "en" else "bn"
            val safeTheme = if (themeMode in listOf("dark", "light", "system")) themeMode else "dark"
            val safeVoice = if (voiceLanguage == "en-US") "en-US" else "bn-BD"
            ref.update(
                mapOf(
                    "language" to safeLang,
                    "themeMode" to safeTheme,
                    "voiceLanguage" to safeVoice,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeConversations(userId: String): Flow<List<Conversation>> = flow {
        require(userId.isNotBlank()) { "Authenticated userId is required." }
        val path = "users/$userId/conversations"
        emitAll(
            db.collection("users").document(userId).collection("conversations")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Conversation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMessages(userId: String, conversationId: String): Flow<List<ChatMessage>> = flow {
        require(userId.isNotBlank() && conversationId.isNotBlank())
        val path = "users/$userId/conversations/$conversationId/messages"
        emitAll(
            db.collection("users").document(userId)
                .collection("conversations").document(conversationId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createConversation(title: String, toolType: String, preview: String): Result<String> {
        var docPath = "users/unauthenticated/conversations"
        return try {
            val uid = requireUserId()
            val convId = safeId("conv")
            val ref = db.collection("users").document(uid).collection("conversations").document(convId)
            docPath = ref.path
            val safeTool = if (toolType in listOf("chat", "voice", "image", "pdf", "writing")) toolType else "chat"
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().ifBlank { "New Chat" }.take(120),
                "toolType" to safeTool,
                "preview" to preview.trim().take(300),
                "messageCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addMessage(
        conversationId: String,
        role: String,
        content: String,
        hasAttachment: Boolean = false,
        attachmentLabel: String? = null,
        errorFlag: Boolean = false,
        newMessageCount: Int
    ): Result<String> {
        var docPath = "users/unauthenticated/conversations/$conversationId/messages"
        return try {
            val uid = requireUserId()
            val msgId = safeId("msg")
            val convRef = db.collection("users").document(uid).collection("conversations").document(conversationId)
            val msgRef = convRef.collection("messages").document(msgId)
            docPath = msgRef.path
            val safeRole = if (role == "assistant") "assistant" else "user"
            val safeContent = content.ifBlank { " " }.take(30000)
            val payload = mapOf(
                "userId" to uid,
                "role" to safeRole,
                "content" to safeContent,
                "hasAttachment" to hasAttachment,
                "attachmentLabel" to attachmentLabel?.trim()?.takeIf { it.isNotEmpty() }?.take(200),
                "errorFlag" to errorFlag,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            msgRef.set(payload).await()
            convRef.update(
                mapOf(
                    "preview" to safeContent.replace("\n", " ").trim().take(300),
                    "messageCount" to newMessageCount.coerceIn(0, 10000).toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(msgId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun renameConversation(conversationId: String, newTitle: String): Result<Unit> {
        var docPath = "users/unauthenticated/conversations/$conversationId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("conversations").document(conversationId)
            docPath = ref.path
            val clean = newTitle.trim().take(120)
            require(clean.isNotEmpty()) { "Title cannot be empty" }
            ref.update(
                mapOf(
                    "title" to clean,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteConversation(conversationId: String): Result<Unit> {
        var docPath = "users/unauthenticated/conversations/$conversationId"
        return try {
            val uid = requireUserId()
            val convRef = db.collection("users").document(uid).collection("conversations").document(conversationId)
            docPath = convRef.path
            // Delete child messages first to prevent orphaned documents
            val messages = convRef.collection("messages").get().await()
            for (doc in messages.documents) {
                doc.reference.delete().await()
            }
            convRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserConversations(userId: String? = null): Result<Unit> {
        val uid = userId ?: auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("User not signed in."))
        val path = "users/$uid/conversations"
        return try {
            val convs = db.collection("users").document(uid).collection("conversations").get().await()
            for (conv in convs.documents) {
                val msgs = conv.reference.collection("messages").get().await()
                for (msg in msgs.documents) {
                    msg.reference.delete().await()
                }
                conv.reference.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserDataForAccountDeletion(uid: String): Result<Unit> {
        val path = "users/$uid"
        return try {
            deleteAllUserConversations(uid).getOrThrow()
            val reports = db.collection("users").document(uid).collection("reports").get().await()
            for (rep in reports.documents) {
                rep.reference.delete().await()
            }
            val userDoc = db.collection("users").document(uid)
            if (userDoc.get().await().exists()) {
                userDoc.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun submitSafetyReport(
        conversationId: String,
        messageSnippet: String,
        reason: String
    ): Result<Unit> {
        var docPath = "users/unauthenticated/reports"
        return try {
            val uid = requireUserId()
            val repId = safeId("rep")
            val ref = db.collection("users").document(uid).collection("reports").document(repId)
            docPath = ref.path
            val payload = mapOf(
                "userId" to uid,
                "conversationId" to conversationId.take(128),
                "messageSnippet" to messageSnippet.trim().ifBlank { "Reported response" }.take(2000),
                "reason" to reason.trim().ifBlank { "Harmful or inaccurate content" }.take(500),
                "createdAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }
}
