package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.model.ChatMessageUi
import com.example.model.LanguageMode
import com.example.model.MessageRole
import com.example.model.OrbState
import com.example.model.StarterPrompt
import com.example.ui.UltronViewModel
import com.example.ui.components.FirebaseNoticeBanner
import com.example.ui.components.GlassCard
import com.example.ui.components.UltronMarkdownText
import com.example.ui.components.UltronReactorOrb
import com.example.ui.components.liquidGlassSurface
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.LocalUltronPalette
import com.example.ui.theme.PlusJakartaSansFont
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.UltronCyan
import com.example.ui.theme.UltronEmerald
import com.example.ui.theme.UltronRed
import com.example.ui.theme.UltronRedBright
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val DefaultStarterPrompts = listOf(
    StarterPrompt(
        tag = "English · Explain a concept clearly",
        prompt = "Explain how neural networks learn in 4 concise bullet points.",
        tagColorType = "red",
    ),
    StarterPrompt(
        tag = "हिन्दी · हिंदी में सवाल पूछें",
        prompt = "भारत के अंतरिक्ष मिशन गगनयान के बारे में आसान हिंदी में बताओ।",
        tagColorType = "blue",
    ),
    StarterPrompt(
        tag = "Memory · Save a personal preference",
        prompt = "Remember that I prefer short, direct answers and speak both Hindi and English.",
        tagColorType = "red",
    ),
    StarterPrompt(
        tag = "Drafting · Draft an email cleanly",
        prompt = "Draft a polite follow-up email to a client asking for feedback on our project proposal.",
        tagColorType = "blue",
    ),
)

