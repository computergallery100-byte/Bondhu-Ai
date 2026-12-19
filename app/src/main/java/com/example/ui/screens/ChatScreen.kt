package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.MarkdownText
import com.example.core.SafetyUtils
import com.example.data.UiMessage
import com.example.ui.components.AiDisclaimerBanner
import com.example.ui.components.BondhuBrandLogo
import com.example.ui.components.TypingIndicatorBubble
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.VividViolet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    messages: List<UiMessage>,
    isGenerating: Boolean,
    errorMessage: String?,
    isBengali: Boolean,
    onBack: () -> Unit,
    onSendMessage: (String) -> Unit,
    onStopGeneration: () -> Unit,
    onRegenerate: () -> Unit,
    onRetryFailed: () -> Unit,
    onNewChat: () -> Unit,
    onClearChat: () -> Unit,
    onSpeakText: (String) -> Unit,
    onOpenVoice: () -> Unit,
    onReportResponse: (snippet: String, reason: String) -> Unit,
    onCopiedNotice: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()
    var inputText by remember { mutableStateOf("") }
    var showClearDialog by remember { mutableStateOf(false) }
    var reportingSnippet by remember { mutableStateOf<String?>(null) }
    var reportReason by remember { mutableStateOf("") }

    LaunchedEffect(messages.size, messages.lastOrNull()?.content?.length) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.statusBars,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_navigate_back)
                        )
                    }
                },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BondhuBrandLogo(size = 32.dp)
                        Column {
                            Text(
                                text = "Bondhu AI",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = if (isGenerating) {
                                    if (isBengali) "উত্তর তৈরি হচ্ছে..." else "Generating..."
                                } else {
                                    if (isBengali) "এআই অ্যাসিস্ট্যান্ট" else "AI Assistant"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onNewChat, modifier = Modifier.testTag("chat_new_button")) {
                        Icon(
                            imageVector = Icons.Outlined.AddComment,
                            contentDescription = stringResource(R.string.cd_new_chat)
                        )
                    }
                    IconButton(
                        onClick = { showClearDialog = true },
                        enabled = messages.isNotEmpty(),
                        modifier = Modifier.testTag("chat_clear_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteSweep,
                            contentDescription = "Clear conversation"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .imePadding()
                .testTag("chat_screen")
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (messages.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 36.dp, bottom = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .background(
                                        Brush.linearGradient(listOf(ElectricCyan.copy(alpha = 0.25f), VividViolet.copy(alpha = 0.25f))),
                                        RoundedCornerShape(20.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                            Text(
                                text = if (isBengali) "কী নিয়ে কথা বলতে চান?" else "What would you like to explore?",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = if (isBengali) "বাংলা বা ইংরেজিতে লিখুন—আমি আপনার ভাষাতেই উত্তর দেব।"
                                else "Write in Bengali or English — I will match your language automatically.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(8.dp))
                            val starters = if (isBengali) listOf(
                                "আজকের জন্য একটি উৎপাদনশীল পড়ার রুটিন তৈরি করো",
                                "বাংলাদেশ ভ্রমণের সেরা ৫টি জায়গা বলো",
                                "একটি প্রফেশনাল ইমেইলের খসড়া লিখে দাও"
                            ) else listOf(
                                "Explain Kotlin Coroutines in simple steps",
                                "Plan a 3-day trip across Sylhet, Bangladesh",
                                "Write a polite follow-up email after an interview"
                            )
                            starters.forEach { starter ->
                                SuggestionChip(
                                    onClick = { onSendMessage(starter) },
                                    label = { Text(starter, style = MaterialTheme.typography.bodySmall) }
                                )
                            }
                        }
                    }
                } else {
                    items(messages, key = { it.id }) { msg ->
                        val isLastAssistant = msg.role == "assistant" && msg.id == messages.lastOrNull { it.role == "assistant" }?.id
                        if (msg.role == "user") {
                            UserBubble(message = msg)
                        } else {
                            AssistantBubble(
                                message = msg,
                                isBengali = isBengali,
                                showRegenerate = isLastAssistant && !isGenerating,
                                onCopy = {
                                    clipboard.setText(AnnotatedString(msg.content))
                                    onCopiedNotice()
                                },
                                onShare = {
                                    SafetyUtils.shareText(context, "Bondhu AI Response", msg.content)
                                },
                                onSpeak = { onSpeakText(msg.content) },
                                onRegenerate = onRegenerate,
                                onRetry = onRetryFailed,
                                onReport = {
                                    reportingSnippet = msg.content.take(500)
                                    reportReason = ""
                                }
                            )
                        }
                    }
                }
            }

            if (!errorMessage.isNullOrBlank() && messages.lastOrNull()?.errorFlag != true) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onRetryFailed) {
                            Text(if (isBengali) "পুনরায় চেষ্টা" else "Retry")
                        }
                    }
                }
            }

            // Bottom composer
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = onOpenVoice,
                            modifier = Modifier.testTag("chat_mic_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Mic,
                                contentDescription = stringResource(R.string.cd_voice_input),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            placeholder = {
                                Text(
                                    if (isBengali) "বার্তা লিখুন..." else "Message Bondhu AI...",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            },
                            shape = RoundedCornerShape(22.dp),
                            maxLines = 5,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("chat_input_field")
                        )
                        if (isGenerating) {
                            FilledIconButton(
                                onClick = onStopGeneration,
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                                ),
                                modifier = Modifier.testTag("chat_stop_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Stop,
                                    contentDescription = stringResource(R.string.cd_stop_generation)
                                )
                            }
                        } else {
                            FilledIconButton(
                                onClick = {
                                    val t = inputText.trim()
                                    if (t.isNotEmpty()) {
                                        inputText = ""
                                        onSendMessage(t)
                                    }
                                },
                                enabled = inputText.isNotBlank(),
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("chat_send_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = stringResource(R.string.cd_send_message)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    AiDisclaimerBanner(isBengali = isBengali, showHighStakes = false)
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text(if (isBengali) "কথোপকথন মুছে ফেলবেন?" else "Clear conversation?") },
            text = {
                Text(
                    if (isBengali) "এই চ্যাটের সব বার্তা স্থায়ীভাবে মুছে ফেলা হবে।"
                    else "All messages in this conversation will be permanently removed."
                )
            },
            confirmButton = {
                Button(onClick = { showClearDialog = false; onClearChat() }) {
                    Text(if (isBengali) "মুছে ফেলুন" else "Clear")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(if (isBengali) "বাতিল" else "Cancel")
                }
            }
        )
    }

    if (reportingSnippet != null) {
        AlertDialog(
            onDismissRequest = { reportingSnippet = null },
            title = { Text(if (isBengali) "AI উত্তর রিপোর্ট করুন" else "Report AI Response") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        if (isBengali) "কী সমস্যা হয়েছে তা সংক্ষেপে লিখুন:"
                        else "Tell us briefly what was harmful, inaccurate, or inappropriate:",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = reportReason,
                        onValueChange = { reportReason = it },
                        placeholder = {
                            Text(if (isBengali) "ভুল তথ্য / অনুপযুক্ত উত্তর..." else "Inaccurate / unsafe content...")
                        },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onReportResponse(
                            reportingSnippet.orEmpty(),
                            reportReason.ifBlank { "Problematic AI response" }
                        )
                        reportingSnippet = null
                    }
                ) {
                    Text(if (isBengali) "রিপোর্ট পাঠান" else "Submit Report")
                }
            },
            dismissButton = {
                TextButton(onClick = { reportingSnippet = null }) {
                    Text(if (isBengali) "বাতিল" else "Cancel")
                }
            }
        )
    }
}

