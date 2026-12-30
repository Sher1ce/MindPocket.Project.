package cn.mindnook.mobile.ui.screens.notebook

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.ui.components.CompletionCheckBadge
import cn.mindnook.mobile.ui.components.MineralPill
import cn.mindnook.mobile.ui.state.LocalLearningPrefs
import cn.mindnook.mobile.ui.state.SubjectSpace
import cn.mindnook.mobile.ui.theme.MindNookTheme

/**
 * 工坊「生成随堂自测」3 题交互底栏：
 * - 严格遵守教育产品铁律：默认折叠答案与解析，绝不剧透，用户提交作答后才揭晓；
 * - 答错的题支持一键收入本笔记本「错题本」（实时持久化并可带入对话重学）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioSelfQuizSheet(
    notebook: SubjectSpace,
    questions: List<StudioQuizQuestion>,
    onAddedToMistakes: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MindNookTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var currentIndex by remember { mutableIntStateOf(0) }
    var showCompletionSummary by remember { mutableStateOf(false) }
    val selectedOptionMap = remember { mutableStateMapOf<String, Int>() }
    val submittedMap = remember { mutableStateMapOf<String, Boolean>() }
    val savedMistakeMap = remember { mutableStateMapOf<String, Boolean>() }

    val question = questions.getOrNull(currentIndex) ?: return
    val selectedIdx = selectedOptionMap[question.id]
    val isSubmitted = submittedMap[question.id] == true
    val isCorrect = isSubmitted && selectedIdx == question.correctIndex
    val savedToMistake = savedMistakeMap[question.id] == true

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = colors.card,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "随堂自测 · 第 ${currentIndex + 1}/${questions.size} 题",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = "${question.knowledgePoint} · ${question.sourceLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                }
                TextButton(onClick = onDismiss) {
                    Text("关闭", color = colors.textSecondary)
                }
            }

            if (showCompletionSummary) {
                val correctCount = questions.count { q ->
                    submittedMap[q.id] == true && selectedOptionMap[q.id] == q.correctIndex
                }
                Surface(
                    color = colors.canvas,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        CompletionCheckBadge(
                            title = "本轮随堂自测已完成！",
                            subtitle = "共答对 $correctCount / ${questions.size} 题，错题可随时在「错题本」一键重学。",
                        )
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.primary,
                                contentColor = colors.onPrimary,
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("返回笔记本", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                return@Column
            }

            // 题干卡片
            Surface(
                color = colors.canvas,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = question.stem,
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(18.dp),
                )
            }

            // 独立分行选项
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                question.options.forEachIndexed { idx, opt ->
                    val picked = selectedIdx == idx
                    val bgColor = when {
                        isSubmitted && idx == question.correctIndex -> colors.growthSoft
                        isSubmitted && picked && idx != question.correctIndex -> colors.alertSoft
                        picked -> colors.primarySoft
                        else -> colors.canvas
                    }
                    val fgColor = when {
                        isSubmitted && idx == question.correctIndex -> colors.growth
                        isSubmitted && picked && idx != question.correctIndex -> colors.alert
                        picked -> colors.primary
                        else -> colors.textPrimary
                    }
                    Surface(
                        color = bgColor,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, if (picked || isSubmitted) fgColor.copy(alpha = 0.25f) else colors.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(enabled = !isSubmitted) {
                                selectedOptionMap[question.id] = idx
                            },
                    ) {
                        Text(
                            text = opt,
                            style = MaterialTheme.typography.bodyMedium,
                            color = fgColor,
                            fontWeight = if (picked) FontWeight.Medium else FontWeight.Normal,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        )
                    }
                }
            }

            // 提交按钮（未作答前严格不展示解析，杜绝剧透）
            if (!isSubmitted) {
                Button(
                    onClick = { submittedMap[question.id] = true },
                    enabled = selectedIdx != null,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("提交作答并核对解析", style = MaterialTheme.typography.labelLarge)
                }
            } else {
                // 作答后揭晓解析 + 答错一键收入错题本
                Surface(
                    color = if (isCorrect) colors.growthSoft else colors.alertSoft,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MineralPill(
                                text = if (isCorrect) "回答正确 ✓" else "答错了 · 建议收入错题本",
                                foreground = if (isCorrect) colors.growth else colors.alert,
                                background = colors.card,
                            )
                            if (!isCorrect) {
                                Surface(
                                    color = if (savedToMistake) colors.growthSoft else colors.card,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(enabled = !savedToMistake) {
                                            LocalLearningPrefs.addCustomWeakMistake(
                                                notebookId = notebook.id,
                                                title = question.knowledgePoint,
                                                summary = "自测错题：${question.stem.take(36)}…",
                                                relearnPrompt = "我刚才在随堂自测中做错了这道「${question.knowledgePoint}」题：${question.stem} 请拆解我的易错点，再出一道不剧透的变式题巩固。",
                                            )
                                            savedMistakeMap[question.id] = true
                                            onAddedToMistakes("已收入「${notebook.name}」错题本")
                                        },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (savedToMistake) Icons.Rounded.Check else Icons.Rounded.BookmarkAdd,
                                            contentDescription = null,
                                            tint = if (savedToMistake) colors.growth else colors.primary,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = if (savedToMistake) "已收入错题本" else "一键收入错题本",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (savedToMistake) colors.growth else colors.primary,
                                        )
                                    }
                                }
                            }
                        }
                        Text(
                            text = question.explanation,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary,
                        )
                    }
                }
            }

            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = { if (currentIndex > 0) currentIndex -= 1 },
                    enabled = currentIndex > 0,
                ) {
                    Text("上一题", color = if (currentIndex > 0) colors.textPrimary else colors.textSecondary)
                }
                if (currentIndex + 1 < questions.size) {
                    Button(
                        onClick = { currentIndex += 1 },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primarySoft,
                            contentColor = colors.primary,
                        ),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("下一题 →", style = MaterialTheme.typography.labelLarge)
                    }
                } else {
                    Button(
                        onClick = { showCompletionSummary = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary,
                        ),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("完成自测", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
