package com.example.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Face3
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.custom.CustomScriptParser
import com.example.model.AnimationStyle
import com.example.model.BackdropTheme
import com.example.model.DurationOptions
import com.example.model.StudioPalettes
import com.example.model.VideoCategories
import com.example.model.VideoFormat
import com.example.model.VoiceoverProfile
import com.example.model.formatDurationLabel
import com.example.ui.StudioUiState
import com.example.ui.components.PaletteSwatchRow
import com.example.ui.components.VideoNounsCard
import com.example.util.ExportShareHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomStudioScreen(
    uiState: StudioUiState,
    onAttachAudio: (Uri) -> Unit,
    onRemoveAudio: () -> Unit,
    onToggleAudioPreview: () -> Unit,
    onToggleAutoNouns: (Boolean) -> Unit,
    onAutoFillNouns: (String, String) -> Unit,
    onAddNouns: (String) -> Unit,
    onRemoveNoun: (String) -> Unit,
    onClearNouns: () -> Unit,
    onBuildCustomVideo: (
        title: String,
        category: String,
        rawScriptOrJs: String,
        durationSeconds: Int,
        format: VideoFormat,
        style: AnimationStyle,
        backdrop: BackdropTheme,
        paletteIndex: Int,
        voiceProfile: VoiceoverProfile,
        jumpToPreview: Boolean
    ) -> Unit,
    onBuildAndExportMp4: () -> Unit,
    onExportJs: () -> String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var title by rememberSaveable { mutableStateOf(uiState.topic) }
    var selectedCategory by rememberSaveable { mutableStateOf(uiState.selectedCategory) }
    var categoryExpanded by remember { mutableStateOf(false) }
    var scriptInput by rememberSaveable { mutableStateOf("") }
    var durationSeconds by rememberSaveable { mutableIntStateOf(uiState.durationSeconds) }
    var videoFormatName by rememberSaveable { mutableStateOf(uiState.videoFormat.name) }
    var animationStyleName by rememberSaveable { mutableStateOf(uiState.animationStyle.name) }
    var backdropThemeName by rememberSaveable { mutableStateOf(uiState.backdropTheme.name) }
    var paletteIndex by rememberSaveable { mutableIntStateOf(uiState.paletteIndex) }
    var voiceProfileName by rememberSaveable { mutableStateOf(uiState.voiceoverProfile.name) }

    val videoFormat = VideoFormat.entries.find { it.name == videoFormatName } ?: VideoFormat.YT_SHORTS
    val animationStyle = AnimationStyle.entries.find { it.name == animationStyleName } ?: AnimationStyle.CARTOON_2D
    val backdropTheme = BackdropTheme.entries.find { it.name == backdropThemeName } ?: BackdropTheme.COSMIC_GLOW
    val voiceProfile = VoiceoverProfile.entries.find { it.name == voiceProfileName } ?: VoiceoverProfile.FRIENDLY_BOY

    val parsedPreview = remember(scriptInput, durationSeconds, animationStyle, voiceProfile) {
        if (scriptInput.isBlank()) null
        else CustomScriptParser.parse(scriptInput, durationSeconds, animationStyle, voiceProfile)
    }

    val importScriptLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                            ?: throw IllegalStateException("Could not open selected script file.")
                    }
                }.onSuccess { text ->
                    scriptInput = text
                    val parsed = CustomScriptParser.parse(text, durationSeconds, animationStyle, voiceProfile)
                    if (!parsed.title.isNullOrBlank()) title = parsed.title
                    if (!parsed.category.isNullOrBlank()) {
                        VideoCategories.find { it.name.equals(parsed.category, ignoreCase = true) }
                            ?.let { selectedCategory = it.name }
                    }
                    if (parsed.nouns.isNotEmpty()) {
                        onAddNouns(parsed.nouns.joinToString(", "))
                    }
                    Toast.makeText(
                        context,
                        context.getString(
                            R.string.custom_status_script_imported,
                            parsed.format.label,
                            parsed.scenes.size
                        ),
                        Toast.LENGTH_SHORT
                    ).show()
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

    val pickAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onAttachAudio(uri)
        }
    }

    val saveJsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/javascript")
    ) { uri ->
        if (uri != null) {
            val jsContent = buildJsPayload(
                title = title,
                category = selectedCategory,
                scriptInput = scriptInput,
                durationSeconds = durationSeconds,
                style = animationStyle,
                backdrop = backdropTheme,
                format = videoFormat,
                voiceProfile = voiceProfile,
                nouns = uiState.customNouns,
                fallbackExport = onExportJs
            )
            coroutineScope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(jsContent.toByteArray(Charsets.UTF_8))
                        } ?: throw IllegalStateException("Could not open destination.")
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

    BackHandler(onBack = onBack)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("custom_studio_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.custom_studio_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.custom_studio_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 1. Video Title & Category Card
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
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Title,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.label_topic),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        placeholder = { Text(stringResource(R.string.hint_topic)) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_title_input")
                    )

                    ExposedDropdownMenuBox(
                        expanded = categoryExpanded,
                        onExpandedChange = { categoryExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = selectedCategory,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(stringResource(R.string.label_category)) },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded)
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                            ),
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                                .testTag("custom_category_dropdown")
                        )
                        ExposedDropdownMenu(
                            expanded = categoryExpanded,
                            onDismissRequest = { categoryExpanded = false }
                        ) {
                            VideoCategories.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(cat.name) },
                                    onClick = {
                                        selectedCategory = cat.name
                                        categoryExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // 1b. Custom Video Nouns / Elements Card
            VideoNounsCard(
                category = selectedCategory,
                nouns = uiState.customNouns,
                autoNounsEnabled = uiState.autoNouns,
                onToggleAutoNouns = onToggleAutoNouns,
                onAutoFillNouns = { onAutoFillNouns(selectedCategory, title) },
                onAddNouns = onAddNouns,
                onRemoveNoun = onRemoveNoun,
                onClearAll = onClearNouns,
                testTagPrefix = "custom_nouns"
            )

            // 2. Separate JavaScript / Script Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Code,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = stringResource(R.string.custom_script_card_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (parsedPreview != null && parsedPreview.scenes.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "${parsedPreview.format.label} • ${parsedPreview.scenes.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = stringResource(R.string.custom_script_card_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                importScriptLauncher.launch(
                                    arrayOf("text/*", "application/json", "application/javascript", "*/*")
                                )
                            },
                            modifier = Modifier.testTag("custom_import_script_button")
                        ) {
                            Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.custom_action_import_script), maxLines = 1)
                        }
                        FilledTonalButton(
                            onClick = { scriptInput = CustomScriptParser.SAMPLE_JS_TEMPLATE },
                            modifier = Modifier.testTag("custom_load_js_sample_button")
                        ) {
                            Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.custom_action_load_sample), maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                saveJsLauncher.launch("trend-factory-script.js")
                            },
                            modifier = Modifier.testTag("custom_export_js_button")
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.custom_action_export_js), maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                val jsPayload = buildJsPayload(
                                    title = title,
                                    category = selectedCategory,
                                    scriptInput = scriptInput,
                                    durationSeconds = durationSeconds,
                                    style = animationStyle,
                                    backdrop = backdropTheme,
                                    format = videoFormat,
                                    voiceProfile = voiceProfile,
                                    nouns = uiState.customNouns,
                                    fallbackExport = onExportJs
                                )
                                ExportShareHelper.shareTextFile(
                                    context = context,
                                    fileName = "trend-factory-script.js",
                                    content = jsPayload,
                                    mimeType = "application/javascript",
                                    chooserTitle = context.getString(R.string.share_js_title)
                                )
                            },
                            modifier = Modifier.testTag("custom_share_js_button")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(".js", maxLines = 1)
                        }
                    }

                    OutlinedTextField(
                        value = scriptInput,
                        onValueChange = { scriptInput = it },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.custom_script_hint),
                                style = MaterialTheme.typography.bodySmall
                            )
                        },
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        minLines = 6,
                        maxLines = 12,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_script_input")
                    )
                }
            }

            // 3. Separate Custom Voiceover Audio Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    width = if (uiState.customVoiceoverFile != null) 1.5.dp else 1.dp,
                    color = if (uiState.customVoiceoverFile != null) {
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.custom_voiceover_card_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = stringResource(R.string.custom_voiceover_card_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (uiState.customVoiceoverName != null) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AudioFile,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(24.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = uiState.customVoiceoverName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                    val sec = (uiState.customVoiceoverDurationMs / 1000L).toInt()
                                    if (sec > 0) {
                                        Text(
                                            text = "${sec / 60}:${(sec % 60).toString().padStart(2, '0')}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = onRemoveAudio,
                                    modifier = Modifier.testTag("custom_remove_audio_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.custom_action_remove_audio),
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FilledTonalButton(
                                onClick = onToggleAudioPreview,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("custom_play_audio_button")
                            ) {
                                Icon(
                                    imageVector = if (uiState.isPlayingCustomAudio) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (uiState.isPlayingCustomAudio) {
                                        stringResource(R.string.custom_action_stop_audio)
                                    } else {
                                        stringResource(R.string.custom_action_play_audio)
                                    }
                                )
                            }
                            OutlinedButton(
                                onClick = { pickAudioLauncher.launch(arrayOf("audio/*")) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("custom_replace_audio_button")
                            ) {
                                Text(stringResource(R.string.custom_action_pick_audio))
                            }
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.custom_no_audio_selected),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FilledTonalButton(
                            onClick = { pickAudioLauncher.launch(arrayOf("audio/*")) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("custom_pick_audio_button")
                        ) {
                            Icon(Icons.Rounded.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.custom_action_pick_audio))
                        }
                    }

                    // Built-in host fallback picker
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VoiceoverProfile.entries.forEach { profile ->
                            val selected = voiceProfile == profile
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { voiceProfileName = profile.name }
                                    .testTag("custom_voice_${profile.name.lowercase()}"),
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
                                Row(
                                    modifier = Modifier
                                        .height(48.dp)
                                        .padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = if (profile == VoiceoverProfile.FRIENDLY_GIRL) Icons.Rounded.Face3 else Icons.Rounded.Face,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = profile.shortLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Quick Visual Style, Duration, Format, Backdrop & Palette Card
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
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = StudioPalettes[paletteIndex % StudioPalettes.size].name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    PaletteSwatchRow(
                        palettes = StudioPalettes,
                        selectedIndex = paletteIndex,
                        onSelect = { paletteIndex = it },
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Duration row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DurationOptions.forEach { sec ->
                            val selected = durationSeconds == sec
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { durationSeconds = sec }
                                    .testTag("custom_duration_$sec"),
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Box(
                                    modifier = Modifier.height(48.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = formatDurationLabel(sec),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // Format row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VideoFormat.entries.forEach { fmt ->
                            val selected = videoFormat == fmt
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { videoFormatName = fmt.name },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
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
                                        text = "${fmt.shortLabel} (${fmt.ratioLabel})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // Style row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AnimationStyle.entries.forEach { st ->
                            val selected = animationStyle == st
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { animationStyleName = st.name },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Box(
                                    modifier = Modifier.height(48.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = st.shortLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // Backdrop row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BackdropTheme.entries.forEach { theme ->
                            val selected = backdropTheme == theme
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { backdropThemeName = theme.name },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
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
                                        color = if (selected) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 5. Primary Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        onBuildCustomVideo(
                            title,
                            selectedCategory,
                            scriptInput,
                            durationSeconds,
                            videoFormat,
                            animationStyle,
                            backdropTheme,
                            paletteIndex,
                            voiceProfile,
                            true
                        )
                    },
                    contentPadding = PaddingValues(vertical = 15.dp, horizontal = 14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("custom_build_preview_button")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.custom_action_build_preview), maxLines = 1)
                }

                Button(
                    onClick = {
                        onBuildCustomVideo(
                            title,
                            selectedCategory,
                            scriptInput,
                            durationSeconds,
                            videoFormat,
                            animationStyle,
                            backdropTheme,
                            paletteIndex,
                            voiceProfile,
                            false
                        )
                        onBuildAndExportMp4()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    ),
                    contentPadding = PaddingValues(vertical = 15.dp, horizontal = 14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("custom_build_export_button")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.custom_action_build_export), maxLines = 1)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

private fun buildJsPayload(
    title: String,
    category: String,
    scriptInput: String,
    durationSeconds: Int,
    style: AnimationStyle,
    backdrop: BackdropTheme,
    format: VideoFormat,
    voiceProfile: VoiceoverProfile,
    nouns: List<String>,
    fallbackExport: () -> String
): String {
    if (scriptInput.isBlank()) return fallbackExport()
    val parsed = CustomScriptParser.parse(scriptInput, durationSeconds, style, voiceProfile)
    if (parsed.scenes.isEmpty()) return fallbackExport()
    val mergedNouns = com.example.model.VideoNouns.merge(nouns, parsed.nouns)
    return CustomScriptParser.exportAsJavaScript(
        title = title.ifBlank { parsed.title.orEmpty() },
        category = parsed.category ?: category,
        durationSeconds = durationSeconds,
        style = style,
        backdrop = backdrop,
        format = format,
        scenes = parsed.scenes,
        nouns = mergedNouns
    )
}
