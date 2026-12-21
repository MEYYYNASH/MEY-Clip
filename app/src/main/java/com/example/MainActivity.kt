package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.components.CollapsibleConsoleDrawer
import com.example.ui.components.MEYClipProgressOverlay
import com.example.ui.components.MeyIcons
import com.example.ui.components.MeySparkleLogo
import com.example.ui.screens.AnimationStudioScreen
import com.example.ui.screens.AudioMasterScreen
import com.example.ui.screens.CoverStageScreen
import com.example.ui.screens.InspectorScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StoryStudioScreen
import com.example.ui.screens.VoiceStudioScreen
import com.example.ui.theme.ActivePillBg
import com.example.ui.theme.ActivePillText
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.MeyStudioTheme
import com.example.ui.theme.SignalReady
import com.example.ui.theme.SmokedBase
import com.example.ui.theme.SmokedDeep
import com.example.ui.theme.SmokedElevated
import com.example.ui.theme.TextDimmed
import com.example.ui.theme.TextPrimary
import com.example.viewmodel.MeyStudioViewModel
import kotlinx.serialization.Serializable

@Serializable data object CoverStageRoute
@Serializable data object VoiceStudioRoute
@Serializable data object AudioMasterRoute
@Serializable data object InspectorRoute
@Serializable data object StoryStudioRoute
@Serializable data object SettingsRoute

private data class StudioTab(
    val route: Any,
    val label: String,
    val icon: ImageVector,
    val testTag: String
)

private val studioTabs = listOf(
    StudioTab(CoverStageRoute, "Studio", MeyIcons.CoverStage, "nav_studio"),
    StudioTab(VoiceStudioRoute, "Voice", MeyIcons.VoiceMic, "nav_voice"),
    StudioTab(AudioMasterRoute, "Audio", MeyIcons.AudioMaster, "nav_audio"),
    StudioTab(InspectorRoute, "Inspect", MeyIcons.Inspector, "nav_inspect"),
    StudioTab(StoryStudioRoute, "Story", MeyIcons.StorySparkle, "nav_story")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MeyStudioTheme {
                MeyStudioApp()
            }
        }
    }
}

