package cn.mindnook.mobile.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import cn.mindnook.mobile.data.repository.MindNookRepository
import cn.mindnook.mobile.ui.components.FloatingCapsuleToast
import cn.mindnook.mobile.ui.components.FloatingToastData
import cn.mindnook.mobile.ui.components.HairlineDivider
import cn.mindnook.mobile.ui.components.HardwareActionBridge
import cn.mindnook.mobile.ui.components.LocalMindNookToast
import cn.mindnook.mobile.ui.components.MindNookToastController
import cn.mindnook.mobile.ui.components.isReducedMotionEnabled
import cn.mindnook.mobile.ui.components.mindNookOverlayTransition
import cn.mindnook.mobile.ui.components.mindNookTabTransition
import cn.mindnook.mobile.ui.components.rememberMindNookHaptics
import cn.mindnook.mobile.ui.screens.chat.ChatViewModel
import cn.mindnook.mobile.ui.screens.discover.DiscoverScreen
import cn.mindnook.mobile.ui.screens.lesson.LessonScreen
import cn.mindnook.mobile.ui.screens.notebook.NotebookShelfScreen
import cn.mindnook.mobile.ui.screens.notebook.NotebookWorkspaceScreen
import cn.mindnook.mobile.ui.screens.onboarding.OnboardingScreen
import cn.mindnook.mobile.ui.screens.profile.ProfileScreen
import cn.mindnook.mobile.ui.screens.qa.StandalonePhotoQaScreen
import cn.mindnook.mobile.ui.theme.MindNookTheme
import cn.mindnook.mobile.ui.theme.mindNookCanvasBackground

enum class MainTab(val title: String, val icon: ImageVector) {
    NOTEBOOKS("笔记本", Icons.Rounded.AutoStories),
    DISCOVER("发现", Icons.Rounded.Explore),
    PROFILE("我的", Icons.Rounded.Person),
}

sealed interface AppOverlayRoute {
    data object None : AppOverlayRoute
    data class NotebookWorkspace(
        val notebookId: String,
        val initialTab: Int = 1,
        val initialPrompt: String? = null,
        val autoSend: Boolean = false,
    ) : AppOverlayRoute

    data class StandalonePhotoQa(
        val initialPrompt: String? = null,
        val autoSend: Boolean = false,
    ) : AppOverlayRoute

    data class Lesson(
        val lectureKey: String? = null,
        val returnNotebookId: String? = null,
    ) : AppOverlayRoute

    data object Onboarding : AppOverlayRoute
}

private val AppOverlayRouteSaver: Saver<AppOverlayRoute, Any> = listSaver(
    save = { route ->
        when (route) {
            AppOverlayRoute.None -> listOf("none")
            is AppOverlayRoute.NotebookWorkspace -> listOf(
                "workspace",
                route.notebookId,
                route.initialTab,
                route.initialPrompt,
                route.autoSend,
            )

            is AppOverlayRoute.StandalonePhotoQa -> listOf(
                "photo_qa",
                route.initialPrompt,
                route.autoSend,
            )

            is AppOverlayRoute.Lesson -> listOf(
                "lesson",
                route.lectureKey,
                route.returnNotebookId,
            )

            AppOverlayRoute.Onboarding -> listOf("onboarding")
        }
    },
    restore = { saved ->
        when (saved.firstOrNull() as? String) {
            "workspace" -> {
                val notebookId = saved.getOrNull(1) as? String
                if (notebookId != null) {
                    AppOverlayRoute.NotebookWorkspace(
                        notebookId = notebookId,
                        initialTab = (saved.getOrNull(2) as? Int) ?: 1,
                        initialPrompt = saved.getOrNull(3) as? String,
                        autoSend = (saved.getOrNull(4) as? Boolean) ?: false,
                    )
                } else {
                    AppOverlayRoute.None
                }
            }

            "photo_qa" -> AppOverlayRoute.StandalonePhotoQa(
                initialPrompt = saved.getOrNull(1) as? String,
                autoSend = (saved.getOrNull(2) as? Boolean) ?: false,
            )

            "lesson" -> AppOverlayRoute.Lesson(
                lectureKey = saved.getOrNull(1) as? String,
                returnNotebookId = saved.getOrNull(2) as? String,
            )

            "onboarding" -> AppOverlayRoute.Onboarding
            else -> AppOverlayRoute.None
        }
    },
)

