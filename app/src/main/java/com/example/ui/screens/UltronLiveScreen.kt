package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.VideocamOff
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.MessageRole
import com.example.model.OrbState
import com.example.ui.UltronViewModel
import com.example.ui.components.FirebaseNoticeBanner
import com.example.ui.components.UltronReactorOrb
import com.example.ui.components.liquidGlassSurface
import com.example.ui.theme.GlassGlintCyan
import com.example.ui.theme.GlassGlintWhite
import com.example.ui.theme.PhotoAccent
import com.example.ui.theme.PhotoAccentBright
import com.example.ui.theme.UltronCyan
import com.example.ui.theme.UltronEmerald
import com.example.ui.theme.UltronRed
import com.example.ui.theme.UltronRedBright
import com.example.ui.theme.VideoAccentBright
import kotlinx.coroutines.delay

/**
 * Full-screen Liquid Glass ULTRON LIVE voice & live-vision experience.
 * - Automatically starts hands-free listening when opened (and requests Mic permission).
 * - Binds CameraX once per camera toggle/flip inside LaunchedEffect (never rebinds on timer ticks).
 * - Forwards live PreviewView bitmap frames to Gemini Vision when asking questions with Camera ON.
 */
@Composable
fun UltronLiveScreen(
    viewModel: UltronViewModel,
    initialCameraOn: Boolean = false,
    onClose: () -> Unit,
) {
    BackHandler { onClose() }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val orbState by viewModel.orbState.collectAsStateWithLifecycle()
    val audioLevel by viewModel.voiceEngine.audioLevel.collectAsStateWithLifecycle()
    val liveTranscript by viewModel.voiceEngine.liveTranscript.collectAsStateWithLifecycle()
    val micError by viewModel.voiceEngine.micError.collectAsStateWithLifecycle()
    val speechAvailable by viewModel.voiceEngine.speechAvailable.collectAsStateWithLifecycle()
    val isLiveMicMuted by viewModel.isLiveMicMuted.collectAsStateWithLifecycle()
    val isStreaming by viewModel.isStreamingReply.collectAsStateWithLifecycle()
    val messages by viewModel.currentMessages.collectAsStateWithLifecycle()

    var cameraEnabled by remember { mutableStateOf(initialCameraOn) }
    var useFrontCamera by remember { mutableStateOf(false) }
    var showCaptions by remember { mutableStateOf(false) }
    var showTextAsk by remember { mutableStateOf(false) }
    var typedPrompt by remember { mutableStateOf("") }
    var elapsedSec by remember { mutableIntStateOf(0) }
    var hasCameraPerm by remember { mutableStateOf(viewModel.deviceController.hasCameraPermission()) }
    var hasMicPerm by remember { mutableStateOf(viewModel.deviceController.hasRecordAudioPermission()) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }
    var cameraProviderRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }

    val isEmulator = remember { isRunningOnEmulator() }

    val camPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPerm = granted
        if (granted) {
            cameraEnabled = true
            cameraError = null
        } else {
            viewModel.showToast("Camera permission required for Live Vision", isError = true)
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPerm = granted
        if (granted) {
            viewModel.ensureLiveListeningStarted()
        } else {
            viewModel.showToast("Microphone permission required for Live Voice", isError = true)
        }
    }

    // Live session timer (MM:SS)
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000L)
            elapsedSec += 1
        }
    }

    // Auto-start listening & request permissions on open
    LaunchedEffect(Unit) {
        if (initialCameraOn && !hasCameraPerm) {
            camPermLauncher.launch(Manifest.permission.CAMERA)
        }
        if (!hasMicPerm) {
            micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else if (!initialCameraOn) {
            // Delay slightly so greeting TTS (if started by startLiveCall) finishes or triggers cleanly first
            delay(350L)
            if (!viewModel.voiceEngine.isSpeaking.value) {
                viewModel.ensureLiveListeningStarted()
            }
        } else {
            viewModel.ensureLiveListeningStarted()
        }
    }

    // Register Live Vision frame provider for Gemini multimodal questions while camera is ON
    DisposableEffect(cameraEnabled, hasCameraPerm, previewViewRef) {
        if (cameraEnabled && hasCameraPerm) {
            viewModel.setLiveVisionFrameProvider {
                runCatching { previewViewRef?.bitmap }.getOrNull()
            }
        } else {
            viewModel.setLiveVisionFrameProvider(null)
        }
        onDispose {
            viewModel.setLiveVisionFrameProvider(null)
        }
    }

    // Bind CameraX ONCE per camera state change (fixes 1-second flicker/rebind bug on elapsedSec tick!)
    LaunchedEffect(cameraEnabled, hasCameraPerm, useFrontCamera, previewViewRef) {
        if (!cameraEnabled || !hasCameraPerm) {
            runCatching { cameraProviderRef?.unbindAll() }
            cameraError = null
            return@LaunchedEffect
        }
        val previewView = previewViewRef ?: return@LaunchedEffect
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            runCatching {
                val provider = future.get()
                cameraProviderRef = provider
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val primarySelector = if (useFrontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                val fallbackSelector = if (useFrontCamera) {
                    CameraSelector.DEFAULT_BACK_CAMERA
                } else {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                }
                val chosenSelector = when {
                    provider.hasCamera(primarySelector) -> primarySelector
                    provider.hasCamera(fallbackSelector) -> fallbackSelector
                    else -> null
                }
                if (chosenSelector == null) {
                    cameraError = "No camera found on this device."
                    return@runCatching
                }
                provider.unbindAll()
                provider.bindToLifecycle(lifecycleOwner, chosenSelector, preview)
                cameraError = null
            }.onFailure { ex ->
                cameraError = ex.localizedMessage ?: "Unable to start camera preview."
            }
        }, ContextCompat.getMainExecutor(context))
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { cameraProviderRef?.unbindAll() }
            previewViewRef = null
            cameraProviderRef = null
        }
    }

    val timerText = remember(elapsedSec) {
        "%02d:%02d".format(elapsedSec / 60, elapsedSec % 60)
    }

    val latestAssistantReply = remember(messages) {
        messages.lastOrNull { it.role == MessageRole.ASSISTANT }?.text.orEmpty()
    }

    val isListening = orbState == OrbState.COMMAND_LISTENING

    val headlineText = when {
        !hasMicPerm -> "Microphone permission needed"
        isStreaming || orbState == OrbState.PROCESSING -> "Thinking in Liquid Glass..."
        orbState == OrbState.SPEAKING -> "ULTRON is speaking..."
        liveTranscript.isNotBlank() && isListening -> "\"$liveTranscript\""
        isListening -> "Listening — speak naturally"
        isLiveMicMuted -> "Mic paused — tap Mic to resume"
        !speechAvailable -> "Voice service unavailable"
        micError != null -> micError!!
        else -> "Tap Mic or speak naturally"
    }

    val subtitleText = when {
        !hasMicPerm -> "Tap the pill below or the Mic button to allow voice listening."
        isListening -> "Speak Hindi, Hinglish, or English — tap Mic anytime to pause."
        !speechAvailable || micError != null -> "You can tap Mic to retry or tap \"Type to ask\" below."
        else -> "Tap the Camera button below to show yourself or anything around you and ask live."
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF050914))
            .drawBehind {
                if (!cameraEnabled) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color(0xFF050A18), Color(0xFF0A0E1E), Color(0xFF040711))
                        )
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(UltronRed.copy(alpha = 0.24f), Color.Transparent),
                            center = Offset(size.width * 0.5f, size.height * 0.44f),
                            radius = size.maxDimension * 0.40f,
                        ),
                        radius = size.maxDimension * 0.40f,
                        center = Offset(size.width * 0.5f, size.height * 0.44f),
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF0057C2).copy(alpha = 0.22f), Color.Transparent),
                            center = Offset(size.width * 0.85f, size.height * 0.78f),
                            radius = size.maxDimension * 0.44f,
                        ),
                        radius = size.maxDimension * 0.44f,
                        center = Offset(size.width * 0.85f, size.height * 0.78f),
                    )
                }
            },
    ) {
        // 1. Live CameraX Background when camera mode is ON
        if (cameraEnabled) {
            if (hasCameraPerm) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        PreviewView(ctx).apply {
                            // COMPATIBLE uses TextureView so previewView.bitmap works for real Gemini Vision capture
                            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                            previewViewRef = this
                        }
                    },
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color(0x9903060E),
                                    0.22f to Color.Transparent,
                                    0.70f to Color.Transparent,
                                    1.0f to Color(0xC803060E),
                                )
                            )
                        )
                )
            } else {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        "Camera permission is required for Live Vision.",
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        fontSize = 15.sp,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(onClick = { camPermLauncher.launch(Manifest.permission.CAMERA) }) {
                        Text("Grant Camera Permission")
                    }
                }
            }
        }

        // 2. Main Foreground Layout
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top Status Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    if (cameraEnabled) {
                        UltronReactorOrb(
                            orbState = orbState,
                            audioLevel = audioLevel,
                            size = 46.dp,
                            onClick = {
                                viewModel.toggleLiveMicMute(
                                    hasMicPermission = hasMicPerm,
                                    requestMicPermission = { micPermLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                                )
                            },
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(26.dp))
                            .liquidGlassSurface(
                                cornerRadius = 26.dp,
                                fillColor = if (cameraEnabled) Color(0x6E070D1A) else Color(0x520B152C),
                                borderColor = if (isListening) UltronCyan else Color(0x99DCEEFF),
                                accentGlow = if (isListening) UltronCyan else UltronRedBright,
                                strokeWidth = 1.1.dp,
                                showSpecularGlints = true,
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isListening -> UltronCyan
                                        isLiveMicMuted -> Color(0xFF94A3B8)
                                        else -> UltronEmerald
                                    }
                                )
                        )
                        Text(
                            text = "ULTRON LIVE",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            letterSpacing = 0.6.sp,
                            maxLines = 1,
                        )
                        Text("·", color = Color(0x88FFFFFF), fontSize = 13.sp)
                        if (cameraEnabled) {
                            Icon(
                                imageVector = Icons.Outlined.CameraAlt,
                                contentDescription = null,
                                tint = PhotoAccentBright,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = if (useFrontCamera) "Front" else "Back",
                                color = PhotoAccentBright,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                maxLines = 1,
                            )
                            Text("·", color = Color(0x88FFFFFF), fontSize = 13.sp)
                        }
                        Text(
                            text = timerText,
                            color = Color(0xFFE0EAFF),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("live_close_button")
                        .clip(CircleShape)
                        .liquidGlassSurface(
                            cornerRadius = 24.dp,
                            fillColor = Color(0x660B152C),
                            borderColor = Color(0x99FFFFFF),
                            accentGlow = GlassGlintCyan,
                            strokeWidth = 1.1.dp,
                            showSpecularGlints = false,
                        )
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close ULTRON Live",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            if (cameraEnabled) {
                Spacer(modifier = Modifier.height(14.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(22.dp))
                        .liquidGlassSurface(
                            cornerRadius = 22.dp,
                            fillColor = Color(0x80070D1A),
                            borderColor = if (isListening) UltronCyan else Color(0x99DCEEFF),
                            accentGlow = if (isListening) UltronCyan else PhotoAccentBright,
                            strokeWidth = 1.1.dp,
                            showSpecularGlints = true,
                        )
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = when {
                            cameraError != null -> cameraError!!
                            liveTranscript.isNotBlank() && isListening -> "\"$liveTranscript\""
                            isStreaming -> "Analyzing live scene..."
                            isListening -> "Listening · show anything & ask"
                            micError != null -> micError!!
                            else -> "Live Vision active · show anything & ask"
                        },
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                    )
                }

                if (isEmulator && hasCameraPerm && cameraError == null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0x990A101E))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = "Emulator virtual camera test pattern · Real phones show live camera",
                            color = VideoAccentBright,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Voice-Only Center Orb & Copy
            if (!cameraEnabled) {
                UltronReactorOrb(
                    orbState = orbState,
                    audioLevel = audioLevel,
                    size = 252.dp,
                    onClick = {
                        viewModel.toggleLiveMicMute(
                            hasMicPermission = hasMicPerm,
                            requestMicPermission = { micPermLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                        )
                    },
                )
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = headlineText,
                    color = if (isListening) UltronCyan else Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = subtitleText,
                    color = Color(0xB8DCEEFF),
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )

                if (!hasMicPerm) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Box(
                        modifier = Modifier
                            .testTag("grant_mic_button")
                            .clip(RoundedCornerShape(22.dp))
                            .liquidGlassSurface(
                                cornerRadius = 22.dp,
                                fillColor = Color(0x880057C2),
                                borderColor = UltronCyan,
                                accentGlow = UltronCyan,
                                strokeWidth = 1.2.dp,
                                showSpecularGlints = true,
                            )
                            .clickable { micPermLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                    ) {
                        Text(
                            text = "Grant Microphone Permission",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                        )
                    }
                }
            }

            // Live Captions / Subtitles Card
            AnimatedVisibility(
                visible = showCaptions || isListening || isStreaming || (latestAssistantReply.isNotBlank() && orbState == OrbState.SPEAKING),
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 420.dp)
                        .padding(top = 12.dp, bottom = 6.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .liquidGlassSurface(
                            cornerRadius = 20.dp,
                            fillColor = Color(0x820A1428),
                            borderColor = if (isListening) UltronCyan else Color(0x99FFFFFF),
                            accentGlow = if (isListening) UltronCyan else UltronRedBright,
                            strokeWidth = 1.15.dp,
                            showSpecularGlints = true,
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = when {
                                isListening -> "LISTENING LIVE"
                                isStreaming -> "THINKING"
                                orbState == OrbState.SPEAKING -> "ULTRON"
                                else -> "CAPTIONS"
                            },
                            color = if (isListening) UltronCyan else GlassGlintCyan,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
                        )
                        Text(
                            text = when {
                                liveTranscript.isNotBlank() && isListening -> liveTranscript
                                isListening -> "Listening... speak now"
                                latestAssistantReply.isNotBlank() -> latestAssistantReply
                                else -> "Ready — tap Mic and speak naturally..."
                            },
                            color = Color.White,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (!viewModel.isLiveGeminiConnected) {
                Spacer(modifier = Modifier.height(10.dp))
                FirebaseNoticeBanner(
                    text = "Live preview active. Enable Firebase AI Logic for real-time AI answers."
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            // Optional inline Type-to-Ask bar (helpful on cloud emulator without a working mic)
            AnimatedVisibility(visible = showTextAsk, enter = fadeIn(), exit = fadeOut()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 420.dp)
                        .padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .liquidGlassSurface(
                            cornerRadius = 26.dp,
                            fillColor = Color(0x990A1428),
                            borderColor = UltronCyan,
                            accentGlow = PhotoAccentBright,
                            strokeWidth = 1.15.dp,
                            showSpecularGlints = true,
                        )
                        .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (typedPrompt.isEmpty()) {
                            Text(
                                text = if (cameraEnabled) "Ask about what's on camera..." else "Type a live question...",
                                color = Color(0x99DCEEFF),
                                fontSize = 14.sp,
                            )
                        }
                        BasicTextField(
                            value = typedPrompt,
                            onValueChange = { typedPrompt = it },
                            singleLine = true,
                            textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                            cursorBrush = SolidColor(UltronCyan),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = {
                                val text = typedPrompt.trim()
                                if (text.isNotEmpty()) {
                                    typedPrompt = ""
                                    showCaptions = true
                                    viewModel.sendLivePrompt(text)
                                }
                            }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("live_text_input"),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("live_text_send_button")
                            .clip(CircleShape)
                            .clickable {
                                val text = typedPrompt.trim()
                                if (text.isNotEmpty()) {
                                    typedPrompt = ""
                                    showCaptions = true
                                    viewModel.sendLivePrompt(text)
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send live question",
                            tint = if (typedPrompt.isNotBlank()) UltronCyan else Color(0x77FFFFFF),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            if (!showTextAsk && (!speechAvailable || micError != null || isEmulator)) {
                Box(
                    modifier = Modifier
                        .padding(bottom = 10.dp)
                        .testTag("live_type_toggle_chip")
                        .clip(RoundedCornerShape(18.dp))
                        .liquidGlassSurface(
                            cornerRadius = 18.dp,
                            fillColor = Color(0x780A1428),
                            borderColor = Color(0x88DCEEFF),
                            accentGlow = GlassGlintCyan,
                            strokeWidth = 1.dp,
                            showSpecularGlints = false,
                        )
                        .clickable { showTextAsk = true }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Keyboard,
                            contentDescription = null,
                            tint = GlassGlintCyan,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (cameraEnabled) "Type to ask about camera" else "Type to ask Live",
                            color = Color(0xFFEAF4FF),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            // Bottom Specular Liquid Glass Floating Control Dock
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(42.dp))
                    .liquidGlassSurface(
                        cornerRadius = 42.dp,
                        fillColor = if (cameraEnabled) Color(0x7A070D1A) else Color(0x520B152C),
                        borderColor = Color(0xB8DCEEFF),
                        accentGlow = if (cameraEnabled) PhotoAccentBright else UltronRedBright,
                        strokeWidth = 1.2.dp,
                        showSpecularGlints = true,
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 1. Camera Toggle Button
                LiveDockCircleButton(
                    icon = if (cameraEnabled) Icons.Outlined.Videocam else Icons.Outlined.VideocamOff,
                    contentDescription = if (cameraEnabled) "Turn camera off" else "Turn camera on",
                    fillColor = if (cameraEnabled) PhotoAccent.copy(alpha = 0.85f) else Color(0x5C1B253A),
                    borderColor = if (cameraEnabled) PhotoAccentBright else Color(0x66FFFFFF),
                    iconTint = Color.White,
                    testTag = "live_camera_toggle_button",
                    onClick = {
                        if (cameraEnabled) {
                            cameraEnabled = false
                        } else if (hasCameraPerm) {
                            cameraEnabled = true
                        } else {
                            camPermLauncher.launch(Manifest.permission.CAMERA)
                        }
                    },
                )

                // 2. Flip Camera Button (only visible when Camera is ON)
                if (cameraEnabled) {
                    LiveDockCircleButton(
                        icon = Icons.Rounded.Cameraswitch,
                        contentDescription = stringResource(R.string.cd_switch_camera),
                        fillColor = Color(0x5C1B253A),
                        borderColor = Color(0x66FFFFFF),
                        iconTint = Color.White,
                        testTag = "switch_camera_button",
                        onClick = { useFrontCamera = !useFrontCamera },
                    )
                }

                // 3. Mic / Listening / Mute Toggle Button
                LiveDockCircleButton(
                    icon = if (isLiveMicMuted) Icons.Outlined.MicOff else Icons.Outlined.Mic,
                    contentDescription = if (isLiveMicMuted) "Resume listening" else if (isListening) "Mute mic" else "Speak live",
                    fillColor = when {
                        isListening -> Color(0xBB0077E6)
                        isLiveMicMuted -> Color(0x663A1F28)
                        else -> Color(0x5C1B253A)
                    },
                    borderColor = when {
                        isListening -> UltronCyan
                        isLiveMicMuted -> UltronRedBright.copy(alpha = 0.7f)
                        else -> Color(0x66FFFFFF)
                    },
                    iconTint = Color.White,
                    testTag = "live_mic_button",
                    onClick = {
                        viewModel.toggleLiveMicMute(
                            hasMicPermission = hasMicPerm,
                            requestMicPermission = { micPermLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                        )
                    },
                )

                // 4. Captions / Subtitles Button
                LiveDockCircleButton(
                    icon = Icons.Outlined.Subtitles,
                    contentDescription = "Toggle live captions",
                    fillColor = if (showCaptions) Color(0x88324B78) else Color(0x5C1B253A),
                    borderColor = if (showCaptions) GlassGlintWhite else Color(0x66FFFFFF),
                    iconTint = Color.White,
                    testTag = "live_captions_button",
                    onClick = { showCaptions = !showCaptions },
                )

                // 5. End Call Button (solid Lightning Red)
                LiveDockCircleButton(
                    icon = Icons.Rounded.CallEnd,
                    contentDescription = "End live session",
                    fillColor = UltronRed,
                    borderColor = UltronRedBright,
                    iconTint = Color.White,
                    testTag = "live_end_call_button",
                    onClick = onClose,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = if (cameraEnabled) {
                    "Camera live · tap flip to switch Front / Back"
                } else {
                    "Tap Camera to show objects around you · Hands-free live talk"
                },
                color = Color(0x99DCEEFF),
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun LiveDockCircleButton(
    icon: ImageVector,
    contentDescription: String,
    fillColor: Color,
    borderColor: Color,
    iconTint: Color,
    testTag: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(54.dp)
            .testTag(testTag)
            .clip(CircleShape)
            .liquidGlassSurface(
                cornerRadius = 27.dp,
                fillColor = fillColor,
                borderColor = borderColor,
                accentGlow = borderColor,
                strokeWidth = 1.2.dp,
                showSpecularGlints = false,
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(24.dp),
        )
    }
}

private fun isRunningOnEmulator(): Boolean {
    return (Build.FINGERPRINT.startsWith("generic")
        || Build.FINGERPRINT.startsWith("unknown")
        || Build.MODEL.contains("google_sdk")
        || Build.MODEL.contains("Emulator")
        || Build.MODEL.contains("Android SDK built for x86")
        || Build.HARDWARE.contains("goldfish")
        || Build.HARDWARE.contains("ranchu")
        || Build.PRODUCT.contains("sdk"))
}
