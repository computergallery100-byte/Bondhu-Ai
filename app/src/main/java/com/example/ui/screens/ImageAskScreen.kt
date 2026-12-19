package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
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
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.ui.components.AiDisclaimerBanner
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MediaConsentDialog
import com.example.ui.components.TypingIndicatorBubble
import com.example.ui.state.GenerationState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageAskScreen(
    state: GenerationState,
    consentAccepted: Boolean,
    isBengali: Boolean,
    onAcceptConsent: () -> Unit,
    onAnalyzeImage: (Bitmap, String) -> Unit,
    onReset: () -> Unit,
    onBack: () -> Unit,
    onCopiedNotice: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var imageLabel by remember { mutableStateOf("") }
    var loadError by remember { mutableStateOf<String?>(null) }
    var question by remember { mutableStateOf("") }
    var showConsent by remember { mutableStateOf(false) }

    // Zero-permission Android Photo Picker (Play Policy compliant)
    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            loadError = null
            val (name, size) = MediaProcessor.getFileMeta(context, uri)
            imageLabel = "$name (${MediaProcessor.formatBytes(size)})"
            scope.launch {
                MediaProcessor.decodeAndScaleBitmap(context, uri)
                    .onSuccess { bmp ->
                        selectedBitmap = bmp
                        onReset()
                    }
                    .onFailure { err ->
                        loadError = err.localizedMessage ?: "Failed to load selected image."
                    }
            }
        }
    }

    fun triggerAnalyze() {
        val bmp = selectedBitmap ?: return
        if (!consentAccepted) {
            showConsent = true
        } else {
            onAnalyzeImage(bmp, question)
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
                    IconButton(onClick = onBack, modifier = Modifier.testTag("image_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_navigate_back))
                    }
                },
                title = {
                    Text(
                        if (isBengali) "ছবি দিয়ে প্রশ্ন করুন" else "Ask with Image",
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
                .testTag("image_ask_screen"),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (selectedBitmap == null) {
                EmptyStateCard(
                    icon = Icons.Outlined.Image,
                    title = if (isBengali) "একটি ছবি নির্বাচন করুন" else "Select an image",
                    subtitle = if (isBengali) {
                        "Android Photo Picker দিয়ে নিরাপদভাবে ছবি নির্বাচন করুন (কোনো স্টোরেজ অনুমতির প্রয়োজন নেই)। ছবি স্থায়ীভাবে সংরক্ষিত হয় না।"
                    } else {
                        "Pick a photo safely with Android Photo Picker (no storage permission needed). Images are never permanently stored."
                    },
                    actionText = if (isBengali) "ছবি নির্বাচন করুন" else "Choose Image",
                    onAction = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Image(
                            bitmap = selectedBitmap!!.asImageBitmap(),
                            contentDescription = "Selected image preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 280.dp)
                                .clip(RoundedCornerShape(16.dp))
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = imageLabel.ifBlank { "Image ready" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Row {
                                OutlinedButton(
                                    onClick = {
                                        photoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(if (isBengali) "বদলান" else "Replace")
                                }
                                IconButton(
                                    onClick = {
                                        selectedBitmap = null
                                        imageLabel = ""
                                        onReset()
                                    }
                                ) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Remove image")
                                }
                            }
                        }
                    }
                }
            }

            if (!loadError.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = loadError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            OutlinedTextField(
                value = question,
                onValueChange = { question = it },
                label = {
                    Text(if (isBengali) "ছবিটি সম্পর্কে আপনার প্রশ্ন" else "Your question about this image")
                },
                placeholder = {
                    Text(
                        if (isBengali) "যেমন: এই ছবিতে কী আছে? অথবা লেখাগুলো অনুবাদ করো।"
                        else "e.g., Explain what's in this photo or transcribe the text"
                    )
                },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("image_question_input")
            )

            Button(
                onClick = { triggerAnalyze() },
                enabled = selectedBitmap != null && state !is GenerationState.Loading && state !is GenerationState.Streaming,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("image_analyze_button")
            ) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (isBengali) "ছবি বিশ্লেষণ করুন" else "Analyze Image")
            }

            when (state) {
                GenerationState.Idle -> Unit
                GenerationState.Loading -> {
                    TypingIndicatorBubble(if (isBengali) "ছবি বিশ্লেষণ হচ্ছে..." else "Analyzing image...")
                }
                is GenerationState.Streaming, is GenerationState.Success -> {
                    val text = if (state is GenerationState.Streaming) state.text else (state as GenerationState.Success).text
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            MarkdownText(markdown = text, onCodeCopied = onCopiedNotice)
                            if (state is GenerationState.Success) {
                                Row {
                                    IconButton(onClick = {
                                        clipboard.setText(AnnotatedString(text))
                                        onCopiedNotice()
                                    }) {
                                        Icon(Icons.Outlined.ContentCopy, contentDescription = stringResource(R.string.cd_copy))
                                    }
                                    IconButton(onClick = {
                                        SafetyUtils.shareText(context, "Bondhu AI Image Analysis", text)
                                    }) {
                                        Icon(Icons.Outlined.Share, contentDescription = stringResource(R.string.cd_share))
                                    }
                                    IconButton(onClick = { triggerAnalyze() }) {
                                        Icon(Icons.Outlined.Refresh, contentDescription = stringResource(R.string.cd_regenerate))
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
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(onClick = { triggerAnalyze() }) {
                                Text(if (isBengali) "পুনরায় চেষ্টা" else "Retry")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showConsent) {
        MediaConsentDialog(
            isBengali = isBengali,
            fileTypeLabel = if (isBengali) "ছবি" else "image",
            onAccept = {
                showConsent = false
                onAcceptConsent()
                selectedBitmap?.let { onAnalyzeImage(it, question) }
            },
            onDismiss = { showConsent = false }
        )
    }
}
