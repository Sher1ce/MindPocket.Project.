package cn.mindnook.mobile.ui.screens.notebook

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.data.mock.MockDesignFixtures
import cn.mindnook.mobile.model.EnglishStage
import cn.mindnook.mobile.model.MasteryStatus
import cn.mindnook.mobile.ui.components.MasteryStatusPill
import cn.mindnook.mobile.ui.components.MineralPill
import cn.mindnook.mobile.ui.components.mindNookContentTransition
import cn.mindnook.mobile.ui.components.mnPressScale
import cn.mindnook.mobile.ui.components.mnStaggerEnter
import cn.mindnook.mobile.ui.screens.courses.GoalAssessmentCard
import cn.mindnook.mobile.ui.screens.lesson.LessonCatalogData
import cn.mindnook.mobile.ui.state.CustomWeakMistakeItem
import cn.mindnook.mobile.ui.state.NotebookFlashcardItem
import cn.mindnook.mobile.ui.state.NotebookNoteItem
import cn.mindnook.mobile.ui.state.NotebookSourceItem
import cn.mindnook.mobile.ui.state.SubjectSpace
import cn.mindnook.mobile.ui.theme.MindNookTheme
import cn.mindnook.mobile.ui.theme.TABULAR_NUMBERS

/**
 * 笔记本工作台 · 第 3 页签「学习」：
 * - 顶部清爽 3 格胶囊子切换：`课程` ｜ `笔记` ｜ `错题本`，彼此独立、告别混杂长滚动；
 * - 「笔记」与「错题本」子视图独立拆分在 `NotebookNotesAndMistakesViews.kt`。
 */