@Composable
private fun UserBubble(message: UiMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp, 20.dp, 4.dp, 20.dp),
            color = RoyalBlue,
            modifier = Modifier.widthIn(max = 310.dp)
        ) {
            Text(
                text = message.content,
                style = MaterialTheme.typography.bodyLarge,
                color = androidx.compose.ui.graphics.Color.White,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
private fun AssistantBubble(
    message: UiMessage,
    isBengali: Boolean,
    showRegenerate: Boolean,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onSpeak: () -> Unit,
    onRegenerate: () -> Unit,
    onRetry: () -> Unit,
    onReport: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (message.isStreaming && message.content.isBlank()) {
            TypingIndicatorBubble(
                label = if (isBengali) "Bondhu AI চিন্তা করছে..." else "Bondhu AI is thinking..."
            )
            return
        }

        Surface(
            shape = RoundedCornerShape(20.dp, 20.dp, 20.dp, 4.dp),
            color = if (message.errorFlag) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(
                1.dp,
                if (message.errorFlag) MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
            ),
            modifier = Modifier.widthIn(max = 350.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = if (message.errorFlag) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (isBengali) "Bondhu AI • এআই উত্তর" else "Bondhu AI • AI-generated",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                MarkdownText(
                    markdown = message.content,
                    textColor = if (message.errorFlag) MaterialTheme.colorScheme.onErrorContainer
                    else MaterialTheme.colorScheme.onSurface,
                    onCodeCopied = onCopy
                )

                if (SafetyUtils.isHighStakesTopic(message.content) && !message.errorFlag) {
                    AiDisclaimerBanner(isBengali = isBengali, showHighStakes = true)
                }
            }
        }

        if (!message.isStreaming) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (message.errorFlag) {
                    TextButton(onClick = onRetry) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isBengali) "আবার চেষ্টা করুন" else "Retry")
                    }
                } else {
                    IconButton(onClick = onCopy) {
                        Icon(
                            Icons.Outlined.ContentCopy,
                            contentDescription = stringResource(R.string.cd_copy),
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onShare) {
                        Icon(
                            Icons.Outlined.Share,
                            contentDescription = stringResource(R.string.cd_share),
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onSpeak) {
                        Icon(
                            Icons.Outlined.VolumeUp,
                            contentDescription = stringResource(R.string.cd_speak_response),
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (showRegenerate) {
                        IconButton(onClick = onRegenerate) {
                            Icon(
                                Icons.Outlined.Refresh,
                                contentDescription = stringResource(R.string.cd_regenerate),
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onReport) {
                        Icon(
                            Icons.Outlined.Flag,
                            contentDescription = stringResource(R.string.cd_report_response),
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