private fun overlayDepth(route: AppOverlayRoute): Int = when (route) {
    AppOverlayRoute.None -> 0
    is AppOverlayRoute.NotebookWorkspace,
    is AppOverlayRoute.StandalonePhotoQa,
    AppOverlayRoute.Onboarding,
    -> 1

    is AppOverlayRoute.Lesson -> 2
}

private fun overlayContentKey(route: AppOverlayRoute): String = when (route) {
    AppOverlayRoute.None -> "none"
    is AppOverlayRoute.NotebookWorkspace -> "workspace:${route.notebookId}"
    is AppOverlayRoute.StandalonePhotoQa -> "photo_qa"
    is AppOverlayRoute.Lesson -> "lesson"
    AppOverlayRoute.Onboarding -> "onboarding"
}

/**
 * 笔记本工作台（NotebookLM）极简 3 Tab 主架构：
 * - 一级底部 3 Tab：「笔记本」/「发现」/「我的」，书院纸墨胶囊指示器 + 轻盈方向感切换，保留各页签滚动位置；
 * - 二级全屏浮层叠加于 Tab 之上（工作台 / 拍题 / 讲义 / 建档），补齐系统返回与横向滑入淡出过渡；
 * - 顶部悬浮胶囊 Toast 提升至最外层，全页面实时可见且不遮挡返回与底部操作。
 */
