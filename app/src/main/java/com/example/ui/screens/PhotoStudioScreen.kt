package com.example.ui.screens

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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.ui.UltronViewModel
import com.example.ui.components.FirebaseNoticeBanner
import com.example.ui.components.GlassCard
import com.example.ui.components.ModeHeroIconBadge
import com.example.ui.components.UltronMarkdownText
import com.example.ui.components.liquidGlassSurface
import com.example.ui.theme.LocalUltronPalette
import com.example.ui.theme.PhotoAccent
import com.example.ui.theme.PhotoAccentBright
import com.example.ui.theme.PhotoGlassBorder
import com.example.ui.theme.PhotoGlassFill
import com.example.ui.theme.PlusJakartaSansFont
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private val PhotoPromptPresets = listOf(
    "Himalayan Mountains" to "Create a realistic Himalayan snow mountain background with pine trees and natural daylight.",
    "Dubai Night Skyline" to "Change the background of my photo to a luxury Dubai night city skyline with soft DSLR bokeh.",
    "DSLR Golden Hour" to "Keep my scene but apply DSLR f/1.8 portrait blur and warm golden-hour sunlight grading.",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhotoStudioScreen(viewModel: UltronViewModel) {
    val palette = LocalUltronPalette.current
    val messages by viewModel.photoMessages.collectAsStateWithLifecycle()
    val refUri by viewModel.photoReferenceUri.collectAsStateWithLifecycle()
    val isProcessing by viewModel.photoProcessing.collectAsStateWithLifecycle()

    var inputText by remember { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.setPhotoReferenceUri(uri.toString())
            viewModel.showToast("Reference photo added")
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
            if (messages.isEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(10.dp))
                    ModeHeroIconBadge(icon = Icons.Outlined.AutoAwesome)
                    Spacer(modifier = Modifier.height(18.dp))
                    Text(
                        text = "Artificial AI",
                        style = MaterialTheme.typography.displayMedium,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Upload your photo with + below — Artificial AI extracts hair and face cleanly, places real HD photography behind you, and harmonizes natural sunlight and DSLR depth.",
                        color = palette.textSecondary,
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                    if (!viewModel.isLiveGeminiConnected) {
                        Spacer(modifier = Modifier.height(14.dp))
                        FirebaseNoticeBanner(
                            text = "Smart edit intent detection is live. Actual AI image generation requires Firebase AI Logic."
                        )
                    }
                }

                items(PhotoPromptPresets) { (title, prompt) ->
                    val isMiddle = title == "Dubai Night Skyline"
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 560.dp)
                            .testTag("photo_preset_card"),
                        cornerRadius = 18,
                        fillColor = if (isMiddle) Color(0x4D0D2F68) else PhotoGlassFill,
                        borderColor = if (isMiddle) Color(0xB833F0FF) else PhotoGlassBorder,
                        onClick = { viewModel.submitPhotoPrompt(prompt) },
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = title,
                                color = if (isMiddle) Color(0xFFFF8F9B) else PhotoAccentBright,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = prompt,
                                color = palette.textPrimary,
                                fontSize = 14.sp,
                                lineHeight = 21.sp,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            } else {
                if (!viewModel.isLiveGeminiConnected) {
                    item {
                        FirebaseNoticeBanner(
                            text = "Sample pipeline response — enable Firebase AI Logic for real Nano Banana image generation."
                        )
                    }
                }
                items(messages, key = { it.id }) { msg ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start,
                    ) {
                        GlassCard(
                            modifier = Modifier.widthIn(max = 320.dp),
                            cornerRadius = 18,
                            fillColor = if (msg.isUser) Color(0xCC16437A) else PhotoGlassFill,
                            borderColor = PhotoGlassBorder,
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (msg.attachedImageUri != null) {
                                    AsyncImage(
                                        model = msg.attachedImageUri,
                                        contentDescription = "Reference photo",
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(150.dp)
                                            .clip(RoundedCornerShape(12.dp)),
                                        contentScale = ContentScale.Crop,
                                    )
                                }
                                UltronMarkdownText(markdown = msg.text)
                                if (msg.detectedEditTags.isNotEmpty()) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        msg.detectedEditTags.forEach { tag ->
                                            Text(
                                                text = tag,
                                                color = PhotoAccentBright,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(Color(0x332F9BFF))
                                                    .border(1.dp, PhotoGlassBorder, RoundedCornerShape(8.dp))
                                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (isProcessing) {
                    item {
                        CircularProgressIndicator(color = PhotoAccentBright, modifier = Modifier.size(28.dp))
                    }
                }
            }
        }

        // Reference Photo Preview Pill
        AnimatedVisibility(visible = refUri != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(PhotoGlassFill)
                    .border(1.dp, PhotoGlassBorder, RoundedCornerShape(14.dp))
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AsyncImage(
                    model = refUri,
                    contentDescription = "Selected reference image",
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp)),
                    contentScale = ContentScale.Crop,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text("Reference photo ready", color = palette.textPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                IconButton(onClick = { viewModel.setPhotoReferenceUri(null) }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Remove photo", tint = palette.textSecondary)
                }
            }
        }

        // Lightning Blue Liquid Glass Composer
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (palette.isDark) Color(0x52030D1E) else Color(0x99EBF5FF))
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .liquidGlassSurface(
                        cornerRadius = 28.dp,
                        fillColor = palette.composerFill,
                        borderColor = PhotoGlassBorder,
                        accentGlow = PhotoAccentBright,
                        strokeWidth = 1.2.dp,
                        showSpecularGlints = true,
                    )
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("photo_add_reference_button")
                        .clip(CircleShape)
                        .background(Color(0x442F9BFF))
                        .clickable {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Upload photo", tint = PhotoAccentBright, modifier = Modifier.size(24.dp))
                }

                Spacer(modifier = Modifier.width(10.dp))

                Box(modifier = Modifier.weight(1f)) {
                    if (inputText.isEmpty()) {
                        Text(
                            text = "Describe the realistic background or edit you want...",
                            color = palette.textMuted,
                            fontSize = 15.sp,
                            lineHeight = 20.sp,
                        )
                    }
                    BasicTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        textStyle = TextStyle(color = palette.textPrimary, fontSize = 15.sp, fontFamily = PlusJakartaSansFont),
                        cursorBrush = SolidColor(PhotoAccentBright),
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("photo_prompt_input"),
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("photo_send_button")
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(PhotoAccent, PhotoAccentBright)))
                        .clickable {
                            if (inputText.isNotBlank()) {
                                viewModel.submitPhotoPrompt(inputText)
                                inputText = ""
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Generate photo edit", tint = Color.White, modifier = Modifier.size(21.dp))
                }
            }
        }
    }
}
