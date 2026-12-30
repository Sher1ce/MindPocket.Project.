package cn.mindnook.mobile.ui.screens.lesson

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.QuestionAnswer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.data.network.DataResult
import cn.mindnook.mobile.data.repository.MindNookRepository
import cn.mindnook.mobile.model.DrillGrade
import cn.mindnook.mobile.model.DrillSubmitRequest
import cn.mindnook.mobile.model.EnglishStage
import cn.mindnook.mobile.ui.components.ChapterPickerBottomSheet
import cn.mindnook.mobile.ui.components.DrillCardView
import cn.mindnook.mobile.ui.components.HairlineDivider
import cn.mindnook.mobile.ui.components.MineralPill
import cn.mindnook.mobile.ui.components.RichLearningText
import cn.mindnook.mobile.ui.state.LocalLearningPrefs
import cn.mindnook.mobile.ui.theme.MindNookTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

/**
 * 护眼排版 + 深度讲义 + 顶栏 1 步切换章节 + 自动恢复上次阅读位置的老师授课页。
 */
@Composable
fun LessonScreen(
    lectureKey: String?,
    repository: MindNookRepository,
    onSwitchLecture: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val bundle = remember(lectureKey) { LessonCatalogData.resolve(lectureKey) }
    val lecture = bundle.lecture
    val localProfile by LocalLearningPrefs.state.collectAsState()
    val isCompleted = lecture.lectureKey in localProfile.completedLectureKeys
    val notebookChapters = remember(bundle.subjectKey) {
        LessonCatalogData.chaptersForSubject(bundle.subjectKey, EnglishStage.CET6)
    }

    var drillGrade by remember(lecture.lectureKey) { mutableStateOf<DrillGrade?>(null) }
    var isSubmitting by remember(lecture.lectureKey) { mutableStateOf(false) }
    var drillError by remember(lecture.lectureKey) { mutableStateOf<String?>(null) }
    var showAskTeacherSheet by remember { mutableStateOf(false) }
    var showRequirementSheet by remember { mutableStateOf(false) }
    var showChapterPicker by remember { mutableStateOf(false) }
    var showRestoredBanner by remember(lecture.lectureKey) { mutableStateOf(false) }

    var requirementConfirmedForLesson by remember(lecture.lectureKey) { mutableStateOf(false) }
    var activeLessonRequirement by remember(lecture.lectureKey) {
        mutableStateOf(localProfile.defaultLessonRequirement)
    }

    // 进入章节时记录上次学习章节，并精准恢复上次阅读滚动位置（若 > 0 则弹出 2 秒轻提示）
    LaunchedEffect(lecture.lectureKey) {
        LocalLearningPrefs.recordLastStudied(
            lectureKey = lecture.lectureKey,
            subjectLabel = bundle.subjectShortName,
            chapterLabel = bundle.chapterShortLabel,
            remainingMinutes = lecture.readingMinutes,
            notebookId = bundle.subjectKey,
        )
        val savedProgress = LocalLearningPrefs.state.value.progressForChapter(lecture.lectureKey)
        if (savedProgress.scrollIndex > 0 || savedProgress.scrollOffset > 40) {
            listState.scrollToItem(savedProgress.scrollIndex, savedProgress.scrollOffset)
            showRestoredBanner = true
            delay(2400L)
            showRestoredBanner = false
        } else {
            listState.scrollToItem(0)
        }
    }

    // 滚动停止后自动持久化当前章节滚动位置与阅读进度
    LaunchedEffect(lecture.lectureKey, listState) {
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .filter { scrolling -> !scrolling }
            .collect {
                val total = listState.layoutInfo.totalItemsCount.coerceAtLeast(1)
                val first = listState.firstVisibleItemIndex
                val offset = listState.firstVisibleItemScrollOffset
                val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: first
                val fraction = ((lastVisible + 1).toFloat() / total.toFloat()).coerceIn(0f, 1f)
                LocalLearningPrefs.recordChapterScrollProgress(
                    notebookId = bundle.subjectKey,
                    lectureKey = lecture.lectureKey,
                    scrollIndex = first,
                    scrollOffset = offset,
                    progressFraction = fraction,
                )
            }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 6.dp, end = 12.dp, top = 6.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "返回",
                            tint = colors.textPrimary,
                        )
                    }
                    // 可点击章节名：1 步打开章节目录快速切换
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showChapterPicker = true }
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = bundle.chapterShortLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "切换章节",
                                tint = colors.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Text(
                            text = if (isCompleted) {
                                "${bundle.subjectShortName} · 已学完 ✓"
                            } else {
                                "${bundle.subjectShortName} · 预计精读 ${lecture.readingMinutes} 分钟"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isCompleted) colors.growth else colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    TextButton(onClick = { showRequirementSheet = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = " 讲解要求",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.primary,
                        )
                    }
                }
                HairlineDivider()
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.card)
                    .navigationBarsPadding(),
            ) {
                HairlineDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showAskTeacherSheet = true }
                        .padding(horizontal = 22.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QuestionAnswer,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "有疑问？随时问老师",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.primary,
                        )
                    }
                    Text(
                        text = "不打断当前讲义 ▸",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary,
                    )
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
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds(),
                contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 20.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                item {
                    LessonRequirementStatusBar(
                        savedRequirement = localProfile.defaultLessonRequirement,
                        activeRequirement = activeLessonRequirement,
                        confirmedForLesson = requirementConfirmedForLesson,
                        onContinueReuse = {
                            activeLessonRequirement = localProfile.defaultLessonRequirement
                            requirementConfirmedForLesson = true
                        },
                        onOpenSheet = { showRequirementSheet = true },
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            text = lecture.chapterTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        if (isCompleted) {
                            MineralPill(
                                text = "已学完 ✓",
                                foreground = colors.growth,
                                background = colors.growthSoft,
                            )
                        }
                    }
                }

                item { LessonCoreObjectivesCard(objectives = lecture.coreObjectives) }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("二、核心直觉与底层逻辑", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                        lecture.underlyingLogic.forEach { paragraph ->
                            RichLearningText(markdown = paragraph, textColor = colors.textBody)
                        }
                    }
                }

                item { LessonFormulaSection(lecture = lecture) }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text("四、完整精讲例题", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                        lecture.workedExamples.forEach { example ->
                            WorkedExampleCard(example = example)
                        }
                    }
                }

                item { LessonPitfallsSection(pitfalls = lecture.commonPitfalls) }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("六、随堂自测", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                        Text(
                            text = "答案与解析默认折叠，独立作答后自动标记本节已学完。",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                        DrillCardView(
                            drill = lecture.selfTestDrill,
                            grade = drillGrade,
                            isSubmitting = isSubmitting,
                            onSubmit = { ans, usedHint, usedAns ->
                                scope.launch {
                                    isSubmitting = true
                                    drillError = null
                                    val res = repository.submitDrill(
                                        drillId = lecture.selfTestDrill.drillId,
                                        body = DrillSubmitRequest(ans, usedHint, usedAns),
                                    )
                                    when (res) {
                                        is DataResult.Success -> {
                                            drillGrade = res.data
                                            LocalLearningPrefs.markLectureCompleted(lecture.lectureKey)
                                        }
                                        is DataResult.Error -> drillError = res.error.detail
                                        else -> Unit
                                    }
                                    isSubmitting = false
                                }
                            },
                        )
                        drillError?.let { err ->
                            Text(text = err, style = MaterialTheme.typography.bodySmall, color = colors.alert)
                        }
                    }
                }

                item {
                    LessonChapterNavBar(
                        prevChapter = bundle.prevChapter,
                        nextChapter = bundle.nextChapter,
                        onSwitchLecture = onSwitchLecture,
                    )
                }
            }

            // 顶部 2 秒自动恢复阅读位置浮层轻提示（带「回顶部」快捷操作）
            AnimatedVisibility(
                visible = showRestoredBanner,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp),
            ) {
                Surface(
                    color = colors.card,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, colors.border),
                    shadowElevation = 2.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "已回到上次阅读位置",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textBody,
                        )
                        Text(
                            text = "回顶部",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    showRestoredBanner = false
                                    scope.launch { listState.animateScrollToItem(0) }
                                }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }
    }

    if (showChapterPicker) {
        ChapterPickerBottomSheet(
            notebookTitle = bundle.subjectShortName,
            chapters = notebookChapters,
            currentChapterKey = lecture.lectureKey,
            lastStudiedChapterKey = localProfile.lastChapterIdForNotebook(bundle.subjectKey),
            completedLectureKeys = localProfile.completedLectureKeys,
            onSelectChapter = onSwitchLecture,
            onDismiss = { showChapterPicker = false },
        )
    }

    if (showAskTeacherSheet) {
        AskTeacherHalfSheet(
            lecture = lecture,
            activeRequirement = activeLessonRequirement,
            repository = repository,
            subjectId = bundle.subjectKey,
            onDismiss = { showAskTeacherSheet = false },
        )
    }

    if (showRequirementSheet) {
        LessonRequirementBottomSheet(
            initialRequirement = activeLessonRequirement,
            onSave = { req ->
                activeLessonRequirement = req
                requirementConfirmedForLesson = true
                LocalLearningPrefs.saveDefaultLessonRequirement(req)
            },
            onDismiss = { showRequirementSheet = false },
        )
    }
}
