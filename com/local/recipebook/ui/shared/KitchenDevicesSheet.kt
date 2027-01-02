/*
 * FILE MAP
 * - KitchenDevicesSheet: wispy branded overlay (Timers, Voice, Hands-Free, Speakers)
 *   rendered inside AppNavigation's root Box so GlobalPulloutActionTab stays visible and tappable on top
 */
package com.local.recipebook.ui.shared

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.local.recipebook.core.branding.BrandSkin
import com.local.recipebook.core.modal.TourTargetId
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.ui.tour.tourTarget
import com.local.recipebook.domain.devices.ActiveKitchenTimer
import com.local.recipebook.domain.devices.KitchenDeviceHub
import com.local.recipebook.data.schema.SessionAlertRole
import com.local.recipebook.domain.devices.TimerAlertStyle
import com.local.recipebook.domain.devices.VoicePairingTarget
import java.util.Locale
import androidx.compose.material.icons.rounded.ArrowDropDown

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KitchenDevicesSheet(
    deviceHub: KitchenDeviceHub,
    brand: BrandSkin = BrandSkin(),
    activeRecipeTitle: String? = null,
    activeStepInstruction: String? = null,
    initialTab: Int = 0,
    expandDiagnostics: Boolean = false,
    onJumpToRecipeId: ((String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val tokens = LocalThemeTokens.current
    val chrome = LocalOverlayChrome.current
    val btnRadius = (chrome.cornerRadiusDp * 0.65f).coerceIn(4f, 24f).dp
    val borderAlpha = chrome.hairlineBorderAlpha.coerceIn(0f, 1f)
    val itemBorder = if (borderAlpha > 0f) {
        BorderStroke(OverlayChrome.InnerBorderWidth, tokens.accent.copy(alpha = (borderAlpha * 0.9f).coerceIn(0f, 1f)))
    } else null

    val state by deviceHub.state.collectAsState()

    val allTimers = remember(state.timers) {
        state.timers.values.sortedWith(
            compareByDescending<ActiveKitchenTimer> { it.isFinished }
                .thenByDescending { it.isRunning }
                .thenBy { it.remainingSeconds }
        )
    }

    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 3)) }
    var advancedExpanded by remember(expandDiagnostics) { mutableStateOf(expandDiagnostics) }
    var commandsExpanded by remember { mutableStateOf(false) }
    var webhookDraft by remember(state.webhookUrl) { mutableStateOf(state.webhookUrl) }
    var cloudEnabledDraft by remember(state.cloudTtsEnabled) { mutableStateOf(state.cloudTtsEnabled) }
    var cloudEndpointDraft by remember(state.cloudTtsEndpoint) { mutableStateOf(state.cloudTtsEndpoint) }
    var cloudApiKeyDraft by remember(state.cloudTtsApiKey) { mutableStateOf(state.cloudTtsApiKey) }
    var cloudModelDraft by remember(state.cloudTtsModel) { mutableStateOf(state.cloudTtsModel) }
    var cloudVoiceDraft by remember(state.cloudTtsVoice) { mutableStateOf(state.cloudTtsVoice) }

    var wakeWordDraft by remember(state.wakeWord) { mutableStateOf(state.wakeWord) }
    var cmdNextDraft by remember(state.cmdNextStep) { mutableStateOf(state.cmdNextStep) }
    var cmdPrevDraft by remember(state.cmdPrevStep) { mutableStateOf(state.cmdPrevStep) }
    var cmdReadDraft by remember(state.cmdReadStep) { mutableStateOf(state.cmdReadStep) }
    var cmdStopDraft by remember(state.cmdStopSpeech) { mutableStateOf(state.cmdStopSpeech) }
    var cmdStartTimerDraft by remember(state.cmdStartTimer) { mutableStateOf(state.cmdStartTimer) }
    var cmdPauseTimerDraft by remember(state.cmdPauseTimer) { mutableStateOf(state.cmdPauseTimer) }

    var showBtDialog by remember { mutableStateOf(false) }
    var selectedVoiceTarget by remember { mutableStateOf(VoicePairingTarget.GOOGLE_HOME) }
    var pairingPromptDraft by remember(state.customPairingPrompt) {
        mutableStateOf(
            state.customPairingPrompt.ifBlank {
                VoicePairingTarget.GOOGLE_HOME.spokenPrompt.orEmpty()
            }
        )
    }

    val btPermissions = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else emptyArray()
    }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results -> if (results.values.all { it }) showBtDialog = true }

    val openBluetoothDialog: () -> Unit = {
        val allGranted = btPermissions.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
        if (allGranted) showBtDialog = true else btPermissionLauncher.launch(btPermissions)
    }

    val micPermissionLauncherForToggle = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted -> if (granted) deviceHub.setHandsFreeEnabled(true) }

    val micPermissionLauncherForTest = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted -> if (granted) deviceHub.testHandsFreeListener() }

    val hasMicPermission: () -> Boolean = {
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }

    if (showBtDialog) {
        AlertDialog(
            onDismissRequest = { deviceHub.stopBluetoothDiscovery(); showBtDialog = false },
            containerColor = tokens.surface,
            title = { Text("Pair Bluetooth Speaker", color = tokens.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Choose a preset or edit the spoken prompt below to put your smart speaker into pairing mode.", color = tokens.textSecondary, fontSize = 12.sp)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(VoicePairingTarget.entries) { target ->
                            FilterChip(
                                selected = selectedVoiceTarget == target,
                                onClick = {
                                    selectedVoiceTarget = target
                                    target.spokenPrompt?.let { preset ->
                                        pairingPromptDraft = preset
                                        deviceHub.setCustomPairingPrompt(preset)
                                    }
                                },
                                label = { Text(target.label, fontSize = 11.sp, maxLines = 1) }
                            )
                        }
                    }
                    if (selectedVoiceTarget != VoicePairingTarget.OTHER) {
                        OutlinedTextField(
                            value = pairingPromptDraft,
                            onValueChange = { pairingPromptDraft = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("Spoken prompt", fontSize = 12.sp) },
                            placeholder = { Text("Hey Google, pair Bluetooth", fontSize = 12.sp) }
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WispyPrimaryButton(
                            text = if (selectedVoiceTarget != VoicePairingTarget.OTHER) "Speak & Pair" else "Scan Now",
                            onClick = {
                                if (selectedVoiceTarget == VoicePairingTarget.OTHER) deviceHub.speakAndStartBluetoothPairing(selectedVoiceTarget, null)
                                else deviceHub.speakAndStartBluetoothPairing(selectedVoiceTarget, pairingPromptDraft)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        if (state.isScanningBluetooth) {
                            OutlinedButton(
                                onClick = { deviceHub.stopBluetoothDiscovery() },
                                border = itemBorder,
                                shape = RoundedCornerShape(btnRadius)
                            ) {
                                Text("Stop", color = tokens.textPrimary, fontSize = 12.sp)
                            }
                        }
                    }
                    Text(state.bluetoothPairingStatus, color = if (state.isScanningBluetooth) tokens.accent else tokens.textSecondary, fontSize = 11.sp)
                    if (state.bluetoothScanResults.isNotEmpty()) {
                        LazyColumn(modifier = Modifier.heightIn(max = 200.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(state.bluetoothScanResults, key = { it.id }) { dev ->
                                WispyItemSurface(
                                    accentHighlight = dev.isConnected,
                                    onClick = { deviceHub.pairBluetoothDevice(dev.id) }
                                ) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(dev.name, color = tokens.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(if (dev.isConnected) "Paired" else "Tap to pair", color = if (dev.isConnected) tokens.accent else tokens.textSecondary, fontSize = 11.sp)
                                        }
                                        Icon(if (dev.isConnected) Icons.Rounded.CheckCircle else Icons.Rounded.Bluetooth, null, tint = tokens.accent, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { deviceHub.stopBluetoothDiscovery(); showBtDialog = false }) {
                    Text("Done", color = tokens.accent, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    BrandedOverlayFrame(
        brand = brand,
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Timers & Voice Alerts",
                        color = tokens.textPrimary.copy(alpha = 0.92f),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.2.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val audioLabel = state.pairedSpeaker?.let { "${it.name} (${it.protocol})" } ?: "Phone / Bluetooth Speaker"
                    Text(
                        "Audio: $audioLabel",
                        color = if (state.pairedSpeaker != null) tokens.accent else tokens.textSecondary.copy(alpha = 0.72f),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Close, "Close timers and voice alerts", tint = tokens.textSecondary.copy(alpha = 0.72f))
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val tabLabels = listOf(if (allTimers.isNotEmpty()) "Timers (${allTimers.size})" else "Timers", "Voice", "Hands-Free", "Speakers")
                tabLabels.forEachIndexed { index, label ->
                    SegmentedButton(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = 4)
                    ) { Text(label, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
            }

            when (selectedTab) {
                0 -> LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 12.dp)) {
                    if (allTimers.isEmpty()) {
                        item {
                            WispyItemSurface {
                                Text("No Running Timers", color = tokens.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                Spacer(Modifier.height(4.dp))
                                Text("Start any step timer inside a recipe. It keeps counting down even if you browse other recipes, and announces the recipe and step name aloud when finished.", color = tokens.textSecondary.copy(alpha = 0.78f), fontSize = 12.sp)
                            }
                        }
                    } else {
                        items(allTimers, key = { it.key }) { timer ->
                            WispyItemSurface(accentHighlight = timer.isFinished, elevated = timer.isRunning) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(
                                        modifier = Modifier.weight(1f).clickable(enabled = onJumpToRecipeId != null && timer.recipeId != "test") {
                                            onDismiss(); onJumpToRecipeId?.invoke(timer.recipeId)
                                        },
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(timer.recipeTitle.uppercase(), color = tokens.accent.copy(alpha = 0.88f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        Text(timer.label, color = tokens.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                        Text(if (timer.isFinished) "DONE • Tap to open recipe" else formatDuration(timer.remainingSeconds), color = if (timer.isFinished) tokens.accent else tokens.timerActive, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { deviceHub.toggleTimer(timer.recipeId, timer.recipeTitle, timer.timerId, timer.label, timer.totalSeconds) }) {
                                            Icon(if (timer.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (timer.isRunning) "Pause timer" else "Start timer", tint = tokens.accent)
                                        }
                                        IconButton(onClick = { deviceHub.removeTimerByKey(timer.key) }) {
                                            Icon(Icons.Rounded.Close, "Remove timer", tint = tokens.textSecondary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 12.dp)) {
                    item {
                        WispyItemSurface(modifier = Modifier.tourTarget(TourTargetId.DEVICES_SPOKEN_ALERTS)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, "Voice announcements", tint = tokens.accent, modifier = Modifier.size(18.dp))
                                    Text("Spoken Kitchen Alerts", color = tokens.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                }
                                Switch(checked = state.voiceBroadcastEnabled, onCheckedChange = { deviceHub.setVoiceBroadcastEnabled(it) })
                            }
                        }
                    }
                    item {
                        WispyItemSurface(modifier = Modifier.tourTarget(TourTargetId.DEVICES_TIMER_ALARM_SOUND)) {
                            Text("Timer Alarm Sound & Spoken ID", color = tokens.accent.copy(alpha = 0.88f), fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                            Spacer(Modifier.height(6.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(TimerAlertStyle.entries) { style ->
                                    FilterChip(selected = state.alertStyle == style, onClick = { deviceHub.setAlertStyle(style) }, label = { Text(style.label, fontSize = 11.sp) })
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Alert role (household)",
                                color = tokens.textSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(SessionAlertRole.entries) { role ->
                                    FilterChip(
                                        selected = state.alertRole == role,
                                        onClick = { deviceHub.setSessionAlertRole(role) },
                                        label = {
                                            Text(
                                                text = if (role == SessionAlertRole.LEAD_ONLY) "Conductor" else role.label,
                                                fontSize = 11.sp
                                            )
                                        }
                                    )
                                }
                            }
                            if (state.remoteTimers.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Kitchen timers (household)",
                                        color = tokens.textSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    TextButton(
                                        onClick = { deviceHub.setFollowAllRemoteTimers(!state.followAllRemoteTimers) },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                        modifier = Modifier.height(26.dp)
                                    ) {
                                        Text(
                                            text = if (state.followAllRemoteTimers) "Mute all" else "Follow all",
                                            color = tokens.accent,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                                state.remoteTimers.forEach { rt ->
                                    val isFollowing = deviceHub.shouldAlertForRemoteTimer(rt.key)
                                    val mins = rt.remainingSeconds / 60
                                    val secs = rt.remainingSeconds % 60
                                    val ownerPrefix = if (rt.ownerName.isNotBlank()) "{${rt.ownerName}} • " else ""
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 2.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "$ownerPrefix${rt.label.ifBlank { "Timer" }} • ${mins}:${secs.toString().padStart(2, '0')}",
                                            color = if (isFollowing) tokens.textPrimary else tokens.textSecondary.copy(alpha = 0.65f),
                                            fontSize = 12.sp,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = { deviceHub.toggleFollowRemoteTimer(rt.key) },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isFollowing) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                                                contentDescription = if (isFollowing) "Mute timer" else "Follow timer",
                                                tint = if (isFollowing) tokens.accent else tokens.textSecondary.copy(alpha = 0.55f),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            WispyHairlineDivider()
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Repeat spoken timer name twice", color = tokens.textPrimary, fontSize = 13.sp)
                                Switch(checked = state.repeatSpokenAlertTwice, onCheckedChange = { deviceHub.setRepeatSpokenAlertTwice(it) })
                            }
                        }
                    }
                    if (state.availableVoices.isNotEmpty()) {
                        item {
                            WispyItemSurface(modifier = Modifier.tourTarget(TourTargetId.DEVICES_VOICE_PICKER)) {
                                Text("Device Voice (Local & Network)", color = tokens.accent.copy(alpha = 0.88f), fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                                Spacer(Modifier.height(8.dp))
                                VoicePosterShelf(
                                    voices = state.availableVoices,
                                    selectedVoiceName = state.selectedVoiceName,
                                    isSpeaking = state.isSpeaking,
                                    cloudTtsEnabled = state.cloudTtsEnabled,
                                    cloudTtsEndpoint = state.cloudTtsEndpoint,
                                    onSelectAndPreviewVoice = { deviceHub.selectAndPreviewAndroidVoice(it) },
                                    onStopSpeaking = { deviceHub.stopSpeaking() }
                                )
                            }
                        }
                    }
                    if (!activeStepInstruction.isNullOrBlank()) {
                        item {
                            WispyPrimaryButton(
                                text = "Read Current Step",
                                onClick = {
                                    val prefix = activeRecipeTitle?.let { "$it: " }.orEmpty()
                                    deviceHub.broadcastMessage("$prefix$activeStepInstruction", forceVoice = true)
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                2 -> LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 12.dp)) {
                    item {
                        WispyItemSurface(accentHighlight = state.isListeningForCommands, elevated = state.handsFreeEnabled, modifier = Modifier.tourTarget(TourTargetId.DEVICES_HANDS_FREE)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Rounded.Mic, null, tint = if (state.isListeningForCommands) tokens.accent else tokens.textSecondary, modifier = Modifier.size(20.dp))
                                    Column {
                                        Text("Hands-Free Mode", color = tokens.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                        Text(if (state.isListeningForCommands) "Listening..." else state.lastCommandResult, color = if (state.isListeningForCommands) tokens.accent else tokens.textSecondary.copy(alpha = 0.78f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                Switch(
                                    checked = state.handsFreeEnabled,
                                    onCheckedChange = { enable ->
                                        if (enable && !hasMicPermission()) micPermissionLauncherForToggle.launch(Manifest.permission.RECORD_AUDIO)
                                        else deviceHub.setHandsFreeEnabled(enable)
                                    }
                                )
                            }
                            if (state.lastHeardPhrase.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text("Last heard: \"${state.lastHeardPhrase}\"", color = tokens.textSecondary.copy(alpha = 0.78f), fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            WispyHairlineDivider()
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Auto-read step after advancing", color = tokens.textPrimary, fontSize = 12.sp)
                                Switch(checked = state.autoReadAfterStepChange, onCheckedChange = { deviceHub.setAutoReadAfterStepChange(it) })
                            }
                        }
                    }
                    item {
                        WispyItemSurface {
                            Text("Wake Word & Test", color = tokens.accent.copy(alpha = 0.88f), fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(value = wakeWordDraft, onValueChange = { wakeWordDraft = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Wake word (blank = always listen)", fontSize = 12.sp) }, placeholder = { Text("hey kitchen", fontSize = 12.sp) })
                            Spacer(Modifier.height(8.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { deviceHub.setWakeWord(wakeWordDraft) },
                                    modifier = Modifier.weight(1f).height(40.dp),
                                    border = itemBorder,
                                    shape = RoundedCornerShape(btnRadius)
                                ) {
                                    Text("Save", color = tokens.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                }
                                WispyPrimaryButton(
                                    text = "Test Mic",
                                    onClick = {
                                        deviceHub.setWakeWord(wakeWordDraft)
                                        if (hasMicPermission()) deviceHub.testHandsFreeListener()
                                        else micPermissionLauncherForTest.launch(Manifest.permission.RECORD_AUDIO)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    item {
                        WispyItemSurface {
                            Row(modifier = Modifier.fillMaxWidth().clickable { commandsExpanded = !commandsExpanded }, horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Common Commands", color = tokens.accent.copy(alpha = 0.88f), fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                                    Text("Next, Back, Read, Stop, Start/Pause Timer", color = tokens.textSecondary.copy(alpha = 0.78f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Icon(if (commandsExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = tokens.textSecondary)
                            }
                            AnimatedVisibility(visible = commandsExpanded) {
                                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    WispyHairlineDivider()
                                    Text("Separate alternate phrases with commas.", color = tokens.textSecondary.copy(alpha = 0.78f), fontSize = 11.sp)
                                    OutlinedTextField(value = cmdNextDraft, onValueChange = { cmdNextDraft = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Next Step", fontSize = 12.sp) })
                                    OutlinedTextField(value = cmdPrevDraft, onValueChange = { cmdPrevDraft = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Previous Step", fontSize = 12.sp) })
                                    OutlinedTextField(value = cmdReadDraft, onValueChange = { cmdReadDraft = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Read Step", fontSize = 12.sp) })
                                    OutlinedTextField(value = cmdStopDraft, onValueChange = { cmdStopDraft = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Stop Speaking", fontSize = 12.sp) })
                                    OutlinedTextField(value = cmdStartTimerDraft, onValueChange = { cmdStartTimerDraft = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Start Timer", fontSize = 12.sp) })
                                    OutlinedTextField(value = cmdPauseTimerDraft, onValueChange = { cmdPauseTimerDraft = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Pause Timer", fontSize = 12.sp) })
                                    WispyPrimaryButton(
                                        text = "Save Commands",
                                        onClick = { deviceHub.saveVoiceCommandsConfig(wakeWordDraft, cmdNextDraft, cmdPrevDraft, cmdReadDraft, cmdStopDraft, cmdStartTimerDraft, cmdPauseTimerDraft) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }

                else -> LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 12.dp)) {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier
                                    .weight(2f)
                                    .tourTarget(TourTargetId.DEVICES_PAIR_BUTTONS),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { deviceHub.showCastPickerDialog(context.findActivity() ?: context) },
                                    modifier = Modifier.weight(1f).height(40.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    border = itemBorder,
                                    shape = RoundedCornerShape(btnRadius)
                                ) {
                                    Icon(if (state.isScanningSpeakers) Icons.Rounded.Refresh else Icons.Rounded.Cast, null, tint = tokens.accent, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Pair Wi-Fi", color = tokens.accent, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = openBluetoothDialog,
                                    modifier = Modifier.weight(1f).height(40.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    border = itemBorder,
                                    shape = RoundedCornerShape(btnRadius)
                                ) {
                                    Icon(Icons.Rounded.Bluetooth, null, tint = tokens.accent, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Pair BT", color = tokens.accent, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                                }
                            }
                            WispyPrimaryButton(
                                text = "Chime",
                                onClick = { deviceHub.sendTestChime() },
                                modifier = Modifier
                                    .weight(1f)
                                    .tourTarget(TourTargetId.DEVICES_CHIME_TEST)
                            )
                        }
                    }
                    if (state.discoveredSpeakers.isNotEmpty() || state.pairedSpeaker != null) {
                        item { Text("Available Speakers", color = tokens.textSecondary.copy(alpha = 0.78f), fontSize = 11.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 4.dp)) }
                        items(state.discoveredSpeakers, key = { it.id }) { speaker ->
                            val isPaired = state.pairedSpeaker?.id == speaker.id || speaker.isConnected
                            WispyItemSurface(
                                accentHighlight = isPaired,
                                elevated = isPaired,
                                onClick = { deviceHub.selectSpeaker(if (isPaired) null else speaker) }
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                                        Icon(if (speaker.protocol == "Bluetooth") Icons.Rounded.Bluetooth else Icons.Rounded.Speaker, null, tint = if (isPaired) tokens.accent else tokens.textSecondary, modifier = Modifier.size(20.dp))
                                        Column {
                                            Text(speaker.name, color = tokens.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(if (isPaired) "${speaker.protocol} • Connected" else speaker.protocol, color = if (isPaired) tokens.accent else tokens.textSecondary.copy(alpha = 0.78f), fontSize = 11.sp)
                                        }
                                    }
                                    if (isPaired) Icon(Icons.Rounded.CheckCircle, "Paired", tint = tokens.accent, modifier = Modifier.size(18.dp))
                                    else if (speaker.protocol == "Bluetooth") TextButton(onClick = { deviceHub.forgetBluetoothSpeaker(speaker.id) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) { Text("Forget", color = tokens.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                                    else Text("Pair", color = tokens.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    item {
                        WispyItemSurface {
                            Row(modifier = Modifier.fillMaxWidth().clickable { advancedExpanded = !advancedExpanded }, horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Advanced • AI Voice, Webhook & Diagnostics", color = tokens.accent.copy(alpha = 0.88f), fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                                    Text("Cloud TTS: ${state.lastCloudTtsResult} • Webhook: ${state.lastWebhookResult}", color = tokens.textSecondary.copy(alpha = 0.78f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Icon(if (advancedExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = tokens.textSecondary)
                            }
                            AnimatedVisibility(visible = advancedExpanded) {
                                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    WispyHairlineDivider()
                                    Column(
                                        modifier = Modifier.fillMaxWidth().tourTarget(TourTargetId.DEVICES_AI_VOICE),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text("CLOUD AI TTS (OPENAI-COMPATIBLE)", color = tokens.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                            Switch(checked = cloudEnabledDraft, onCheckedChange = { cloudEnabledDraft = it })
                                        }
                                        Text("Works with any /v1/audio/speech endpoint (Kokoro, Bland, etc.). Falls back to device voice if offline.", color = tokens.textSecondary.copy(alpha = 0.78f), fontSize = 11.sp)
                                        OutlinedTextField(value = cloudEndpointDraft, onValueChange = { cloudEndpointDraft = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Endpoint URL", fontSize = 12.sp) }, placeholder = { Text("https://.../v1/audio/speech", fontSize = 12.sp) })
                                        OutlinedTextField(value = cloudApiKeyDraft, onValueChange = { cloudApiKeyDraft = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, visualTransformation = PasswordVisualTransformation(), label = { Text("API Key (optional)", fontSize = 12.sp) })
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(
                                                onClick = { deviceHub.saveCloudTtsConfig(cloudEnabledDraft, cloudEndpointDraft, cloudApiKeyDraft, cloudModelDraft, cloudVoiceDraft) },
                                                modifier = Modifier.weight(1f).height(40.dp),
                                                border = itemBorder,
                                                shape = RoundedCornerShape(btnRadius)
                                            ) {
                                                Text("Save", color = tokens.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                            }
                                            WispyPrimaryButton(
                                                text = "Test AI Voice",
                                                onClick = { deviceHub.saveCloudTtsConfig(cloudEnabledDraft, cloudEndpointDraft, cloudApiKeyDraft, cloudModelDraft, cloudVoiceDraft); deviceHub.testCloudTts() },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                    WispyHairlineDivider()
                                    Column(
                                        modifier = Modifier.fillMaxWidth().tourTarget(TourTargetId.DEVICES_WEBHOOK),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text("SMART HOME WEBHOOK", color = tokens.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        Text("Optional: POST a JSON event when any timer finishes. Works with Home Assistant, IFTTT, Zapier, Node-RED, or ntfy.sh.", color = tokens.textSecondary.copy(alpha = 0.78f), fontSize = 11.sp)
                                        OutlinedTextField(value = webhookDraft, onValueChange = { webhookDraft = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Webhook URL", fontSize = 12.sp) }, placeholder = { Text("https://...", fontSize = 12.sp) })
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(
                                                onClick = { deviceHub.setWebhookUrl(webhookDraft) },
                                                modifier = Modifier.weight(1f).height(40.dp),
                                                border = itemBorder,
                                                shape = RoundedCornerShape(btnRadius)
                                            ) {
                                                Text("Save", color = tokens.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                            }
                                            WispyPrimaryButton(
                                                text = "Test Webhook",
                                                onClick = { deviceHub.setWebhookUrl(webhookDraft); deviceHub.testWebhook() },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                    WispyHairlineDivider()
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("SPEAKER DIAGNOSTICS", color = tokens.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        DiagnosticRow("Discovery", state.discoveryStatus)
                                        DiagnosticRow("Active Target", state.pairedSpeaker?.let { "${it.name} (${it.protocol})" } ?: "Phone / Bluetooth (Local)")
                                        DiagnosticRow("Network", state.networkStatus)
                                        DiagnosticRow("Media Volume", state.volumeStatus)
                                        Box(modifier = Modifier.tourTarget(TourTargetId.DEVICES_DIAGNOSTICS)) { DiagnosticRow("Last Chime", state.lastChimeResult) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    val tokens = LocalThemeTokens.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
        Text(label, color = tokens.textSecondary.copy(alpha = 0.78f), fontSize = 11.sp, fontWeight = FontWeight.Medium, modifier = Modifier.width(96.dp))
        Text(value, color = tokens.textPrimary, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
    }
}

private fun Context.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

private fun formatDuration(totalSec: Int): String {
    val safe = totalSec.coerceAtLeast(0)
    val hrs = safe / 3600
    val mins = (safe % 3600) / 60
    val secs = safe % 60
    return if (hrs > 0) String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
    else String.format(Locale.US, "%02d:%02d", mins, secs)
}
