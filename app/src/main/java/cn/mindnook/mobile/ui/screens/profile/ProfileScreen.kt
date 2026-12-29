package cn.mindnook.mobile.ui.screens.profile

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.data.AppConfig
import cn.mindnook.mobile.data.ConnectionMode
import cn.mindnook.mobile.data.mock.MockDesignFixtures
import cn.mindnook.mobile.data.mock.SubjectArchiveGroup
import cn.mindnook.mobile.data.network.DataResult
import cn.mindnook.mobile.data.repository.MindNookRepository
import cn.mindnook.mobile.model.AuthStatus
import cn.mindnook.mobile.ui.components.HardwareActionBridge
import cn.mindnook.mobile.ui.components.mnStaggerEnter
import cn.mindnook.mobile.ui.screens.lesson.LessonRequirementBottomSheet
import cn.mindnook.mobile.ui.screens.notebook.FlashcardDeckSheet
import cn.mindnook.mobile.ui.screens.notebook.StudioContentGenerator
import cn.mindnook.mobile.ui.screens.qa.LearnerPortraitSheet
import cn.mindnook.mobile.ui.state.LocalLearningPrefs
import cn.mindnook.mobile.ui.theme.MindNookTheme
import cn.mindnook.mobile.ui.theme.mindNookCanvasBackground
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 聚合式个人中心 Tab 3「我的」（书院纸墨 × 矿物四色）：
 * 1. 顶部轻氛围个人档案头 + 右上角「主题 / 设置」；
 * 2. 核心聚合大卡「我的学习」（4 列图标 + 4 列真实数字 + 底部错题提醒条）；
 * 3. 松烟黛青横幅卡「MindNook 学习报告」（直达六维认知雷达、六档掌握分布与防假性掌握报告底栏）；
 * 4. 「更多服务」2×4 工具网格（8 个高频真实可用入口）；
 * - 「设置与关于」内置一级可见入口「连接与模型」，并保留版本号 5 连点快捷调试入口。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    repository: MindNookRepository,
    hardware: HardwareActionBridge,
    isNightTheme: Boolean,
    onToggleTheme: () -> Unit,
    onConfigOrScenarioChanged: () -> Unit,
    onStartOnboarding: () -> Unit,
    onOpenNotebook: (notebookId: String, initialTab: Int, initialPrompt: String?, autoSend: Boolean) -> Unit,
    onOpenPhotoQa: () -> Unit,
    onOpenDiscover: () -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val localProfile by LocalLearningPrefs.state.collectAsState()

    var authStatus by remember { mutableStateOf<AuthStatus?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var statusBannerError by remember { mutableStateOf<String?>(null) }
    var archives by remember { mutableStateOf(MockDesignFixtures.subjectArchives()) }

    var showPortraitSheet by remember { mutableStateOf(false) }
    var showMistakesSheet by remember { mutableStateOf(false) }
    var showFlashcardsSheet by remember { mutableStateOf(false) }
    var showNotesSheet by remember { mutableStateOf(false) }
    var showStudyReportSheet by remember { mutableStateOf(false) }
    var showLessonReqSheet by remember { mutableStateOf(false) }
    var showImportPickerSheet by remember { mutableStateOf(false) }
    var showFeedbackSheet by remember { mutableStateOf(false) }
    var showLoginSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var settingsFocusAbout by remember { mutableStateOf(false) }
    var showConnectionSheet by remember { mutableStateOf(false) }
    var expandMockDebugOnOpen by remember { mutableStateOf(false) }

    fun loadProfile() {
        scope.launch {
            isLoading = true
            statusBannerError = null
            when (val authRes = repository.getAuthStatus()) {
                is DataResult.Success -> authStatus = authRes.data
                is DataResult.Error -> {
                    authStatus = AuthStatus(authenticated = false)
                    if (authRes.error.statusCode != 401) {
                        statusBannerError = authRes.error.detail
                    }
                }
                else -> Unit
            }
            isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        loadProfile()
        repository.observeMistakeArchives().collect { res ->
            if (res is DataResult.Success && res.data.isNotEmpty()) {
                archives = res.data
            }
        }
    }

    val isAuthenticated = authStatus?.authenticated == true
    val runtimeConfig by AppConfig.configFlow.collectAsState()
    val notebooks = localProfile.subjectSpaces
    val notebookNames = remember(notebooks) { notebooks.associate { it.id to it.name } }

    // 汇总全部笔记本的错题与考前提醒
    val aggregatedMistakes = remember(localProfile, archives, notebooks) {
        buildAggregatedMistakes(localProfile, archives)
    }

    // 找出待复盘最多的笔记本用于底部胶囊提醒条
    val topReminderTarget = remember(aggregatedMistakes, notebooks, localProfile.activeSubjectSpaceId) {
        val grouped = aggregatedMistakes.groupBy { it.notebookId }
        val topEntry = grouped.maxByOrNull { it.value.size }
        if (topEntry != null && topEntry.value.isNotEmpty()) {
            val nb = notebooks.firstOrNull { it.id == topEntry.key }
            val shortName = nb?.subjectType ?: nb?.name ?: "当前学科"
            topEntry.key to "💡 ${shortName}还有 ${topEntry.value.size} 道薄弱点待复盘，点击立刻巩固"
        } else {
            localProfile.activeSubjectSpaceId to "💡 当前错题已清空，点击继续推进下一节精讲"
        }
    }

    val displayName = when {
        isLoading -> "正在同步…"
        isAuthenticated -> authStatus?.user?.displayName?.takeIf { it.isNotBlank() } ?: "林小宇"
        runtimeConfig.connectionMode != ConnectionMode.BACKEND -> "林小宇"
        else -> "点击登录账号"
    }
    val identityTag = remember(localProfile.activeSpace, localProfile.personalBioNote) {
        val goal = localProfile.activeSpace.goal.takeIf { it.isNotBlank() } ?: "期末冲刺"
        "计算机专业 · $goal"
    }
    val statsSummary = "${notebooks.size} 本笔记本 · ${localProfile.notebookSources.size} 份资料"
    val accountLabel = when {
        isAuthenticated -> "当前已登录：@${authStatus?.user?.username ?: "student"}"
        runtimeConfig.connectionMode == ConnectionMode.DIRECT_LLM -> "直连模型模式 · ${runtimeConfig.directModel}"
        runtimeConfig.connectionMode == ConnectionMode.MOCK -> "离线演示模式 · 点击登录同步云端"
        else -> "未登录云端账号"
    }
    val connectionModeBadge = when (runtimeConfig.connectionMode) {
        ConnectionMode.MOCK -> "离线演示"
        ConnectionMode.DIRECT_LLM -> "直连模型"
        ConnectionMode.BACKEND -> "MindNook 后端"
    }
    val connectionModeSummary = when (runtimeConfig.connectionMode) {
        ConnectionMode.MOCK -> "本地开箱可用 · 点击切换直连模型或自建后端"
        ConnectionMode.DIRECT_LLM -> {
            val keyState = if (runtimeConfig.directApiKey.isNotBlank()) "已配置 Key" else "待填写 Key"
            "${runtimeConfig.directModel} · $keyState"
        }
        ConnectionMode.BACKEND -> runtimeConfig.baseUrl
    }

    fun performClearCache() {
        scope.launch {
            val freedBytes = clearAppTempCache(context)
            val label = formatCacheSize(freedBytes)
            onShowToast(if (freedBytes > 0L) "已清理缓存，释放 $label" else "缓存很干净，无需清理")
        }
    }

    fun openAggregatedFlashcards() {
        if (localProfile.notebookFlashcards.isEmpty()) {
            val nb = localProfile.activeSpace
            val generated = StudioContentGenerator.generateFlashcards(
                notebook = nb,
                checkedSources = localProfile.checkedSourcesForNotebook(nb.id),
            )
            LocalLearningPrefs.saveGeneratedFlashcards(nb.id, generated)
        }
        showFlashcardsSheet = true
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .mindNookCanvasBackground(),
        contentPadding = PaddingValues(bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // 1. 顶部轻氛围个人档案头（书院纸墨过渡，暗色纯沉墨）
        item {
            ProfileAtmosphereHeader(
                displayName = displayName,
                identityTag = identityTag,
                statsSummary = statsSummary,
                isNightTheme = isNightTheme,
                onAvatarClick = { showLoginSheet = true },
                onToggleTheme = onToggleTheme,
                onOpenSettings = {
                    settingsFocusAbout = false
                    showSettingsSheet = true
                },
            )
        }

        statusBannerError?.let { err ->
            item {
                Surface(
                    color = colors.alertSoft,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "连接提示：$err",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.alert,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = ::loadProfile) {
                            Text("重试", color = colors.primary)
                        }
                    }
                }
            }
        }

        // 2. 核心聚合大卡：「我的学习」
        item {
            MyLearningAggregateCard(
                notebookCount = notebooks.size,
                sourceCount = localProfile.notebookSources.size,
                completedChapterCount = localProfile.completedLectureKeys.size,
                pendingMistakeCount = aggregatedMistakes.size,
                reminderText = topReminderTarget.second,
                onOpenPortrait = { showPortraitSheet = true },
                onOpenMistakes = { showMistakesSheet = true },
                onOpenFlashcards = ::openAggregatedFlashcards,
                onOpenNotes = { showNotesSheet = true },
                onReminderClick = { onOpenNotebook(topReminderTarget.first, 2, null, false) },
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .mnStaggerEnter(0),
            )
        }

        // 3. 视觉亮点横幅卡：「MindNook 学习报告」
        item {
            StudyReportBannerCard(
                onClick = { showStudyReportSheet = true },
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .mnStaggerEnter(1),
            )
        }

        // 4. 「更多服务」4 列清爽工具网格
        item {
            MoreServicesGridCard(
                onPhotoQa = onOpenPhotoQa,
                onImportMaterial = { showImportPickerSheet = true },
                onLessonPreference = { showLessonReqSheet = true },
                onCommunityDiscover = onOpenDiscover,
                onLearningGoals = { showPortraitSheet = true },
                onClearCache = ::performClearCache,
                onFeedback = { showFeedbackSheet = true },
                onAboutUs = {
                    settingsFocusAbout = true
                    showSettingsSheet = true
                },
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .mnStaggerEnter(2),
            )
        }
    }

    // 各类真实交互底栏
    if (showPortraitSheet) {
        LearnerPortraitSheet(
            repository = repository,
            onDismiss = { showPortraitSheet = false },
        )
    }

    if (showMistakesSheet) {
        AllMistakesAggregateSheet(
            items = aggregatedMistakes,
            onRelearnItem = { item ->
                onOpenNotebook(item.notebookId, 1, item.relearnPrompt, true)
            },
            onDismiss = { showMistakesSheet = false },
        )
    }

    if (showFlashcardsSheet) {
        FlashcardDeckSheet(
            notebookTitle = "全部笔记本汇总",
            cards = localProfile.notebookFlashcards,
            onDismiss = { showFlashcardsSheet = false },
        )
    }

    if (showNotesSheet) {
        AllNotesAggregateSheet(
            notes = localProfile.notebookNotes,
            notebookNames = notebookNames,
            onOpenNotebookNotes = { nbId -> onOpenNotebook(nbId, 2, null, false) },
            onDismiss = { showNotesSheet = false },
        )
    }

    if (showStudyReportSheet) {
        StudyReportSheet(
            localProfile = localProfile,
            archives = archives,
            onOpenNotebook = { nbId, tab -> onOpenNotebook(nbId, tab, null, false) },
            onDismiss = { showStudyReportSheet = false },
        )
    }

    if (showLessonReqSheet) {
        LessonRequirementBottomSheet(
            initialRequirement = localProfile.defaultLessonRequirement,
            onSave = { req ->
                LocalLearningPrefs.saveDefaultLessonRequirement(req)
                showLessonReqSheet = false
                onShowToast(if (req.isBlank()) "已清空默认讲解偏好" else "已保存默认讲解偏好")
            },
            onDismiss = { showLessonReqSheet = false },
        )
    }

    if (showImportPickerSheet) {
        ImportNotebookPickerSheet(
            notebooks = notebooks,
            onSelectNotebook = { nb ->
                LocalLearningPrefs.selectSubjectSpace(nb.id)
                hardware.onRequestFileUpload()
            },
            onDismiss = { showImportPickerSheet = false },
        )
    }

    if (showFeedbackSheet) {
        FeedbackBottomSheet(
            onSubmit = { onShowToast("感谢反馈，我们已收到你的建议") },
            onDismiss = { showFeedbackSheet = false },
        )
    }

    if (showSettingsSheet) {
        ProfileSettingsSheet(
            isAuthenticated = isAuthenticated,
            accountLabel = accountLabel,
            connectionModeBadge = connectionModeBadge,
            connectionModeSummary = connectionModeSummary,
            focusAboutSection = settingsFocusAbout,
            onOpenConnectionSettings = {
                expandMockDebugOnOpen = false
                showConnectionSheet = true
            },
            onLoginOrSwitch = { showLoginSheet = true },
            onLogout = {
                scope.launch {
                    repository.logout()
                    authStatus = AuthStatus(authenticated = false)
                    onConfigOrScenarioChanged()
                    onShowToast("已退出登录")
                }
            },
            onClearCache = ::performClearCache,
            onUnlockDevSettings = {
                expandMockDebugOnOpen = true
                showConnectionSheet = true
            },
            onDismiss = { showSettingsSheet = false },
        )
    }

    if (showLoginSheet) {
        ProfileLoginBottomSheet(
            repository = repository,
            isRealBackend = runtimeConfig.useRealBackend,
            serverUrl = runtimeConfig.baseUrl,
            onLoginSuccess = { status ->
                authStatus = status
                showLoginSheet = false
                onConfigOrScenarioChanged()
                loadProfile()
                onShowToast("登录成功")
            },
            onDismiss = { showLoginSheet = false },
        )
    }

    if (showConnectionSheet) {
        val connectionSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showConnectionSheet = false },
            sheetState = connectionSheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = colors.card,
            contentColor = colors.textPrimary,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("连接与模型设置", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                    Text(
                        text = "在离线演示、直连模型与 MindNook 后端之间自由切换",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                }
                ProfileDevSettingsCard(
                    repository = repository,
                    onConfigOrScenarioChanged = onConfigOrScenarioChanged,
                    onReloadProfile = ::loadProfile,
                    initialExpandMockDebug = expandMockDebugOnOpen,
                )
                TextButton(
                    onClick = {
                        showConnectionSheet = false
                        onStartOnboarding()
                    },
                    modifier = Modifier.align(Alignment.End),
                ) {
                    Text("重走冷启动建档", color = colors.primary)
                }
            }
        }
    }
}

