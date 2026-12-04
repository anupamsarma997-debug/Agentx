package com.example.ui.screens.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PostAdd
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.remote.auth.AuthState
import com.example.ui.viewmodel.AppViewModel
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    viewModel: AppViewModel,
    onNavigateToMetaConnection: () -> Unit = {},
    onNavigateToLogs: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val settings by viewModel.settings.collectAsState()
    val metaConnection by viewModel.metaConnection.collectAsState()
    val authState by viewModel.authState.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val isNotificationDeliveredToday by viewModel.isDailyNotificationDeliveredToday.collectAsState()
    val scrollState = rememberScrollState()

    var showTimeDialog by remember { mutableStateOf(false) }
    var showTargetDialog by remember { mutableStateOf(false) }
    var showTimezoneDialog by remember { mutableStateOf(false) }

    var apiKeyInput by remember(settings.customGeminiApiKey) { mutableStateOf(settings.customGeminiApiKey) }
    var isApiKeyVisible by remember { mutableStateOf(false) }
    var isTestingConnection by remember { mutableStateOf(false) }
    var connectionTestResult by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Settings & Guardrails",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Configure safe operating windows, authentication, AI keys, and quotas.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // GOOGLE GEMINI AI ENGINE CONFIGURATION Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_gemini_api_card"),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "GOOGLE GEMINI AI ENGINE",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (settings.customGeminiApiKey.isNotBlank()) Color(0xFFDCFCE7) else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = if (settings.customGeminiApiKey.isNotBlank()) "Custom Key" else "Built-in / Standalone",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (settings.customGeminiApiKey.isNotBlank()) Color(0xFF166534) else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "GitHub / Standalone APK Setup: If you installed this APK from GitHub and want to use your own Google Gemini AI quota, paste your Gemini API key below (get free key from aistudio.google.com).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = apiKeyInput,
                    onValueChange = { apiKeyInput = it },
                    label = { Text("Gemini API Key (AIzaSy...)") },
                    placeholder = { Text("Enter or paste your GEMINI_API_KEY") },
                    visualTransformation = if (isApiKeyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { isApiKeyVisible = !isApiKeyVisible }) {
                            Icon(
                                imageVector = if (isApiKeyVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (isApiKeyVisible) "Hide key" else "Show key"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_gemini_api_key"),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            viewModel.saveCustomApiKey(apiKeyInput.trim())
                            connectionTestResult = null
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_save_gemini_api_key"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Save Key")
                    }

                    OutlinedButton(
                        onClick = {
                            isTestingConnection = true
                            connectionTestResult = null
                            viewModel.testGeminiConnection(apiKeyInput.trim().ifBlank { null }) { success, message ->
                                isTestingConnection = false
                                connectionTestResult = Pair(success, message)
                            }
                        },
                        enabled = !isTestingConnection,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_test_gemini_api_key"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        if (isTestingConnection) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Testing...")
                        } else {
                            Text("Test AI")
                        }
                    }

                    if (settings.customGeminiApiKey.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                apiKeyInput = ""
                                viewModel.saveCustomApiKey("")
                                connectionTestResult = null
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Clear")
                        }
                    }
                }

                if (connectionTestResult != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    val (isSuccess, resultMsg) = connectionTestResult!!
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isSuccess) Color(0xFFDCFCE7) else Color(0xFFFEE2E2),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isSuccess) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = if (isSuccess) Color(0xFF166534) else Color(0xFF991B1B),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = resultMsg,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isSuccess) Color(0xFF166534) else Color(0xFF991B1B),
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        // GOOGLE ACCOUNT & AUTHENTICATION Section
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_auth_card"),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "GOOGLE & FIREBASE ACCOUNT",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (currentUser != null) Color(0xFFDCFCE7) else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = if (currentUser != null) "Signed In" else "Local / Guest",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (currentUser != null) Color(0xFF166534) else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (currentUser != null) {
                    val u = currentUser!!
                    Text(
                        text = u.displayName ?: "Authenticated User",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = u.email ?: u.uid,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { viewModel.signOutGoogle() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("btn_google_sign_out")
                    ) {
                        Text("Sign Out")
                    }
                } else {
                    Text(
                        text = "Sign in with Google to synchronize your publishing schedules and connect with Firebase services.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (authState is AuthState.ConfigurationRequired) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = Color(0xFFFFF1DC),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "CLOUD AGENTS LOCKED — FIREBASE SETUP NEEDED",
                                    color = Color(0xFF8A4B08),
                                    fontWeight = FontWeight.ExtraBold,
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Text(
                                    text = "This APK was built without google-services.json. Google login and the authenticated 10-agent cloud run will not work until the Firebase Android config is added to GitHub Actions as GOOGLE_SERVICES_JSON and a new APK is built.",
                                    color = Color(0xFF6B4A24),
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = "Android package: com.aistudio.socialagent.vrtxqa",
                                    color = Color(0xFF6B4A24),
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Text(
                                    text = "Build SHA-1: 4E:DC:9C:91:16:29:15:A1:80:8C:38:66:9A:68:65:C8:37:AB:B1:E2",
                                    color = Color(0xFF6B4A24),
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Text(
                                    text = "Build SHA-256: FA:AE:D0:68:FE:B0:5A:DE:5C:33:47:D2:89:DE:81:B5:5D:11:0D:F7:7F:67:6A:D3:38:AA:F5:FF:61:9E:6D:19",
                                    color = Color(0xFF6B4A24),
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Text(
                                    text = "Never paste Firebase config or API keys into public GitHub files or chat.",
                                    color = Color(0xFF6B4A24),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { viewModel.signInWithGoogle() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("btn_google_sign_in")
                    ) {
                        Icon(Icons.Default.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Sign In with Google")
                    }
                }
            }
        }

        // META SOCIAL ACCOUNTS Section
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_meta_accounts_card"),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "FACEBOOK PAGE CONNECTION",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (metaConnection.isFacebookConnected) {
                        "Connected: ${metaConnection.facebookPage?.pageName}"
                    } else {
                        "Connect your Facebook Page for automated scheduled publishing."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onNavigateToMetaConnection,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_manage_meta_accounts"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Public, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Facebook Page Settings")
                }
            }
        }

        // DIAGNOSTIC LOGS Section
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_logs_card"),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "DIAGNOSTIC LOGS & AUDIT",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Inspect on-device execution events, API errors, and network diagnostics. Secrets are automatically redacted.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onNavigateToLogs,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_open_diagnostic_logs"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.ChevronRight, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("View Application Logs")
                }
            }
        }

        // General Switches Section
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Free Mode Switch
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Free Mode",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Stops when free tier is exhausted. Never triggers billing.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = settings.freeMode,
                        onCheckedChange = { viewModel.setFreeMode(it) },
                        modifier = Modifier.testTag("settings_freemode_switch")
                    )
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                // Automation Enabled Switch
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.PowerSettingsNew,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Automation Enabled",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Allows agent activities during the scheduled window.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = settings.automationEnabled,
                        onCheckedChange = { viewModel.setAutomationEnabled(it) },
                        modifier = Modifier.testTag("settings_automation_switch")
                    )
                }
            }
        }

        // 🔔 DAILY PUSH NOTIFICATION (DAILY TOP 10 DIGEST) Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_daily_notification_card"),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Column {
                            Text(
                                text = "DAILY PUSH NOTIFICATION",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "দিনৰ শীৰ্ষ ১০ টা ডাঙৰ খবৰৰ দৈনিক নটিফিকেচন (Top 10 Big News)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = settings.dailyNewsNotificationEnabled,
                        onCheckedChange = {
                            viewModel.updateDailyNotificationSettings(
                                enabled = it,
                                hour = settings.dailyNotificationHour,
                                minute = settings.dailyNotificationMinute
                            )
                        },
                        modifier = Modifier.testTag("switch_daily_news_notification")
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Schedule time display
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "নটিফিকেচনৰ সময় (Daily Trigger Time)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "প্ৰতিদিনে পুৱা ${String.format("%02d:%02d", settings.dailyNotificationHour, settings.dailyNotificationMinute)} বজাত (09:00 AM Daily)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "09:00 AM",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Anti-Spam Rate-Limiting Protection Badge
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFF0FDF4),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = Color(0xFF16A34A),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "🛡️ Anti-Spam Guard Active (Strictly Once Per Day)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF15803D)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "পুনৰাবৃত্তিমূলক বা অত্যাধিক এলাৰ্ট ৰোধ কৰিবলৈ ২৪ ঘণ্টাত কেৱল ১ বাৰহে পুশ নটিফিকেচন প্ৰেৰণ কৰা হয়।",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF166534)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Delivery Status for Today
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "আজিৰ স্থিতি (Today's Delivery):",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isNotificationDeliveredToday) Color(0xFFDCFCE7) else Color(0xFFFEF3C7)
                    ) {
                        Text(
                            text = if (isNotificationDeliveredToday) "✅ Delivered Today (পালে)" else "⏳ Scheduled for 09:00 AM",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isNotificationDeliveredToday) Color(0xFF166534) else Color(0xFF92400E)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Test preview button
                Button(
                    onClick = { viewModel.triggerTestDailyNotification() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_test_daily_notification"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(imageVector = Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("🔔 নটিফিকেচন পৰীক্ষা কৰক (Test Safe Notification Preview)", fontWeight = FontWeight.Bold)
                }
            }
        }

        // SCOUT SETTINGS Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_scout_section_card"),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "SCOUT SETTINGS",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Filter regions and categories during opportunity discovery.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Assam Priority
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Assam Priority", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text("Prioritize state government exams, schemes, and startup programs", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = settings.assamPriority,
                        onCheckedChange = {
                            viewModel.updateScoutSettings(
                                assam = it,
                                northeast = settings.northeastPriority,
                                india = settings.indiaOpportunities,
                                international = settings.internationalOpportunities,
                                news = settings.newsCollection
                            )
                        },
                        modifier = Modifier.testTag("switch_scout_assam")
                    )
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                // Northeast Priority
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Northeast Priority", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text("Include regional development initiatives, grants, and youth programs", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = settings.northeastPriority,
                        onCheckedChange = {
                            viewModel.updateScoutSettings(
                                assam = settings.assamPriority,
                                northeast = it,
                                india = settings.indiaOpportunities,
                                international = settings.internationalOpportunities,
                                news = settings.newsCollection
                            )
                        },
                        modifier = Modifier.testTag("switch_scout_northeast")
                    )
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                // India Opportunities
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("India Opportunities", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text("Nationwide central government schemes, SIH, AICTE fellowships", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = settings.indiaOpportunities,
                        onCheckedChange = {
                            viewModel.updateScoutSettings(
                                assam = settings.assamPriority,
                                northeast = settings.northeastPriority,
                                india = it,
                                international = settings.internationalOpportunities,
                                news = settings.newsCollection
                            )
                        },
                        modifier = Modifier.testTag("switch_scout_india")
                    )
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                // International Opportunities
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("International Opportunities", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text("Global hackathons and international fellowships (Default: OFF)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = settings.internationalOpportunities,
                        onCheckedChange = {
                            viewModel.updateScoutSettings(
                                assam = settings.assamPriority,
                                northeast = settings.northeastPriority,
                                india = settings.indiaOpportunities,
                                international = it,
                                news = settings.newsCollection
                            )
                        },
                        modifier = Modifier.testTag("switch_scout_international")
                    )
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                // News Collection
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("News Collection", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text("Gather factual public announcements from verified entities", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = settings.newsCollection,
                        onCheckedChange = {
                            viewModel.updateScoutSettings(
                                assam = settings.assamPriority,
                                northeast = settings.northeastPriority,
                                india = settings.indiaOpportunities,
                                international = settings.internationalOpportunities,
                                news = it
                            )
                        },
                        modifier = Modifier.testTag("switch_scout_news")
                    )
                }
            }
        }

        // Timing & Targets Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Automation Window
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showTimeDialog = true }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AccessTime,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Automation Window",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${formatHour(settings.automationStartHour, settings.automationStartMinute)} – ${formatHour(settings.automationEndHour, settings.automationEndMinute)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = "Edit window",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                // Daily Targets
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showTargetDialog = true }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.PostAdd,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Daily Targets",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${settings.dailyPostTarget} Posts, ${settings.dailyReelTarget} Reels (Target: 10 items/day)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = "Edit targets",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                // Timezone
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showTimezoneDialog = true }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Language,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Operating Timezone",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = settings.timezone,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = "Edit timezone",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Reset Quota Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            shape = RoundedCornerShape(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Reset Daily Counters",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Reset today's recorded post (${settings.todayPostCount}) and reel (${settings.todayReelCount}) counters to 0.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = {
                        viewModel.resetTodayCounts()
                        viewModel.showMessage("Daily counters reset to 0.")
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Reset counts",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }

    // Time Window Dialog
    if (showTimeDialog) {
        var startHour by remember { mutableIntStateOf(settings.automationStartHour) }
        var endHour by remember { mutableIntStateOf(settings.automationEndHour) }

        AlertDialog(
            onDismissRequest = { showTimeDialog = false },
            title = { Text("Set Automation Window") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("Select the 1-hour window for daily autonomous processing:")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Start: ${formatHour(startHour, 0)}")
                        Row {
                            OutlinedButton(onClick = { if (startHour > 0) startHour-- }) { Text("-") }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(onClick = { if (startHour < 23) startHour++ }) { Text("+") }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("End: ${formatHour(endHour, 0)}")
                        Row {
                            OutlinedButton(onClick = { if (endHour > 0) endHour-- }) { Text("-") }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(onClick = { if (endHour < 24) endHour++ }) { Text("+") }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateAutomationWindow(startHour, 0, endHour, 0)
                        showTimeDialog = false
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimeDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Daily Targets Dialog
    if (showTargetDialog) {
        var postSlider by remember { mutableFloatStateOf(settings.dailyPostTarget.toFloat()) }
        var reelSlider by remember { mutableFloatStateOf(settings.dailyReelTarget.toFloat()) }

        AlertDialog(
            onDismissRequest = { showTargetDialog = false },
            title = { Text("Daily Content Targets") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Posts Target: ${postSlider.roundToInt()} per day")
                    Slider(
                        value = postSlider,
                        onValueChange = { postSlider = it },
                        valueRange = 1f..15f,
                        steps = 13
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Reels Target: ${reelSlider.roundToInt()} per day")
                    Slider(
                        value = reelSlider,
                        onValueChange = { reelSlider = it },
                        valueRange = 0f..5f,
                        steps = 4
                    )
                    Text(
                        text = "Total daily goal: ${postSlider.roundToInt() + reelSlider.roundToInt()} items. (Target default: 8 posts + 2 reels = 10 items).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateDailyTargets(postSlider.roundToInt(), reelSlider.roundToInt())
                        showTargetDialog = false
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTargetDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Timezone Dialog
    if (showTimezoneDialog) {
        val availableTimezones = listOf(
            "Asia/Kolkata",
            "UTC",
            "Asia/Dubai",
            "America/New_York",
            "Europe/London"
        )

        AlertDialog(
            onDismissRequest = { showTimezoneDialog = false },
            title = { Text("Select Operating Timezone") },
            text = {
                Column {
                    availableTimezones.forEach { tz ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.updateTimezone(tz)
                                    showTimezoneDialog = false
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tz,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (tz == settings.timezone) FontWeight.Bold else FontWeight.Normal,
                                color = if (tz == settings.timezone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showTimezoneDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}

private fun formatHour(hour: Int, minute: Int): String {
    val ampm = if (hour >= 12 && hour < 24) "PM" else "AM"
    val displayHour = when {
        hour == 0 || hour == 24 -> 12
        hour > 12 -> hour - 12
        else -> hour
    }
    return String.format("%02d:%02d %s", displayHour, minute, ampm)
}
