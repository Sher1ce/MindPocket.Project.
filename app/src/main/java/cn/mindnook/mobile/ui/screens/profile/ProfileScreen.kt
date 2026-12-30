package cn.mindnook.mobile.ui.screens.profile

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.StickyNote2
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Slideshow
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
import androidx.compose.runtime.produceState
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
import cn.mindnook.mobile.ui.components.HairlineDivider
import cn.mindnook.mobile.ui.components.HardwareActionBridge
import cn.mindnook.mobile.ui.components.mnStaggerEnter
import cn.mindnook.mobile.ui.screens.notebook.FlashcardDeckSheet
import cn.mindnook.mobile.ui.screens.notebook.StudioContentGenerator
import cn.mindnook.mobile.ui.screens.qa.LearnerPortraitSheet
import cn.mindnook.mobile.ui.state.LocalLearningPrefs
import cn.mindnook.mobile.ui.theme.MindNookTheme
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 个人中心 Tab 3「我的」（书院纸墨 × 矿物四色 · 减法重构）：
 * 1. 顶部轻氛围个人档案头；
 * 2. 核心聚合卡「我的学习」（真实数据 + 错题提醒）；
 * 3. 「学习档案」分组列表：`记得的事`（带记忆数量）、`学习报告`、`已存笔记`；
 * 4. 「设置」分组列表：`连接与模型`、`演示模式`开关、`深浅主题`、`关于`。
 */
