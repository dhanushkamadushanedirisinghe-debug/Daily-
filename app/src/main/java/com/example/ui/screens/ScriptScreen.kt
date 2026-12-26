package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Face3
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AiGenerationState
import com.example.model.AiProvider
import com.example.model.ScriptSubTab
import com.example.model.StoryboardScene
import com.example.model.VoiceoverProfile
import com.example.ui.StudioUiState
import com.example.ui.components.AiErrorBanner
import com.example.ui.components.StudioSectionHeader
import com.example.util.ExportShareHelper

@Composable
fun ScriptScreen(
    uiState: StudioUiState,
    onSelectSubTab: (ScriptSubTab) -> Unit,
    onScriptChanged: (String) -> Unit,
    onGenerateTemplate: () -> Unit,
    onEnhanceWithAi: () -> Unit,
    onAiProviderSelected: (AiProvider) -> Unit,
    onDismissAiError: () -> Unit,
    onPlayFullVoiceover: (VoiceoverProfile) -> Unit,
    onPlaySceneVoiceover: (StoryboardScene, VoiceoverProfile) -> Unit,
    buildSrt: () -> String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isAiBusy = uiState.aiState is AiGenerationState.Loading ||
        uiState.aiState is AiGenerationState.Streaming
    val aiErrorMessage = (uiState.aiState as? AiGenerationState.Error)?.message

    val saveTxtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            runCatching {
                val out = context.contentResolver.openOutputStream(uri)
                    ?: throw IllegalStateException("Could not open selected destination.")
                out.use { stream ->
                    stream.write(uiState.scriptText.toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(context, context.getString(R.string.file_saved), Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                Toast.makeText(
                    context,
                    context.getString(R.string.file_save_failed, err.localizedMessage ?: "Error"),
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    val saveSrtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/x-subrip")
    ) { uri ->
        if (uri != null) {
            runCatching {
                val out = context.contentResolver.openOutputStream(uri)
                    ?: throw IllegalStateException("Could not open selected destination.")
                out.use { stream ->
                    stream.write(buildSrt().toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(context, context.getString(R.string.file_saved), Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                Toast.makeText(
                    context,
                    context.getString(R.string.file_save_failed, err.localizedMessage ?: "Error"),
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            StudioSectionHeader(
                icon = Icons.Rounded.AutoStories,
                title = if (uiState.scriptSubTab == ScriptSubTab.VOICEOVER) {
                    stringResource(R.string.subtab_voiceover)
                } else {
                    stringResource(R.string.subtab_storyboard)
                },
                badge = if (uiState.isAiScript) {
                    "${uiState.lastAiProvider?.badge ?: uiState.aiProvider.badge} • ${uiState.scenes.size} SCENES"
                } else {
                    "${uiState.scenes.size} SCENES"
                }
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = uiState.scriptSubTab == ScriptSubTab.VOICEOVER,
                    onClick = { onSelectSubTab(ScriptSubTab.VOICEOVER) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.Description,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier.testTag("subtab_voiceover")
                ) {
                    Text(stringResource(R.string.subtab_voiceover))
                }

                SegmentedButton(
                    selected = uiState.scriptSubTab == ScriptSubTab.STORYBOARD,
                    onClick = { onSelectSubTab(ScriptSubTab.STORYBOARD) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.Movie,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier.testTag("subtab_storyboard")
                ) {
                    Text(stringResource(R.string.subtab_storyboard))
                }
            }

            AiErrorBanner(
                visible = aiErrorMessage != null,
                message = aiErrorMessage.orEmpty(),
                onRetry = onEnhanceWithAi,
                onDismiss = onDismissAiError
            )

            when (uiState.scriptSubTab) {
                ScriptSubTab.VOICEOVER -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        OutlinedTextField(
                            value = uiState.scriptText,
                            onValueChange = onScriptChanged,
                            label = { Text(stringResource(R.string.label_script_editor)) },
                            placeholder = { Text(stringResource(R.string.hint_script_editor)) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                            ),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 210.dp)
                                .testTag("script_editor_input")
                        )

                        // Separate Friendly Boy & Friendly Girl Voiceover Deck
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VolumeUp,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.label_voiceover_host),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    val boyPlaying = uiState.speakingProfile == VoiceoverProfile.FRIENDLY_BOY && uiState.speakingSceneNumber == null
                                    val girlPlaying = uiState.speakingProfile == VoiceoverProfile.FRIENDLY_GIRL && uiState.speakingSceneNumber == null

                                    FilledTonalButton(
                                        onClick = { onPlayFullVoiceover(VoiceoverProfile.FRIENDLY_BOY) },
                                        shape = MaterialTheme.shapes.medium,
                                        colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.primary
                                        ),
                                        contentPadding = PaddingValues(vertical = 13.dp, horizontal = 12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("script_boy_voice_button")
                                    ) {
                                        Icon(
                                            imageVector = if (boyPlaying) Icons.Rounded.Stop else Icons.Rounded.Face,
                                            contentDescription = stringResource(R.string.cd_play_boy_voice),
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = if (boyPlaying) stringResource(R.string.action_stop_voice) else stringResource(R.string.voiceover_friendly_boy),
                                            maxLines = 1
                                        )
                                    }

                                    FilledTonalButton(
                                        onClick = { onPlayFullVoiceover(VoiceoverProfile.FRIENDLY_GIRL) },
                                        shape = MaterialTheme.shapes.medium,
                                        colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                            contentColor = MaterialTheme.colorScheme.tertiary
                                        ),
                                        contentPadding = PaddingValues(vertical = 13.dp, horizontal = 12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("script_girl_voice_button")
                                    ) {
                                        Icon(
                                            imageVector = if (girlPlaying) Icons.Rounded.Stop else Icons.Rounded.Face3,
                                            contentDescription = stringResource(R.string.cd_play_girl_voice),
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = if (girlPlaying) stringResource(R.string.action_stop_voice) else stringResource(R.string.voiceover_friendly_girl),
                                            maxLines = 1
                                        )
                                    }
                                }
                                if (!uiState.voiceStatusMessage.isNullOrBlank()) {
                                    Text(
                                        text = uiState.voiceStatusMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                        }

                        // AI Provider Switch (Gemini AI / Claude AI) + Enhance Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AiProvider.entries.forEach { provider ->
                                val selected = uiState.aiProvider == provider
                                OutlinedButton(
                                    onClick = { onAiProviderSelected(provider) },
                                    shape = MaterialTheme.shapes.small,
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) {
                                            if (provider == AiProvider.CLAUDE) {
                                                MaterialTheme.colorScheme.secondary
                                            } else {
                                                MaterialTheme.colorScheme.primary
                                            }
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        }
                                    ),
                                    contentPadding = PaddingValues(vertical = 10.dp, horizontal = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("script_provider_${provider.name.lowercase()}")
                                ) {
                                    Text(
                                        text = provider.label,
                                        color = if (selected) {
                                            if (provider == AiProvider.CLAUDE) {
                                                MaterialTheme.colorScheme.secondary
                                            } else {
                                                MaterialTheme.colorScheme.primary
                                            }
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onEnhanceWithAi,
                                enabled = !isAiBusy,
                                shape = MaterialTheme.shapes.medium,
                                contentPadding = PaddingValues(vertical = 13.dp, horizontal = 14.dp),
                                modifier = Modifier
                                    .weight(1.3f)
                                    .testTag("enhance_ai_button")
                            ) {
                                if (isAiBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Generating…")
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Enhance (${uiState.aiProvider.shortLabel})")
                                }
                            }

                            FilledTonalButton(
                                onClick = onGenerateTemplate,
                                shape = MaterialTheme.shapes.medium,
                                contentPadding = PaddingValues(vertical = 13.dp, horizontal = 12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("quick_script_button")
                            ) {
                                Text(stringResource(R.string.action_template_script))
                            }
                        }

                        // Export & Share Panel
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Export Script & Subtitles",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            ExportShareHelper.copyText(
                                                context,
                                                "Voiceover Script",
                                                uiState.scriptText
                                            )
                                        },
                                        enabled = uiState.scriptText.isNotBlank(),
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("copy_script_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.action_copy_script))
                                    }

                                    FilledTonalButton(
                                        onClick = { saveTxtLauncher.launch("voiceover-script.txt") },
                                        enabled = uiState.scriptText.isNotBlank(),
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("save_txt_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Download,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.action_save_txt))
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilledTonalButton(
                                        onClick = { saveSrtLauncher.launch("subtitles.srt") },
                                        enabled = uiState.scriptText.isNotBlank(),
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("save_srt_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Subtitles,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.action_save_srt))
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            ExportShareHelper.shareTextFile(
                                                context = context,
                                                fileName = "subtitles.srt",
                                                content = buildSrt(),
                                                mimeType = "text/plain",
                                                chooserTitle = context.getString(R.string.share_srt_title)
                                            )
                                        },
                                        enabled = uiState.scriptText.isNotBlank(),
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("share_srt_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Share,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.action_share_srt))
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }

                ScriptSubTab.STORYBOARD -> {
                    if (uiState.scenes.isEmpty()) {
                        EmptyStoryboardCard(
                            onGenerateAi = onEnhanceWithAi,
                            isAiBusy = isAiBusy
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(bottom = 16.dp)
                        ) {
                            itemsIndexed(
                                items = uiState.scenes,
                                key = { idx, scene -> "${idx}_${scene.sceneNumber}" }
                            ) { _, scene ->
                                StoryboardSceneCard(
                                    scene = scene,
                                    isAiGenerated = uiState.isAiScript,
                                    speakingProfile = if (uiState.speakingSceneNumber == scene.sceneNumber) {
                                        uiState.speakingProfile
                                    } else {
                                        null
                                    },
                                    onPlayVoice = { profile -> onPlaySceneVoiceover(scene, profile) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StoryboardSceneCard(
    scene: StoryboardScene,
    isAiGenerated: Boolean,
    speakingProfile: VoiceoverProfile?,
    onPlayVoice: (VoiceoverProfile) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("storyboard_scene_${scene.sceneNumber}"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (speakingProfile != null) 1.5.dp else 1.dp,
            color = when (speakingProfile) {
                VoiceoverProfile.FRIENDLY_BOY -> MaterialTheme.colorScheme.primary
                VoiceoverProfile.FRIENDLY_GIRL -> MaterialTheme.colorScheme.tertiary
                null -> MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = stringResource(R.string.scene_label, scene.sceneNumber),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Text(
                        text = "${scene.startSeconds}s → ${scene.endSeconds}s",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isAiGenerated) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    }
                ) {
                    Text(
                        text = scene.emotion.replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isAiGenerated) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = scene.narration,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainerLowest
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Videocam,
                        contentDescription = stringResource(R.string.cd_scene_badge),
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .size(16.dp)
                    )
                    Text(
                        text = "${stringResource(R.string.visual_label)}: ${scene.visualDirection}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Separate Boy / Girl Voiceover Preview Buttons per Scene
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val boyActive = speakingProfile == VoiceoverProfile.FRIENDLY_BOY
                val girlActive = speakingProfile == VoiceoverProfile.FRIENDLY_GIRL

                OutlinedButton(
                    onClick = { onPlayVoice(VoiceoverProfile.FRIENDLY_BOY) },
                    shape = MaterialTheme.shapes.small,
                    contentPadding = PaddingValues(vertical = 8.dp, horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("scene_${scene.sceneNumber}_boy_voice")
                ) {
                    Icon(
                        imageVector = if (boyActive) Icons.Rounded.Stop else Icons.Rounded.Face,
                        contentDescription = stringResource(R.string.cd_play_boy_voice),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (boyActive) "Stop" else "Boy Voice",
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                OutlinedButton(
                    onClick = { onPlayVoice(VoiceoverProfile.FRIENDLY_GIRL) },
                    shape = MaterialTheme.shapes.small,
                    contentPadding = PaddingValues(vertical = 8.dp, horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("scene_${scene.sceneNumber}_girl_voice")
                ) {
                    Icon(
                        imageVector = if (girlActive) Icons.Rounded.Stop else Icons.Rounded.Face3,
                        contentDescription = stringResource(R.string.cd_play_girl_voice),
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (girlActive) "Stop" else "Girl Voice",
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyStoryboardCard(
    onGenerateAi: () -> Unit,
    isAiBusy: Boolean
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Movie,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                modifier = Modifier.size(44.dp)
            )
            Text(
                text = stringResource(R.string.empty_storyboard_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.empty_storyboard_tip),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onGenerateAi,
                enabled = !isAiBusy,
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.action_generate_ai),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
