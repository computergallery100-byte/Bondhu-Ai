package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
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
import com.example.data.MediaProcessor
import com.example.data.PdfLoadResult
import com.example.ui.components.AiDisclaimerBanner
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MediaConsentDialog
import com.example.ui.components.TypingIndicatorBubble
import com.example.ui.state.GenerationState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfAssistantScreen(
    pdfLoadState: PdfLoadResult?,
    isLoadingFile: Boolean,
    aiState: GenerationState,
    consentAccepted: Boolean,
    isBengali: Boolean,
    onAcceptConsent: () -> Unit,
    onPickPdf: (Uri) -> Unit,
    onClearPdf: () -> Unit,
    onRunTask: (String) -> Unit,
    onBack: () -> Unit,
    onCopiedNotice: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var question by remember { mutableStateOf("") }
    var pendingPrompt by remember { mutableStateOf<String?>(null) }

    val pdfPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onPickPdf(uri)
    }

    fun executeWithConsent(prompt: String) {
        if (!consentAccepted) {
            pendingPrompt = prompt
        } else {
            onRunTask(prompt)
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
                    IconButton(onClick = onBack, modifier = Modifier.testTag("pdf_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_navigate_back))
                    }
                },
                title = {
                    Text(
                        if (isBengali) "PDF অ্যাসিস্ট্যান্ট" else "PDF Assistant",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .testTag("pdf_screen"),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (isLoadingFile) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                        Text(
                            if (isBengali) "PDF লোকালি পড়া হচ্ছে..." else "Extracting PDF locally..."
                        )
                    }
                }
            } else when (pdfLoadState) {
                null -> {
                    EmptyStateCard(
                        icon = Icons.Outlined.PictureAsPdf,
                        title = if (isBengali) "একটি PDF নির্বাচন করুন" else "Choose a PDF document",
                        subtitle = if (isBengali) {
                            "সর্বোচ্চ ১২ MB ও ৫০ পৃষ্ঠা। লেখাগুলো আপনার ডিভাইসেই বের করা হয় এবং ডকুমেন্ট স্থায়ীভাবে সংরক্ষিত হয় না।"
                        } else {
                            "Up to 12 MB and 50 pages. Text is extracted locally on your device and documents are never permanently stored."
                        },
                        actionText = if (isBengali) "PDF নির্বাচন করুন" else "Select PDF",
                        onAction = { pdfPicker.launch(arrayOf("application/pdf")) }
                    )
                }

                is PdfLoadResult.PasswordProtected -> {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Outlined.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                Text(pdfLoadState.fileName, fontWeight = FontWeight.SemiBold)
                            }
                            Text(
                                if (isBengali) {
                                    "এই PDF টি পাসওয়ার্ড-সুরক্ষিত। অনুগ্রহ করে একটি আনলক করা PDF নির্বাচন করুন।"
                                } else {
                                    "This PDF is password-protected (${MediaProcessor.formatBytes(pdfLoadState.sizeBytes)}). Please unlock it first or pick another PDF."
                                },
                                style = MaterialTheme.typography.bodySmall
                            )
                            OutlinedButton(onClick = { pdfPicker.launch(arrayOf("application/pdf")) }) {
                                Text(if (isBengali) "অন্য PDF নির্বাচন করুন" else "Choose Another PDF")
                            }
                        }
                    }
                }

                is PdfLoadResult.Error -> {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(pdfLoadState.message, style = MaterialTheme.typography.bodyMedium)
                            OutlinedButton(onClick = { pdfPicker.launch(arrayOf("application/pdf")) }) {
                                Text(if (isBengali) "আবার চেষ্টা করুন" else "Try Another PDF")
                            }
                        }
                    }
                }

                is PdfLoadResult.Ready -> {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (pdfLoadState.previewBitmap != null) {
                                    Image(
                                        bitmap = pdfLoadState.previewBitmap.asImageBitmap(),
                                        contentDescription = "PDF first page preview",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(64.dp, 84.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                } else {
                                    Icon(
                                        Icons.Outlined.PictureAsPdf,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(44.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = pdfLoadState.fileName,
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 2
                                    )
                                    Text(
                                        text = "${MediaProcessor.formatBytes(pdfLoadState.sizeBytes)} • ${pdfLoadState.pageCount} pages",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = if (pdfLoadState.isScannedOrImageOnly) {
                                            if (isBengali) "স্ক্যান করা PDF (চিত্র বিশ্লেষণ মোড)" else "Scanned/image PDF (visual analysis mode)"
                                        } else {
                                            "${pdfLoadState.extractedText.length} chars extracted locally"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(onClick = onClearPdf) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Remove PDF")
                                }
                            }

                            if (pdfLoadState.isScannedOrImageOnly || pdfLoadState.isTruncated) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Icon(Icons.Outlined.WarningAmber, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Text(
                                            text = if (pdfLoadState.isScannedOrImageOnly) {
                                                if (isBengali) "এই PDF-এ সরাসরি নির্বাচনযোগ্য লেখা নেই। AI প্রথম পৃষ্ঠাটি ছবি হিসেবে পড়ার চেষ্টা করবে।"
                                                else "No selectable text found. Gemini will inspect the rendered first page visually."
                                            } else {
                                                if (isBengali) "বড় ডকুমেন্ট হওয়ায় প্রথম অংশের লেখা বিশ্লেষণ করা হবে।"
                                                else "Document is long; text was truncated to stay within safe token limits."
                                            },
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Quick PDF action chips
                    Text(
                        text = if (isBengali) "দ্রুত কাজ বেছে নিন" else "Quick PDF Tasks",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AssistChip(
                            onClick = {
                                executeWithConsent(
                                    if (isBengali) "এই PDF-এর একটি স্পষ্ট ও সংক্ষিপ্ত সারসংক্ষেপ বাংলায় দাও।"
                                    else "Provide a clear, structured summary of this PDF."
                                )
                            },
                            label = { Text(if (isBengali) "সারসংক্ষেপ" else "Summarize") }
                        )
                        AssistChip(
                            onClick = {
                                executeWithConsent(
                                    if (isBengali) "এই ডকুমেন্টের সবচেয়ে গুরুত্বপূর্ণ পয়েন্টগুলো বুলেট আকারে লেখো।"
                                    else "Extract the most important key points as concise bullets."
                                )
                            },
                            label = { Text(if (isBengali) "মূল পয়েন্ট" else "Key Points") }
                        )
                        AssistChip(
                            onClick = {
                                executeWithConsent(
                                    if (isBengali) "শিক্ষার্থীদের জন্য এই PDF থেকে সহজ স্টাডি নোট তৈরি করো।"
                                    else "Generate well-organized study notes from this PDF."
                                )
                            },
                            label = { Text(if (isBengali) "স্টাডি নোট" else "Study Notes") }
                        )
                        AssistChip(
                            onClick = {
                                executeWithConsent(
                                    if (isBengali) "এই ডকুমেন্টের কঠিন অংশ বা পরিভাষাগুলো সহজ ভাষায় ব্যাখ্যা করো।"
                                    else "Explain the difficult passages or technical terms in simple language."
                                )
                            },
                            label = { Text(if (isBengali) "সহজ ব্যাখ্যা" else "Explain Terms") }
                        )
                    }

                    OutlinedTextField(
                        value = question,
                        onValueChange = { question = it },
                        label = { Text(if (isBengali) "PDF নিয়ে যেকোনো প্রশ্ন করুন" else "Ask a question about this PDF") },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pdf_question_input")
                    )

                    Button(
                        onClick = {
                            val q = question.trim().ifBlank {
                                if (isBengali) "এই PDF সারসংক্ষেপ করো।" else "Summarize this PDF."
                            }
                            executeWithConsent(q)
                        },
                        enabled = aiState !is GenerationState.Loading && aiState !is GenerationState.Streaming,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("pdf_submit_button")
                    ) {
                        Text(if (isBengali) "বিশ্লেষণ শুরু করুন" else "Analyze PDF")
                    }
                }
            }

            when (aiState) {
                GenerationState.Idle -> Unit
                GenerationState.Loading -> TypingIndicatorBubble(if (isBengali) "ডকুমেন্ট বিশ্লেষণ হচ্ছে..." else "Analyzing document...")
                is GenerationState.Streaming, is GenerationState.Success -> {
                    val text = if (aiState is GenerationState.Streaming) aiState.text else (aiState as GenerationState.Success).text
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            MarkdownText(markdown = text, onCodeCopied = onCopiedNotice)
                            if (aiState is GenerationState.Success) {
                                Row {
                                    IconButton(onClick = {
                                        clipboard.setText(AnnotatedString(text))
                                        onCopiedNotice()
                                    }) {
                                        Icon(Icons.Outlined.ContentCopy, contentDescription = stringResource(R.string.cd_copy))
                                    }
                                    IconButton(onClick = {
                                        SafetyUtils.shareText(context, "Bondhu AI PDF Notes", text)
                                    }) {
                                        Icon(Icons.Outlined.Share, contentDescription = stringResource(R.string.cd_share))
                                    }
                                }
                            }
                            AiDisclaimerBanner(
                                isBengali = isBengali,
                                showHighStakes = SafetyUtils.isHighStakesTopic(text)
                            )
                        }
                    }
                }
                is GenerationState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = aiState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }
        }
    }

    if (pendingPrompt != null) {
        MediaConsentDialog(
            isBengali = isBengali,
            fileTypeLabel = "PDF",
            onAccept = {
                val p = pendingPrompt!!
                pendingPrompt = null
                onAcceptConsent()
                onRunTask(p)
            },
            onDismiss = { pendingPrompt = null }
        )
    }
}