@Suppress("UNUSED_PARAMETER")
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
    val runtimeConfig by AppConfig.configFlow.collectAsState()
    val memoryVersion by repository.localMemoryEngine.version.collectAsState()

    var authStatus by remember { mutableStateOf<AuthStatus?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var statusBannerError by remember { mutableStateOf<String?>(null) }
    var archives by remember { mutableStateOf(MockDesignFixtures.subjectArchives()) }
    var demoModeEnabled by remember { mutableStateOf(ProfileDemoModePrefs.isEnabled(context)) }

    var showMemorySheet by remember { mutableStateOf(false) }
    var showPortraitSheet by remember { mutableStateOf(false) }
    var showMistakesSheet by remember { mutableStateOf(false) }
    var showFlashcardsSheet by remember { mutableStateOf(false) }
    var showNotesSheet by remember { mutableStateOf(false) }
    var showStudyReportSheet by remember { mutableStateOf(false) }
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
    val notebooks = localProfile.subjectSpaces
    val notebookNames = remember(notebooks) { notebooks.associate { it.id to it.name } }

    // 实时统计当前模式下的本地 AI 记忆条目数（IO 线程查询，随 localMemoryEngine.version 自动刷新）
    val memoryCount by produceState(
        initialValue = 0,
        key1 = memoryVersion,
        key2 = runtimeConfig.connectionMode,
    ) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                repository.localMemoryEngine.list(
                    profileMode = runtimeConfig.connectionMode,
                ).size
            }.getOrDefault(0)
        }
    }

    val aggregatedMistakes = remember(localProfile, archives, notebooks) {
        buildAggregatedMistakes(localProfile, archives)
    }

    val topReminderTarget = remember(aggregatedMistakes, notebooks, localProfile.activeSubjectSpaceId) {
        val grouped = aggregatedMistakes.groupBy { it.notebookId }
        val topEntry = grouped.maxByOrNull { it.value.size }
        if (topEntry != null && topEntry.value.isNotEmpty()) {
            val nb = notebooks.firstOrNull { it.id == topEntry.key }
            val shortName = nb?.subjectType ?: nb?.name ?: "当前学科"
            topEntry.key to "${shortName}还有 ${topEntry.value.size} 道薄弱点待复盘，点击立刻巩固"
        } else {
            localProfile.activeSubjectSpaceId to "当前错题已清空，点击继续推进下一节精讲"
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
        ConnectionMode.BACKEND -> "配套后端"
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
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // 1. 顶部轻氛围个人档案头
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
                            color = colors.alertInk,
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

        // 3. 分组列表一：「学习档案」（记得的事 / 学习报告 / 已存笔记）
        item {
            ProfileGroupedSectionCard(
                title = "学习档案",
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .mnStaggerEnter(1),
            ) {
                ProfileGroupedRow(
                    icon = Icons.Rounded.Bookmark,
                    iconTint = colors.primary,
                    iconBg = colors.primarySoft,
                    title = "记得的事",
                    subtitle = "管理 AI 记住的偏好、易错点与已攻克内容",
                    trailingCount = "$memoryCount",
                    onClick = { showMemorySheet = true },
                )
                HairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))
                ProfileGroupedRow(
                    icon = Icons.Rounded.AutoGraph,
                    iconTint = colors.growth,
                    iconBg = colors.growthSoft,
                    title = "学习报告",
                    subtitle = "查看这周的学习记录与各科掌握进展",
                    onClick = { showStudyReportSheet = true },
                )
                HairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))
                ProfileGroupedRow(
                    icon = Icons.AutoMirrored.Rounded.StickyNote2,
                    iconTint = colors.amberInk,
                    iconBg = colors.amberSoft,
                    title = "已存笔记",
                    subtitle = "集中回顾所有笔记本沉淀的干货笔记",
                    trailingCount = "${localProfile.notebookNotes.size}",
                    onClick = { showNotesSheet = true },
                )
            }
        }

        // 4. 分组列表二：「设置」（连接与模型 / 演示模式 / 深浅主题 / 关于）
        item {
            ProfileGroupedSectionCard(
                title = "设置",
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .mnStaggerEnter(2),
            ) {
                ProfileGroupedRow(
                    icon = Icons.Rounded.Hub,
                    iconTint = colors.primary,
                    iconBg = colors.primarySoft,
                    title = "连接与模型",
                    subtitle = connectionModeSummary,
                    trailingBadge = connectionModeBadge,
                    onClick = {
                        expandMockDebugOnOpen = false
                        showConnectionSheet = true
                    },
                )
                HairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))
                ProfileGroupedToggleRow(
                    icon = Icons.Rounded.Slideshow,
                    iconTint = colors.amberInk,
                    iconBg = colors.amberSoft,
                    title = "演示模式",
                    subtitle = if (demoModeEnabled) "已在学习报告顶部展示示例对比卡" else "开启后在学习报告展示路演示例卡",
                    checked = demoModeEnabled,
                    onCheckedChange = { enabled ->
                        demoModeEnabled = enabled
                        ProfileDemoModePrefs.setEnabled(context, enabled)
                        onShowToast(if (enabled) "已开启演示模式" else "已关闭演示模式")
                    },
                )
                AnimatedVisibility(
                    visible = demoModeEnabled || runtimeConfig.connectionMode == ConnectionMode.MOCK,
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        MockDemoMemoryActionPanel(
                            repository = repository,
                            onFeedback = onShowToast,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        )
                    }
                }
                HairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))
                ProfileGroupedRow(
                    icon = if (isNightTheme) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                    iconTint = colors.indigo,
                    iconBg = colors.indigoSoft,
                    title = "深浅主题",
                    subtitle = if (isNightTheme) "当前：沉墨夜读" else "当前：书院纸墨",
                    onClick = onToggleTheme,
                )
                HairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))
                ProfileGroupedRow(
                    icon = Icons.Rounded.Info,
                    iconTint = colors.textSecondary,
                    iconBg = colors.subtle,
                    title = "关于",
                    subtitle = "账号管理、清理缓存与版本信息",
                    onClick = {
                        settingsFocusAbout = true
                        showSettingsSheet = true
                    },
                )
            }
        }
    }

    // 「记得的事」AI 记忆管理底栏
    if (showMemorySheet) {
        MemoryManagerSheet(
            repository = repository,
            notebookNames = notebookNames,
            onDismiss = { showMemorySheet = false },
        )
    }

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
            demoModeEnabled = demoModeEnabled,
            onOpenNotebook = { nbId, tab -> onOpenNotebook(nbId, tab, null, false) },
            onDismiss = { showStudyReportSheet = false },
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
                    .navigationBarsPadding()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("连接与模型设置", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                    Text(
                        text = "在离线演示、直连模型与配套后端之间自由切换",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                }
                ProfileDevSettingsCard(
                    repository = repository,
                    onConfigOrScenarioChanged = onConfigOrScenarioChanged,
                    onReloadProfile = ::loadProfile,
                    initialExpandMockDebug = expandMockDebugOnOpen,
                    onShowToast = onShowToast,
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
