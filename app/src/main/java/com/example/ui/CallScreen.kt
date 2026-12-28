package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PresentToAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.StopScreenShare
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.camera.CameraPreviewView
import com.example.data.CallRole
import com.example.data.MeetingUiState
import com.example.data.Speaker
import com.example.ui.theme.CoachEmerald
import com.example.ui.theme.ControlIconActive
import com.example.ui.theme.ControlSurface
import com.example.ui.theme.ControlSurfaceActive
import com.example.ui.theme.EndCallRed
import com.example.ui.theme.MeetBlue
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun CallScreen(
    roomCode: String,
    role: CallRole,
    uiState: MeetingUiState,
    onCopyInvite: () -> Unit,
    onShareInvite: () -> Unit,
    onToggleMic: () -> Unit,
    onToggleCamera: () -> Unit,
    onFlipCamera: () -> Unit,
    onToggleScreenShare: () -> Unit,
    onEndCall: () -> Unit,
    onRequestPermissions: () -> Unit,
    onToggleCollapseCopilot: () -> Unit,
    onToggleExpandCopilotSize: () -> Unit,
    onOpenCoachSettings: () -> Unit,
    onRestartListening: () -> Unit,
    onHoldingMeChanged: (Boolean) -> Unit,
    onSpeakerSelected: (Speaker) -> Unit,
    onSendQuickAction: (prompt: String, label: String) -> Unit,
    onSubmitLiveInput: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onEndCall)

    val isHost = role == CallRole.HOST

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        // 1. Full-screen remote video feed (or active screen-share state)
        if (uiState.isScreenSharing) {
            PresentingScreenView(
                onStopPresenting = onToggleScreenShare,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Image(
                painter = painterResource(id = R.drawable.img_client_video_1797969774659),
                contentDescription = stringResource(R.string.cd_client_video),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Top & bottom subtle gradient scrims so icons and drawer remain razor legible
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(ObsidianBg.copy(alpha = 0.72f), Color.Transparent)
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, ObsidianBg.copy(alpha = 0.88f))
                    )
                )
        )

        // 2. Top Google Meet-style bar (room code, timer, copy/share invite)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .align(Alignment.TopCenter),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = ObsidianBg.copy(alpha = 0.56f),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(onClick = onCopyInvite)
                    .testTag("room_code_chip"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = roomCode,
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                    )
                    Text(
                        text = formatDuration(uiState.callDurationSeconds),
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                    )
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = stringResource(R.string.cd_copy_invite),
                        tint = TextSecondary,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Clean share invite icon button (zero mention of AI on guest or link)
            Surface(
                shape = CircleShape,
                color = ObsidianBg.copy(alpha = 0.56f),
            ) {
                IconButton(
                    onClick = onShareInvite,
                    modifier = Modifier.testTag("share_invite_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = stringResource(R.string.cd_share_invite),
                        tint = TextPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        // 3. Floating self-view corner tile (real CameraX front/back preview)
        SelfViewTile(
            isCameraOn = uiState.isCameraOn,
            hasCameraPermission = uiState.hasCameraPermission,
            useFrontCamera = uiState.useFrontCamera,
            isSpeaking = !uiState.isMicMuted && uiState.audioLevel > 0.2f,
            onFlipCamera = onFlipCamera,
            onRequestPermissions = onRequestPermissions,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 66.dp, end = 16.dp),
        )

        // Subtle remote participant label (top-left under room chip)
        if (!uiState.isScreenSharing) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ObsidianBg.copy(alpha = 0.48f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(top = 68.dp, start = 16.dp),
            ) {
                Text(
                    text = if (isHost) "Client" else "Host",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }

        // 4. Bottom stack: Host-Only Coach Drawer + Google Meet control bar
        // Guests see ZERO coach UI, icons, hints, or branding!
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (isHost) {
                CoachDrawer(
                    copilotSize = uiState.copilotSize,
                    isListening = uiState.isListening,
                    isHoldingMe = uiState.isHoldingMe,
                    isMicMuted = uiState.isMicMuted,
                    audioLevel = uiState.audioLevel,
                    partialTranscript = uiState.partialTranscript,
                    activeSpeaker = uiState.activeSpeaker,
                    speechStatusMessage = uiState.speechStatusMessage,
                    messages = uiState.chatMessages,
                    isAiStreaming = uiState.isAiStreaming,
                    aiErrorMessage = uiState.aiErrorMessage,
                    onToggleCollapse = onToggleCollapseCopilot,
                    onToggleExpandSize = onToggleExpandCopilotSize,
                    onOpenSettings = onOpenCoachSettings,
                    onRestartListening = onRestartListening,
                    onHoldingMeChanged = onHoldingMeChanged,
                    onSpeakerSelected = onSpeakerSelected,
                    onSendQuickAction = onSendQuickAction,
                    onSubmitInput = onSubmitLiveInput,
                )
            }

            // Familiar Google Meet rounded dark bottom control bar
            MeetControlDock(
                isMicMuted = uiState.isMicMuted,
                isCameraOn = uiState.isCameraOn,
                isScreenSharing = uiState.isScreenSharing,
                onToggleMic = onToggleMic,
                onToggleCamera = onToggleCamera,
                onToggleScreenShare = onToggleScreenShare,
                onEndCall = onEndCall,
                modifier = Modifier.navigationBarsPadding(),
            )
        }
    }
}