@Composable
fun UltronChatScreen(
    viewModel: UltronViewModel,
) {
    val palette = LocalUltronPalette.current
    val orbState by viewModel.orbState.collectAsStateWithLifecycle()
    val wakeWordEnabled by viewModel.wakeWordEnabled.collectAsStateWithLifecycle()
    val messages by viewModel.currentMessages.collectAsStateWithLifecycle()
    val liveTranscript by viewModel.voiceEngine.liveTranscript.collectAsStateWithLifecycle()
    val audioLevel by viewModel.voiceEngine.audioLevel.collectAsStateWithLifecycle()
    val pendingUri by viewModel.pendingAttachmentUri.collectAsStateWithLifecycle()
    val pendingName by viewModel.pendingAttachmentName.collectAsStateWithLifecycle()
    val languageMode by viewModel.languageMode.collectAsStateWithLifecycle()
    val voicePersona by viewModel.voicePersona.collectAsStateWithLifecycle()
    val isStreaming by viewModel.isStreamingReply.collectAsStateWithLifecycle()

    val isHi = languageMode == LanguageMode.HI
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.startVoiceInput()
        else viewModel.showToast("Microphone permission is required for voice input", isError = true)
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.setPendingAttachment(uri.toString(), uri.lastPathSegment ?: "Photo")
            viewModel.showToast("Photo attached")
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val localizedStatus = when (orbState) {
        OrbState.SLEEPING -> if (isHi) "स्लीपिंग" else "Sleeping"
        OrbState.WAKE_LISTENING -> if (isHi) "ULTRON सुन रहा है" else "Listening for ULTRON"
        OrbState.WAKE_DETECTED -> if (isHi) "जी, कहिए बॉस" else "Wake Detected"
        OrbState.COMMAND_LISTENING -> if (isHi) "कमांड सुन रहा हूँ" else "Listening to Command"
        OrbState.PROCESSING -> if (isHi) "सोच रहा हूँ..." else "Processing"
        OrbState.SPEAKING -> if (isHi) "बोल रहा हूँ" else "Speaking"
    }

    val localizedHint = when {
        liveTranscript.isNotBlank() && orbState == OrbState.COMMAND_LISTENING -> "\"$liveTranscript\""
        wakeWordEnabled && orbState == OrbState.WAKE_LISTENING ->
            if (isHi) "ULTRON सुन रहा है · \"ULTRON\" बोलें — जवाब मिलेगा \"जी, कहिए बॉस...\""
            else "Listening for ULTRON · Say \"ULTRON\" here or on Home screen — replies \"जी, कहिए बॉस...\""
        orbState == OrbState.SLEEPING ->
            if (isHi) "स्लीपिंग · बोलने के लिए कोर या माइक्रोफ़ोन दबाएं"
            else "Sleeping · Tap the core or microphone to speak"
        else -> orbState.hint
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Main Scrollable Orb + Hero + 4 Prompts / Active Messages
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (messages.isEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(6.dp))
                        UltronReactorOrb(
                            orbState = orbState,
                            audioLevel = audioLevel,
                            size = 266.dp,
                            onClick = {
                                viewModel.onOrbTapped(
                                    hasMicPermission = viewModel.deviceController.hasRecordAudioPermission(),
                                    requestMicPermission = { micPermLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                                )
                            },
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = localizedStatus,
                            color = when (orbState) {
                                OrbState.SLEEPING -> TextSecondary
                                OrbState.PROCESSING -> Color(0xFFFFDB58)
                                OrbState.WAKE_DETECTED -> UltronEmerald
                                else -> UltronCyan
                            },
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = localizedHint,
                            color = TextMuted,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(22.dp))

                        Text(
                            text = if (isHi) "आज मैं आपकी क्या\nमदद करूँ?" else "How can I help\nyou today?",
                            style = MaterialTheme.typography.displayMedium,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (isHi) "अंग्रेजी, हिंदी, या हिंग्लिश में टाइप या बोलकर कुछ भी पूछें।"
                            else "Ask anything in English, Hindi, or Hinglish — by typing or speaking aloud.",
                            color = palette.textSecondary,
                            fontSize = 15.sp,
                            lineHeight = 22.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 12.dp),
                        )
                        if (!viewModel.isLiveGeminiConnected) {
                            Spacer(modifier = Modifier.height(14.dp))
                            FirebaseNoticeBanner()
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                    }

                    // All 4 Starter Prompt Cards matching Video (00:15 - 00:18)!
                    items(DefaultStarterPrompts) { starter ->
                        val isBlue = starter.tagColorType == "blue"
                        val tagColor = if (isBlue) {
                            if (palette.isDark) Color(0xFF33F0FF) else Color(0xFF0077CC)
                        } else {
                            if (palette.isDark) Color(0xFFFF5C7C) else Color(0xFFD60036)
                        }
                        val cardFill = if (palette.isDark) {
                            if (isBlue) Color(0x4206244F) else Color(0x42400A1D)
                        } else {
                            if (isBlue) Color(0xB8E6F4FF) else Color(0xB8FFE8EE)
                        }
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 560.dp)
                                .testTag("starter_prompt_card"),
                            cornerRadius = 18,
                            fillColor = cardFill,
                            borderColor = if (isBlue) Color(0xB83CEEFF) else Color(0xB8FF3B61),
                            onClick = { viewModel.sendMessage(starter.prompt) },
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = starter.tag,
                                    color = tagColor,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = starter.prompt,
                                    color = palette.textPrimary,
                                    fontSize = 15.sp,
                                    lineHeight = 22.sp,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                } else {
                    if (!viewModel.isLiveGeminiConnected) {
                        item { FirebaseNoticeBanner() }
                    }
                    items(messages, key = { it.id }) { msg ->
                        ChatMessageBubble(
                            message = msg,
                            onSpeak = {
                                viewModel.voiceEngine.speak(msg.text, voicePersona, languageMode)
                            },
                            onCopied = {
                                viewModel.showToast(if (isHi) "कॉपी हो गया" else "Copied to clipboard")
                            },
                        )
                    }
                }
                item { Spacer(modifier = Modifier.height(10.dp)) }
            }

            // Pending attachment pill
            AnimatedVisibility(visible = pendingUri != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xE0131A2C))
                        .border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(14.dp))
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AsyncImage(
                        model = pendingUri,
                        contentDescription = "Attached photo preview",
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(8.dp)),
                        contentScale = ContentScale.Crop,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = pendingName ?: "Attached media",
                        color = TextPrimary,
                        fontSize = 13.sp,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { viewModel.setPendingAttachment(null, null) }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Remove attachment", tint = TextSecondary)
                    }
                }
            }

            // Crisp Bottom Liquid Glass Composer
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (palette.isDark) Color(0x66050914) else Color(0x99EEF4FF))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(30.dp))
                        .liquidGlassSurface(
                            cornerRadius = 30.dp,
                            fillColor = palette.composerFill,
                            borderColor = palette.cardBorder,
                            accentGlow = palette.accentBright,
                            strokeWidth = 1.2.dp,
                            showSpecularGlints = true,
                        )
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.testTag("chat_attach_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.cd_attach_file), tint = palette.textPrimary, modifier = Modifier.size(24.dp))
                    }

                    IconButton(
                        onClick = {
                            if (viewModel.deviceController.hasRecordAudioPermission()) {
                                viewModel.startVoiceInput()
                            } else {
                                micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        modifier = Modifier.testTag("chat_mic_button"),
                    ) {
                        Icon(Icons.Outlined.Mic, contentDescription = stringResource(R.string.cd_voice_input), tint = if (palette.isDark) UltronCyan else Color(0xFF0077CC), modifier = Modifier.size(23.dp))
                    }

                    Box(modifier = Modifier.weight(1f).padding(horizontal = 6.dp)) {
                        if (inputText.isEmpty()) {
                            Text(
                                text = if (isHi) "ULTRON से पूछें..." else "Ask ULTRON...",
                                color = palette.textMuted,
                                fontSize = 16.sp,
                            )
                        }
                        BasicTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            textStyle = TextStyle(color = palette.textPrimary, fontSize = 16.sp, fontFamily = PlusJakartaSansFont),
                            cursorBrush = SolidColor(palette.accentBright),
                            maxLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("chat_text_input"),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("chat_send_or_live_button")
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(UltronRed, UltronRedBright)))
                            .border(1.dp, Color(0x99FFFFFF), CircleShape)
                            .clickable {
                                if (inputText.isNotBlank() || pendingUri != null) {
                                    viewModel.sendMessage(inputText)
                                    inputText = ""
                                } else {
                                    viewModel.startLiveCall()
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (inputText.isNotBlank() || pendingUri != null) {
                                Icons.AutoMirrored.Rounded.Send
                            } else {
                                Icons.Outlined.GraphicEq
                            },
                            contentDescription = stringResource(R.string.cd_send_message),
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }

        // Siri-Style Floating Mini Orb + Status Pill ("Listening..." / "Thinking...") + ✕ Cancel (Matches video 00:39, 00:52!)
        AnimatedVisibility(
            visible = orbState == OrbState.COMMAND_LISTENING || isStreaming,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 78.dp),
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(32.dp))
                    .liquidGlassSurface(
                        cornerRadius = 32.dp,
                        fillColor = Color(0xB8080F20),
                        borderColor = UltronRedBright,
                        accentGlow = UltronRedBright,
                        strokeWidth = 1.2.dp,
                        showSpecularGlints = true,
                    )
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                UltronReactorOrb(
                    orbState = orbState,
                    audioLevel = audioLevel,
                    size = 44.dp,
                )
                Text(
                    text = if (isStreaming) {
                        if (isHi) "सोच रहा हूँ..." else "Thinking..."
                    } else {
                        if (liveTranscript.isNotBlank()) liveTranscript.take(28)
                        else if (isHi) "सुन रहा हूँ..." else "Listening..."
                    },
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                )
                IconButton(onClick = { viewModel.cancelActiveTaskOrListening() }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Cancel", tint = TextSecondary, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun ChatMessageBubble(
    message: ChatMessageUi,
    onSpeak: () -> Unit,
    onCopied: () -> Unit,
) {
    val isUser = message.role == MessageRole.USER
    val isAction = message.role == MessageRole.SYSTEM_ACTION
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val timeStr = remember(message.timestamp) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(message.timestamp))
    }

    val palette = LocalUltronPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        GlassCard(
            modifier = Modifier.widthIn(max = if (isUser) 300.dp else 356.dp),
            cornerRadius = if (isUser) 20 else 18,
            fillColor = if (palette.isDark) {
                when {
                    isUser -> Color(0x66062B66)
                    isAction -> Color(0x5C063322)
                    else -> Color(0x5C0B152C)
                }
            } else {
                when {
                    isUser -> Color(0xCCDBEFFF)
                    isAction -> Color(0xCCD8FCEB)
                    else -> Color(0xCCFFFFFF)
                }
            },
            borderColor = when {
                isUser -> Color(0xB83CEEFF)
                isAction -> Color(0xB800F08A)
                else -> palette.cardBorder
            },
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                if (message.attachmentUri != null) {
                    AsyncImage(
                        model = message.attachmentUri,
                        contentDescription = "Message attachment",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
                if (isAction) {
                    Text(
                        text = "AUTONOMOUS TASK",
                        color = UltronEmerald,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }
                UltronMarkdownText(markdown = message.text)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f).padding(end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(text = timeStr, color = palette.textMuted, fontSize = 10.sp)
                        if (message.isPlaceholderAi) {
                            Text(
                                text = "Sample Mode · Firebase needed",
                                color = Color(0xB8F5B72F),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                            )
                        }
                    }
                    if (!isUser) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(message.text))
                                    onCopied()
                                },
                            ) {
                                Icon(
                                    Icons.Outlined.ContentCopy,
                                    contentDescription = "Copy reply",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            IconButton(onClick = onSpeak) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = "Speak reply",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
