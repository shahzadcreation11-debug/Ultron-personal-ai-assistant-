package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Message
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.ConnectedAppUi
import com.example.model.QuickContactUi
import com.example.ui.UltronViewModel
import com.example.ui.components.GlassCard
import com.example.ui.components.liquidGlassSurface
import com.example.ui.theme.GlassGlintWhite
import com.example.ui.theme.LocalUltronPalette
import com.example.ui.theme.PlusJakartaSansFont
import com.example.ui.theme.UltronCyan
import com.example.ui.theme.UltronEmerald
import com.example.ui.theme.UltronRed
import com.example.ui.theme.UltronRedBright

@Composable
fun PhoneAppsScreen(viewModel: UltronViewModel) {
    val palette = LocalUltronPalette.current
    val apps by viewModel.connectedApps.collectAsStateWithLifecycle()
    val contacts by viewModel.contacts.collectAsStateWithLifecycle()
    val weather by viewModel.weather.collectAsStateWithLifecycle()
    val weatherLoading by viewModel.weatherLoading.collectAsStateWithLifecycle()
    val battery by viewModel.battery.collectAsStateWithLifecycle()
    val mediaVolume by viewModel.mediaVolume.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var showAddAppDialog by remember { mutableStateOf(false) }
    var contactName by remember { mutableStateOf("") }
    var contactPhone by remember { mutableStateOf("") }

    val coreApps = apps.filter { it.category != "Extra" && !it.isCustom }
    val coreConnectedCount = coreApps.count { it.isConnected }
    val filteredApps = apps.filter {
        searchQuery.isBlank() || it.name.contains(searchQuery, ignoreCase = true) ||
            it.category.contains(searchQuery, ignoreCase = true)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Hero Section matching Screenshot 1
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Smartphone,
                        contentDescription = null,
                        tint = UltronRedBright,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "PHONE APPS CONTROL CENTER",
                        color = if (palette.isDark) UltronCyan else Color(0xFF0077CC),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                    )
                }

                Text(
                    text = "Connect & Disconnect\nPhone Apps",
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.textPrimary,
                )

                Text(
                    text = "Flip any app switch ON to grant ULTRON quick-launch access for calling, messaging, searching, navigation, and media playback.",
                    color = palette.textSecondary,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                )

                Spacer(modifier = Modifier.height(2.dp))

                // Connect All / Disconnect All Liquid Glass buttons
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier
                            .testTag("connect_all_apps_button")
                            .clip(RoundedCornerShape(14.dp))
                            .liquidGlassSurface(
                                cornerRadius = 14.dp,
                                fillColor = if (palette.isDark) Color(0x660F2438) else Color(0xB8FFFFFF),
                                borderColor = Color(0x9938F0A8),
                                accentGlow = UltronEmerald,
                                strokeWidth = 1.1.dp,
                                showSpecularGlints = false,
                            )
                            .clickable { viewModel.setAllAppsConnected(true) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Outlined.PowerSettingsNew, contentDescription = null, tint = UltronEmerald, modifier = Modifier.size(18.dp))
                        Text("Connect All", color = palette.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    }

                    Row(
                        modifier = Modifier
                            .testTag("disconnect_all_apps_button")
                            .clip(RoundedCornerShape(14.dp))
                            .liquidGlassSurface(
                                cornerRadius = 14.dp,
                                fillColor = if (palette.isDark) Color(0x662F1220) else Color(0xB8FFEBEF),
                                borderColor = Color(0xAAFF4A6E),
                                accentGlow = UltronRedBright,
                                strokeWidth = 1.1.dp,
                                showSpecularGlints = false,
                            )
                            .clickable { viewModel.setAllAppsConnected(false) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Outlined.PowerSettingsNew, contentDescription = null, tint = UltronRedBright, modifier = Modifier.size(18.dp))
                        Text("Disconnect All", color = palette.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    }
                }

                // Connection status pill
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .liquidGlassSurface(
                            cornerRadius = 22.dp,
                            fillColor = if (palette.isDark) Color(0x52121D34) else Color(0xB8FFFFFF),
                            borderColor = palette.cardBorder,
                            accentGlow = UltronEmerald,
                            strokeWidth = 1.dp,
                            showSpecularGlints = false,
                        )
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = UltronEmerald,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "$coreConnectedCount of ${coreApps.size} phone apps connected to ULTRON",
                        color = palette.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                // Search bar + Glowing Lightning Red + Add App button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .liquidGlassSurface(
                                cornerRadius = 16.dp,
                                fillColor = if (palette.isDark) Color(0x660E1628) else Color(0xC2FFFFFF),
                                borderColor = palette.cardBorder,
                                accentGlow = UltronCyan,
                                strokeWidth = 1.dp,
                                showSpecularGlints = false,
                            )
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Search, contentDescription = null, tint = palette.textMuted, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (searchQuery.isEmpty()) {
                                Text("Search apps...", color = palette.textMuted, fontSize = 14.sp)
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                textStyle = TextStyle(color = palette.textPrimary, fontSize = 14.sp, fontFamily = PlusJakartaSansFont),
                                cursorBrush = SolidColor(UltronCyan),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("apps_search_input"),
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear search",
                                tint = palette.textMuted,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable { searchQuery = "" },
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .testTag("add_custom_app_button")
                            .clip(RoundedCornerShape(16.dp))
                            .background(Brush.horizontalGradient(listOf(UltronRed, UltronRedBright)))
                            .border(1.dp, GlassGlintWhite.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                            .clickable { showAddAppDialog = true }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Text("Add App", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
            }
        }

        // 2. Quick Contacts Liquid Glass Card matching Screenshot 1 (glowing blue + Save button!)
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 22,
                fillColor = palette.cardFill,
                borderColor = palette.cardBorder,
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            Icons.Outlined.PersonAdd,
                            contentDescription = null,
                            tint = if (palette.isDark) UltronCyan else Color(0xFF0077CC),
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = "Quick Contacts (Voice & WhatsApp Video Calls)",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.textPrimary,
                        )
                    }
                    Text(
                        text = "Say: \"Asad ko voice call lagao\" or \"WhatsApp video call\"",
                        color = palette.textSecondary,
                        fontSize = 13.sp,
                    )
                    OutlinedTextField(
                        value = contactName,
                        onValueChange = { contactName = it },
                        label = { Text("Contact name (e.g. Asad)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quick_contact_name_input"),
                    )
                    OutlinedTextField(
                        value = contactPhone,
                        onValueChange = { contactPhone = it },
                        label = { Text("Phone number (+91...)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quick_contact_phone_input"),
                    )
                    // Signature glowing Lightning Blue + Save button from Screenshot 1!
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_quick_contact_button")
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(Color(0xFF2896FF), Color(0xFF45C6FF), Color(0xFF1F7EFF))
                                )
                            )
                            .border(1.dp, GlassGlintWhite.copy(alpha = 0.78f), RoundedCornerShape(16.dp))
                            .clickable {
                                viewModel.addQuickContact(contactName, contactPhone)
                                contactName = ""
                                contactPhone = ""
                            }
                            .padding(vertical = 13.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(19.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }

                    contacts.forEach { contact ->
                        QuickContactRow(
                            contact = contact,
                            onCall = { viewModel.callContact(contact) },
                            onWhatsAppVoice = { viewModel.whatsAppContact(contact, false) },
                            onWhatsAppVideo = { viewModel.whatsAppContact(contact, true) },
                            onDelete = { viewModel.deleteQuickContact(contact.id) },
                        )
                    }
                }
            }
        }

        // 3. Neon 3D Pill App Cards matching Screenshots 2, 3, and 4!
        itemsIndexed(filteredApps, key = { _, app -> app.id }) { index, app ->
            NeonGlossyAppCard(
                app = app,
                isRedAccent = index % 2 == 0,
                onToggle = { viewModel.toggleApp(app.id, it) },
                onLaunch = { viewModel.launchApp(app) },
                onDelete = if (app.isCustom) ({ viewModel.deleteCustomApp(app.id) }) else null,
            )
        }

        // 4. Smart Cards & Device Controls (Live Weather, Battery, Volume, Panels)
        item {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "SMART CARDS & DEVICE CONTROLS",
                color = if (palette.isDark) UltronCyan else Color(0xFF0077CC),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlassCard(
                    modifier = Modifier.weight(1f),
                    cornerRadius = 18,
                    fillColor = if (palette.isDark) Color(0x5210243E) else Color(0xB8E6F4FF),
                    borderColor = Color(0x8838C4FF),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.Cloud, contentDescription = null, tint = UltronCyan, modifier = Modifier.size(20.dp))
                            IconButton(
                                onClick = { viewModel.refreshWeather() },
                                modifier = Modifier.testTag("refresh_weather_button"),
                            ) {
                                Icon(Icons.Outlined.Refresh, contentDescription = "Refresh weather", tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                        if (weather != null) {
                            Text("${weather!!.temperatureC}°C", style = MaterialTheme.typography.headlineSmall, color = palette.textPrimary)
                            Text(weather!!.condition, color = palette.textSecondary, fontSize = 12.sp)
                            Text("${weather!!.city} · Wind ${weather!!.windKmh} km/h", color = palette.textMuted, fontSize = 11.sp)
                        } else {
                            Text(if (weatherLoading) "Loading..." else "Offline", color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
                            Text("Open-Meteo Live Weather", color = palette.textMuted, fontSize = 11.sp)
                        }
                    }
                }

                GlassCard(
                    modifier = Modifier.weight(1f),
                    cornerRadius = 18,
                    fillColor = if (palette.isDark) Color(0x52102E24) else Color(0xB8E4FCEB),
                    borderColor = Color(0x8828E082),
                    onClick = { viewModel.refreshBattery() },
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            Icons.Outlined.BatteryChargingFull,
                            contentDescription = null,
                            tint = UltronEmerald,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("${battery.levelPercent}%", style = MaterialTheme.typography.headlineSmall, color = palette.textPrimary)
                        Text(battery.statusText, color = palette.textSecondary, fontSize = 12.sp)
                        Text("${battery.temperatureC}°C device temp", color = palette.textMuted, fontSize = 11.sp)
                    }
                }
            }
        }

        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18,
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.VolumeUp, contentDescription = null, tint = UltronCyan, modifier = Modifier.size(18.dp))
                        Text("Media Volume", color = palette.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Spacer(modifier = Modifier.weight(1f))
                        Text("${(mediaVolume * 100).toInt()}%", color = palette.textSecondary, fontSize = 13.sp)
                    }
                    Slider(
                        value = mediaVolume,
                        onValueChange = { viewModel.updateMediaVolume(it) },
                        colors = SliderDefaults.colors(thumbColor = UltronCyan, activeTrackColor = UltronCyan),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        QuickPanelChip(
                            icon = Icons.Outlined.Wifi,
                            label = "Wi-Fi",
                            modifier = Modifier.weight(1f),
                            onClick = { viewModel.deviceController.openSystemPanel("wifi") },
                        )
                        QuickPanelChip(
                            icon = Icons.Outlined.Bluetooth,
                            label = "Bluetooth",
                            modifier = Modifier.weight(1f),
                            onClick = { viewModel.deviceController.openSystemPanel("bluetooth") },
                        )
                        QuickPanelChip(
                            icon = Icons.Outlined.Timer,
                            label = "5m Timer",
                            modifier = Modifier.weight(1f),
                            onClick = {
                                viewModel.deviceController.setSystemTimer(5)
                                    .onSuccess { viewModel.showToast(it) }
                                    .onFailure { viewModel.showToast("No timer app found", isError = true) }
                            },
                        )
                        QuickPanelChip(
                            icon = Icons.Outlined.Alarm,
                            label = "7 AM",
                            modifier = Modifier.weight(1f),
                            onClick = {
                                viewModel.deviceController.setSystemAlarm(7, 0)
                                    .onSuccess { viewModel.showToast(it) }
                                    .onFailure { viewModel.showToast("No clock app found", isError = true) }
                            },
                        )
                    }
                }
            }
        }

        // 5. Bottom Info Card matching Screenshot 4!
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 22,
                fillColor = palette.cardFill,
                borderColor = palette.cardBorder,
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "How Phone Apps Access Works",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                    )
                    Text(
                        text = "When you switch an app ON, ULTRON immediately unlocks direct Call, WhatsApp, SMS, YouTube, Spotify, Google Search, Email, and Maps action launchers from your voice or chat commands. For hands-free multi-step auto-taps inside any app, turn on Accessibility inside Menu → Settings → Hands-Free Setup.",
                        color = palette.textSecondary,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(14.dp)) }
    }

    if (showAddAppDialog) {
        AddCustomAppDialog(
            onDismiss = { showAddAppDialog = false },
            onAdd = { name, pkg, url ->
                viewModel.addCustomApp(name, pkg, url)
                showAddAppDialog = false
            },
        )
    }
}

