/*
 * ARCH CONTRACT — KitchenDeviceHub
 * Role: Unified hub owning active kitchen timers, TTS/Cloud TTS alerts, Vosk hands-free commands, Cast/BT speakers, and webhooks.
 * Owns: ConnectedKitchenState StateFlow, ActiveKitchenTimer lifecycle, alarm scheduling, and audio focus management.
 * Does NOT own: UI sheets/overlays (KitchenDevicesSheet) or recipe data storage.
 * Depends on: domain.devices.LocalChimeServer, domain.devices.TimerAlarmReceiver, com.google.android.gms.cast, org.vosk
 * Invariant: Single source of truth for active timers; always cancel alarms and release resources cleanly in release().
 */
package com.local.recipebook.domain.devices

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.ToneGenerator
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.appcompat.view.ContextThemeWrapper
import androidx.core.content.ContextCompat
import androidx.mediarouter.app.MediaRouteChooserDialog
import androidx.mediarouter.media.MediaRouteSelector
import androidx.mediarouter.media.MediaRouter
import com.google.android.gms.cast.CastMediaControlIntent
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaLoadRequestData
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.SessionManagerListener
import com.local.recipebook.data.schema.MirroredTimerSnapshot
import com.local.recipebook.data.schema.SessionAlertRole
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener as VoskRecognitionListener
import org.vosk.android.SpeechService
import org.vosk.android.StorageService

data class ActiveKitchenTimer(
    val key: String, // "$recipeId::$timerId"
    val recipeId: String,
    val recipeTitle: String,
    val timerId: String,
    val label: String,
    val totalSeconds: Int,
    val remainingSeconds: Int,
    val isRunning: Boolean,
    val isFinished: Boolean = false,
    val endTimeMillis: Long? = null
)

data class DiscoveredSpeaker(
    val id: String,
    val name: String,
    val protocol: String,
    val isConnected: Boolean = false
)

data class AndroidVoiceOption(
    val name: String,
    val displayName: String,
    val isNetwork: Boolean,
    val quality: Int,
    val shortCode: String = "",
    val personaTag: String = if (isNetwork) "Natural" else "Offline",
    val qualityLabel: String = when {
        quality >= 500 -> "Studio"
        quality >= 400 -> "High"
        quality >= 300 -> "Normal"
        else -> "Basic"
    }
)

enum class TimerAlertStyle(val label: String, val toneType: Int?) {
    CHIME_AND_VOICE("Double Chime + Spoken Name", ToneGenerator.TONE_PROP_BEEP2),
    URGENT_AND_VOICE("Urgent Ring + Spoken Name", ToneGenerator.TONE_CDMA_EMERGENCY_RINGBACK),
    VOICE_ONLY("Spoken Name Only (No Chime)", null)
}

enum class VoicePairingTarget(val label: String, val spokenPrompt: String?) {
    GOOGLE_HOME("Google Home / Nest", "Hey Google, pair Bluetooth"),
    AMAZON_ECHO("Amazon Echo", "Alexa, pair Bluetooth"),
    OTHER("Already in pairing mode", null)
}

enum class KitchenVoiceCommand(val label: String) {
    NEXT_STEP("Next Step"),
    PREV_STEP("Previous Step"),
    READ_STEP("Read Step"),
    STOP_SPEECH("Stop Speaking"),
    START_TIMER("Start Timer"),
    PAUSE_TIMER("Pause Timer"),
    TIMER_STATUS("Timer Status"),
    PEEK_NEXT_STEP("Peek Next Step"),
    STEP_INGREDIENTS("Step Ingredients"),
    DINNER_PLAN("What's for Dinner"),
    START_DINNER_TIME("When to Start Dinner")
}

data class ConnectedKitchenState(
    val timers: Map<String, ActiveKitchenTimer> = emptyMap(),
    val alertStyle: TimerAlertStyle = TimerAlertStyle.CHIME_AND_VOICE,
    val repeatSpokenAlertTwice: Boolean = true,
    val voiceBroadcastEnabled: Boolean = true,
    val isSpeaking: Boolean = false,
    val lastBroadcastMessage: String? = null,
    // Built-in Android Voice Picker
    val availableVoices: List<AndroidVoiceOption> = emptyList(),
    val selectedVoiceName: String = "",
    // Hands-Free Voice Control (Vosk Offline)
    val handsFreeEnabled: Boolean = false,
    val wakeWord: String = "",
    val isListeningForCommands: Boolean = false,
    val lastHeardPhrase: String = "",
    val lastCommandResult: String = "Idle",
    val autoReadAfterStepChange: Boolean = true,
    val cmdNextStep: String = "next, next step, forward",
    val cmdPrevStep: String = "back, previous, previous step",
    val cmdReadStep: String = "read, repeat, read step",
    val cmdStopSpeech: String = "stop, quiet, hush",
    val cmdStartTimer: String = "start timer, resume timer",
    val cmdPauseTimer: String = "pause timer, stop timer",
    val cmdTimerStatus: String = "timer status, how many timers, time left, check timer",
    val cmdPeekNextStep: String = "next step peek, peek ahead, whats next, what's next",
    val cmdStepIngredients: String = "ingredients, step ingredients, what ingredients",
    val cmdDinnerPlan: String = "whats for dinner, what's for dinner, tonight's dinner",
    val cmdStartDinnerTime: String = "when do i start dinner, start dinner time, when to start",
    // Optional Cloud AI TTS (OpenAI-compatible /v1/audio/speech)
    val cloudTtsEnabled: Boolean = false,
    val cloudTtsEndpoint: String = "",
    val cloudTtsApiKey: String = "",
    val cloudTtsModel: String = "tts-1",
    val cloudTtsVoice: String = "nova",
    val lastCloudTtsResult: String = "Not configured",
    // Speaker Testing & Diagnostics
    val pairedSpeaker: DiscoveredSpeaker? = null,
    val discoveredSpeakers: List<DiscoveredSpeaker> = emptyList(),
    val isScanningSpeakers: Boolean = false,
    val discoveryStatus: String = "Idle • Tap Pair Wi-Fi to pick a Cast speaker",
    val networkStatus: String = "Checking...",
    val volumeStatus: String = "Checking...",
    val lastChimeResult: String = "None sent yet",
    // Bluetooth In-App Pairing
    val bluetoothScanResults: List<DiscoveredSpeaker> = emptyList(),
    val isScanningBluetooth: Boolean = false,
    val bluetoothPairingStatus: String = "Ready to pair a Bluetooth speaker",
    val customPairingPrompt: String = "Hey Google, pair Bluetooth",
    // Smart Home / Outgoing Webhook
    val webhookUrl: String = "",
    val lastWebhookResult: String = "Not configured",
    // Step 32C: Per-Device Alert Routing & Household ("Family") Timers
    val alertRole: SessionAlertRole = SessionAlertRole.THIS_DEVICE,
    val remoteTimers: List<MirroredTimerSnapshot> = emptyList(),
    val followedRemoteTimerKeys: Set<String> = emptySet(),
    val followAllRemoteTimers: Boolean = false
)

