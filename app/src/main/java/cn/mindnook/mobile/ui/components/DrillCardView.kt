package cn.mindnook.mobile.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.model.DrillCard
import cn.mindnook.mobile.model.DrillGrade
import cn.mindnook.mobile.ui.theme.MindNookTheme

/**
 * 独立刷题卡（纯白/抬升表面）：
 * 铁律：在用户提交作答或显式点击「查看答案与解析」前，绝不剧透答案与解析。
 */
@Composable
fun DrillCardView(
    drill: DrillCard,
    grade: DrillGrade?,
    isSubmitting: Boolean,
    onSubmit: (answer: String, usedHint: Boolean, usedAnswer: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    hintText: String? = null,
) {
    val colors = MindNookTheme.colors
    var selectedKey by remember(drill.drillId) { mutableStateOf<String?>(null) }
    var showHint by remember(drill.drillId) { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = colors.card,
        border = BorderStroke(1.dp, colors.border),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MineralPill(
                    text = "随堂练习",
                    foreground = colors.primary,
                    background = colors.primarySoft,
                )
                if (drill.hintAvailable && grade == null) {
                    Text(
                        text = if (showHint) "已展开思路提示" else "思路提示",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.amber,
                        modifier = Modifier.clickable { showHint = !showHint },
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = drill.stem,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textPrimary,
                fontWeight = FontWeight.Medium,
            )

            AnimatedVisibility(
                visible = showHint && grade == null,
                enter = fadeIn(tween(180)) + expandVertically(tween(180)),
            ) {
                Surface(
                    color = colors.amberSoft,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                ) {
                    Text(
                        text = hintText?.trim()?.takeIf { it.isNotEmpty() }
                            ?: "思考引导：先圈出题干中的关键词与限定条件，回忆对应概念或规则的成立前提，再逐项对比排除明显不符的干扰项。",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.amber,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                drill.options.forEach { option ->
                    val isSelected = selectedKey == option.key
                    val isCorrectAnswer = grade?.correctAnswer.equals(option.key, ignoreCase = true)
                    val bgColor = when {
                        grade != null && isCorrectAnswer -> colors.growthSoft
                        grade != null && isSelected && !grade.correct -> colors.alertSoft
                        isSelected -> colors.primarySoft
                        else -> colors.canvas
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = grade == null && !isSubmitting) {
                                selectedKey = option.key
                            },
                        shape = RoundedCornerShape(12.dp),
                        color = bgColor,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Text(
                                text = "${option.key}.",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isSelected) colors.primary else colors.textSecondary,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = option.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textPrimary,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            if (grade == null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = {
                            val chosen = selectedKey ?: return@Button
                            onSubmit(chosen, showHint, false)
                        },
                        enabled = selectedKey != null && !isSubmitting,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary,
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(if (isSubmitting) "判分中…" else "提交作答")
                    }
                    OutlinedButton(
                        onClick = {
                            onSubmit(selectedKey ?: "", showHint, true)
                        },
                        enabled = !isSubmitting,
                        border = BorderStroke(1.dp, colors.border),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text("查看答案/解析", color = colors.textSecondary)
                    }
                }
            } else {
                AnimatedVisibility(
                    visible = true,
                    enter = fadeIn(tween(200)) + expandVertically(tween(200)),
                ) {
                    val passBg = if (grade.correct) colors.growthSoft else colors.alertSoft
                    val passFg = if (grade.correct) colors.growth else colors.alert
                    Surface(
                        color = passBg,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = when {
                                        grade.correct && grade.independent -> "独立作答正确 · 已记入真实证据"
                                        grade.correct -> "回答正确（含提示）"
                                        else -> "再核对一下 · 正确答案：${grade.correctAnswer.orEmpty()}"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = passFg,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            if (!grade.explanation.isNullOrBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = grade.explanation,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textPrimary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
