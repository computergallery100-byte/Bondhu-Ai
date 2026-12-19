package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.UiConversation
import com.example.ui.components.EmptyStateCard

@Composable
fun HistoryScreen(
    conversations: List<UiConversation>,
    isSignedIn: Boolean,
    historyError: String?,
    isBengali: Boolean,
    onOpenConversation: (UiConversation) -> Unit,
    onRenameConversation: (id: String, newTitle: String) -> Unit,
    onDeleteConversation: (String) -> Unit,
    onDeleteAll: () -> Unit,
    onNewChat: () -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<UiConversation?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var showDeleteAllDialog by remember { mutableStateOf(false) }

    val filtered = remember(conversations, searchQuery) {
        val q = searchQuery.trim().lowercase()
        val sorted = conversations.sortedByDescending { it.updatedAtMillis }
        if (q.isEmpty()) sorted
        else sorted.filter {
            it.title.lowercase().contains(q) || it.preview.lowercase().contains(q)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("history_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = if (isBengali) "চ্যাট হিস্ট্রি" else "Chat History",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                )
                AssistChip(
                    onClick = {},
                    leadingIcon = {
                        Icon(
                            imageVector = if (isSignedIn) Icons.Outlined.CloudDone else Icons.Outlined.PhoneAndroid,
                            contentDescription = null
                        )
                    },
                    label = {
                        Text(
                            if (isSignedIn) {
                                if (isBengali) "Cloud Firestore সিঙ্ক" else "Synced to Cloud Firestore"
                            } else {
                                if (isBengali) "গেস্ট মোড • শুধু ডিভাইসে" else "Guest Mode • On-device only"
                            },
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                )
            }
            if (conversations.isNotEmpty()) {
                IconButton(
                    onClick = { showDeleteAllDialog = true },
                    modifier = Modifier.testTag("history_delete_all_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteSweep,
                        contentDescription = "Delete all history",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text(if (isBengali) "কথোপকথন খুঁজুন..." else "Search conversations...") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("history_search_input")
        )

        if (!historyError.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = historyError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        if (filtered.isEmpty()) {
            Spacer(Modifier.height(16.dp))
            EmptyStateCard(
                icon = Icons.Outlined.History,
                title = if (searchQuery.isBlank()) {
                    if (isBengali) "কোনো সংরক্ষিত চ্যাট নেই" else "No saved conversations"
                } else {
                    if (isBengali) "কিছু পাওয়া যায়নি" else "No matching chats"
                },
                subtitle = if (isBengali) "নতুন একটি চ্যাট শুরু করলে এখানে স্বয়ংক্রিয়ভাবে সংরক্ষিত হবে।"
                else "Start a conversation and it will automatically appear here.",
                actionText = if (isBengali) "নতুন চ্যাট" else "New Chat",
                onAction = onNewChat
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { conv ->
                    ConversationRowCard(
                        conversation = conv,
                        onClick = { onOpenConversation(conv) },
                        onRename = {
                            renameTarget = conv
                            renameDraft = conv.title
                        },
                        onDelete = { onDeleteConversation(conv.id) }
                    )
                }
            }
        }
    }

    if (renameTarget != null) {
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text(if (isBengali) "চ্যাটের নাম পরিবর্তন" else "Rename Conversation") },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = renameTarget!!
                        renameTarget = null
                        onRenameConversation(target.id, renameDraft)
                    },
                    enabled = renameDraft.isNotBlank()
                ) {
                    Text(if (isBengali) "সংরক্ষণ" else "Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text(if (isBengali) "বাতিল" else "Cancel")
                }
            }
        )
    }

    if (showDeleteAllDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAllDialog = false },
            title = { Text(if (isBengali) "সব হিস্ট্রি মুছে ফেলবেন?" else "Delete all history?") },
            text = {
                Text(
                    if (isBengali) "আপনার সব কথোপকথন স্থায়ীভাবে মুছে ফেলা হবে। এটি আর ফিরিয়ে আনা যাবে না।"
                    else "All your saved conversations will be permanently deleted. This cannot be undone."
                )
            },
            confirmButton = {
                Button(onClick = { showDeleteAllDialog = false; onDeleteAll() }) {
                    Text(if (isBengali) "সব মুছে ফেলুন" else "Delete All")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAllDialog = false }) {
                    Text(if (isBengali) "বাতিল" else "Cancel")
                }
            }
        )
    }
}
