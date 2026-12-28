package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PitchContext
import com.example.ui.theme.CoachEmerald
import com.example.ui.theme.CoachEmeraldContainer
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceBorder
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

private val BEHAVIOR_PRESETS = listOf(
    "Direct Closer" to "Be confident, short, and direct. Always answer client questions first and smoothly guide toward closing the deal. Never spam follow-up questions.",
    "Friendly Helper" to "Sound warm, casual, and helpful like a trusted friend. Answer simply with zero pushiness.",
    "Short & Punchy" to "Give me only 1–2 short sentences I can read out loud fast. No fluff.",
    "Free Chat" to "Act like ChatGPT — chat freely about any topic, brainstorm, rewrite, or coach me whenever I ask.",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PreCallContextSheet(
    initialContext: PitchContext,
    onDismiss: () -> Unit,
    onSave: (
        goal: String,
        behavior: String,
        offerSummary: String,
        focusNotes: String,
        inviteBaseDomain: String,
    ) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var goal by remember(initialContext) { mutableStateOf(initialContext.goal) }
    var behavior by remember(initialContext) { mutableStateOf(initialContext.behavior) }
    var offerSummary by remember(initialContext) { mutableStateOf(initialContext.offerSummary) }
    var focusNotes by remember(initialContext) { mutableStateOf(initialContext.focusNotes) }
    var inviteBaseDomain by remember(initialContext) { mutableStateOf(initialContext.inviteBaseDomain) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = CoachEmerald,
        unfocusedBorderColor = ObsidianSurfaceBorder,
        focusedContainerColor = ObsidianSurfaceHigh,
        unfocusedContainerColor = ObsidianSurfaceHigh,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        cursorColor = CoachEmerald,
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurface,
        contentColor = TextPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .navigationBarsPadding(),
        ) {
            Text(
                text = "AI Goal & Behavior",
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Tell the AI exactly what you want to achieve and how it should respond to you. Only you see this.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
            )

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "What do you want to achieve?",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = goal,
                onValueChange = { goal = it },
                minLines = 2,
                maxLines = 4,
                placeholder = {
                    Text(
                        text = "e.g. Answer questions clearly and close the client on a $2.5k site redesign",
                        color = TextTertiary,
                    )
                },
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("goal_input"),
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "How should the AI behave?",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
            )
            Spacer(modifier = Modifier.height(8.dp))

            // Quick style presets
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BEHAVIOR_PRESETS.forEach { (title, prompt) ->
                    val active = behavior.trim() == prompt
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (active) CoachEmeraldContainer else ObsidianSurfaceHigh,
                        border = BorderStroke(
                            1.dp,
                            if (active) CoachEmerald else ObsidianSurfaceBorder,
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { behavior = prompt },
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) CoachEmerald else TextPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = behavior,
                onValueChange = { behavior = it },
                minLines = 2,
                maxLines = 5,
                placeholder = {
                    Text(
                        text = "e.g. Answer directly, don't spam questions, speak casually, help me close when ready.",
                        color = TextTertiary,
                    )
                },
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("behavior_input"),
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Your offer / context (optional)",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = offerSummary,
                onValueChange = { offerSummary = it },
                minLines = 2,
                maxLines = 4,
                placeholder = {
                    Text(
                        text = "e.g. Mobile-first website redesign, $2.5k flat, 2-week turnaround",
                        color = TextTertiary,
                    )
                },
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("offer_summary_input"),
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Extra notes / objections (optional)",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = focusNotes,
                onValueChange = { focusNotes = it },
                minLines = 2,
                maxLines = 3,
                placeholder = {
                    Text(
                        text = "e.g. Clients worry about price or downtime",
                        color = TextTertiary,
                    )
                },
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("focus_notes_input"),
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Your real invite link domain (optional)",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Paste your deployed Vercel link (e.g. my-calls.vercel.app) to send short /m/code links. Leave blank to share just a clean 6-letter code.",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = inviteBaseDomain,
                onValueChange = { inviteBaseDomain = it },
                singleLine = true,
                placeholder = {
                    Text(
                        text = "e.g. my-calls.vercel.app",
                        color = TextTertiary,
                    )
                },
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("invite_domain_input"),
            )

            Spacer(modifier = Modifier.height(22.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                ) {
                    Text(
                        text = stringResource(R.string.close),
                        color = TextSecondary,
                    )
                }
                Button(
                    onClick = {
                        onSave(goal, behavior, offerSummary, focusNotes, inviteBaseDomain)
                    },
                    shape = RoundedCornerShape(25.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CoachEmerald,
                        contentColor = ObsidianBg,
                    ),
                    modifier = Modifier
                        .weight(1.4f)
                        .height(50.dp)
                        .testTag("save_context_button"),
                ) {
                    Text(
                        text = "Save Instructions",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
