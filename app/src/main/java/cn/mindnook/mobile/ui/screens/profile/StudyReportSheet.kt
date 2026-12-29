package cn.mindnook.mobile.ui.screens.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.data.mock.SubjectArchiveGroup
import cn.mindnook.mobile.model.EnglishStage
import cn.mindnook.mobile.model.MasteryStatus
import cn.mindnook.mobile.ui.components.HairlineDivider
import cn.mindnook.mobile.ui.components.MasteryStatusPill
import cn.mindnook.mobile.ui.components.MineralPill
import cn.mindnook.mobile.ui.components.mnPressScale
import cn.mindnook.mobile.ui.components.mnStaggerEnter
import cn.mindnook.mobile.ui.screens.lesson.LessonCatalogData
import cn.mindnook.mobile.ui.screens.notebook.ReverseTeachingSessionStore
import cn.mindnook.mobile.ui.screens.notebook.ReverseTeachingSheet
import cn.mindnook.mobile.ui.state.LocalLearningProfileState
import cn.mindnook.mobile.ui.state.SubjectSpace
import cn.mindnook.mobile.ui.theme.MindNookTheme
import cn.mindnook.mobile.ui.theme.TABULAR_NUMBERS

private data class NotebookReportEntry(
    val notebook: SubjectSpace,
    val mastery: MasteryStatus,
    val completedChapters: Int,
    val totalChapters: Int,
    val sourceCount: Int,
    val noteCount: Int,
    val pendingMistakeCount: Int,
    val nextAdvice: String,
)