/**
 * Signature Neon Pill Card matching Screenshots 2, 3 & 4:
 * Alternating Lightning Red→Cyan / Blue→Cyan capsule rim, vibrant app icon badge,
 * vertical hairline divider, crisp title + short description, giant 3D metallic green ON/OFF switch,
 * and "Connected to ULTRON" + "Try command ↗" row underneath.
 */
@Composable
private fun NeonGlossyAppCard(
    app: ConnectedAppUi,
    isRedAccent: Boolean,
    onToggle: (Boolean) -> Unit,
    onLaunch: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val palette = LocalUltronPalette.current
    val rimStart = if (isRedAccent) Color(0xFFFF1A53) else Color(0xFF0088FF)
    val rimEnd = if (isRedAccent) Color(0xFF00D4FF) else Color(0xFF00F0FF)
    val capsuleFill = if (palette.isDark) Color(0xD9050B16) else Color(0xD9FFFFFF)
    val dividerColor = if (palette.isDark) Color(0x66DCEEFF) else Color(0x440A1224)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Outer glowing neon pill container
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    val cr = CornerRadius(size.height / 2f, size.height / 2f)
                    if (app.isConnected) {
                        // Soft electric outer halo around the pill
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(rimStart.copy(alpha = 0.28f), rimEnd.copy(alpha = 0.28f))
                            ),
                            topLeft = Offset(-4.dp.toPx(), -3.dp.toPx()),
                            size = Size(size.width + 8.dp.toPx(), size.height + 6.dp.toPx()),
                            cornerRadius = cr,
                        )
                    }
                }
                .clip(RoundedCornerShape(46.dp))
                .background(capsuleFill)
                .border(
                    width = 2.dp,
                    brush = if (app.isConnected) {
                        Brush.horizontalGradient(listOf(rimStart, rimEnd))
                    } else {
                        Brush.horizontalGradient(listOf(Color(0x558899B5), Color(0x558899B5)))
                    },
                    shape = RoundedCornerShape(46.dp),
                )
                .clickable(onClick = onLaunch)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Authentic vibrant App Icon Badge
                AppBrandBadge(iconKey = app.iconKey)

                Spacer(modifier = Modifier.width(10.dp))

                // Crisp vertical hairline divider matching Screenshots 2–4
                Box(
                    modifier = Modifier
                        .width(1.2.dp)
                        .height(34.dp)
                        .background(dividerColor)
                )

                Spacer(modifier = Modifier.width(10.dp))

                // App Name + concise subtitle (sized to avoid harsh truncation)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.name,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = appSubtitleFor(app.iconKey, app.category),
                        color = palette.textMuted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (onDelete != null) {
                    IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                        Icon(
                            Icons.Outlined.Delete,
                            contentDescription = "Remove ${app.name}",
                            tint = palette.textMuted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                // Giant 3D Metallic Glossy Green ON / OFF Switch
                GlossyMetallicToggleSwitch(
                    checked = app.isConnected,
                    onCheckedChange = onToggle,
                    modifier = Modifier.testTag("app_switch_${app.id}"),
                )
            }
        }

        // Status + "Try command ↗" footer row underneath each pill matching Screenshots 2–4
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (app.isConnected) UltronEmerald else palette.textMuted)
                )
                Text(
                    text = if (app.isConnected) {
                        "Connected to ULTRON — ready for voice or chat commands"
                    } else {
                        "Disconnected — flip switch ON to connect"
                    },
                    color = if (app.isConnected) {
                        if (palette.isDark) Color(0xFF7BFFB8) else Color(0xFF0A7D43)
                    } else {
                        palette.textMuted
                    },
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    maxLines = 2,
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onLaunch)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "Try command",
                    color = if (palette.isDark) Color(0xFF8BD3FF) else Color(0xFF006ACC),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Icon(
                    imageVector = Icons.Outlined.OpenInNew,
                    contentDescription = "Open ${app.name}",
                    tint = if (palette.isDark) Color(0xFF8BD3FF) else Color(0xFF006ACC),
                    modifier = Modifier.size(13.dp),
                )
            }
        }
    }
}

