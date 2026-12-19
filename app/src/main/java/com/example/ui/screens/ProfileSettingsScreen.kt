package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.R
import com.example.core.UserPreferences
import com.example.ui.theme.ThemeMode
import com.google.firebase.auth.FirebaseUser

@Composable
fun ProfileSettingsScreen(
    currentUser: FirebaseUser?,
    preferences: UserPreferences,
    accountDeleteBusy: Boolean,
    needsReauthForDelete: Boolean,
    onLanguageChange: (String) -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onVoiceLanguageChange: (String) -> Unit,
    onSpeechRateChange: (Float) -> Unit,
    onClearHistory: () -> Unit,
    onReportIssue: (String) -> Unit,
    onGoogleSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    onReauthAndDelete: () -> Unit,
    onInfoToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isBengali = preferences.language == "bn"
    val privacyUrl = stringResource(R.string.privacy_policy_url)
    val termsUrl = stringResource(R.string.terms_of_service_url)
    val deletionUrl = stringResource(R.string.account_deletion_url)
    val supportEmail = stringResource(R.string.support_email)

    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var reportText by remember { mutableStateOf("") }

    fun openUrlOrNotice(url: String, label: String) {
        if (url.startsWith("https://")) {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }.onFailure {
                onInfoToast("No browser found to open $label.")
            }
        } else {
            onInfoToast("$label URL must be configured in res/values/strings.xml before Play Store release.")
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("profile_settings_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = if (isBengali) "প্রোফাইল ও সেটিংস" else "Profile & Settings",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
            )
        }

        // Account Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (currentUser?.photoUrl != null) {
                        AsyncImage(
                            model = currentUser.photoUrl,
                            contentDescription = stringResource(R.string.cd_profile_avatar),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(60.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(60.dp)
                                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Outlined.Person,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = currentUser?.displayName ?: if (isBengali) "গেস্ট ব্যবহারকারী" else "Guest User",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = currentUser?.email ?: if (isBengali) "ক্লাউড সিঙ্কের জন্য Google দিয়ে সাইন ইন করুন" else "Sign in with Google for cloud sync",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (currentUser == null) {
            item {
                Button(
                    onClick = onGoogleSignIn,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("profile_google_sign_in_button")
                ) {
                    Text(if (isBengali) "Google দিয়ে সাইন ইন করুন" else "Sign in with Google")
                }
            }
        }

        // Language Selection
        item {
            SettingsSectionCard(
                icon = Icons.Outlined.Language,
                title = if (isBengali) "ভাষা (Language)" else "Language"
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = preferences.language == "bn",
                        onClick = { onLanguageChange("bn") },
                        label = { Text("বাংলা (Default)") },
                        modifier = Modifier.testTag("lang_bn_chip")
                    )
                    FilterChip(
                        selected = preferences.language == "en",
                        onClick = { onLanguageChange("en") },
                        label = { Text("English") },
                        modifier = Modifier.testTag("lang_en_chip")
                    )
                }
            }
        }

        // Theme Selection
        item {
            SettingsSectionCard(
                icon = Icons.Outlined.DarkMode,
                title = if (isBengali) "থিম নির্বাচন করুন" else "Appearance Theme"
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = preferences.themeMode == ThemeMode.DARK,
                        onClick = { onThemeChange(ThemeMode.DARK) },
                        label = { Text(if (isBengali) "ডার্ক" else "Dark") },
                        modifier = Modifier.testTag("theme_dark_chip")
                    )
                    FilterChip(
                        selected = preferences.themeMode == ThemeMode.LIGHT,
                        onClick = { onThemeChange(ThemeMode.LIGHT) },
                        label = { Text(if (isBengali) "লাইট" else "Light") },
                        modifier = Modifier.testTag("theme_light_chip")
                    )
                    FilterChip(
                        selected = preferences.themeMode == ThemeMode.SYSTEM,
                        onClick = { onThemeChange(ThemeMode.SYSTEM) },
                        label = { Text(if (isBengali) "সিস্টেম" else "System") },
                        modifier = Modifier.testTag("theme_system_chip")
                    )
                }
            }
        }

        // Voice Settings
        item {
            SettingsSectionCard(
                icon = Icons.Outlined.RecordVoiceOver,
                title = if (isBengali) "ভয়েস সেটিংস" else "Voice Settings"
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = preferences.voiceLanguage == "bn-BD",
                        onClick = { onVoiceLanguageChange("bn-BD") },
                        label = { Text("bn-BD (বাংলা)") }
                    )
                    FilterChip(
                        selected = preferences.voiceLanguage == "en-US",
                        onClick = { onVoiceLanguageChange("en-US") },
                        label = { Text("en-US") }
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = (if (isBengali) "পড়ার গতি: " else "Speech rate: ") + String.format("%.1fx", preferences.speechRate),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = preferences.speechRate,
                    onValueChange = onSpeechRateChange,
                    valueRange = 0.6f..1.6f
                )
            }
        }

        // Data & Legal Links
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    SettingsActionRow(Icons.Outlined.DeleteSweep, if (isBengali) "চ্যাট হিস্ট্রি মুছুন" else "Clear Chat History") {
                        showClearHistoryDialog = true
                    }
                    SettingsActionRow(Icons.Outlined.Policy, if (isBengali) "গোপনীয়তা নীতি (Privacy Policy)" else "Privacy Policy") {
                        if (privacyUrl.startsWith("https://")) openUrlOrNotice(privacyUrl, "Privacy Policy")
                        else showPrivacyDialog = true
                    }
                    SettingsActionRow(Icons.Outlined.Description, if (isBengali) "ব্যবহারের শর্তাবলী (Terms)" else "Terms of Service") {
                        openUrlOrNotice(termsUrl, "Terms of Service")
                    }
                    SettingsActionRow(Icons.Outlined.Flag, if (isBengali) "AI উত্তর রিপোর্ট করুন" else "Report AI Response") {
                        showReportDialog = true
                    }
                    SettingsActionRow(Icons.Outlined.HelpOutline, if (isBengali) "সহায়তা ও সাপোর্ট" else "Help and Support") {
                        if (supportEmail.isNotBlank()) {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$supportEmail")))
                            }.onFailure { onInfoToast("Support email: $supportEmail") }
                        } else {
                            onInfoToast("Configure support_email in res/values/strings.xml before release.")
                        }
                    }
                    SettingsActionRow(Icons.Outlined.Info, if (isBengali) "Bondhu AI সম্পর্কে" else "About Bondhu AI") {
                        showAboutDialog = true
                    }
                }
            }
        }

        // Account Controls
        if (currentUser != null) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isBengali) "সাইন আউট" else "Sign Out")
                    }

                    Button(
                        onClick = { showDeleteAccountDialog = true },
                        enabled = !accountDeleteBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("delete_account_button")
                    ) {
                        if (accountDeleteBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                        } else {
                            Icon(Icons.Outlined.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(if (isBengali) "অ্যাকাউন্ট মুছে ফেলুন" else "Delete Account")
                    }
                    if (needsReauthForDelete) {
                        OutlinedButton(
                            onClick = onReauthAndDelete,
                            enabled = !accountDeleteBusy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (isBengali) "পুনরায় যাচাই করে মুছে ফেলুন" else "Re-authenticate & Delete Account")
                        }
                    }
                    if (deletionUrl.isBlank()) {
                        Text(
                            text = if (isBengali) {
                                "Play Store রিলিজের জন্য বাহ্যিক account_deletion_url কনফিগার করুন (res/values/strings.xml)।"
                            } else {
                                "Note: Configure external HTTPS account_deletion_url in res/values/strings.xml for Google Play compliance."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        TextButton(onClick = { openUrlOrNotice(deletionUrl, "Account Deletion Web Page") }) {
                            Text(if (isBengali) "ওয়েবে অ্যাকাউন্ট মুছুন" else "External Account Deletion Page")
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Bondhu AI v${BuildConfig.VERSION_NAME} • Independent AI companion powered by Firebase AI Logic",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
            )
        }
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            title = { Text(if (isBengali) "চ্যাট হিস্ট্রি মুছবেন?" else "Clear all chat history?") },
            text = { Text(if (isBengali) "সব সংরক্ষিত কথোপকথন মুছে যাবে।" else "This deletes all saved conversations for your active account/guest profile.") },
            confirmButton = {
                Button(onClick = { showClearHistoryDialog = false; onClearHistory() }) {
                    Text(if (isBengali) "মুছে ফেলুন" else "Clear")
                }
            },
            dismissButton = { TextButton(onClick = { showClearHistoryDialog = false }) { Text(if (isBengali) "বাতিল" else "Cancel") } }
        )
    }

    if (showDeleteAccountDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAccountDialog = false },
            title = { Text(if (isBengali) "স্থায়ীভাবে অ্যাকাউন্ট মুছবেন?" else "Permanently delete account?") },
            text = {
                Text(
                    if (isBengali) "আপনার প্রোফাইল, Cloud Firestore চ্যাট হিস্ট্রি এবং Firebase Auth অ্যাকাউন্ট মুছে ফেলা হবে। নিরাপত্তার জন্য পুনরায় Google লগইন চাইতে পারে।"
                    else "This permanently deletes your profile, all Cloud Firestore conversations, safety reports, and Firebase Authentication account. Recent login verification may be required."
                )
            },
            confirmButton = {
                Button(
                    onClick = { showDeleteAccountDialog = false; onDeleteAccount() },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(if (isBengali) "হ্যাঁ, মুছে ফেলুন" else "Yes, Delete Permanently")
                }
            },
            dismissButton = { TextButton(onClick = { showDeleteAccountDialog = false }) { Text(if (isBengali) "বাতিল" else "Cancel") } }
        )
    }

    if (showReportDialog) {
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = { Text(if (isBengali) "AI উত্তর রিপোর্ট করুন" else "Report AI Response") },
            text = {
                OutlinedTextField(
                    value = reportText,
                    onValueChange = { reportText = it },
                    placeholder = { Text(if (isBengali) "সমস্যার বিবরণ লিখুন..." else "Describe the issue...") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val txt = reportText.trim()
                        if (txt.isNotEmpty()) {
                            onReportIssue(txt)
                            reportText = ""
                        }
                        showReportDialog = false
                    }
                ) { Text(if (isBengali) "পাঠান" else "Submit") }
            },
            dismissButton = { TextButton(onClick = { showReportDialog = false }) { Text(if (isBengali) "বাতিল" else "Cancel") } }
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text(if (isBengali) "গোপনীয়তা তথ্য" else "Privacy Summary") },
            text = {
                Text(
                    if (isBengali) {
                        "• সাইন-ইন ব্যবহারকারীদের প্রোফাইল ও চ্যাট হিস্ট্রি Cloud Firestore-এ আপনার UID দিয়ে আলাদাভাবে সংরক্ষিত হয়।\n• গেস্ট চ্যাট শুধুমাত্র আপনার ফোনেই সংরক্ষিত থাকে।\n• ছবি ও PDF স্থায়ীভাবে সংরক্ষিত হয় না।\n• কন্টাক্ট, লোকেশন বা অপ্রয়োজনীয় অনুমতি নেওয়া হয় না।\n• Play Store রিলিজের আগে strings.xml-এ আপনার HTTPS privacy_policy_url যুক্ত করুন।"
                    } else {
                        "• Signed-in users' profiles & chat history are stored in Cloud Firestore isolated by your UID.\n• Guest chats remain strictly on this device.\n• Uploaded images & PDFs are never permanently stored.\n• No contacts, location, or broad storage permissions are collected.\n• Add your live HTTPS privacy_policy_url in strings.xml before Play Store launch."
                    }
                )
            },
            confirmButton = { TextButton(onClick = { showPrivacyDialog = false }) { Text("OK") } }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text("Bondhu AI") },
            text = {
                Text(
                    "Bondhu AI (v${BuildConfig.VERSION_NAME})\nYour Smart Personal AI Companion.\n\n" +
                        "Designed for Bengali and English users. Powered by Firebase AI Logic, Cloud Firestore, Firebase App Check, and Android Speech/TTS APIs. " +
                        "Bondhu AI is an independent application and is not an official Google product."
                )
            },
            confirmButton = { TextButton(onClick = { showAboutDialog = false }) { Text("OK") } }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
            }
            content()
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    onClick: () -> Unit
) {
    Surface(onClick = onClick, color = androidx.compose.ui.graphics.Color.Transparent, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        }
    }
}
