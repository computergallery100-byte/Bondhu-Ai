package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.UiConversation
import com.example.ui.components.AnimatedAiOrb
import com.example.ui.components.BondhuBrandLogo
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.VividViolet
import com.google.firebase.auth.FirebaseUser

private data class QuickAction(
    val id: String,
    val titleBn: String,
    val titleEn: String,
    val subtitleBn: String,
    val subtitleEn: String,
    val icon: ImageVector,
    val accent: Color
)

@Composable
fun HomeScreen(
    currentUser: FirebaseUser?,
    isBengali: Boolean,
    conversations: List<UiConversation>,
    onSendPrompt: (String) -> Unit,
    onOpenChat: () -> Unit,
    onOpenVoice: () -> Unit,
    onOpenImage: () -> Unit,
    onOpenPdf: () -> Unit,
    onOpenWriting: () -> Unit,
    onOpenLearn: () -> Unit,
    onOpenConversation: (UiConversation) -> Unit,
    onDeleteConversation: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    var draftPrompt by remember { mutableStateOf("") }
    val userName = currentUser?.displayName?.split(" ")?.firstOrNull()
        ?: if (isBengali) "বন্ধু" else "Friend"

    val quickActions = remember {
        listOf(
            QuickAction("chat", "AI চ্যাট", "AI Chat", "কথা বলুন ও প্রশ্ন করুন", "Fast Q&A", Icons.Outlined.ChatBubbleOutline, ElectricCyan),
            QuickAction("image", "ছবি দিয়ে প্রশ্ন", "Ask with Image", "ছবি বিশ্লেষণ", "Visual insight", Icons.Outlined.Image, VividViolet),
            QuickAction("pdf", "PDF অ্যাসিস্ট্যান্ট", "PDF Assistant", "পড়ুন ও সারসংক্ষেপ", "Summarize docs", Icons.Outlined.PictureAsPdf, RoyalBlue),
            QuickAction("voice", "ভয়েস অ্যাসিস্ট্যান্ট", "Voice Assistant", "বলুন ও শুনুন", "Speak & listen", Icons.Outlined.Mic, Color(0xFF34D399)),
            QuickAction("writing", "AI রাইটিং", "AI Writing", "ইমেইল, সিভি, পোস্ট", "Write faster", Icons.Outlined.EditNote, Color(0xFFF59E0B)),
            QuickAction("learn", "নতুন কিছু শিখুন", "Learn Something", "সহজ ব্যাখ্যা", "Study tutor", Icons.Outlined.School, Color(0xFFF472B6))
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("home_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BondhuBrandLogo(size = 38.dp)
                    Column {
                        Text(
                            text = if (isBengali) "স্বাগতম, $userName" else "Hello, $userName",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (currentUser != null) {
                                if (isBengali) "ক্লাউড সিঙ্ক চালু" else "Cloud Sync Active"
                            } else {
                                if (isBengali) "গেস্ট মোড • অন-ডিভাইস" else "Guest Mode • On-device"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (currentUser?.photoUrl != null) {
                        AsyncImage(
                            model = currentUser.photoUrl,
                            contentDescription = stringResource(R.string.cd_profile_avatar),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .clickable { onOpenSettings() }
                        )
                    } else {
                        IconButton(onClick = onOpenSettings) {
                            Icon(
                                imageVector = Icons.Outlined.Person,
                                contentDescription = stringResource(R.string.cd_profile_avatar),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("home_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = stringResource(R.string.cd_settings),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Hero Section with Glowing Orb
        item {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        brush = Brush.verticalGradient(
                            listOf(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.18f),
                                MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.4f)
                            )
                        ),
                        shape = RoundedCornerShape(28.dp)
                    ),
                border = BorderStroke(
                    1.dp,
                    Brush.linearGradient(
                        listOf(ElectricCyan.copy(alpha = 0.35f), VividViolet.copy(alpha = 0.35f))
                    )
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AnimatedAiOrb(size = 112.dp)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "কীভাবে সাহায্য করতে পারি?",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Ask me anything. I'm here to help.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Main Prompt Input Box
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    OutlinedTextField(
                        value = draftPrompt,
                        onValueChange = { draftPrompt = it },
                        placeholder = {
                            Text(
                                text = if (isBengali) "যেকোনো প্রশ্ন লিখুন..." else "Ask Bondhu AI anything...",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        maxLines = 4,
                        minLines = 2,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_prompt_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onOpenVoice,
                                modifier = Modifier.testTag("home_mic_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Mic,
                                    contentDescription = stringResource(R.string.cd_voice_input),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(
                                onClick = onOpenImage,
                                modifier = Modifier.testTag("home_image_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Image,
                                    contentDescription = stringResource(R.string.cd_attach_image),
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            }
                            IconButton(
                                onClick = onOpenPdf,
                                modifier = Modifier.testTag("home_pdf_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Description,
                                    contentDescription = stringResource(R.string.cd_attach_pdf),
                                    tint = RoyalBlue
                                )
                            }
                        }
                        FilledIconButton(
                            onClick = {
                                val text = draftPrompt.trim()
                                if (text.isNotEmpty()) {
                                    draftPrompt = ""
                                    onSendPrompt(text)
                                } else {
                                    onOpenChat()
                                }
                            },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("home_send_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = stringResource(R.string.cd_send_message)
                            )
                        }
                    }
                }
            }
        }

        // Quick Action Grid (2 columns)
        item {
            Text(
                text = if (isBengali) "দ্রুত কাজসমূহ" else "Quick Actions",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                quickActions.chunked(2).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEach { action ->
                            QuickActionCard(
                                action = action,
                                isBengali = isBengali,
                                onClick = {
                                    when (action.id) {
                                        "chat" -> onOpenChat()
                                        "image" -> onOpenImage()
                                        "pdf" -> onOpenPdf()
                                        "voice" -> onOpenVoice()
                                        "writing" -> onOpenWriting()
                                        "learn" -> onOpenLearn()
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("quick_action_${action.id}")
                            )
                        }
                    }
                }
            }
        }

        // Recent Conversations Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isBengali) "সাম্প্রতিক কথোপকথন" else "Recent Conversations",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row {
                    TextButton(onClick = onOpenChat) {
                        Text(if (isBengali) "নতুন চ্যাট" else "New Chat")
                    }
                    if (conversations.isNotEmpty()) {
                        TextButton(onClick = onOpenHistory) {
                            Text(if (isBengali) "সব দেখুন" else "See All")
                        }
                    }
                }
            }
        }

        if (conversations.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.AutoAwesome,
                    title = if (isBengali) "এখনো কোনো কথোপকথন নেই" else "No conversations yet",
                    subtitle = if (isBengali) "উপরে প্রশ্ন লিখে বা নতুন চ্যাট শুরু করে Bondhu AI ব্যবহার করুন।"
                    else "Type a question above or start a new chat to begin.",
                    actionText = if (isBengali) "নতুন চ্যাট শুরু করুন" else "Start New Chat",
                    onAction = onOpenChat
                )
            }
        } else {
            items(conversations.take(4), key = { it.id }) { conv ->
                ConversationRowCard(
                    conversation = conv,
                    onClick = { onOpenConversation(conv) },
                    onDelete = { onDeleteConversation(conv.id) }
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun QuickActionCard(
    action: QuickAction,
    isBengali: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(action.accent.copy(alpha = 0.16f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = action.icon,
                    contentDescription = action.titleEn,
                    tint = action.accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Text(
                text = if (isBengali) action.titleBn else action.titleEn,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (isBengali) action.subtitleBn else action.subtitleEn,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ConversationRowCard(
    conversation: UiConversation,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    onRename: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.ChatBubbleOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = conversation.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (conversation.preview.isNotBlank()) {
                    Text(
                        text = conversation.preview,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (onRename != null) {
                IconButton(onClick = onRename) {
                    Icon(
                        imageVector = Icons.Outlined.EditNote,
                        contentDescription = "Rename",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(R.string.cd_delete),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