/**
 * Custom 3D metallic glossy pill toggle switch matching Screenshots 2, 3, and 4:
 * Bright emerald-lime gradient track, crisp specular rim bevel, bold "ON"/"OFF" label,
 * and shiny metallic-ringed 3D sphere thumb.
 */
@Composable
private fun GlossyMetallicToggleSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val trackW = 104.dp
    val trackH = 48.dp
    val thumbSize = 38.dp
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) (trackW - thumbSize - 5.dp) else 5.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "switch_thumb",
    )
    val trackTopColor by animateColorAsState(
        targetValue = if (checked) Color(0xFF0D9421) else Color(0xFF1F283B),
        animationSpec = tween(220),
        label = "track_top",
    )
    val trackBotColor by animateColorAsState(
        targetValue = if (checked) Color(0xFF39F247) else Color(0xFF34415A),
        animationSpec = tween(220),
        label = "track_bot",
    )

    Box(
        modifier = modifier
            .size(width = trackW, height = trackH)
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.verticalGradient(listOf(trackTopColor, trackBotColor))
            )
            .border(
                width = 2.dp,
                brush = Brush.verticalGradient(
                    colors = if (checked) {
                        listOf(Color(0xFFCEFFD0), Color(0xFF7BFF89), Color(0xFFE8FFEA))
                    } else {
                        listOf(Color(0x99FFFFFF), Color(0x448899B5), Color(0x77FFFFFF))
                    }
                ),
                shape = RoundedCornerShape(24.dp),
            )
            .clickable { onCheckedChange(!checked) },
        contentAlignment = Alignment.CenterStart,
    ) {
        // Glossy inner top highlight streak
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(horizontal = 12.dp, vertical = 3.dp)
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = if (checked) 0.40f else 0.22f), Color.Transparent)
                    )
                )
        )

        // ON / OFF Label
        Text(
            text = if (checked) "ON" else "OFF",
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.6.sp,
            modifier = Modifier
                .align(if (checked) Alignment.CenterStart else Alignment.CenterEnd)
                .padding(
                    start = if (checked) 16.dp else 0.dp,
                    end = if (checked) 0.dp else 14.dp,
                ),
        )

        // 3D Glossy Metallic-Ringed Sphere Thumb
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(thumbSize)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(Color(0xFFF5FFF6), Color(0xFFB5BFC9), Color(0xFF7E8B97))
                    )
                )
                .padding(3.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = if (checked) {
                            listOf(Color(0xFFA6FF9E), Color(0xFF3EF23B), Color(0xFF0A8F1A))
                        } else {
                            listOf(Color(0xFFE4ECF8), Color(0xFF98A9C2), Color(0xFF54637B))
                        },
                        center = Offset(24f, 18f),
                        radius = 48f,
                    )
                ),
        )
    }
}

