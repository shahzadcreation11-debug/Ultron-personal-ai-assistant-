package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.LanguageMode
import com.example.model.UltronTab
import com.example.ui.theme.GlassBorderSoft
import com.example.ui.theme.GlassGlintCyan
import com.example.ui.theme.GlassGlintWhite
import com.example.ui.theme.GlassInteriorClear
import com.example.ui.theme.GlassInteriorSheen
import com.example.ui.theme.LocalUltronPalette
import com.example.ui.theme.NavBarBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Draws the signature specular Liquid Glass surface: translucent dark-tinted fill,
 * diagonal frosted interior sheen fading to crystal clear, crisp refractive rim border,
 * and pinpoint white/cyan corner glint flares.
 */
fun Modifier.liquidGlassSurface(
    cornerRadius: Dp,
    fillColor: Color,
    borderColor: Color,
    accentGlow: Color,
    strokeWidth: Dp = 1.1.dp,
    showSpecularGlints: Boolean = true,
): Modifier = this.drawWithContent {
    val rPx = cornerRadius.toPx().coerceAtMost(minOf(size.width, size.height) / 2f)
    val cr = CornerRadius(rPx, rPx)
    val strokePx = strokeWidth.toPx()

    // 1. Translucent tinted glass body
    drawRoundRect(
        color = fillColor,
        cornerRadius = cr,
    )

    // 2. Diagonal specular interior sheen (bright rim mist → crystal clear center → faint accent bounce)
    drawRoundRect(
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.0f to GlassInteriorSheen.copy(alpha = 0.24f),
                0.28f to GlassInteriorClear,
                0.68f to GlassInteriorClear,
                1.0f to accentGlow.copy(alpha = 0.16f),
            ),
            start = Offset(0f, 0f),
            end = Offset(size.width, size.height),
        ),
        cornerRadius = cr,
    )

    // 3. Opposite-corner soft inner glass light bloom (matching Liquid Glass reference panes)
    drawRoundRect(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.14f), Color.Transparent),
            center = Offset(size.width * 0.88f, size.height * 0.14f),
            radius = maxOf(size.width, size.height) * 0.52f,
        ),
        cornerRadius = cr,
    )
    drawRoundRect(
        brush = Brush.radialGradient(
            colors = listOf(accentGlow.copy(alpha = 0.14f), Color.Transparent),
            center = Offset(size.width * 0.12f, size.height * 0.88f),
            radius = maxOf(size.width, size.height) * 0.48f,
        ),
        cornerRadius = cr,
    )

    // 4. Child content rendered crisply inside the glass pane
    drawContent()

    // 5. Razor-thin refractive gradient rim border
    drawRoundRect(
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.0f to GlassGlintWhite.copy(alpha = 0.72f),
                0.20f to borderColor.copy(alpha = 0.36f),
                0.48f to Color.White.copy(alpha = 0.14f),
                0.78f to GlassGlintCyan.copy(alpha = 0.42f),
                1.0f to GlassGlintWhite.copy(alpha = 0.86f),
            ),
            start = Offset(0f, 0f),
            end = Offset(size.width, size.height),
        ),
        topLeft = Offset(strokePx / 2f, strokePx / 2f),
        size = Size(
            width = (size.width - strokePx).coerceAtLeast(0f),
            height = (size.height - strokePx).coerceAtLeast(0f),
        ),
        cornerRadius = cr,
        style = Stroke(width = strokePx),
    )

    // 6. Signature crisp white corner glint sparks
    if (showSpecularGlints && size.width > 48f && size.height > 28f) {
        val topGlintCenter = Offset(size.width * 0.78f, strokePx * 0.9f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(GlassGlintWhite, GlassGlintCyan.copy(alpha = 0.55f), Color.Transparent),
                center = topGlintCenter,
                radius = 16.dp.toPx(),
            ),
            radius = 16.dp.toPx(),
            center = topGlintCenter,
        )
        val botGlintCenter = Offset(size.width * 0.22f, size.height - strokePx * 0.9f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(GlassGlintWhite.copy(alpha = 0.85f), accentGlow.copy(alpha = 0.45f), Color.Transparent),
                center = botGlintCenter,
                radius = 13.dp.toPx(),
            ),
            radius = 13.dp.toPx(),
            center = botGlintCenter,
        )
    }
}

/**
 * Midnight obsidian backdrop charged with vivid Lightning Red / Lightning Blue / Lightning Yellow
 * atmospheric glows so translucent Liquid Glass panes refract rich electric color.
 */
