package com.example

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppScreen
import com.example.ui.CallScreen
import com.example.ui.ChatScreen
import com.example.ui.GuestLeftScreen
import com.example.ui.LobbyScreen
import com.example.ui.PreCallContextSheet
import com.example.ui.theme.CoachEmerald
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.PitchMeetTheme
import com.example.ui.theme.TextPrimary

class MainActivity : ComponentActivity() {

    private val viewModel: CallViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)
        installCrashReporter(this)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )

        // Handle incoming client invite link deep link (joins cleanly in Guest Mode)
        viewModel.handleIncomingDeepLink(intent?.data)

        setContent {
            PitchMeetTheme {
                val context = LocalContext.current
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val snackbarHostState = remember { SnackbarHostState() }

                // Check existing camera & audio permissions on launch
                LaunchedEffect(Unit) {
                    val camOk = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.CAMERA,
                    ) == PackageManager.PERMISSION_GRANTED
                    val micOk = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO,
                    ) == PackageManager.PERMISSION_GRANTED
                    viewModel.onPermissionsUpdated(camOk, micOk)
                }

                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) { results ->
                    val camOk = results[Manifest.permission.CAMERA]
                        ?: (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
                    val micOk = results[Manifest.permission.RECORD_AUDIO]
                        ?: (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
                    viewModel.onPermissionsUpdated(camOk, micOk)
                }

                // Real Android MediaProjection consent prompt for screen sharing
                val screenCaptureLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult()
                ) { result ->
                    if (result.resultCode == Activity.RESULT_OK) {
                        viewModel.setScreenSharing(true)
                    } else {
                        viewModel.setScreenSharing(false)
                    }
                }

                // Auto-request camera & mic when entering a call if not granted yet
                LaunchedEffect(uiState.screen) {
                    if (uiState.screen is AppScreen.Call) {
                        val camOk = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.CAMERA,
                        ) == PackageManager.PERMISSION_GRANTED
                        val micOk = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO,
                        ) == PackageManager.PERMISSION_GRANTED
                        viewModel.onPermissionsUpdated(camOk, micOk)
                        val missing = buildList {
                            if (!camOk) add(Manifest.permission.CAMERA)
                            if (!micOk) add(Manifest.permission.RECORD_AUDIO)
                        }
                        if (missing.isNotEmpty()) {
                            try {
                                permissionLauncher.launch(missing.toTypedArray())
                            } catch (e: Exception) {
                                android.util.Log.e("MainActivity", "Permission request failed", e)
                            }
                        }
                    }
                }

                // Display transient feedback messages (invite link copied, brief saved, etc.)
                LaunchedEffect(uiState.snackbarMessage) {
                    val msg = uiState.snackbarMessage
                    if (!msg.isNullOrBlank()) {
                        snackbarHostState.showSnackbar(msg)
                        viewModel.consumeSnackbar()
                    }
                }

                Scaffold(
                    containerColor = Color.Transparent,
                    snackbarHost = {
                        SnackbarHost(hostState = snackbarHostState) { data ->
                            Snackbar(
                                snackbarData = data,
                                containerColor = ObsidianSurfaceHigh,
                                contentColor = TextPrimary,
                                actionColor = CoachEmerald,
                            )
                        }
                    },
                ) { _ ->
                    Box(modifier = Modifier.fillMaxSize()) {
                        when (val screen = uiState.screen) {
                            AppScreen.Lobby -> {
                                LobbyScreen(
                                    joinCodeInput = uiState.joinCodeInput,
                                    pitchContext = uiState.pitchContext,
                                    onJoinCodeChange = viewModel::updateJoinCodeInput,
                                    onStartNewMeeting = {
                                        val inviteUrl = viewModel.startNewMeetingAsHost()
                                        copyToClipboard(context, inviteUrl)
                                    },
                                    onOpenChat = viewModel::openStandaloneChat,
                                    onJoinMeeting = {
                                        viewModel.joinMeetingAsGuest(uiState.joinCodeInput)
                                    },
                                    onEditOfferBrief = {
                                        viewModel.setContextSheetOpen(true)
                                    },
                                )
                            }

                            AppScreen.Chat -> {
                                ChatScreen(
                                    messages = uiState.chatMessages,
                                    pitchContext = uiState.pitchContext,
                                    isAiStreaming = uiState.isAiStreaming,
                                    isVoiceListening = uiState.isChatVoiceListening,
                                    partialTranscript = uiState.partialTranscript,
                                    aiErrorMessage = uiState.aiErrorMessage,
                                    onBack = viewModel::returnToLobby,
                                    onOpenSettings = { viewModel.setContextSheetOpen(true) },
                                    onClearChat = viewModel::clearChat,
                                    onToggleVoice = {
                                        if (!uiState.hasAudioPermission) {
                                            try {
                                                permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                                            } catch (e: Exception) {
                                                android.util.Log.e("MainActivity", "Audio permission launch failed", e)
                                            }
                                        } else {
                                            viewModel.toggleChatVoiceInput()
                                        }
                                    },
                                    onSendMessage = viewModel::sendUserMessage,
                                )
                            }

                            is AppScreen.Call -> {
                                CallScreen(
                                    roomCode = screen.roomCode,
                                    role = screen.role,
                                    uiState = uiState,
                                    onCopyInvite = {
                                        copyToClipboard(context, uiState.inviteUrl)
                                        viewModel.notifyInviteCopied()
                                    },
                                    onShareInvite = {
                                        shareInviteLink(context, uiState.inviteUrl)
                                    },
                                    onToggleMic = {
                                        if (!uiState.hasAudioPermission) {
                                            try {
                                                permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                                            } catch (e: Exception) {
                                                android.util.Log.e("MainActivity", "Audio permission launch failed", e)
                                            }
                                        } else {
                                            viewModel.toggleMic()
                                        }
                                    },
                                    onToggleCamera = {
                                        if (!uiState.hasCameraPermission) {
                                            try {
                                                permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA))
                                            } catch (e: Exception) {
                                                android.util.Log.e("MainActivity", "Camera permission launch failed", e)
                                            }
                                        } else {
                                            viewModel.toggleCamera()
                                        }
                                    },
                                    onFlipCamera = viewModel::flipCamera,
                                    onToggleScreenShare = {
                                        if (uiState.isScreenSharing) {
                                            viewModel.setScreenSharing(false)
                                        } else {
                                            try {
                                                val manager = context.getSystemService(
                                                    Context.MEDIA_PROJECTION_SERVICE
                                                ) as? MediaProjectionManager
                                                if (manager != null) {
                                                    screenCaptureLauncher.launch(manager.createScreenCaptureIntent())
                                                } else {
                                                    viewModel.setScreenSharing(true)
                                                }
                                            } catch (e: Exception) {
                                                android.util.Log.e("MainActivity", "Screen share launch failed", e)
                                                viewModel.setScreenSharing(false)
                                            }
                                        }
                                    },
                                    onEndCall = viewModel::endCall,
                                    onRequestPermissions = {
                                        try {
                                            permissionLauncher.launch(
                                                arrayOf(
                                                    Manifest.permission.CAMERA,
                                                    Manifest.permission.RECORD_AUDIO,
                                                )
                                            )
                                        } catch (e: Exception) {
                                            android.util.Log.e("MainActivity", "Permission launch failed", e)
                                        }
                                    },
                                    onToggleCollapseCopilot = viewModel::toggleCollapseCopilot,
                                    onToggleExpandCopilotSize = {
                                        val next = if (uiState.copilotSize == com.example.data.CopilotSize.EXPANDED) {
                                            com.example.data.CopilotSize.COMPACT
                                        } else {
                                            com.example.data.CopilotSize.EXPANDED
                                        }
                                        viewModel.setCopilotSize(next)
                                    },
                                    onOpenCoachSettings = { viewModel.setContextSheetOpen(true) },
                                    onRestartListening = viewModel::restartLiveListening,
                                    onHoldingMeChanged = viewModel::setHoldingMe,
                                    onSpeakerSelected = viewModel::setActiveSpeaker,
                                    onSendQuickAction = viewModel::sendQuickAction,
                                    onSubmitLiveInput = viewModel::submitLiveCallInput,
                                )
                            }

                            is AppScreen.GuestLeft -> {
                                GuestLeftScreen(
                                    roomCode = screen.roomCode,
                                    onRejoin = { viewModel.rejoinAsGuest(screen.roomCode) },
                                )
                            }
                        }

                        if (uiState.isContextSheetOpen && uiState.screen !is AppScreen.GuestLeft) {
                            PreCallContextSheet(
                                initialContext = uiState.pitchContext,
                                onDismiss = { viewModel.setContextSheetOpen(false) },
                                onSave = viewModel::savePitchContext,
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.handleIncomingDeepLink(intent.data)
    }

    private fun copyToClipboard(context: Context, text: String) {
        try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText("PitchMeet invite", text))
        } catch (e: Exception) {
            android.util.Log.w("MainActivity", "Clipboard copy failed", e)
        }
    }

    private fun shareInviteLink(context: Context, inviteUrl: String) {
        try {
            val message = if (inviteUrl.startsWith("https://")) {
                "Join my video call: $inviteUrl"
            } else {
                "Join my video call — code: $inviteUrl"
            }
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Video call invite")
                putExtra(Intent.EXTRA_TEXT, message)
            }
            val chooser = Intent.createChooser(
                sendIntent,
                context.getString(R.string.share_invite_chooser),
            )
            context.startActivity(chooser)
        } catch (e: Exception) {
            android.util.Log.w("MainActivity", "Share intent failed", e)
        }
    }
}
