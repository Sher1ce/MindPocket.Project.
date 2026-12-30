package cn.mindnook.mobile.ui.screens.lesson

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.data.mock.WorkedExampleItem
import cn.mindnook.mobile.ui.components.HairlineDivider
import cn.mindnook.mobile.ui.components.MineralPill
import cn.mindnook.mobile.ui.components.RichLearningText
import cn.mindnook.mobile.ui.theme.EditorialBodyStyle
import cn.mindnook.mobile.ui.theme.MindNookTheme

/**
 * 跨会话记忆询问卡片：下次进入新章节或新会话时，若本地已存有上次的讲解要求，
 * 在页面顶部非侵入式弹出确认：「上次你要求『……』，本节课继续沿用吗？」。
 */
@Composable
fun LessonRequirementReuseBanner(
    savedRequirement: String,
    onContinueReuse: () -> Unit,
    onModify: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    Surface(
        color = colors.primarySoft,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, colors.border),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "上次你要求「$savedRequirement」，本节课继续沿用吗？",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textPrimary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onContinueReuse,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                    ),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text("继续沿用", style = MaterialTheme.typography.labelLarge)
                }
                Surface(
                    color = colors.card,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onModify),
                ) {
                    Text(
                        text = "重新修改",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.primary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }
}

/**
 * 开讲前「这节课你想怎么听？」底部弹窗：
 * 提供快捷偏好标签 + 自由输入框，提交后持久化保存，并即时体现在本节讲义提示条与随堂 AI 问答上下文中。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LessonRequirementBottomSheet(
    initialRequirement: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MindNookTheme.colors
    var inputText by remember(initialRequirement) { mutableStateOf(initialRequirement) }
    val presets = listOf("多举生活例子", "重点讲考场秒杀技巧", "步骤别跳步", "先给大白话直觉再给公式")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = colors.card,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("这节课你想怎么听？", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                TextButton(onClick = onDismiss) {
                    Text("暂不设置", color = colors.textSecondary)
                }
            }
            Text(
                text = "点选快捷偏好或自由输入，老师和随堂 AI 都会按你的要求来讲",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                presets.forEach { preset ->
                    val included = preset in inputText
                    MineralPill(
                        text = if (included) "✓ $preset" else "+ $preset",
                        foreground = if (included) colors.onPrimary else colors.primary,
                        background = if (included) colors.primary else colors.primarySoft,
                        onClick = {
                            inputText = if (included) {
                                inputText.replace(preset, "").replace("；；", "；").trim('；', ' ')
                            } else {
                                if (inputText.isBlank()) preset else "$inputText；$preset"
                            }
                        },
                    )
                }
            }
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                label = { Text("自由输入你的讲解要求") },
                placeholder = { Text("例如：多举生活例子，推导过程不要跳步") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(2.dp))
            Button(
                onClick = {
                    onSave(inputText.trim())
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("保存并应用到本节课", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** 精讲例题卡片（含独立分行选项条、逐行拆解与错选对比）。 */
@Composable
fun WorkedExampleCard(example: WorkedExampleItem) {
    val colors = MindNookTheme.colors
    Surface(
        color = colors.card,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            MineralPill(
                text = example.label,
                foreground = colors.primary,
                background = colors.primarySoft,
            )
            RichLearningText(
                markdown = example.problem,
                textColor = colors.textPrimary,
                bodyStyle = EditorialBodyStyle.copy(fontWeight = FontWeight.Medium),
            )
            if (example.options.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    example.options.forEach { optionLine ->
                        Surface(
                            color = colors.canvas,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = optionLine,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textBody,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            )
                        }
                    }
                }
            }
            HairlineDivider()
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                example.stepByStep.forEach { step ->
                    RichLearningText(markdown = step, textColor = colors.textBody)
                }
            }
            Surface(
                color = colors.canvas,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = example.wrongContrast,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(12.dp),
                )
            }
            Text(
                text = example.finalAnswer,
                style = MaterialTheme.typography.labelLarge,
                color = colors.growth,
            )
        }
    }
}
