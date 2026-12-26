package com.example

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.MovieCreation
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.firebase.configureAppCheck
import com.example.model.StudioTab
import com.example.schedule.AutoVideoScheduler
import com.example.settings.AppBackgroundTheme
import com.example.settings.AppSettingsState
import com.example.settings.AppSettingsStore
import com.example.settings.AppUiLanguage
import com.example.ui.AutoScheduleViewModel
import com.example.ui.TrendFactoryViewModel
import com.example.ui.screens.AutoScheduleScreen
import com.example.ui.screens.CreateScreen
import com.example.ui.screens.CustomStudioScreen
import com.example.ui.screens.PreviewScreen
import com.example.ui.screens.ScriptScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TrendsScreen
import com.example.ui.theme.TrendFactoryTheme
import com.example.ui.theme.backgroundGradientFor

class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppSettingsStore.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or ViewModels
        configureAppCheck(this, intent)

        // STEP 2: Re-arm any enabled daily auto-video schedules (6 AM, 12 PM, 6 PM, 12 AM)
        AutoVideoScheduler.syncSchedules(this)

        // STEP 3: Enable full-bleed edge-to-edge display
        enableEdgeToEdge()

        // STEP 4: Render Compose UI
        setContent {
            val initialSettings = remember { AppSettingsStore.load(this) }
            var appSettings by remember { mutableStateOf(initialSettings) }

            val view = LocalView.current
            SideEffect {
                val controller = WindowCompat.getInsetsController(window, view)
                val isLight = appSettings.backgroundTheme.isLight
                controller.isAppearanceLightStatusBars = isLight
                controller.isAppearanceLightNavigationBars = isLight
            }

            TrendFactoryTheme(backgroundTheme = appSettings.backgroundTheme) {
                TrendFactoryApp(
                    appSettings = appSettings,
                    onSelectAppLanguage = { lang ->
                        if (appSettings.uiLanguage != lang) {
                            AppSettingsStore.saveLanguage(this, lang)
                            appSettings = appSettings.copy(uiLanguage = lang)
                            (this as Activity).recreate()
                        }
                    },
                    onSelectBackgroundTheme = { theme ->
                        AppSettingsStore.saveBackgroundTheme(this, theme)
                        appSettings = appSettings.copy(backgroundTheme = theme)
                        Toast.makeText(
                            this,
                            getString(R.string.settings_applied_background),
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    onToggleAutoVideoTheme = { enabled ->
                        AppSettingsStore.saveAutoVideoTheme(this, enabled)
                        appSettings = appSettings.copy(autoVideoTheme = enabled)
                    }
                )
            }
        }
    }
}

