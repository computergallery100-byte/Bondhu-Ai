package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.MarkdownText
import com.example.core.SafetyUtils
import com.example.core.SpeechInputState
import com.example.core.TtsPlaybackState
import com.example.core.VoiceManager
import com.example.data.BondhuAiRepository
import com.example.ui.components.AiDisclaimerBanner
import com.example.ui.components.TypingIndicatorBubble
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.VividViolet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceAssistantScreen(
    voiceManager: VoiceManager,
    aiRepository: BondhuAiRepository,
    voiceLocale: String,
    speechRate: Float,
    isBengali: Boolean,
    onVoiceLocaleChange: (String) -> Unit,
    onBack: () -> Unit,
    onCopiedNotice: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    val speechState by voiceManager.speechState.collectAsStateWithLifecycle()
    val ttsState by voiceManager.ttsState.collectAsStateWithLifecycle()
    val ttsNotice by voiceManager.ttsNotice.collectAsStateWithLifecycle()
    val rmsDb by voiceManager.rmsDb.collectAsStateWithLifecycle()

    var recognizedText by remember { mutableStateOf("") }
    var aiReply by remember { mutableStateOf("") }
    var isGenerating by remember { mutableStateOf(false) }
    var aiError by remember { mutableStateOf<String?>(null) }
    var permissionDeniedMsg by remember { mutableStateOf<String?>(null) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDeniedMsg = null
            voiceManager.startListening(voiceLocale)
        } else {
            permissionDeniedMsg = if (isBengali) {
                "ভয়েস ইনপুট ব্যবহার করতে মাইক্রোফোন অনুমতি প্রয়োজন। নিচে লিখেও প্রশ্ন করতে পারেন।"
            } else {
                "Microphone permission is required for voice input. You can also type your question below."
            }
        }
    }

    LaunchedEffect(speechState) {
        when (val st = speechState) {
            is SpeechInputState.Partial -> recognizedText = st.text
            is SpeechInputState.Result -> recognizedText = st.text
            else -> Unit
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            voiceManager.stopListening()
            voiceManager.stopSpeech()
        }
    }

    val isListening = speechState is SpeechInputState.Listening || speechState is SpeechInputState.Partial
    val pulseScale by animateFloatAsState(
        targetValue = if (isListening) (1f + (rmsDb / 24f).coerceIn(0f, 0.3f)) else 1f,
        label = "mic_pulse"
    )

    fun askAi(prompt: String) {
        val clean = prompt.trim()
        if (clean.isEmpty() || isGenerating) return
        aiError = null
        aiReply = ""
        isGenerating = true
        voiceManager.stopSpeech()
        scope.launch {
            try {
                val reply = aiRepository.streamSinglePrompt(clean) { acc ->
                    aiReply = acc
                }
                if (reply.isNotBlank()) {
                    aiReply = reply
                    voiceManager.speak(reply, localeTag = voiceLocale, speechRate = speechRate)
                } else {
                    aiError = if (isBengali) "কোনো উত্তর পাওয়া যায়নি।" else "No response received."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                aiError = SafetyUtils.friendlyAiError(e, isBengali)
            } finally {
                isGenerating = false
            }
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
                    IconButton(onClick = onBack, modifier = Modifier.testTag("voice_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_navigate_back))
                    }
                },
                title = {
                    Text(
                        if (isBengali) "ভয়েস অ্যাসিস্ট্যান্ট" else "Voice Assistant",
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
                .padding(20.dp)
                .testTag("voice_screen"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Language selector
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FilterChip(
                    selected = voiceLocale == "bn-BD",
                    onClick = { onVoiceLocaleChange("bn-BD") },
                    label = { Text("বাংলা (bn-BD)") },
                    modifier = Modifier.testTag("voice_locale_bn")
                )
                FilterChip(
                    selected = voiceLocale == "en-US",
                    onClick = { onVoiceLocaleChange("en-US") },
                    label = { Text("English (en-US)") },
                    modifier = Modifier.testTag("voice_locale_en")
                )
            }

            // Big pulsing Mic control
            Box(
                modifier = Modifier
                    .size(156.dp)
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(132.dp)
                        .scale(pulseScale)
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    (if (isListening) ElectricCyan else VividViolet).copy(alpha = 0.35f),
                                    Color.Transparent
                                )
                            ),
                            CircleShape
                        )
                )
                Surface(
                    onClick = {
                        if (isListening) {
                            voiceManager.stopListening()
                        } else {
                            val hasPerm = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) {
                                voiceManager.startListening(voiceLocale)
                            } else {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    },
                    shape = CircleShape,
                    color = if (isListening) ElectricCyan else MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(
                        2.dp,
                        if (isListening) Color.White.copy(alpha = 0.6f) else ElectricCyan.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier
                        .size(96.dp)
                        .testTag("voice_mic_toggle_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isListening) Icons.Outlined.MicOff else Icons.Outlined.Mic,
                            contentDescription = stringResource(R.string.cd_voice_input),
                            tint = if (isListening) Color(0xFF041326) else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                }
            }

            Text(
                text = when {
                    isListening -> if (isBengali) "শুনছি... শেষ করতে আবার ট্যাপ করুন" else "Listening... tap again to stop"
                    else -> if (isBengali) "কথা বলতে মাইক্রোফোনে ট্যাপ করুন" else "Tap the microphone to speak"
                },
                style = MaterialTheme.typography.titleMedium,
                color = if (isListening) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Errors & notices
            val errorMsg = permissionDeniedMsg ?: (speechState as? SpeechInputState.Error)?.message
            if (!errorMsg.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMsg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (!ttsNotice.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = ttsNotice.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Editable recognized text box before sending
            OutlinedTextField(
                value = recognizedText,
                onValueChange = { recognizedText = it },
                label = {
                    Text(if (isBengali) "শনাক্ত করা লেখা (সম্পাদনাযোগ্য)" else "Recognized text (editable before sending)")
                },
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("voice_transcript_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { recognizedText = ""; aiReply = ""; aiError = null; voiceManager.clearSpeechState(); voiceManager.stopSpeech() },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (isBengali) "মুছুন" else "Clear")
                }
                Button(
                    onClick = { askAi(recognizedText) },
                    enabled = recognizedText.isNotBlank() && !isGenerating,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("voice_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBengali) "পাঠান" else "Ask AI")
                }
            }

            // AI Response & TTS Controls
            if (isGenerating && aiReply.isBlank()) {
                TypingIndicatorBubble(if (isBengali) "উত্তর তৈরি হচ্ছে..." else "Thinking...")
            }

            if (!aiError.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = aiError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            if (aiReply.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MarkdownText(markdown = aiReply, onCodeCopied = onCopiedNotice)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            when (ttsState) {
                                TtsPlaybackState.SPEAKING -> {
                                    IconButton(onClick = { voiceManager.pauseSpeech() }) {
                                        Icon(Icons.Outlined.Pause, contentDescription = "Pause speech")
                                    }
                                }
                                TtsPlaybackState.PAUSED -> {
                                    IconButton(onClick = { voiceManager.resumeSpeech(speechRate) }) {
                                        Icon(Icons.Outlined.PlayArrow, contentDescription = "Resume speech")
                                    }
                                }
                                TtsPlaybackState.IDLE -> {
                                    IconButton(onClick = { voiceManager.speak(aiReply, voiceLocale, speechRate) }) {
                                        Icon(Icons.Outlined.PlayArrow, contentDescription = "Play speech")
                                    }
                                }
                            }
                            IconButton(
                                onClick = { voiceManager.stopSpeech() },
                                enabled = ttsState != TtsPlaybackState.IDLE
                            ) {
                                Icon(Icons.Outlined.Stop, contentDescription = "Stop speech")
                            }
                            IconButton(onClick = {
                                clipboard.setText(AnnotatedString(aiReply))
                                onCopiedNotice()
                            }) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = stringResource(R.string.cd_copy))
                            }
                            IconButton(onClick = {
                                SafetyUtils.shareText(context, "Bondhu AI Voice Answer", aiReply)
                            }) {
                                Icon(Icons.Outlined.Share, contentDescription = stringResource(R.string.cd_share))
                            }
                        }
                        AiDisclaimerBanner(
                            isBengali = isBengali,
                            showHighStakes = SafetyUtils.isHighStakesTopic(aiReply)
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}