@Composable
fun MeyStudioApp(viewModel: MeyStudioViewModel = viewModel()) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination
    val isSettingsActive = currentDest?.hasRoute(SettingsRoute::class) == true

    val logs by viewModel.logs.collectAsStateWithLifecycle()
    val consoleExpanded by viewModel.consoleExpanded.collectAsStateWithLifecycle()
    val coverState by viewModel.coverState.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val audioState by viewModel.audioState.collectAsStateWithLifecycle()
    val inspectorState by viewModel.inspectorState.collectAsStateWithLifecycle()
    val storyState by viewModel.storyState.collectAsStateWithLifecycle()
    val settingsState by viewModel.settingsState.collectAsStateWithLifecycle()
    val animationState by viewModel.animationState.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()

    var studioSubMode by remember { mutableIntStateOf(0) }

    fun navigateToTab(route: Any) {
        navController.navigate(route) {
            popUpTo(CoverStageRoute) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(SmokedBase, SmokedDeep)
                )
            )
    ) {
        val useRail = maxWidth >= 600.dp
        val contentWidthDp = if (useRail) (maxWidth.value.toInt() - 88) else maxWidth.value.toInt()

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                StudioTopHeader(
                    isSettingsActive = isSettingsActive,
                    updateTagAvailable = updateState.releaseInfo?.takeIf { it.isUpdateAvailable }?.latestTag,
                    onSettingsClick = {
                        if (isSettingsActive) {
                            navController.popBackStack()
                        } else {
                            navController.navigate(SettingsRoute) { launchSingleTop = true }
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SmokedDeep.copy(alpha = 0.96f))
                    ) {
                        CollapsibleConsoleDrawer(
                            logs = logs,
                            expanded = consoleExpanded,
                            onToggleExpanded = viewModel::toggleConsole,
                            onClear = viewModel::clearLogs
                        )
                        NavigationBar(
                            containerColor = SmokedElevated.copy(alpha = 0.95f),
                            contentColor = TextPrimary,
                            windowInsets = WindowInsets.navigationBars,
                            tonalElevation = 0.dp
                        ) {
                            studioTabs.forEach { tab ->
                                val selected = when (tab.route) {
                                    is CoverStageRoute -> currentDest?.hasRoute(CoverStageRoute::class) == true
                                    is VoiceStudioRoute -> currentDest?.hasRoute(VoiceStudioRoute::class) == true
                                    is AudioMasterRoute -> currentDest?.hasRoute(AudioMasterRoute::class) == true
                                    is InspectorRoute -> currentDest?.hasRoute(InspectorRoute::class) == true
                                    is StoryStudioRoute -> currentDest?.hasRoute(StoryStudioRoute::class) == true
                                    else -> false
                                }
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = tab.icon,
                                            contentDescription = tab.label,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = ActivePillText,
                                        selectedTextColor = TextPrimary,
                                        indicatorColor = ActivePillBg,
                                        unselectedIconColor = TextDimmed,
                                        unselectedTextColor = TextDimmed
                                    ),
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = SmokedElevated.copy(alpha = 0.78f),
                        contentColor = TextPrimary,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .border(1.dp, GlassBorder)
                    ) {
                        Spacer(Modifier.size(8.dp))
                        studioTabs.forEach { tab ->
                            val selected = when (tab.route) {
                                is CoverStageRoute -> currentDest?.hasRoute(CoverStageRoute::class) == true
                                is VoiceStudioRoute -> currentDest?.hasRoute(VoiceStudioRoute::class) == true
                                is AudioMasterRoute -> currentDest?.hasRoute(AudioMasterRoute::class) == true
                                is InspectorRoute -> currentDest?.hasRoute(InspectorRoute::class) == true
                                is StoryStudioRoute -> currentDest?.hasRoute(StoryStudioRoute::class) == true
                                else -> false
                            }
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.label,
                                        modifier = Modifier.size(20.dp)
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ActivePillText,
                                    selectedTextColor = TextPrimary,
                                    indicatorColor = ActivePillBg,
                                    unselectedIconColor = TextDimmed,
                                    unselectedTextColor = TextDimmed
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        NavHost(
                            navController = navController,
                            startDestination = CoverStageRoute,
                            enterTransition = {
                                slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { it / 12 } + fadeIn()
                            },
                            exitTransition = {
                                slideOutHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { -it / 12 } + fadeOut()
                            },
                            popEnterTransition = {
                                slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { -it / 12 } + fadeIn()
                            },
                            popExitTransition = {
                                slideOutHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { it / 12 } + fadeOut()
                            }
                        ) {
                            composable<CoverStageRoute> {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    SingleChoiceSegmentedButtonRow(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 6.dp)
                                    ) {
                                        SegmentedButton(
                                            selected = studioSubMode == 0,
                                            onClick = { studioSubMode = 0 },
                                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                                            colors = SegmentedButtonDefaults.colors(
                                                activeContainerColor = ActivePillBg,
                                                activeContentColor = ActivePillText,
                                                inactiveContainerColor = SmokedElevated,
                                                inactiveContentColor = TextDimmed
                                            ),
                                            modifier = Modifier.testTag("studio_mode_3d_button")
                                        ) {
                                            Text("MEY-CLIP 3D+2D", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        SegmentedButton(
                                            selected = studioSubMode == 1,
                                            onClick = { studioSubMode = 1 },
                                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                                            colors = SegmentedButtonDefaults.colors(
                                                activeContainerColor = ActivePillBg,
                                                activeContentColor = ActivePillText,
                                                inactiveContainerColor = SmokedElevated,
                                                inactiveContentColor = TextDimmed
                                            ),
                                            modifier = Modifier.testTag("studio_mode_cover_button")
                                        ) {
                                            Text("Cover & Merge", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }

                                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                        if (studioSubMode == 0) {
                                            AnimationStudioScreen(
                                                state = animationState,
                                                availableWidthDp = contentWidthDp,
                                                onSelectProject = viewModel::selectAnimationProject,
                                                onNewProject = viewModel::createNewAnimationProject,
                                                onDuplicateProject = viewModel::duplicateAnimationProject,
                                                onDeleteProject = viewModel::deleteAnimationProject,
                                                onUpdateProject = viewModel::updateActiveAnimationProject,
                                                onSelectBeatIndex = viewModel::selectBeatIndex,
                                                onAddBeat = viewModel::addTimelineBeat,
                                                onPickVoiceAudio = viewModel::attachVoiceAudioUri,
                                                onAutoSyncBeats = viewModel::autoSyncBeatsToVoice,
                                                onClearVoiceAudio = viewModel::clearVoiceAudio,
                                                onRenderMp4 = { mode -> viewModel.renderMeyClipProject(mode) },
                                                onExportOutputs = viewModel::exportMeyClipOutputs
                                            )
                                        } else {
                                            CoverStageScreen(
                                                state = coverState,
                                                viewModel = viewModel,
                                                availableWidthDp = contentWidthDp
                                            )
                                        }
                                    }
                                }
                            }
                            composable<VoiceStudioRoute> {
                                VoiceStudioScreen(
                                    state = voiceState,
                                    viewModel = viewModel,
                                    availableWidthDp = contentWidthDp,
                                    onNavigateToAudioMaster = { navigateToTab(AudioMasterRoute) }
                                )
                            }
                            composable<AudioMasterRoute> {
                                AudioMasterScreen(
                                    state = audioState,
                                    viewModel = viewModel,
                                    availableWidthDp = contentWidthDp
                                )
                            }
                            composable<InspectorRoute> {
                                InspectorScreen(
                                    state = inspectorState,
                                    viewModel = viewModel,
                                    availableWidthDp = contentWidthDp,
                                    onSendFrameToCover = {
                                        studioSubMode = 1
                                        navigateToTab(CoverStageRoute)
                                    }
                                )
                            }
                            composable<StoryStudioRoute> {
                                StoryStudioScreen(
                                    state = storyState,
                                    viewModel = viewModel,
                                    availableWidthDp = contentWidthDp,
                                    onSendToVoice = { navigateToTab(VoiceStudioRoute) },
                                    onUseArtInCover = {
                                        studioSubMode = 1
                                        navigateToTab(CoverStageRoute)
                                    }
                                )
                            }
                            composable<SettingsRoute> {
                                SettingsScreen(
                                    state = settingsState,
                                    updateState = updateState,
                                    viewModel = viewModel,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                        }
                    }

                    if (useRail) {
                        Box(modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
                            CollapsibleConsoleDrawer(
                                logs = logs,
                                expanded = consoleExpanded,
                                onToggleExpanded = viewModel::toggleConsole,
                                onClear = viewModel::clearLogs
                            )
                        }
                    }
                }
            }
        }

        MEYClipProgressOverlay(
            snapshot = animationState.renderSnapshot,
            onDismissCompleted = viewModel::dismissRenderOverlay
        )
    }
}

@Composable
private fun StudioTopHeader(
    isSettingsActive: Boolean,
    updateTagAvailable: String?,
    onSettingsClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MeySparkleLogo(size = 30.dp, tint = TextPrimary)
            Column {
                Text(
                    text = "MEY-CLIP",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary
                )
                Text(
                    text = "OFFLINE 3D+2D • MEDIACODEC • FFMPEG",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextDimmed
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (updateTagAvailable != null && !isSettingsActive) {
                Surface(
                    onClick = onSettingsClick,
                    shape = RoundedCornerShape(50),
                    color = SignalReady.copy(alpha = 0.16f),
                    modifier = Modifier
                        .border(1.dp, SignalReady.copy(alpha = 0.6f), RoundedCornerShape(50))
                        .testTag("header_update_badge")
                ) {
                    Text(
                        text = "UPDATE $updateTagAvailable",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = SignalReady,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 14.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = if (isSettingsActive) ActivePillBg else GlassSurface,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .border(1.dp, if (isSettingsActive) ActivePillBg else GlassBorder, RoundedCornerShape(50))
            ) {
                IconButton(
                    onClick = onSettingsClick,
                    modifier = Modifier.testTag("settings_nav_button")
                ) {
                    Icon(
                        imageVector = MeyIcons.SettingsGear,
                        contentDescription = "Updates & Studio Settings",
                        tint = if (isSettingsActive) ActivePillText else TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
