package com.example

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.LanguageMode
import com.example.model.UltronTab
import com.example.service.UltronOverlayService
import com.example.ui.UltronViewModel
import com.example.ui.components.MemoryManagerDialog
import com.example.ui.components.ModulesRegistryDialog
import com.example.ui.components.UltronAmbientBackground
import com.example.ui.components.UltronBottomNavBar
import com.example.ui.components.UltronDrawerContent
import com.example.ui.components.UltronTopBar
import com.example.ui.components.liquidGlassSurface
import com.example.ui.screens.PhoneAppsScreen
import com.example.ui.screens.PhotoStudioScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.UltronChatScreen
import com.example.ui.screens.UltronLiveScreen
import com.example.ui.screens.VideoGeneratorScreen
import com.example.ui.theme.UltronRedBright
import com.example.ui.theme.UltronTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel: UltronViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI, ViewModels, or AI calls
        com.example.service.configureAppCheck(this, intent)

        // Allow ULTRON Assistant Orb to appear cleanly over the lock screen when woken
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }

        handleAssistOrOrbIntent(intent)

        setContent {
            UltronAppRoot(viewModel = viewModel)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleAssistOrOrbIntent(intent)
    }

    private fun handleAssistOrOrbIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_ASSIST ||
            intent?.getBooleanExtra(UltronOverlayService.EXTRA_WAKE_TRIGGER, false) == true
        ) {
            val transcript = intent.getStringExtra(UltronOverlayService.EXTRA_WAKE_TRANSCRIPT)
            viewModel.handleExternalWakeIntent(transcript)
        }
    }
}

@Composable
private fun UltronAppRoot(viewModel: UltronViewModel) {
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val languageMode by viewModel.languageMode.collectAsStateWithLifecycle()
    val autoSpeak by viewModel.autoSpeak.collectAsStateWithLifecycle()
    val showLiveCamera by viewModel.showLiveCamera.collectAsStateWithLifecycle()
    val isLiveCallActive by viewModel.isLiveCallActive.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val toast by viewModel.toast.collectAsStateWithLifecycle()
    val currentConvId by viewModel.currentConversationId.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val unlockRequestId by viewModel.unlockRequestId.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(unlockRequestId) {
        if (unlockRequestId > 0) {
            val activity = context as? Activity ?: return@LaunchedEffect
            val km = activity.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return@LaunchedEffect
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && km.isKeyguardLocked) {
                km.requestDismissKeyguard(
                    activity,
                    object : KeyguardManager.KeyguardDismissCallback() {
                        override fun onDismissSucceeded() {
                            viewModel.onDeviceUnlockedByUser()
                        }

                        override fun onDismissCancelled() {
                            viewModel.onDeviceUnlockCancelled()
                        }

                        override fun onDismissError() {
                            viewModel.onDeviceUnlockCancelled()
                        }
                    },
                )
            } else if (!km.isKeyguardLocked) {
                viewModel.onDeviceUnlockedByUser()
            }
        }
    }

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current

    var showMemoryDialog by remember { mutableStateOf(false) }
    var showModulesDialog by remember { mutableStateOf(false) }
    var showSettingsScreen by remember { mutableStateOf(false) }

    val isHi = languageMode == LanguageMode.HI
    val topBarTitle = when (activeTab) {
        UltronTab.ULTRON -> {
            conversations.firstOrNull { it.id == currentConvId }?.title
                ?: if (isHi) "नया संवाद..." else "New Conversation"
        }
        UltronTab.APPS -> if (isHi) "फ़ोन ऐप्स" else activeTab.title
        UltronTab.PHOTO_AI -> if (isHi) "आर्टिफ़िशियल AI" else activeTab.title
        UltronTab.VIDEO -> if (isHi) "ATN वीडियो जनरेटर" else activeTab.title
    }

    val showSpeaker = activeTab == UltronTab.ULTRON || activeTab == UltronTab.APPS

    UltronTheme(activeTab = activeTab, themeMode = themeMode) {
        if (isLiveCallActive || showLiveCamera) {
            UltronLiveScreen(
                viewModel = viewModel,
                initialCameraOn = showLiveCamera,
                onClose = {
                    viewModel.stopLiveCall()
                    viewModel.closeLiveCamera()
                },
            )
        } else if (showSettingsScreen) {
            UltronAmbientBackground {
                SettingsScreen(
                    viewModel = viewModel,
                    onClose = { showSettingsScreen = false },
                    onStartLive = {
                        showSettingsScreen = false
                        viewModel.selectTab(UltronTab.ULTRON)
                        viewModel.startLiveCall()
                    },
                    onOpenLiveCamera = {
                        showSettingsScreen = false
                        viewModel.openLiveCamera()
                    },
                )
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    UltronDrawerContent(
                        viewModel = viewModel,
                        onCloseDrawer = { scope.launch { drawerState.close() } },
                        onOpenSettings = { showSettingsScreen = true },
                        onOpenMemories = { showMemoryDialog = true },
                        onOpenModules = { showModulesDialog = true },
                    )
                },
            ) {
                UltronAmbientBackground {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            UltronTopBar(
                                title = topBarTitle,
                                languageMode = languageMode,
                                autoSpeak = autoSpeak,
                                showSpeakerButton = showSpeaker,
                                onMenuClick = { scope.launch { drawerState.open() } },
                                onLanguageChange = { viewModel.setLanguageMode(it) },
                                onToggleAutoSpeak = { viewModel.toggleAutoSpeak() },
                            )

                            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                when (activeTab) {
                                    UltronTab.ULTRON -> UltronChatScreen(
                                        viewModel = viewModel,
                                    )
                                    UltronTab.APPS -> PhoneAppsScreen(viewModel = viewModel)
                                    UltronTab.PHOTO_AI -> PhotoStudioScreen(viewModel = viewModel)
                                    UltronTab.VIDEO -> VideoGeneratorScreen(viewModel = viewModel)
                                }
                            }

                            UltronBottomNavBar(
                                activeTab = activeTab,
                                languageMode = languageMode,
                                onSelectTab = { tab ->
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.selectTab(tab)
                                },
                            )
                        }

                        // Floating Toast Banner
                        AnimatedVisibility(
                            visible = toast != null,
                            enter = fadeIn(),
                            exit = fadeOut(),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 112.dp, start = 24.dp, end = 24.dp),
                        ) {
                            toast?.let { t ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(16.dp))
                                        .liquidGlassSurface(
                                            cornerRadius = 16.dp,
                                            fillColor = if (t.isError) Color(0x99590A1E) else Color(0x990B152C),
                                            borderColor = if (t.isError) UltronRedBright else Color(0xCC5CEEFF),
                                            accentGlow = if (t.isError) UltronRedBright else Color(0xFF00A2FF),
                                            strokeWidth = 1.1.dp,
                                            showSpecularGlints = false,
                                        )
                                        .clickable { viewModel.dismissToast() }
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                ) {
                                    Text(
                                        text = t.message,
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showMemoryDialog) {
            MemoryManagerDialog(
                memories = memories,
                onDismiss = { showMemoryDialog = false },
                onAdd = { viewModel.addMemory(it) },
                onDelete = { viewModel.deleteMemory(it) },
            )
        }
        if (showModulesDialog) {
            ModulesRegistryDialog(
                modules = viewModel.registryModules,
                onDismiss = { showModulesDialog = false },
            )
        }
    }
}