@Composable
fun UltronAmbientBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val palette = LocalUltronPalette.current
    val base by animateColorAsState(palette.bgBase, tween(380), label = "bg_base")
    val topGlow by animateColorAsState(palette.ambientTop, tween(380), label = "bg_top")
    val botGlow by animateColorAsState(palette.ambientBottom, tween(380), label = "bg_bot")
    val boltAccent by animateColorAsState(palette.accentBright, tween(380), label = "bg_bolt")

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(color = base)
                // Primary upper-left electric nebula
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(topGlow.copy(alpha = 0.88f), Color.Transparent),
                        center = Offset(size.width * 0.12f, size.height * 0.10f),
                        radius = size.maxDimension * 0.58f,
                    )
                )
                // Secondary lower-right electric nebula
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(botGlow.copy(alpha = 0.82f), Color.Transparent),
                        center = Offset(size.width * 0.92f, size.height * 0.68f),
                        radius = size.maxDimension * 0.62f,
                    )
                )
                // High-voltage center-edge lightning halo
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(boltAccent.copy(alpha = 0.24f), Color.Transparent),
                        center = Offset(size.width * 0.84f, size.height * 0.18f),
                        radius = size.maxDimension * 0.42f,
                    )
                )
                // Crisp subtle bottom-left rim glow behind the Liquid Glass composer & bottom bar
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(boltAccent.copy(alpha = 0.28f), Color.Transparent),
                        center = Offset(size.width * 0.16f, size.height * 0.90f),
                        radius = size.maxDimension * 0.40f,
                    )
                )
                // Razor-thin diagonal specular light sweep across the dark glass canvas
                drawRect(
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            0.44f to Color.Transparent,
                            0.50f to GlassGlintCyan.copy(alpha = 0.045f),
                            0.56f to Color.Transparent,
                            1.0f to Color.Transparent,
                        ),
                        start = Offset(0f, size.height * 0.2f),
                        end = Offset(size.width, size.height * 0.8f),
                    )
                )
            },
    ) {
        content()
    }
}

@Composable
fun UltronTopBar(
    title: String,
    languageMode: LanguageMode,
    autoSpeak: Boolean,
    showSpeakerButton: Boolean,
    onMenuClick: () -> Unit,
    onLanguageChange: (LanguageMode) -> Unit,
    onToggleAutoSpeak: () -> Unit,
) {
    val palette = LocalUltronPalette.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.barBgTop, palette.barBgBottom.copy(alpha = if (palette.isDark) 0.45f else 0.72f))
                )
            )
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onMenuClick,
                modifier = Modifier.testTag("menu_drawer_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Menu,
                    contentDescription = stringResource(R.string.cd_open_drawer),
                    tint = palette.textPrimary,
                    modifier = Modifier.size(24.dp),
                )
            }

            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp),
            )

            // Liquid Glass Language Capsule
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .liquidGlassSurface(
                        cornerRadius = 14.dp,
                        fillColor = if (palette.isDark) Color(0x520B1326) else Color(0x99FFFFFF),
                        borderColor = palette.cardBorder,
                        accentGlow = palette.accentBright,
                        strokeWidth = 1.dp,
                        showSpecularGlints = false,
                    )
                    .padding(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LanguageMode.entries.forEach { mode ->
                    val selected = mode == languageMode
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(11.dp))
                            .then(
                                if (selected) {
                                    Modifier
                                        .background(
                                            Brush.linearGradient(
                                                colors = listOf(palette.pillStart, palette.pillEnd)
                                            )
                                        )
                                        .border(1.dp, GlassGlintWhite.copy(alpha = 0.8f), RoundedCornerShape(11.dp))
                                } else {
                                    Modifier
                                }
                            )
                            .clickable { onLanguageChange(mode) }
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = mode.label,
                            color = if (selected) palette.onAccent else palette.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        )
                    }
                }
            }

            if (showSpeakerButton) {
                Spacer(modifier = Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("autospeak_toggle_button")
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onToggleAutoSpeak),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .liquidGlassSurface(
                                cornerRadius = 12.dp,
                                fillColor = if (autoSpeak) palette.accent.copy(alpha = 0.28f) else palette.chipFill,
                                borderColor = if (autoSpeak) palette.accentBright else palette.cardBorder,
                                accentGlow = palette.accentBright,
                                strokeWidth = 1.dp,
                                showSpecularGlints = false,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (autoSpeak) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = stringResource(R.string.cd_toggle_autospeak),
                            tint = if (autoSpeak) palette.accentBright else palette.textMuted,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.width(6.dp))
            }
        }
        // Refractive hairline divider
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.14f),
                            palette.accentBright.copy(alpha = 0.55f),
                            GlassGlintWhite.copy(alpha = 0.65f),
                            Color.White.copy(alpha = 0.14f),
                        )
                    )
                )
        )
    }
}

