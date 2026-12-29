package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.VideoPlanResult
import com.example.model.VideoSettings
import com.example.ui.UltronViewModel
import com.example.ui.components.FirebaseNoticeBanner
import com.example.ui.components.GlassCard
import com.example.ui.components.ModeHeroIconBadge
import com.example.ui.components.liquidGlassSurface
import com.example.ui.theme.LocalUltronPalette
import com.example.ui.theme.PlusJakartaSansFont
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VideoAccent
import com.example.ui.theme.VideoAccentBright
import com.example.ui.theme.VideoGlassBorder
import com.example.ui.theme.VideoGlassFill
import kotlinx.coroutines.delay

private val VideoPromptPresets = listOf(
    "Anime Power-Up (8s)" to "An anime warrior powering up with golden lightning aura on a neon Tokyo rooftop at night",
    "Sakura Mountain Scene" to "Anime hero standing on a mountain cliff with falling sakura petals and glowing sword slash",
    "Cartoon Adventure" to "Cheerful colorful cartoon hero celebrating in a sunny town with confetti and bright sky",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoGeneratorScreen(viewModel: UltronViewModel) {
    val palette = LocalUltronPalette.current
    val settings by viewModel.videoSettings.collectAsStateWithLifecycle()
    val plan by viewModel.videoPlan.collectAsStateWithLifecycle()
    val isGenerating by viewModel.videoGenerating.collectAsStateWithLifecycle()

    var inputText by remember { mutableStateOf("") }
    var showSettingsSheet by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.setVideoReferenceUri(uri.toString())
            viewModel.showToast("Video reference image loaded")
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (plan == null && !isGenerating) {
                item {
                    Spacer(modifier = Modifier.height(10.dp))
                    ModeHeroIconBadge(icon = Icons.Outlined.Movie)
                    Spacer(modifier = Modifier.height(18.dp))
                    Text(
                        text = "ATN video generator",
                        style = MaterialTheme.typography.displayMedium,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Tap the options button next to + below to choose 9:16 or 16:9, quality (320p/750p/1020p), duration (2s–8s), and Anime or Cartoon style.",
                        color = palette.textSecondary,
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                        textAlign = TextAlign.Center,
                    )
                    if (!viewModel.isLiveGeminiConnected) {
                        Spacer(modifier = Modifier.height(14.dp))
                        FirebaseNoticeBanner(
                            text = "Interactive storyboard preview works locally. AI video planning requires Firebase AI Logic."
                        )
                    }
                }

                items(VideoPromptPresets) { (title, prompt) ->
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 560.dp)
                            .testTag("video_preset_card"),
                        cornerRadius = 18,
                        fillColor = VideoGlassFill,
                        borderColor = VideoGlassBorder,
                        onClick = { viewModel.generateVideoPlan(prompt) },
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = title,
                                color = VideoAccentBright,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = prompt,
                                color = TextPrimary,
                                fontSize = 14.sp,
                                lineHeight = 21.sp,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            } else if (isGenerating) {
                item {
                    Spacer(modifier = Modifier.height(48.dp))
                    CircularProgressIndicator(color = VideoAccentBright)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Planning multi-shot sequence...", color = TextSecondary)
                }
            } else if (plan != null) {
                item {
                    if (!viewModel.isLiveGeminiConnected) {
                        FirebaseNoticeBanner(
                            text = "Sample multi-shot plan — enable Firebase AI Logic for real Gemini scene planning."
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    VideoStoryboardPlayer(plan = plan!!)
                }
                items(plan!!.shots, key = { it.index }) { shot ->
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 16,
                        fillColor = VideoGlassFill,
                        borderColor = VideoGlassBorder,
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    "Shot ${shot.index} · ${shot.title}",
                                    color = VideoAccentBright,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                )
                                Text("${shot.durationSec}s · ${shot.cameraMovement}", color = TextMuted, fontSize = 11.sp)
                            }
                            Text(shot.characterAction, color = TextPrimary, fontSize = 13.sp)
                            Text("${shot.environment} · ${shot.weather} · ${shot.mood}", color = TextSecondary, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // Settings strip above Lightning Yellow Liquid Glass composer
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (palette.isDark) Color(0x5A0E0B02) else Color(0x99FFF8E2))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = settings.summary(),
                    color = palette.textSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = "Change Settings",
                    color = VideoAccentBright,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .testTag("video_change_settings_button")
                        .clickable { showSettingsSheet = true }
                        .padding(vertical = 4.dp),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .liquidGlassSurface(
                        cornerRadius = 28.dp,
                        fillColor = palette.composerFill,
                        borderColor = VideoGlassBorder,
                        accentGlow = VideoAccentBright,
                        strokeWidth = 1.2.dp,
                        showSpecularGlints = true,
                    )
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color(0x44F2BC24))
                        .clickable {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Attach reference", tint = VideoAccentBright, modifier = Modifier.size(22.dp))
                }
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("video_tune_button")
                        .clip(CircleShape)
                        .background(Color(0x44F2BC24))
                        .clickable { showSettingsSheet = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Tune, contentDescription = "Video options", tint = VideoAccentBright, modifier = Modifier.size(20.dp))
                }
                Spacer(modifier = Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (inputText.isEmpty()) {
                        Text(
                            text = "Describe your Anime or Cartoon video scene...",
                            color = palette.textMuted,
                            fontSize = 14.sp,
                            lineHeight = 19.sp,
                        )
                    }
                    BasicTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        textStyle = TextStyle(color = palette.textPrimary, fontSize = 14.sp, fontFamily = PlusJakartaSansFont),
                        cursorBrush = SolidColor(VideoAccentBright),
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("video_prompt_input"),
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("video_send_button")
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(VideoAccent, VideoAccentBright)))
                        .clickable {
                            if (inputText.isNotBlank()) {
                                viewModel.generateVideoPlan(inputText)
                                inputText = ""
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Plan video", tint = Color(0xFF1A1404), modifier = Modifier.size(20.dp))
                }
            }
        }
    }

    if (showSettingsSheet) {
        VideoSettingsSheet(
            current = settings,
            onDismiss = { showSettingsSheet = false },
            onApply = {
                viewModel.updateVideoSettings(it)
                showSettingsSheet = false
            },
        )
    }
}