private data class NavItem(
    val tab: StudioTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val StudioNavItems = listOf(
    NavItem(
        tab = StudioTab.CREATE,
        labelRes = R.string.tab_create,
        selectedIcon = Icons.Rounded.MovieCreation,
        unselectedIcon = Icons.Outlined.MovieCreation,
        testTag = "nav_create"
    ),
    NavItem(
        tab = StudioTab.PREVIEW,
        labelRes = R.string.tab_preview,
        selectedIcon = Icons.Rounded.PlayCircle,
        unselectedIcon = Icons.Outlined.PlayCircle,
        testTag = "nav_preview"
    ),
    NavItem(
        tab = StudioTab.SCRIPT,
        labelRes = R.string.tab_script,
        selectedIcon = Icons.Rounded.AutoStories,
        unselectedIcon = Icons.Outlined.AutoStories,
        testTag = "nav_script"
    ),
    NavItem(
        tab = StudioTab.AUTO,
        labelRes = R.string.tab_auto,
        selectedIcon = Icons.Rounded.Schedule,
        unselectedIcon = Icons.Outlined.Schedule,
        testTag = "nav_auto"
    ),
    NavItem(
        tab = StudioTab.TRENDS,
        labelRes = R.string.tab_trends,
        selectedIcon = Icons.Rounded.TrendingUp,
        unselectedIcon = Icons.Outlined.TrendingUp,
        testTag = "nav_trends"
    )
)

@Composable
fun TrendFactoryApp(
    appSettings: AppSettingsState,
    onSelectAppLanguage: (AppUiLanguage) -> Unit,
    onSelectBackgroundTheme: (AppBackgroundTheme) -> Unit,
    onToggleAutoVideoTheme: (Boolean) -> Unit,
    viewModel: TrendFactoryViewModel = viewModel(),
    autoViewModel: AutoScheduleViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val autoUiState by autoViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showCustomStudio by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.loadSavedNouns(context)
        viewModel.refreshDailyTrends(context, forceRefresh = false)
    }
    LaunchedEffect(appSettings.autoVideoTheme) {
        if (uiState.autoVideoTheme != appSettings.autoVideoTheme) {
            viewModel.setAutoVideoTheme(appSettings.autoVideoTheme)
        }
    }

    BackHandler(enabled = !showSettings && !showCustomStudio && uiState.activeTab != StudioTab.CREATE) {
        viewModel.selectTab(StudioTab.CREATE)
    }

    val backgroundBrush = backgroundGradientFor(appSettings.backgroundTheme)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundBrush)
    ) {
        val useRail = maxWidth >= 600.dp

        if (useRail) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    StudioNavItems.forEach { item ->
                        val selected = !showSettings && !showCustomStudio && uiState.activeTab == item.tab
                        NavigationRailItem(
                            selected = selected,
                            onClick = {
                                if (showCustomStudio) viewModel.stopCustomAudio()
                                showSettings = false
                                showCustomStudio = false
                                viewModel.selectTab(item.tab)
                            },
                            icon = {
                                Icon(
                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = stringResource(item.labelRes)
                                )
                            },
                            label = { Text(stringResource(item.labelRes)) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.testTag(item.testTag)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    if (!showSettings && !showCustomStudio) {
                        StudioTopBar(
                            appSettings = appSettings,
                            onToggleLanguage = {
                                val next = if (appSettings.uiLanguage == AppUiLanguage.ENGLISH) {
                                    AppUiLanguage.SINHALA
                                } else {
                                    AppUiLanguage.ENGLISH
                                }
                                onSelectAppLanguage(next)
                            },
                            onOpenSettings = { showSettings = true }
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        MainContentArea(
                            showSettings = showSettings,
                            showCustomStudio = showCustomStudio,
                            appSettings = appSettings,
                            uiState = uiState,
                            autoUiState = autoUiState,
                            viewModel = viewModel,
                            autoViewModel = autoViewModel,
                            onSelectAppLanguage = onSelectAppLanguage,
                            onSelectBackgroundTheme = onSelectBackgroundTheme,
                            onToggleAutoVideoTheme = { enabled ->
                                onToggleAutoVideoTheme(enabled)
                                viewModel.setAutoVideoTheme(enabled)
                            },
                            onOpenCustomStudio = { showCustomStudio = true },
                            onCloseCustomStudio = {
                                viewModel.stopCustomAudio()
                                showCustomStudio = false
                            },
                            onCloseSettings = { showSettings = false },
                            onStartExport = { viewModel.startMp4Export(context) }
                        )
                    }
                }
            }
        } else {
            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        tonalElevation = 0.dp
                    ) {
                        StudioNavItems.forEach { item ->
                            val selected = !showSettings && !showCustomStudio && uiState.activeTab == item.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (showCustomStudio) viewModel.stopCustomAudio()
                                    showSettings = false
                                    showCustomStudio = false
                                    viewModel.selectTab(item.tab)
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes)
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (!showSettings && !showCustomStudio) {
                        StudioTopBar(
                            appSettings = appSettings,
                            onToggleLanguage = {
                                val next = if (appSettings.uiLanguage == AppUiLanguage.ENGLISH) {
                                    AppUiLanguage.SINHALA
                                } else {
                                    AppUiLanguage.ENGLISH
                                }
                                onSelectAppLanguage(next)
                            },
                            onOpenSettings = { showSettings = true }
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        MainContentArea(
                            showSettings = showSettings,
                            showCustomStudio = showCustomStudio,
                            appSettings = appSettings,
                            uiState = uiState,
                            autoUiState = autoUiState,
                            viewModel = viewModel,
                            autoViewModel = autoViewModel,
                            onSelectAppLanguage = onSelectAppLanguage,
                            onSelectBackgroundTheme = onSelectBackgroundTheme,
                            onToggleAutoVideoTheme = { enabled ->
                                onToggleAutoVideoTheme(enabled)
                                viewModel.setAutoVideoTheme(enabled)
                            },
                            onOpenCustomStudio = { showCustomStudio = true },
                            onCloseCustomStudio = {
                                viewModel.stopCustomAudio()
                                showCustomStudio = false
                            },
                            onCloseSettings = { showSettings = false },
                            onStartExport = { viewModel.startMp4Export(context) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioTopBar(
    appSettings: AppSettingsState,
    onToggleLanguage: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onToggleLanguage)
                    .testTag("quick_language_toggle"),
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .height(40.dp)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Language,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (appSettings.uiLanguage == AppUiLanguage.ENGLISH) "EN / සිං" else "සිං / EN",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("settings_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = stringResource(R.string.cd_open_settings),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun MainContentArea(
    showSettings: Boolean,
    showCustomStudio: Boolean,
    appSettings: AppSettingsState,
    uiState: com.example.ui.StudioUiState,
    autoUiState: com.example.ui.AutoScheduleUiState,
    viewModel: TrendFactoryViewModel,
    autoViewModel: AutoScheduleViewModel,
    onSelectAppLanguage: (AppUiLanguage) -> Unit,
    onSelectBackgroundTheme: (AppBackgroundTheme) -> Unit,
    onToggleAutoVideoTheme: (Boolean) -> Unit,
    onOpenCustomStudio: () -> Unit,
    onCloseCustomStudio: () -> Unit,
    onCloseSettings: () -> Unit,
    onStartExport: () -> Unit
) {
    val context = LocalContext.current
    when {
        showSettings -> SettingsScreen(
            appSettings = appSettings,
            studioUiState = uiState,
            onSelectAppLanguage = onSelectAppLanguage,
            onSelectBackgroundTheme = onSelectBackgroundTheme,
            onSelectVideoLanguage = viewModel::selectLanguage,
            onSelectVideoBackdrop = viewModel::selectBackdropTheme,
            onToggleAutoVideoTheme = onToggleAutoVideoTheme,
            onBack = onCloseSettings
        )

        showCustomStudio -> CustomStudioScreen(
            uiState = uiState,
            onAttachAudio = { uri -> viewModel.attachCustomVoiceover(context, uri) },
            onRemoveAudio = viewModel::clearCustomVoiceover,
            onToggleAudioPreview = viewModel::toggleCustomAudioPreview,
            onToggleAutoNouns = { enabled -> viewModel.setAutoNouns(context, enabled) },
            onAutoFillNouns = { cat, top -> viewModel.autoFillNouns(context, categoryOverride = cat, topicOverride = top) },
            onAddNouns = { raw -> viewModel.addCustomNouns(context, raw) },
            onRemoveNoun = { noun -> viewModel.removeCustomNoun(context, noun) },
            onClearNouns = { viewModel.clearCustomNouns(context) },
            onBuildCustomVideo = { title, category, script, dur, fmt, style, backdrop, palIdx, voice, jump ->
                viewModel.applyCustomScript(
                    context = context,
                    customTitle = title,
                    customCategory = category,
                    rawScriptOrJs = script,
                    durationSeconds = dur,
                    format = fmt,
                    style = style,
                    backdrop = backdrop,
                    paletteIndex = palIdx,
                    voiceProfile = voice,
                    jumpToPreview = jump
                )
                onCloseCustomStudio()
            },
            onBuildAndExportMp4 = {
                viewModel.selectTab(StudioTab.PREVIEW)
                viewModel.startMp4Export(context)
            },
            onExportJs = viewModel::exportCurrentAsJavaScript,
            onBack = onCloseCustomStudio
        )

        else -> StudioTabContent(
            uiState = uiState,
            autoUiState = autoUiState,
            viewModel = viewModel,
            autoViewModel = autoViewModel,
            onToggleAutoVideoTheme = onToggleAutoVideoTheme,
            onOpenCustomStudio = onOpenCustomStudio,
            onStartExport = onStartExport
        )
    }
}

@Composable
private fun StudioTabContent(
    uiState: com.example.ui.StudioUiState,
    autoUiState: com.example.ui.AutoScheduleUiState,
    viewModel: TrendFactoryViewModel,
    autoViewModel: AutoScheduleViewModel,
    onToggleAutoVideoTheme: (Boolean) -> Unit,
    onOpenCustomStudio: () -> Unit,
    onStartExport: () -> Unit
) {
    val context = LocalContext.current
    Crossfade(
        targetState = uiState.activeTab,
        animationSpec = tween(durationMillis = 220),
        label = "studio_tab_transition"
    ) { tab ->
        when (tab) {
            StudioTab.CREATE -> CreateScreen(
                uiState = uiState,
                onCategorySelected = viewModel::selectCategory,
                onDurationSelected = viewModel::selectDuration,
                onLanguageSelected = viewModel::selectLanguage,
                onTopicChanged = viewModel::updateTopic,
                onStyleSelected = viewModel::selectAnimationStyle,
                onVideoFormatSelected = viewModel::selectVideoFormat,
                onVoiceoverSelected = viewModel::selectVoiceoverProfile,
                onAiProviderSelected = viewModel::selectAiProvider,
                onRandomIdea = viewModel::pickRandomIdea,
                onShuffleLook = viewModel::shuffleDailyLook,
                onOpenCustomStudio = onOpenCustomStudio,
                onToggleAutoNouns = { enabled -> viewModel.setAutoNouns(context, enabled) },
                onAutoFillNouns = { viewModel.autoFillNouns(context) },
                onAddNouns = { raw -> viewModel.addCustomNouns(context, raw) },
                onRemoveNoun = { noun -> viewModel.removeCustomNoun(context, noun) },
                onClearNouns = { viewModel.clearCustomNouns(context) },
                onGenerateConcept = { viewModel.generateConcept(jumpToPreview = true) },
                onGenerateAi = { viewModel.generateWithGeminiAi(enhanceExisting = false) },
                onDismissAiError = viewModel::dismissAiError
            )

            StudioTab.PREVIEW -> PreviewScreen(
                uiState = uiState,
                onTogglePlayback = viewModel::togglePlayback,
                onRestartPlayback = viewModel::restartPlayback,
                onSeek = viewModel::seekTo,
                onAdvanceFrame = viewModel::advanceFrame,
                onSelectPalette = viewModel::selectPalette,
                onSelectStyle = viewModel::selectAnimationStyle,
                onSelectBackdrop = viewModel::selectBackdropTheme,
                onSelectLayout = viewModel::selectStageLayout,
                onShuffleLook = viewModel::shuffleDailyLook,
                onToggleAutoTheme = onToggleAutoVideoTheme,
                onSelectFormat = viewModel::selectVideoFormat,
                onPlayVoiceover = { profile ->
                    viewModel.playFullVoiceover(context, profile, stopAnySceneOfProfile = true)
                },
                onStartExport = onStartExport,
                onCancelExport = viewModel::cancelExport
            )

            StudioTab.SCRIPT -> ScriptScreen(
                uiState = uiState,
                onSelectSubTab = viewModel::selectScriptSubTab,
                onScriptChanged = viewModel::updateScriptText,
                onGenerateTemplate = viewModel::generateTemplateScriptOnly,
                onEnhanceWithAi = { viewModel.generateWithGeminiAi(enhanceExisting = true) },
                onAiProviderSelected = viewModel::selectAiProvider,
                onDismissAiError = viewModel::dismissAiError,
                onPlayFullVoiceover = { profile -> viewModel.playFullVoiceover(context, profile) },
                onPlaySceneVoiceover = { scene, profile -> viewModel.playSceneVoiceover(context, scene, profile) },
                buildSrt = viewModel::buildSrtContent
            )

            StudioTab.AUTO -> AutoScheduleScreen(
                uiState = autoUiState,
                onMasterToggle = autoViewModel::setMasterEnabled,
                onToggleSlot = autoViewModel::toggleSlot,
                onUpdateSlotTime = autoViewModel::updateSlotTime,
                onSelectCategory = autoViewModel::selectCategory,
                onSelectDuration = autoViewModel::selectDuration,
                onSelectLanguage = autoViewModel::selectLanguage,
                onSelectStyle = autoViewModel::selectStyle,
                onSelectFormat = autoViewModel::selectVideoFormat,
                onSelectVoiceMode = autoViewModel::selectVoiceMode,
                onSelectScriptSource = autoViewModel::selectScriptSource,
                onVarietyModeToggle = autoViewModel::setDailyVarietyMode,
                onRunNow = autoViewModel::runNow,
                onClearHistory = autoViewModel::clearHistory
            )

            StudioTab.TRENDS -> TrendsScreen(
                uiState = uiState,
                onSearchQueryChanged = viewModel::updateSearchQuery,
                onUseIdea = viewModel::useTrendTopic,
                onRefreshTrends = { viewModel.refreshDailyTrends(context, forceRefresh = true) },
                onUseDailyTrend = { trend -> viewModel.useDailyTrend(context, trend) }
            )
        }
    }
}
