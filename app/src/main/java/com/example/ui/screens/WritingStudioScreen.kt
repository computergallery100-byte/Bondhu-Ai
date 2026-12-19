package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.SafetyUtils
import com.example.ui.components.AiDisclaimerBanner
import com.example.ui.components.TypingIndicatorBubble
import com.example.ui.state.GenerationState

private data class WritingToolSpec(
    val id: String,
    val titleBn: String,
    val titleEn: String,
    val hintBn: String,
    val hintEn: String
)

private val writingTools = listOf(
    WritingToolSpec("email", "ইমেইল রাইটার", "Email Writer", "প্রাপক, বিষয় ও মূল কথা লিখুন...", "Recipient, subject, tone & key points..."),
    WritingToolSpec("cv", "সিভি ও রেজিউমে", "CV and Resume Helper", "আপনার পদবি, অভিজ্ঞতা ও দক্ষতা লিখুন...", "Role, experience, education & skills..."),
    WritingToolSpec("application", "আবেদনপত্র", "Application Writer", "ছুটি, চাকরি বা প্রতিষ্ঠানের নাম ও কারণ লিখুন...", "Type of application, organization & reason..."),
    WritingToolSpec("caption", "সোশ্যাল ক্যাপশন", "Social Media Caption", "ছবি বা পোস্টের বিষয় ও মুড লিখুন...", "Topic, mood & platform..."),
    WritingToolSpec("facebook", "ফেসবুক পোস্ট", "Facebook Post Writer", "পোস্টের বিষয় ও লক্ষ্য দর্শক লিখুন...", "Post topic, style & target audience..."),
    WritingToolSpec("blog", "ব্লগ রাইটার", "Blog Writer", "শিরোনাম, মূল পয়েন্ট ও শব্দসংখ্যা লিখুন...", "Blog topic, key sections & length..."),
    WritingToolSpec("rewrite", "লেখা পুনর্লিখন", "Text Rewriter", "যে লেখাটি সুন্দরভাবে সাজাতে চান তা পেস্ট করুন...", "Paste the text you want rewritten..."),
    WritingToolSpec("grammar", "ব্যাকরণ সংশোধন", "Grammar Correction", "বানান ও ব্যাকরণ ঠিক করতে লেখাটি পেস্ট করুন...", "Paste text to proofread and fix..."),
    WritingToolSpec("translate", "অনুবাদ", "Translation", "অনুবাদ করতে চান এমন লেখাটি লিখুন...", "Enter text to translate..."),
    WritingToolSpec("summary", "সারসংক্ষেপ", "Content Summarizer", "দীর্ঘ লেখা বা অনুচ্ছেদ পেস্ট করুন...", "Paste long text to summarize..."),
    WritingToolSpec("ideas", "সৃজনশীল আইডিয়া", "Creative Ideas", "ব্যবসা, কনটেন্ট বা প্রজেক্টের বিষয় লিখুন...", "Topic for brainstorming ideas...")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WritingStudioScreen(
    state: GenerationState,
    defaultLanguage: String,
    isBengali: Boolean,
    onGenerate: (toolTitle: String, promptDetails: String, targetLang: String) -> Unit,
    onReset: () -> Unit,
    onBack: () -> Unit,
    onCopiedNotice: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var selectedTool by remember { mutableStateOf(writingTools.first()) }
    var targetLanguage by remember { mutableStateOf(defaultLanguage) }
    var detailsInput by remember { mutableStateOf("") }
    var toneInput by remember { mutableStateOf(if (defaultLanguage == "bn") "পেশাদার" else "Professional") }
    var editableResult by remember { mutableStateOf("") }

    LaunchedEffect(state) {
        when (state) {
            is GenerationState.Streaming -> editableResult = state.text
            is GenerationState.Success -> editableResult = state.text
            else -> Unit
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
                    IconButton(onClick = onBack, modifier = Modifier.testTag("writing_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_navigate_back))
                    }
                },
                title = {
                    Text(
                        if (isBengali) "AI রাইটিং স্টুডিও" else "AI Writing Studio",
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
                .testTag("writing_studio_screen"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (isBengali) "টুল নির্বাচন করুন (১১টি)" else "Choose a Writing Tool (11)",
                style = MaterialTheme.typography.labelLarge
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                writingTools.forEach { tool ->
                    FilterChip(
                        selected = selectedTool.id == tool.id,
                        onClick = {
                            selectedTool = tool
                            onReset()
                            editableResult = ""
                        },
                        label = { Text(if (isBengali) tool.titleBn else tool.titleEn) },
                        modifier = Modifier.testTag("writing_tool_${tool.id}")
                    )
                }
            }

            // Target output language
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (isBengali) "আউটপুট ভাষা:" else "Output language:",
                    style = MaterialTheme.typography.bodyMedium
                )
                FilterChip(
                    selected = targetLanguage == "bn",
                    onClick = { targetLanguage = "bn" },
                    label = { Text("বাংলা") }
                )
                FilterChip(
                    selected = targetLanguage == "en",
                    onClick = { targetLanguage = "en" },
                    label = { Text("English") }
                )
            }

            OutlinedTextField(
                value = detailsInput,
                onValueChange = { detailsInput = it },
                label = { Text(if (isBengali) selectedTool.titleBn else selectedTool.titleEn) },
                placeholder = { Text(if (isBengali) selectedTool.hintBn else selectedTool.hintEn) },
                minLines = 3,
                maxLines = 7,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("writing_details_input")
            )

            OutlinedTextField(
                value = toneInput,
                onValueChange = { toneInput = it },
                label = { Text(if (isBengali) "টোন / শৈলী (ঐচ্ছিক)" else "Tone / Style (optional)") },
                placeholder = { Text("Professional, Friendly, Formal, Creative...") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    val combined = buildString {
                        append(detailsInput.trim())
                        if (toneInput.isNotBlank()) {
                            append("\nPreferred tone: ${toneInput.trim()}")
                        }
                    }
                    editableResult = ""
                    onGenerate(selectedTool.titleEn, combined, targetLanguage)
                },
                enabled = detailsInput.isNotBlank() && state !is GenerationState.Loading && state !is GenerationState.Streaming,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("writing_generate_button")
            ) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (isBengali) "তৈরি করুন" else "Generate")
            }

            when (state) {
                GenerationState.Loading -> TypingIndicatorBubble(if (isBengali) "লেখা তৈরি হচ্ছে..." else "Writing content...")
                is GenerationState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
                else -> Unit
            }

            if (editableResult.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (isBengali) "ফলাফল (সম্পাদনাযোগ্য)" else "Result (editable)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        OutlinedTextField(
                            value = editableResult,
                            onValueChange = { editableResult = it },
                            minLines = 5,
                            maxLines = 16,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            IconButton(onClick = {
                                clipboard.setText(AnnotatedString(editableResult))
                                onCopiedNotice()
                            }) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = stringResource(R.string.cd_copy))
                            }
                            IconButton(onClick = {
                                SafetyUtils.shareText(context, selectedTool.titleEn, editableResult)
                            }) {
                                Icon(Icons.Outlined.Share, contentDescription = stringResource(R.string.cd_share))
                            }
                        }
                        AiDisclaimerBanner(isBengali = isBengali)
                    }
                }
            }
        }
    }
}
