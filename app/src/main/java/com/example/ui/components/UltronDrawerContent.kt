package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.LanguageMode
import com.example.model.MemoryItemUi
import com.example.model.RegistryModule
import com.example.ui.UltronViewModel
import com.example.ui.theme.GlassGlintCyan
import com.example.ui.theme.GlassGlintWhite
import com.example.ui.theme.LocalUltronPalette
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.UltronCyan
import com.example.ui.theme.UltronEmerald
import com.example.ui.theme.UltronRed
import com.example.ui.theme.WarningAmber

@Composable
fun UltronDrawerContent(
    viewModel: UltronViewModel,
    onCloseDrawer: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenMemories: () -> Unit,
    onOpenModules: () -> Unit,
) {
    val palette = LocalUltronPalette.current
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val currentConvId by viewModel.currentConversationId.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val languageMode by viewModel.languageMode.collectAsStateWithLifecycle()
    val wakeWordEnabled by viewModel.wakeWordEnabled.collectAsStateWithLifecycle()
    val bgMicEnabled by viewModel.bgMicEnabled.collectAsStateWithLifecycle()
    val powerHomeEnabled by viewModel.powerHomeModeEnabled.collectAsStateWithLifecycle()

    val isHi = languageMode == LanguageMode.HI
    val activeControlCount = listOf(wakeWordEnabled, bgMicEnabled, powerHomeEnabled).count { it }

    var searchQuery by remember { mutableStateOf("") }
    val filteredConvs = conversations.filter {
        searchQuery.isBlank() || it.title.contains(searchQuery, ignoreCase = true)
    }

    ModalDrawerSheet(
        modifier = Modifier
            .width(305.dp)
            .fillMaxHeight(),
        drawerContainerColor = palette.drawerBg,
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            palette.ambientTop.copy(alpha = 0.24f),
                            Color(0x00000000),
                            palette.ambientBottom.copy(alpha = 0.22f),
                        )
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("ULTRON", style = MaterialTheme.typography.headlineSmall, color = palette.accentBright)
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(Brush.horizontalGradient(listOf(palette.pillStart, palette.pillEnd)))
                            .border(1.dp, GlassGlintWhite.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                            .clickable {
                                viewModel.triggerJiBossGreeting()
                                onCloseDrawer()
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text("जी बॉस", color = palette.onAccent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }

                // New Chat + Export row
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            viewModel.startNewChat()
                            onCloseDrawer()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("drawer_new_chat_button"),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isHi) "नई चैट" else "New Chat", color = palette.onAccent)
                    }
                    IconButton(onClick = {
                        viewModel.exportCurrentChat()
                        onCloseDrawer()
                    }) {
                        Icon(Icons.Outlined.Share, contentDescription = "Export chat history", tint = TextSecondary)
                    }
                }

                // Prominent Settings Button (Wake Word, BG Mic, Power/Home, Live, Hands-Free Setup)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("drawer_settings_button")
                        .clip(RoundedCornerShape(16.dp))
                        .liquidGlassSurface(
                            cornerRadius = 16.dp,
                            fillColor = palette.accent.copy(alpha = 0.24f),
                            borderColor = palette.accentBright,
                            accentGlow = palette.accentBright,
                            strokeWidth = 1.15.dp,
                            showSpecularGlints = true,
                        )
                        .clickable {
                            onCloseDrawer()
                            onOpenSettings()
                        }
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "Settings",
                        tint = palette.accentBright,
                        modifier = Modifier.size(21.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isHi) "सेटिंग्स" else "Settings",
                            color = palette.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (isHi) "Theme, Live, Wake Word, BG Mic" else "Theme, Live, Wake Word, BG Mic",
                            color = palette.textSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                        )
                    }
                    if (activeControlCount > 0) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(UltronEmerald)
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = "$activeControlCount ON",
                                color = Color(0xFF042214),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                // Memory Manager & Modules Registry buttons
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DrawerBadgeButton(
                        icon = Icons.Outlined.Memory,
                        label = "Memory",
                        badge = memories.size.toString(),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onCloseDrawer()
                            onOpenMemories()
                        },
                    )
                    DrawerBadgeButton(
                        icon = Icons.Outlined.Extension,
                        label = "Modules",
                        badge = viewModel.registryModules.size.toString(),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onCloseDrawer()
                            onOpenModules()
                        },
                    )
                }

                HorizontalDivider(color = Color(0x33FFFFFF))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text(if (isHi) "चैट खोजें" else "Search History") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (filteredConvs.isEmpty()) {
                        item {
                            Text(
                                if (isHi) "अभी कोई सेव चैट नहीं है।" else "No saved conversations yet.",
                                color = TextMuted,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        }
                    }
                    items(filteredConvs, key = { it.id }) { conv ->
                        val selected = conv.id == currentConvId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) palette.accent.copy(alpha = 0.24f) else palette.chipFill)
                                .border(
                                    0.8.dp,
                                    if (selected) palette.accentBright.copy(alpha = 0.65f) else palette.cardBorder.copy(alpha = 0.4f),
                                    RoundedCornerShape(10.dp),
                                )
                                .clickable {
                                    viewModel.openConversation(conv.id)
                                    onCloseDrawer()
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = conv.title,
                                color = palette.textPrimary,
                                fontSize = 13.sp,
                                maxLines = 1,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { viewModel.deleteConversation(conv.id) }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Delete chat", tint = palette.textMuted, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
            // Specular refractive right border of the drawer sheet
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                GlassGlintWhite.copy(alpha = 0.7f),
                                palette.accentBright.copy(alpha = 0.4f),
                                GlassGlintCyan.copy(alpha = 0.55f),
                                Color.White.copy(alpha = 0.2f),
                            )
                        )
                    )
            )
        }
    }
}

