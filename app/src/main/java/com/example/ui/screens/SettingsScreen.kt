package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AppThemeMode
import com.example.model.LanguageMode
import com.example.model.VoicePersona
import com.example.service.UltronAccessibilityService
import com.example.ui.UltronViewModel
import com.example.ui.components.GlassCard
import com.example.ui.components.liquidGlassSurface
import com.example.ui.theme.GlassGlintCyan
import com.example.ui.theme.GlassGlintWhite
import com.example.ui.theme.LocalUltronPalette
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.UltronCyan
import com.example.ui.theme.UltronEmerald
import com.example.ui.theme.UltronRed
import com.example.ui.theme.UltronRedBright
import com.example.ui.theme.WarningAmber

@Composable
fun SettingsScreen(
    viewModel: UltronViewModel,
    onClose: () -> Unit,
    onStartLive: () -> Unit,
    onOpenLiveCamera: () -> Unit,
) {
    BackHandler(onBack = onClose)

    val context = LocalContext.current
    val palette = LocalUltronPalette.current
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val languageMode by viewModel.languageMode.collectAsStateWithLifecycle()
    val wakeWordEnabled by viewModel.wakeWordEnabled.collectAsStateWithLifecycle()
    val bgMicEnabled by viewModel.bgMicEnabled.collectAsStateWithLifecycle()
    val powerHomeEnabled by viewModel.powerHomeModeEnabled.collectAsStateWithLifecycle()
    val floatingOrbEnabled by viewModel.floatingOrbEnabled.collectAsStateWithLifecycle()
    val autoSpeak by viewModel.autoSpeak.collectAsStateWithLifecycle()
    val voicePersona by viewModel.voicePersona.collectAsStateWithLifecycle()
    val lockScreenAssistEnabled by viewModel.lockScreenAssistEnabled.collectAsStateWithLifecycle()
    val a11yConnected by UltronAccessibilityService.isConnected.collectAsStateWithLifecycle()

    val isHi = languageMode == LanguageMode.HI

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && !wakeWordEnabled) {
            viewModel.toggleWakeWord()
        } else if (!granted) {
            viewModel.showToast("Microphone permission is required for Wake Word", isError = true)
        }
    }

    val permissionsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val grantedCount = results.values.count { it }
        viewModel.showToast("Permissions granted: $grantedCount/${results.size}")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        // Liquid Glass Settings Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(palette.barBgTop, palette.barBgBottom.copy(alpha = if (palette.isDark) 0.4f else 0.72f))
                    )
                )
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("settings_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = palette.textPrimary,
                )
            }
            Text(
                text = if (isHi) "सेटिंग्स" else "Settings",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary,
                modifier = Modifier.weight(1f),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.14f),
                            palette.accentBright.copy(alpha = 0.65f),
                            GlassGlintWhite.copy(alpha = 0.72f),
                            Color.White.copy(alpha = 0.14f),
                        )
                    )
                )
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // THEME MODE (Dark / Light / Auto)
            item {
                SectionLabel(if (isHi) "थीम मोड" else "APPEARANCE THEME")
                Spacer(modifier = Modifier.height(8.dp))
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_theme_card"),
                    cornerRadius = 18,
                    fillColor = palette.cardFill,
                    borderColor = palette.cardBorder,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val themeItems = listOf(
                            Triple(AppThemeMode.DARK, Icons.Outlined.DarkMode, if (isHi) "डार्क" else "Dark"),
                            Triple(AppThemeMode.LIGHT, Icons.Outlined.LightMode, if (isHi) "लाइट" else "Light"),
                            Triple(AppThemeMode.AUTO, Icons.Outlined.BrightnessAuto, if (isHi) "ऑटो" else "Auto"),
                        )
                        themeItems.forEach { (mode, icon, label) ->
                            val selected = mode == themeMode
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_theme_${mode.name.lowercase()}")
                                    .clip(RoundedCornerShape(14.dp))
                                    .then(
                                        if (selected) {
                                            Modifier
                                                .background(
                                                    Brush.horizontalGradient(listOf(palette.pillStart, palette.pillEnd))
                                                )
                                                .border(1.dp, GlassGlintWhite.copy(alpha = 0.85f), RoundedCornerShape(14.dp))
                                        } else {
                                            Modifier
                                                .background(palette.chipFill)
                                                .border(0.8.dp, palette.cardBorder.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                                        }
                                    )
                                    .clickable { viewModel.setThemeMode(mode) }
                                    .padding(horizontal = 8.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    tint = if (selected) palette.onAccent else palette.textSecondary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = label,
                                    color = if (selected) palette.onAccent else palette.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            // LIVE VOICE & CAMERA ACTIONS
            item {
                SectionLabel(if (isHi) "लाइव मोड" else "LIVE MODE")
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_live_button")
                            .clip(RoundedCornerShape(20.dp))
                            .background(Brush.horizontalGradient(listOf(UltronRed, UltronRedBright)))
                            .border(1.dp, GlassGlintWhite.copy(alpha = 0.78f), RoundedCornerShape(20.dp))
                            .clickable(onClick = onStartLive)
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isHi) "ULTRON लाइव बात करें" else "Start ULTRON Live",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (isHi) "रियल-टाइम टू-वे वॉयस कॉल मोड" else "Real-time two-way voice conversation",
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 12.sp,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        QuickActionGlassTile(
                            icon = Icons.Outlined.Videocam,
                            label = if (isHi) "लाइव कैमरा" else "Live Camera",
                            tint = Color(0xFF33F0FF),
                            border = Color(0xB83CEEFF),
                            fill = Color(0x4D091E40),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_live_camera_button"),
                            onClick = onOpenLiveCamera,
                        )
                        QuickActionGlassTile(
                            icon = Icons.Rounded.Bolt,
                            label = "जी बॉस",
                            tint = Color(0xFFFFE633),
                            border = UltronCyan,
                            fill = Color(0x4D07314E),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_ji_boss_button"),
                            onClick = {
                                onClose()
                                viewModel.triggerJiBossGreeting()
                            },
                        )
                    }
                }
            }

            // WAKE WORD, BG MIC, POWER/HOME, OVERLAY
            item {
                SectionLabel(if (isHi) "वेक वर्ड और वॉयस कंट्रोल" else "WAKE WORD & VOICE CONTROLS")
                Spacer(modifier = Modifier.height(8.dp))
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 20,
                    fillColor = palette.cardFill,
                    borderColor = palette.cardBorder,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SettingsToggleRow(
                            icon = Icons.Outlined.Sensors,
                            iconTint = if (wakeWordEnabled) UltronRedBright else UltronCyan,
                            title = if (isHi) "वेक वर्ड (\"ULTRON\")" else "Wake Word (\"ULTRON\")",
                            subtitle = if (isHi) "ULTRON बोलते ही \"जी बॉस\" सुनकर जाग जाएगा" else "Listen for \"ULTRON\" and reply \"जी बॉस\"",
                            checked = wakeWordEnabled,
                            tag = "settings_wake_word_switch",
                            onCheckedChange = {
                                if (!viewModel.deviceController.hasRecordAudioPermission() && !wakeWordEnabled) {
                                    micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                } else {
                                    viewModel.toggleWakeWord()
                                }
                            },
                        )
                        SettingsDivider()
                        SettingsToggleRow(
                            icon = Icons.Outlined.Mic,
                            iconTint = if (bgMicEnabled) UltronEmerald else TextSecondary,
                            title = if (isHi) "बैकग्राउंड माइक (BG Mic)" else "BG Mic Mode",
                            subtitle = if (isHi) "ऐप बंद या लॉक स्क्रीन पर भी सुनने की कोशिश करें" else "Keep listening in background & lock screen",
                            checked = bgMicEnabled,
                            tag = "settings_bg_mic_switch",
                            onCheckedChange = { viewModel.toggleBgMic() },
                        )
                        SettingsDivider()
                        SettingsToggleRow(
                            icon = Icons.Outlined.PowerSettingsNew,
                            iconTint = if (powerHomeEnabled) UltronCyan else TextSecondary,
                            title = if (isHi) "Power / Home बटन मोड" else "Power / Home Button",
                            subtitle = if (isHi) "होम/पावर ट्रिगर से तुरंत ULTRON चालू करें" else "Quick wake trigger from Power/Home screen",
                            checked = powerHomeEnabled,
                            tag = "settings_power_home_switch",
                            onCheckedChange = { viewModel.togglePowerHomeMode() },
                        )
                        SettingsDivider()
                        SettingsToggleRow(
                            icon = Icons.Outlined.RadioButtonChecked,
                            iconTint = UltronRedBright,
                            title = if (isHi) "फ्लोटिंग Siri ऑर्ब" else "Siri Orb Overlay",
                            subtitle = if (isHi) "दूसरे ऐप्स के ऊपर चमकता ऑर्ब दिखाएँ" else "Float the ULTRON orb over other apps",
                            checked = floatingOrbEnabled,
                            tag = "settings_floating_orb_switch",
                            onCheckedChange = { viewModel.toggleFloatingOrb(context) },
                        )
                        SettingsDivider()
                        SettingsToggleRow(
                            icon = Icons.Outlined.SmartToy,
                            iconTint = if (autoSpeak) palette.accentBright else TextSecondary,
                            title = if (isHi) "ऑटो-स्पीक जवाब" else "Auto-Speak Replies",
                            subtitle = if (isHi) "हर जवाब अपने-आप बोलकर सुनाएँ" else "Read ULTRON responses aloud automatically",
                            checked = autoSpeak,
                            tag = "settings_autospeak_switch",
                            onCheckedChange = { viewModel.toggleAutoSpeak() },
                        )
                    }
                }
            }

            // LOCK SCREEN ACCESS (Safe Android Keyguard Flow — never stores device PIN/pattern)
            item {
                SectionLabel(if (isHi) "लॉक स्क्रीन एक्सेस" else "LOCK SCREEN ACCESS")
                Spacer(modifier = Modifier.height(8.dp))
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_lock_screen_card"),
                    cornerRadius = 20,
                    fillColor = palette.cardFill,
                    borderColor = palette.cardBorder,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SettingsToggleRow(
                            icon = Icons.Outlined.LockOpen,
                            iconTint = if (lockScreenAssistEnabled) UltronCyan else TextSecondary,
                            title = if (isHi) "लॉक स्क्रीन स्मार्ट कमांड" else "Lock Screen Smart Commands",
                            subtitle = if (isHi) {
                                "लॉक स्क्रीन पर बोला गया काम फ़िंगरप्रिंट/फ़ेस/PIN से अनलॉक होते ही अपने-आप पूरा करें"
                            } else {
                                "Queue commands spoken on lock screen and run them right after you unlock"
                            },
                            checked = lockScreenAssistEnabled,
                            tag = "settings_lock_screen_switch",
                            onCheckedChange = { viewModel.toggleLockScreenAssist() },
                        )
                        Text(
                            text = if (isHi) {
                                "सुरक्षा नियम: Android किसी भी ऐप को फ़ोन का पासवर्ड या पैटर्न सेव करके खुद डालने की अनुमति नहीं देता। इसलिए ULTRON सुरक्षित तरीके से Android का ऑफ़िशियल अनलॉक प्रॉम्प्ट खोलता है।"
                            } else {
                                "For your security, Android does not allow apps to save or auto-enter your lock-screen PIN, password, or pattern. ULTRON safely opens the official system unlock prompt instead."
                            },
                            color = palette.textMuted,
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .liquidGlassSurface(
                                    cornerRadius = 14.dp,
                                    fillColor = palette.chipFill,
                                    borderColor = UltronCyan.copy(alpha = 0.8f),
                                    accentGlow = UltronCyan,
                                    strokeWidth = 1.dp,
                                    showSpecularGlints = false,
                                )
                                .testTag("settings_security_unlock_button")
                                .clickable { viewModel.deviceController.openSystemPanel("security") }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Security,
                                contentDescription = null,
                                tint = UltronCyan,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = if (isHi) {
                                    "Android Security & Extend Unlock खोलें"
                                } else {
                                    "Open Security & Extend Unlock"
                                },
                                color = palette.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            // AI VOICE PERSONA
            item {
                SectionLabel(if (isHi) "आवाज़ स्टाइल" else "AI VOICE PERSONA")
                Spacer(modifier = Modifier.height(8.dp))
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18,
                    fillColor = palette.cardFill,
                    borderColor = palette.cardBorder,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            VoicePersona.entries.take(3).forEach { p ->
                                FilterChip(
                                    selected = p == voicePersona,
                                    onClick = { viewModel.setVoicePersona(p) },
                                    label = { Text(p.displayName, fontSize = 11.sp) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            VoicePersona.entries.drop(3).forEach { p ->
                                FilterChip(
                                    selected = p == voicePersona,
                                    onClick = { viewModel.setVoicePersona(p) },
                                    label = { Text(p.displayName, fontSize = 11.sp) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }

            // HANDS-FREE SETUP (permissions + system panels)
            item {
                SectionLabel(if (isHi) "हैंड्स-फ्री सेटअप" else "HANDS-FREE SETUP")
                Spacer(modifier = Modifier.height(8.dp))
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_hands_free_card"),
                    cornerRadius = 20,
                    fillColor = palette.cardFill,
                    borderColor = palette.cardBorder,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Automation Permissions",
                                color = TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = if (a11yConnected) "Auto ON" else "Setup",
                                color = if (a11yConnected) UltronEmerald else WarningAmber,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .liquidGlassSurface(
                                    cornerRadius = 14.dp,
                                    fillColor = palette.accent.copy(alpha = 0.28f),
                                    borderColor = palette.accentBright,
                                    accentGlow = palette.accentBright,
                                    strokeWidth = 1.dp,
                                    showSpecularGlints = false,
                                )
                                .testTag("settings_request_permissions_button")
                                .clickable {
                                    val perms = buildList {
                                        add(Manifest.permission.RECORD_AUDIO)
                                        add(Manifest.permission.READ_CONTACTS)
                                        add(Manifest.permission.CALL_PHONE)
                                        add(Manifest.permission.READ_PHONE_STATE)
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                            add(Manifest.permission.ANSWER_PHONE_CALLS)
                                        }
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            add(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    }.toTypedArray()
                                    permissionsLauncher.launch(perms)
                                }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Outlined.Security, contentDescription = null, tint = palette.accentBright, modifier = Modifier.size(18.dp))
                            Text(
                                "Allow Mic, Contacts & Calls",
                                color = TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SystemShortcutChip(
                                icon = Icons.Outlined.Layers,
                                label = "Overlay",
                                active = viewModel.deviceController.canDrawOverlays(),
                                modifier = Modifier.weight(1f),
                                onClick = { viewModel.deviceController.openSystemPanel("overlay") },
                            )
                            SystemShortcutChip(
                                icon = Icons.Outlined.AccessibilityNew,
                                label = "Accessibility",
                                active = a11yConnected,
                                modifier = Modifier.weight(1f),
                                onClick = { viewModel.deviceController.openSystemPanel("accessibility") },
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SystemShortcutChip(
                                icon = Icons.Outlined.SmartToy,
                                label = "Assistant",
                                active = false,
                                modifier = Modifier.weight(1f),
                                onClick = { viewModel.deviceController.openSystemPanel("assistant") },
                            )
                            SystemShortcutChip(
                                icon = Icons.Outlined.BatteryChargingFull,
                                label = "Battery",
                                active = viewModel.deviceController.isBatteryUnrestricted(),
                                modifier = Modifier.weight(1f),
                                onClick = { viewModel.deviceController.openSystemPanel("battery") },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    val palette = LocalUltronPalette.current
    Text(
        text = text,
        color = if (palette.isDark) GlassGlintCyan else palette.accent,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.2.sp,
    )
}

@Composable
private fun SettingsDivider() {
    val palette = LocalUltronPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(0.75.dp)
            .background(if (palette.isDark) Color(0x28FFFFFF) else Color(0x220A1224))
    )
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    val palette = LocalUltronPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = palette.textMuted, fontSize = 11.sp, lineHeight = 14.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag),
        )
    }
}

@Composable
private fun QuickActionGlassTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    border: Color,
    fill: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val palette = LocalUltronPalette.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .liquidGlassSurface(
                cornerRadius = 16.dp,
                fillColor = if (palette.isDark) fill else palette.cardFill,
                borderColor = border,
                accentGlow = tint,
                strokeWidth = 1.1.dp,
                showSpecularGlints = false,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
        Text(label, color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun SystemShortcutChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val palette = LocalUltronPalette.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) Color(0x3800F08A) else palette.chipFill)
            .border(
                0.9.dp,
                if (active) UltronEmerald else palette.cardBorder.copy(alpha = 0.7f),
                RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) UltronEmerald else palette.textSecondary,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = label,
            color = if (active) UltronEmerald else palette.textPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}