class KitchenDeviceHub(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("kitchen_devices_prefs", Context.MODE_PRIVATE)
    private val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val connectivityManager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val bluetoothManager = appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? get() = bluetoothManager?.adapter
    private var a2dpProxy: BluetoothA2dp? = null
    private val mediaRouter = MediaRouter.getInstance(appContext)
    private val chimeServer = LocalChimeServer(appContext)
    private val multicastLock: WifiManager.MulticastLock? by lazy {
        val wm = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        wm?.createMulticastLock("recipebook_cast_lock")?.apply {
            setReferenceCounted(false)
        }
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _state = MutableStateFlow(loadPersistedConfig())
    val state: StateFlow<ConnectedKitchenState> = _state.asStateFlow()

    private val _voiceCommands = MutableSharedFlow<KitchenVoiceCommand>(extraBufferCapacity = 8)
    val voiceCommands: SharedFlow<KitchenVoiceCommand> = _voiceCommands.asSharedFlow()

    private val _voiceSearchQueries = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val voiceSearchQueries: SharedFlow<String> = _voiceSearchQueries.asSharedFlow()

    private var timerTickerJob: Job? = null
    private var scanTimeoutJob: Job? = null
    private var btPairJob: Job? = null
    private var cloudTtsJob: Job? = null
    private var cloudPlayer: MediaPlayer? = null
    private var voskModel: Model? = null
    private var voskService: SpeechService? = null
    private var isUnpackingModel = false
    private var isSingleTestListen = false
    private var btReceiverRegistered = false
    private var castSpeakersCache: List<DiscoveredSpeaker> = emptyList()
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var castInitError: String? = null

    private val a2dpServiceListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (profile == BluetoothProfile.A2DP) {
                a2dpProxy = proxy as? BluetoothA2dp
                syncRoutes()
            }
        }

        override fun onServiceDisconnected(profile: Int) {
            if (profile == BluetoothProfile.A2DP) {
                a2dpProxy = null
            }
        }
    }

    private val audioFocusAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    private val duckFocusRequest: AudioFocusRequest by lazy {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(audioFocusAttributes)
            .setOnAudioFocusChangeListener { /* short transient alerts */ }
            .build()
    }

    private fun requestDuckFocus() {
        runCatching { audioManager.requestAudioFocus(duckFocusRequest) }
    }

    private fun abandonDuckFocus() {
        runCatching { audioManager.abandonAudioFocusRequest(duckFocusRequest) }
    }

    private val routeSelector: MediaRouteSelector by lazy {
        MediaRouteSelector.Builder()
            .addControlCategory(
                CastMediaControlIntent.categoryForCast(
                    CastMediaControlIntent.DEFAULT_MEDIA_RECEIVER_APPLICATION_ID
                )
            )
            .build()
    }

    private val castContext: CastContext? by lazy {
        try {
            CastContext.getSharedInstance(appContext).also {
                castInitError = null
            }
        } catch (e: Exception) {
            castInitError = "${e.javaClass.simpleName}: ${e.message}"
            null
        }
    }

    private val routeCallback = object : MediaRouter.Callback() {
        override fun onRouteAdded(router: MediaRouter, route: MediaRouter.RouteInfo) = syncRoutes()
        override fun onRouteRemoved(router: MediaRouter, route: MediaRouter.RouteInfo) = syncRoutes()
        override fun onRouteChanged(router: MediaRouter, route: MediaRouter.RouteInfo) = syncRoutes()
        override fun onRouteSelected(router: MediaRouter, route: MediaRouter.RouteInfo, reason: Int) = syncRoutes()
        override fun onRouteUnselected(router: MediaRouter, route: MediaRouter.RouteInfo, reason: Int) = syncRoutes()
    }

    private val btReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                BluetoothDevice.ACTION_FOUND -> {
                    if (!hasBluetoothConnectPermission()) return
                    val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    }
                    device ?: return
                    val name = device.name?.takeIf { it.isNotBlank() } ?: return
                    val address = device.address ?: return
                    val bonded = device.bondState == BluetoothDevice.BOND_BONDED

                    _state.update { cur ->
                        val updated = (cur.bluetoothScanResults.filterNot { it.id == address } +
                                DiscoveredSpeaker(
                                    id = address,
                                    name = name,
                                    protocol = "Bluetooth",
                                    isConnected = bonded
                                ))
                            .sortedBy { it.name.lowercase() }
                        cur.copy(bluetoothScanResults = updated)
                    }
                }

                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                    _state.update { cur ->
                        val status = if (cur.bluetoothScanResults.isEmpty()) {
                            "No nearby Bluetooth devices found • Make sure speaker is in pairing mode"
                        } else {
                            "Found ${cur.bluetoothScanResults.size} device(s) • Tap one to pair"
                        }
                        cur.copy(isScanningBluetooth = false, bluetoothPairingStatus = status)
                    }
                }

                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                    if (!hasBluetoothConnectPermission()) return
                    val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    }
                    val bondState = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.BOND_NONE)
                    val devName = device?.name ?: "Speaker"
                    when (bondState) {
                        BluetoothDevice.BOND_BONDING -> {
                            _state.update { it.copy(bluetoothPairingStatus = "Pairing with $devName...") }
                        }
                        BluetoothDevice.BOND_BONDED -> {
                            device?.address?.let { saveAppPairedBtAddress(it) }
                            _state.update {
                                it.copy(
                                    bluetoothPairingStatus = "Paired with $devName!",
                                    bluetoothScanResults = it.bluetoothScanResults.map { item ->
                                        if (item.id == device?.address) item.copy(isConnected = true) else item
                                    }
                                )
                            }
                            syncRoutes()
                        }
                        BluetoothDevice.BOND_NONE -> {
                            _state.update { it.copy(bluetoothPairingStatus = "Pairing cancelled or failed for $devName") }
                            syncRoutes()
                        }
                    }
                }
            }
        }
    }

    private val sessionListener = object : SessionManagerListener<CastSession> {
        override fun onSessionStarting(session: CastSession) {
            _state.update { it.copy(discoveryStatus = "Connecting to ${session.castDevice?.friendlyName ?: "speaker"}...") }
        }

        override fun onSessionStarted(session: CastSession, sessionId: String) {
            val name = session.castDevice?.friendlyName ?: "Cast Speaker"
            val spk = DiscoveredSpeaker(session.castDevice?.deviceId ?: sessionId, name, "Google Cast", true)
            _state.update {
                it.copy(
                    pairedSpeaker = spk,
                    discoveryStatus = "Connected to $name"
                )
            }
            syncRoutes()
        }

        override fun onSessionStartFailed(session: CastSession, error: Int) {
            _state.update { it.copy(discoveryStatus = "Cast connect failed (code $error)") }
        }

        override fun onSessionEnding(session: CastSession) = Unit

        override fun onSessionEnded(session: CastSession, error: Int) {
            mainHandler.post {
                runCatching { mediaRouter.selectRoute(mediaRouter.defaultRoute) }
            }
            _state.update {
                it.copy(
                    pairedSpeaker = null,
                    discoveryStatus = if (error == 0) {
                        "Disconnected (speaker switched to another app)"
                    } else {
                        "Session ended (code $error)"
                    }
                )
            }
            syncRoutes()
        }

        override fun onSessionResuming(session: CastSession, sessionId: String) = Unit

        override fun onSessionResumed(session: CastSession, wasSuspended: Boolean) {
            val name = session.castDevice?.friendlyName ?: "Cast Speaker"
            _state.update {
                it.copy(
                    pairedSpeaker = DiscoveredSpeaker(session.castDevice?.deviceId ?: name, name, "Google Cast", true),
                    discoveryStatus = "Connected to $name"
                )
            }
            syncRoutes()
        }

        override fun onSessionResumeFailed(session: CastSession, error: Int) = Unit
        override fun onSessionSuspended(session: CastSession, reason: Int) = Unit
    }

    companion object {
        const val PHONE_SPEAKER_ID = "local_phone_speaker"
        fun timerKey(recipeId: String, timerId: String): String = "$recipeId::$timerId"
    }

    init {
        initTts(preferGoogleEngine = true)
        mainHandler.post {
            runCatching {
                castContext?.sessionManager?.addSessionManagerListener(sessionListener, CastSession::class.java)
            }
        }
        registerBluetoothReceiver()
        runCatching {
            bluetoothAdapter?.getProfileProxy(appContext, a2dpServiceListener, BluetoothProfile.A2DP)
        }
        refreshDiagnostics()
        syncRoutes()
        startGlobalTimerTicker()
        if (_state.value.handsFreeEnabled && hasRecordAudioPermission()) {
            ensureVoskModelThenListen()
        }
    }

    private fun initTts(preferGoogleEngine: Boolean = true) {
        val listener = TextToSpeech.OnInitListener { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts
                engine?.language = Locale.US
                engine?.setSpeechRate(0.98f)
                engine?.setPitch(1.0f)

                val allUsVoices = runCatching {
                    engine?.voices
                        ?.filter { it.locale.language == "en" && it.locale.country == "US" }
                        ?.sortedWith(
                            compareByDescending<android.speech.tts.Voice> { it.isNetworkConnectionRequired }
                                .thenByDescending { it.quality }
                                .thenBy { it.name }
                        )
                        .orEmpty()
                }.getOrDefault(emptyList())

                val savedVoiceName = prefs.getString("selected_android_voice", "").orEmpty()
                val chosenVoice = allUsVoices.firstOrNull { it.name == savedVoiceName }
                    ?: allUsVoices.firstOrNull { it.isNetworkConnectionRequired }
                    ?: allUsVoices.firstOrNull()

                if (chosenVoice != null) {
                    runCatching { engine?.voice = chosenVoice }
                }

                val friendlyPersonas = listOf(
                    "Warm", "Crisp", "Calm", "Bright", "Smooth", "Clear",
                    "Gentle", "Steady", "Lively", "Soft", "Rich", "Fresh"
                )
                val options = allUsVoices.mapIndexed { idx, v ->
                    val short = v.name.substringAfterLast("-").take(14)
                    val persona = friendlyPersonas[idx % friendlyPersonas.size]
                    val typeTag = if (v.isNetworkConnectionRequired) "Natural" else "Offline"
                    val qLabel = when {
                        v.quality >= 500 -> "Studio"
                        v.quality >= 400 -> "High"
                        v.quality >= 300 -> "Normal"
                        else -> "Basic"
                    }
                    AndroidVoiceOption(
                        name = v.name,
                        displayName = "$persona ${idx + 1}",
                        isNetwork = v.isNetworkConnectionRequired,
                        quality = v.quality,
                        shortCode = short,
                        personaTag = typeTag,
                        qualityLabel = qLabel
                    )
                }

                _state.update {
                    it.copy(
                        availableVoices = options,
                        selectedVoiceName = chosenVoice?.name.orEmpty()
                    )
                }

                engine?.setAudioAttributes(audioFocusAttributes)
                engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _state.update { it.copy(isSpeaking = true) }
                        pauseListeningForSpeech()
                    }
                    override fun onDone(utteranceId: String?) {
                        _state.update { it.copy(isSpeaking = false) }
                        abandonDuckFocus()
                        resumeListeningAfterSpeech()
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _state.update { it.copy(isSpeaking = false) }
                        abandonDuckFocus()
                        resumeListeningAfterSpeech()
                    }
                })
                ttsReady = true
            } else if (preferGoogleEngine) {
                initTts(preferGoogleEngine = false)
            }
        }

        tts = if (preferGoogleEngine) {
            TextToSpeech(appContext, listener, "com.google.android.tts")
        } else {
            TextToSpeech(appContext, listener)
        }
    }

    private fun loadPersistedConfig(): ConnectedKitchenState {
        val savedStyleName = prefs.getString("alert_style", TimerAlertStyle.CHIME_AND_VOICE.name).orEmpty()
        val savedStyle = runCatching { TimerAlertStyle.valueOf(savedStyleName) }
            .getOrDefault(TimerAlertStyle.CHIME_AND_VOICE)
        val savedWebhook = prefs.getString("timer_webhook_url", "").orEmpty().trim()
        val savedPrompt = prefs.getString("custom_bt_pairing_prompt", VoicePairingTarget.GOOGLE_HOME.spokenPrompt)
            .orEmpty()
        val savedCloudEndpoint = prefs.getString("cloud_tts_endpoint", "").orEmpty().trim()

        return ConnectedKitchenState(
            alertStyle = savedStyle,
            repeatSpokenAlertTwice = prefs.getBoolean("repeat_spoken_alert", true),
            voiceBroadcastEnabled = prefs.getBoolean("voice_broadcast_enabled", true),
            selectedVoiceName = prefs.getString("selected_android_voice", "").orEmpty(),
            handsFreeEnabled = prefs.getBoolean("hands_free_enabled", false),
            wakeWord = prefs.getString("hf_wake_word", "").orEmpty(),
            autoReadAfterStepChange = prefs.getBoolean("hf_auto_read", true),
            cmdNextStep = prefs.getString("hf_cmd_next", "next, next step, forward").orEmpty(),
            cmdPrevStep = prefs.getString("hf_cmd_prev", "back, previous, previous step").orEmpty(),
            cmdReadStep = prefs.getString("hf_cmd_read", "read, repeat, read step").orEmpty(),
            cmdStopSpeech = prefs.getString("hf_cmd_stop", "stop, quiet, hush").orEmpty(),
            cmdStartTimer = prefs.getString("hf_cmd_start_timer", "start timer, resume timer").orEmpty(),
            cmdPauseTimer = prefs.getString("hf_cmd_pause_timer", "pause timer, stop timer").orEmpty(),
            cmdTimerStatus = prefs.getString("hf_cmd_timer_status", "timer status, how many timers, time left, check timer").orEmpty(),
            cmdPeekNextStep = prefs.getString("hf_cmd_peek_next", "next step peek, peek ahead, whats next, what's next").orEmpty(),
            cmdStepIngredients = prefs.getString("hf_cmd_step_ing", "ingredients, step ingredients, what ingredients").orEmpty(),
            cmdDinnerPlan = prefs.getString("hf_cmd_dinner_plan", "whats for dinner, what's for dinner, tonight's dinner").orEmpty(),
            cmdStartDinnerTime = prefs.getString("hf_cmd_start_dinner", "when do i start dinner, start dinner time, when to start").orEmpty(),
            cloudTtsEnabled = prefs.getBoolean("cloud_tts_enabled", false),
            cloudTtsEndpoint = savedCloudEndpoint,
            cloudTtsApiKey = prefs.getString("cloud_tts_api_key", "").orEmpty().trim(),
            cloudTtsModel = prefs.getString("cloud_tts_model", "tts-1").orEmpty().trim().ifBlank { "tts-1" },
            cloudTtsVoice = prefs.getString("cloud_tts_voice", "nova").orEmpty().trim().ifBlank { "nova" },
            lastCloudTtsResult = if (savedCloudEndpoint.isBlank()) "Not configured" else "Ready",
            customPairingPrompt = savedPrompt,
            webhookUrl = savedWebhook,
            lastWebhookResult = if (savedWebhook.isBlank()) "Not configured" else "Ready",
            alertRole = runCatching {
                SessionAlertRole.valueOf(prefs.getString("session_alert_role", SessionAlertRole.THIS_DEVICE.name).orEmpty())
            }.getOrDefault(SessionAlertRole.THIS_DEVICE),
            followedRemoteTimerKeys = prefs.getStringSet("followed_remote_timer_keys", emptySet())?.toSet().orEmpty(),
            followAllRemoteTimers = prefs.getBoolean("follow_all_remote_timers", false)
        )
    }

    // --- HANDS-FREE VOICE COMMANDS (VOSK OFFLINE) ---

    private fun hasRecordAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            appContext,
            android.Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun setHandsFreeEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("hands_free_enabled", enabled).apply()
        _state.update {
            it.copy(
                handsFreeEnabled = enabled,
                lastCommandResult = if (enabled) "Starting offline mic..." else "Idle"
            )
        }
        if (enabled) {
            if (!hasRecordAudioPermission()) {
                _state.update { it.copy(lastCommandResult = "Microphone permission required") }
                return
            }
            ensureVoskModelThenListen()
        } else {
            stopHandsFreeListening()
        }
    }

    fun setWakeWord(wakeWord: String) {
        val clean = wakeWord.trim().lowercase()
        prefs.edit().putString("hf_wake_word", clean).apply()
        _state.update { it.copy(wakeWord = clean) }
    }

    fun setAutoReadAfterStepChange(autoRead: Boolean) {
        prefs.edit().putBoolean("hf_auto_read", autoRead).apply()
        _state.update { it.copy(autoReadAfterStepChange = autoRead) }
    }

    fun saveVoiceCommandsConfig(
        wakeWord: String,
        nextStep: String,
        prevStep: String,
        readStep: String,
        stopSpeech: String,
        startTimer: String,
        pauseTimer: String,
        timerStatus: String = _state.value.cmdTimerStatus,
        peekNextStep: String = _state.value.cmdPeekNextStep,
        stepIngredients: String = _state.value.cmdStepIngredients,
        dinnerPlan: String = _state.value.cmdDinnerPlan,
        startDinnerTime: String = _state.value.cmdStartDinnerTime
    ) {
        val cleanWake = wakeWord.trim().lowercase()
        prefs.edit()
            .putString("hf_wake_word", cleanWake)
            .putString("hf_cmd_next", nextStep.trim())
            .putString("hf_cmd_prev", prevStep.trim())
            .putString("hf_cmd_read", readStep.trim())
            .putString("hf_cmd_stop", stopSpeech.trim())
            .putString("hf_cmd_start_timer", startTimer.trim())
            .putString("hf_cmd_pause_timer", pauseTimer.trim())
            .putString("hf_cmd_timer_status", timerStatus.trim())
            .putString("hf_cmd_peek_next", peekNextStep.trim())
            .putString("hf_cmd_step_ing", stepIngredients.trim())
            .putString("hf_cmd_dinner_plan", dinnerPlan.trim())
            .putString("hf_cmd_start_dinner", startDinnerTime.trim())
            .apply()
        _state.update {
            it.copy(
                wakeWord = cleanWake,
                cmdNextStep = nextStep.trim(),
                cmdPrevStep = prevStep.trim(),
                cmdReadStep = readStep.trim(),
                cmdStopSpeech = stopSpeech.trim(),
                cmdStartTimer = startTimer.trim(),
                cmdPauseTimer = pauseTimer.trim(),
                cmdTimerStatus = timerStatus.trim(),
                cmdPeekNextStep = peekNextStep.trim(),
                cmdStepIngredients = stepIngredients.trim(),
                cmdDinnerPlan = dinnerPlan.trim(),
                cmdStartDinnerTime = startDinnerTime.trim(),
                lastCommandResult = "Commands saved"
            )
        }
    }

    fun testHandsFreeListener() {
        if (!hasRecordAudioPermission()) {
            _state.update { it.copy(lastCommandResult = "Microphone permission required") }
            return
        }
        isSingleTestListen = true
        _state.update { it.copy(lastCommandResult = "Test listening... speak your command") }
        ensureVoskModelThenListen()
    }

    private fun ensureVoskModelThenListen() {
        if (voskModel != null) {
            startVoskService()
            return
        }
        if (isUnpackingModel) return
        isUnpackingModel = true
        _state.update { it.copy(lastCommandResult = "Loading offline voice model...") }

        StorageService.unpack(
            appContext,
            "model-en-us",
            "model",
            { model ->
                isUnpackingModel = false
                voskModel = model
                if (_state.value.handsFreeEnabled || isSingleTestListen) {
                    startVoskService()
                }
            },
            { err ->
                isUnpackingModel = false
                _state.update {
                    it.copy(
                        isListeningForCommands = false,
                        lastCommandResult = "Model load failed: ${err.message}"
                    )
                }
            }
        )
    }

    private fun startVoskService() {
        val model = voskModel ?: return
        stopHandsFreeListening()

        runCatching {
            val recognizer = Recognizer(model, 16000.0f)
            val service = SpeechService(recognizer, 16000.0f)
            voskService = service
            _state.update {
                it.copy(
                    isListeningForCommands = true,
                    lastCommandResult = "Listening silently..."
                )
            }
            fun handleTranscript(hypothesis: String?) {
                val text = runCatching {
                    JSONObject(hypothesis.orEmpty()).optString("text", "")
                }.getOrDefault("").trim()
                if (text.isBlank()) return

                val lower = text.lowercase()
                val searchQuery = when {
                    lower.startsWith("search for ") -> text.substring(11).trim()
                    lower.startsWith("search ") -> text.substring(7).trim()
                    lower.startsWith("find ") -> text.substring(5).trim()
                    else -> null
                }
                val matched = if (searchQuery == null) matchVoiceCommand(text, _state.value) else null

                _state.update {
                    it.copy(
                        lastHeardPhrase = text,
                        lastCommandResult = when {
                            !searchQuery.isNullOrBlank() -> "Search: \"$searchQuery\""
                            matched != null -> "Matched: ${matched.label}"
                            else -> "Heard: \"$text\""
                        }
                    )
                }
                if (!searchQuery.isNullOrBlank()) {
                    _voiceSearchQueries.tryEmit(searchQuery)
                } else if (matched != null) {
                    _voiceCommands.tryEmit(matched)
                }
                if (isSingleTestListen) {
                    isSingleTestListen = false
                    stopHandsFreeListening()
                }
            }

            service.startListening(object : VoskRecognitionListener {
                override fun onPartialResult(hypothesis: String?) = Unit

                override fun onResult(hypothesis: String?) {
                    handleTranscript(hypothesis)
                }

                override fun onFinalResult(hypothesis: String?) {
                    handleTranscript(hypothesis)
                }

                override fun onError(e: Exception?) {
                    _state.update {
                        it.copy(
                            isListeningForCommands = false,
                            lastCommandResult = "Mic error: ${e?.message ?: "unknown"}"
                        )
                    }
                    if (_state.value.handsFreeEnabled && hasRecordAudioPermission()) {
                        mainHandler.postDelayed({
                            if (_state.value.handsFreeEnabled && !_state.value.isSpeaking) {
                                startVoskService()
                            }
                        }, 800L)
                    }
                }

                override fun onTimeout() {
                    if (_state.value.handsFreeEnabled && !_state.value.isSpeaking && hasRecordAudioPermission()) {
                        mainHandler.postDelayed({
                            if (_state.value.handsFreeEnabled && !_state.value.isSpeaking) {
                                startVoskService()
                            }
                        }, 400L)
                    }
                }
            })
        }.onFailure { err ->
            _state.update {
                it.copy(
                    isListeningForCommands = false,
                    lastCommandResult = "Vosk error: ${err.message}"
                )
            }
        }
    }

    fun stopHandsFreeListening() {
        isSingleTestListen = false
        runCatching {
            voskService?.stop()
            voskService?.shutdown()
        }
        voskService = null
        _state.update { it.copy(isListeningForCommands = false) }
    }

    private fun pauseListeningForSpeech() {
        runCatching { voskService?.setPause(true) }
        _state.update { it.copy(isListeningForCommands = false) }
    }

    private fun resumeListeningAfterSpeech() {
        if (_state.value.handsFreeEnabled && hasRecordAudioPermission()) {
            mainHandler.postDelayed({
                if (_state.value.handsFreeEnabled && !_state.value.isSpeaking) {
                    runCatching { voskService?.setPause(false) }
                    _state.update { it.copy(isListeningForCommands = voskService != null) }
                }
            }, 350L)
        }
    }

    private fun matchVoiceCommand(rawPhrase: String, state: ConnectedKitchenState): KitchenVoiceCommand? {
        val clean = rawPhrase.trim().lowercase()
        val wake = state.wakeWord.trim().lowercase()

        val commandText = if (wake.isNotBlank()) {
            if (!clean.contains(wake)) return null
            clean.substringAfter(wake).trim()
        } else {
            clean
        }

        fun matches(csv: String): Boolean =
            csv.split(",")
                .map { it.trim().lowercase() }
                .filter { it.isNotBlank() }
                .any { commandText.contains(it) }

        return when {
            matches(state.cmdStopSpeech) -> KitchenVoiceCommand.STOP_SPEECH
            matches(state.cmdNextStep) -> KitchenVoiceCommand.NEXT_STEP
            matches(state.cmdPrevStep) -> KitchenVoiceCommand.PREV_STEP
            matches(state.cmdReadStep) -> KitchenVoiceCommand.READ_STEP
            matches(state.cmdPauseTimer) -> KitchenVoiceCommand.PAUSE_TIMER
            matches(state.cmdStartTimer) -> KitchenVoiceCommand.START_TIMER
            matches(state.cmdTimerStatus) -> KitchenVoiceCommand.TIMER_STATUS
            matches(state.cmdPeekNextStep) -> KitchenVoiceCommand.PEEK_NEXT_STEP
            matches(state.cmdStepIngredients) -> KitchenVoiceCommand.STEP_INGREDIENTS
            matches(state.cmdStartDinnerTime) -> KitchenVoiceCommand.START_DINNER_TIME
            matches(state.cmdDinnerPlan) -> KitchenVoiceCommand.DINNER_PLAN
            else -> null
        }
    }

    // --- VOICE PICKER & CLOUD AI TTS ---

    fun selectAndroidVoice(voiceName: String) {
        prefs.edit().putString("selected_android_voice", voiceName).apply()
        _state.update { it.copy(selectedVoiceName = voiceName) }
        val match = runCatching { tts?.voices?.firstOrNull { it.name == voiceName } }.getOrNull()
        if (match != null) {
            mainHandler.post { runCatching { tts?.voice = match } }
        }
    }

    fun previewCurrentVoice() {
        broadcastMessage("Kitchen timer done for garlic butter pasta: Simmer sauce.", forceVoice = true)
    }

    fun selectAndPreviewAndroidVoice(voiceName: String) {
        selectAndroidVoice(voiceName)
        previewCurrentVoice()
    }

    fun saveCloudTtsConfig(
        enabled: Boolean,
        endpoint: String,
        apiKey: String,
        model: String,
        voice: String
    ) {
        val cleanEndpoint = endpoint.trim()
        val cleanKey = apiKey.trim()
        val cleanModel = model.trim().ifBlank { "tts-1" }
        val cleanVoice = voice.trim().ifBlank { "nova" }
        prefs.edit()
            .putBoolean("cloud_tts_enabled", enabled)
            .putString("cloud_tts_endpoint", cleanEndpoint)
            .putString("cloud_tts_api_key", cleanKey)
            .putString("cloud_tts_model", cleanModel)
            .putString("cloud_tts_voice", cleanVoice)
            .apply()
        _state.update {
            it.copy(
                cloudTtsEnabled = enabled,
                cloudTtsEndpoint = cleanEndpoint,
                cloudTtsApiKey = cleanKey,
                cloudTtsModel = cleanModel,
                cloudTtsVoice = cleanVoice,
                lastCloudTtsResult = when {
                    !enabled -> "Disabled (using device voice)"
                    cleanEndpoint.isBlank() -> "Enter an endpoint URL first"
                    else -> "Saved"
                }
            )
        }
    }

    fun testCloudTts() {
        val cfg = _state.value
        if (cfg.cloudTtsEndpoint.isBlank()) {
            _state.update { it.copy(lastCloudTtsResult = "Enter an endpoint URL first") }
            return
        }
        speakWithCloudTts(
            message = "Cloud voice test succeeded. Your kitchen speaker is ready.",
            fallbackToLocal = false
        )
    }

    private fun speakWithCloudTts(message: String, fallbackToLocal: Boolean) {
        val cfg = _state.value
        val endpoint = cfg.cloudTtsEndpoint.trim()
        if (endpoint.isBlank()) {
            if (fallbackToLocal) speakLocally(message)
            return
        }

        cloudTtsJob?.cancel()
        stopCloudPlaybackOnly()
        pauseListeningForSpeech()
        _state.update { it.copy(lastCloudTtsResult = "Synthesizing...", isSpeaking = true) }

        val timeStr = SimpleDateFormat("h:mm:ss a", Locale.US).format(Date())
        cloudTtsJob = scope.launch(Dispatchers.IO) {
            val result = runCatching {
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 5_000
                    readTimeout = 10_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    if (cfg.cloudTtsApiKey.isNotBlank()) {
                        setRequestProperty("Authorization", "Bearer ${cfg.cloudTtsApiKey}")
                    }
                }
                val safeInput = message
                    .replace("\\", "\\\\")
                    .replace("\"", "\\\"")
                    .replace("\n", " ")
                val body = """{"model":"${cfg.cloudTtsModel}","voice":"${cfg.cloudTtsVoice}","input":"$safeInput","response_format":"mp3"}"""
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }

                val code = conn.responseCode
                if (code !in 200..299) {
                    val errText = runCatching { conn.errorStream?.bufferedReader()?.readText() }.getOrNull().orEmpty()
                    conn.disconnect()
                    error("HTTP $code ${errText.take(60)}")
                }

                val outFile = File(appContext.cacheDir, "cloud_tts_latest.mp3")
                conn.inputStream.use { input ->
                    outFile.outputStream().use { output -> input.copyTo(output) }
                }
                conn.disconnect()
                outFile
            }

            result.onSuccess { audioFile ->
                mainHandler.post {
                    runCatching {
                        requestDuckFocus()
                        cloudPlayer = MediaPlayer().apply {
                            setAudioAttributes(audioFocusAttributes)
                            setDataSource(audioFile.absolutePath)
                            setOnCompletionListener {
                                _state.update {
                                    it.copy(
                                        isSpeaking = false,
                                        lastCloudTtsResult = "Played OK • $timeStr"
                                    )
                                }
                                stopCloudPlaybackOnly()
                                abandonDuckFocus()
                                resumeListeningAfterSpeech()
                            }
                            setOnErrorListener { _, _, _ ->
                                _state.update {
                                    it.copy(
                                        isSpeaking = false,
                                        lastCloudTtsResult = "Playback error • $timeStr"
                                    )
                                }
                                stopCloudPlaybackOnly()
                                abandonDuckFocus()
                                resumeListeningAfterSpeech()
                                true
                            }
                            prepare()
                            start()
                        }
                        _state.update { it.copy(lastCloudTtsResult = "Playing • $timeStr") }
                    }.onFailure { err ->
                        _state.update {
                            it.copy(
                                isSpeaking = false,
                                lastCloudTtsResult = "Player error: ${err.message} • $timeStr"
                            )
                        }
                        if (fallbackToLocal) speakLocally(message) else resumeListeningAfterSpeech()
                    }
                }
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        isSpeaking = false,
                        lastCloudTtsResult = "Failed: ${err.message ?: err.javaClass.simpleName} • $timeStr"
                    )
                }
                if (fallbackToLocal) speakLocally(message) else resumeListeningAfterSpeech()
            }
        }
    }

    private fun stopCloudPlaybackOnly() {
        runCatching {
            cloudPlayer?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        }
        cloudPlayer = null
    }

    private fun speakLocally(message: String) {
        if (ttsReady) {
            mainHandler.post {
                requestDuckFocus()
                tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "alert_${System.currentTimeMillis()}")
            }
        }
    }

    // --- BLUETOOTH IN-APP PAIRING ---

    private fun getAppPairedBtAddresses(): Set<String> {
        return prefs.getStringSet("app_paired_bt_addresses", emptySet())?.toSet().orEmpty()
    }

    private fun saveAppPairedBtAddress(address: String) {
        val updated = getAppPairedBtAddresses().toMutableSet().apply { add(address) }
        prefs.edit().putStringSet("app_paired_bt_addresses", updated).apply()
    }

    private fun removeAppPairedBtAddress(address: String) {
        val updated = getAppPairedBtAddresses().toMutableSet().apply { remove(address) }
        prefs.edit().putStringSet("app_paired_bt_addresses", updated).apply()
    }

    fun forgetBluetoothSpeaker(address: String) {
        removeAppPairedBtAddress(address)
        _state.update { cur ->
            cur.copy(
                bluetoothPairingStatus = "Removed from app speaker list",
                bluetoothScanResults = cur.bluetoothScanResults.map { item ->
                    if (item.id == address) item.copy(isConnected = false) else item
                }
            )
        }
        syncRoutes()
    }

    @SuppressLint("MissingPermission")
    fun connectBluetoothSpeaker(address: String) {
        if (!hasBluetoothConnectPermission()) {
            _state.update { it.copy(discoveryStatus = "Bluetooth connect permission required") }
            return
        }
        val device = runCatching { bluetoothAdapter?.getRemoteDevice(address) }.getOrNull() ?: return
        val name = device.name ?: address
        val proxy = a2dpProxy
        if (proxy == null) {
            _state.update { it.copy(discoveryStatus = "Bluetooth audio service not ready yet • Try again") }
            return
        }

        _state.update { it.copy(discoveryStatus = "Connecting to $name...") }
        runCatching {
            val connectMethod = BluetoothA2dp::class.java.getMethod("connect", BluetoothDevice::class.java)
            connectMethod.isAccessible = true
            val ok = connectMethod.invoke(proxy, device) as? Boolean ?: false
            if (ok) {
                _state.update { it.copy(discoveryStatus = "Connected to $name (Bluetooth)") }
            } else {
                _state.update { it.copy(discoveryStatus = "Could not connect to $name • Is the speaker on?") }
            }
        }.onFailure { err ->
            _state.update {
                it.copy(discoveryStatus = "Auto-connect blocked on this OS (${err.javaClass.simpleName})")
            }
        }
        syncRoutes()
    }

    @SuppressLint("MissingPermission")
    fun disconnectBluetoothSpeaker(address: String) {
        val device = runCatching { bluetoothAdapter?.getRemoteDevice(address) }.getOrNull() ?: return
        val proxy = a2dpProxy ?: return
        runCatching {
            val disconnectMethod = BluetoothA2dp::class.java.getMethod("disconnect", BluetoothDevice::class.java)
            disconnectMethod.isAccessible = true
            disconnectMethod.invoke(proxy, device)
        }
        syncRoutes()
    }

    fun setCustomPairingPrompt(prompt: String) {
        prefs.edit().putString("custom_bt_pairing_prompt", prompt).apply()
        _state.update { it.copy(customPairingPrompt = prompt) }
    }

    private fun hasBluetoothConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                appContext,
                android.Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun hasBluetoothScanPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                appContext,
                android.Manifest.permission.BLUETOOTH_SCAN
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun registerBluetoothReceiver() {
        if (btReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appContext.registerReceiver(btReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                appContext.registerReceiver(btReceiver, filter)
            }
            btReceiverRegistered = true
        }
    }

    @SuppressLint("MissingPermission")
    private fun loadPairedBluetoothSpeakers(): List<DiscoveredSpeaker> {
        if (!hasBluetoothConnectPermission()) return emptyList()
        val adapter = bluetoothAdapter ?: return emptyList()
        val allowedAddresses = getAppPairedBtAddresses()
        if (allowedAddresses.isEmpty()) return emptyList()

        val connectedAddresses = runCatching {
            a2dpProxy?.connectedDevices?.map { it.address }?.toSet().orEmpty()
        }.getOrDefault(emptySet())

        return runCatching {
            adapter.bondedDevices
                .orEmpty()
                .filter { !it.name.isNullOrBlank() && it.address in allowedAddresses }
                .map { dev ->
                    DiscoveredSpeaker(
                        id = dev.address,
                        name = dev.name,
                        protocol = "Bluetooth",
                        isConnected = dev.address in connectedAddresses
                    )
                }
                .sortedBy { it.name.lowercase() }
        }.getOrDefault(emptyList())
    }

    fun speakAndStartBluetoothPairing(target: VoicePairingTarget, customPrompt: String? = null) {
        btPairJob?.cancel()
        stopBluetoothDiscovery()

        val prompt = customPrompt?.trim()?.takeIf { it.isNotBlank() } ?: target.spokenPrompt
        if (prompt == null) {
            startBluetoothDiscovery()
            return
        }

        setCustomPairingPrompt(prompt)

        if (!ttsReady) {
            _state.update { it.copy(bluetoothPairingStatus = "Voice engine not ready yet • Try again") }
            return
        }

        _state.update {
            it.copy(
                bluetoothScanResults = emptyList(),
                isScanningBluetooth = true,
                bluetoothPairingStatus = "Speaking \"$prompt\"..."
            )
        }

        speakLocally(prompt)

        btPairJob = scope.launch {
            delay(5_000L)
            startBluetoothDiscovery()
        }
    }

    @SuppressLint("MissingPermission")
    fun startBluetoothDiscovery() {
        val adapter = bluetoothAdapter
        if (adapter == null) {
            _state.update {
                it.copy(
                    isScanningBluetooth = false,
                    bluetoothPairingStatus = "Bluetooth not supported on this device"
                )
            }
            return
        }
        if (!adapter.isEnabled) {
            _state.update {
                it.copy(
                    isScanningBluetooth = false,
                    bluetoothPairingStatus = "Turn on Bluetooth first"
                )
            }
            return
        }
        if (!hasBluetoothScanPermission() || !hasBluetoothConnectPermission()) {
            _state.update {
                it.copy(
                    isScanningBluetooth = false,
                    bluetoothPairingStatus = "Bluetooth permissions required"
                )
            }
            return
        }

        registerBluetoothReceiver()
        runCatching { if (adapter.isDiscovering) adapter.cancelDiscovery() }

        _state.update {
            it.copy(
                bluetoothScanResults = loadPairedBluetoothSpeakers(),
                isScanningBluetooth = true,
                bluetoothPairingStatus = "Scanning nearby Bluetooth speakers..."
            )
        }

        val started = runCatching { adapter.startDiscovery() }.getOrDefault(false)
        if (!started) {
            _state.update {
                it.copy(
                    isScanningBluetooth = false,
                    bluetoothPairingStatus = "Could not start Bluetooth scan"
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun stopBluetoothDiscovery() {
        btPairJob?.cancel()
        btPairJob = null
        if (hasBluetoothScanPermission()) {
            runCatching {
                if (bluetoothAdapter?.isDiscovering == true) {
                    bluetoothAdapter?.cancelDiscovery()
                }
            }
        }
        _state.update { it.copy(isScanningBluetooth = false) }
    }

    @SuppressLint("MissingPermission")
    fun pairBluetoothDevice(address: String) {
        if (!hasBluetoothConnectPermission()) {
            _state.update { it.copy(bluetoothPairingStatus = "Bluetooth connect permission required") }
            return
        }
        stopBluetoothDiscovery()
        val device = runCatching { bluetoothAdapter?.getRemoteDevice(address) }.getOrNull() ?: return
        val name = device.name ?: address
        if (device.bondState == BluetoothDevice.BOND_BONDED) {
            saveAppPairedBtAddress(address)
            _state.update { it.copy(bluetoothPairingStatus = "Already paired with $name • Reconnecting...") }
            connectBluetoothSpeaker(address)
            return
        }
        _state.update { it.copy(bluetoothPairingStatus = "Requesting pairing with $name...") }
        runCatching { device.createBond() }
            .onFailure { err ->
                _state.update { it.copy(bluetoothPairingStatus = "Pair error: ${err.message}") }
            }
    }

    // --- CAST / WIFI SPEAKER DISCOVERY & DIAGNOSTICS ---

    fun refreshDiagnostics() {
        val netText = runCatching {
            val activeNet = connectivityManager.activeNetwork
            val caps = connectivityManager.getNetworkCapabilities(activeNet)
            when {
                caps == null -> "Offline (No active network)"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi Connected (OK)"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular Only (Switch to Wi-Fi)"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet Connected"
                else -> "Other Network"
            }
        }.getOrDefault("Unavailable")

        val volText = runCatching {
            val mCur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
            val mMax = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            val aCur = audioManager.getStreamVolume(AudioManager.STREAM_ALARM)
            val aMax = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            "Media $mCur/$mMax • Alarm $aCur/$aMax"
        }.getOrDefault("Unavailable")

        _state.update {
            it.copy(
                networkStatus = netText,
                volumeStatus = volText
            )
        }
    }

    private fun syncRoutes() {
        val currentSession = castContext?.sessionManager?.currentCastSession
        val currentSessionDeviceId = if (currentSession?.isConnected == true) currentSession.castDevice?.deviceId else null
        val selectedRouteId = mediaRouter.selectedRoute.id
        val selector = castContext?.mergedSelector ?: routeSelector

        val allRoutes = mediaRouter.routes.filter { !it.isDefault }
        val castSpeakers = allRoutes
            .filter { it.isEnabled && it.matchesSelector(selector) }
            .map { route ->
                val isConnected = (currentSessionDeviceId != null && route.id.contains(currentSessionDeviceId)) ||
                        (currentSession?.isConnected == true && route.id == selectedRouteId)
                DiscoveredSpeaker(
                    id = route.id,
                    name = route.name,
                    protocol = "Google Cast",
                    isConnected = isConnected
                )
            }
            .sortedBy { it.name.lowercase() }

        castSpeakersCache = castSpeakers
        val btSpeakers = loadPairedBluetoothSpeakers()
        val isCastConnected = castSpeakers.any { it.isConnected } || currentSession?.isConnected == true
        val isBtConnected = btSpeakers.any { it.isConnected }
        val isPhoneActive = !isCastConnected && !isBtConnected

        val phoneSpeaker = DiscoveredSpeaker(
            id = PHONE_SPEAKER_ID,
            name = "Phone Speaker",
            protocol = "Local",
            isConnected = isPhoneActive
        )

        val combinedSpeakers = listOf(phoneSpeaker) + castSpeakers + btSpeakers

        val activeSpeaker = castSpeakers.firstOrNull { it.isConnected }
            ?: btSpeakers.firstOrNull { it.isConnected }
            ?: (if (currentSession?.isConnected == true) {
                currentSession.castDevice?.let { dev ->
                    DiscoveredSpeaker(dev.deviceId, dev.friendlyName, "Google Cast", true)
                }
            } else {
                null
            })
            ?: phoneSpeaker

        _state.update { cur ->
            cur.copy(
                discoveredSpeakers = combinedSpeakers,
                pairedSpeaker = activeSpeaker,
                discoveryStatus = when {
                    isCastConnected || isBtConnected -> "Connected to ${activeSpeaker.name}"
                    castSpeakers.isNotEmpty() -> "Phone Speaker • Found ${castSpeakers.size} Cast • ${btSpeakers.size} Bluetooth"
                    btSpeakers.isNotEmpty() -> "Phone Speaker • ${btSpeakers.size} paired Bluetooth"
                    allRoutes.isNotEmpty() -> "Found ${allRoutes.size} route(s), 0 matched filter: ${allRoutes.joinToString { it.name }}"
                    cur.isScanningSpeakers -> "Scanning local Wi-Fi..."
                    else -> "Output: Phone Speaker (Local)"
                }
            )
        }
    }

    fun showCastPickerDialog(activityContext: Context) {
        refreshDiagnostics()
        mainHandler.post {
            runCatching {
                runCatching { multicastLock?.acquire() }

                val ctx = castContext
                val selector = ctx?.mergedSelector ?: routeSelector
                mediaRouter.addCallback(
                    selector,
                    routeCallback,
                    MediaRouter.CALLBACK_FLAG_REQUEST_DISCOVERY or
                            MediaRouter.CALLBACK_FLAG_PERFORM_ACTIVE_SCAN
                )

                val themedContext = ContextThemeWrapper(
                    activityContext,
                    androidx.appcompat.R.style.Theme_AppCompat_DayNight_Dialog
                )
                val dialog = MediaRouteChooserDialog(themedContext)
                dialog.routeSelector = selector
                dialog.setOnDismissListener {
                    runCatching { mediaRouter.removeCallback(routeCallback) }
                    runCatching { if (multicastLock?.isHeld == true) multicastLock?.release() }
                }
                dialog.show()
                syncRoutes()
            }.onFailure { err ->
                runCatching { if (multicastLock?.isHeld == true) multicastLock?.release() }
                _state.update {
                    it.copy(
                        isScanningSpeakers = false,
                        discoveryStatus = "Picker error: ${err.javaClass.simpleName}: ${err.message}"
                    )
                }
            }
        }
    }

    fun startWifiSpeakerDiscovery() {
        refreshDiagnostics()
        stopWifiSpeakerDiscovery()

        _state.update {
            it.copy(
                isScanningSpeakers = true,
                discoveryStatus = "Scanning local Wi-Fi for Cast speakers..."
            )
        }

        mainHandler.post {
            runCatching {
                runCatching { multicastLock?.acquire() }
                val selector = castContext?.mergedSelector ?: routeSelector
                mediaRouter.addCallback(
                    selector,
                    routeCallback,
                    MediaRouter.CALLBACK_FLAG_REQUEST_DISCOVERY or
                            MediaRouter.CALLBACK_FLAG_PERFORM_ACTIVE_SCAN
                )
                syncRoutes()
            }.onFailure { err ->
                runCatching { if (multicastLock?.isHeld == true) multicastLock?.release() }
                _state.update {
                    it.copy(
                        isScanningSpeakers = false,
                        discoveryStatus = "Scan error: ${err.message ?: "unknown"}"
                    )
                }
            }
        }

        scanTimeoutJob = scope.launch {
            delay(12_000L)
            stopWifiSpeakerDiscovery()
        }
    }

    fun stopWifiSpeakerDiscovery() {
        scanTimeoutJob?.cancel()
        scanTimeoutJob = null
        mainHandler.post {
            runCatching { mediaRouter.removeCallback(routeCallback) }
            runCatching { if (multicastLock?.isHeld == true) multicastLock?.release() }
        }
        _state.update { it.copy(isScanningSpeakers = false) }
    }

    fun selectSpeaker(speaker: DiscoveredSpeaker?) {
        mainHandler.post {
            if (speaker == null || speaker.id == PHONE_SPEAKER_ID) {
                runCatching {
                    castContext?.sessionManager?.endCurrentSession(true)
                    mediaRouter.unselect(MediaRouter.UNSELECT_REASON_DISCONNECTED)
                }
                val connectedBt = runCatching { a2dpProxy?.connectedDevices.orEmpty() }.getOrDefault(emptyList())
                connectedBt.forEach { dev ->
                    disconnectBluetoothSpeaker(dev.address)
                }
                _state.update {
                    it.copy(
                        pairedSpeaker = null,
                        discoveryStatus = "Output: Phone Speaker (Local)"
                    )
                }
                syncRoutes()
                return@post
            }

            if (speaker.protocol == "Bluetooth") {
                connectBluetoothSpeaker(speaker.id)
                return@post
            }

            val route = mediaRouter.routes.firstOrNull { it.id == speaker.id }
            if (route != null) {
                _state.update { it.copy(discoveryStatus = "Connecting to ${speaker.name}...") }
                mediaRouter.selectRoute(route)
            } else {
                _state.update { it.copy(discoveryStatus = "Speaker no longer available") }
            }
        }
    }

    fun sendTestChime() {
        refreshDiagnostics()
        val timeStr = SimpleDateFormat("h:mm:ss a", Locale.US).format(Date())
        val castSession = castContext?.sessionManager?.currentCastSession
        val remoteClient = castSession?.remoteMediaClient
        val url = chimeServer.ensureStartedAndGetUrl()

        if (castSession?.isConnected == true && remoteClient != null && url != null) {
            val mediaInfo = MediaInfo.Builder(url)
                .setStreamType(MediaInfo.STREAM_TYPE_BUFFERED)
                .setContentType("audio/wav")
                .build()
            val request = MediaLoadRequestData.Builder()
                .setMediaInfo(mediaInfo)
                .setAutoplay(true)
                .build()

            remoteClient.load(request)
            val name = castSession.castDevice?.friendlyName ?: "Wi-Fi Speaker"
            _state.update { it.copy(lastChimeResult = "Cast chime sent to $name • $timeStr") }
        } else {
            val style = _state.value.alertStyle.let {
                if (it == TimerAlertStyle.VOICE_ONLY) TimerAlertStyle.CHIME_AND_VOICE else it
            }
            playAlertChime(style, releaseFocusAfterTone = true)
            val reason = when {
                castSession?.isConnected != true -> "no active Cast session"
                url == null -> "no Wi-Fi IP"
                else -> "media client not ready"
            }
            _state.update { it.copy(lastChimeResult = "Played locally ($reason) • $timeStr") }
        }
    }

    // --- SMART HOME / WEBHOOK ---

    fun setWebhookUrl(url: String) {
        val clean = url.trim()
        prefs.edit().putString("timer_webhook_url", clean).apply()
        _state.update {
            it.copy(
                webhookUrl = clean,
                lastWebhookResult = if (clean.isBlank()) "Not configured" else "Saved"
            )
        }
    }

    fun testWebhook() {
        val url = _state.value.webhookUrl.trim()
        if (url.isBlank()) {
            _state.update { it.copy(lastWebhookResult = "Enter a webhook URL first") }
            return
        }
        sendWebhookPayload(
            event = "test",
            recipe = "RecipeBook",
            label = "Test Alert",
            message = "KitchenDevices webhook test succeeded."
        )
    }

    private fun fireWebhookIfConfigured(timer: ActiveKitchenTimer, message: String) {
        val url = _state.value.webhookUrl.trim()
        if (url.isBlank()) return
        sendWebhookPayload(
            event = "timer_done",
            recipe = timer.recipeTitle,
            label = timer.label,
            message = message
        )
    }

    private fun sendWebhookPayload(
        event: String,
        recipe: String,
        label: String,
        message: String
    ) {
        val webhookUrl = _state.value.webhookUrl.trim()
        if (webhookUrl.isBlank()) return
        val timeStr = SimpleDateFormat("h:mm:ss a", Locale.US).format(Date())

        _state.update { it.copy(lastWebhookResult = "Sending webhook...") }

        scope.launch(Dispatchers.IO) {
            runCatching {
                val conn = (URL(webhookUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 4_000
                    readTimeout = 4_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                }
                val safeRecipe = recipe.replace("\"", "\\\"")
                val safeLabel = label.replace("\"", "\\\"")
                val safeMessage = message.replace("\"", "\\\"")
                val payload = """{"event":"$event","recipe":"$safeRecipe","label":"$safeLabel","message":"$safeMessage"}"""
                conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                conn.disconnect()
                _state.update { it.copy(lastWebhookResult = "HTTP $code • $timeStr") }
            }.onFailure { err ->
                _state.update {
                    it.copy(lastWebhookResult = "Failed: ${err.message ?: err.javaClass.simpleName} • $timeStr")
                }
            }
        }
    }

    // --- ALARM MANAGER SCHEDULING ---

    private fun buildAlarmPendingIntent(timer: ActiveKitchenTimer): PendingIntent {
        val intent = Intent(appContext, TimerAlarmReceiver::class.java).apply {
            action = "com.local.recipebook.TIMER_DONE_${timer.key}"
            putExtra("label", timer.label)
            putExtra("recipeTitle", timer.recipeTitle)
        }
        return PendingIntent.getBroadcast(
            appContext,
            timer.key.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun scheduleAlarm(timer: ActiveKitchenTimer) {
        val triggerAt = timer.endTimeMillis ?: return
        val pendingIntent = buildAlarmPendingIntent(timer)
        runCatching {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else {
                true
            }
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAt,
                    pendingIntent
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAt,
                    pendingIntent
                )
            }
        }
    }

    private fun cancelAlarm(timer: ActiveKitchenTimer) {
        runCatching {
            alarmManager.cancel(buildAlarmPendingIntent(timer))
        }
    }

    // --- PERSISTENT MULTI-RECIPE TIMERS (TIMESTAMP-BASED) ---

    private fun startGlobalTimerTicker() {
        timerTickerJob?.cancel()
        timerTickerJob = scope.launch {
            while (true) {
                delay(500L)
                val currentMap = _state.value.timers
                if (currentMap.values.none { it.isRunning }) continue

                val now = System.currentTimeMillis()
                val updatedMap = currentMap.toMutableMap()
                val newlyFinished = mutableListOf<ActiveKitchenTimer>()
                var changed = false

                currentMap.forEach { (key, timer) ->
                    if (timer.isRunning && timer.endTimeMillis != null) {
                        val remainingMs = timer.endTimeMillis - now
                        if (remainingMs <= 0L) {
                            val finished = timer.copy(
                                remainingSeconds = 0,
                                isRunning = false,
                                isFinished = true,
                                endTimeMillis = null
                            )
                            updatedMap[key] = finished
                            newlyFinished.add(finished)
                            changed = true
                        } else {
                            val nextSec = ((remainingMs + 999L) / 1000L).toInt()
                            if (nextSec != timer.remainingSeconds) {
                                updatedMap[key] = timer.copy(remainingSeconds = nextSec)
                                changed = true
                            }
                        }
                    }
                }

                if (changed) {
                    _state.update { it.copy(timers = updatedMap) }
                }

                newlyFinished.forEach { finished ->
                    cancelAlarm(finished)
                    announceTimerFinished(finished)
                }
            }
        }
    }

    fun toggleTimer(
        recipeId: String,
        recipeTitle: String,
        timerId: String,
        label: String,
        durationSeconds: Int
    ) {
        val key = timerKey(recipeId, timerId)
        val now = System.currentTimeMillis()
        _state.update { current ->
            val existing = current.timers[key]
            val nextTimer = if (existing == null) {
                val dur = durationSeconds.coerceAtLeast(1)
                ActiveKitchenTimer(
                    key = key,
                    recipeId = recipeId,
                    recipeTitle = recipeTitle.ifBlank { "Recipe" },
                    timerId = timerId,
                    label = label.ifBlank { "Kitchen Timer" },
                    totalSeconds = dur,
                    remainingSeconds = dur,
                    isRunning = true,
                    isFinished = false,
                    endTimeMillis = now + dur * 1000L
                ).also { scheduleAlarm(it) }
            } else if (existing.isFinished || existing.remainingSeconds <= 0) {
                existing.copy(
                    remainingSeconds = existing.totalSeconds,
                    isRunning = true,
                    isFinished = false,
                    endTimeMillis = now + existing.totalSeconds * 1000L
                ).also { scheduleAlarm(it) }
            } else if (existing.isRunning) {
                cancelAlarm(existing)
                val remainingMs = (existing.endTimeMillis ?: now) - now
                val pausedSec = ((remainingMs + 999L) / 1000L).toInt().coerceAtLeast(1)
                existing.copy(
                    remainingSeconds = pausedSec,
                    isRunning = false,
                    isFinished = false,
                    endTimeMillis = null
                )
            } else {
                existing.copy(
                    isRunning = true,
                    isFinished = false,
                    endTimeMillis = now + existing.remainingSeconds * 1000L
                ).also { scheduleAlarm(it) }
            }
            current.copy(timers = current.timers + (key to nextTimer))
        }
    }

    fun resetTimer(recipeId: String, timerId: String) {
        val key = timerKey(recipeId, timerId)
        _state.update { current ->
            val existing = current.timers[key] ?: return@update current
            cancelAlarm(existing)
            current.copy(timers = current.timers - key)
        }
    }

    fun removeTimerByKey(key: String) {
        _state.update { current ->
            current.timers[key]?.let { cancelAlarm(it) }
            current.copy(timers = current.timers - key)
        }
    }

    fun dismissFinishedTimers() {
        _state.update { current ->
            val cleaned = current.timers.filterValues { !it.isFinished }
            current.copy(timers = cleaned)
        }
    }

    fun setAlertStyle(style: TimerAlertStyle) {
        prefs.edit().putString("alert_style", style.name).apply()
        _state.update { it.copy(alertStyle = style) }
    }

    fun setRepeatSpokenAlertTwice(repeat: Boolean) {
        prefs.edit().putBoolean("repeat_spoken_alert", repeat).apply()
        _state.update { it.copy(repeatSpokenAlertTwice = repeat) }
    }

    fun setVoiceBroadcastEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("voice_broadcast_enabled", enabled).apply()
        _state.update { it.copy(voiceBroadcastEnabled = enabled) }
    }

    fun setSessionAlertRole(role: SessionAlertRole) {
        prefs.edit().putString("session_alert_role", role.name).apply()
        _state.update { it.copy(alertRole = role) }
    }

    fun updateRemoteTimers(timers: List<MirroredTimerSnapshot>) {
        _state.update { it.copy(remoteTimers = timers) }
    }

    fun toggleFollowRemoteTimer(timerKey: String) {
        _state.update { cur ->
            val next = cur.followedRemoteTimerKeys.toMutableSet()
            if (!next.add(timerKey)) next.remove(timerKey)
            prefs.edit().putStringSet("followed_remote_timer_keys", next).apply()
            cur.copy(followedRemoteTimerKeys = next)
        }
    }

    fun setFollowAllRemoteTimers(followAll: Boolean) {
        prefs.edit().putBoolean("follow_all_remote_timers", followAll).apply()
        _state.update { it.copy(followAllRemoteTimers = followAll) }
    }

    fun shouldAlertForRemoteTimer(timerKey: String): Boolean {
        val cfg = _state.value
        return cfg.alertRole == SessionAlertRole.ALL_DEVICES ||
            cfg.followAllRemoteTimers ||
            timerKey in cfg.followedRemoteTimerKeys
    }

    private fun announceTimerFinished(timer: ActiveKitchenTimer) {
        val cfg = _state.value
        val cleanRecipe = timer.recipeTitle.trim()
        val cleanLabel = timer.label.trim()
        val spokenPhrase = if (cleanRecipe.isNotBlank() && !cleanLabel.contains(cleanRecipe, ignoreCase = true)) {
            "Kitchen timer done for $cleanRecipe: $cleanLabel."
        } else {
            "Kitchen timer done: $cleanLabel."
        }
        val fullSpeech = if (cfg.repeatSpokenAlertTwice) {
            "$spokenPhrase Repeating: $spokenPhrase"
        } else {
            spokenPhrase
        }

        fireWebhookIfConfigured(timer, spokenPhrase)

        scope.launch {
            sendTestChime()
            if (cfg.alertStyle != TimerAlertStyle.VOICE_ONLY) {
                delay(900L)
            }
            broadcastMessage(fullSpeech, forceVoice = true)
        }
    }

    @Suppress("DEPRECATION")
    private fun playAlertChime(style: TimerAlertStyle, releaseFocusAfterTone: Boolean = false) {
        requestDuckFocus()
        val tone = style.toneType
        if (tone != null) {
            runCatching {
                val gen = ToneGenerator(AudioManager.STREAM_ALARM, 95)
                gen.startTone(tone, 650)
                mainHandler.postDelayed({
                    gen.release()
                    if (releaseFocusAfterTone) abandonDuckFocus()
                }, 850L)
            }
        } else if (releaseFocusAfterTone) {
            mainHandler.postDelayed({ abandonDuckFocus() }, 400L)
        }
        runCatching {
            val pattern = longArrayOf(0L, 280L, 120L, 280L, 120L, 350L)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                val vibrator = appContext.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
                } else {
                    vibrator.vibrate(pattern, -1)
                }
            }
        }
    }

    fun broadcastMessage(message: String, forceVoice: Boolean = false) {
        val cfg = _state.value
        if (!cfg.voiceBroadcastEnabled && !forceVoice) return

        _state.update { it.copy(lastBroadcastMessage = message) }

        if (cfg.cloudTtsEnabled && cfg.cloudTtsEndpoint.isNotBlank()) {
            speakWithCloudTts(message, fallbackToLocal = true)
        } else {
            speakLocally(message)
        }
    }

    fun stopSpeaking() {
        cloudTtsJob?.cancel()
        cloudTtsJob = null
        mainHandler.post {
            stopCloudPlaybackOnly()
            runCatching { tts?.stop() }
            _state.update { it.copy(isSpeaking = false) }
            abandonDuckFocus()
            resumeListeningAfterSpeech()
        }
    }

    fun release() {
        stopWifiSpeakerDiscovery()
        stopBluetoothDiscovery()
        stopHandsFreeListening()
        runCatching { voskModel?.close() }
        voskModel = null
        cloudTtsJob?.cancel()
        stopCloudPlaybackOnly()
        if (btReceiverRegistered) {
            runCatching { appContext.unregisterReceiver(btReceiver) }
            btReceiverRegistered = false
        }
        a2dpProxy?.let { proxy ->
            runCatching { bluetoothAdapter?.closeProfileProxy(BluetoothProfile.A2DP, proxy) }
            a2dpProxy = null
        }
        chimeServer.stop()
        abandonDuckFocus()
        mainHandler.post {
            runCatching {
                castContext?.sessionManager?.removeSessionManagerListener(sessionListener, CastSession::class.java)
            }
        }
        timerTickerJob?.cancel()
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
    }
}