@Composable
private fun DrawerBadgeButton(
    icon: ImageVector,
    label: String,
    badge: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val palette = LocalUltronPalette.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .liquidGlassSurface(
                cornerRadius = 12.dp,
                fillColor = palette.cardFill,
                borderColor = palette.cardBorder,
                accentGlow = palette.accentBright,
                strokeWidth = 1.dp,
                showSpecularGlints = false,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, contentDescription = null, tint = UltronCyan, modifier = Modifier.size(16.dp))
        Text(label, color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(UltronRed)
                .padding(horizontal = 6.dp, vertical = 2.dp),
        ) {
            Text(badge, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun MemoryManagerDialog(
    memories: List<MemoryItemUi>,
    onDismiss: () -> Unit,
    onAdd: (String) -> Unit,
    onDelete: (Long) -> Unit,
) {
    var draft by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xEB0B1224),
        title = { Text("Long-Term Memory (${memories.size})", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = { Text("Add a fact or preference") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = {
                        if (draft.isNotBlank()) {
                            onAdd(draft)
                            draft = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Save Memory") }
                HorizontalDivider(color = Color(0x28FFFFFF))
                if (memories.isEmpty()) {
                    Text("No memories saved yet. Say 'Remember that...' in chat to save automatically!", color = TextMuted, fontSize = 12.sp)
                } else {
                    memories.take(10).forEach { m ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0x441B253E))
                                .border(0.8.dp, Color(0x33FFFFFF), RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(m.content, color = TextPrimary, fontSize = 13.sp)
                                Text(m.category, color = UltronCyan, fontSize = 10.sp)
                            }
                            IconButton(onClick = { onDelete(m.id) }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Delete memory", tint = TextMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

@Composable
fun ModulesRegistryDialog(
    modules: List<RegistryModule>,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xEB0B1224),
        title = { Text("Modules Registry (${modules.size})", color = TextPrimary) },
        text = {
            LazyColumn(
                modifier = Modifier.height(340.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(modules, key = { it.id }) { mod ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .liquidGlassSurface(
                                cornerRadius = 12.dp,
                                fillColor = Color(0x441A243C),
                                borderColor = Color(0x55FFFFFF),
                                accentGlow = UltronCyan,
                                strokeWidth = 0.9.dp,
                                showSpecularGlints = false,
                            )
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(mod.title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(
                                text = mod.status,
                                color = if (mod.requiresFirebase) WarningAmber else UltronEmerald,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Text(mod.description, color = TextSecondary, fontSize = 12.sp)
                        Text(mod.setupNotes, color = TextMuted, fontSize = 11.sp)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}
