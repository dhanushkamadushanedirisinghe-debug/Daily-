package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Face3
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.widget.Toast
import com.example.R
import com.example.model.AnimationStyle
import com.example.model.BackdropTheme
import com.example.model.ExportState
import com.example.model.StageLayout
import com.example.model.StudioPalettes
import com.example.model.VideoFormat
import com.example.model.VoiceoverProfile
import com.example.model.formatDurationLabel
import com.example.render.SceneRenderer
import com.example.ui.StudioUiState
import com.example.ui.components.PaletteSwatchRow
import com.example.ui.components.StudioSectionHeader
import com.example.util.ExportShareHelper
import java.io.File

@Composable
fun PreviewScreen(
    uiState: StudioUiState,
    onTogglePlayback: () -> Unit,
    onRestartPlayback: () -> Unit,
    onSeek: (Float) -> Unit,
    onAdvanceFrame: (Float) -> Unit,
    onSelectPalette: (Int) -> Unit,
    onSelectStyle: (AnimationStyle) -> Unit,
    onSelectBackdrop: (BackdropTheme) -> Unit,
    onSelectLayout: (StageLayout) -> Unit,
    onShuffleLook: () -> Unit,
    onToggleAutoTheme: (Boolean) -> Unit,
    onSelectFormat: (VideoFormat) -> Unit,
    onPlayVoiceover: (VoiceoverProfile) -> Unit,
    onStartExport: () -> Unit,
    onCancelExport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    // Drive smooth frame animation only while playing
    LaunchedEffect(uiState.isPlaying) {
        if (!uiState.isPlaying) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val deltaSec = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.1f)
                    onAdvanceFrame(deltaSec)
                }
                lastNanos = frameNanos
            }
        }
    }

    val saveMp4Launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("video/mp4")
    ) { targetUri ->
        val completed = uiState.exportState as? ExportState.Completed ?: return@rememberLauncherForActivityResult
        if (targetUri != null) {
            coroutineScope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        val out = context.contentResolver.openOutputStream(targetUri)
                            ?: throw IllegalStateException("Could not open selected destination.")
                        out.use { stream ->
                            completed.file.inputStream().use { input -> input.copyTo(stream) }
                        }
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
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 700.dp

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    VideoStageCanvas(
                        uiState = uiState,
                        modifier = if (uiState.videoFormat.isLandscape) {
                            Modifier
                                .fillMaxWidth()
                                .aspectRatio(uiState.videoFormat.aspectRatio)
                        } else {
                            Modifier
                                .fillMaxHeight()
                                .aspectRatio(uiState.videoFormat.aspectRatio)
                        }
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1.1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    PreviewControlPanel(
                        uiState = uiState,
                        onTogglePlayback = onTogglePlayback,
                        onRestartPlayback = onRestartPlayback,
                        onSeek = onSeek,
                        onSelectPalette = onSelectPalette,
                        onSelectStyle = onSelectStyle,
                        onSelectBackdrop = onSelectBackdrop,
                        onSelectLayout = onSelectLayout,
                        onShuffleLook = onShuffleLook,
                        onToggleAutoTheme = onToggleAutoTheme,
                        onSelectFormat = onSelectFormat,
                        onPlayVoiceover = onPlayVoiceover,
                        onStartExport = onStartExport,
                        onCancelExport = onCancelExport,
                        onSaveExport = { saveMp4Launcher.launch("trend-factory-${uiState.videoFormat.name.lowercase()}.mp4") },
                        onOpenExport = { completed ->
                            ExportShareHelper.openVideoFile(context, completed.savedUri, completed.file)
                        },
                        onShareExport = { completed ->
                            ExportShareHelper.shareVideoFile(
                                context, completed.file, context.getString(R.string.share_video_title), completed.savedUri
                            )
                        }
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                StudioSectionHeader(
                    icon = Icons.Rounded.VideoFile,
                    title = stringResource(R.string.section_video_preview),
                    badge = "${uiState.videoFormat.shortLabel} • ${uiState.videoFormat.ratioLabel}"
                )

                VideoStageCanvas(
                    uiState = uiState,
                    modifier = if (uiState.videoFormat.isLandscape) {
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(uiState.videoFormat.aspectRatio)
                    } else {
                        Modifier
                            .widthIn(
                                max = when (uiState.videoFormat) {
                                    VideoFormat.FB_SQUARE -> 320.dp
                                    VideoFormat.FB_FEED -> 300.dp
                                    else -> 280.dp
                                }
                            )
                            .fillMaxWidth()
                            .aspectRatio(uiState.videoFormat.aspectRatio)
                    }
                )

                PreviewControlPanel(
                    uiState = uiState,
                    onTogglePlayback = onTogglePlayback,
                    onRestartPlayback = onRestartPlayback,
                    onSeek = onSeek,
                    onSelectPalette = onSelectPalette,
                    onSelectStyle = onSelectStyle,
                    onSelectBackdrop = onSelectBackdrop,
                    onSelectLayout = onSelectLayout,
                    onShuffleLook = onShuffleLook,
                    onToggleAutoTheme = onToggleAutoTheme,
                    onSelectFormat = onSelectFormat,
                    onPlayVoiceover = onPlayVoiceover,
                    onStartExport = onStartExport,
                    onCancelExport = onCancelExport,
                    onSaveExport = { saveMp4Launcher.launch("trend-factory-${uiState.videoFormat.name.lowercase()}.mp4") },
                    onOpenExport = { completed ->
                        ExportShareHelper.openVideoFile(context, completed.savedUri, completed.file)
                    },
                    onShareExport = { completed ->
                        ExportShareHelper.shareVideoFile(
                            context, completed.file, context.getString(R.string.share_video_title), completed.savedUri
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun VideoStageCanvas(
    uiState: StudioUiState,
    modifier: Modifier = Modifier
) {
    val canvasCd = stringResource(R.string.cd_video_canvas)
    Box(
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .border(
                width = 1.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = MaterialTheme.shapes.large
            )
            .semantics { contentDescription = canvasCd }
            .testTag("video_preview_canvas")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawIntoCanvas { canvas ->
                SceneRenderer.drawScene(
                    canvas = canvas.nativeCanvas,
                    width = size.width.toInt(),
                    height = size.height.toInt(),
                    timeSeconds = uiState.playbackSeconds,
                    totalDurationSeconds = uiState.durationSeconds,
                    title = uiState.topic,
                    category = uiState.selectedCategory,
                    style = uiState.animationStyle,
                    palette = uiState.palette,
                    scenes = uiState.scenes,
                    isPlaying = uiState.isPlaying,
                    activeVoiceover = uiState.voiceoverProfile,
                    videoFormat = uiState.videoFormat,
                    backdropTheme = uiState.backdropTheme,
                    stageLayout = uiState.stageLayout,
                    autoThemeChange = uiState.autoVideoTheme,
                    customNouns = uiState.customNouns
                )
            }
        }
    }
}

@Composable
private fun PreviewControlPanel(
    uiState: StudioUiState,
    onTogglePlayback: () -> Unit,
    onRestartPlayback: () -> Unit,
    onSeek: (Float) -> Unit,
    onSelectPalette: (Int) -> Unit,
    onSelectStyle: (AnimationStyle) -> Unit,
    onSelectBackdrop: (BackdropTheme) -> Unit,
    onSelectLayout: (StageLayout) -> Unit,
    onShuffleLook: () -> Unit,
    onToggleAutoTheme: (Boolean) -> Unit,
    onSelectFormat: (VideoFormat) -> Unit,
    onPlayVoiceover: (VoiceoverProfile) -> Unit,
    onStartExport: () -> Unit,
    onCancelExport: () -> Unit,
    onSaveExport: () -> Unit,
    onOpenExport: (ExportState.Completed) -> Unit,
    onShareExport: (ExportState.Completed) -> Unit
) {
    // Playback Transport Card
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatClock(uiState.playbackSeconds),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = uiState.statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Text(
                    text = formatClock(uiState.durationSeconds.toFloat()),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Slider(
                value = uiState.playbackSeconds,
                onValueChange = onSeek,
                valueRange = 0f..uiState.durationSeconds.toFloat().coerceAtLeast(1f),
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                ),
                modifier = Modifier.testTag("timeline_slider")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onTogglePlayback,
                    shape = MaterialTheme.shapes.medium,
                    contentPadding = PaddingValues(vertical = 13.dp, horizontal = 20.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("play_pause_button")
                ) {
                    Icon(
                        imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.cd_play_pause),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (uiState.isPlaying) {
                            stringResource(R.string.action_pause)
                        } else {
                            stringResource(R.string.action_play)
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                FilledTonalButton(
                    onClick = onRestartPlayback,
                    shape = MaterialTheme.shapes.medium,
                    contentPadding = PaddingValues(vertical = 13.dp, horizontal = 14.dp),
                    modifier = Modifier.testTag("restart_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Replay,
                        contentDescription = stringResource(R.string.cd_restart),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(text = stringResource(R.string.action_restart))
                }
            }

            // Separate Friendly Boy & Friendly Girl Voiceover Audition Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val boySpeaking = uiState.speakingProfile == VoiceoverProfile.FRIENDLY_BOY
                val girlSpeaking = uiState.speakingProfile == VoiceoverProfile.FRIENDLY_GIRL

                FilledTonalButton(
                    onClick = { onPlayVoiceover(VoiceoverProfile.FRIENDLY_BOY) },
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (boySpeaking || uiState.voiceoverProfile == VoiceoverProfile.FRIENDLY_BOY) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        contentColor = MaterialTheme.colorScheme.primary
                    ),
                    contentPadding = PaddingValues(vertical = 12.dp, horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("preview_boy_voice_button")
                ) {
                    Icon(
                        imageVector = if (boySpeaking) Icons.Rounded.Stop else Icons.Rounded.Face,
                        contentDescription = stringResource(R.string.cd_play_boy_voice),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (boySpeaking) "Stop Boy" else "Boy Voice",
                        maxLines = 1
                    )
                }

                FilledTonalButton(
                    onClick = { onPlayVoiceover(VoiceoverProfile.FRIENDLY_GIRL) },
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (girlSpeaking || uiState.voiceoverProfile == VoiceoverProfile.FRIENDLY_GIRL) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        contentColor = MaterialTheme.colorScheme.tertiary
                    ),
                    contentPadding = PaddingValues(vertical = 12.dp, horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("preview_girl_voice_button")
                ) {
                    Icon(
                        imageVector = if (girlSpeaking) Icons.Rounded.Stop else Icons.Rounded.Face3,
                        contentDescription = stringResource(R.string.cd_play_girl_voice),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (girlSpeaking) "Stop Girl" else "Girl Voice",
                        maxLines = 1
                    )
                }
            }
        }
    }

    // Direct One-Tap Download MP4 Card (placed right below playback controls for effortless access)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (uiState.exportState is ExportState.Completed) 1.5.dp else 1.dp,
            color = if (uiState.exportState is ExportState.Completed) {
                MaterialTheme.colorScheme.secondary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (val exportState = uiState.exportState) {
                is ExportState.Exporting -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.status_exporting_progress, exportState.percent),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        IconButton(
                            onClick = onCancelExport,
                            modifier = Modifier.testTag("cancel_export_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Cancel,
                                contentDescription = stringResource(R.string.action_cancel_export),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    LinearProgressIndicator(
                        progress = { exportState.progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                }

                is ExportState.Completed -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = if (exportState.savedLocation != null) {
                                    stringResource(R.string.status_saved_to_gallery)
                                } else {
                                    stringResource(R.string.status_export_done)
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            if (exportState.savedLocation != null) {
                                Text(
                                    text = exportState.savedLocation,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onOpenExport(exportState) },
                            shape = MaterialTheme.shapes.medium,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary
                            ),
                            contentPadding = PaddingValues(vertical = 12.dp, horizontal = 12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_mp4_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_open_video), fontWeight = FontWeight.Bold)
                        }

                        FilledTonalButton(
                            onClick = { onShareExport(exportState) },
                            shape = MaterialTheme.shapes.medium,
                            contentPadding = PaddingValues(vertical = 12.dp, horizontal = 12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("share_mp4_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_share_video))
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onSaveExport,
                            shape = MaterialTheme.shapes.medium,
                            contentPadding = PaddingValues(vertical = 11.dp, horizontal = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("save_mp4_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_save_copy))
                        }

                        FilledTonalButton(
                            onClick = onStartExport,
                            shape = MaterialTheme.shapes.medium,
                            contentPadding = PaddingValues(vertical = 11.dp, horizontal = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("reexport_mp4_button")
                        ) {
                            Text(stringResource(R.string.action_download_again))
                        }
                    }
                }

                is ExportState.Error -> {
                    Text(
                        text = exportState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    Button(
                        onClick = onStartExport,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("export_mp4_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.action_download_mp4))
                    }
                }

                else -> {
                    Button(
                        onClick = onStartExport,
                        shape = MaterialTheme.shapes.medium,
                        contentPadding = PaddingValues(vertical = 15.dp, horizontal = 20.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("export_mp4_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${stringResource(R.string.action_download_mp4)} (${uiState.videoFormat.shortLabel})",
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = stringResource(R.string.download_gallery_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    // Style & Palette Quick Switch Card
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = uiState.palette.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                TextButton(
                    onClick = onShuffleLook,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("preview_shuffle_look_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = stringResource(R.string.cd_shuffle_look),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.action_shuffle_look),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            PaletteSwatchRow(
                palettes = StudioPalettes,
                selectedIndex = uiState.paletteIndex,
                onSelect = onSelectPalette,
                modifier = Modifier.fillMaxWidth()
            )

            // Auto-Change Video Themes Toggle
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = if (uiState.autoVideoTheme) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLowest
                },
                border = BorderStroke(
                    1.dp,
                    if (uiState.autoVideoTheme) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    }
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_auto_theme_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.settings_auto_theme_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2
                        )
                    }
                    Switch(
                        checked = uiState.autoVideoTheme,
                        onCheckedChange = onToggleAutoTheme,
                        modifier = Modifier.testTag("preview_auto_theme_switch")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnimationStyle.entries.forEach { style ->
                    val selected = uiState.animationStyle == style
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectStyle(style) }
                            .testTag("preview_style_${style.name.lowercase()}"),
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLowest
                        },
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .padding(horizontal = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = style.shortLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }

            // Backdrop Theme Switcher
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.label_backdrop_theme),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BackdropTheme.entries.forEach { theme ->
                        val selected = uiState.backdropTheme == theme
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectBackdrop(theme) }
                                .testTag("preview_backdrop_${theme.name.lowercase()}"),
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLowest
                            },
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Box(
                                modifier = Modifier
                                    .height(48.dp)
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = theme.shortLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.tertiary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Stage Layout Switcher
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.label_stage_layout),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StageLayout.entries.forEach { layout ->
                        val selected = uiState.stageLayout == layout
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectLayout(layout) }
                                .testTag("preview_layout_${layout.name.lowercase()}"),
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLowest
                            },
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Box(
                                modifier = Modifier
                                    .height(48.dp)
                                    .padding(horizontal = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = layout.shortLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Quick Platform Format Switcher (YT Shorts / TikTok / FB Feed / FB 1:1 / Long 16:9)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VideoFormat.entries.forEach { format ->
                    val selected = uiState.videoFormat == format
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectFormat(format) }
                            .testTag("preview_format_${format.name.lowercase()}"),
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLowest
                        },
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${format.shortLabel} (${format.ratioLabel})",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatClock(seconds: Float): String {
    val total = seconds.toInt().coerceAtLeast(0)
    val m = (total / 60).toString().padStart(2, '0')
    val s = (total % 60).toString().padStart(2, '0')
    return "$m:$s"
}