@Composable
fun UltronBottomNavBar(
    activeTab: UltronTab,
    languageMode: LanguageMode = LanguageMode.AUTO,
    onSelectTab: (UltronTab) -> Unit,
) {
    val palette = LocalUltronPalette.current
    val isHi = languageMode == LanguageMode.HI
    val items = listOf(
        Triple(UltronTab.ULTRON, Icons.Outlined.ChatBubbleOutline, "ULTRON"),
        Triple(UltronTab.APPS, Icons.Outlined.Smartphone, if (isHi) "ऐप्स" else "Apps"),
        Triple(UltronTab.PHOTO_AI, Icons.Outlined.AutoFixHigh, if (isHi) "फ़ोटो AI" else "Photo AI"),
        Triple(UltronTab.VIDEO, Icons.Outlined.Movie, if (isHi) "वीडियो" else "Video"),
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.barBgTop, palette.barBgBottom)
                )
            )
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        // Refractive glowing top edge
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.18f),
                            GlassGlintWhite.copy(alpha = 0.68f),
                            palette.accentBright.copy(alpha = 0.72f),
                            Color.White.copy(alpha = 0.18f),
                        )
                    )
                )
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { (tab, icon, label) ->
                val selected = tab == activeTab
                val itemColor = if (selected) palette.accentBright else palette.textMuted
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .testTag("nav_tab_${tab.name.lowercase()}")
                        .clickable { onSelectTab(tab) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // Lightning electric top indicator bar
                    Box(
                        modifier = Modifier
                            .width(48.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(bottomStart = 4.dp, bottomEnd = 4.dp))
                            .background(
                                if (selected) {
                                    Brush.horizontalGradient(
                                        listOf(palette.pillStart, GlassGlintWhite, palette.pillEnd)
                                    )
                                } else {
                                    Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                                }
                            )
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Box(
                        modifier = if (selected) {
                            Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.accent.copy(alpha = 0.22f))
                                .border(0.8.dp, palette.accentBright.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        } else {
                            Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = itemColor,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = label,
                        color = itemColor,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                    )
                    Spacer(modifier = Modifier.height(5.dp))
                }
            }
        }
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Int = 22,
    fillColor: Color? = null,
    borderColor: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val palette = LocalUltronPalette.current
    val shape = RoundedCornerShape(cornerRadius.dp)
    val bg = fillColor ?: palette.cardFill
    val border = borderColor ?: palette.cardBorder

    Box(
        modifier = modifier
            .clip(shape)
            .liquidGlassSurface(
                cornerRadius = cornerRadius.dp,
                fillColor = bg,
                borderColor = border,
                accentGlow = palette.accentBright,
                strokeWidth = 1.15.dp,
                showSpecularGlints = true,
            )
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        content()
    }
}

@Composable
fun FirebaseNoticeBanner(
    text: String = stringResource(R.string.firebase_ai_notice),
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .liquidGlassSurface(
                cornerRadius = 12.dp,
                fillColor = Color(0x38FFD600),
                borderColor = Color(0xAAFFF24A),
                accentGlow = Color(0xFFFFD600),
                strokeWidth = 1.dp,
                showSpecularGlints = false,
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(Color(0xFFFFE633))
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            color = Color(0xFFFFF4AD),
            fontSize = 11.sp,
            lineHeight = 15.sp,
        )
    }
}

@Composable
fun ModeHeroIconBadge(
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    val palette = LocalUltronPalette.current
    Box(
        modifier = modifier
            .size(80.dp)
            .clip(RoundedCornerShape(24.dp))
            .liquidGlassSurface(
                cornerRadius = 24.dp,
                fillColor = palette.accent.copy(alpha = 0.28f),
                borderColor = palette.accentBright.copy(alpha = 0.85f),
                accentGlow = palette.accentBright,
                strokeWidth = 1.4.dp,
                showSpecularGlints = true,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.accentBright,
            modifier = Modifier.size(40.dp),
        )
    }
}