private fun buildAggregatedMistakes(
    localProfile: cn.mindnook.mobile.ui.state.LocalLearningProfileState,
    archives: List<SubjectArchiveGroup>,
): List<AggregatedMistakeItem> {
    val result = mutableListOf<AggregatedMistakeItem>()
    val notebookMap = localProfile.subjectSpaces.associateBy { it.id }

    localProfile.customWeakMistakes.forEach { item ->
        val nbName = notebookMap[item.notebookId]?.subjectType ?: "笔记本"
        result += AggregatedMistakeItem(
            id = "custom_${item.id}",
            notebookId = item.notebookId,
            notebookName = nbName,
            title = item.title,
            summary = item.summary,
            tagLabel = "自测收录",
            isCareless = false,
            relearnPrompt = item.relearnPrompt,
        )
    }

    archives.forEach { group ->
        val matchedNb = localProfile.subjectSpaces.firstOrNull { nb ->
            nb.id == group.subjectId ||
                nb.backendSubjectId == group.subjectId ||
                nb.subjectType == group.subjectName
        }
        val nbId = matchedNb?.id ?: group.subjectId
        val nbName = matchedNb?.subjectType ?: group.subjectName
        group.weakQuestions.forEach { q ->
            result += AggregatedMistakeItem(
                id = "weak_${nbId}_${q.id}",
                notebookId = nbId,
                notebookName = nbName,
                title = q.title,
                summary = q.summary,
                tagLabel = "薄弱收录",
                isCareless = false,
                relearnPrompt = q.relearnPrompt,
            )
        }
        group.carelessReminders.forEach { r ->
            result += AggregatedMistakeItem(
                id = "careless_${nbId}_${r.id}",
                notebookId = nbId,
                notebookName = nbName,
                title = r.tip,
                summary = r.originNote,
                tagLabel = "考前提醒",
                isCareless = true,
                relearnPrompt = "帮我针对「${r.tip}」出一道防粗心变式题并提醒避坑点",
            )
        }
    }
    return result
}

private suspend fun clearAppTempCache(context: Context): Long = withContext(Dispatchers.IO) {
    fun deleteChildren(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        var bytes = 0L
        dir.listFiles()?.forEach { child ->
            bytes += if (child.isDirectory) {
                val sub = deleteChildren(child)
                child.delete()
                sub
            } else {
                val len = child.length()
                if (child.delete()) len else 0L
            }
        }
        return bytes
    }
    deleteChildren(context.cacheDir)
}

private fun formatCacheSize(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format("%.1f MB", bytes / (1024f * 1024f))
    bytes >= 1024L -> "${bytes / 1024L} KB"
    else -> "${bytes} B"
}