/**
 * 「MindNook 学习报告」底栏（书院纸墨 × 矿物四色）：
 * - 严格基于真实六维认知雷达（证据不足标「待验证」）、六档掌握分布条图与「防假性掌握」三栏对比卡生成；
 * - 内置直达「AI 反向教学 · 今天你当老师」验证入口，完成后实时刷新报告证据；
 * - 点击任意学科卡片可直达对应笔记本继续巩固。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyReportSheet(
    localProfile: LocalLearningProfileState,
    archives: List<SubjectArchiveGroup>,
    onOpenNotebook: (notebookId: String, initialTab: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MindNookTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val reverseRecords by ReverseTeachingSessionStore.records.collectAsState()
    var showReverseTeachingSheet by remember { mutableStateOf(false) }

    val entries = remember(localProfile, archives) {
        buildNotebookReportEntries(localProfile, archives)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = colors.canvas,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .navigationBarsPadding(),
        ) {
            // 顶部松烟黛青学习报告头
            Surface(
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(colors.reportBannerStart, colors.reportBannerEnd),
                            ),
                        )
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "MindNook 学习报告",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.reportBannerTitle,
                            )
                            Text(
                                text = "让每一次学会，都有证据 · 多维认知追踪与防假性掌握",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.reportBannerSubtitle,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(colors.reportBannerTitle.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoGraph,
                                contentDescription = null,
                                tint = colors.reportBannerTitle,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // 1. 六维认知雷达图（纯 Compose Canvas，证据不足标「待验证」）
                item(key = "cognitive_radar") {
                    CognitiveRadarCard(
                        localProfile = localProfile,
                        archives = archives,
                        reverseRecords = reverseRecords,
                        modifier = Modifier.mnStaggerEnter(0),
                    )
                }

                // 2. 六档掌握分布条图（Lv.0 未接触 → Lv.5 能讲明白）
                item(key = "six_tier_distribution") {
                    SixTierMasteryDistributionCard(
                        localProfile = localProfile,
                        reverseRecords = reverseRecords,
                        modifier = Modifier.mnStaggerEnter(1),
                    )
                }

                // 3. 「防假性掌握」三栏对比卡（小明 / 小红 / 小李）
                item(key = "anti_false_mastery") {
                    AntiFalseMasteryCard(
                        onOpenReverseTeaching = { showReverseTeachingSheet = true },
                        modifier = Modifier.mnStaggerEnter(2),
                    )
                }

                // 4. 轻量直达入口：「AI 反向教学 · 今天你当老师」
                item(key = "reverse_teaching_entry") {
                    ReportReverseTeachingEntryCard(
                        completedCount = reverseRecords.size,
                        onClick = { showReverseTeachingSheet = true },
                        modifier = Modifier.mnStaggerEnter(3),
                    )
                }

                // 5. 各科笔记本学习证据与建议
                item(key = "subject_section_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, start = 2.dp, end = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "各科笔记本掌握证据",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = "共 ${entries.size} 本",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = TABULAR_NUMBERS,
                            ),
                            color = colors.textSecondary,
                        )
                    }
                }

                itemsIndexed(entries, key = { _, it -> it.notebook.id }) { idx, entry ->
                    NotebookReportCard(
                        entry = entry,
                        onOpen = {
                            onDismiss()
                            onOpenNotebook(entry.notebook.id, 2)
                        },
                        modifier = Modifier.mnStaggerEnter(4 + idx),
                    )
                }
            }
        }
    }

    if (showReverseTeachingSheet) {
        ReverseTeachingSheet(
            onDismiss = { showReverseTeachingSheet = false },
        )
    }
}

@Composable
private fun ReportReverseTeachingEntryCard(
    completedCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    Surface(
        color = colors.card,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, colors.amber.copy(alpha = 0.28f)),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .mnPressScale(onClick = onClick),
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
                    .size(40.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(colors.amberSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.RecordVoiceOver,
                    contentDescription = null,
                    tint = colors.amberInk,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "AI 反向教学 · 今天你当老师",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary,
                    )
                    if (completedCount > 0) {
                        MineralPill(
                            text = "已完成 $completedCount 场",
                            foreground = colors.growth,
                            background = colors.growthSoft,
                        )
                    }
                }
                Text(
                    text = "用费曼讲授经住反例追问，实时点亮「知识表达」与 Lv.5 证据",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = colors.amberInk,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun NotebookReportCard(
    entry: NotebookReportEntry,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    val (accent, accentSoft) = colors.subjectAccent(entry.notebook.id)
    val activeSegments = entry.mastery.tierIndex + 1

    Surface(
        color = colors.card,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, colors.border),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .mnPressScale(onClick = onOpen),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accentSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = reportSubjectIcon(entry.notebook.id),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.notebook.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = if (entry.totalChapters > 0) {
                            "已学 ${entry.completedChapters}/${entry.totalChapters} 章 · ${entry.sourceCount} 份资料 · ${entry.noteCount} 条笔记"
                        } else {
                            "${entry.sourceCount} 份资料 · ${entry.noteCount} 条笔记"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFeatureSettings = TABULAR_NUMBERS,
                        ),
                        color = colors.textSecondary,
                    )
                }
                MasteryStatusPill(status = entry.mastery)
            }

            // 6 档真实离散阶梯条（每格代表 1 档，不虚构百分比）
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                repeat(MasteryStatus.entries.size) { index ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (index < activeSegments) accent else colors.subtle),
                    )
                }
            }

            HairlineDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = entry.nextAdvice,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textBody,
                    modifier = Modifier.weight(1f),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "去巩固",
                        style = MaterialTheme.typography.labelLarge,
                        color = accent,
                        fontWeight = FontWeight.Medium,
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

private fun buildNotebookReportEntries(
    localProfile: LocalLearningProfileState,
    archives: List<SubjectArchiveGroup>,
): List<NotebookReportEntry> {
    return localProfile.subjectSpaces.map { notebook ->
        val chapters = LessonCatalogData.chaptersForSubject(notebook.id, EnglishStage.CET6)
        val completed = chapters.count { it.first in localProfile.completedLectureKeys }
        val sources = localProfile.sourcesForNotebook(notebook.id)
        val notes = localProfile.notesForNotebook(notebook.id)
        val flashcards = localProfile.flashcardsForNotebook(notebook.id)
        val masteredCards = flashcards.count { it.mastered }
        val archive = archives.firstOrNull {
            it.subjectId == notebook.id ||
                it.subjectId == notebook.backendSubjectId ||
                it.subjectName == notebook.subjectType
        }
        val pendingMistakes = localProfile.customMistakesForNotebook(notebook.id).size +
            (archive?.weakQuestions?.size ?: 0) +
            (archive?.carelessReminders?.size ?: 0)

        val mastery = computeSixTierMastery(
            completedChapters = completed,
            totalChapters = chapters.size,
            masteredCards = masteredCards,
            sourceCount = sources.size,
            noteCount = notes.size,
        )

        val advice = when {
            pendingMistakes > 0 -> "还有 $pendingMistakes 处错题/易错点待复盘，建议先回对话巩固"
            chapters.isNotEmpty() && completed < chapters.size -> "已学完 $completed 章，继续推进下一节精讲"
            sources.isEmpty() -> "先导入一份教材或 PDF，AI 将为你生成专属讲义"
            else -> "当前节奏很稳，刷一遍考前闪卡保持手感"
        }

        NotebookReportEntry(
            notebook = notebook,
            mastery = mastery,
            completedChapters = completed,
            totalChapters = chapters.size,
            sourceCount = sources.size,
            noteCount = notes.size,
            pendingMistakeCount = pendingMistakes,
            nextAdvice = advice,
        )
    }
}

private fun computeSixTierMastery(
    completedChapters: Int,
    totalChapters: Int,
    masteredCards: Int,
    sourceCount: Int,
    noteCount: Int,
): MasteryStatus = when {
    totalChapters > 0 && completedChapters >= totalChapters && masteredCards >= 3 -> MasteryStatus.CAN_TEACH
    totalChapters > 0 && completedChapters >= totalChapters -> MasteryStatus.STABLE
    completedChapters >= 2 || masteredCards >= 3 -> MasteryStatus.INDEPENDENT
    completedChapters >= 1 || noteCount >= 2 -> MasteryStatus.GUIDED
    sourceCount > 0 || noteCount > 0 -> MasteryStatus.SEEN
    else -> MasteryStatus.UNTOUCHED
}

private fun reportSubjectIcon(subjectId: String): ImageVector = when (subjectId) {
    SubjectSpace.ID_MATH -> Icons.Rounded.Functions
    SubjectSpace.ID_ENGLISH -> Icons.Rounded.Translate
    SubjectSpace.ID_CPP -> Icons.Rounded.Code
    else -> Icons.Rounded.AutoStories
}
