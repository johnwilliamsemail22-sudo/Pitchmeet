package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ChatMessage
import com.example.data.CopilotSize
import com.example.data.Speaker
import com.example.ui.theme.CoachAmber
import com.example.ui.theme.CoachEmerald
import com.example.ui.theme.CoachEmeraldContainer
import com.example.ui.theme.EndCallRed
import com.example.ui.theme.GlassPanelBg
import com.example.ui.theme.MeetBlue
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianSurfaceBorder
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@Composable
fun CoachDrawer(
    copilotSize: CopilotSize,
    isListening: Boolean,
    isHoldingMe: Boolean,
    isMicMuted: Boolean,
    audioLevel: Float,
    partialTranscript: String,
    activeSpeaker: Speaker,
    speechStatusMessage: String?,
    messages: List<ChatMessage>,
    isAiStreaming: Boolean,
    aiErrorMessage: String?,
    onToggleCollapse: () -> Unit,
    onToggleExpandSize: () -> Unit,
    onOpenSettings: () -> Unit,
    onRestartListening: () -> Unit,
    onHoldingMeChanged: (Boolean) -> Unit,
    onSpeakerSelected: (Speaker) -> Unit,
    onSendQuickAction: (prompt: String, label: String) -> Unit,
    onSubmitInput: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isVisible = copilotSize != CopilotSize.COLLAPSED
    val listMaxHeight = if (copilotSize == CopilotSize.EXPANDED) 270.dp else 118.dp
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, messages.lastOrNull()?.text) {
        if (messages.isNotEmpty() && isVisible) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = GlassPanelBg.copy(alpha = 0.92f),
        border = BorderStroke(
            width = if (isHoldingMe) 1.5.dp else 1.dp,
            color = when {
                isHoldingMe -> CoachEmerald
                isListening && !isMicMuted -> MeetBlue.copy(alpha = 0.45f)
                else -> ObsidianSurfaceBorder.copy(alpha = 0.8f)
            },
        ),
        shadowElevation = 8.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("coach_drawer"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Compact single-row header — never blocks the screen
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleCollapse)
                    .padding(start = 12.dp, end = 2.dp, top = 2.dp, bottom = 2.dp)
                    .testTag("coach_drawer_header"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LiveListeningDot(
                    isListening = isListening && !isMicMuted,
                    isHoldingMe = isHoldingMe,
                    audioLevel = audioLevel,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "AI Copilot",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                )
                Spacer(modifier = Modifier.width(8.dp))
                val statusLabel = when {
                    isHoldingMe -> "You talking"
                    isAiStreaming -> "Typing…"
                    isMicMuted -> "Muted"
                    isListening -> "Client mic"
                    else -> "Tap to listen"
                }
                val statusBg = when {
                    isHoldingMe -> CoachEmerald
                    isListening && !isMicMuted -> MeetBlue.copy(alpha = 0.22f)
                    else -> CoachAmber.copy(alpha = 0.2f)
                }
                val statusFg = when {
                    isHoldingMe -> ObsidianBg
                    isListening && !isMicMuted -> MeetBlue
                    else -> CoachAmber
                }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .background(statusBg)
                        .clickable(onClick = onRestartListening)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                        .testTag("coach_listen_status_pill"),
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = statusFg,
                        maxLines = 1,
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                if (isVisible) {
                    IconButton(
                        onClick = onToggleExpandSize,
                        modifier = Modifier.testTag("coach_size_button"),
                    ) {
                        Icon(
                            imageVector = if (copilotSize == CopilotSize.EXPANDED) {
                                Icons.Rounded.CloseFullscreen
                            } else {
                                Icons.Rounded.OpenInFull
                            },
                            contentDescription = "Resize chat",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("coach_settings_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = "Goal and behavior",
                        tint = TextSecondary,
                        modifier = Modifier.size(19.dp),
                    )
                }

                IconButton(
                    onClick = onToggleCollapse,
                    modifier = Modifier.testTag("coach_toggle_button"),
                ) {
                    Icon(
                        imageVector = if (isVisible) {
                            Icons.Rounded.KeyboardArrowDown
                        } else {
                            Icons.Rounded.KeyboardArrowUp
                        },
                        contentDescription = "Hide or show AI copilot",
                        tint = TextPrimary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            if (isAiStreaming) {
                LinearProgressIndicator(
                    color = CoachEmerald,
                    trackColor = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .padding(horizontal = 12.dp),
                )
            }

            AnimatedVisibility(
                visible = isVisible,
                enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                exit = shrinkVertically(spring(stiffness = Spring.StiffnessMedium)) + fadeOut(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!aiErrorMessage.isNullOrBlank()) {
                        Text(
                            text = aiErrorMessage,
                            style = MaterialTheme.typography.labelSmall,
                            color = EndCallRed,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }

                    // Scrollable streaming ChatGPT-style thread (capped height so video stays clear!)
                    if (messages.isEmpty()) {
                        Text(
                            text = "Listening for the client. Hold the button below whenever YOU talk so the AI knows it's you.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 44.dp, max = listMaxHeight),
                        ) {
                            items(messages, key = { it.id }) { msg ->
                                ChatBubble(message = msg, compact = true)
                            }
                        }
                    }

                    // Live partial speech preview
                    val livePreview = partialTranscript.ifBlank { speechStatusMessage.orEmpty() }
                    if (livePreview.isNotBlank()) {
                        Text(
                            text = if (isHoldingMe) "You: $livePreview" else livePreview,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isHoldingMe) CoachEmerald else MeetBlue,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }

                    // Ergonomic Push-to-Talk button: Hold when YOU speak so AI distinguishes You vs Client
                    HoldToSpeakButton(
                        isHoldingMe = isHoldingMe,
                        isListening = isListening && !isMicMuted,
                        onHoldingChanged = onHoldingMeChanged,
                    )

                    // One-tap smart action chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        QuickChip("Answer them") {
                            onSendQuickAction(
                                "Give me the exact short, natural answer to say right now to what the client just asked or said.",
                                "Answer them",
                            )
                        }
                        QuickChip("Close it") {
                            onSendQuickAction(
                                "Give me one confident, friendly line to close the deal or lock in the next step right now.",
                                "Close it",
                            )
                        }
                        QuickChip("Objection") {
                            onSendQuickAction(
                                "They're hesitating or pushing back. Give me a calm, direct reply to handle it without being pushy.",
                                "Handle objection",
                            )
                        }
                        QuickChip("Shorter") {
                            onSendQuickAction(
                                "Rewrite that in one ultra-short natural sentence I can say out loud.",
                                "Make it shorter",
                            )
                        }
                    }

                    // Dual-mode composer: Client quote OR direct chat question to AI
                    LiveCallComposer(
                        activeSpeaker = activeSpeaker,
                        onSpeakerSelected = onSpeakerSelected,
                        onSubmit = onSubmitInput,
                    )
                }
            }
        }
    }
}

@Composable
private fun HoldToSpeakButton(
    isHoldingMe: Boolean,
    isListening: Boolean,
    onHoldingChanged: (Boolean) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val currentCallback by rememberUpdatedState(onHoldingChanged)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = when {
            isHoldingMe -> CoachEmerald
            else -> CoachEmeraldContainer.copy(alpha = 0.78f)
        },
        border = BorderStroke(
            width = if (isHoldingMe) 2.dp else 1.dp,
            color = if (isHoldingMe) Color.White.copy(alpha = 0.5f) else CoachEmerald.copy(alpha = 0.45f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(16.dp))
            .semantics {
                role = Role.Button
                contentDescription = "Hold while you speak so the AI knows it is you talking instead of the client"
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    currentCallback(true)
                    try {
                        waitForUpOrCancellation()
                    } finally {
                        currentCallback(false)
                    }
                }
            }
            .testTag("hold_to_speak_me_button"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = if (isHoldingMe) Icons.Rounded.RecordVoiceOver else Icons.Rounded.Mic,
                contentDescription = null,
                tint = if (isHoldingMe) ObsidianBg else CoachEmerald,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = when {
                    isHoldingMe -> "Speaking as YOU… release when done"
                    !isListening -> "Hold when I speak (mic paused)"
                    else -> "Hold when I speak  ·  Now hearing: Client"
                },
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                ),
                color = if (isHoldingMe) ObsidianBg else TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun QuickChip(
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ObsidianSurfaceHigh.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, ObsidianSurfaceBorder.copy(alpha = 0.7f)),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
            color = TextPrimary,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun LiveListeningDot(
    isListening: Boolean,
    isHoldingMe: Boolean,
    audioLevel: Float,
) {
    val pulseTransition = rememberInfiniteTransition(label = "listenPulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulseAlpha",
    )
    val dotColor = when {
        isHoldingMe -> CoachEmerald
        isListening -> MeetBlue
        else -> CoachAmber
    }
    val scaleAlpha = if (isListening || isHoldingMe) {
        (pulseAlpha + audioLevel * 0.25f).coerceIn(0.45f, 1f)
    } else {
        0.7f
    }

    Box(
        modifier = Modifier
            .size(9.dp)
            .alpha(scaleAlpha)
            .clip(CircleShape)
            .background(dotColor),
    )
}

@Composable
private fun LiveCallComposer(
    activeSpeaker: Speaker,
    onSpeakerSelected: (Speaker) -> Unit,
    onSubmit: (String) -> Unit,
) {
    var draft by remember { mutableStateOf("") }
    val isClient = activeSpeaker == Speaker.CLIENT

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(ObsidianSurfaceHigh.copy(alpha = 0.9f))
            .padding(start = 6.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(10.dp))
                .background(if (isClient) MeetBlue.copy(alpha = 0.2f) else CoachEmerald.copy(alpha = 0.2f))
                .clickable {
                    onSpeakerSelected(if (isClient) Speaker.ME else Speaker.CLIENT)
                }
                .padding(horizontal = 9.dp, vertical = 6.dp),
        ) {
            Text(
                text = if (isClient) "Client" else "Ask AI",
                style = MaterialTheme.typography.labelSmall,
                color = if (isClient) MeetBlue else CoachEmerald,
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 8.dp),
        ) {
            if (draft.isEmpty()) {
                Text(
                    text = if (isClient) "What did they say?" else "Ask AI anything…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = draft,
                onValueChange = { draft = it },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary),
                cursorBrush = SolidColor(CoachEmerald),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(
                    onSend = {
                        if (draft.isNotBlank()) {
                            onSubmit(draft)
                            draft = ""
                        }
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("manual_quote_input"),
            )
        }

        IconButton(
            onClick = {
                if (draft.isNotBlank()) {
                    onSubmit(draft)
                    draft = ""
                }
            },
            enabled = draft.isNotBlank(),
            modifier = Modifier.testTag("send_quote_button"),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Send,
                contentDescription = "Send",
                tint = if (draft.isNotBlank()) CoachEmerald else TextTertiary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
