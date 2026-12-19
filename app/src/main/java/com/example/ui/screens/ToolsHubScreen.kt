package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.VividViolet

private data class ToolHubItem(
    val id: String,
    val titleBn: String,
    val titleEn: String,
    val descBn: String,
    val descEn: String,
    val icon: ImageVector,
    val accent: Color
)

@Composable
fun ToolsHubScreen(
    isBengali: Boolean,
    onOpenChat: () -> Unit,
    onOpenVoice: () -> Unit,
    onOpenImage: () -> Unit,
    onOpenPdf: () -> Unit,
    onOpenWriting: () -> Unit,
    onOpenLearn: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tools = listOf(
        ToolHubItem("chat", "AI চ্যাট", "AI Chat", "বাংলা ও ইংরেজিতে রিয়েল-টাইম বহু-পর্বের কথোপকথন।", "Multi-turn real-time streaming chat in Bengali & English.", Icons.Outlined.ChatBubbleOutline, ElectricCyan),
        ToolHubItem("voice", "ভয়েস অ্যাসিস্ট্যান্ট", "Voice Assistant", "bn-BD ও en-US স্পিচ ইনপুট এবং টেক্সট-টু-স্পিচ।", "Real speech recognition and natural TTS playback.", Icons.Outlined.Mic, Color(0xFF34D399)),
        ToolHubItem("image", "ছবি দিয়ে প্রশ্ন", "Ask with Image", "Photo Picker থেকে ছবি বিশ্লেষণ ও অনুবাদ করুন।", "Multimodal photo understanding using Android Photo Picker.", Icons.Outlined.Image, VividViolet),
        ToolHubItem("pdf", "PDF অ্যাসিস্ট্যান্ট", "PDF Assistant", "সারসংক্ষেপ, মূল পয়েন্ট, প্রশ্নোত্তর ও স্টাডি নোট।", "Local PDF extraction, summaries, Q&A and study notes.", Icons.Outlined.PictureAsPdf, RoyalBlue),
        ToolHubItem("writing", "AI রাইটিং স্টুডিও", "AI Writing Studio", "ইমেইল, সিভি, আবেদনপত্র, ফেসবুক পোস্ট, ব্লগ ও অনুবাদ।", "11 dedicated writing tools with editable copy/share results.", Icons.Outlined.EditNote, Color(0xFFF59E0B)),
        ToolHubItem("learn", "নতুন কিছু শিখুন", "Learn Something", "যে কোনো কঠিন বিষয় সহজ ভাষায় ধাপে ধাপে বুঝুন।", "Step-by-step tutoring in science, coding, languages & exams.", Icons.Outlined.School, Color(0xFFF472B6))
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("tools_hub_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = if (isBengali) "সব AI টুলস" else "AI Tools",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = if (isBengali) "আপনার কাজের জন্য সেরা টুলটি বেছে নিন" else "Pick the right Bondhu AI workflow for your task",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        items(tools, key = { it.id }) { tool ->
            Surface(
                onClick = {
                    when (tool.id) {
                        "chat" -> onOpenChat()
                        "voice" -> onOpenVoice()
                        "image" -> onOpenImage()
                        "pdf" -> onOpenPdf()
                        "writing" -> onOpenWriting()
                        "learn" -> onOpenLearn()
                    }
                },
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tools_item_${tool.id}")
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .background(tool.accent.copy(alpha = 0.16f), RoundedCornerShape(15.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(tool.icon, contentDescription = null, tint = tool.accent, modifier = Modifier.size(26.dp))
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = if (isBengali) tool.titleBn else tool.titleEn,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = if (isBengali) tool.descBn else tool.descEn,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
