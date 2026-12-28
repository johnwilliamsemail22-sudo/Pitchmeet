package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ChatMessage
import com.example.data.ChatRole
import com.example.data.PitchContext
import com.example.ui.theme.CoachEmerald
import com.example.ui.theme.CoachEmeraldContainer
import com.example.ui.theme.EndCallRed
import com.example.ui.theme.MeetBlue
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceBorder
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@Composable
fun ChatScreen(
    messages: List<ChatMessage>,
    pitchContext: PitchContext,
    isAiStreaming: Boolean,
    isVoiceListening: Boolean,
    partialTranscript: String,
    aiErrorMessage: String?,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onClearChat: () -> Unit,
    onToggleVoice: () -> Unit,
    onSendMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, messages.lastOrNull()?.text) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .imePadding(),
    ) {
        // Top Header
        Surface(
            color = ObsidianSurface,
            border = BorderStroke(1.dp, ObsidianSurfaceBorder.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("chat_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = TextPrimary,
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = CoachEmerald,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "AI Copilot",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                    }
                    Text(
                        text = pitchContext.goal.ifBlank { "Ask anything or tap Goal & Style to customize" },
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("chat_settings_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = "AI goal and behavior",
                        tint = CoachEmerald,
                    )
                }

                if (messages.isNotEmpty()) {
                    IconButton(
                        onClick = onClearChat,
                        modifier = Modifier.testTag("chat_clear_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteSweep,
                            contentDescription = "Clear chat",
                            tint = TextSecondary,
                        )
                    }
                }
            }
        }

        // Conversation Stream
        if (messages.isEmpty()) {
            ChatEmptyState(
                onStarterClick = onSendMessage,
                onOpenSettings = onOpenSettings,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
        } else {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                items(messages, key = { it.id }) { message ->
                    ChatBubble(message = message)
                }
            }
        }

        if (!aiErrorMessage.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(EndCallRed.copy(alpha = 0.16f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(
                    text = aiErrorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextPrimary,
                )
            }
        }

        if (isVoiceListening) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(CoachEmerald),
                )
                Text(
                    text = partialTranscript.ifBlank { "Listening — speak naturally…" },
                    style = MaterialTheme.typography.labelMedium,
                    color = CoachEmerald,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Bottom ChatGPT-style Composer
        Surface(
            color = ObsidianSurface,
            border = BorderStroke(1.dp, ObsidianSurfaceBorder.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Voice talk button
                Surface(
                    shape = CircleShape,
                    color = if (isVoiceListening) EndCallRed else ObsidianSurfaceHigh,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onToggleVoice)
                        .testTag("chat_voice_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isVoiceListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = if (isVoiceListening) "Stop listening" else "Speak message",
                            tint = if (isVoiceListening) TextPrimary else CoachEmerald,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                // Input pill
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(24.dp))
                        .background(ObsidianSurfaceHigh)
                        .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 8.dp),
                    ) {
                        if (draft.isEmpty()) {
                            Text(
                                text = "Ask anything or tell me what to do…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            maxLines = 4,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary),
                            cursorBrush = SolidColor(CoachEmerald),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(
                                onSend = {
                                    if (draft.isNotBlank() && !isAiStreaming) {
                                        onSendMessage(draft)
                                        draft = ""
                                    }
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("chat_input"),
                        )
                    }

                    IconButton(
                        onClick = {
                            if (draft.isNotBlank()) {
                                onSendMessage(draft)
                                draft = ""
                            }
                        },
                        enabled = draft.isNotBlank(),
                        modifier = Modifier.testTag("chat_send_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send",
                            tint = if (draft.isNotBlank()) CoachEmerald else TextTertiary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatEmptyState(
    onStarterClick: (String) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val starters = listOf(
        "The client asked how much it costs — what should I say?",
        "Write a short, natural way to close the deal",
        "Act as a direct sales closer for my next replies",
        "Help me explain why a redesign brings more customers",
    )

    Column(
        modifier = modifier.padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(CoachEmeraldContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = CoachEmerald,
                modifier = Modifier.size(28.dp),
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Talk to your AI about anything",
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Get direct answers, closing lines, or tell me your exact goal and how you want me to behave.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
        )
        Spacer(modifier = Modifier.height(18.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            starters.forEach { prompt ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ObsidianSurface,
                    border = BorderStroke(1.dp, ObsidianSurfaceBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onStarterClick(prompt) },
                ) {
                    Text(
                        text = prompt,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .clickable(onClick = onOpenSettings)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Tune,
                contentDescription = null,
                tint = CoachEmerald,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = "Customize my goal & behavior",
                style = MaterialTheme.typography.labelLarge,
                color = CoachEmerald,
            )
        }
    }
}

@Composable
fun ChatBubble(
    message: ChatMessage,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val isRight = message.role == ChatRole.USER
    val bgColor = when (message.role) {
        ChatRole.USER -> CoachEmeraldContainer.copy(alpha = 0.85f)
        ChatRole.CLIENT -> MeetBlue.copy(alpha = 0.16f)
        ChatRole.ASSISTANT -> ObsidianSurfaceHigh.copy(alpha = if (compact) 0.9f else 1f)
    }
    val borderColor = when (message.role) {
        ChatRole.USER -> CoachEmerald.copy(alpha = 0.35f)
        ChatRole.CLIENT -> MeetBlue.copy(alpha = 0.32f)
        ChatRole.ASSISTANT -> ObsidianSurfaceBorder.copy(alpha = 0.6f)
    }
    val label = when (message.role) {
        ChatRole.USER -> null
        ChatRole.CLIENT -> "CLIENT"
        ChatRole.ASSISTANT -> null
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = if (isRight) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isRight) 16.dp else 4.dp,
                bottomEnd = if (isRight) 4.dp else 16.dp,
            ),
            color = bgColor,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier.widthIn(max = if (compact) 320.dp else 340.dp),
        ) {
            Column(
                modifier = Modifier.padding(
                    horizontal = if (compact) 11.dp else 14.dp,
                    vertical = if (compact) 8.dp else 10.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (label != null) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.7.sp,
                        ),
                        color = MeetBlue,
                    )
                }
                val displayText = if (message.text.isEmpty() && message.isStreaming) {
                    "Thinking…"
                } else if (message.isStreaming) {
                    "${message.text} ▍"
                } else {
                    message.text
                }
                Text(
                    text = displayText,
                    style = if (compact) {
                        MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, lineHeight = 19.sp)
                    } else {
                        MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 22.sp)
                    },
                    color = if (message.text.isEmpty() && message.isStreaming) TextSecondary else TextPrimary,
                )
            }
        }
    }
}