@Composable
fun MindNookApp(
    repository: MindNookRepository,
    isNightTheme: Boolean,
    onToggleTheme: () -> Unit,
    hardware: HardwareActionBridge,
    incomingSharePrompt: String? = null,
    incomingAutoSend: Boolean = false,
    onConsumeIncomingShare: () -> Unit = {},
    onDismissHardwareStatus: () -> Unit = {},
) {
    val colors = MindNookTheme.colors
    val reducedMotion = isReducedMotionEnabled()
    val haptics = rememberMindNookHaptics()
    var floatingToast by remember { mutableStateOf<FloatingToastData?>(null) }
    val toastController = remember {
        MindNookToastController { data -> floatingToast = data }
    }

    val chatViewModel: ChatViewModel = viewModel(factory = ChatViewModel.factory(repository))
    val tabStateHolder = rememberSaveableStateHolder()

    var activeTab by rememberSaveable { mutableStateOf(MainTab.NOTEBOOKS) }
    var overlayRoute by rememberSaveable(stateSaver = AppOverlayRouteSaver) {
        mutableStateOf<AppOverlayRoute>(AppOverlayRoute.None)
    }

    LaunchedEffect(incomingSharePrompt) {
        if (!incomingSharePrompt.isNullOrBlank()) {
            val currentOverlay = overlayRoute
            overlayRoute = if (currentOverlay is AppOverlayRoute.NotebookWorkspace) {
                currentOverlay.copy(
                    initialTab = 1,
                    initialPrompt = incomingSharePrompt,
                    autoSend = incomingAutoSend,
                )
            } else {
                AppOverlayRoute.StandalonePhotoQa(
                    initialPrompt = incomingSharePrompt,
                    autoSend = incomingAutoSend,
                )
            }
            onConsumeIncomingShare()
        }
    }

    LaunchedEffect(hardware.hardwareStatusText) {
        hardware.hardwareStatusText?.let { msg ->
            floatingToast = FloatingToastData(message = msg)
            if (!hardware.isHardwareBusy) onDismissHardwareStatus()
        }
    }

    // 主 Tab 模式下，若当前不在首页「笔记本」，按系统返回先切回「笔记本」
    BackHandler(enabled = overlayRoute is AppOverlayRoute.None && activeTab != MainTab.NOTEBOOKS) {
        activeTab = MainTab.NOTEBOOKS
    }

    CompositionLocalProvider(LocalMindNookToast provides toastController) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .mindNookCanvasBackground(),
        ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0),
            bottomBar = {
                Column(modifier = Modifier.background(colors.card)) {
                    HairlineDivider()
                    NavigationBar(
                        containerColor = colors.card,
                        tonalElevation = 0.dp,
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            val itemTint by animateColorAsState(
                                targetValue = if (selected) colors.primary else colors.navUnselected,
                                animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                                label = "nav_item_tint_${tab.name}",
                            )
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (activeTab != tab) {
                                        haptics.selection()
                                        activeTab = tab
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = null,
                                        tint = itemTint,
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = itemTint,
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = colors.primary,
                                    selectedTextColor = colors.primary,
                                    indicatorColor = colors.primarySoft,
                                    unselectedIconColor = colors.navUnselected,
                                    unselectedTextColor = colors.navUnselected,
                                ),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .clipToBounds(),
            ) {
                AnimatedContent(
                    targetState = activeTab,
                    transitionSpec = {
                        if (reducedMotion) {
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            mindNookTabTransition(
                                forward = targetState.ordinal >= initialState.ordinal,
                            )
                        }
                    },
                    label = "main_tab_switch",
                ) { tab ->
                    tabStateHolder.SaveableStateProvider(key = tab.name) {
                        when (tab) {
                            MainTab.NOTEBOOKS -> NotebookShelfScreen(
                                onOpenNotebook = { notebookId ->
                                    overlayRoute = AppOverlayRoute.NotebookWorkspace(
                                        notebookId = notebookId,
                                        initialTab = 1,
                                    )
                                },
                                onOpenPhotoQa = {
                                    overlayRoute = AppOverlayRoute.StandalonePhotoQa()
                                },
                            )

                            MainTab.DISCOVER -> DiscoverScreen(
                                repository = repository,
                                onImportedNotice = { msg -> floatingToast = FloatingToastData(message = msg) },
                            )

                            MainTab.PROFILE -> ProfileScreen(
                                repository = repository,
                                hardware = hardware,
                                isNightTheme = isNightTheme,
                                onToggleTheme = onToggleTheme,
                                onConfigOrScenarioChanged = { chatViewModel.refresh() },
                                onStartOnboarding = { overlayRoute = AppOverlayRoute.Onboarding },
                                onOpenNotebook = { notebookId, initialTab, initialPrompt, autoSend ->
                                    overlayRoute = AppOverlayRoute.NotebookWorkspace(
                                        notebookId = notebookId,
                                        initialTab = initialTab,
                                        initialPrompt = initialPrompt,
                                        autoSend = autoSend,
                                    )
                                },
                                onOpenPhotoQa = {
                                    overlayRoute = AppOverlayRoute.StandalonePhotoQa()
                                },
                                onOpenDiscover = {
                                    activeTab = MainTab.DISCOVER
                                },
                                onShowToast = { msg ->
                                    floatingToast = FloatingToastData(message = msg)
                                },
                            )
                        }
                    }
                }
            }
        }

        // 二级浮层叠加在主 Tab 之上，不销毁底部 Tab Scaffold 状态，提供克制的横向滑入/滑出过渡
        AnimatedContent(
            targetState = overlayRoute,
            contentKey = ::overlayContentKey,
            transitionSpec = {
                val targetDepth = overlayDepth(targetState)
                val initialDepth = overlayDepth(initialState)
                val forward = targetDepth >= initialDepth
                val transform = when {
                    reducedMotion -> EnterTransition.None togetherWith ExitTransition.None
                    targetState is AppOverlayRoute.None -> {
                        EnterTransition.None togetherWith (
                            fadeOut(animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)) +
                                slideOutHorizontally(
                                    animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
                                    targetOffsetX = { it / 4 },
                                )
                            )
                    }

                    initialState is AppOverlayRoute.None -> {
                        (
                            fadeIn(animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)) +
                                slideInHorizontally(
                                    animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
                                    initialOffsetX = { it / 4 },
                                )
                            ) togetherWith ExitTransition.None
                    }

                    else -> mindNookOverlayTransition(forward = forward, reducedMotion = false)
                }
                transform.apply {
                    targetContentZIndex = if (forward) 1f else -1f
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds(),
            label = "app_overlay_transition",
        ) { overlay ->
            if (overlay !is AppOverlayRoute.None) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.canvas)
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    awaitPointerEvent(PointerEventPass.Final).changes.forEach { it.consume() }
                                }
                            }
                        },
                ) {
                    when (overlay) {
                        is AppOverlayRoute.NotebookWorkspace -> {
                            val handleBack = { overlayRoute = AppOverlayRoute.None }
                            BackHandler(enabled = overlayRoute == overlay, onBack = handleBack)
                            NotebookWorkspaceScreen(
                                notebookId = overlay.notebookId,
                                initialTab = overlay.initialTab,
                                initialPrompt = overlay.initialPrompt,
                                autoSendInitialPrompt = overlay.autoSend,
                                repository = repository,
                                chatViewModel = chatViewModel,
                                hardware = hardware,
                                onOpenLecture = { lectureKey ->
                                    overlayRoute = AppOverlayRoute.Lesson(
                                        lectureKey = lectureKey,
                                        returnNotebookId = overlay.notebookId,
                                    )
                                },
                                onBack = handleBack,
                            )
                        }

                        is AppOverlayRoute.StandalonePhotoQa -> {
                            val handleBack = { overlayRoute = AppOverlayRoute.None }
                            BackHandler(enabled = overlayRoute == overlay, onBack = handleBack)
                            StandalonePhotoQaScreen(
                                repository = repository,
                                hardware = hardware,
                                initialPrompt = overlay.initialPrompt,
                                autoSendInitialPrompt = overlay.autoSend,
                                onBack = handleBack,
                            )
                        }

                        is AppOverlayRoute.Lesson -> {
                            val handleBack = {
                                val backNotebook = overlay.returnNotebookId
                                overlayRoute = if (backNotebook != null) {
                                    AppOverlayRoute.NotebookWorkspace(notebookId = backNotebook, initialTab = 2)
                                } else {
                                    AppOverlayRoute.None
                                }
                            }
                            BackHandler(enabled = overlayRoute == overlay, onBack = handleBack)
                            LessonScreen(
                                lectureKey = overlay.lectureKey,
                                repository = repository,
                                onSwitchLecture = { nextKey ->
                                    overlayRoute = AppOverlayRoute.Lesson(
                                        lectureKey = nextKey,
                                        returnNotebookId = overlay.returnNotebookId,
                                    )
                                },
                                onBack = handleBack,
                            )
                        }

                        is AppOverlayRoute.Onboarding -> {
                            val handleBack = { overlayRoute = AppOverlayRoute.None }
                            BackHandler(enabled = overlayRoute == overlay, onBack = handleBack)
                            OnboardingScreen(
                                repository = repository,
                                onCompleted = {
                                    overlayRoute = AppOverlayRoute.None
                                    chatViewModel.refresh()
                                },
                                onBack = handleBack,
                            )
                        }

                        AppOverlayRoute.None -> Unit
                    }
                }
            }
        }

        // 顶部悬浮胶囊提示提升至最外层，在浮层页面中同样实时可见，且横向避开顶栏返回与右侧按钮
        FloatingCapsuleToast(
            message = floatingToast?.message,
            onDismiss = { floatingToast = null },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(horizontal = if (overlayRoute !is AppOverlayRoute.None) 44.dp else 0.dp),
            tone = floatingToast?.tone,
            actionLabel = floatingToast?.actionLabel,
            onAction = floatingToast?.onAction,
        )
        }
    }
}