@Composable
private fun SelfViewTile(
    isCameraOn: Boolean,
    hasCameraPermission: Boolean,
    useFrontCamera: Boolean,
    isSpeaking: Boolean,
    onFlipCamera: () -> Unit,
    onRequestPermissions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ObsidianSurface,
        border = BorderStroke(
            width = if (isSpeaking) 2.dp else 1.dp,
            color = if (isSpeaking) CoachEmerald else Color.White.copy(alpha = 0.22f),
        ),
        shadowElevation = 8.dp,
        modifier = modifier
            .size(width = 104.dp, height = 144.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable {
                if (!hasCameraPermission) {
                    onRequestPermissions()
                } else if (isCameraOn) {
                    onFlipCamera()
                }
            }
            .testTag("self_view_tile"),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                isCameraOn && hasCameraPermission -> {
                    CameraPreviewView(
                        useFrontCamera = useFrontCamera,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                !hasCameraPermission -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(ObsidianSurfaceHigh)
                            .padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VideocamOff,
                            contentDescription = stringResource(R.string.cd_self_video),
                            tint = TextSecondary,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Tap to allow camera",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )
                    }
                }
                else -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(ObsidianSurfaceHigh),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MeetBlue.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "You",
                                style = MaterialTheme.typography.labelLarge,
                                color = MeetBlue,
                            )
                        }
                    }
                }
            }

            // Flip camera badge when camera is actively streaming
            if (isCameraOn && hasCameraPermission) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(ObsidianBg.copy(alpha = 0.62f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Cameraswitch,
                        contentDescription = stringResource(R.string.cd_flip_camera),
                        tint = TextPrimary,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PresentingScreenView(
    onStopPresenting: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.background(ObsidianSurface),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.padding(24.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(MeetBlue.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PresentToAll,
                    contentDescription = null,
                    tint = MeetBlue,
                    modifier = Modifier.size(32.dp),
                )
            }
            Text(
                text = stringResource(R.string.screen_sharing_active),
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
            )
            Button(
                onClick = onStopPresenting,
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MeetBlue,
                    contentColor = ObsidianBg,
                ),
            ) {
                Text(
                    text = stringResource(R.string.screen_sharing_stop),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun MeetControlDock(
    isMicMuted: Boolean,
    isCameraOn: Boolean,
    isScreenSharing: Boolean,
    onToggleMic: () -> Unit,
    onToggleCamera: () -> Unit,
    onToggleScreenShare: () -> Unit,
    onEndCall: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(36.dp),
        color = ObsidianSurface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
        shadowElevation = 10.dp,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundControlButton(
                icon = if (isMicMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                contentDescription = stringResource(R.string.cd_mute_mic),
                isInverted = isMicMuted,
                onClick = onToggleMic,
                testTag = "mute_mic_button",
            )
            RoundControlButton(
                icon = if (isCameraOn) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                contentDescription = stringResource(R.string.cd_toggle_camera),
                isInverted = !isCameraOn,
                onClick = onToggleCamera,
                testTag = "toggle_camera_button",
            )
            RoundControlButton(
                icon = if (isScreenSharing) Icons.Rounded.StopScreenShare else Icons.Rounded.PresentToAll,
                contentDescription = stringResource(R.string.cd_share_screen),
                isHighlighted = isScreenSharing,
                onClick = onToggleScreenShare,
                testTag = "share_screen_button",
            )

            // Distinctive Meet red End Call pill
            Surface(
                shape = CircleShape,
                color = EndCallRed,
                modifier = Modifier
                    .size(width = 64.dp, height = 52.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onEndCall)
                    .testTag("end_call_button"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.CallEnd,
                        contentDescription = stringResource(R.string.cd_end_call),
                        tint = TextPrimary,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun RoundControlButton(
    icon: ImageVector,
    contentDescription: String,
    isInverted: Boolean = false,
    isHighlighted: Boolean = false,
    onClick: () -> Unit,
    testTag: String,
) {
    val bgColor = when {
        isInverted -> ControlSurfaceActive
        isHighlighted -> MeetBlue
        else -> ControlSurface
    }
    val tintColor = when {
        isInverted -> ControlIconActive
        isHighlighted -> ObsidianBg
        else -> TextPrimary
    }

    Surface(
        shape = CircleShape,
        color = bgColor,
        modifier = Modifier
            .size(52.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tintColor,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

private fun formatDuration(totalSeconds: Long): String {
    val mins = totalSeconds / 60
    val secs = totalSeconds % 60
    return "%02d:%02d".format(mins, secs)
}