@Composable
fun NotebookNotesCoursesTab(
    notebook: SubjectSpace,
    checkedSources: List<NotebookSourceItem>,
    flashcards: List<NotebookFlashcardItem>,
    customMistakes: List<CustomWeakMistakeItem>,
    notes: List<NotebookNoteItem>,
    lastStudiedChapterKey: String?,
    completedLectureKeys: Set<String>,
    onOpenLecture: (String) -> Unit,
    onJumpToSources: () -> Unit,
    onRelearnInChat: (String) -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    var activeSubTab by remember(notebook.id) { mutableIntStateOf(0) } // 0 = 课程, 1 = 笔记, 2 = 错题本

    val chapters = remember(notebook.id) {
        LessonCatalogData.chaptersForSubject(notebook.id, EnglishStage.CET6)
    }
    val archiveGroup = remember(notebook.id, notebook.backendSubjectId, notebook.subjectType) {
        MockDesignFixtures.subjectArchives().firstOrNull { group ->
            group.subjectId == notebook.backendSubjectId ||
                group.subjectId == notebook.id ||
                group.subjectName.contains(notebook.subjectType, ignoreCase = true)
        }
    }
    val weakQuestions = archiveGroup?.weakQuestions.orEmpty()
    val carelessReminders = archiveGroup?.carelessReminders.orEmpty()

    Column(modifier = modifier.fillMaxSize()) {
        // 顶部 3 格胶囊子切换：课程 ｜ 笔记 ｜ 错题本
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val subTabs = listOf(
                "课程 (${chapters.size})",
                "笔记 (${notes.size})",
                "错题本 (${customMistakes.size + weakQuestions.size + carelessReminders.size})",
            )
            subTabs.forEachIndexed { idx, label ->
                val selected = activeSubTab == idx
                Surface(
                    color = if (selected) colors.primary else colors.card,
                    shape = RoundedCornerShape(18.dp),
                    border = if (selected) null else BorderStroke(1.dp, colors.border),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .mnPressScale(pressedScale = 0.97f) { activeSubTab = idx },
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFeatureSettings = TABULAR_NUMBERS,
                            ),
                            color = if (selected) colors.onPrimary else colors.textSecondary,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        AnimatedContent(
            targetState = activeSubTab,
            transitionSpec = { mindNookContentTransition() },
            label = "learning_sub_tabs",
            modifier = Modifier.weight(1f),
        ) { subIdx ->
            when (subIdx) {
                0 -> NotebookCoursesSubView(
                    notebook = notebook,
                    chapters = chapters,
                    lastStudiedChapterKey = lastStudiedChapterKey,
                    completedLectureKeys = completedLectureKeys,
                    onOpenLecture = onOpenLecture,
                    onJumpToSources = onJumpToSources,
                    onShowToast = onShowToast,
                    modifier = Modifier.fillMaxSize(),
                )

                1 -> NotebookNotesSubView(
                    notebook = notebook,
                    checkedSources = checkedSources,
                    flashcards = flashcards,
                    notes = notes,
                    onJumpToSources = onJumpToSources,
                    onShowToast = onShowToast,
                    modifier = Modifier.fillMaxSize(),
                )

                else -> NotebookMistakesSubView(
                    customMistakes = customMistakes,
                    weakQuestions = weakQuestions,
                    carelessReminders = carelessReminders,
                    onRelearnInChat = onRelearnInChat,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun NotebookCoursesSubView(
    notebook: SubjectSpace,
    chapters: List<Triple<String, String, String>>,
    lastStudiedChapterKey: String?,
    completedLectureKeys: Set<String>,
    onOpenLecture: (String) -> Unit,
    onJumpToSources: () -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    var courseViewMode by remember(notebook.id) { mutableIntStateOf(0) } // 0 = 列表, 1 = 知识地图

    Column(modifier = modifier.fillMaxSize()) {
        // 顶部克制的分段切换：列表 / 知识地图
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 2.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (courseViewMode == 0) "章节讲义与通关评估" else "S 型知识探索路径",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
            )
            Surface(
                color = colors.subtle,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, colors.border),
            ) {
                Row(
                    modifier = Modifier.padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val modes = listOf(
                        "列表" to Icons.AutoMirrored.Rounded.FormatListBulleted,
                        "知识地图" to Icons.Rounded.Explore,
                    )
                    modes.forEachIndexed { idx, (label, icon) ->
                        val selected = courseViewMode == idx
                        Surface(
                            color = if (selected) colors.card else androidx.compose.ui.graphics.Color.Transparent,
                            shape = RoundedCornerShape(11.dp),
                            border = if (selected) BorderStroke(1.dp, colors.border) else null,
                            modifier = Modifier
                                .clip(RoundedCornerShape(11.dp))
                                .mnPressScale(pressedScale = 0.96f) { courseViewMode = idx },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (selected) colors.primary else colors.textSecondary,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) colors.primary else colors.textSecondary,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }
        }

        AnimatedContent(
            targetState = courseViewMode,
            transitionSpec = { mindNookContentTransition() },
            label = "courses_list_or_map",
            modifier = Modifier.weight(1f),
        ) { mode ->
            if (mode == 1) {
                KnowledgeMapView(
                    notebook = notebook,
                    chapters = chapters,
                    lastStudiedChapterKey = lastStudiedChapterKey,
                    completedLectureKeys = completedLectureKeys,
                    onOpenLecture = onOpenLecture,
                    onJumpToSources = onJumpToSources,
                    onShowToast = onShowToast,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                NotebookCoursesListView(
                    notebook = notebook,
                    chapters = chapters,
                    lastStudiedChapterKey = lastStudiedChapterKey,
                    completedLectureKeys = completedLectureKeys,
                    onOpenLecture = onOpenLecture,
                    onJumpToSources = onJumpToSources,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun NotebookCoursesListView(
    notebook: SubjectSpace,
    chapters: List<Triple<String, String, String>>,
    lastStudiedChapterKey: String?,
    completedLectureKeys: Set<String>,
    onOpenLecture: (String) -> Unit,
    onJumpToSources: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    val resumeChapter = chapters.firstOrNull { it.first == lastStudiedChapterKey } ?: chapters.firstOrNull()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. 紧凑版目标通关评估卡
        item {
            if (chapters.isNotEmpty()) {
                GoalAssessmentCard(
                    subjectKey = notebook.id,
                    englishStage = EnglishStage.CET6,
                    completedLectureKeys = completedLectureKeys,
                )
            } else {
                Surface(
                    color = colors.card,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("目标通关评估", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            MasteryStatusPill(status = MasteryStatus.UNTOUCHED)
                        }
                        Text(
                            text = "上传教材或课堂笔记并完成随堂自测后，将基于真实作答更新六档掌握度。",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }
                }
            }
        }

        // 2. 一键「继续上次学习」条
        if (resumeChapter != null) {
            item {
                val (accentFg, accentBg) = colors.subjectAccent(notebook.id)
                Surface(
                    color = colors.card,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .mnPressScale { onOpenLecture(resumeChapter.first) },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(accentBg),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayCircleOutline,
                                contentDescription = null,
                                tint = accentFg,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text("继续上次学习", style = MaterialTheme.typography.labelMedium, color = accentFg)
                            Text(
                                text = resumeChapter.second,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = accentFg,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        // 3. 干净的章节列表
        if (chapters.isEmpty()) {
            item {
                Surface(
                    color = colors.card,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text("暂未生成章节课程", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                            Text("先到「来源」页签上传 PDF 或拍笔记", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                        }
                        Button(
                            onClick = onJumpToSources,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.primarySoft,
                                contentColor = colors.primary,
                            ),
                            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text("去上传", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        } else {
            itemsIndexed(chapters, key = { _, it -> it.first }) { index, (lectureKey, title, subtitle) ->
                val completed = lectureKey in completedLectureKeys
                val isLastStudied = lectureKey == lastStudiedChapterKey
                Surface(
                    color = colors.card,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .mnStaggerEnter(index = index)
                        .clip(RoundedCornerShape(22.dp))
                        .mnPressScale { onOpenLecture(lectureKey) },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                                if (isLastStudied) {
                                    MineralPill("上次学到", colors.amber, colors.amberSoft)
                                }
                                if (completed) {
                                    MineralPill("已学完 ✓", colors.growth, colors.growthSoft)
                                }
                            }
                            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Button(
                            onClick = { onOpenLecture(lectureKey) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.primarySoft,
                                contentColor = colors.primary,
                            ),
                            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                        ) {
                            Text(if (completed) "复习" else "进入", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}
