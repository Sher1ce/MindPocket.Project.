package cn.mindnook.mobile.ui.screens.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.data.AppConfig
import cn.mindnook.mobile.data.network.DataResult
import cn.mindnook.mobile.data.repository.MindNookRepository
import cn.mindnook.mobile.model.BaselineLevel
import cn.mindnook.mobile.model.EnglishStage
import cn.mindnook.mobile.model.OnboardingGoalType
import cn.mindnook.mobile.model.OnboardingSubjectInput
import cn.mindnook.mobile.model.OnboardingSubmitPayload
import cn.mindnook.mobile.model.TeachingPreference
import cn.mindnook.mobile.ui.components.MindNookBrandMark
import cn.mindnook.mobile.ui.components.mindNookContentTransition
import cn.mindnook.mobile.ui.components.mnPressScale
import cn.mindnook.mobile.ui.components.mnStaggerEnter
import cn.mindnook.mobile.ui.theme.MindNookTheme
import cn.mindnook.mobile.ui.theme.TABULAR_NUMBERS
import kotlinx.coroutines.launch

/**
 * 4 步冷启动建档页（书院纸墨 × 矿物四色）：
 * Step 1 年级与专业 → Step 2 主修学科与英语阶段 → Step 3 学习目标 → Step 4 基础水平、时间预算与讲解偏好。
 * - 使用 [rememberSaveable] 保持旋转/重建不丢失已选学科、目标与输入；
 * - 补齐 [imePadding]，避免软键盘遮挡专业输入与底部操作栏；
 * - 圆角收敛至 `10.dp / 16.dp`。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    repository: MindNookRepository,
    onCompleted: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    val scope = rememberCoroutineScope()

    var step by rememberSaveable { mutableIntStateOf(1) }
    var grade by rememberSaveable { mutableStateOf("大一上") }
    var major by rememberSaveable { mutableStateOf("计算机科学与技术") }
    val selectedSubjects = rememberSaveable(
        saver = listSaver(
            save = { it.toList() },
            restore = { it.toMutableStateList() },
        ),
    ) {
        mutableStateListOf("高等数学", "大学英语")
    }
    var englishStage by rememberSaveable { mutableStateOf(EnglishStage.CET6) }
    var goalType by rememberSaveable { mutableStateOf(OnboardingGoalType.FINAL_SPRINT) }
    var baseline by rememberSaveable { mutableStateOf(BaselineLevel.INTERMEDIATE) }
    var dailyBudget by rememberSaveable { mutableIntStateOf(45) }
    var teachingPref by rememberSaveable { mutableStateOf(TeachingPreference.EXAMPLES_FIRST) }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val grades = listOf("大一上", "大一下", "大二", "大三", "大四/考研")
    val candidateSubjects = listOf("高等数学", "大学英语", "线性代数", "程序设计", "数据结构", "大学物理")

    Column(
        modifier = modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding()
            .padding(20.dp),
    ) {
        // 顶部品牌徽记与建档进度
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .mnStaggerEnter(0),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MindNookBrandMark(size = 42.dp)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "MindPocket",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = "30 秒学习建档（$step/4）",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFeatureSettings = TABULAR_NUMBERS,
                        ),
                        color = colors.textSecondary,
                    )
                }
            }
            TextButton(onClick = onBack) {
                Text("暂不建档", color = colors.textSecondary)
            }
        }
        Spacer(Modifier.height(12.dp))
        LinearProgressIndicator(
            progress = { step / 4f },
            color = colors.primary,
            trackColor = colors.subtle,
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(10.dp)),
        )
        Spacer(Modifier.height(20.dp))

        AnimatedContent(
            targetState = step,
            transitionSpec = { mindNookContentTransition() },
            label = "onboarding_step_content",
            modifier = Modifier.weight(1f),
        ) { currentStep ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                when (currentStep) {
                    1 -> {
                        Text(
                            text = "你目前处于哪个阶段？",
                            style = MaterialTheme.typography.headlineSmall,
                            color = colors.textPrimary,
                            modifier = Modifier.mnStaggerEnter(0),
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.mnStaggerEnter(1),
                        ) {
                            grades.forEach { item ->
                                SelectableChip(
                                    label = item,
                                    selected = grade == item,
                                    onClick = { grade = item },
                                )
                            }
                        }
                        OutlinedTextField(
                            value = major,
                            onValueChange = { major = it },
                            label = { Text("所在专业") },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .mnStaggerEnter(2),
                        )
                    }

                    2 -> {
                        Text(
                            text = "选择这学期主攻学科",
                            style = MaterialTheme.typography.headlineSmall,
                            color = colors.textPrimary,
                            modifier = Modifier.mnStaggerEnter(0),
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.mnStaggerEnter(1),
                        ) {
                            candidateSubjects.forEach { subj ->
                                val picked = subj in selectedSubjects
                                SelectableChip(
                                    label = subj,
                                    selected = picked,
                                    onClick = {
                                        if (picked && selectedSubjects.size > 1) selectedSubjects.remove(subj)
                                        else if (!picked) selectedSubjects.add(subj)
                                    },
                                )
                            }
                        }
                        if ("大学英语" in selectedSubjects) {
                            Text(
                                text = "英语当前备考阶段（后续可随时折叠切换）",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textSecondary,
                                modifier = Modifier.mnStaggerEnter(2),
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.mnStaggerEnter(3),
                            ) {
                                EnglishStage.entries.forEach { stage ->
                                    SelectableChip(
                                        label = stage.displayLabel,
                                        selected = englishStage == stage,
                                        onClick = { englishStage = stage },
                                    )
                                }
                            }
                        }
                    }

                    3 -> {
                        Text(
                            text = "近期最想达成的学习目标",
                            style = MaterialTheme.typography.headlineSmall,
                            color = colors.textPrimary,
                            modifier = Modifier.mnStaggerEnter(0),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OnboardingGoalType.entries.forEachIndexed { idx, item ->
                                OptionRowCard(
                                    title = item.displayLabel,
                                    selected = goalType == item,
                                    onClick = { goalType = item },
                                    modifier = Modifier.mnStaggerEnter(idx + 1),
                                )
                            }
                        }
                    }

                    4 -> {
                        Text(
                            text = "设置每日节奏与讲解偏好",
                            style = MaterialTheme.typography.headlineSmall,
                            color = colors.textPrimary,
                            modifier = Modifier.mnStaggerEnter(0),
                        )
                        Text(
                            text = "当前基础自评（仅作冷启动参考，后续以真实作答证据为准）",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.mnStaggerEnter(1),
                        ) {
                            BaselineLevel.entries.forEach { item ->
                                SelectableChip(
                                    label = item.displayLabel,
                                    selected = baseline == item,
                                    onClick = { baseline = item },
                                )
                            }
                        }
                        Text("每日可用学习时间", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.mnStaggerEnter(2),
                        ) {
                            listOf(20, 30, 45, 60).forEach { m ->
                                SelectableChip(
                                    label = "${m} 分钟",
                                    selected = dailyBudget == m,
                                    onClick = { dailyBudget = m },
                                )
                            }
                        }
                        Text("AI 导师讲解偏好", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            TeachingPreference.entries.forEachIndexed { idx, pref ->
                                OptionRowCard(
                                    title = pref.displayLabel,
                                    selected = teachingPref == pref,
                                    onClick = { teachingPref = pref },
                                    modifier = Modifier.mnStaggerEnter(idx + 3),
                                )
                            }
                        }
                    }
                }

                errorText?.let { err ->
                    Text(text = err, style = MaterialTheme.typography.bodySmall, color = colors.alertInk)
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (step > 1) {
                OutlinedButton(
                    onClick = { step -= 1 },
                    border = BorderStroke(1.dp, colors.border),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("上一步", color = colors.textPrimary)
                }
            }
            Button(
                onClick = {
                    if (step < 4) {
                        step += 1
                    } else {
                        scope.launch {
                            isSubmitting = true
                            errorText = null
                            if (AppConfig.mockScenario == AppConfig.MockScenario.EMPTY_NOT_ONBOARDED) {
                                AppConfig.mockScenario = AppConfig.MockScenario.NORMAL
                            }
                            val payload = OnboardingSubmitPayload(
                                action = "complete",
                                grade = grade,
                                major = major,
                                subjects = selectedSubjects.map { name ->
                                    OnboardingSubjectInput(
                                        name = name,
                                        isGeneral = name in listOf("高等数学", "大学英语", "程序设计"),
                                        englishStage = if (name == "大学英语") englishStage else null,
                                    )
                                },
                                englishStage = englishStage,
                                goalType = goalType,
                                baselineLevel = baseline,
                                dailyBudgetMinutes = dailyBudget,
                                teachingPreference = teachingPref,
                            )
                            when (val res = repository.submitOnboarding(payload)) {
                                is DataResult.Success -> onCompleted()
                                is DataResult.Error -> errorText = res.error.detail
                                else -> onCompleted()
                            }
                            isSubmitting = false
                        }
                    }
                },
                enabled = !isSubmitting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    when {
                        isSubmitting -> "正在生成档案…"
                        step < 4 -> "下一步"
                        else -> "完成建档，进入今日学习"
                    },
                )
            }
        }
    }
}

@Composable
private fun SelectableChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) colors.primarySoft else colors.subtle,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) colors.primary else colors.border),
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .mnPressScale(pressedScale = 0.96f, onClick = onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) colors.primary else colors.textPrimary,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
        )
    }
}

@Composable
private fun OptionRowCard(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) colors.primarySoft else colors.card,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) colors.primary else colors.border),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .mnPressScale(onClick = onClick),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = if (selected) colors.primary else colors.textPrimary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
        )
    }
}