@Composable
private fun VideoStoryboardPlayer(plan: VideoPlanResult) {
    var playing by remember { mutableStateOf(true) }
    var currentShotIndex by remember { mutableIntStateOf(0) }
    val shot = plan.shots.getOrElse(currentShotIndex) { plan.shots.first() }
    val transition = rememberInfiniteTransition(label = "storyboard_cam")
    val zoom by transition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Reverse),
        label = "cam_zoom",
    )

    LaunchedEffect(playing, currentShotIndex, plan) {
        if (playing && plan.shots.isNotEmpty()) {
            delay(shot.durationSec * 1000L)
            currentShotIndex = (currentShotIndex + 1) % plan.shots.size
        }
    }

    val ratio = if (plan.settings.aspectRatio == "16:9") 16f / 9f else 3f / 4f
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 20,
        fillColor = VideoGlassFill,
        borderColor = VideoGlassBorder,
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(ratio.coerceIn(0.75f, 1.8f))
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(
                            shot.paletteHex.map { Color(it) }
                        )
                    )
                    .graphicsLayer {
                        if (playing) {
                            scaleX = zoom
                            scaleY = zoom
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0x88000000))
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "${plan.settings.style.uppercase()} · SHOT ${shot.index}/${plan.shots.size}",
                        color = VideoAccentBright,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp,
                    )
                    Text(shot.title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Text(shot.mood, color = TextSecondary, fontSize = 13.sp)
                    Text("Camera: ${shot.cameraMovement} · Audio: ${plan.audioMood}", color = VideoAccentBright, fontSize = 11.sp)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(plan.title, color = TextPrimary, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Button(
                    onClick = { playing = !playing },
                    colors = ButtonDefaults.buttonColors(containerColor = VideoAccent, contentColor = Color(0xFF1A1404)),
                ) {
                    Icon(if (playing) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (playing) "Pause" else "Preview")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VideoSettingsSheet(
    current: VideoSettings,
    onDismiss: () -> Unit,
    onApply: (VideoSettings) -> Unit,
) {
    var style by remember { mutableStateOf(current.style) }
    var ratio by remember { mutableStateOf(current.aspectRatio) }
    var quality by remember { mutableStateOf(current.quality) }
    var duration by remember { mutableStateOf(current.durationSec.toFloat()) }
    var mood by remember { mutableStateOf(current.audioMood) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1E1706),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("ATN Video Settings", style = MaterialTheme.typography.titleLarge)

            Text("Style", color = VideoAccentBright, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Anime", "Cartoon").forEach { opt ->
                    FilterChip(selected = style == opt, onClick = { style = opt }, label = { Text(opt) })
                }
            }

            Text("Aspect Ratio", color = VideoAccentBright, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("9:16", "16:9").forEach { opt ->
                    FilterChip(selected = ratio == opt, onClick = { ratio = opt }, label = { Text(opt) })
                }
            }

            Text("Quality", color = VideoAccentBright, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("320p", "750p", "1020p").forEach { opt ->
                    FilterChip(selected = quality == opt, onClick = { quality = opt }, label = { Text(opt) })
                }
            }

            Text("Duration: ${duration.toInt()}s", color = VideoAccentBright, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Slider(
                value = duration,
                onValueChange = { duration = it },
                valueRange = 2f..8f,
                steps = 5,
                colors = SliderDefaults.colors(thumbColor = VideoAccentBright, activeTrackColor = VideoAccent),
            )

            Text("Audio Mood", color = VideoAccentBright, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("epic_anime", "chill_lofi").forEach { opt ->
                    FilterChip(selected = mood == opt, onClick = { mood = opt }, label = { Text(opt, fontSize = 11.sp) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("cartoon_bounce", "cyber_synth").forEach { opt ->
                    FilterChip(selected = mood == opt, onClick = { mood = opt }, label = { Text(opt, fontSize = 11.sp) })
                }
            }

            Button(
                onClick = { onApply(VideoSettings(style, ratio, quality, duration.toInt(), mood)) },
                colors = ButtonDefaults.buttonColors(containerColor = VideoAccent, contentColor = Color(0xFF1A1404)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Apply Settings", fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}
