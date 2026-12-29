package com.example.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.Network
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import com.example.data.AiRepository
import com.example.data.FirebaseAiRepository
import com.example.data.UltronDatabase
import com.example.data.UltronLocalRepository
import com.example.data.WeatherRepository
import com.example.model.AppThemeMode
import com.example.model.BatterySnapshot
import com.example.model.ChatMessageUi
import com.example.model.ConnectedAppUi
import com.example.model.ConversationUi
import com.example.model.LanguageMode
import com.example.model.MemoryItemUi
import com.example.model.MessageRole
import com.example.model.OrbState
import com.example.model.PhotoMessageUi
import com.example.model.QuickContactUi
import com.example.model.RegistryModule
import com.example.model.UltronTab
import com.example.model.UltronToast
import com.example.model.VideoPlanResult
import com.example.model.VideoSettings
import com.example.model.VoicePersona
import com.example.model.WeatherSnapshot
import com.example.service.ParsedVoiceCommand
import com.example.service.UltronCommandRouter
import com.example.service.UltronDeviceController
import com.example.service.UltronOverlayService
import com.example.service.UltronVoiceEngine
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class UltronViewModel(application: Application) : AndroidViewModel(application) {

    private val db = Room.databaseBuilder(
        application.applicationContext,
        UltronDatabase::class.java,
        "ultron_local.db",
    ).fallbackToDestructiveMigration().build()

    private val localRepo = UltronLocalRepository(db.dao())
    private val aiRepo: AiRepository = FirebaseAiRepository()
    private val weatherRepo = WeatherRepository()
    val deviceController = UltronDeviceController(application.applicationContext)
    val voiceEngine = UltronVoiceEngine(application.applicationContext)

    val isLiveGeminiConnected: Boolean = aiRepo.isLiveGeminiConnected

    private val _activeTab = MutableStateFlow(UltronTab.ULTRON)
    val activeTab: StateFlow<UltronTab> = _activeTab.asStateFlow()

    private val prefs = application.getSharedPreferences("ultron_prefs", Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(
        runCatching {
            AppThemeMode.valueOf(prefs.getString("theme_mode", AppThemeMode.DARK.name) ?: AppThemeMode.DARK.name)
        }.getOrDefault(AppThemeMode.DARK)
    )
    val themeMode: StateFlow<AppThemeMode> = _themeMode.asStateFlow()

    private val _languageMode = MutableStateFlow(LanguageMode.AUTO)
    val languageMode: StateFlow<LanguageMode> = _languageMode.asStateFlow()

    fun setThemeMode(mode: AppThemeMode) {
        _themeMode.value = mode
        prefs.edit().putString("theme_mode", mode.name).apply()
        showToast("Theme: ${mode.label}")
    }

    private val _autoSpeak = MutableStateFlow(true)
    val autoSpeak: StateFlow<Boolean> = _autoSpeak.asStateFlow()

    private val _voicePersona = MutableStateFlow(VoicePersona.CHARON)
    val voicePersona: StateFlow<VoicePersona> = _voicePersona.asStateFlow()

    private val _orbState = MutableStateFlow(OrbState.SLEEPING)
    val orbState: StateFlow<OrbState> = _orbState.asStateFlow()

    private val _wakeWordEnabled = MutableStateFlow(false)
    val wakeWordEnabled: StateFlow<Boolean> = _wakeWordEnabled.asStateFlow()

    private val _powerHomeModeEnabled = MutableStateFlow(false)
    val powerHomeModeEnabled: StateFlow<Boolean> = _powerHomeModeEnabled.asStateFlow()

    private val _floatingOrbEnabled = MutableStateFlow(false)
    val floatingOrbEnabled: StateFlow<Boolean> = _floatingOrbEnabled.asStateFlow()

    private val _bgMicEnabled = MutableStateFlow(false)
    val bgMicEnabled: StateFlow<Boolean> = _bgMicEnabled.asStateFlow()

    private val _isLiveCallActive = MutableStateFlow(false)
    val isLiveCallActive: StateFlow<Boolean> = _isLiveCallActive.asStateFlow()

    private val _showLiveCamera = MutableStateFlow(false)
    val showLiveCamera: StateFlow<Boolean> = _showLiveCamera.asStateFlow()

    private val _isLiveMicMuted = MutableStateFlow(false)
    val isLiveMicMuted: StateFlow<Boolean> = _isLiveMicMuted.asStateFlow()

    private val _lockScreenAssistEnabled = MutableStateFlow(
        prefs.getBoolean("lock_screen_assist_enabled", true)
    )
    val lockScreenAssistEnabled: StateFlow<Boolean> = _lockScreenAssistEnabled.asStateFlow()

    private val _unlockRequestId = MutableStateFlow(0)
    val unlockRequestId: StateFlow<Int> = _unlockRequestId.asStateFlow()

    private var pendingUnlockCommand: ParsedVoiceCommand? = null
    private var pendingUnlockConvId: Long? = null

    fun toggleLockScreenAssist() {
        val next = !_lockScreenAssistEnabled.value
        _lockScreenAssistEnabled.value = next
        prefs.edit().putBoolean("lock_screen_assist_enabled", next).apply()
        showToast(
            if (next) "Lock-screen smart command queue ON" else "Lock-screen command queue OFF"
        )
    }

    private fun requiresDeviceUnlock(command: ParsedVoiceCommand): Boolean = when (command) {
        is ParsedVoiceCommand.WakeOnly,
        is ParsedVoiceCommand.ShowWeather,
        is ParsedVoiceCommand.ShowBattery,
        is ParsedVoiceCommand.CallControl -> false
        else -> true
    }

    fun onDeviceUnlockedByUser() {
        val cmd = pendingUnlockCommand ?: return
        val convId = pendingUnlockConvId
        pendingUnlockCommand = null
        pendingUnlockConvId = null
        viewModelScope.launch {
            val actionReply = executeParsedCommand(cmd)
            if (convId != null) {
                localRepo.addMessage(
                    conversationId = convId,
                    role = MessageRole.SYSTEM_ACTION,
                    text = actionReply,
                )
            }
            if (_autoSpeak.value) {
                voiceEngine.speak(actionReply, _voicePersona.value, _languageMode.value)
            }
        }
    }

    fun onDeviceUnlockCancelled() {
        if (pendingUnlockCommand != null) {
            pendingUnlockCommand = null
            pendingUnlockConvId = null
            showToast("Unlock cancelled — task paused")
        }
    }

    private val _currentConversationId = MutableStateFlow<Long?>(null)
    val currentConversationId: StateFlow<Long?> = _currentConversationId.asStateFlow()

    private val _isStreamingReply = MutableStateFlow(false)
    val isStreamingReply: StateFlow<Boolean> = _isStreamingReply.asStateFlow()

    private val _pendingAttachmentUri = MutableStateFlow<String?>(null)
    val pendingAttachmentUri: StateFlow<String?> = _pendingAttachmentUri.asStateFlow()

    private val _pendingAttachmentName = MutableStateFlow<String?>(null)
    val pendingAttachmentName: StateFlow<String?> = _pendingAttachmentName.asStateFlow()

    private val _isOnline = MutableStateFlow(deviceController.isOnline())
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val _weather = MutableStateFlow<WeatherSnapshot?>(null)
    val weather: StateFlow<WeatherSnapshot?> = _weather.asStateFlow()

    private val _weatherLoading = MutableStateFlow(false)
    val weatherLoading: StateFlow<Boolean> = _weatherLoading.asStateFlow()

    private val _battery = MutableStateFlow(deviceController.getBatterySnapshot())
    val battery: StateFlow<BatterySnapshot> = _battery.asStateFlow()

    private val _mediaVolume = MutableStateFlow(deviceController.getMediaVolumeFraction())
    val mediaVolume: StateFlow<Float> = _mediaVolume.asStateFlow()

    // Photo AI Studio State
    private val _photoMessages = MutableStateFlow<List<PhotoMessageUi>>(emptyList())
    val photoMessages: StateFlow<List<PhotoMessageUi>> = _photoMessages.asStateFlow()

    private val _photoReferenceUri = MutableStateFlow<String?>(null)
    val photoReferenceUri: StateFlow<String?> = _photoReferenceUri.asStateFlow()

    private val _photoProcessing = MutableStateFlow(false)
    val photoProcessing: StateFlow<Boolean> = _photoProcessing.asStateFlow()

    // ATN Video Generator State
    private val _videoSettings = MutableStateFlow(VideoSettings())
    val videoSettings: StateFlow<VideoSettings> = _videoSettings.asStateFlow()

    private val _videoPlan = MutableStateFlow<VideoPlanResult?>(null)
    val videoPlan: StateFlow<VideoPlanResult?> = _videoPlan.asStateFlow()

    private val _videoGenerating = MutableStateFlow(false)
    val videoGenerating: StateFlow<Boolean> = _videoGenerating.asStateFlow()

    private val _videoReferenceUri = MutableStateFlow<String?>(null)
    val videoReferenceUri: StateFlow<String?> = _videoReferenceUri.asStateFlow()

    private val _toast = MutableStateFlow<UltronToast?>(null)
    val toast: StateFlow<UltronToast?> = _toast.asStateFlow()

    val conversations: StateFlow<List<ConversationUi>> = localRepo.conversations
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val currentMessages: StateFlow<List<ChatMessageUi>> = _currentConversationId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else localRepo.observeMessages(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val memories: StateFlow<List<MemoryItemUi>> = localRepo.memories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val contacts: StateFlow<List<QuickContactUi>> = localRepo.contacts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val connectedApps: StateFlow<List<ConnectedAppUi>> = localRepo.apps
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val registryModules: List<RegistryModule> = listOf(
        RegistryModule(
            id = "core_ai",
            title = "Core Intelligence",
            description = "Live Gemini AI Logic streaming, bilingual chat, multimodal vision, and markdown rendering.",
            status = "Active (Live Gemini)",
            requiresFirebase = false,
            setupNotes = "Connected via Firebase AI Logic (gemini-3.5-flash-lite + gemini-4-hydrogen failover) with App Check.",
        ),
        RegistryModule(
            id = "voice_engine",
            title = "Voice Engine",
            description = "Android TextToSpeech (5 personas) + SpeechRecognizer bilingual mic input.",
            status = "Active (Native)",
            requiresFirebase = false,
            setupNotes = "Works directly offline/online using Android SpeechRecognizer and TextToSpeech with auto Hindi/English switching.",
        ),
        RegistryModule(
            id = "memory_engine",
            title = "Memory Engine",
            description = "Automatic preference/name extraction persisted locally in Room database.",
            status = "Active (Local Room)",
            requiresFirebase = false,
            setupNotes = "Say 'Remember that...' or 'Mera naam...' to save facts automatically into your Memory Manager.",
        ),
        RegistryModule(
            id = "device_control",
            title = "Android Device Control",
            description = "Native Android device control intents and AccessibilityService automation.",
            status = "Active (Intents)",
            requiresFirebase = false,
            setupNotes = "Launches connected apps, calls, SMS, alarms, timers, battery info, volume, Wi-Fi/Bluetooth panels, and floating orb overlay.",
        ),
        RegistryModule(
            id = "youtube",
            title = "YouTube Search & Playback",
            description = "Connect YouTube Data API v3 or use native Android YouTube launch intents.",
            status = "Active (Native Intent)",
            requiresFirebase = false,
            setupNotes = "Voice commands like 'YouTube open karke Techno Gemarz ki video lagao' launch YouTube search directly.",
        ),
        RegistryModule(
            id = "messaging",
            title = "Messaging (WhatsApp)",
            description = "Direct WhatsApp chats and voice/video launch intents by contact name.",
            status = "Active (Intent)",
            requiresFirebase = false,
            setupNotes = "Save contacts inside Quick Contacts on the Apps tab for instant one-tap or voice triggers.",
        ),
        RegistryModule(
            id = "email",
            title = "Email (Gmail)",
            description = "Quick launch Gmail app or web inbox from Connected Apps.",
            status = "Active (Intent)",
            requiresFirebase = false,
            setupNotes = "Enable Gmail switch in Phone Apps Control Center for quick-launch access.",
        ),
    )

    private var streamJob: Job? = null
    private var toastJob: Job? = null
    private var liveRestartJob: Job? = null
    private var consecutiveNoSpeechCount = 0
    private var liveVisionFrameProvider: (() -> Bitmap?)? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    init {
        viewModelScope.launch {
            localRepo.ensureDefaultAppsSeeded()
            refreshWeather()
        }
        observeVoiceStates()
        registerConnectivityWatcher()
    }

    private fun observeVoiceStates() {
        viewModelScope.launch {
            voiceEngine.isSpeaking.collect { speaking ->
                if (speaking) {
                    _orbState.value = OrbState.SPEAKING
                } else if (_orbState.value == OrbState.SPEAKING) {
                    _orbState.value = if (_wakeWordEnabled.value) OrbState.WAKE_LISTENING else OrbState.SLEEPING
                }
            }
        }
        viewModelScope.launch {
            voiceEngine.isListening.collect { listening ->
                if (listening) {
                    _orbState.value = OrbState.COMMAND_LISTENING
                } else if (_orbState.value == OrbState.COMMAND_LISTENING && !_isStreamingReply.value) {
                    _orbState.value = if (_wakeWordEnabled.value) OrbState.WAKE_LISTENING else OrbState.SLEEPING
                }
            }
        }
    }

    private fun isLiveSessionOpen(): Boolean = _isLiveCallActive.value || _showLiveCamera.value

    fun setLiveVisionFrameProvider(provider: (() -> Bitmap?)?) {
        liveVisionFrameProvider = provider
    }

    private fun scheduleLiveRestart(delayMs: Long = 550L) {
        if (!isLiveSessionOpen() || _isLiveMicMuted.value || _isStreamingReply.value) return
        if (!deviceController.hasRecordAudioPermission()) return
        if (consecutiveNoSpeechCount >= 3) {
            // Pause calmly after 3 silent/failed attempts so we don't spin endlessly on a mic-less emulator
            return
        }
        liveRestartJob?.cancel()
        liveRestartJob = viewModelScope.launch {
            delay(delayMs)
            if (isLiveSessionOpen() && !_isLiveMicMuted.value && !_isStreamingReply.value &&
                !voiceEngine.isSpeaking.value && !voiceEngine.isListening.value
            ) {
                startVoiceInput()
            }
        }
    }

    fun ensureLiveListeningStarted() {
        if (!isLiveSessionOpen() || _isLiveMicMuted.value) return
        if (!deviceController.hasRecordAudioPermission()) return
        if (voiceEngine.isListening.value || voiceEngine.isSpeaking.value || _isStreamingReply.value) return
        consecutiveNoSpeechCount = 0
        startVoiceInput()
    }

    fun toggleLiveMicMute(hasMicPermission: Boolean, requestMicPermission: () -> Unit) {
        if (!hasMicPermission) {
            requestMicPermission()
            return
        }
        if (voiceEngine.isListening.value || (!_isLiveMicMuted.value && liveRestartJob?.isActive == true)) {
            _isLiveMicMuted.value = true
            liveRestartJob?.cancel()
            voiceEngine.stopListening()
            voiceEngine.clearMicError()
            _orbState.value = OrbState.SLEEPING
        } else {
            _isLiveMicMuted.value = false
            consecutiveNoSpeechCount = 0
            voiceEngine.clearMicError()
            startVoiceInput()
        }
    }

    private fun registerConnectivityWatcher() {
        val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                _isOnline.value = true
            }

            override fun onLost(network: Network) {
                _isOnline.value = false
            }
        }
        networkCallback = cb
        runCatching { cm.registerDefaultNetworkCallback(cb) }
    }

    fun showToast(message: String, isError: Boolean = false) {
        toastJob?.cancel()
        _toast.value = UltronToast(message, isError)
        toastJob = viewModelScope.launch {
            delay(2800L)
            _toast.value = null
        }
    }

    fun dismissToast() {
        _toast.value = null
    }

    fun selectTab(tab: UltronTab) {
        _activeTab.value = tab
        if (tab == UltronTab.APPS) {
            refreshBattery()
            refreshVolume()
        }
    }

    fun setLanguageMode(mode: LanguageMode) {
        _languageMode.value = mode
        showToast("Language mode: ${mode.label}")
    }

    fun toggleAutoSpeak() {
        val next = !_autoSpeak.value
        _autoSpeak.value = next
        if (!next) voiceEngine.stopSpeaking()
        showToast(if (next) "Auto-Speak ON" else "Auto-Speak OFF")
    }

    fun setVoicePersona(persona: VoicePersona) {
        _voicePersona.value = persona
        voiceEngine.speak("Voice switched to ${persona.displayName}", persona, _languageMode.value)
    }

    fun toggleWakeWord() {
        val next = !_wakeWordEnabled.value
        _wakeWordEnabled.value = next
        _orbState.value = if (next) OrbState.WAKE_LISTENING else OrbState.SLEEPING
        val ctx = getApplication<Application>()
        if (next) {
            if (deviceController.hasRecordAudioPermission() && deviceController.canDrawOverlays()) {
                val intent = Intent(ctx, UltronOverlayService::class.java).apply {
                    action = UltronOverlayService.ACTION_ENABLE_WAKE_LOOP
                }
                runCatching { ContextCompat.startForegroundService(ctx, intent) }
            }
            showToast("Wake Word ON — Say \"ULTRON\" → \"जी, कहिए बॉस\"")
        } else {
            val intent = Intent(ctx, UltronOverlayService::class.java).apply {
                action = UltronOverlayService.ACTION_DISABLE_WAKE_LOOP
            }
            runCatching { ctx.startService(intent) }
            showToast("Wake Word Mode OFF")
        }
    }

    fun togglePowerHomeMode() {
        val next = !_powerHomeModeEnabled.value
        _powerHomeModeEnabled.value = next
        if (next) {
            showToast("Power/Home Assist ('जी बॉस') ON — tap ⚡ जी बॉस anytime")
            voiceEngine.speak("जी बॉस", _voicePersona.value, LanguageMode.HI) {
                if (deviceController.hasRecordAudioPermission()) startVoiceInput()
            }
            _orbState.value = OrbState.WAKE_DETECTED
        } else {
            showToast("Power/Home greeting mode OFF")
        }
    }

    fun triggerJiBossGreeting(autoListenAfter: Boolean = true) {
        _activeTab.value = UltronTab.ULTRON
        _orbState.value = OrbState.WAKE_DETECTED
        val greeting = "जी बॉस"
        showToast(greeting)
        voiceEngine.speak(greeting, _voicePersona.value, LanguageMode.HI) {
            if (autoListenAfter && deviceController.hasRecordAudioPermission()) {
                startVoiceInput()
            }
        }
    }

    fun handleExternalWakeIntent(transcript: String?) {
        _activeTab.value = UltronTab.ULTRON
        _orbState.value = OrbState.WAKE_DETECTED
        if (!transcript.isNullOrBlank()) {
            val remainder = UltronCommandRouter.stripWakeWord(transcript)
            if (remainder.isNotBlank()) {
                voiceEngine.speak("जी बॉस — कर रहा हूँ", _voicePersona.value, LanguageMode.HI)
                sendMessage(remainder)
                return
            }
        }
        triggerJiBossGreeting(autoListenAfter = true)
    }

    fun toggleFloatingOrb(context: Context) {
        if (!deviceController.canDrawOverlays()) {
            deviceController.openSystemPanel("overlay")
            showToast("Grant Display Over Other Apps permission first")
            return
        }
        val next = !_floatingOrbEnabled.value
        _floatingOrbEnabled.value = next
        val intent = Intent(context, UltronOverlayService::class.java)
        if (next) {
            ContextCompat.startForegroundService(context, intent)
            showToast("Floating 4K ULTRON Orb started")
        } else {
            context.stopService(intent)
            showToast("Floating ULTRON Orb stopped")
        }
    }

    fun toggleBgMic() {
        val next = !_bgMicEnabled.value
        _bgMicEnabled.value = next
        val ctx = getApplication<Application>()
        if (next) {
            if (!deviceController.hasRecordAudioPermission()) {
                showToast("Grant Microphone permission first", isError = true)
                _bgMicEnabled.value = false
                return
            }
            val intent = Intent(ctx, UltronOverlayService::class.java).apply {
                action = UltronOverlayService.ACTION_ENABLE_WAKE_LOOP
            }
            runCatching { ContextCompat.startForegroundService(ctx, intent) }
            showToast("BG Mic ON — listening for \"ULTRON\" in background")
        } else {
            val intent = Intent(ctx, UltronOverlayService::class.java).apply {
                action = UltronOverlayService.ACTION_DISABLE_WAKE_LOOP
            }
            runCatching { ctx.startService(intent) }
            showToast("BG Mic OFF")
        }
    }

    fun startNewChat() {
        streamJob?.cancel()
        _currentConversationId.value = null
        _pendingAttachmentUri.value = null
        _pendingAttachmentName.value = null
        _activeTab.value = UltronTab.ULTRON
        _orbState.value = if (_wakeWordEnabled.value) OrbState.WAKE_LISTENING else OrbState.SLEEPING
    }

    fun openConversation(conversationId: Long) {
        streamJob?.cancel()
        _currentConversationId.value = conversationId
        _activeTab.value = UltronTab.ULTRON
    }

    fun deleteConversation(conversationId: Long) {
        viewModelScope.launch {
            localRepo.deleteConversation(conversationId)
            if (_currentConversationId.value == conversationId) {
                _currentConversationId.value = null
            }
            showToast("Conversation deleted")
        }
    }

    fun exportCurrentChat() {
        val convId = _currentConversationId.value
        if (convId == null) {
            showToast("No active chat messages to export")
            return
        }
        viewModelScope.launch {
            val msgs = localRepo.getMessagesOnce(convId)
            if (msgs.isEmpty()) {
                showToast("Conversation is empty")
                return@launch
            }
            val text = msgs.joinToString("\n\n") { "${it.role}: ${it.text}" }
            deviceController.shareText("ULTRON Chat Export", text)
        }
    }

    fun setPendingAttachment(uri: String?, name: String?) {
        _pendingAttachmentUri.value = uri
        _pendingAttachmentName.value = name
    }

    fun onOrbTapped(hasMicPermission: Boolean, requestMicPermission: () -> Unit) {
        when (_orbState.value) {
            OrbState.SPEAKING -> {
                voiceEngine.stopSpeaking()
                _orbState.value = OrbState.SLEEPING
            }
            OrbState.COMMAND_LISTENING -> {
                voiceEngine.stopListening()
                _orbState.value = OrbState.SLEEPING
            }
            else -> {
                if (!hasMicPermission) {
                    requestMicPermission()
                    return
                }
                startVoiceInput()
            }
        }
    }

    fun cancelActiveTaskOrListening() {
        streamJob?.cancel()
        _isStreamingReply.value = false
        voiceEngine.stopListening()
        voiceEngine.stopSpeaking()
        com.example.service.UltronAccessibilityService.clearQueue()
        _orbState.value = if (_wakeWordEnabled.value) OrbState.WAKE_LISTENING else OrbState.SLEEPING
    }

    fun startVoiceInput() {
        liveRestartJob?.cancel()
        _isLiveMicMuted.value = false
        voiceEngine.startListening(
            languageMode = _languageMode.value,
            onResult = { spokenText ->
                consecutiveNoSpeechCount = 0
                handleVoiceTranscript(spokenText)
            },
            onError = { err ->
                showToast(err, isError = true)
            },
            onNoSpeech = {
                if (isLiveSessionOpen() && !_isLiveMicMuted.value) {
                    consecutiveNoSpeechCount += 1
                    scheduleLiveRestart(delayMs = 650L)
                }
            },
        )
    }

    private fun handleVoiceTranscript(transcript: String) {
        val liveFrame = if (_showLiveCamera.value || liveVisionFrameProvider != null) {
            runCatching { liveVisionFrameProvider?.invoke() }.getOrNull()
        } else null
        if (UltronCommandRouter.containsWakeWord(transcript)) {
            val remainder = UltronCommandRouter.stripWakeWord(transcript)
            if (remainder.isBlank()) {
                triggerJiBossGreeting()
                return
            }
            sendMessage(remainder, overrideBitmap = liveFrame)
        } else {
            sendMessage(transcript, overrideBitmap = liveFrame)
        }
    }

    fun startLiveCall() {
        _isLiveCallActive.value = true
        _isLiveMicMuted.value = false
        consecutiveNoSpeechCount = 0
        voiceEngine.clearMicError()
        _orbState.value = OrbState.WAKE_DETECTED
        val greet = if (_powerHomeModeEnabled.value) "जी, कहिए बॉस — लाइव मोड चालू है।" else "जी, बोलिए — ULTRON Live ready."
        voiceEngine.speak(greet, _voicePersona.value, _languageMode.value) {
            if (isLiveSessionOpen() && !_isLiveMicMuted.value && deviceController.hasRecordAudioPermission()) {
                startVoiceInput()
            } else {
                _orbState.value = OrbState.SLEEPING
            }
        }
    }

    fun stopLiveCall() {
        _isLiveCallActive.value = false
        liveRestartJob?.cancel()
        _isLiveMicMuted.value = false
        consecutiveNoSpeechCount = 0
        voiceEngine.stopListening()
        voiceEngine.stopSpeaking()
        voiceEngine.clearMicError()
        _orbState.value = if (_wakeWordEnabled.value) OrbState.WAKE_LISTENING else OrbState.SLEEPING
    }

    fun openLiveCamera() {
        _showLiveCamera.value = true
        _isLiveMicMuted.value = false
        consecutiveNoSpeechCount = 0
        voiceEngine.clearMicError()
    }

    fun closeLiveCamera() {
        _showLiveCamera.value = false
        if (!_isLiveCallActive.value) {
            liveRestartJob?.cancel()
            voiceEngine.stopListening()
            voiceEngine.stopSpeaking()
            voiceEngine.clearMicError()
            _orbState.value = if (_wakeWordEnabled.value) OrbState.WAKE_LISTENING else OrbState.SLEEPING
        }
    }

    fun sendLivePrompt(rawInput: String, frame: Bitmap? = null) {
        val capturedFrame = frame ?: runCatching { liveVisionFrameProvider?.invoke() }.getOrNull()
        consecutiveNoSpeechCount = 0
        voiceEngine.clearMicError()
        sendMessage(rawInput, overrideBitmap = capturedFrame)
    }

    fun sendMessage(rawInput: String, overrideBitmap: Bitmap? = null) {
        val trimmed = rawInput.trim()
        val attachmentUri = _pendingAttachmentUri.value
        val attachmentName = _pendingAttachmentName.value
        if (trimmed.isBlank() && attachmentUri == null && overrideBitmap == null) return

        _pendingAttachmentUri.value = null
        _pendingAttachmentName.value = null

        viewModelScope.launch {
            val convId = _currentConversationId.value ?: run {
                val title = trimmed.take(30).ifBlank { "New Conversation" }
                val newId = localRepo.createConversation(title = title, mode = "chat")
                _currentConversationId.value = newId
                newId
            }

            localRepo.addMessage(
                conversationId = convId,
                role = MessageRole.USER,
                text = trimmed.ifBlank { "Attached: ${attachmentName ?: "Media"}" },
                attachmentUri = attachmentUri,
                attachmentName = attachmentName,
            )

            // Automatic local memory extraction
            aiRepo.extractMemoryCandidate(trimmed)?.let { (memText, category) ->
                localRepo.addMemory(memText, category)
                showToast("Saved to Memory: ${memText.take(28)}")
            }

            // Try zero-button autonomous multi-step command execution FIRST!
            val command = UltronCommandRouter.parse(trimmed, connectedApps.value, contacts.value)
            if (command != null) {
                if (_lockScreenAssistEnabled.value &&
                    deviceController.isDeviceLocked() &&
                    requiresDeviceUnlock(command)
                ) {
                    pendingUnlockCommand = command
                    pendingUnlockConvId = convId
                    val msg = if (_languageMode.value == LanguageMode.EN) {
                        "Got it — please unlock your phone with Fingerprint, Face, or PIN and I'll complete that right away."
                    } else {
                        "जी बॉस — काम पूरा करने के लिए कृपया फ़ोन अनलॉक करें (Fingerprint / Face / PIN)। अनलॉक होते ही मैं यह काम तुरंत पूरा कर दूँगा।"
                    }
                    localRepo.addMessage(
                        conversationId = convId,
                        role = MessageRole.SYSTEM_ACTION,
                        text = msg,
                    )
                    if (_autoSpeak.value) {
                        voiceEngine.speak(msg, _voicePersona.value, _languageMode.value)
                    }
                    _unlockRequestId.value += 1
                    return@launch
                }

                val actionReply = executeParsedCommand(command)
                localRepo.addMessage(
                    conversationId = convId,
                    role = MessageRole.SYSTEM_ACTION,
                    text = actionReply,
                )
                if (command is ParsedVoiceCommand.WakeOnly) {
                    voiceEngine.speak("जी बॉस", _voicePersona.value, LanguageMode.HI) {
                        if (deviceController.hasRecordAudioPermission()) startVoiceInput()
                    }
                } else if (_autoSpeak.value) {
                    voiceEngine.speak(actionReply, _voicePersona.value, _languageMode.value)
                }
                return@launch
            }

            // Otherwise stream real live Gemini reply (ultra-fast gemini-3.5-flash-lite + multi-turn history)
            val historySnapshot = localRepo.getMessagesOnce(convId)
                .dropLast(1) // exclude the user message we just inserted
                .map { entity ->
                    ChatMessageUi(
                        id = entity.id,
                        conversationId = entity.conversationId,
                        role = runCatching { MessageRole.valueOf(entity.role) }.getOrDefault(MessageRole.ASSISTANT),
                        text = entity.text,
                        attachmentUri = entity.attachmentUri,
                        attachmentName = entity.attachmentName,
                        isPlaceholderAi = entity.isPlaceholderAi,
                        detectedIntents = entity.detectedIntentsCsv.split("|").filter { it.isNotBlank() },
                        timestamp = entity.timestamp,
                    )
                }
            _isStreamingReply.value = true
            _orbState.value = OrbState.PROCESSING
            val placeholderId = localRepo.addMessage(
                conversationId = convId,
                role = MessageRole.ASSISTANT,
                text = "Thinking...",
                isPlaceholderAi = false,
            )

            val bitmap = overrideBitmap ?: attachmentUri?.let { uriStr -> decodeScaledBitmap(uriStr) }

            streamJob?.cancel()
            streamJob = viewModelScope.launch {
                var finalReply = ""
                aiRepo.streamAssistantReply(
                    prompt = trimmed,
                    languageMode = _languageMode.value,
                    memories = memories.value,
                    hasAttachment = attachmentUri != null || overrideBitmap != null,
                    attachmentName = attachmentName ?: if (overrideBitmap != null) "Live Camera Frame" else null,
                    history = historySnapshot,
                    attachmentBitmap = bitmap,
                ).collect { partial ->
                    finalReply = partial
                    localRepo.updateMessage(placeholderId, partial, isPlaceholder = false)
                }
                _isStreamingReply.value = false
                if (_autoSpeak.value && finalReply.isNotBlank()) {
                    voiceEngine.speak(finalReply, _voicePersona.value, _languageMode.value) {
                        if (isLiveSessionOpen() && !_isLiveMicMuted.value) {
                            scheduleLiveRestart(delayMs = 450L)
                        } else {
                            _orbState.value = if (_wakeWordEnabled.value) OrbState.WAKE_LISTENING else OrbState.SLEEPING
                        }
                    }
                } else if (isLiveSessionOpen() && !_isLiveMicMuted.value) {
                    scheduleLiveRestart(delayMs = 450L)
                } else {
                    _orbState.value = if (_wakeWordEnabled.value) OrbState.WAKE_LISTENING else OrbState.SLEEPING
                }
            }
        }
    }

    private fun executeParsedCommand(command: ParsedVoiceCommand): String = when (command) {
        is ParsedVoiceCommand.WakeOnly -> {
            "जी बॉस"
        }
        is ParsedVoiceCommand.YouTubeFullFlow -> {
            val actions = mutableListOf<com.example.service.AutomationAction>()
            if (command.playLatest) actions += com.example.service.AutomationAction.TapFirstVideo
            if (command.skipAd) actions += com.example.service.AutomationAction.SkipAd
            if (command.subscribe) actions += com.example.service.AutomationAction.TapSubscribe
            if (command.like) actions += com.example.service.AutomationAction.TapLike

            val searchResult = if (command.query.isNotBlank()) {
                deviceController.playYouTubeSearch(command.query).getOrElse { "Could not open YouTube" }
            } else "Opened YouTube"

            val a11yReady = com.example.service.UltronAccessibilityService.isConnected.value
            if (actions.isNotEmpty()) {
                com.example.service.UltronAccessibilityService.enqueueActions(actions)
            }
            val stepsText = actions.mapIndexed { idx, a -> "Step ${idx + 2}: ${a.label}" }.joinToString("\n• ")
            if (a11yReady) {
                "**जी बॉस — Autonomous YouTube Task Started!**\n\n• Step 1: $searchResult\n• $stepsText"
            } else {
                "**जी बॉस — YouTube Opened!**\n\n• Step 1: $searchResult\n• Queued: $stepsText\n\n_Auto-tap (Play Latest, Subscribe, Like) chalane ke liye **Menu → Settings → Hands-Free Setup → Accessibility** ON kar dein._"
            }
        }
        is ParsedVoiceCommand.MultiStepChain -> {
            val lines = command.steps.mapIndexed { idx, step ->
                "Step ${idx + 1}: ${executeParsedCommand(step)}"
            }
            "**जी बॉस — Multi-Step Task Executed (${command.steps.size} steps)**\n\n" + lines.joinToString("\n\n")
        }
        is ParsedVoiceCommand.AccessibilityStep -> {
            com.example.service.UltronAccessibilityService.enqueueActions(listOf(command.action))
            if (com.example.service.UltronAccessibilityService.isConnected.value) {
                "जी बॉस — Running: ${command.action.label}"
            } else {
                "Queued: ${command.action.label}. Enable **ULTRON Accessibility Service** in Android Settings (Menu → Settings → Hands-Free Setup → Accessibility) for hands-free taps & typing inside any app."
            }
        }
        is ParsedVoiceCommand.YouTubePlay -> {
            deviceController.playYouTubeSearch(command.query).getOrElse { "Could not open YouTube: ${it.message}" }
        }
        is ParsedVoiceCommand.WhatsAppMessage -> {
            val saved = contacts.value.firstOrNull { it.name.equals(command.contactName, ignoreCase = true) }
            val deviceMatch = if (saved == null) deviceController.findDeviceContactByName(command.contactName) else null
            val resolvedName = saved?.name ?: deviceMatch?.name ?: command.contactName
            val resolvedPhone = saved?.phone ?: deviceMatch?.phone
            val a11yReady = com.example.service.UltronAccessibilityService.isConnected.value
            val result = deviceController.sendWhatsAppMessage(
                phone = resolvedPhone,
                message = command.message,
                autoTapSend = true,
            ).getOrElse { "Could not open WhatsApp: ${it.message}" }
            when {
                resolvedPhone.isNullOrBlank() && !deviceController.hasContactsPermission() ->
                    "जी बॉस — $result\n\n_Naam se number dhundhne ke liye **Menu → Settings → Hands-Free Setup → Allow Permissions** allow karein._"
                resolvedPhone.isNullOrBlank() ->
                    "जी बॉस — $result\n\n_Contact \"$resolvedName\" phone mein nahi mila; message ready hai._"
                a11yReady ->
                    "जी बॉस — $result → **$resolvedName** (Send tap queued)"
                else ->
                    "जी बॉस — $result → **$resolvedName**\n\n_Auto-Send tap ke liye **Menu → Settings → Hands-Free Setup → Accessibility** ON kar dein._"
            }
        }
        is ParsedVoiceCommand.EmailSend -> {
            val looksLikeEmail = command.recipientQuery.contains("@")
            val deviceMatch = if (!looksLikeEmail) deviceController.findDeviceContactByName(command.recipientQuery) else null
            val toEmail = if (looksLikeEmail) command.recipientQuery else deviceMatch?.email
            val a11yReady = com.example.service.UltronAccessibilityService.isConnected.value
            val result = deviceController.sendEmail(
                toEmail = toEmail,
                subject = command.subject,
                body = command.body,
                autoTapSend = true,
            ).getOrElse { "Could not open Email app: ${it.message}" }
            when {
                toEmail.isNullOrBlank() && !deviceController.hasContactsPermission() ->
                    "जी बॉस — $result\n\n_Naam se email dhundhne ke liye **Menu → Settings → Hands-Free Setup → Allow Permissions** allow karein._"
                toEmail.isNullOrBlank() ->
                    "जी बॉस — $result\n\n_\"${command.recipientQuery}\" ka email address contacts mein nahi mila; draft ready hai._"
                a11yReady ->
                    "जी बॉस — $result (Send tap queued)"
                else ->
                    "जी बॉस — $result\n\n_Auto-Send tap ke liye **Menu → Settings → Hands-Free Setup → Accessibility** ON kar dein._"
            }
        }
        is ParsedVoiceCommand.SmsMessage -> {
            val saved = contacts.value.firstOrNull { it.name.equals(command.contactName, ignoreCase = true) }
            val deviceMatch = if (saved == null) deviceController.findDeviceContactByName(command.contactName) else null
            val phone = saved?.phone ?: deviceMatch?.phone
            val msg = deviceController.sendSms(phone, command.message).getOrElse { "Could not open SMS" }
            "जी बॉस — $msg"
        }
        is ParsedVoiceCommand.WhatsAppCall -> {
            val saved = contacts.value.firstOrNull { it.name.equals(command.contactName, ignoreCase = true) }
            val deviceMatch = if (saved == null) deviceController.findDeviceContactByName(command.contactName) else null
            val resolvedName = saved?.name ?: deviceMatch?.name ?: command.contactName
            val resolvedPhone = saved?.phone ?: deviceMatch?.phone.orEmpty()
            val msg = deviceController.launchWhatsApp(resolvedPhone, command.isVideo)
                .getOrElse { "Could not launch WhatsApp" }
            if (resolvedPhone.isBlank()) {
                "जी बॉस — $msg (Contacts permission allow karein ya **$resolvedName** ko Quick Contacts mein save karein)"
            } else {
                "जी बॉस — $msg → **$resolvedName**"
            }
        }
        is ParsedVoiceCommand.VoiceCall -> {
            val saved = contacts.value.firstOrNull { it.name.equals(command.contactName, ignoreCase = true) }
            val deviceMatch = if (saved == null) deviceController.findDeviceContactByName(command.contactName) else null
            val resolvedName = saved?.name ?: deviceMatch?.name
            val resolvedPhone = saved?.phone ?: deviceMatch?.phone
            if (!resolvedPhone.isNullOrBlank()) {
                "जी बॉस — " + deviceController.dialOrCall(resolvedPhone).getOrElse { "Failed to start call" } + " (${resolvedName ?: command.contactName})"
            } else if (!deviceController.hasContactsPermission()) {
                "Contact \"${command.contactName}\" dhundhne ke liye **Menu → Settings → Hands-Free Setup → Allow Permissions** allow karein, ya Quick Contacts mein add karein."
            } else {
                "Contact \"${command.contactName}\" phone contacts ya Quick Contacts mein nahi mila."
            }
        }
        is ParsedVoiceCommand.CallControl -> {
            if (command.action == "pickup") {
                deviceController.answerRingingCall().getOrElse {
                    "Call pickup ke liye **Menu → Settings → Hands-Free Setup → Allow Permissions** (`ANSWER_PHONE_CALLS`) ya **Accessibility** ON karein."
                }
            } else {
                deviceController.endActiveCall().getOrElse {
                    "Call cut ke liye **Menu → Settings → Hands-Free Setup → Allow Permissions** (`ANSWER_PHONE_CALLS`) ya **Accessibility** ON karein."
                }
            }
        }
        is ParsedVoiceCommand.OpenAnyApp -> {
            val connected = command.matchedConnectedApp
            if (connected != null) {
                if (connected.isConnected) {
                    "जी बॉस — " + deviceController.launchConnectedApp(connected).getOrElse { "Could not launch ${connected.name}" }
                } else {
                    "${connected.name} is currently disconnected. Flip its switch ON in the Apps tab."
                }
            } else {
                val installed = deviceController.findInstalledAppByName(command.appName)
                if (installed != null) {
                    val (label, pkg) = installed
                    "जी बॉस — " + deviceController.launchPackage(pkg, label).getOrElse { "Could not launch $label" }
                } else {
                    "App \"${command.appName}\" phone mein installed nahi mila."
                }
            }
        }
        is ParsedVoiceCommand.SetTimer -> {
            deviceController.setSystemTimer(command.minutes).getOrElse { "Could not set timer" }
        }
        is ParsedVoiceCommand.SetAlarm -> {
            deviceController.setSystemAlarm(command.hour, command.minute).getOrElse { "Could not set alarm" }
        }
        is ParsedVoiceCommand.ShowWeather -> {
            refreshWeather()
            val w = _weather.value
            if (w != null) "Live Weather (${w.city}): ${w.temperatureC}°C, ${w.condition}, Wind ${w.windKmh} km/h."
            else "Fetching live weather via Open-Meteo... check the Apps tab smart card."
        }
        is ParsedVoiceCommand.ShowBattery -> {
            refreshBattery()
            val b = _battery.value
            "Battery: ${b.levelPercent}% · ${b.statusText} · ${b.temperatureC}°C"
        }
        is ParsedVoiceCommand.OpenPanel -> {
            deviceController.openSystemPanel(command.panel)
            "Opened ${command.panel.uppercase()} control panel."
        }
    }

    // Memory Manager
    fun addMemory(content: String, category: String = "Preference") {
        if (content.isBlank()) return
        viewModelScope.launch {
            localRepo.addMemory(content, category)
            showToast("Memory added")
        }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch {
            localRepo.deleteMemory(id)
            showToast("Memory removed")
        }
    }

    // Apps & Contacts
    fun toggleApp(appId: String, connected: Boolean) {
        viewModelScope.launch { localRepo.toggleApp(appId, connected) }
    }

    fun setAllAppsConnected(connected: Boolean) {
        viewModelScope.launch {
            localRepo.setAllCoreApps(connected)
            showToast(if (connected) "All apps connected" else "All apps disconnected")
        }
    }

    fun addCustomApp(name: String, packageName: String, url: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            localRepo.addCustomApp(name, packageName, url)
            showToast("Added custom app: $name")
        }
    }

    fun deleteCustomApp(id: String) {
        viewModelScope.launch { localRepo.deleteApp(id) }
    }

    fun launchApp(app: ConnectedAppUi) {
        if (!app.isConnected) {
            showToast("${app.name} is disconnected. Toggle switch ON first.")
            return
        }
        deviceController.launchConnectedApp(app)
            .onSuccess { showToast(it) }
            .onFailure { showToast("Could not open ${app.name}", isError = true) }
    }

    fun addQuickContact(name: String, phone: String) {
        if (name.isBlank() || phone.isBlank()) {
            showToast("Enter both contact name and number", isError = true)
            return
        }
        viewModelScope.launch {
            localRepo.addContact(name, phone)
            showToast("Saved contact: $name")
        }
    }

    fun deleteQuickContact(id: Long) {
        viewModelScope.launch { localRepo.deleteContact(id) }
    }

    fun callContact(contact: QuickContactUi) {
        deviceController.dialOrCall(contact.phone)
            .onSuccess { showToast(it) }
            .onFailure { showToast("Could not dial ${contact.name}", isError = true) }
    }

    fun whatsAppContact(contact: QuickContactUi, isVideo: Boolean) {
        deviceController.launchWhatsApp(contact.phone, isVideo)
            .onSuccess { showToast(it) }
            .onFailure { showToast("Could not open WhatsApp", isError = true) }
    }

    // Smart cards
    fun refreshWeather() {
        viewModelScope.launch {
            _weatherLoading.value = true
            weatherRepo.fetchCurrentWeather()
                .onSuccess { _weather.value = it }
                .onFailure { showToast("Weather offline: ${it.localizedMessage}", isError = true) }
            _weatherLoading.value = false
        }
    }

    fun refreshBattery() {
        _battery.value = deviceController.getBatterySnapshot()
    }

    fun refreshVolume() {
        _mediaVolume.value = deviceController.getMediaVolumeFraction()
    }

    fun updateMediaVolume(fraction: Float) {
        _mediaVolume.value = fraction
        deviceController.setMediaVolumeFraction(fraction)
    }

    // Photo AI Studio
    fun setPhotoReferenceUri(uri: String?) {
        _photoReferenceUri.value = uri
    }

    fun submitPhotoPrompt(prompt: String) {
        val clean = prompt.trim()
        if (clean.isBlank()) return
        val refUri = _photoReferenceUri.value
        val detectedTags = aiRepo.detectPhotoEditIntents(clean)
        _photoMessages.value = _photoMessages.value + PhotoMessageUi(
            isUser = true,
            text = clean,
            attachedImageUri = refUri,
            detectedEditTags = detectedTags,
        )
        viewModelScope.launch {
            _photoProcessing.value = true
            val res = aiRepo.analyzePhotoStudioRequest(clean, hasImage = refUri != null)
            _photoMessages.value = _photoMessages.value + PhotoMessageUi(
                isUser = false,
                text = res.message,
                detectedEditTags = res.detectedTags,
                isPlaceholderAi = res.isPlaceholder,
            )
            _photoProcessing.value = false
        }
    }

    fun clearPhotoMessages() {
        _photoMessages.value = emptyList()
        _photoReferenceUri.value = null
    }

    // ATN Video Generator
    fun updateVideoSettings(settings: VideoSettings) {
        _videoSettings.value = settings
    }

    fun setVideoReferenceUri(uri: String?) {
        _videoReferenceUri.value = uri
    }

    fun generateVideoPlan(prompt: String) {
        val clean = prompt.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            _videoGenerating.value = true
            _videoPlan.value = aiRepo.generateVideoPlan(clean, _videoSettings.value)
            _videoGenerating.value = false
        }
    }

    private fun decodeScaledBitmap(uriStr: String, maxDim: Int = 1024): android.graphics.Bitmap? {
        return runCatching {
            val uri = android.net.Uri.parse(uriStr)
            val resolver = getApplication<Application>().contentResolver
            val original = resolver.openInputStream(uri)?.use { stream ->
                android.graphics.BitmapFactory.decodeStream(stream)
            } ?: return@runCatching null
            val maxSide = maxOf(original.width, original.height)
            if (maxSide <= maxDim) return@runCatching original
            val scale = maxDim.toFloat() / maxSide.toFloat()
            val w = (original.width * scale).toInt().coerceAtLeast(1)
            val h = (original.height * scale).toInt().coerceAtLeast(1)
            android.graphics.Bitmap.createScaledBitmap(original, w, h, true)
        }.getOrNull()
    }

    override fun onCleared() {
        voiceEngine.release()
        networkCallback?.let { cb ->
            val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            runCatching { cm?.unregisterNetworkCallback(cb) }
        }
        super.onCleared()
    }
}