/**
 * Crisp authentic vector-drawn app icon badges matching Screenshots 2, 3, and 4.
 */
@Composable
private fun AppBrandBadge(iconKey: String) {
    val badgeSize = 46.dp
    when (iconKey) {
        "youtube" -> Box(
            modifier = Modifier
                .size(width = badgeSize, height = 34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFFFF0000)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
        }
        "phone" -> Box(
            modifier = Modifier
                .size(badgeSize)
                .clip(CircleShape)
                .background(Color(0xFF15C83B)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Call, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
        }
        "google" -> Box(
            modifier = Modifier
                .size(badgeSize)
                .clip(CircleShape)
                .background(Color.White),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.size(26.dp)) {
                val stroke = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Butt)
                val pad = 2.dp.toPx()
                val arcSize = Size(size.width - pad * 2, size.height - pad * 2)
                drawArc(Color(0xFF4285F4), -15f, 95f, false, Offset(pad, pad), arcSize, style = stroke)
                drawArc(Color(0xFF34A853), 80f, 80f, false, Offset(pad, pad), arcSize, style = stroke)
                drawArc(Color(0xFFFBBC05), 160f, 70f, false, Offset(pad, pad), arcSize, style = stroke)
                drawArc(Color(0xFFEA4335), 230f, 115f, false, Offset(pad, pad), arcSize, style = stroke)
                drawLine(
                    color = Color(0xFF4285F4),
                    start = Offset(size.width * 0.50f, size.height * 0.50f),
                    end = Offset(size.width - pad, size.height * 0.50f),
                    strokeWidth = 5.dp.toPx(),
                )
            }
        }
        "whatsapp" -> Box(
            modifier = Modifier
                .size(badgeSize)
                .clip(CircleShape)
                .background(Color(0xFF1AD14B)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.ChatBubble, contentDescription = null, tint = Color.White, modifier = Modifier.size(23.dp))
        }
        "sms" -> Box(
            modifier = Modifier
                .size(badgeSize)
                .clip(CircleShape)
                .background(Color(0xFF2196F3)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Message, contentDescription = null, tint = Color.White, modifier = Modifier.size(23.dp))
        }
        "spotify" -> Box(
            modifier = Modifier
                .size(badgeSize)
                .clip(CircleShape)
                .background(Color(0xFF1DB954)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.MusicNote, contentDescription = null, tint = Color(0xFF0A140D), modifier = Modifier.size(25.dp))
        }
        "gmail" -> Box(
            modifier = Modifier
                .size(badgeSize)
                .clip(RoundedCornerShape(13.dp))
                .background(
                    Brush.linearGradient(listOf(Color(0xFFFFB72B), Color(0xFFFF6E2E), Color(0xFF4285F4)))
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Email, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
        }
        "maps" -> Box(
            modifier = Modifier
                .size(badgeSize)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(listOf(Color(0xFF56CCF2), Color(0xFFB580FF)))
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
        }
        "instagram" -> Box(
            modifier = Modifier
                .size(badgeSize)
                .clip(RoundedCornerShape(13.dp))
                .background(
                    Brush.linearGradient(listOf(Color(0xFF833AB4), Color(0xFFFD1D1D), Color(0xFFFCB045)))
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.CameraAlt, contentDescription = null, tint = Color.White, modifier = Modifier.size(25.dp))
        }
        "music" -> Box(
            modifier = Modifier
                .size(badgeSize)
                .clip(CircleShape)
                .background(Color(0xFFFF0033)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.MusicNote, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
        }
        else -> Box(
            modifier = Modifier
                .size(badgeSize)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(UltronRed, UltronCyan))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Smartphone, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
    }
}

private fun appSubtitleFor(iconKey: String, category: String): String = when (iconKey) {
    "youtube" -> "Search videos"
    "phone" -> "Dial phone"
    "google" -> "Web search"
    "whatsapp" -> "Send messages"
    "sms" -> "Send SMS text"
    "spotify" -> "Play songs"
    "gmail" -> "Compose email"
    "maps" -> "Search places"
    "instagram" -> "Open profile"
    "music" -> "Stream music"
    else -> category
}

@Composable
private fun QuickContactRow(
    contact: QuickContactUi,
    onCall: () -> Unit,
    onWhatsAppVoice: () -> Unit,
    onWhatsAppVideo: () -> Unit,
    onDelete: () -> Unit,
) {
    val palette = LocalUltronPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.chipFill)
            .border(0.8.dp, palette.cardBorder.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(contact.name, color = palette.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(contact.phone, color = palette.textMuted, fontSize = 12.sp)
        }
        IconButton(onClick = onCall) {
            Icon(Icons.Outlined.Call, contentDescription = "Voice call ${contact.name}", tint = UltronEmerald, modifier = Modifier.size(20.dp))
        }
        IconButton(onClick = onWhatsAppVoice) {
            Icon(Icons.Outlined.Message, contentDescription = "WhatsApp voice ${contact.name}", tint = UltronCyan, modifier = Modifier.size(20.dp))
        }
        IconButton(onClick = onWhatsAppVideo) {
            Icon(Icons.Outlined.Videocam, contentDescription = "WhatsApp video ${contact.name}", tint = Color(0xFF42E85A), modifier = Modifier.size(20.dp))
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Outlined.Delete, contentDescription = "Delete ${contact.name}", tint = palette.textMuted, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun QuickPanelChip(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val palette = LocalUltronPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(palette.chipFill)
            .border(1.dp, palette.cardBorder.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, contentDescription = label, tint = palette.textPrimary, modifier = Modifier.size(18.dp))
        Text(label, color = palette.textSecondary, fontSize = 10.sp, maxLines = 1)
    }
}

@Composable
private fun AddCustomAppDialog(
    onDismiss: () -> Unit,
    onAdd: (name: String, pkg: String, url: String) -> Unit,
) {
    val palette = LocalUltronPalette.current
    var name by remember { mutableStateOf("") }
    var pkg by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.dialogBg,
        title = { Text("Add Custom App", color = palette.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("App Name") }, singleLine = true)
                OutlinedTextField(value = pkg, onValueChange = { pkg = it }, label = { Text("Package Name (optional)") }, singleLine = true)
                OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("Fallback URL (optional)") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(onClick = { if (name.isNotBlank()) onAdd(name, pkg, url) }) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
